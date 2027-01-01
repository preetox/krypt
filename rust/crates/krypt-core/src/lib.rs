use serde::{Deserialize, Serialize};
use thiserror::Error;

/// Semantic version of the KRYPT Rust core library.
pub const CORE_VERSION: &str = env!("CARGO_PKG_VERSION");

/// Interface schema version shared with Kotlin/UniFFI callers.
pub const FFI_INTERFACE_VERSION: u32 = 1;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CoreInfo {
    pub core_version: String,
    pub ffi_interface_version: u32,
}

impl Default for CoreInfo {
    fn default() -> Self {
        Self {
            core_version: CORE_VERSION.to_owned(),
            ffi_interface_version: FFI_INTERFACE_VERSION,
        }
    }
}

#[derive(Debug, Error, Clone, PartialEq, Eq)]
pub enum KryptError {
    #[error("invalid input: {0}")]
    InvalidInput(String),

    #[error("unsupported URL scheme: {0}")]
    UnsupportedScheme(String),

    #[error("configuration error: {0}")]
    Config(String),

    #[error("filter parse error: {0}")]
    Filter(String),

    #[error("session error: {0}")]
    Session(String),
}

pub type KryptResult<T> = Result<T, KryptError>;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_info_reports_version() {
        let info = CoreInfo::default();
        assert_eq!(info.core_version, "0.1.0");
        assert_eq!(info.ffi_interface_version, 1);
    }
}
