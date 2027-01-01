use std::fs;
use std::ops::Bound;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Mutex;
use std::time::{Instant, SystemTime, UNIX_EPOCH};

use krypt_search_common::{IndexStatus, SearchError, SearchHit, SearchResponse, SearchVertical};
use serde::{Deserialize, Serialize};
use tantivy::collector::{Count, TopDocs};
use tantivy::directory::MmapDirectory;
use tantivy::index::SegmentReader;
use tantivy::query::{BooleanQuery, Occur, Query, QueryParser, RangeQuery, TermQuery};
use tantivy::schema::{Field, IndexRecordOption, Schema, Value, FAST, STORED, STRING, TEXT};
use tantivy::{DocId, Index, IndexReader, IndexWriter, ReloadPolicy, Score, TantivyDocument, Term};

pub const NEWS_SCHEMA_VERSION: u32 = 1;

const DISK_WRITER_HEAP_BYTES: usize = 50_000_000;
const MEMORY_WRITER_HEAP_BYTES: usize = 16_000_000;
const MAX_SNIPPET_CHARS: usize = 240;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct NewsDocument {
    pub doc_id: String,
    pub url: String,
    pub canonical_url: String,
    pub domain: String,
    pub publisher: String,
    pub author: Option<String>,
    pub headline: String,
    pub description: String,
    pub body: String,
    pub language: String,
    pub category: String,
    pub published_at: i64,
    pub updated_at: Option<i64>,
    pub crawled_at_ms: i64,
}

#[derive(Clone, Copy)]
struct NewsFields {
    doc_id: Field,
    url: Field,
    canonical_url: Field,
    domain: Field,
    publisher: Field,
    author: Field,
    headline: Field,
    description: Field,
    body: Field,
    language: Field,
    category: Field,
    published_at: Field,
    updated_at: Field,
    crawled_at_ms: Field,
}

impl NewsFields {
    fn build_schema() -> (Schema, Self) {
        let mut builder = Schema::builder();
        let doc_id = builder.add_text_field("doc_id", STRING | STORED);
        let url = builder.add_text_field("url", STRING | STORED);
        let canonical_url = builder.add_text_field("canonical_url", STRING | STORED);
        let domain = builder.add_text_field("domain", STRING | STORED);
        let publisher = builder.add_text_field("publisher", STRING | STORED);
        let author = builder.add_text_field("author", STRING | STORED);
        let headline = builder.add_text_field("headline", TEXT | STORED);
        let description = builder.add_text_field("description", TEXT | STORED);
        let body = builder.add_text_field("body", TEXT | STORED);
        let language = builder.add_text_field("language", STRING | STORED);
        let category = builder.add_text_field("category", STRING | STORED);
        let published_at = builder.add_i64_field("published_at", FAST | STORED);
        let updated_at = builder.add_i64_field("updated_at", FAST | STORED);
        let crawled_at_ms = builder.add_i64_field("crawled_at_ms", FAST | STORED);

        let schema = builder.build();
        let fields = Self {
            doc_id,
            url,
            canonical_url,
            domain,
            publisher,
            author,
            headline,
            description,
            body,
            language,
            category,
            published_at,
            updated_at,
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
            publisher: get("publisher")?,
            author: get("author")?,
            headline: get("headline")?,
            description: get("description")?,
            body: get("body")?,
            language: get("language")?,
            category: get("category")?,
            published_at: get("published_at")?,
            updated_at: get("updated_at")?,
            crawled_at_ms: get("crawled_at_ms")?,
        })
    }
}

pub struct NewsIndex {
    index: Index,
    reader: IndexReader,
    fields: NewsFields,
    index_dir: Option<PathBuf>,
    last_commit_epoch_ms: Mutex<Option<i64>>,
    pending_docs: AtomicU64,
}

