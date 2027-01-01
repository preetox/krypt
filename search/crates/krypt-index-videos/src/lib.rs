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
use tantivy::query::{BooleanQuery, Occur, Query, QueryParser, RangeQuery, TermQuery};
use tantivy::schema::{Field, IndexRecordOption, Schema, Value, FAST, STORED, STRING, TEXT};
use tantivy::{Index, IndexReader, IndexWriter, ReloadPolicy, TantivyDocument, Term};

pub const VIDEOS_SCHEMA_VERSION: u32 = 1;

const DISK_WRITER_HEAP_BYTES: usize = 50_000_000;
const MEMORY_WRITER_HEAP_BYTES: usize = 16_000_000;
const MAX_SNIPPET_CHARS: usize = 240;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct VideoDocument {
    pub doc_id: String,
    pub source_url: String,
    pub source_page_url: String,
    pub domain: String,
    pub title: String,
    pub description: String,
    pub creator: String,
    pub publisher: String,
    pub duration_secs: Option<u32>,
    pub thumbnail_url: Option<String>,
    pub language: String,
    pub published_at: Option<i64>,
    pub indexed_at_ms: i64,
}

#[derive(Clone, Copy)]
struct VideoFields {
    doc_id: Field,
    source_url: Field,
    source_page_url: Field,
    domain: Field,
    title: Field,
    description: Field,
    creator: Field,
    publisher: Field,
    duration_secs: Field,
    thumbnail_url: Field,
    language: Field,
    published_at: Field,
    indexed_at_ms: Field,
}

impl VideoFields {
    fn build_schema() -> (Schema, Self) {
        let mut builder = Schema::builder();
        let doc_id = builder.add_text_field("doc_id", STRING | STORED);
        let source_url = builder.add_text_field("source_url", STRING | STORED);
        let source_page_url = builder.add_text_field("source_page_url", STRING | STORED);
        let domain = builder.add_text_field("domain", STRING | STORED);
        let title = builder.add_text_field("title", TEXT | STORED);
        let description = builder.add_text_field("description", TEXT | STORED);
        let creator = builder.add_text_field("creator", TEXT | STORED);
        let publisher = builder.add_text_field("publisher", STRING | STORED);
        let duration_secs = builder.add_u64_field("duration_secs", FAST | STORED);
        let thumbnail_url = builder.add_text_field("thumbnail_url", STRING | STORED);
        let language = builder.add_text_field("language", STRING | STORED);
        let published_at = builder.add_i64_field("published_at", FAST | STORED);
        let indexed_at_ms = builder.add_i64_field("indexed_at_ms", FAST | STORED);

        let schema = builder.build();
        let fields = Self {
            doc_id,
            source_url,
            source_page_url,
            domain,
            title,
            description,
            creator,
            publisher,
            duration_secs,
            thumbnail_url,
            language,
            published_at,
            indexed_at_ms,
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
            source_url: get("source_url")?,
            source_page_url: get("source_page_url")?,
            domain: get("domain")?,
            title: get("title")?,
            description: get("description")?,
            creator: get("creator")?,
            publisher: get("publisher")?,
            duration_secs: get("duration_secs")?,
            thumbnail_url: get("thumbnail_url")?,
            language: get("language")?,
            published_at: get("published_at")?,
            indexed_at_ms: get("indexed_at_ms")?,
        })
    }
}

pub struct VideoIndex {
    index: Index,
    reader: IndexReader,
    fields: VideoFields,
    index_dir: Option<PathBuf>,
    last_commit_epoch_ms: Mutex<Option<i64>>,
    pending_docs: AtomicU64,
}

