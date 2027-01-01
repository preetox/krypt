//! RFC 9309 robots.txt parser and matcher.

#[derive(Debug, Clone, PartialEq, Eq)]
struct Rule {
    pattern: String,
    allow: bool,
}

/// Parsed robots.txt policy evaluated for a specific user-agent.
#[derive(Debug, Clone, Default)]
pub struct RobotsPolicy {
    rules: Vec<Rule>,
    crawl_delay_ms: Option<u64>,
    sitemaps: Vec<String>,
}

impl RobotsPolicy {
    /// Returns a permissive policy that allows all paths.
    pub fn allow_all() -> Self {
        Self::default()
    }

    /// Parses a `robots.txt` document for the given `user_agent`.
    ///
    /// Matches specific user-agent tokens via case-insensitive substring
    /// matching and falls back to `*` groups if no specific group matches.
    pub fn parse(content: &str, user_agent: &str) -> Self {
        let normalized_ua = user_agent.trim().to_ascii_lowercase();
        let ua_token = normalized_ua
            .split(|c: char| c == '/' || c.is_whitespace())
            .next()
            .unwrap_or("")
            .to_string();

        #[derive(Default)]
        struct Group {
            agents: Vec<String>,
            rules: Vec<Rule>,
            crawl_delay_ms: Option<u64>,
            seen_rule: bool,
        }

        let mut groups: Vec<Group> = Vec::new();
        let mut sitemaps: Vec<String> = Vec::new();

        // Normalize lone CR to LF before iterating lines.
        let cleaned = content.replace("\r\n", "\n").replace('\r', "\n");

        for raw_line in cleaned.split('\n') {
            let line = match raw_line.split_once('#') {
                Some((before, _)) => before,
                None => raw_line,
            }
            .trim();

            if line.is_empty() {
                continue;
            }

            let Some((raw_field, raw_value)) = line.split_once(':') else {
                continue;
            };

            let field = raw_field.trim().to_ascii_lowercase();
            let value = raw_value.trim();

            match field.as_str() {
                "sitemap" => {
                    if !value.is_empty() {
                        sitemaps.push(value.to_string());
                    }
                }
                "user-agent" => {
                    if value.is_empty() {
                        continue;
                    }
                    let start_new = match groups.last() {
                        Some(last) => last.seen_rule,
                        None => true,
                    };
                    if start_new {
                        groups.push(Group::default());
                    }
                    if let Some(current) = groups.last_mut() {
                        current.agents.push(value.to_ascii_lowercase());
                    }
                }
                "allow" => {
                    if let Some(current) = groups.last_mut() {
                        current.seen_rule = true;
                        if !value.is_empty() {
                            current.rules.push(Rule {
                                pattern: value.to_string(),
                                allow: true,
                            });
                        }
                    }
                }
                "disallow" => {
                    if let Some(current) = groups.last_mut() {
                        current.seen_rule = true;
                        // Per RFC 9309, an empty Disallow matches nothing.
                        if !value.is_empty() {
                            current.rules.push(Rule {
                                pattern: value.to_string(),
                                allow: false,
                            });
                        }
                    }
                }
                "crawl-delay" => {
                    if let Some(current) = groups.last_mut() {
                        current.seen_rule = true;
                        if let Ok(secs) = value.parse::<f64>() {
                            if secs.is_finite() && secs >= 0.0 {
                                current.crawl_delay_ms = Some((secs * 1000.0).round() as u64);
                            }
                        }
                    }
                }
                _ => {
                    // Ignore unknown directives.
                }
            }
        }

        let mut specific_matches: Vec<&Group> = Vec::new();
        let mut wildcard_matches: Vec<&Group> = Vec::new();

        for group in &groups {
            let mut matched_specific = false;
            let mut matched_wildcard = false;

            for agent in &group.agents {
                if agent == "*" {
                    matched_wildcard = true;
                } else if !ua_token.is_empty()
                    && (normalized_ua.contains(agent.as_str())
                        || ua_token.contains(agent.as_str()))
                {
                    matched_specific = true;
                }
            }

            if matched_specific {
                specific_matches.push(group);
            } else if matched_wildcard {
                wildcard_matches.push(group);
            }
        }

        let selected = if !specific_matches.is_empty() {
            specific_matches
        } else {
            wildcard_matches
        };

        let mut rules = Vec::new();
        let mut crawl_delay_ms: Option<u64> = None;

        for group in selected {
            rules.extend(group.rules.iter().cloned());
            if let Some(delay) = group.crawl_delay_ms {
                crawl_delay_ms = Some(crawl_delay_ms.map_or(delay, |prev| prev.max(delay)));
            }
        }

        Self {
            rules,
            crawl_delay_ms,
            sitemaps,
        }
    }