impl NewsIndex {
    pub fn open(dir: &Path) -> Result<Self, SearchError> {
        fs::create_dir_all(dir).map_err(|err| {
            SearchError::Index(format!("failed to create index dir {}: {err}", dir.display()))
        })?;
        let directory = MmapDirectory::open(dir).map_err(|err| {
            SearchError::Index(format!("failed to open index dir {}: {err}", dir.display()))
        })?;
        let (schema, _) = NewsFields::build_schema();
        let index = Index::open_or_create(directory, schema)
            .map_err(|err| SearchError::Index(format!("failed to open or create index: {err}")))?;
        let fields = NewsFields::from_schema(&index.schema())?;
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
        let (schema, fields) = NewsFields::build_schema();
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

    pub fn upsert_documents(&self, docs: &[NewsDocument]) -> Result<(), SearchError> {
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
                tantivy_doc.add_text(self.fields.publisher, doc.publisher.to_ascii_lowercase());
                if let Some(author) = &doc.author {
                    tantivy_doc.add_text(self.fields.author, author);
                }
                tantivy_doc.add_text(self.fields.headline, &doc.headline);
                tantivy_doc.add_text(self.fields.description, &doc.description);
                tantivy_doc.add_text(self.fields.body, &doc.body);
                tantivy_doc.add_text(self.fields.language, &doc.language);
                tantivy_doc.add_text(self.fields.category, &doc.category);
                tantivy_doc.add_i64(self.fields.published_at, doc.published_at);
                if let Some(updated_at) = doc.updated_at {
                    tantivy_doc.add_i64(self.fields.updated_at, updated_at);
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

    pub fn search(
        &self,
        query: &str,
        publisher_filter: Option<&str>,
        published_after: Option<i64>,
        limit: usize,
        offset: usize,
    ) -> Result<SearchResponse, SearchError> {
        let start = Instant::now();
        let trimmed = query.trim();
        if trimmed.is_empty() || limit == 0 {
            return Ok(SearchResponse {
                query: query.to_string(),
                vertical: SearchVertical::News.as_str().to_string(),
                results: Vec::new(),
                next_cursor: None,
                estimated_total: Some(0),
                search_time_ms: start.elapsed().as_millis() as u64,
            });
        }

        let mut query_parser = QueryParser::for_index(
            &self.index,
            vec![self.fields.headline, self.fields.description, self.fields.body],
        );
        query_parser.set_field_boost(self.fields.headline, 4.0);
        query_parser.set_field_boost(self.fields.description, 2.0);
        query_parser.set_field_boost(self.fields.body, 1.0);

        let (user_query, _errors) = query_parser.parse_query_lenient(trimmed);

        let mut clauses: Vec<(Occur, Box<dyn Query>)> = vec![(Occur::Must, user_query)];

        if let Some(publisher) = publisher_filter.map(str::trim).filter(|p| !p.is_empty()) {
            let term = Term::from_field_text(
                self.fields.publisher,
                &publisher.to_ascii_lowercase(),
            );
            clauses.push((
                Occur::Must,
                Box::new(TermQuery::new(term, IndexRecordOption::Basic)),
            ));
        }

        if let Some(after) = published_after {
            let range = RangeQuery::new(
                Bound::Included(Term::from_field_i64(self.fields.published_at, after)),
                Bound::Unbounded,
            );
            clauses.push((Occur::Must, Box::new(range)));
        }

        let final_query: Box<dyn Query> = if clauses.len() == 1 {
            clauses.pop().expect("single clause").1
        } else {
            Box::new(BooleanQuery::new(clauses))
        };

        let now_secs = now_epoch_secs();
        let top_docs_collector = TopDocs::with_limit(limit).and_offset(offset).tweak_score(
            move |segment_reader: &SegmentReader| {
                let published_reader = segment_reader.fast_fields().i64("published_at").ok();
                move |doc_id: DocId, original_score: Score| -> Score {
                    let published_at = published_reader
                        .as_ref()
                        .and_then(|col| col.first(doc_id))
                        .unwrap_or(0);
                    original_score + freshness_bonus(published_at, now_secs)
                }
            },
        );

        let searcher = self.reader.searcher();
        let (top_docs, total_count) = searcher
            .search(&*final_query, &(top_docs_collector, Count))
            .map_err(|err| SearchError::Index(format!("search execution failed: {err}")))?;

        let mut results = Vec::with_capacity(top_docs.len());
        for (score, doc_address) in top_docs {
            let retrieved: TantivyDocument = searcher
                .doc(doc_address)
                .map_err(|err| SearchError::Index(format!("failed to load document: {err}")))?;

            let doc_id = first_text(&retrieved, self.fields.doc_id);
            let url = first_text(&retrieved, self.fields.url);
            let canonical_url = first_text(&retrieved, self.fields.canonical_url);
            let domain = first_text(&retrieved, self.fields.domain);
            let headline = first_text(&retrieved, self.fields.headline);
            let description = first_text(&retrieved, self.fields.description);
            let body = first_text(&retrieved, self.fields.body);
            // Strictly read published_at; never fall back to crawled_at_ms.
            let published_at = retrieved
                .get_first(self.fields.published_at)
                .and_then(|v| v.as_i64());

            let snippet_source = if !description.trim().is_empty() {
                description
            } else {
                body
            };

            results.push(SearchHit {
                doc_id,
                url,
                canonical_url,
                domain,
                title: headline,
                snippet: truncate_chars(snippet_source.trim(), MAX_SNIPPET_CHARS),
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
            query: query.to_string(),
            vertical: SearchVertical::News.as_str().to_string(),
            results,
            next_cursor,
            estimated_total: Some(total_count),
            search_time_ms: start.elapsed().as_millis() as u64,
        })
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
            vertical: SearchVertical::News.as_str().to_string(),
            schema_version: NEWS_SCHEMA_VERSION,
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

/// Computes a gentle, strictly monotonic freshness bonus in `(0.0, 0.5]` for
/// positive publication timestamps without suppressing highly relevant results.
fn freshness_bonus(published_at: i64, now_epoch_secs: i64) -> f32 {
    if published_at <= 0 {
        return 0.0;
    }
    let age_secs = (now_epoch_secs - published_at).max(0) as f64;
    let age_days = age_secs / 86_400.0;
    (0.5 / (1.0 + age_days / 30.0)) as f32
}

fn first_text(doc: &TantivyDocument, field: Field) -> String {
    doc.get_first(field)
        .and_then(|v| v.as_str())
        .unwrap_or_default()
        .to_string()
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

fn now_epoch_secs() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0)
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

    fn sample_article(
        doc_id: &str,
        publisher: &str,
        headline: &str,
        published_at: i64,
        crawled_at_ms: i64,
    ) -> NewsDocument {
        NewsDocument {
            doc_id: doc_id.to_string(),
            url: format!("https://{publisher}.test/news/{doc_id}"),
            canonical_url: format!("https://{publisher}.test/news/{doc_id}"),
            domain: format!("{publisher}.test"),
            publisher: publisher.to_string(),
            author: Some("Staff Reporter".to_string()),
            headline: headline.to_string(),
            description: "Summary of the quarterly search infrastructure update.".to_string(),
            body: "Full article body covering indexing speed and reliability.".to_string(),
            language: "en".to_string(),
            category: "technology".to_string(),
            published_at,
            updated_at: None,
            crawled_at_ms,
        }
    }

    #[test]
    fn freshness_bonus_prefers_newer_article_and_preserves_published_at() {
        let index = NewsIndex::open_in_memory().unwrap();
        let now_secs = now_epoch_secs();
        let older_pub = now_secs - 86_400 * 90;
        let newer_pub = now_secs - 86_400;
        let crawl_ms = (now_secs + 3_600) * 1_000;

        let older = sample_article(
            "old-1",
            "dailywire",
            "Quantum Search Breakthrough",
            older_pub,
            crawl_ms,
        );
        let newer = sample_article(
            "new-1",
            "dailywire",
            "Quantum Search Breakthrough",
            newer_pub,
            crawl_ms,
        );
        index.upsert_documents(&[older, newer]).unwrap();

        let resp = index.search("quantum", None, None, 10, 0).unwrap();
        assert_eq!(resp.vertical, "news");
        assert_eq!(resp.results.len(), 2);
        assert_eq!(resp.results[0].doc_id, "new-1");
        assert!(resp.results[0].score > resp.results[1].score);
        assert_eq!(resp.results[0].published_at, Some(newer_pub));
        assert_eq!(resp.results[1].published_at, Some(older_pub));
        assert_ne!(resp.results[0].published_at, Some(crawl_ms));
    }

    #[test]
    fn filters_by_publisher_and_published_after() {
        let index = NewsIndex::open_in_memory().unwrap();
        let cutoff = 1_750_000_000_i64;
        let docs = vec![
            sample_article("a1", "reuters", "Rust Release Update", cutoff - 10_000, 1_800_000_000_000),
            sample_article("a2", "reuters", "Rust Release Update", cutoff + 10_000, 1_800_000_000_000),
            sample_article("a3", "apnews", "Rust Release Update", cutoff + 20_000, 1_800_000_000_000),
        ];
        index.upsert_documents(&docs).unwrap();

        let filtered = index
            .search("rust", Some("REUTERS"), Some(cutoff), 10, 0)
            .unwrap();
        assert_eq!(filtered.results.len(), 1);
        assert_eq!(filtered.results[0].doc_id, "a2");
        assert_eq!(filtered.results[0].published_at, Some(cutoff + 10_000));
        assert_eq!(filtered.estimated_total, Some(1));
        assert_eq!(index.status().unwrap().document_count, 3);
    }
}
