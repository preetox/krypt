use std::collections::HashSet;
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Mutex;
use std::time::{Instant, SystemTime, UNIX_EPOCH};

use krypt_search_common::{IndexStatus, SearchError, SearchHit, SearchResponse, SearchVertical};
use serde::{Deserialize, Serialize};
use tantivy::collector::{Count, TopDocs};
use tantivy::directory::MmapDirectory;
use tantivy::query::{AllQuery, BooleanQuery, Occur, Query, QueryParser, TermQuery};
use tantivy::schema::{
    Field, IndexRecordOption, Schema, Value, FAST, STORED, STRING, TEXT,
};
use tantivy::snippet::SnippetGenerator;
use tantivy::{Index, IndexReader, IndexWriter, ReloadPolicy, TantivyDocument, Term};

pub const WEB_SCHEMA_VERSION: u32 = 1;

const DISK_WRITER_HEAP_BYTES: usize = 50_000_000;
const MEMORY_WRITER_HEAP_BYTES: usize = 16_000_000;
const MAX_SNIPPET_CHARS: usize = 240;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct WebDocument {
    pub doc_id: String,
    pub url: String,
    pub canonical_url: String,
    pub domain: String,
    pub title: String,
    pub description: String,
    pub content: String,
    pub headings: String,
    pub language: String,
    pub published_at: Option<i64>,
    pub crawled_at_ms: i64,
    pub content_hash: String,
}

#[derive(Clone, Copy)]
struct WebFields {
    doc_id: Field,
    url: Field,
    canonical_url: Field,
    domain: Field,
    title: Field,
    description: Field,
    headings: Field,
    content: Field,
    language: Field,
    content_hash: Field,
    published_at: Field,
    crawled_at_ms: Field,
}

impl WebFields {
    fn build_schema() -> (Schema, Self) {
        let mut builder = Schema::builder();
        let doc_id = builder.add_text_field("doc_id", STRING | STORED);
        let url = builder.add_text_field("url", STRING | STORED);
        let canonical_url = builder.add_text_field("canonical_url", STRING | STORED);
        let domain = builder.add_text_field("domain", STRING | STORED);
        let title = builder.add_text_field("title", TEXT | STORED);
        let description = builder.add_text_field("description", TEXT | STORED);
        let headings = builder.add_text_field("headings", TEXT | STORED);
        let content = builder.add_text_field("content", TEXT | STORED);
        let language = builder.add_text_field("language", STRING | STORED);
        let content_hash = builder.add_text_field("content_hash", STRING | STORED);
        let published_at = builder.add_i64_field("published_at", FAST | STORED);
        let crawled_at_ms = builder.add_i64_field("crawled_at_ms", FAST | STORED);

        let schema = builder.build();
        let fields = Self {
            doc_id,
            url,
            canonical_url,
            domain,
            title,
            description,
            headings,
            content,
            language,
            content_hash,
            published_at,
            crawled_at_ms,
        };
        (schema, fields)
    }

    fn from_schema(schema: &Schema) -> Result<Self, SearchError> {
        let get = |name: &str| {
            schema
                .get_field(name)
                .map_err(|err| SearchError::Index(format!("missing schema field '{name}': {err}")))
        };
        Ok(Self {
            doc_id: get("doc_id")?,
            url: get("url")?,
            canonical_url: get("canonical_url")?,
            domain: get("domain")?,
            title: get("title")?,
            description: get("description")?,
            headings: get("headings")?,
            content: get("content")?,
            language: get("language")?,
            content_hash: get("content_hash")?,
            published_at: get("published_at")?,
            crawled_at_ms: get("crawled_at_ms")?,
        })
    }
}

pub struct WebIndex {
    index: Index,
    reader: IndexReader,
    fields: WebFields,
    index_dir: Option<PathBuf>,
    last_commit_epoch_ms: Mutex<Option<i64>>,
    pending_docs: AtomicU64,
}

