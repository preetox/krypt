use krypt_core::{CORE_VERSION, FFI_INTERFACE_VERSION};
use serde::{Deserialize, Serialize};

/// Safe, redacted runtime diagnostics snapshot.
/// Never includes cookies, passwords, tokens, URLs, or private browsing data.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DiagnosticsReport {
    pub app_version: String,
    pub rust_core_version: String,
    pub ffi_interface_version: u32,
    pub engine_name: String,
    pub engine_version: String,
    pub active_theme_id: String,
    pub filter_rule_count: u32,
    pub total_blocked_normal: u32,
    pub search_api_status: String,
}

impl DiagnosticsReport {
    pub fn unknown_defaults(app_version: &str) -> Self {
        Self {
            app_version: app_version.to_owned(),
            rust_core_version: CORE_VERSION.to_owned(),
            ffi_interface_version: FFI_INTERFACE_VERSION,
            engine_name: "unknown".to_owned(),
            engine_version: "unknown".to_owned(),
            active_theme_id: "obsidian".to_owned(),
            filter_rule_count: 0,
            total_blocked_normal: 0,
            search_api_status: "not_configured".to_owned(),
        }
    }

    pub fn to_json(&self) -> Result<String, serde_json::Error> {
        serde_json::to_string_pretty(self)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_report_marks_unknowns_honestly() {
        let r = DiagnosticsReport::unknown_defaults("0.3.0-dev");
        assert_eq!(r.engine_name, "unknown");
        assert_eq!(r.search_api_status, "not_configured");
        let json = r.to_json().unwrap();
        assert!(json.contains("\"rust_core_version\""));
    }
}
