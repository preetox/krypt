use krypt_url::{extract_host, is_host_matching};
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum BlockCategory {
    Ad,
    Tracker,
    Analytics,
    Social,
    Fingerprinter,
    Cryptominer,
    Cookie,
    SafeBrowsing,
    Other,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum ResourceType {
    Script,
    Image,
    Xhr,
    Subdocument,
    Stylesheet,
    Font,
    Media,
    Other,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FilterRule {
    pub domain: String,
    pub is_exception: bool,
    pub category: BlockCategory,
    pub third_party_only: bool,
    pub resource_types: HashSet<ResourceType>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FilterResult {
    pub blocked: bool,
    pub matched_domain: Option<String>,
    pub category: Option<BlockCategory>,
    pub reason: String,
}

/// Indexed domain filter engine kept in native Rust memory so callers never
/// copy full filter lists across the FFI boundary.
#[derive(Debug, Default)]
pub struct DomainFilterEngine {
    block_rules: HashMap<String, Vec<FilterRule>>,
    exception_rules: HashMap<String, Vec<FilterRule>>,
    block_rule_count: usize,
    exception_rule_count: usize,
}

impl DomainFilterEngine {
    pub fn block_rule_count(&self) -> usize {
        self.block_rule_count
    }

    pub fn exception_rule_count(&self) -> usize {
        self.exception_rule_count
    }

    pub fn parse_rules<'a>(
        lines: impl IntoIterator<Item = &'a str>,
        default_category: BlockCategory,
    ) -> Self {
        let mut engine = Self::default();
        for raw in lines {
            if let Some(rule) = parse_line(raw, default_category) {
                engine.insert_rule(rule);
            }
        }
        engine
    }

    pub fn insert_rule(&mut self, rule: FilterRule) {
        if rule.is_exception {
            self.exception_rules
                .entry(rule.domain.clone())
                .or_default()
                .push(rule);
            self.exception_rule_count += 1;
        } else {
            self.block_rules
                .entry(rule.domain.clone())
                .or_default()
                .push(rule);
            self.block_rule_count += 1;
        }
    }

    pub fn should_block(
        &self,
        request_url: &str,
        page_url: Option<&str>,
        resource_type: ResourceType,
        site_exceptions: &HashSet<String>,
        ad_filtering_enabled: bool,
        strict_mode: bool,
    ) -> FilterResult {
        if let Some(page) = page_url {
            if let Some(page_host) = extract_host(page) {
                if site_exceptions
                    .iter()
                    .any(|ex| is_host_matching(&page_host, ex))
                {
                    return FilterResult {
                        blocked: false,
                        matched_domain: Some(page_host),
                        category: None,
                        reason: "site_exception".to_owned(),
                    };
                }
            }
        }

        let Some(req_host) = extract_host(request_url) else {
            return FilterResult {
                blocked: false,
                matched_domain: None,
                category: None,
                reason: "no_host".to_owned(),
            };
        };

        let is_third_party = page_url
            .and_then(extract_host)
            .map(|page_host| !same_registrable_domain(&req_host, &page_host))
            .unwrap_or(false);

        if let Some(rule) = self.find_match(&self.exception_rules, &req_host, is_third_party, resource_type) {
            return FilterResult {
                blocked: false,
                matched_domain: Some(rule.domain.clone()),
                category: Some(rule.category),
                reason: "allowlist_rule".to_owned(),
            };
        }

        if let Some(rule) = self.find_match(&self.block_rules, &req_host, is_third_party, resource_type) {
            if rule.category == BlockCategory::Ad && !ad_filtering_enabled {
                return FilterResult {
                    blocked: false,
                    matched_domain: Some(rule.domain.clone()),
                    category: Some(rule.category),
                    reason: "ad_filtering_disabled".to_owned(),
                };
            }
            if !strict_mode && !is_third_party && page_url.is_some() {
                return FilterResult {
                    blocked: false,
                    matched_domain: Some(rule.domain.clone()),
                    category: Some(rule.category),
                    reason: "first_party_allowed_in_standard".to_owned(),
                };
            }
            return FilterResult {
                blocked: true,
                matched_domain: Some(rule.domain.clone()),
                category: Some(rule.category),
                reason: "block_rule".to_owned(),
            };
        }

        FilterResult {
            blocked: false,
            matched_domain: None,
            category: None,
            reason: "no_match".to_owned(),
        }
    }

    /// Walks host suffixes (`a.b.tracker.com` -> `b.tracker.com` -> `tracker.com`)
    /// in O(labels) hash lookups instead of scanning every rule.
    fn find_match<'a>(
        &'a self,
        table: &'a HashMap<String, Vec<FilterRule>>,
        host: &str,
        is_third_party: bool,
        resource_type: ResourceType,
    ) -> Option<&'a FilterRule> {
        let mut slice = host.trim_end_matches('.');
        loop {
            if let Some(rules) = table.get(slice) {
                if let Some(found) = rules.iter().find(|r| {
                    (!r.third_party_only || is_third_party)
                        && (r.resource_types.is_empty() || r.resource_types.contains(&resource_type))
                }) {
                    return Some(found);
                }
            }
            match slice.find('.') {
                Some(idx) => slice = &slice[idx + 1..],
                None => return None,
            }
        }
    }
}