impl WebIndex {
    pub fn open(dir: &Path) -> Result<Self, SearchError> {
        fs::create_dir_all(dir)
            .map_err(|err| SearchError::Index(format!("failed to create index dir {}: {err}", dir.display())))?;
        let directory = MmapDirectory::open(dir)
            .map_err(|err| SearchError::Index(format!("failed to open index dir {}: {err}", dir.display())))?;
        let (schema, _) = WebFields::build_schema();
        let index = Index::open_or_create(directory, schema)
            .map_err(|err| SearchError::Index(format!("failed to open or create index: {err}")))?;
        let fields = WebFields::from_schema(&index.schema())?;
        let reader = index
            .reader_builder()
            .reload_policy(ReloadPolicy::Manual)
            .try_into()
            .map_err(|err| SearchError::Index(format!("failed to build index reader: {err}")))?;
        reader
            .reload()
            .map_err(|err| SearchError::Index(format!("failed to reload index reader: {err}")))?;

        Ok(Self {
            index,
            reader,
            fields,
            index_dir: Some(dir.to_path_buf()),
            last_commit_epoch_ms: Mutex::new(None),
            pending_docs: AtomicU64::new(0),
        })
    }

    pub fn open_in_memory() -> Result<Self, SearchError> {
        let (schema, fields) = WebFields::build_schema();
        let index = Index::create_in_ram(schema);
        let reader = index
            .reader_builder()
            .reload_policy(ReloadPolicy::Manual)
            .try_into()
            .map_err(|err| SearchError::Index(format!("failed to build index reader: {err}")))?;
        reader
            .reload()
            .map_err(|err| SearchError::Index(format!("failed to reload index reader: {err}")))?;

        Ok(Self {
            index,
            reader,
            fields,
            index_dir: None,
            last_commit_epoch_ms: Mutex::new(None),
            pending_docs: AtomicU64::new(0),
        })
    }

    pub fn upsert_documents(&self, docs: &[WebDocument]) -> Result<(), SearchError> {
        if docs.is_empty() {
            return Ok(());
        }

        self.pending_docs
            .fetch_add(docs.len() as u64, Ordering::Relaxed);

        let result = (|| -> Result<(), SearchError> {
            let mut writer = self.new_writer()?;
            for doc in docs {
                writer.delete_term(Term::from_field_text(self.fields.doc_id, &doc.doc_id));
                let mut tantivy_doc = TantivyDocument::default();
                tantivy_doc.add_text(self.fields.doc_id, &doc.doc_id);
                tantivy_doc.add_text(self.fields.url, &doc.url);
                tantivy_doc.add_text(self.fields.canonical_url, &doc.canonical_url);
                tantivy_doc.add_text(self.fields.domain, doc.domain.to_ascii_lowercase());
                tantivy_doc.add_text(self.fields.title, &doc.title);
                tantivy_doc.add_text(self.fields.description, &doc.description);
                tantivy_doc.add_text(self.fields.headings, &doc.headings);
                tantivy_doc.add_text(self.fields.content, &doc.content);
                tantivy_doc.add_text(self.fields.language, &doc.language);
                tantivy_doc.add_text(self.fields.content_hash, &doc.content_hash);
                if let Some(published_at) = doc.published_at {
                    tantivy_doc.add_i64(self.fields.published_at, published_at);
                }
                tantivy_doc.add_i64(self.fields.crawled_at_ms, doc.crawled_at_ms);
                writer
                    .add_document(tantivy_doc)
                    .map_err(|err| SearchError::Index(format!("failed to add document: {err}")))?;
            }
            writer
                .commit()
                .map_err(|err| SearchError::Index(format!("failed to commit index: {err}")))?;
            self.reader
                .reload()
                .map_err(|err| SearchError::Index(format!("failed to reload reader: {err}")))?;
            self.set_last_commit(now_epoch_ms());
            Ok(())
        })();

        self.pending_docs
            .fetch_sub(docs.len() as u64, Ordering::Relaxed);
        result
    }

    pub fn delete_by_doc_id(&self, doc_id: &str) -> Result<(), SearchError> {
        let mut writer = self.new_writer()?;
        writer.delete_term(Term::from_field_text(self.fields.doc_id, doc_id));
        writer
            .commit()
            .map_err(|err| SearchError::Index(format!("failed to commit delete: {err}")))?;
        self.reader
            .reload()
            .map_err(|err| SearchError::Index(format!("failed to reload reader: {err}")))?;
        self.set_last_commit(now_epoch_ms());
        Ok(())
    }

