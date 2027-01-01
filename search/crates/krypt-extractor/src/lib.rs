//! HTML extraction and boilerplate stripping for KRYPT Search.

use std::collections::HashSet;

use krypt_search_common::normalize_url;
use scraper::{ElementRef, Html, Node, Selector};
use serde::{Deserialize, Serialize};
use url::Url;

const MAX_LINKS_PER_BUCKET: usize = 200;

const BOILERPLATE_TAGS: &[&str] = &[
    "script", "style", "noscript", "svg", "iframe", "nav", "footer", "header", "aside",
];

const BLOCK_TAGS: &[&str] = &[
    "p",
    "div",
    "article",
    "section",
    "main",
    "h1",
    "h2",
    "h3",
    "h4",
    "h5",
    "h6",
    "li",
    "br",
    "tr",
    "td",
    "th",
    "blockquote",
    "pre",
];

/// Structured fields extracted from a single HTML document.
#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct ExtractedPage {
    pub title: String,
    pub description: Option<String>,
    pub canonical_url: Option<String>,
    pub headings: Vec<String>,
    pub main_text: String,
    pub author: Option<String>,
    pub published_at_raw: Option<String>,
    pub language: Option<String>,
    pub og_image: Option<String>,
    pub noindex: bool,
    pub nofollow: bool,
    pub internal_links: Vec<String>,
    pub outbound_links: Vec<String>,
}

/// Extracts metadata, headings, boilerplate-stripped main text, and normalized links from `html`.
pub fn extract_html(html: &str, base_url: &str) -> ExtractedPage {
    let document = Html::parse_document(html);
    let parsed_base = Url::parse(base_url).ok();

    let title = extract_first_text(&document, "title")
        .or_else(|| extract_meta(&document, "property", "og:title"))
        .unwrap_or_default();

    let description = extract_meta(&document, "name", "description")
        .or_else(|| extract_meta(&document, "property", "og:description"));

    let og_image = extract_meta(&document, "property", "og:image")
        .and_then(|raw| resolve_url(parsed_base.as_ref(), &raw));

    let canonical_url = extract_canonical(&document, parsed_base.as_ref());

    let language = select_first(&document, "html")
        .and_then(|el| el.value().attr("lang"))
        .map(collapse_whitespace)
        .filter(|s| !s.is_empty());

    let author = extract_meta(&document, "name", "author");
    let published_at_raw = extract_meta(&document, "property", "article:published_time");

    let (noindex, nofollow) = extract_robots_directives(&document);

    let headings = extract_headings(&document);
    let main_text = extract_main_text(&document);

    let (internal_links, outbound_links) = extract_links(&document, parsed_base.as_ref());

    ExtractedPage {
        title,
        description,
        canonical_url,
        headings,
        main_text,
        author,
        published_at_raw,
        language,
        og_image,
        noindex,
        nofollow,
        internal_links,
        outbound_links,
    }
}

fn select_first<'a>(document: &'a Html, css: &str) -> Option<ElementRef<'a>> {
    let selector = Selector::parse(css).ok()?;
    document.select(&selector).next()
}

fn extract_first_text(document: &Html, css: &str) -> Option<String> {
    let el = select_first(document, css)?;
    let text = collapse_whitespace(&el.text().collect::<Vec<_>>().join(" "));
    if text.is_empty() {
        None
    } else {
        Some(text)
    }
}

fn extract_meta(document: &Html, attr_name: &str, attr_value: &str) -> Option<String> {
    let selector = Selector::parse("meta").ok()?;
    for el in document.select(&selector) {
        if let Some(val) = el.value().attr(attr_name) {
            if val.eq_ignore_ascii_case(attr_value) {
                if let Some(content) = el.value().attr("content") {
                    let cleaned = collapse_whitespace(content);
                    if !cleaned.is_empty() {
                        return Some(cleaned);
                    }
                }
            }
        }
    }
    None
}

fn extract_canonical(document: &Html, base_url: Option<&Url>) -> Option<String> {
    let selector = Selector::parse("link[rel]").ok()?;
    for el in document.select(&selector) {
        let rel = el.value().attr("rel").unwrap_or("");
        if rel
            .split_whitespace()
            .any(|token| token.eq_ignore_ascii_case("canonical"))
        {
            if let Some(href) = el.value().attr("href") {
                let resolved = resolve_url(base_url, href)?;
                return normalize_url(&resolved).ok().or(Some(resolved));
            }
        }
    }
    None
}