/// Minimal built-in starter set used until downloadable EasyList/EasyPrivacy
/// subscriptions and a GeckoView WebExtension interceptor are wired.
pub fn build_starter_engine() -> DomainFilterEngine {
    let mut engine = DomainFilterEngine::parse_rules(
        [
            "||doubleclick.net^",
            "||googlesyndication.com^",
            "||googleadservices.com^",
            "||adnxs.com^",
        ],
        BlockCategory::Ad,
    );
    for line in [
        "||google-analytics.com^",
        "||scorecardresearch.com^",
        "||hotjar.com^",
    ] {
        if let Some(rule) = parse_line(line, BlockCategory::Analytics) {
            engine.insert_rule(rule);
        }
    }
    for line in ["||coinhive.com^", "||coin-hive.com^"] {
        if let Some(rule) = parse_line(line, BlockCategory::Cryptominer) {
            engine.insert_rule(rule);
        }
    }
    engine
}

fn parse_line(raw: &str, default_category: BlockCategory) -> Option<FilterRule> {
    let line = raw.trim();
    if line.is_empty() || line.starts_with('!') || line.starts_with('[') {
        return None;
    }
    // Ignore cosmetic rules (`##`, `#@#`).
    if line.contains("##") || line.contains("#@#") {
        return None;
    }

    let (is_exception, rest) = if let Some(stripped) = line.strip_prefix("@@") {
        (true, stripped)
    } else {
        (false, line)
    };

    let (pattern, options_str) = match rest.split_once('$') {
        Some((p, o)) => (p, Some(o)),
        None => (rest, None),
    };

    let domain = pattern
        .strip_prefix("||")
        .unwrap_or(pattern)
        .trim_end_matches('^')
        .trim_end_matches('.')
        .trim()
        .to_ascii_lowercase();

    if domain.is_empty() || domain.contains('/') || domain.contains(' ') {
        return None;
    }

    let mut third_party_only = false;
    let mut resource_types = HashSet::new();
    if let Some(opts) = options_str {
        for opt in opts.split(',').map(|s| s.trim().to_ascii_lowercase()) {
            match opt.as_str() {
                "third-party" | "3p" => third_party_only = true,
                "script" => {
                    resource_types.insert(ResourceType::Script);
                }
                "image" => {
                    resource_types.insert(ResourceType::Image);
                }
                "xmlhttprequest" | "xhr" => {
                    resource_types.insert(ResourceType::Xhr);
                }
                "subdocument" => {
                    resource_types.insert(ResourceType::Subdocument);
                }
                "stylesheet" => {
                    resource_types.insert(ResourceType::Stylesheet);
                }
                "font" => {
                    resource_types.insert(ResourceType::Font);
                }
                "media" => {
                    resource_types.insert(ResourceType::Media);
                }
                _ => {}
            }
        }
    }

    Some(FilterRule {
        domain,
        is_exception,
        category: default_category,
        third_party_only,
        resource_types,
    })
}

fn same_registrable_domain(a: &str, b: &str) -> bool {
    fn tail2(host: &str) -> &str {
        let h = host.trim_end_matches('.');
        let mut dots = h.rmatch_indices('.');
        let _ = dots.next();
        match dots.next() {
            Some((idx, _)) => &h[idx + 1..],
            None => h,
        }
    }
    tail2(a).eq_ignore_ascii_case(tail2(b))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_rules_and_ignores_comments_and_cosmetics() {
        let engine = DomainFilterEngine::parse_rules(
            [
                "",
                "! comment",
                "[Adblock Plus 2.0]",
                "example.com##.ad",
                "||tracker.com^",
                "||ads.example.net^$third-party,script",
                "@@||cdn.tracker.com^",
            ],
            BlockCategory::Tracker,
        );
        assert_eq!(engine.block_rule_count(), 2);
        assert_eq!(engine.exception_rule_count(), 1);
    }

    #[test]
    fn matches_exact_and_subdomain_and_respects_allowlist() {
        let engine = DomainFilterEngine::parse_rules(
            ["||tracker.com^", "@@||cdn.tracker.com^"],
            BlockCategory::Analytics,
        );
        let empty = HashSet::new();
        assert!(engine.should_block("https://tracker.com/p.js", Some("https://news.org"), ResourceType::Script, &empty, true, true).blocked);
        assert!(engine.should_block("https://sub.tracker.com/p.js", Some("https://news.org"), ResourceType::Script, &empty, true, true).blocked);
        assert!(!engine.should_block("https://nottracker.com/p.js", Some("https://news.org"), ResourceType::Script, &empty, true, true).blocked);
        assert!(!engine.should_block("https://cdn.tracker.com/lib.js", Some("https://news.org"), ResourceType::Script, &empty, true, true).blocked);
    }

    #[test]
    fn respects_third_party_resource_types_and_site_exceptions() {
        let engine = DomainFilterEngine::parse_rules(
            ["||media.example.com^$third-party,script,xmlhttprequest"],
            BlockCategory::Ad,
        );
        let empty = HashSet::new();
        assert!(!engine.should_block("https://media.example.com/ad.js", Some("https://www.example.com/a"), ResourceType::Script, &empty, true, true).blocked);
        assert!(!engine.should_block("https://media.example.com/b.png", Some("https://other.org"), ResourceType::Image, &empty, true, true).blocked);
        assert!(engine.should_block("https://media.example.com/ad.js", Some("https://other.org"), ResourceType::Script, &empty, true, true).blocked);

        let mut exceptions = HashSet::new();
        exceptions.insert("other.org".to_owned());
        assert!(!engine.should_block("https://media.example.com/ad.js", Some("https://other.org/page"), ResourceType::Script, &exceptions, true, true).blocked);
    }

    #[test]
    fn starter_engine_respects_ad_toggle_and_standard_mode() {
        let engine = build_starter_engine();
        let empty = HashSet::new();
        assert!(!engine.should_block("https://doubleclick.net/ad.js", Some("https://news.org"), ResourceType::Script, &empty, false, true).blocked);
        assert!(engine.should_block("https://coinhive.com/m.js", Some("https://news.org"), ResourceType::Script, &empty, false, true).blocked);
    }
}