    pub fn search(
        &self,
        query_text: &str,
        domain_filter: Option<&str>,
        limit: usize,
        offset: usize,
    ) -> Result<SearchResponse, SearchError> {
        let start = Instant::now();
        let trimmed = query_text.trim();
        if trimmed.is_empty() || limit == 0 {
            return Ok(SearchResponse {
                query: query_text.to_string(),
                vertical: SearchVertical::Web.as_str().to_string(),
                results: Vec::new(),
                next_cursor: None,
                estimated_total: Some(0),
                search_time_ms: start.elapsed().as_millis() as u64,
            });
        }

        let mut query_parser = QueryParser::for_index(
            &self.index,
            vec![
                self.fields.title,
                self.fields.headings,
                self.fields.description,
                self.fields.content,
            ],
        );
        query_parser.set_field_boost(self.fields.title, 4.0);
        query_parser.set_field_boost(self.fields.headings, 2.5);
        query_parser.set_field_boost(self.fields.description, 2.0);
        query_parser.set_field_boost(self.fields.content, 1.0);

        let (user_query, _errors) = query_parser.parse_query_lenient(trimmed);

        let final_query: Box<dyn Query> = match domain_filter.map(str::trim).filter(|d| !d.is_empty()) {
            Some(domain) => {
                let domain_term = Term::from_field_text(self.fields.domain, &domain.to_ascii_lowercase());
                let domain_query = TermQuery::new(domain_term, IndexRecordOption::Basic);
                Box::new(BooleanQuery::new(vec![
                    (Occur::Must, user_query),
                    (Occur::Must, Box::new(domain_query)),
                ]))
            }
            None => user_query,
        };

        let searcher = self.reader.searcher();
        let (top_docs, total_count) = searcher
            .search(
                &*final_query,
                &(TopDocs::with_limit(limit).and_offset(offset).order_by_score(), Count),
            )
            .map_err(|err| SearchError::Index(format!("search execution failed: {err}")))?;

        let snippet_gen = SnippetGenerator::create(&searcher, &*final_query, self.fields.content)
            .ok()
            .map(|mut gen| {
                gen.set_max_num_chars(MAX_SNIPPET_CHARS);
                gen
            });

        let query_terms: Vec<String> = trimmed
            .split_whitespace()
            .map(|t| t.to_ascii_lowercase())
            .filter(|t| !t.is_empty())
            .collect();

        let mut results = Vec::with_capacity(top_docs.len());
        for (score, doc_address) in top_docs {
            let retrieved: TantivyDocument = searcher
                .doc(doc_address)
                .map_err(|err| SearchError::Index(format!("failed to load document: {err}")))?;

            let doc_id = first_text(&retrieved, self.fields.doc_id);
            let url = first_text(&retrieved, self.fields.url);
            let canonical_url = first_text(&retrieved, self.fields.canonical_url);
            let domain = first_text(&retrieved, self.fields.domain);
            let title = first_text(&retrieved, self.fields.title);
            let description = first_text(&retrieved, self.fields.description);
            let content = first_text(&retrieved, self.fields.content);
            let published_at = retrieved
                .get_first(self.fields.published_at)
                .and_then(|v| v.as_i64());

            let snippet = build_plain_text_snippet(
                snippet_gen.as_ref(),
                &retrieved,
                &description,
                &content,
                &query_terms,
            );

            results.push(SearchHit {
                doc_id,
                url,
                canonical_url,
                domain,
                title,
                snippet,
                published_at,
                score,
            });
        }

        let next_offset = offset.saturating_add(results.len());
        let next_cursor = if !results.is_empty() && next_offset < total_count {
            Some(next_offset.to_string())
        } else {
            None
        };

        Ok(SearchResponse {
            query: query_text.to_string(),
            vertical: SearchVertical::Web.as_str().to_string(),
            results,
            next_cursor,
            estimated_total: Some(total_count),
            search_time_ms: start.elapsed().as_millis() as u64,
        })
    }