    /// Returns `true` if `path_and_query` is allowed to be crawled.
    ///
    /// Uses longest-match precedence between `Allow` and `Disallow`.
    /// When lengths tie, `Allow` wins per RFC 9309.
    pub fn is_allowed(&self, path_and_query: &str) -> bool {
        let normalized_path;
        let target = if path_and_query.starts_with('/') {
            path_and_query
        } else {
            normalized_path = format!("/{path_and_query}");
            normalized_path.as_str()
        };

        let mut best_len: Option<usize> = None;
        let mut best_allow = true;

        for rule in &self.rules {
            if pattern_matches(&rule.pattern, target) {
                let len = rule.pattern.len();
                match best_len {
                    None => {
                        best_len = Some(len);
                        best_allow = rule.allow;
                    }
                    Some(prev_len) if len > prev_len => {
                        best_len = Some(len);
                        best_allow = rule.allow;
                    }
                    Some(prev_len) if len == prev_len && rule.allow => {
                        best_allow = true;
                    }
                    _ => {}
                }
            }
        }

        best_allow
    }

    /// Returns the parsed `Crawl-delay` in milliseconds, if specified.
    pub fn crawl_delay_ms(&self) -> Option<u64> {
        self.crawl_delay_ms
    }

    /// Returns all `Sitemap:` URLs discovered in the robots.txt file.
    pub fn sitemaps(&self) -> &[String] {
        &self.sitemaps
    }
}

/// Prefix matcher supporting `*` wildcards and trailing `$` end-anchor.
fn pattern_matches(pattern: &str, path: &str) -> bool {
    let (pat, anchored_end) = match pattern.strip_suffix('$') {
        Some(stripped) => (stripped, true),
        None => (pattern, false),
    };

    let p = pat.as_bytes();
    let t = path.as_bytes();

    let mut pi = 0usize;
    let mut ti = 0usize;
    let mut star_pi: Option<usize> = None;
    let mut star_ti = 0usize;

    while ti < t.len() {
        if !anchored_end && pi == p.len() {
            return true;
        }
        if pi < p.len() && p[pi] == b'*' {
            star_pi = Some(pi);
            star_ti = ti;
            pi += 1;
        } else if pi < p.len() && p[pi] == t[ti] {
            pi += 1;
            ti += 1;
        } else if let Some(sp) = star_pi {
            star_ti += 1;
            ti = star_ti;
            pi = sp + 1;
        } else {
            return false;
        }
    }

    while pi < p.len() && p[pi] == b'*' {
        pi += 1;
    }

    pi == p.len()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn allow_all_permits_everything() {
        let policy = RobotsPolicy::allow_all();
        assert!(policy.is_allowed("/"));
        assert!(policy.is_allowed("/admin/secret"));
        assert_eq!(policy.crawl_delay_ms(), None);
        assert!(policy.sitemaps().is_empty());
    }

    #[test]
    fn longest_match_and_tie_favors_allow() {
        let content = r#"
User-agent: *
Disallow: /private/
Allow: /private/public/
Disallow: /same
Allow: /same
"#;
        let policy = RobotsPolicy::parse(content, "KRYPTBot/0.1");
        assert!(!policy.is_allowed("/private/secret.html"));
        assert!(policy.is_allowed("/private/public/page.html"));
        assert!(policy.is_allowed("/same"));
        assert!(policy.is_allowed("/open"));
    }

    #[test]
    fn specific_user_agent_overrides_wildcard() {
        let content = r#"
User-agent: *
Disallow: /

User-agent: kryptbot
Allow: /docs/
Disallow: /docs/internal/
Crawl-delay: 1.5
"#;
        let krypt = RobotsPolicy::parse(content, "KRYPTBot/0.1 (+https://github.com/preetox/krypt)");
        assert!(krypt.is_allowed("/docs/guide"));
        assert!(!krypt.is_allowed("/docs/internal/notes"));
        assert!(krypt.is_allowed("/other"));
        assert_eq!(krypt.crawl_delay_ms(), Some(1500));

        let other = RobotsPolicy::parse(content, "OtherBot/1.0");
        assert!(!other.is_allowed("/docs/guide"));
        assert_eq!(other.crawl_delay_ms(), None);
    }

    #[test]
    fn wildcards_and_end_anchor() {
        let content = r#"
User-agent: *
Disallow: /*.pdf$
Disallow: /search?*sort=
Allow: /search?$
"#;
        let policy = RobotsPolicy::parse(content, "KRYPTBot/0.1");
        assert!(!policy.is_allowed("/files/report.pdf"));
        assert!(policy.is_allowed("/files/report.pdf?download=1"));
        assert!(!policy.is_allowed("/search?q=rust&sort=date"));
        assert!(policy.is_allowed("/search?q=rust"));
        assert!(policy.is_allowed("/search?"));
    }

    #[test]
    fn comments_sitemaps_and_empty_disallow() {
        let content = r#"
# Leading comment
Sitemap: https://example.com/sitemap.xml # inline comment
User-agent: * # wildcard
Disallow: # allow all explicitly
Crawl-delay: 2
Sitemap: https://example.com/sitemap-news.xml
"#;
        let policy = RobotsPolicy::parse(content, "KRYPTBot/0.1");
        assert!(policy.is_allowed("/anything"));
        assert_eq!(policy.crawl_delay_ms(), Some(2000));
        assert_eq!(
            policy.sitemaps(),
            &[
                "https://example.com/sitemap.xml".to_string(),
                "https://example.com/sitemap-news.xml".to_string(),
            ]
        );
    }
}