fn extract_robots_directives(document: &Html) -> (bool, bool) {
    let mut noindex = false;
    let mut nofollow = false;

    if let Ok(selector) = Selector::parse("meta[name]") {
        for el in document.select(&selector) {
            let name = el.value().attr("name").unwrap_or("");
            if !name.eq_ignore_ascii_case("robots") {
                continue;
            }
            let content = el.value().attr("content").unwrap_or("");
            for token in content.split(',').map(|s| s.trim().to_ascii_lowercase()) {
                match token.as_str() {
                    "noindex" => noindex = true,
                    "nofollow" => nofollow = true,
                    "none" => {
                        noindex = true;
                        nofollow = true;
                    }
                    _ => {}
                }
            }
        }
    }

    (noindex, nofollow)
}

fn extract_headings(document: &Html) -> Vec<String> {
    let Ok(selector) = Selector::parse("h1, h2, h3") else {
        return Vec::new();
    };

    let mut headings = Vec::new();
    for el in document.select(&selector) {
        let mut buf = String::new();
        collect_clean_text(el, &mut buf, true);
        let cleaned = collapse_whitespace(&buf);
        if !cleaned.is_empty() {
            headings.push(cleaned);
        }
    }
    headings
}

fn extract_main_text(document: &Html) -> String {
    for css in ["main", "article", "body"] {
        if let Ok(selector) = Selector::parse(css) {
            let mut combined = String::new();
            for el in document.select(&selector) {
                collect_clean_text(el, &mut combined, false);
                combined.push(' ');
            }
            let cleaned = collapse_whitespace(&combined);
            if !cleaned.is_empty() {
                return cleaned;
            }
        }
    }

    let mut fallback = String::new();
    collect_clean_text(document.root_element(), &mut fallback, false);
    collapse_whitespace(&fallback)
}

fn collect_clean_text(el: ElementRef<'_>, out: &mut String, allow_inside_boilerplate: bool) {
    let tag = el.value().name();
    if !allow_inside_boilerplate && BOILERPLATE_TAGS.contains(&tag) {
        return;
    }

    let is_block = BLOCK_TAGS.contains(&tag);
    if is_block && !out.is_empty() {
        out.push(' ');
    }

    for child in el.children() {
        match child.value() {
            Node::Text(text) => {
                out.push_str(text);
                out.push(' ');
            }
            Node::Element(_) => {
                if let Some(child_el) = ElementRef::wrap(child) {
                    collect_clean_text(child_el, out, allow_inside_boilerplate);
                }
            }
            _ => {}
        }
    }

    if is_block && !out.is_empty() {
        out.push(' ');
    }
}

fn extract_links(document: &Html, base_url: Option<&Url>) -> (Vec<String>, Vec<String>) {
    let Ok(selector) = Selector::parse("a[href]") else {
        return (Vec::new(), Vec::new());
    };

    let base_host = base_url.and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()));

    let mut internal = Vec::new();
    let mut outbound = Vec::new();
    let mut seen = HashSet::new();

    for el in document.select(&selector) {
        let rel = el.value().attr("rel").unwrap_or("");
        if rel
            .split_whitespace()
            .any(|token| token.eq_ignore_ascii_case("nofollow"))
        {
            continue;
        }

        let Some(raw_href) = el.value().attr("href") else {
            continue;
        };

        let Some(resolved) = resolve_url(base_url, raw_href) else {
            continue;
        };

        let Ok(parsed) = Url::parse(&resolved) else {
            continue;
        };

        if !matches!(parsed.scheme(), "http" | "https") {
            continue;
        }

        let normalized = match normalize_url(&resolved) {
            Ok(n) => n,
            Err(_) => continue,
        };

        if !seen.insert(normalized.clone()) {
            continue;
        }

        let is_internal = match (base_host.as_deref(), parsed.host_str()) {
            (Some(bh), Some(lh)) => lh.eq_ignore_ascii_case(bh),
            _ => false,
        };

        if is_internal {
            if internal.len() < MAX_LINKS_PER_BUCKET {
                internal.push(normalized);
            }
        } else if outbound.len() < MAX_LINKS_PER_BUCKET {
            outbound.push(normalized);
        }
    }

    (internal, outbound)
}