    pub fn suggest(&self, prefix: &str, limit: usize) -> Result<Vec<String>, SearchError> {
        let normalized_prefix = prefix.trim().to_ascii_lowercase();
        if normalized_prefix.is_empty() || limit == 0 {
            return Ok(Vec::new());
        }

        let searcher = self.reader.searcher();
        let total_docs = searcher.num_docs() as usize;
        if total_docs == 0 {
            return Ok(Vec::new());
        }

        let docs = searcher
            .search(&AllQuery, &TopDocs::with_limit(total_docs.min(5_000)).order_by_score())
            .map_err(|err| SearchError::Index(format!("suggest scan failed: {err}")))?;

        let mut seen = HashSet::new();
        let mut suggestions = Vec::new();
        for (_score, addr) in docs {
            let doc: TantivyDocument = searcher
                .doc(addr)
                .map_err(|err| SearchError::Index(format!("failed to load doc for suggest: {err}")))?;
            let title = first_text(&doc, self.fields.title);
            let title_trimmed = title.trim();
            if title_trimmed.is_empty() {
                continue;
            }
            let title_lower = title_trimmed.to_ascii_lowercase();
            let matches_prefix = title_lower.starts_with(&normalized_prefix)
                || title_lower
                    .split_whitespace()
                    .any(|word| word.starts_with(&normalized_prefix));
            if matches_prefix && seen.insert(title_lower) {
                suggestions.push(title_trimmed.to_string());
                if suggestions.len() >= limit {
                    break;
                }
            }
        }

        suggestions.sort_by(|a, b| {
            let a_starts = a.to_ascii_lowercase().starts_with(&normalized_prefix);
            let b_starts = b.to_ascii_lowercase().starts_with(&normalized_prefix);
            b_starts.cmp(&a_starts).then_with(|| a.len().cmp(&b.len()))
        });
        suggestions.truncate(limit);
        Ok(suggestions)
    }

    pub fn status(&self) -> Result<IndexStatus, SearchError> {
        let searcher = self.reader.searcher();
        let document_count = searcher.num_docs();
        let index_size_bytes = match &self.index_dir {
            Some(dir) => dir_size_bytes(dir),
            None => 0,
        };
        let last_commit_epoch_ms = *self
            .last_commit_epoch_ms
            .lock()
            .map_err(|_| SearchError::Index("last_commit_epoch_ms lock poisoned".to_string()))?;

        Ok(IndexStatus {
            vertical: SearchVertical::Web.as_str().to_string(),
            schema_version: WEB_SCHEMA_VERSION,
            document_count,
            index_size_bytes,
            last_commit_epoch_ms,
            pending_docs: self.pending_docs.load(Ordering::Relaxed),
        })
    }

    fn new_writer(&self) -> Result<IndexWriter, SearchError> {
        let heap = if self.index_dir.is_some() {
            DISK_WRITER_HEAP_BYTES
        } else {
            MEMORY_WRITER_HEAP_BYTES
        };
        self.index
            .writer(heap)
            .map_err(|err| SearchError::Index(format!("failed to open index writer: {err}")))
    }

    fn set_last_commit(&self, epoch_ms: i64) {
        if let Ok(mut guard) = self.last_commit_epoch_ms.lock() {
            *guard = Some(epoch_ms);
        }
    }
}

fn first_text(doc: &TantivyDocument, field: Field) -> String {
    doc.get_first(field)
        .and_then(|v| v.as_str())
        .unwrap_or_default()
        .to_string()
}

fn build_plain_text_snippet(
    snippet_gen: Option<&SnippetGenerator>,
    doc: &TantivyDocument,
    description: &str,
    content: &str,
    query_terms: &[String],
) -> String {
    if let Some(gen) = snippet_gen {
        let fragment = gen.snippet_from_doc(doc).fragment().to_string();
        let cleaned = normalize_plain_text(&fragment);
        if !cleaned.is_empty() {
            return truncate_chars(&cleaned, MAX_SNIPPET_CHARS);
        }
    }

    let desc_cleaned = normalize_plain_text(description);
    if !desc_cleaned.is_empty() {
        return truncate_chars(&desc_cleaned, MAX_SNIPPET_CHARS);
    }

    let content_cleaned = normalize_plain_text(content);
    if content_cleaned.is_empty() {
        return String::new();
    }

    excerpt_around_terms(&content_cleaned, query_terms, MAX_SNIPPET_CHARS)
}

