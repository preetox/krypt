use krypt_filter::BlockCategory;
use krypt_url::{extract_host, is_host_matching};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;

const MAX_RECENT_EVENTS: usize = 50;
const MAX_RECENT_DOMAINS_PER_SITE: usize = 12;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BlockedEvent {
    pub timestamp_ms: u64,
    pub page_host: String,
    pub blocked_uri: String,
    pub blocked_domain: String,
    pub category: BlockCategory,
    pub is_private: bool,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct SitePrivacyStats {
    pub host: String,
    pub total_blocked: u32,
    pub trackers_blocked: u32,
    pub ads_blocked: u32,
    pub fingerprinters_blocked: u32,
    pub cryptominers_blocked: u32,
    pub cookies_blocked: u32,
    pub recent_domains: Vec<String>,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct PrivacyTotals {
    pub total_blocked: u32,
    pub trackers_blocked: u32,
    pub ads_blocked: u32,
    pub fingerprinters_blocked: u32,
    pub cryptominers_blocked: u32,
    pub cookies_blocked: u32,
    pub per_site: HashMap<String, SitePrivacyStats>,
    pub recent_events: Vec<BlockedEvent>,
}

/// Tracks real blocked events emitted by the engine or filter.
/// Private-tab events are isolated in `private_totals` and never merged into
/// normal `totals`.
#[derive(Debug, Default)]
pub struct PrivacyStatsTracker {
    normal: PrivacyTotals,
    private: PrivacyTotals,
}

impl PrivacyStatsTracker {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn totals(&self) -> &PrivacyTotals {
        &self.normal
    }

    pub fn private_totals(&self) -> &PrivacyTotals {
        &self.private
    }

    pub fn record(&mut self, event: BlockedEvent) {
        let bucket = if event.is_private {
            &mut self.private
        } else {
            &mut self.normal
        };
        apply_event(bucket, event);
    }

    pub fn stats_for_site(&self, url_or_host: &str, is_private: bool) -> SitePrivacyStats {
        let host = extract_host(url_or_host).unwrap_or_else(|| url_or_host.trim().to_ascii_lowercase());
        let bucket = if is_private { &self.private } else { &self.normal };
        bucket
            .per_site
            .get(&host)
            .cloned()
            .unwrap_or_else(|| SitePrivacyStats {
                host,
                ..SitePrivacyStats::default()
            })
    }

    pub fn clear_all(&mut self) {
        self.normal = PrivacyTotals::default();
        self.private = PrivacyTotals::default();
    }

    pub fn clear_private(&mut self) {
        self.private = PrivacyTotals::default();
    }
}

pub fn is_site_excepted(url_or_host: &str, exceptions: &std::collections::BTreeSet<String>) -> bool {
    let Some(host) = extract_host(url_or_host) else {
        return false;
    };
    exceptions.iter().any(|ex| is_host_matching(&host, ex))
}

fn apply_event(bucket: &mut PrivacyTotals, event: BlockedEvent) {
    bucket.total_blocked += 1;
    match event.category {
        BlockCategory::Ad => bucket.ads_blocked += 1,
        BlockCategory::Tracker | BlockCategory::Analytics | BlockCategory::Social => {
            bucket.trackers_blocked += 1
        }
        BlockCategory::Fingerprinter => bucket.fingerprinters_blocked += 1,
        BlockCategory::Cryptominer => bucket.cryptominers_blocked += 1,
        BlockCategory::Cookie => bucket.cookies_blocked += 1,
        BlockCategory::SafeBrowsing | BlockCategory::Other => {}
    }

    let site_host = extract_host(&event.page_host)
        .unwrap_or_else(|| event.page_host.trim().to_ascii_lowercase());
    if !site_host.is_empty() {
        let site = bucket
            .per_site
            .entry(site_host.clone())
            .or_insert_with(|| SitePrivacyStats {
                host: site_host,
                ..SitePrivacyStats::default()
            });
        site.total_blocked += 1;
        match event.category {
            BlockCategory::Ad => site.ads_blocked += 1,
            BlockCategory::Tracker | BlockCategory::Analytics | BlockCategory::Social => {
                site.trackers_blocked += 1
            }
            BlockCategory::Fingerprinter => site.fingerprinters_blocked += 1,
            BlockCategory::Cryptominer => site.cryptominers_blocked += 1,
            BlockCategory::Cookie => site.cookies_blocked += 1,
            BlockCategory::SafeBrowsing | BlockCategory::Other => {}
        }
        if !event.blocked_domain.is_empty()
            && !site.recent_domains.iter().any(|d| d == &event.blocked_domain)
        {
            site.recent_domains.insert(0, event.blocked_domain.clone());
            site.recent_domains.truncate(MAX_RECENT_DOMAINS_PER_SITE);
        }
    }

    bucket.recent_events.insert(0, event);
    bucket.recent_events.truncate(MAX_RECENT_EVENTS);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn isolates_private_events_from_normal_totals() {
        let mut tracker = PrivacyStatsTracker::new();
        tracker.record(BlockedEvent {
            timestamp_ms: 1,
            page_host: "https://news.example".to_owned(),
            blocked_uri: "https://doubleclick.net/a.js".to_owned(),
            blocked_domain: "doubleclick.net".to_owned(),
            category: BlockCategory::Ad,
            is_private: false,
        });
        tracker.record(BlockedEvent {
            timestamp_ms: 2,
            page_host: "https://secret.example".to_owned(),
            blocked_uri: "https://tracker.example/p".to_owned(),
            blocked_domain: "tracker.example".to_owned(),
            category: BlockCategory::Tracker,
            is_private: true,
        });

        assert_eq!(tracker.totals().total_blocked, 1);
        assert_eq!(tracker.totals().ads_blocked, 1);
        assert_eq!(tracker.totals().trackers_blocked, 0);
        assert_eq!(tracker.private_totals().total_blocked, 1);
        assert_eq!(tracker.private_totals().trackers_blocked, 1);

        tracker.clear_private();
        assert_eq!(tracker.private_totals().total_blocked, 0);
        assert_eq!(tracker.totals().total_blocked, 1);
    }
}
