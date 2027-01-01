use serde::{Deserialize, Serialize};
use url::Url;

/// Schemes rejected as direct address-bar or external-intent navigation targets.
/// This never disables JavaScript executing inside loaded web pages.
const DANGEROUS_SCHEMES: &[&str] = &[
    "javascript:",
    "file:",
    "data:",
    "content:",
    "vbscript:",
];

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum SearchEngine {
    #[default]
    DuckDuckGo,
    Brave,
    Startpage,
    Mojeek,
    Kagi,
    Google,
}

impl SearchEngine {
    pub fn id(self) -> &'static str {
        match self {
            Self::DuckDuckGo => "duckduckgo",
            Self::Brave => "brave",
            Self::Startpage => "startpage",
            Self::Mojeek => "mojeek",
            Self::Kagi => "kagi",
            Self::Google => "google",
        }
    }

    pub fn display_name(self) -> &'static str {
        match self {
            Self::DuckDuckGo => "DuckDuckGo",
            Self::Brave => "Brave Search",
            Self::Startpage => "Startpage",
            Self::Mojeek => "Mojeek",
            Self::Kagi => "Kagi",
            Self::Google => "Google",
        }
    }

    pub fn search_url_template(self) -> &'static str {
        match self {
            Self::DuckDuckGo => "https://duckduckgo.com/?q={query}",
            Self::Brave => "https://search.brave.com/search?q={query}",
            Self::Startpage => "https://www.startpage.com/do/search?query={query}",
            Self::Mojeek => "https://www.mojeek.com/search?q={query}",
            Self::Kagi => "https://kagi.com/search?q={query}",
            Self::Google => "https://www.google.com/search?q={query}",
        }
    }

    pub fn from_id(id: Option<&str>) -> Self {
        let Some(raw) = id else {
            return Self::DuckDuckGo;
        };
        match raw.trim().to_ascii_lowercase().as_str() {
            "brave" => Self::Brave,
            "startpage" => Self::Startpage,
            "mojeek" => Self::Mojeek,
            "kagi" => Self::Kagi,
            "google" => Self::Google,
            _ => Self::DuckDuckGo,
        }
    }

    pub fn build_search_url(self, query: &str) -> String {
        let encoded = form_urlencode(query.trim());
        self.search_url_template().replace("{query}", &encoded)
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum ParsedInput {
    Navigate { url: String },
    Search { query: String, url: String },
    Empty,
}

/// Parses raw omnibox input into a safe navigation URL, a search URL, or empty.
/// Dangerous schemes (`javascript:`, `file:`, `data:`, `content:`, `vbscript:`)
/// are always downgraded to search queries instead of executing.
pub fn parse_input(raw: &str, engine: SearchEngine) -> ParsedInput {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return ParsedInput::Empty;
    }

    let lower = trimmed.to_ascii_lowercase();
    if lower == "about:blank" {
        return ParsedInput::Navigate {
            url: "about:blank".to_owned(),
        };
    }

    if DANGEROUS_SCHEMES.iter().any(|s| lower.starts_with(s)) {
        return ParsedInput::Search {
            query: trimmed.to_owned(),
            url: engine.build_search_url(trimmed),
        };
    }

    if trimmed.chars().any(|c| c.is_whitespace() || c.is_control()) {
        return ParsedInput::Search {
            query: trimmed.to_owned(),
            url: engine.build_search_url(trimmed),
        };
    }

    if lower.starts_with("http://") || lower.starts_with("https://") {
        let scheme_end = trimmed.find("://").unwrap_or(0);
        let normalized = format!(
            "{}{}",
            trimmed[..scheme_end].to_ascii_lowercase(),
            &trimmed[scheme_end..]
        );
        if let Some(safe) = sanitize_external_url(Some(&normalized)) {
            return ParsedInput::Navigate { url: safe };
        }
        return ParsedInput::Search {
            query: trimmed.to_owned(),
            url: engine.build_search_url(trimmed),
        };
    }

    if looks_like_bare_host(trimmed) {
        let host_part = host_prefix(trimmed);
        let scheme = if is_loopback(host_part) {
            "http://"
        } else {
            "https://"
        };
        let candidate = format!("{scheme}{trimmed}");
        if let Some(safe) = sanitize_external_url(Some(&candidate)) {
            return ParsedInput::Navigate { url: safe };
        }
    }

    ParsedInput::Search {
        query: trimmed.to_owned(),
        url: engine.build_search_url(trimmed),
    }
}

