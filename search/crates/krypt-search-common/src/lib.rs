use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use thiserror::Error;
use url::Url;

const TRACKING_PARAMS: &[&str] = &[
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "fbclid",
    "gclid",
    "mc_cid",
    "mc_eid",
];

#[derive(Debug, Error)]
pub enum SearchError {
    #[error("invalid url: {0}")]
    InvalidUrl(String),
    #[error("blocked by policy: {0}")]
    BlockedByPolicy(String),
    #[error("disallowed by robots.txt: {0}")]
    RobotsDisallowed(String),
    #[error("fetch error: {0}")]
    Fetch(String),
    #[error("storage error: {0}")]
    Storage(String),
    #[error("index error: {0}")]
    Index(String),
    #[error("invalid query: {0}")]
    InvalidQuery(String),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum SearchVertical {
    Web,
    Images,
    Videos,
    News,
}

impl SearchVertical {
    pub fn as_str(&self) -> &'static str {
        match self {
            Self::Web => "web",
            Self::Images => "images",
            Self::Videos => "videos",
            Self::News => "news",
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SearchHit {
    pub doc_id: String,
    pub url: String,
    pub canonical_url: String,
    pub domain: String,
    pub title: String,
    pub snippet: String,
    pub published_at: Option<i64>,
    pub score: f32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SearchResponse {
    pub query: String,
    pub vertical: String,
    pub results: Vec<SearchHit>,
    pub next_cursor: Option<String>,
    pub estimated_total: Option<usize>,
    pub search_time_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct IndexStatus {
    pub vertical: String,
    pub schema_version: u32,
    pub document_count: u64,
    pub index_size_bytes: u64,
    pub last_commit_epoch_ms: Option<i64>,
    pub pending_docs: u64,
}

/// Normalizes an HTTP/HTTPS URL into a canonical form for deduplication and indexing.
///
/// - Allows only `http` and `https` schemes.
/// - Lowercases scheme and host.
/// - Strips fragment (`#...`).
/// - Removes default ports (`80` for http, `443` for https).
/// - Strips known tracking query parameters and sorts remaining query parameters deterministically.
/// - Trims trailing slashes on non-root paths.
pub fn normalize_url(raw: &str) -> Result<String, SearchError> {
    let trimmed = raw.trim();
    let mut parsed = Url::parse(trimmed)
        .map_err(|err| SearchError::InvalidUrl(format!("{trimmed}: {err}")))?;

    let scheme = parsed.scheme().to_ascii_lowercase();
    if scheme != "http" && scheme != "https" {
        return Err(SearchError::InvalidUrl(format!(
            "unsupported scheme '{scheme}' in {trimmed}"
        )));
    }
    parsed
        .set_scheme(&scheme)
        .map_err(|_| SearchError::InvalidUrl(format!("failed to normalize scheme in {trimmed}")))?;

    let host = parsed
        .host_str()
        .ok_or_else(|| SearchError::InvalidUrl(format!("missing host in {trimmed}")))?
        .to_ascii_lowercase();
    parsed
        .set_host(Some(&host))
        .map_err(|err| SearchError::InvalidUrl(format!("invalid host in {trimmed}: {err}")))?;

    parsed.set_fragment(None);

    let default_port = if scheme == "http" { 80 } else { 443 };
    if parsed.port() == Some(default_port) {
        let _ = parsed.set_port(None);
    }

    let mut pairs: Vec<(String, String)> = parsed
        .query_pairs()
        .filter(|(key, _)| !is_tracking_param(key))
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();

    if pairs.is_empty() {
        parsed.set_query(None);
    } else {
        pairs.sort();
        let mut serializer = parsed.query_pairs_mut();
        serializer.clear();
        for (key, value) in &pairs {
            serializer.append_pair(key, value);
        }
    }

    let path = parsed.path().to_owned();
    if path.len() > 1 && path.ends_with('/') {
        let trimmed_path = path.trim_end_matches('/');
        if trimmed_path.is_empty() {
            parsed.set_path("/");
        } else {
            parsed.set_path(trimmed_path);
        }
    }

    Ok(parsed.to_string())
}

/// Computes the SHA-256 hex digest of whitespace-normalized lowercase text.
pub fn content_hash_hex(text: &str) -> String {
    let normalized = text
        .split_whitespace()
        .map(|token| token.to_lowercase())
        .collect::<Vec<_>>()
        .join(" ");
    let digest = Sha256::digest(normalized.as_bytes());
    bytes_to_hex(digest.as_slice())
}

/// Computes a stable document ID from the first 16 bytes (32 hex chars) of SHA-256 of a normalized URL.
pub fn doc_id_for_url(normalized_url: &str) -> String {
    let digest = Sha256::digest(normalized_url.as_bytes());
    bytes_to_hex(&digest.as_slice()[..16])
}

/// Extracts the lowercased host/domain from a URL string.
pub fn extract_domain(url: &str) -> Option<String> {
    let parsed = Url::parse(url).ok()?;
    parsed.host_str().map(|host| host.to_ascii_lowercase())
}

fn is_tracking_param(key: &str) -> bool {
    let lower = key.to_ascii_lowercase();
    TRACKING_PARAMS.contains(&lower.as_str())
}

fn bytes_to_hex(bytes: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut out = String::with_capacity(bytes.len() * 2);
    for &byte in bytes {
        out.push(HEX[(byte >> 4) as usize] as char);
        out.push(HEX[(byte & 0x0f) as usize] as char);
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn normalizes_scheme_host_fragment_and_ports() {
        assert_eq!(
            normalize_url("HTTPS://Example.COM:443/path/to/page/#section").unwrap(),
            "https://example.com/path/to/page"
        );
        assert_eq!(
            normalize_url("HTTP://Example.COM:80/").unwrap(),
            "http://example.com/"
        );
        assert_eq!(
            normalize_url("http://example.com:8080/app/").unwrap(),
            "http://example.com:8080/app"
        );
    }

    #[test]
    fn strips_tracking_params_and_sorts_deterministically() {
        let a = normalize_url(
            "https://example.com/search?z=1&utm_source=news&fbclid=abc&a=2&UTM_MEDIUM=email",
        )
        .unwrap();
        let b = normalize_url(
            "https://example.com/search?a=2&gclid=xyz&mc_cid=1&mc_eid=2&utm_campaign=c&utm_term=t&utm_content=x&z=1",
        )
        .unwrap();
        assert_eq!(a, "https://example.com/search?a=2&z=1");
        assert_eq!(a, b);
    }

    #[test]
    fn drops_query_separator_when_only_tracking_params_present() {
        assert_eq!(
            normalize_url("https://example.com/post?utm_source=rss&gclid=123").unwrap(),
            "https://example.com/post"
        );
    }

    #[test]
    fn rejects_non_http_schemes_and_invalid_urls() {
        assert!(matches!(
            normalize_url("ftp://example.com/file"),
            Err(SearchError::InvalidUrl(_))
        ));
        assert!(matches!(
            normalize_url("javascript:alert(1)"),
            Err(SearchError::InvalidUrl(_))
        ));
        assert!(matches!(
            normalize_url("not a url"),
            Err(SearchError::InvalidUrl(_))
        ));
    }

    #[test]
    fn trims_multiple_trailing_slashes_on_non_root_path() {
        assert_eq!(
            normalize_url("https://example.com/docs///").unwrap(),
            "https://example.com/docs"
        );
        assert_eq!(
            normalize_url("https://example.com/").unwrap(),
            "https://example.com/"
        );
    }

    #[test]
    fn content_hash_is_case_and_whitespace_insensitive() {
        let h1 = content_hash_hex("Hello   World\n\tRUST");
        let h2 = content_hash_hex("hello world rust");
        let h3 = content_hash_hex("hello world go");
        assert_eq!(h1.len(), 64);
        assert_eq!(h1, h2);
        assert_ne!(h1, h3);
    }

    #[test]
    fn doc_id_is_stable_32_hex_chars() {
        let url = normalize_url("https://example.com/article").unwrap();
        let id1 = doc_id_for_url(&url);
        let id2 = doc_id_for_url("https://example.com/article");
        let id3 = doc_id_for_url("https://example.com/other");
        assert_eq!(id1.len(), 32);
        assert_eq!(id1, id2);
        assert_ne!(id1, id3);
    }

    #[test]
    fn extracts_lowercased_domain() {
        assert_eq!(
            extract_domain("https://Sub.Example.COM:8443/a/b"),
            Some("sub.example.com".to_string())
        );
        assert_eq!(extract_domain("not-a-url"), None);
    }
}
