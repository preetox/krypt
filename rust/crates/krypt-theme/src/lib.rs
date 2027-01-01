use krypt_core::{KryptError, KryptResult};
use serde::{Deserialize, Serialize};

pub const THEME_SCHEMA_VERSION: u32 = 1;
const MIN_TEXT_CONTRAST: f32 = 4.5;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum AppearanceMode {
    #[default]
    Dark,
    Light,
    System,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum UiDensity {
    Compact,
    #[default]
    Comfortable,
    Spacious,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ToolbarPlacement {
    #[default]
    Bottom,
    Top,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum IconStyle {
    #[default]
    Outlined,
    Filled,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ThemeButtonStyle {
    #[default]
    HolographicGlass,
    MinimalDark,
    Flat,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ThemeColors {
    pub background: String,
    pub primary_surface: String,
    pub secondary_surface: String,
    pub elevated_surface: String,
    pub primary_text: String,
    pub secondary_text: String,
    pub muted_text: String,
    pub border: String,
    pub accent: String,
    pub holo_ring_stops: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ThemeEffects {
    /// `0.0..=1.5`
    pub ring_intensity: f32,
    /// `0.0..=1.0`
    pub reflection_intensity: f32,
    /// `0.0..=1.0`
    pub glow_intensity: f32,
    /// `0.0..=1.0`
    pub shadow_intensity: f32,
    /// `0.0..=1.0`
    pub animation_intensity: f32,
}

impl Default for ThemeEffects {
    fn default() -> Self {
        Self {
            ring_intensity: 1.0,
            reflection_intensity: 0.65,
            glow_intensity: 0.35,
            shadow_intensity: 0.5,
            animation_intensity: 1.0,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ThemeGeometry {
    pub corner_radius_dp: f32,
    pub border_thickness_dp: f32,
    pub button_style: ThemeButtonStyle,
    pub icon_style: IconStyle,
    pub density: UiDensity,
    pub toolbar_placement: ToolbarPlacement,
}

impl Default for ThemeGeometry {
    fn default() -> Self {
        Self {
            corner_radius_dp: 16.0,
            border_thickness_dp: 0.75,
            button_style: ThemeButtonStyle::HolographicGlass,
            icon_style: IconStyle::Outlined,
            density: UiDensity::Comfortable,
            toolbar_placement: ToolbarPlacement::Bottom,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct KryptTheme {
    #[serde(default = "default_schema_version")]
    pub schema_version: u32,
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub appearance: AppearanceMode,
    #[serde(default)]
    pub amoled: bool,
    pub colors: ThemeColors,
    #[serde(default)]
    pub effects: ThemeEffects,
    #[serde(default)]
    pub geometry: ThemeGeometry,
    #[serde(default)]
    pub is_builtin: bool,
}

fn default_schema_version() -> u32 {
    THEME_SCHEMA_VERSION
}

impl KryptTheme {
    pub fn validate(&self) -> KryptResult<()> {
        if self.id.trim().is_empty() || self.name.trim().is_empty() {
            return Err(KryptError::Config("theme id and name cannot be empty".to_owned()));
        }
        for (field, hex) in [
            ("background", &self.colors.background),
            ("primary_surface", &self.colors.primary_surface),
            ("secondary_surface", &self.colors.secondary_surface),
            ("elevated_surface", &self.colors.elevated_surface),
            ("primary_text", &self.colors.primary_text),
            ("secondary_text", &self.colors.secondary_text),
            ("muted_text", &self.colors.muted_text),
            ("border", &self.colors.border),
            ("accent", &self.colors.accent),
        ] {
            if parse_hex_rgb(hex).is_none() {
                return Err(KryptError::Config(format!("invalid hex color for {field}: {hex}")));
            }
        }
        if self.colors.holo_ring_stops.len() < 2 {
            return Err(KryptError::Config("holo_ring_stops requires at least 2 colors".to_owned()));
        }
        for stop in &self.colors.holo_ring_stops {
            if parse_hex_rgb(stop).is_none() {
                return Err(KryptError::Config(format!("invalid holo ring color: {stop}")));
            }
        }
        if !(0.0..=1.5).contains(&self.effects.ring_intensity) {
            return Err(KryptError::Config("ring_intensity must be within 0.0..=1.5".to_owned()));
        }
        for (name, val) in [
            ("reflection_intensity", self.effects.reflection_intensity),
            ("glow_intensity", self.effects.glow_intensity),
            ("shadow_intensity", self.effects.shadow_intensity),
            ("animation_intensity", self.effects.animation_intensity),
        ] {
            if !(0.0..=1.0).contains(&val) {
                return Err(KryptError::Config(format!("{name} must be within 0.0..=1.0")));
            }
        }
        let ratio = contrast_ratio(&self.colors.primary_text, &self.colors.background)?;
        if ratio < MIN_TEXT_CONTRAST {
            return Err(KryptError::Config(format!(
                "primary_text contrast against background is too low ({ratio:.2}:1 < {MIN_TEXT_CONTRAST}:1)"
            )));
        }
        Ok(())
    }

    pub fn to_json(&self) -> KryptResult<String> {
        self.validate()?;
        serde_json::to_string_pretty(self)
            .map_err(|e| KryptError::Config(format!("theme serialize error: {e}")))
    }

    pub fn from_json(raw: &str) -> KryptResult<Self> {
        let mut theme: Self = serde_json::from_str(raw)
            .map_err(|e| KryptError::Config(format!("theme parse error: {e}")))?;
        theme.is_builtin = false;
        theme.validate()?;
        Ok(theme)
    }
}

pub fn builtin_themes() -> Vec<KryptTheme> {
    let default_holo = vec![
        "#38E8FF".to_owned(),
        "#4F6BFF".to_owned(),
        "#FFFFFF".to_owned(),
        "#FFD36E".to_owned(),
        "#FF7A3D".to_owned(),
        "#E066FF".to_owned(),
    ];
    vec![
        theme("obsidian", "Obsidian", AppearanceMode::Dark, true, "#050507", "#101014", "#17171D", "#202027", "#F5F5F7", "#A1A1AA", "#71717A", "#292931", "#38E8FF", default_holo.clone()),
        theme("graphite", "Graphite", AppearanceMode::Dark, false, "#111216", "#181A20", "#1F222A", "#282B35", "#F4F5F7", "#A4AAB6", "#747B87", "#323642", "#9CA3AF", default_holo.clone()),
        theme("aurora", "Aurora", AppearanceMode::Dark, true, "#08060E", "#120E1D", "#1B152A", "#241D37", "#F6F3FF", "#ABA0C8", "#796F96", "#312848", "#A78BFA", vec!["#A78BFA".to_owned(), "#38E8FF".to_owned(), "#F472B6".to_owned(), "#FFFFFF".to_owned()]),
        theme("arctic", "Arctic", AppearanceMode::Dark, false, "#060B12", "#0E1622", "#142030", "#1C2B3F", "#F1F7FF", "#97AEC9", "#6982A0", "#263950", "#5EEAD4", vec!["#5EEAD4".to_owned(), "#60A5FA".to_owned(), "#E0F2FE".to_owned()]),
        theme("ember", "Ember", AppearanceMode::Dark, true, "#0C0705", "#17100C", "#221712", "#2D1F18", "#FFF5EE", "#C4A392", "#927364", "#3B2820", "#FB923C", vec!["#FB923C".to_owned(), "#FFD36E".to_owned(), "#F43F5E".to_owned()]),
        theme("forest", "Forest", AppearanceMode::Dark, true, "#050B08", "#0D1712", "#14221B", "#1C2E25", "#F0FAF4", "#96B8A5", "#688977", "#243A2F", "#34D399", vec!["#34D399".to_owned(), "#5EEAD4".to_owned(), "#BEF264".to_owned()]),
        theme("lavender", "Lavender", AppearanceMode::Dark, false, "#0E0A12", "#17111E", "#21192B", "#2B2138", "#F7F3FB", "#B2A1C4", "#827294", "#372A47", "#C084FC", vec!["#C084FC".to_owned(), "#F0ABFC".to_owned(), "#93C5FD".to_owned()]),
        theme("paper", "Paper", AppearanceMode::Light, false, "#F7F4EE", "#EFEBE3", "#E6E0D6", "#DDD6CA", "#1A1815", "#514C44", "#746D63", "#CFC7BA", "#2563EB", vec!["#2563EB".to_owned(), "#7C3AED".to_owned(), "#F59E0B".to_owned()]),
    ]
}

#[derive(Debug, Clone)]
pub struct ThemeLibrary {
    pub active_theme_id: String,
    pub themes: Vec<KryptTheme>,
}

impl Default for ThemeLibrary {
    fn default() -> Self {
        Self {
            active_theme_id: "obsidian".to_owned(),
            themes: builtin_themes(),
        }
    }
}

impl ThemeLibrary {
    pub fn active(&self) -> &KryptTheme {
        self.themes
            .iter()
            .find(|t| t.id == self.active_theme_id)
            .unwrap_or(&self.themes[0])
    }

    pub fn save_custom(&mut self, mut custom: KryptTheme) -> KryptResult<()> {
        custom.is_builtin = false;
        custom.validate()?;
        if let Some(existing) = self.themes.iter_mut().find(|t| t.id == custom.id && !t.is_builtin) {
            *existing = custom;
        } else {
            self.themes.push(custom);
        }
        Ok(())
    }

    pub fn rename(&mut self, id: &str, new_name: &str) -> KryptResult<()> {
        let name = new_name.trim();
        if name.is_empty() {
            return Err(KryptError::Config("theme name cannot be empty".to_owned()));
        }
        let target = self
            .themes
            .iter_mut()
            .find(|t| t.id == id && !t.is_builtin)
            .ok_or_else(|| KryptError::Config("custom theme not found".to_owned()))?;
        target.name = name.to_owned();
        Ok(())
    }

    pub fn duplicate(&mut self, source_id: &str, new_id: &str, new_name: &str) -> KryptResult<()> {
        let mut copy = self
            .themes
            .iter()
            .find(|t| t.id == source_id)
            .cloned()
            .ok_or_else(|| KryptError::Config("source theme not found".to_owned()))?;
        copy.id = new_id.trim().to_owned();
        copy.name = new_name.trim().to_owned();
        copy.is_builtin = false;
        self.save_custom(copy)
    }

    pub fn delete_custom(&mut self, id: &str) -> KryptResult<()> {
        let idx = self
            .themes
            .iter()
            .position(|t| t.id == id && !t.is_builtin)
            .ok_or_else(|| KryptError::Config("cannot delete builtin or missing theme".to_owned()))?;
        self.themes.remove(idx);
        if self.active_theme_id == id {
            self.active_theme_id = "obsidian".to_owned();
        }
        Ok(())
    }

    pub fn restore_defaults(&mut self) {
        *self = Self::default();
    }
}

pub fn contrast_ratio(fg_hex: &str, bg_hex: &str) -> KryptResult<f32> {
    let fg = parse_hex_rgb(fg_hex)
        .ok_or_else(|| KryptError::Config(format!("invalid foreground color: {fg_hex}")))?;
    let bg = parse_hex_rgb(bg_hex)
        .ok_or_else(|| KryptError::Config(format!("invalid background color: {bg_hex}")))?;
    let l1 = relative_luminance(fg);
    let l2 = relative_luminance(bg);
    let (hi, lo) = if l1 >= l2 { (l1, l2) } else { (l2, l1) };
    Ok((hi + 0.05) / (lo + 0.05))
}

fn parse_hex_rgb(raw: &str) -> Option<(u8, u8, u8)> {
    let hex = raw.trim().strip_prefix('#')?;
    let rgb = match hex.len() {
        6 => hex,
        8 => &hex[2..8],
        _ => return None,
    };
    let r = u8::from_str_radix(&rgb[0..2], 16).ok()?;
    let g = u8::from_str_radix(&rgb[2..4], 16).ok()?;
    let b = u8::from_str_radix(&rgb[4..6], 16).ok()?;
    Some((r, g, b))
}

fn relative_luminance((r, g, b): (u8, u8, u8)) -> f32 {
    fn channel(c: u8) -> f32 {
        let s = c as f32 / 255.0;
        if s <= 0.03928 {
            s / 12.92
        } else {
            ((s + 0.055) / 1.055).powf(2.4)
        }
    }
    0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
}

#[allow(clippy::too_many_arguments)]
fn theme(
    id: &str,
    name: &str,
    appearance: AppearanceMode,
    amoled: bool,
    background: &str,
    primary_surface: &str,
    secondary_surface: &str,
    elevated_surface: &str,
    primary_text: &str,
    secondary_text: &str,
    muted_text: &str,
    border: &str,
    accent: &str,
    holo_ring_stops: Vec<String>,
) -> KryptTheme {
    KryptTheme {
        schema_version: THEME_SCHEMA_VERSION,
        id: id.to_owned(),
        name: name.to_owned(),
        appearance,
        amoled,
        colors: ThemeColors {
            background: background.to_owned(),
            primary_surface: primary_surface.to_owned(),
            secondary_surface: secondary_surface.to_owned(),
            elevated_surface: elevated_surface.to_owned(),
            primary_text: primary_text.to_owned(),
            secondary_text: secondary_text.to_owned(),
            muted_text: muted_text.to_owned(),
            border: border.to_owned(),
            accent: accent.to_owned(),
            holo_ring_stops,
        },
        effects: ThemeEffects::default(),
        geometry: ThemeGeometry::default(),
        is_builtin: true,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_eight_builtin_themes_pass_validation_and_contrast() {
        let themes = builtin_themes();
        assert_eq!(themes.len(), 8);
        for t in &themes {
            assert!(t.validate().is_ok(), "theme {} failed validation", t.id);
        }
    }

    #[test]
    fn rejects_unreadable_low_contrast_theme() {
        let mut bad = builtin_themes()[0].clone();
        bad.colors.primary_text = "#151519".to_owned();
        assert!(bad.validate().is_err());
    }

    #[test]
    fn json_round_trip_and_library_lifecycle() {
        let mut lib = ThemeLibrary::default();
        lib.duplicate("obsidian", "custom-1", "Midnight").unwrap();
        lib.rename("custom-1", "Midnight v2").unwrap();
        let exported = lib.themes.iter().find(|t| t.id == "custom-1").unwrap().to_json().unwrap();
        let imported = KryptTheme::from_json(&exported).unwrap();
        assert_eq!(imported.name, "Midnight v2");
        assert!(!imported.is_builtin);

        lib.active_theme_id = "custom-1".to_owned();
        assert!(lib.delete_custom("obsidian").is_err());
        lib.delete_custom("custom-1").unwrap();
        assert_eq!(lib.active_theme_id, "obsidian");
    }
}