fn normalize_plain_text(raw: &str) -> String {
    // Strip any accidental angle-bracket markup so snippets are always plain text.
    let mut stripped = String::with_capacity(raw.len());
    let mut in_tag = false;
    for ch in raw.chars() {
        match ch {
            '<' => in_tag = true,
            '>' => {
                in_tag = false;
                stripped.push(' ');
            }
            _ if !in_tag => stripped.push(ch),
            _ => {}
        }
    }

    stripped.split_whitespace().collect::<Vec<_>>().join(" ")
}

fn excerpt_around_terms(text: &str, terms: &[String], max_chars: usize) -> String {
    let lower = text.to_ascii_lowercase();
    let match_pos = terms.iter().find_map(|term| lower.find(term));
    let Some(byte_pos) = match_pos else {
        return truncate_chars(text, max_chars);
    };

    let char_pos = text[..byte_pos].chars().count();
    let total_chars = text.chars().count();
    let half = max_chars / 2;
    let start_char = char_pos.saturating_sub(half);
    let end_char = (start_char + max_chars).min(total_chars);

    let slice: String = text
        .chars()
        .skip(start_char)
        .take(end_char - start_char)
        .collect();
    if start_char > 0 {
        format!("…{}", slice.trim())
    } else if end_char < total_chars {
        format!("{}…", slice.trim())
    } else {
        slice.trim().to_string()
    }
}

fn truncate_chars(text: &str, max_chars: usize) -> String {
    if text.chars().count() <= max_chars {
        return text.to_string();
    }
    let truncated: String = text.chars().take(max_chars).collect();
    format!("{}…", truncated.trim_end())
}

fn dir_size_bytes(dir: &Path) -> u64 {
    let Ok(entries) = fs::read_dir(dir) else {
        return 0;
    };
    let mut total = 0_u64;
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() {
            total = total.saturating_add(dir_size_bytes(&path));
        } else if let Ok(meta) = entry.metadata() {
            total = total.saturating_add(meta.len());
        }
    }
    total
}

