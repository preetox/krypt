use krypt_core::{KryptError, KryptResult};
use krypt_url::{is_secure_url, SearchEngine};
use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;

pub const CONFIG_SCHEMA_VERSION: u32 = 1;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ThemeMode {
    #[default]
    AmoledDark,
    DarkCharcoal,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ButtonStyle {
    #[default]
    HolographicGlass,
    MinimalDark,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ToolbarLayout {
    #[default]
    Bottom,
    Top,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum TrackingProtectionLevel {
    #[default]
    Strict,
    Standard,
    Off,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum CookiePolicy {
    #[default]
    IsolateCrossSite,
    BlockThirdParty,
    BlockTrackersOnly,
    AllowAll,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum HttpsOnlyMode {
    #[default]
    HttpsOnly,
    HttpsOnlyPrivate,
    Off,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum DnsMode {
    #[default]
    System,
    Quad9Doh,
    CloudflareDoh,
    MullvadDoh,
    Custom,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AppearanceConfig {
    pub theme: ThemeMode,
    pub button_style: ButtonStyle,
    pub toolbar_layout: ToolbarLayout,
    /// Clamped to `0.0..=1.5` during validation.
    pub holo_intensity: f32,
    pub accent_hex: String,
    pub reduced_motion: bool,
    pub show_clock_on_home: bool,
    pub show_recently_visited_on_home: bool,
}

impl Default for AppearanceConfig {
    fn default() -> Self {
        Self {
            theme: ThemeMode::AmoledDark,
            button_style: ButtonStyle::HolographicGlass,
            toolbar_layout: ToolbarLayout::Bottom,
            holo_intensity: 1.0,
            accent_hex: "#38E8FF".to_owned(),
            reduced_motion: false,
            show_clock_on_home: true,
            show_recently_visited_on_home: true,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct PrivacyConfig {
    pub tracking_protection_level: TrackingProtectionLevel,
    pub cookie_policy: CookiePolicy,
    pub https_only_mode: HttpsOnlyMode,
    pub block_fingerprinting: bool,
    pub block_cryptominers: bool,
    pub block_social_trackers: bool,
    pub ad_filtering_enabled: bool,
    pub clear_on_exit: bool,
    pub dns_mode: DnsMode,
    pub custom_dns_url: String,
    pub site_exceptions: BTreeSet<String>,
}

impl Default for PrivacyConfig {
    fn default() -> Self {
        Self {
            tracking_protection_level: TrackingProtectionLevel::Strict,
            cookie_policy: CookiePolicy::IsolateCrossSite,
            https_only_mode: HttpsOnlyMode::HttpsOnly,
            block_fingerprinting: true,
            block_cryptominers: true,
            block_social_trackers: true,
            ad_filtering_enabled: true,
            clear_on_exit: false,
            dns_mode: DnsMode::System,
            custom_dns_url: String::new(),
            site_exceptions: BTreeSet::new(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TabBehaviorConfig {
    pub max_active_background_tabs: u32,
    pub desktop_site_default: bool,
    pub restore_tabs_on_startup: bool,
}

impl Default for TabBehaviorConfig {
    fn default() -> Self {
        Self {
            max_active_background_tabs: 3,
            desktop_site_default: false,
            restore_tabs_on_startup: true,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct KryptConfig {
    pub schema_version: u32,
    pub search_engine: SearchEngine,
    pub appearance: AppearanceConfig,
    pub privacy: PrivacyConfig,
    pub tabs: TabBehaviorConfig,
}

impl Default for KryptConfig {
    fn default() -> Self {
        Self {
            schema_version: CONFIG_SCHEMA_VERSION,
            search_engine: SearchEngine::DuckDuckGo,
            appearance: AppearanceConfig::default(),
            privacy: PrivacyConfig::default(),
            tabs: TabBehaviorConfig::default(),
        }
    }
}

impl KryptConfig {
    pub fn validate(&self) -> KryptResult<()> {
        if !(0.0..=1.5).contains(&self.appearance.holo_intensity) {
            return Err(KryptError::Config(
                "holo_intensity must be between 0.0 and 1.5".to_owned(),
            ));
        }
        if !is_valid_hex_color(&self.appearance.accent_hex) {
            return Err(KryptError::Config(format!(
                "invalid accent_hex color: {}",
                self.appearance.accent_hex
            )));
        }
        if self.privacy.dns_mode == DnsMode::Custom
            && !self.privacy.custom_dns_url.trim().is_empty()
            && !is_secure_url(&self.privacy.custom_dns_url)
        {
            return Err(KryptError::Config(
                "custom DoH resolver must use a valid https:// URL".to_owned(),
            ));
        }
        if self.tabs.max_active_background_tabs > 16 {
            return Err(KryptError::Config(
                "max_active_background_tabs cannot exceed 16".to_owned(),
            ));
        }
        Ok(())
    }

    pub fn to_json(&self) -> KryptResult<String> {
        self.validate()?;
        serde_json::to_string_pretty(self)
            .map_err(|e| KryptError::Config(format!("failed to serialize config: {e}")))
    }

    pub fn from_json(raw: &str) -> KryptResult<Self> {
        let cfg: Self = serde_json::from_str(raw)
            .map_err(|e| KryptError::Config(format!("failed to parse config: {e}")))?;
        cfg.validate()?;
        Ok(cfg)
    }
}

fn is_valid_hex_color(raw: &str) -> bool {
    let hex = raw.trim().strip_prefix('#').unwrap_or("");
    (hex.len() == 6 || hex.len() == 8) && hex.bytes().all(|b| b.is_ascii_hexdigit())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn default_config_round_trips_json() {
        let cfg = KryptConfig::default();
        let json = cfg.to_json().expect("serialize default config");
        let parsed = KryptConfig::from_json(&json).expect("deserialize default config");
        assert_eq!(cfg, parsed);
        assert_eq!(parsed.schema_version, CONFIG_SCHEMA_VERSION);
        assert_eq!(parsed.search_engine, SearchEngine::DuckDuckGo);
        assert_eq!(
            parsed.privacy.tracking_protection_level,
            TrackingProtectionLevel::Strict
        );
    }

    #[test]
    fn validation_rejects_insecure_custom_doh() {
        let mut cfg = KryptConfig::default();
        cfg.privacy.dns_mode = DnsMode::Custom;
        cfg.privacy.custom_dns_url = "http://dns.example.com/dns-query".to_owned();
        assert!(cfg.validate().is_err());

        cfg.privacy.custom_dns_url = "https://dns.example.com/dns-query".to_owned();
        assert!(cfg.validate().is_ok());
    }

    #[test]
    fn validation_rejects_bad_holo_intensity_and_color() {
        let mut cfg = KryptConfig::default();
        cfg.appearance.holo_intensity = 2.0;
        assert!(cfg.validate().is_err());

        cfg.appearance.holo_intensity = 1.0;
        cfg.appearance.accent_hex = "not-a-color".to_owned();
        assert!(cfg.validate().is_err());
    }
}