fn resolve_url(base_url: Option<&Url>, raw: &str) -> Option<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }

    if let Some(base) = base_url {
        base.join(trimmed).ok().map(|u| u.to_string())
    } else {
        Url::parse(trimmed).ok().map(|u| u.to_string())
    }
}

fn collapse_whitespace(input: &str) -> String {
    input.split_whitespace().collect::<Vec<_>>().join(" ")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn extracts_metadata_headings_and_strips_boilerplate() {
        let html = r#"
<!doctype html>
<html lang="en">
<head>
  <title>  KRYPT   Search  </title>
  <meta name="description" content="A fast privacy-first search engine.">
  <meta name="author" content="KRYPT Team">
  <meta property="article:published_time" content="2026-01-15T10:00:00Z">
  <meta property="og:image" content="/images/cover.png">
  <link rel="canonical" href="https://example.com/search/">
  <style>.hidden { display: none; }</style>
</head>
<body>
  <header>Site Header Navigation</header>
  <nav>Menu Link One</nav>
  <main>
    <h1>Welcome to KRYPT</h1>
    <p>Private web search built in Rust.</p>
    <h2>Architecture</h2>
    <script>console.log("ignore me");</script>
    <p>Clean HTML extraction removes noise.</p>
  </main>
  <aside>Sidebar Ad</aside>
  <footer>Copyright 2026</footer>
</body>
</html>
"#;

        let page = extract_html(html, "https://example.com/search/?utm_source=test");
        assert_eq!(page.title, "KRYPT Search");
        assert_eq!(
            page.description.as_deref(),
            Some("A fast privacy-first search engine.")
        );
        assert_eq!(page.author.as_deref(), Some("KRYPT Team"));
        assert_eq!(
            page.published_at_raw.as_deref(),
            Some("2026-01-15T10:00:00Z")
        );
        assert_eq!(page.language.as_deref(), Some("en"));
        assert_eq!(
            page.og_image.as_deref(),
            Some("https://example.com/images/cover.png")
        );
        assert_eq!(page.canonical_url.as_deref(), Some("https://example.com/search"));
        assert_eq!(page.headings, vec!["Welcome to KRYPT", "Architecture"]);
        assert!(page.main_text.contains("Private web search built in Rust."));
        assert!(page.main_text.contains("Clean HTML extraction removes noise."));
        assert!(!page.main_text.contains("ignore me"));
        assert!(!page.main_text.contains("Menu Link One"));
        assert!(!page.main_text.contains("Copyright 2026"));
        assert!(!page.main_text.contains("Sidebar Ad"));
        assert!(!page.noindex);
        assert!(!page.nofollow);
    }

    #[test]
    fn parses_meta_robots_noindex_and_nofollow() {
        let html = r#"
<html>
<head>
  <meta name="robots" content="NoIndex, NoFollow">
</head>
<body><p>Hidden page</p></body>
</html>
"#;
        let page = extract_html(html, "https://example.com/private");
        assert!(page.noindex);
        assert!(page.nofollow);
    }

    #[test]
    fn resolves_deduplicates_and_splits_links() {
        let html = r#"
<html>
<body>
  <a href="/about">About</a>
  <a href="/about#section">About Dup</a>
  <a href="https://example.com/docs/intro">Docs</a>
  <a href="https://example.com/skip" rel="nofollow">Skip</a>
  <a href="mailto:test@example.com">Mail</a>
  <a href="javascript:void(0)">JS</a>
  <a href="https://rust-lang.org/">Rust</a>
</body>
</html>
"#;
        let page = extract_html(html, "https://example.com/home");
        assert_eq!(page.internal_links.len(), 2);
        assert!(page.internal_links.iter().any(|u| u.contains("/about")));
        assert!(page.internal_links.iter().any(|u| u.contains("/docs/intro")));
        assert_eq!(page.outbound_links.len(), 1);
        assert!(page.outbound_links[0].contains("rust-lang.org"));
    }

    #[test]
    fn falls_back_to_og_title_and_description() {
        let html = r#"
<html>
<head>
  <meta property="og:title" content="OG Title">
  <meta property="og:description" content="OG Desc">
</head>
<body><p>Body text</p></body>
</html>
"#;
        let page = extract_html(html, "https://example.com/");
        assert_eq!(page.title, "OG Title");
        assert_eq!(page.description.as_deref(), Some("OG Desc"));
        assert_eq!(page.main_text, "Body text");
    }
}