/// Accepts only valid `http` or `https` URLs with a non-empty host.
/// Returns `None` for dangerous or malformed schemes (used for external intents too).
pub fn sanitize_external_url(raw: Option<&str>) -> Option<String> {
    let trimmed = raw?.trim();
    if trimmed.is_empty() || trimmed.chars().any(char::is_control) {
        return None;
    }

    let parsed = Url::parse(trimmed).ok()?;
    match parsed.scheme() {
        "http" | "https" => {}
        _ => return None,
    }
    let host = parsed.host_str()?;
    if host.is_empty() {
        return None;
    }
    Some(parsed.to_string())
}

pub fn extract_host(raw: &str) -> Option<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }
    if let Ok(parsed) = Url::parse(trimmed) {
        return parsed.host_str().map(|h| h.to_ascii_lowercase());
    }
    let candidate = format!("https://{trimmed}");
    Url::parse(&candidate)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
}

pub fn display_host(raw: &str) -> String {
    let trimmed = raw.trim();
    if trimmed.eq_ignore_ascii_case("about:blank") {
        return "about:blank".to_owned();
    }
    match extract_host(trimmed) {
        Some(host) => host.strip_prefix("www.").unwrap_or(&host).to_owned(),
        None => trimmed.to_owned(),
    }
}

pub fn is_secure_url(raw: &str) -> bool {
    Url::parse(raw.trim())
        .map(|u| u.scheme() == "https" && u.host_str().is_some())
        .unwrap_or(false)
}

pub fn is_internal_url(raw: &str) -> bool {
    let lower = raw.trim().to_ascii_lowercase();
    lower == "about:blank" || lower.starts_with("krypt://")
}

pub fn looks_like_url(raw: &str) -> bool {
    matches!(parse_input(raw, SearchEngine::DuckDuckGo), ParsedInput::Navigate { .. })
}

/// Exact or dot-boundary subdomain match.
/// `sub.tracker.com` matches `tracker.com`, whereas `nottracker.com` does not.
pub fn is_host_matching(host: &str, rule_domain: &str) -> bool {
    let h = host.trim().trim_end_matches('.').to_ascii_lowercase();
    let d = rule_domain.trim().trim_end_matches('.').to_ascii_lowercase();
    if h.is_empty() || d.is_empty() {
        return false;
    }
    if h == d {
        return true;
    }
    h.len() > d.len()
        && h.ends_with(&d)
        && h.as_bytes().get(h.len() - d.len() - 1) == Some(&b'.')
}

fn looks_like_bare_host(input: &str) -> bool {
    if input.contains('?') && !input.contains('/') && !input.contains('.') {
        return false;
    }
    let host_with_port = input.split(['/', '?', '#']).next().unwrap_or(input);
    if host_with_port.contains('@') {
        return false;
    }

    let (host, port) = split_host_port(host_with_port);
    if let Some(p) = port {
        if p.is_empty() || p.len() > 5 || !p.bytes().all(|b| b.is_ascii_digit()) {
            return false;
        }
        if p.parse::<u16>().is_err() {
            return false;
        }
    }

    if is_loopback(host) {
        return true;
    }
    if is_ipv4(host) {
        return true;
    }

    let labels: Vec<&str> = host.split('.').collect();
    if labels.len() < 2 {
        return false;
    }
    let tld = *labels.last().unwrap_or(&"");
    let valid_tld = (tld.len() >= 2 && tld.bytes().all(|b| b.is_ascii_alphabetic()))
        || (tld.starts_with("xn--") && tld.len() > 4);
    valid_tld && labels.iter().all(|label| is_valid_domain_label(label))
}

fn host_prefix(input: &str) -> &str {
    let authority = input.split(['/', '?', '#']).next().unwrap_or(input);
    split_host_port(authority).0
}

fn split_host_port(authority: &str) -> (&str, Option<&str>) {
    match authority.rsplit_once(':') {
        Some((h, p)) => (h, Some(p)),
        None => (authority, None),
    }
}

fn is_loopback(host: &str) -> bool {
    let lower = host.to_ascii_lowercase();
    lower == "localhost" || lower.starts_with("127.") && is_ipv4(&lower)
}

fn is_ipv4(host: &str) -> bool {
    let parts: Vec<&str> = host.split('.').collect();
    parts.len() == 4
        && parts.iter().all(|part| {
            !part.is_empty()
                && part.len() <= 3
                && part.bytes().all(|b| b.is_ascii_digit())
                && part.parse::<u8>().is_ok()
        })
}

fn is_valid_domain_label(label: &str) -> bool {
    if label.is_empty() || label.len() > 63 {
        return false;
    }
    let bytes = label.as_bytes();
    if bytes[0] == b'-' || bytes[bytes.len() - 1] == b'-' {
        return false;
    }
    bytes
        .iter()
        .all(|b| b.is_ascii_alphanumeric() || *b == b'-')
}