fn now_epoch_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_doc(
        doc_id: &str,
        domain: &str,
        title: &str,
        description: &str,
        headings: &str,
        content: &str,
    ) -> WebDocument {
        WebDocument {
            doc_id: doc_id.to_string(),
            url: format!("https://{domain}/{doc_id}"),
            canonical_url: format!("https://{domain}/{doc_id}"),
            domain: domain.to_string(),
            title: title.to_string(),
            description: description.to_string(),
            content: content.to_string(),
            headings: headings.to_string(),
            language: "en".to_string(),
            published_at: Some(1_700_000_000),
            crawled_at_ms: 1_700_000_123_000,
            content_hash: format!("hash-{doc_id}"),
        }
    }

    #[test]
    fn empty_or_whitespace_query_returns_empty_response() {
        let index = WebIndex::open_in_memory().unwrap();
        let resp = index.search("   ", None, 10, 0).unwrap();
        assert_eq!(resp.vertical, "web");
        assert!(resp.results.is_empty());
        assert_eq!(resp.estimated_total, Some(0));
        assert!(resp.next_cursor.is_none());
    }

    #[test]
    fn indexes_searches_and_boosts_title_matches() {
        let index = WebIndex::open_in_memory().unwrap();
        let body_only = sample_doc(
            "d1",
            "example.com",
            "General Programming Notes",
            "Notes about compilers and tooling",
            "Overview",
            "This page briefly mentions tantivy once in the body text.",
        );
        let title_hit = sample_doc(
            "d2",
            "example.org",
            "Tantivy Full Text Search Guide",
            "Learn how tantivy indexes documents",
            "Getting Started with Tantivy",
            "Fast Rust search engine library using BM25 scoring.",
        );
        index.upsert_documents(&[body_only, title_hit]).unwrap();

        let resp = index.search("tantivy", None, 10, 0).unwrap();
        assert_eq!(resp.results.len(), 2);
        assert_eq!(resp.results[0].doc_id, "d2");
        assert_eq!(resp.results[0].domain, "example.org");
        assert!(resp.results[0].score >= resp.results[1].score);
        assert_eq!(resp.estimated_total, Some(2));
        assert!(resp.next_cursor.is_none());
    }

    #[test]
    fn upsert_replaces_existing_document_and_delete_removes_it() {
        let index = WebIndex::open_in_memory().unwrap();
        let original = sample_doc(
            "doc-1",
            "docs.rs",
            "Alpha Release Notes",
            "Old description",
            "Intro",
            "Old unique token obsoleteword",
        );
        index.upsert_documents(&[original]).unwrap();
        assert_eq!(index.status().unwrap().document_count, 1);

        let updated = sample_doc(
            "doc-1",
            "docs.rs",
            "Beta Release Notes",
            "Updated description",
            "Highlights",
            "Fresh unique token modernizedword",
        );
        index.upsert_documents(&[updated]).unwrap();
        assert_eq!(index.status().unwrap().document_count, 1);
        assert!(index.search("obsoleteword", None, 10, 0).unwrap().results.is_empty());
        assert_eq!(index.search("modernizedword", None, 10, 0).unwrap().results.len(), 1);

        index.delete_by_doc_id("doc-1").unwrap();
        assert_eq!(index.status().unwrap().document_count, 0);
        assert!(index.search("modernizedword", None, 10, 0).unwrap().results.is_empty());
    }

    #[test]
    fn filters_by_domain_and_paginates_with_cursor() {
        let index = WebIndex::open_in_memory().unwrap();
        let docs = vec![
            sample_doc("1", "rust-lang.org", "Rust Guide One", "d", "h", "rust search engine"),
            sample_doc("2", "rust-lang.org", "Rust Guide Two", "d", "h", "rust search index"),
            sample_doc("3", "other.test", "Rust Guide Three", "d", "h", "rust search api"),
        ];
        index.upsert_documents(&docs).unwrap();

        let filtered = index.search("rust", Some("RUST-LANG.ORG"), 1, 0).unwrap();
        assert_eq!(filtered.results.len(), 1);
        assert_eq!(filtered.estimated_total, Some(2));
        assert_eq!(filtered.next_cursor.as_deref(), Some("1"));

        let page_two = index.search("rust", Some("rust-lang.org"), 1, 1).unwrap();
        assert_eq!(page_two.results.len(), 1);
        assert!(page_two.next_cursor.is_none());
    }

    #[test]
    fn generates_plain_text_snippets_without_raw_html() {
        let index = WebIndex::open_in_memory().unwrap();
        let doc = sample_doc(
            "s1",
            "example.com",
            "Snippet Safety",
            "",
            "Header",
            "A clean excerpt mentioning <script>alert(1)</script> tantivy ranking and BM25.",
        );
        index.upsert_documents(&[doc]).unwrap();

        let resp = index.search("tantivy", None, 5, 0).unwrap();
        assert_eq!(resp.results.len(), 1);
        let snippet = &resp.results[0].snippet;
        assert!(!snippet.is_empty());
        assert!(!snippet.contains('<'));
        assert!(!snippet.contains('>'));
    }

    #[test]
    fn suggests_real_indexed_title_prefixes() {
        let index = WebIndex::open_in_memory().unwrap();
        let docs = vec![
            sample_doc("1", "a.test", "Rust Search Architecture", "d", "h", "c"),
            sample_doc("2", "b.test", "Rust Language Book", "d", "h", "c"),
            sample_doc("3", "c.test", "Rust Search Architecture", "d", "h", "c"),
            sample_doc("4", "d.test", "Python Data Guide", "d", "h", "c"),
        ];
        index.upsert_documents(&docs).unwrap();

        let suggestions = index.suggest("rus", 6).unwrap();
        assert_eq!(suggestions.len(), 2);
        assert!(suggestions.iter().all(|s| s.to_ascii_lowercase().starts_with("rus")));
        assert!(index.suggest("   ", 6).unwrap().is_empty());
    }

    #[test]
    fn status_reports_real_counts_and_schema_version() {
        let index = WebIndex::open_in_memory().unwrap();
        let initial = index.status().unwrap();
        assert_eq!(initial.vertical, "web");
        assert_eq!(initial.schema_version, WEB_SCHEMA_VERSION);
        assert_eq!(initial.document_count, 0);
        assert_eq!(initial.index_size_bytes, 0);
        assert!(initial.last_commit_epoch_ms.is_none());

        index
            .upsert_documents(&[sample_doc("1", "a.test", "Hello", "d", "h", "world")])
            .unwrap();
        let after = index.status().unwrap();
        assert_eq!(after.document_count, 1);
        assert!(after.last_commit_epoch_ms.is_some());
        assert_eq!(after.pending_docs, 0);
    }
}