impl VideoIndex {
    pub fn open(dir: &Path) -> Result<Self, SearchError> {
        fs::create_dir_all(dir).map_err(|err| {
            SearchError::Index(format!("failed to create index dir {}: {err}", dir.display()))
        })?;
        let directory = MmapDirectory::open(dir).map_err(|err| {
            SearchError::Index(format!("failed to open index dir {}: {err}", dir.display()))
        })?;
        let (schema, _) = VideoFields::build_schema();
        let index = Index::open_or_create(directory, schema)
            .map_err(|err| SearchError::Index(format!("failed to open or create index: {err}")))?;
        let fields = VideoFields::from_schema(&index.schema())?;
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
        let (schema, fields) = VideoFields::build_schema();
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

    pub fn upsert_documents(&self, docs: &[VideoDocument]) -> Result<(), SearchError> {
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
                tantivy_doc.add_text(self.fields.source_url, &doc.source_url);
                tantivy_doc.add_text(self.fields.source_page_url, &doc.source_page_url);
                tantivy_doc.add_text(self.fields.domain, doc.domain.to_ascii_lowercase());
                tantivy_doc.add_text(self.fields.title, &doc.title);
                tantivy_doc.add_text(self.fields.description, &doc.description);
                tantivy_doc.add_text(self.fields.creator, &doc.creator);
                tantivy_doc.add_text(self.fields.publisher, &doc.publisher);
                if let Some(duration_secs) = doc.duration_secs {
                    tantivy_doc.add_u64(self.fields.duration_secs, u64::from(duration_secs));
                }
                if let Some(thumbnail_url) = &doc.thumbnail_url {
                    tantivy_doc.add_text(self.fields.thumbnail_url, thumbnail_url);
                }
                tantivy_doc.add_text(self.fields.language, &doc.language);
                if let Some(published_at) = doc.published_at {
                    tantivy_doc.add_i64(self.fields.published_at, published_at);
                }
                tantivy_doc.add_i64(self.fields.indexed_at_ms, doc.indexed_at_ms);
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
        domain_filter: Option<&str>,
        max_duration_secs: Option<u32>,
        limit: usize,
        offset: usize,
    ) -> Result<SearchResponse, SearchError> {
        let start = Instant::now();
        let trimmed = query.trim();
        if trimmed.is_empty() || limit == 0 {
            return Ok(SearchResponse {
                query: query.to_string(),
                vertical: SearchVertical::Videos.as_str().to_string(),
                results: Vec::new(),
                next_cursor: None,
                estimated_total: Some(0),
                search_time_ms: start.elapsed().as_millis() as u64,
            });
        }

        let mut query_parser = QueryParser::for_index(
            &self.index,
            vec![self.fields.title, self.fields.creator, self.fields.description],
        );
        query_parser.set_field_boost(self.fields.title, 4.0);
        query_parser.set_field_boost(self.fields.creator, 2.0);
        query_parser.set_field_boost(self.fields.description, 1.5);

        let (user_query, _errors) = query_parser.parse_query_lenient(trimmed);

        let mut clauses: Vec<(Occur, Box<dyn Query>)> = vec![(Occur::Must, user_query)];

        if let Some(domain) = domain_filter.map(str::trim).filter(|d| !d.is_empty()) {
            let term = Term::from_field_text(self.fields.domain, &domain.to_ascii_lowercase());
            clauses.push((
                Occur::Must,
                Box::new(TermQuery::new(term, IndexRecordOption::Basic)),
            ));
        }

        if let Some(max_secs) = max_duration_secs {
            let range = RangeQuery::new(
                Bound::Included(Term::from_field_u64(self.fields.duration_secs, 0)),
                Bound::Included(Term::from_field_u64(
                    self.fields.duration_secs,
                    u64::from(max_secs),
                )),
            );
            clauses.push((Occur::Must, Box::new(range)));
        }

        let final_query: Box<dyn Query> = if clauses.len() == 1 {
            clauses.pop().expect("single clause").1
        } else {
            Box::new(BooleanQuery::new(clauses))
        };

        let searcher = self.reader.searcher();
        let (top_docs, total_count) = searcher
            .search(
                &*final_query,
                &(TopDocs::with_limit(limit).and_offset(offset).order_by_score(), Count),
            )
            .map_err(|err| SearchError::Index(format!("search execution failed: {err}")))?;

        let mut results = Vec::with_capacity(top_docs.len());
        for (score, doc_address) in top_docs {
            let retrieved: TantivyDocument = searcher
                .doc(doc_address)
                .map_err(|err| SearchError::Index(format!("failed to load document: {err}")))?;

            let doc_id = first_text(&retrieved, self.fields.doc_id);
            let source_url = first_text(&retrieved, self.fields.source_url);
            let source_page_url = first_text(&retrieved, self.fields.source_page_url);
            let domain = first_text(&retrieved, self.fields.domain);
            let title = first_text(&retrieved, self.fields.title);
            let description = first_text(&retrieved, self.fields.description);
            let published_at = retrieved
                .get_first(self.fields.published_at)
                .and_then(|v| v.as_i64());

            results.push(SearchHit {
                doc_id,
                url: source_url,
                canonical_url: source_page_url,
                domain,
                title,
                snippet: truncate_chars(description.trim(), MAX_SNIPPET_CHARS),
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
            vertical: SearchVertical::Videos.as_str().to_string(),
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
            vertical: SearchVertical::Videos.as_str().to_string(),
            schema_version: VIDEOS_SCHEMA_VERSION,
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

    fn sample_video(
        doc_id: &str,
        domain: &str,
        title: &str,
        creator: &str,
        description: &str,
        duration_secs: Option<u32>,
    ) -> VideoDocument {
        VideoDocument {
            doc_id: doc_id.to_string(),
            source_url: format!("https://{domain}/watch/{doc_id}"),
            source_page_url: format!("https://{domain}/watch/{doc_id}"),
            domain: domain.to_string(),
            title: title.to_string(),
            description: description.to_string(),
            creator: creator.to_string(),
            publisher: "Example Studio".to_string(),
            duration_secs,
            thumbnail_url: Some(format!("https://{domain}/thumb/{doc_id}.jpg")),
            language: "en".to_string(),
            published_at: Some(1_700_000_000),
            indexed_at_ms: 1_700_000_000_000,
        }
    }

    #[test]
    fn indexes_searches_and_matches_creator() {
        let index = VideoIndex::open_in_memory().unwrap();
        let initial = index.status().unwrap();
        assert_eq!(initial.vertical, "videos");
        assert_eq!(initial.schema_version, VIDEOS_SCHEMA_VERSION);
        assert_eq!(initial.document_count, 0);

        let desc_only = sample_video(
            "vid-1",
            "videos.test",
            "Intro to Search",
            "Alice Smith",
            "References talks by Jon Gjengset on systems programming.",
            Some(600),
        );
        let creator_hit = sample_video(
            "vid-2",
            "talks.test",
            "Crust of Rust",
            "Jon Gjengset",
            "Deep dive into Rust internals.",
            Some(3600),
        );
        index.upsert_documents(&[desc_only, creator_hit]).unwrap();

        let resp = index.search("gjengset", None, None, 10, 0).unwrap();
        assert_eq!(resp.vertical, "videos");
        assert_eq!(resp.results.len(), 2);
        assert_eq!(resp.results[0].doc_id, "vid-2");
        assert_eq!(resp.estimated_total, Some(2));
        assert!(resp.next_cursor.is_none());

        let after = index.status().unwrap();
        assert_eq!(after.document_count, 2);
        assert!(after.last_commit_epoch_ms.is_some());
        assert_eq!(after.pending_docs, 0);
    }

    #[test]
    fn filters_by_domain_and_max_duration() {
        let index = VideoIndex::open_in_memory().unwrap();
        let docs = vec![
            sample_video("1", "learn.test", "Short Rust Tip", "Dev", "rust tips", Some(120)),
            sample_video("2", "learn.test", "Full Rust Course", "Dev", "rust course", Some(3600)),
            sample_video("3", "learn.test", "Unknown Length Rust", "Dev", "rust talk", None),
            sample_video("4", "other.test", "Other Short Rust", "Dev", "rust tips", Some(90)),
        ];
        index.upsert_documents(&docs).unwrap();

        let filtered = index
            .search("rust", Some("LEARN.TEST"), Some(300), 10, 0)
            .unwrap();
        assert_eq!(filtered.results.len(), 1);
        assert_eq!(filtered.results[0].doc_id, "1");
        assert_eq!(filtered.estimated_total, Some(1));
        assert_eq!(index.status().unwrap().document_count, 4);
    }
}