fn form_urlencode(input: &str) -> String {
    let mut out = String::with_capacity(input.len() + 8);
    for byte in input.bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'*' => {
                out.push(byte as char)
            }
            b' ' => out.push('+'),
            _ => {
                use std::fmt::Write;
                let _ = write!(&mut out, "%{byte:02X}");
            }
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_input_handles_empty_and_about_blank() {
        assert_eq!(parse_input("   ", SearchEngine::DuckDuckGo), ParsedInput::Empty);
        assert_eq!(
            parse_input("about:blank", SearchEngine::DuckDuckGo),
            ParsedInput::Navigate {
                url: "about:blank".to_owned()
            }
        );
    }

    #[test]
    fn parse_input_rejects_dangerous_schemes() {
        for bad in [
            "javascript:alert(1)",
            "JAVASCRIPT:void(0)",
            "file:///etc/passwd",
            "data:text/html,<script>alert(1)</script>",
            "content://settings/system",
            "vbscript:msgbox(1)",
        ] {
            let parsed = parse_input(bad, SearchEngine::DuckDuckGo);
            assert!(
                matches!(parsed, ParsedInput::Search { .. }),
                "expected Search for dangerous input {bad}, got {parsed:?}"
            );
            assert!(sanitize_external_url(Some(bad)).is_none());
        }
    }

    #[test]
    fn parse_input_upgrades_domains_and_loopback() {
        assert_eq!(
            parse_input("github.com/mozilla", SearchEngine::DuckDuckGo),
            ParsedInput::Navigate {
                url: "https://github.com/mozilla".to_owned()
            }
        );
        assert_eq!(
            parse_input("localhost:3000/app", SearchEngine::DuckDuckGo),
            ParsedInput::Navigate {
                url: "http://localhost:3000/app".to_owned()
            }
        );
        assert_eq!(
            parse_input("127.0.0.1:8080", SearchEngine::DuckDuckGo),
            ParsedInput::Navigate {
                url: "http://127.0.0.1:8080/".to_owned()
            }
        );
        assert_eq!(
            parse_input("192.168.1.1", SearchEngine::DuckDuckGo),
            ParsedInput::Navigate {
                url: "https://192.168.1.1/".to_owned()
            }
        );
    }

    #[test]
    fn parse_input_treats_queries_as_search() {
        match parse_input("rust android uniffi", SearchEngine::Brave) {
            ParsedInput::Search { query, url } => {
                assert_eq!(query, "rust android uniffi");
                assert_eq!(url, "https://search.brave.com/search?q=rust+android+uniffi");
            }
            other => panic!("expected Search, got {other:?}"),
        }
    }

    #[test]
    fn host_matching_respects_dot_boundary() {
        assert!(is_host_matching("tracker.com", "tracker.com"));
        assert!(is_host_matching("sub.tracker.com", "tracker.com"));
        assert!(is_host_matching("A.B.TRACKER.COM.", "tracker.com"));
        assert!(!is_host_matching("nottracker.com", "tracker.com"));
        assert!(!is_host_matching("", "tracker.com"));
    }

    #[test]
    fn display_and_security_helpers_work() {
        assert_eq!(display_host("https://www.mozilla.org/en-US/"), "mozilla.org");
        assert_eq!(display_host("about:blank"), "about:blank");
        assert!(is_secure_url("https://example.com"));
        assert!(!is_secure_url("http://example.com"));
        assert!(is_internal_url("about:blank"));
        assert!(is_internal_url("krypt://home"));
        assert!(looks_like_url("example.com"));
        assert!(!looks_like_url("hello world"));
    }

    #[test]
    fn sanitize_external_url_allows_only_http_https() {
        assert_eq!(
            sanitize_external_url(Some("https://example.com/path?a=1")),
            Some("https://example.com/path?a=1".to_owned())
        );
        assert_eq!(
            sanitize_external_url(Some("http://example.com")),
            Some("http://example.com/".to_owned())
        );
        assert_eq!(sanitize_external_url(Some("intent://scan/#Intent;end")), None);
        assert_eq!(sanitize_external_url(Some("javascript:alert(1)")), None);
        assert_eq!(sanitize_external_url(None), None);
    }

    #[test]
    fn search_engine_round_trip() {
        assert_eq!(SearchEngine::from_id(Some("DUCKDUCKGO")), SearchEngine::DuckDuckGo);
        assert_eq!(SearchEngine::from_id(Some("brave")), SearchEngine::Brave);
        assert_eq!(SearchEngine::from_id(Some("unknown")), SearchEngine::DuckDuckGo);
        assert_eq!(SearchEngine::from_id(None), SearchEngine::DuckDuckGo);
    }
}
