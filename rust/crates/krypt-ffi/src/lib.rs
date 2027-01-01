use krypt_config::KryptConfig;
use krypt_core::{CORE_VERSION, FFI_INTERFACE_VERSION};
use krypt_diagnostics::DiagnosticsReport;
use krypt_filter::{build_starter_engine, BlockCategory, DomainFilterEngine, ResourceType};
use krypt_privacy::{BlockedEvent, PrivacyStatsTracker};
use krypt_sessions::SessionPolicyState;
use krypt_theme::{builtin_themes, KryptTheme};
use krypt_url::SearchEngine;
use std::collections::HashSet;
use std::sync::{Arc, Mutex, RwLock};

uniffi::setup_scaffolding!();

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiCoreInfo {
    pub core_version: String,
    pub ffi_interface_version: u32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiParsedInput {
    /// `"navigate"`, `"search"`, or `"empty"`.
    pub kind: String,
    pub url: String,
    pub query: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiFilterDecision {
    pub blocked: bool,
    pub matched_domain: Option<String>,
    pub category: Option<String>,
    pub reason: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiPrivacyTotals {
    pub total_blocked: u32,
    pub trackers_blocked: u32,
    pub ads_blocked: u32,
    pub fingerprinters_blocked: u32,
    pub cryptominers_blocked: u32,
    pub cookies_blocked: u32,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiError {
    #[error("{detail}")]
    InvalidConfig { detail: String },
}

#[uniffi::export]
pub fn core_info() -> FfiCoreInfo {
    FfiCoreInfo {
        core_version: CORE_VERSION.to_owned(),
        ffi_interface_version: FFI_INTERFACE_VERSION,
    }
}

#[uniffi::export]
pub fn parse_input(raw: String, engine_id: String) -> FfiParsedInput {
    let engine = SearchEngine::from_id(Some(&engine_id));
    match krypt_url::parse_input(&raw, engine) {
        krypt_url::ParsedInput::Navigate { url } => FfiParsedInput {
            kind: "navigate".to_owned(),
            url,
            query: String::new(),
        },
        krypt_url::ParsedInput::Search { query, url } => FfiParsedInput {
            kind: "search".to_owned(),
            url,
            query,
        },
        krypt_url::ParsedInput::Empty => FfiParsedInput {
            kind: "empty".to_owned(),
            url: String::new(),
            query: String::new(),
        },
    }
}

#[uniffi::export]
pub fn sanitize_external_url(raw: String) -> Option<String> {
    krypt_url::sanitize_external_url(Some(&raw))
}

#[uniffi::export]
pub fn display_host(raw: String) -> String {
    krypt_url::display_host(&raw)
}

#[uniffi::export]
pub fn is_secure_url(raw: String) -> bool {
    krypt_url::is_secure_url(&raw)
}

#[uniffi::export]
pub fn is_host_matching(host: String, rule_domain: String) -> bool {
    krypt_url::is_host_matching(&host, &rule_domain)
}

#[uniffi::export]
pub fn default_config_json() -> String {
    KryptConfig::default()
        .to_json()
        .unwrap_or_else(|_| "{}".to_owned())
}

#[uniffi::export]
pub fn validate_config_json(raw: String) -> Result<String, FfiError> {
    let cfg = KryptConfig::from_json(&raw)
        .map_err(|e| FfiError::InvalidConfig { detail: e.to_string() })?;
    cfg.to_json()
        .map_err(|e| FfiError::InvalidConfig { detail: e.to_string() })
}

#[uniffi::export]
pub fn builtin_themes_json() -> String {
    serde_json::to_string(&builtin_themes()).unwrap_or_else(|_| "[]".to_owned())
}

#[uniffi::export]
pub fn validate_theme_json(raw: String) -> Result<String, FfiError> {
    let theme = KryptTheme::from_json(&raw)
        .map_err(|e| FfiError::InvalidConfig { detail: e.to_string() })?;
    theme
        .to_json()
        .map_err(|e| FfiError::InvalidConfig { detail: e.to_string() })
}

#[uniffi::export]
pub fn diagnostics_snapshot_json(app_version: String) -> String {
    DiagnosticsReport::unknown_defaults(&app_version)
        .to_json()
        .unwrap_or_else(|_| "{}".to_owned())
}

/// Thread-safe handle holding indexed filter rules in native Rust memory so
/// Kotlin never copies full filter lists across the FFI boundary.
#[derive(uniffi::Object)]
pub struct KryptFilterEngine {
    inner: RwLock<DomainFilterEngine>,
}

#[uniffi::export]
impl KryptFilterEngine {
    #[uniffi::constructor]
    pub fn with_starter_rules() -> Arc<Self> {
        Arc::new(Self {
            inner: RwLock::new(build_starter_engine()),
        })
    }

    pub fn block_rule_count(&self) -> u32 {
        self.inner
            .read()
            .map(|e| e.block_rule_count() as u32)
            .unwrap_or(0)
    }

    pub fn replace_rules(&self, raw_lines: String, default_category: String) {
        let cat = parse_category(&default_category);
        let parsed = DomainFilterEngine::parse_rules(raw_lines.lines(), cat);
        if let Ok(mut guard) = self.inner.write() {
            *guard = parsed;
        }
    }

    pub fn should_block(
        &self,
        request_url: String,
        page_url: Option<String>,
        resource_type: String,
        site_exceptions: Vec<String>,
        ad_filtering_enabled: bool,
        strict_mode: bool,
    ) -> FfiFilterDecision {
        let res_type = parse_resource_type(&resource_type);
        let exceptions: HashSet<String> = site_exceptions
            .into_iter()
            .map(|s| s.to_ascii_lowercase())
            .collect();
        let guard = match self.inner.read() {
            Ok(g) => g,
            Err(_) => {
                return FfiFilterDecision {
                    blocked: false,
                    matched_domain: None,
                    category: None,
                    reason: "lock_error".to_owned(),
                };
            }
        };
        let decision = guard.should_block(
            &request_url,
            page_url.as_deref(),
            res_type,
            &exceptions,
            ad_filtering_enabled,
            strict_mode,
        );
        FfiFilterDecision {
            blocked: decision.blocked,
            matched_domain: decision.matched_domain,
            category: decision.category.map(|c| format!("{c:?}").to_ascii_lowercase()),
            reason: decision.reason,
        }
    }
}

/// Thread-safe handle isolating private-mode blocked stats from normal totals.
#[derive(uniffi::Object)]
pub struct KryptPrivacyTracker {
    inner: Mutex<PrivacyStatsTracker>,
}

#[uniffi::export]
impl KryptPrivacyTracker {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            inner: Mutex::new(PrivacyStatsTracker::new()),
        })
    }

    pub fn record_blocked(
        &self,
        timestamp_ms: u64,
        page_host: String,
        blocked_uri: String,
        blocked_domain: String,
        category: String,
        is_private: bool,
    ) {
        if let Ok(mut guard) = self.inner.lock() {
            guard.record(BlockedEvent {
                timestamp_ms,
                page_host,
                blocked_uri,
                blocked_domain,
                category: parse_category(&category),
                is_private,
            });
        }
    }

    pub fn totals(&self, is_private: bool) -> FfiPrivacyTotals {
        let Ok(guard) = self.inner.lock() else {
            return FfiPrivacyTotals {
                total_blocked: 0,
                trackers_blocked: 0,
                ads_blocked: 0,
                fingerprinters_blocked: 0,
                cryptominers_blocked: 0,
                cookies_blocked: 0,
            };
        };
        let t = if is_private {
            guard.private_totals()
        } else {
            guard.totals()
        };
        FfiPrivacyTotals {
            total_blocked: t.total_blocked,
            trackers_blocked: t.trackers_blocked,
            ads_blocked: t.ads_blocked,
            fingerprinters_blocked: t.fingerprinters_blocked,
            cryptominers_blocked: t.cryptominers_blocked,
            cookies_blocked: t.cookies_blocked,
        }
    }

    pub fn clear_private(&self) {
        if let Ok(mut guard) = self.inner.lock() {
            guard.clear_private();
        }
    }

    pub fn clear_all(&self) {
        if let Ok(mut guard) = self.inner.lock() {
            guard.clear_all();
        }
    }
}

#[uniffi::export]
pub fn compute_tabs_to_suspend_json(state_json: String, max_active_background_tabs: u32) -> String {
    let Ok(state) = serde_json::from_str::<SessionPolicyState>(&state_json) else {
        return "[]".to_owned();
    };
    let ids = state.tabs_to_suspend(max_active_background_tabs as usize);
    serde_json::to_string(&ids).unwrap_or_else(|_| "[]".to_owned())
}

fn parse_category(raw: &str) -> BlockCategory {
    match raw.trim().to_ascii_lowercase().as_str() {
        "ad" => BlockCategory::Ad,
        "tracker" => BlockCategory::Tracker,
        "analytics" => BlockCategory::Analytics,
        "social" => BlockCategory::Social,
        "fingerprinter" => BlockCategory::Fingerprinter,
        "cryptominer" => BlockCategory::Cryptominer,
        "cookie" => BlockCategory::Cookie,
        "safebrowsing" | "safe_browsing" => BlockCategory::SafeBrowsing,
        _ => BlockCategory::Other,
    }
}

fn parse_resource_type(raw: &str) -> ResourceType {
    match raw.trim().to_ascii_lowercase().as_str() {
        "script" => ResourceType::Script,
        "image" => ResourceType::Image,
        "xhr" | "xmlhttprequest" => ResourceType::Xhr,
        "subdocument" => ResourceType::Subdocument,
        "stylesheet" => ResourceType::Stylesheet,
        "font" => ResourceType::Font,
        "media" => ResourceType::Media,
        _ => ResourceType::Other,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ffi_surface_handles_url_config_filter_and_stats() {
        assert_eq!(core_info().ffi_interface_version, 1);

        let parsed = parse_input("github.com/mozilla".to_owned(), "duckduckgo".to_owned());
        assert_eq!(parsed.kind, "navigate");
        assert_eq!(parsed.url, "https://github.com/mozilla");

        let bad = parse_input("javascript:alert(1)".to_owned(), "brave".to_owned());
        assert_eq!(bad.kind, "search");
        assert!(sanitize_external_url("javascript:alert(1)".to_owned()).is_none());

        let cfg = default_config_json();
        assert!(validate_config_json(cfg).is_ok());

        let filter = KryptFilterEngine::with_starter_rules();
        assert!(filter.block_rule_count() >= 4);
        assert!(
            filter
                .should_block(
                    "https://doubleclick.net/ad.js".to_owned(),
                    Some("https://example.org".to_owned()),
                    "script".to_owned(),
                    vec![],
                    true,
                    true,
                )
                .blocked
        );

        let tracker = KryptPrivacyTracker::new();
        tracker.record_blocked(
            1,
            "https://example.org".to_owned(),
            "https://doubleclick.net/ad.js".to_owned(),
            "doubleclick.net".to_owned(),
            "ad".to_owned(),
            false,
        );
        tracker.record_blocked(
            2,
            "https://secret.org".to_owned(),
            "https://tracker.org/p".to_owned(),
            "tracker.org".to_owned(),
            "tracker".to_owned(),
            true,
        );
        assert_eq!(tracker.totals(false).total_blocked, 1);
        assert_eq!(tracker.totals(true).total_blocked, 1);
    }
}
