//! SSRF-safe HTTP fetcher and RFC 9309 robots.txt parser for KRYPT Search.

pub mod robots;
pub mod ssrf;

use std::time::Duration;

use krypt_search_common::SearchError;
use reqwest::header::{CONTENT_LENGTH, CONTENT_TYPE, LOCATION};
use reqwest::redirect;
use serde::{Deserialize, Serialize};
use url::Url;

pub use robots::RobotsPolicy;
pub use ssrf::{is_public_ip, validate_fetch_target};

/// Default User-Agent sent by the KRYPT crawler.
pub const KRYPT_BOT_USER_AGENT: &str = "KRYPTBot/0.1 (+https://github.com/preetox/krypt)";

/// Configuration for [`SafeFetcher`].
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FetchConfig {
    pub timeout_secs: u64,
    pub max_response_bytes: usize,
    pub max_redirects: usize,
    pub allow_private_for_tests: bool,
    pub user_agent: String,
}

impl Default for FetchConfig {
    fn default() -> Self {
        Self {
            timeout_secs: 10,
            max_response_bytes: 2 * 1024 * 1024,
            max_redirects: 5,
            allow_private_for_tests: false,
            user_agent: KRYPT_BOT_USER_AGENT.to_string(),
        }
    }
}

/// Result of a completed HTTP fetch.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FetchedPage {
    pub final_url: String,
    pub status: u16,
    pub content_type: String,
    pub body: String,
}

/// HTTP client that validates schemes, DNS targets, redirect hops,
/// content types, and response body sizes.
#[derive(Debug, Clone)]
pub struct SafeFetcher {
    client: reqwest::Client,
    config: FetchConfig,
}

impl SafeFetcher {
    /// Creates a new [`SafeFetcher`] with redirects disabled for manual revalidation.
    pub fn new(config: FetchConfig) -> Result<Self, SearchError> {
        let client = reqwest::Client::builder()
            .user_agent(config.user_agent.clone())
            .timeout(Duration::from_secs(config.timeout_secs))
            .redirect(redirect::Policy::none())
            .build()
            .map_err(|err| SearchError::Fetch(format!("failed to build HTTP client: {err}")))?;

        Ok(Self { client, config })
    }

    /// Fetches an HTML or XHTML page, following redirects manually with SSRF checks.
    pub async fn fetch_html(&self, url: &Url) -> Result<FetchedPage, SearchError> {
        self.fetch_with_kind(url, ExpectedContent::Html).await
    }

    /// Fetches a `robots.txt` file, accepting plain text responses.
    pub async fn fetch_robots(&self, url: &Url) -> Result<FetchedPage, SearchError> {
        self.fetch_with_kind(url, ExpectedContent::PlainText).await
    }

    /// Returns the fetcher's configured settings.
    pub fn config(&self) -> &FetchConfig {
        &self.config
    }

    async fn fetch_with_kind(
        &self,
        initial_url: &Url,
        expected: ExpectedContent,
    ) -> Result<FetchedPage, SearchError> {
        let mut current = initial_url.clone();
        let mut redirects = 0usize;

        loop {
            validate_fetch_target(&current, self.config.allow_private_for_tests).await?;

            let mut response = self
                .client
                .get(current.clone())
                .send()
                .await
                .map_err(|err| SearchError::Fetch(format!("request failed for {current}: {err}")))?;

            let status = response.status();

            if status.is_redirection() {
                if redirects >= self.config.max_redirects {
                    return Err(SearchError::Fetch(format!(
                        "exceeded maximum redirect limit ({})",
                        self.config.max_redirects
                    )));
                }

                let location = response
                    .headers()
                    .get(LOCATION)
                    .and_then(|v| v.to_str().ok())
                    .ok_or_else(|| {
                        SearchError::Fetch(format!(
                            "redirect response ({status}) from {current} missing Location header"
                        ))
                    })?;

                let next = current.join(location).map_err(|err| {
                    SearchError::InvalidUrl(format!("invalid redirect target '{location}': {err}"))
                })?;

                current = next;
                redirects += 1;
                continue;
            }

            let content_type = response
                .headers()
                .get(CONTENT_TYPE)
                .and_then(|v| v.to_str().ok())
                .unwrap_or("")
                .split(';')
                .next()
                .unwrap_or("")
                .trim()
                .to_ascii_lowercase();

            if !expected.accepts(&content_type) {
                return Err(SearchError::Fetch(format!(
                    "unsupported content-type '{content_type}' from {current}"
                )));
            }

            if let Some(content_length) = response
                .headers()
                .get(CONTENT_LENGTH)
                .and_then(|v| v.to_str().ok())
                .and_then(|s| s.parse::<usize>().ok())
            {
                if content_length > self.config.max_response_bytes {
                    return Err(SearchError::Fetch(format!(
                        "response Content-Length ({content_length}) exceeds limit ({})",
                        self.config.max_response_bytes
                    )));
                }
            }

            let mut body_bytes = Vec::new();
            while let Some(chunk) = response
                .chunk()
                .await
                .map_err(|err| SearchError::Fetch(format!("failed reading body from {current}: {err}")))?
            {
                if body_bytes.len().saturating_add(chunk.len()) > self.config.max_response_bytes {
                    return Err(SearchError::Fetch(format!(
                        "response body exceeds limit ({} bytes)",
                        self.config.max_response_bytes
                    )));
                }
                body_bytes.extend_from_slice(&chunk);
            }

            let body = String::from_utf8_lossy(&body_bytes).into_owned();

            return Ok(FetchedPage {
                final_url: current.to_string(),
                status: status.as_u16(),
                content_type,
                body,
            });
        }
    }
}

#[derive(Debug, Clone, Copy)]
enum ExpectedContent {
    Html,
    PlainText,
}

impl ExpectedContent {
    fn accepts(self, mime: &str) -> bool {
        match self {
            ExpectedContent::Html => matches!(mime, "text/html" | "application/xhtml+xml"),
            ExpectedContent::PlainText => mime == "text/plain" || mime.is_empty(),
        }
    }
}
