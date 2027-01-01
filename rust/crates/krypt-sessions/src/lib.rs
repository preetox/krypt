use serde::{Deserialize, Serialize};

const MAX_RECENTLY_CLOSED: usize = 20;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SessionTab {
    pub id: String,
    pub url: String,
    pub title: String,
    pub is_private: bool,
    pub is_suspended: bool,
    pub last_accessed_at_ms: u64,
    pub created_at_ms: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ClosedTabEntry {
    pub url: String,
    pub title: String,
    pub closed_at_ms: u64,
}

#[derive(Debug, Default, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SessionPolicyState {
    pub tabs: Vec<SessionTab>,
    pub active_tab_id: Option<String>,
    pub recently_closed: Vec<ClosedTabEntry>,
}

impl SessionPolicyState {
    pub fn record_closed(&mut self, tab: &SessionTab, closed_at_ms: u64) {
        // Private tabs and blank tabs are never added to recently closed history.
        if tab.is_private || tab.url.trim().is_empty() {
            return;
        }
        self.recently_closed.insert(
            0,
            ClosedTabEntry {
                url: tab.url.clone(),
                title: tab.title.clone(),
                closed_at_ms,
            },
        );
        self.recently_closed.truncate(MAX_RECENTLY_CLOSED);
    }

    /// Returns IDs of least-recently-used non-active tabs exceeding `max_active_background_tabs`.
    pub fn tabs_to_suspend(&self, max_active_background_tabs: usize) -> Vec<String> {
        let mut candidates: Vec<&SessionTab> = self
            .tabs
            .iter()
            .filter(|t| {
                self.active_tab_id.as_deref() != Some(t.id.as_str()) && !t.is_suspended
            })
            .collect();
        candidates.sort_by_key(|t| (t.last_accessed_at_ms, t.created_at_ms));
        let overflow = candidates.len().saturating_sub(max_active_background_tabs);
        candidates
            .into_iter()
            .take(overflow)
            .map(|t| t.id.clone())
            .collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn tab(id: &str, url: &str, is_private: bool, last: u64) -> SessionTab {
        SessionTab {
            id: id.to_owned(),
            url: url.to_owned(),
            title: id.to_owned(),
            is_private,
            is_suspended: false,
            last_accessed_at_ms: last,
            created_at_ms: last,
        }
    }

    #[test]
    fn never_records_private_or_blank_tabs() {
        let mut state = SessionPolicyState::default();
        state.record_closed(&tab("1", "https://secret.example", true, 10), 20);
        state.record_closed(&tab("2", "   ", false, 11), 21);
        state.record_closed(&tab("3", "https://public.example", false, 12), 22);

        assert_eq!(state.recently_closed.len(), 1);
        assert_eq!(state.recently_closed[0].url, "https://public.example");
    }

    #[test]
    fn suspends_lru_background_tabs_only() {
        let state = SessionPolicyState {
            tabs: vec![
                tab("a", "https://a.example", false, 1),
                tab("b", "https://b.example", false, 2),
                tab("c", "https://c.example", false, 3),
                tab("active", "https://active.example", false, 0),
            ],
            active_tab_id: Some("active".to_owned()),
            recently_closed: Vec::new(),
        };
        assert_eq!(state.tabs_to_suspend(1), vec!["a".to_owned(), "b".to_owned()]);
    }
}
