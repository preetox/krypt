# Search Architecture

KRYPT Search lives in its own Cargo workspace (`search/`) so crawler and indexing
dependencies never bleed into the Android APK.

## Pipeline

```text
Seed URLs -> SQLite Crawl Frontier -> RFC 9309 robots.txt check
          -> SSRF-safe HTTP fetcher -> HTML extractor & boilerplate removal
          -> URL normalization & SHA-256 hash -> Tantivy web index (BM25)
          -> Axum HTTP API (/v1/search/web, /v1/suggest, /v1/search/status)
```

## Crate layout

- `krypt-search-common` — shared types, canonical URL normalization, SHA-256 hashing, doc IDs
- `krypt-frontier` — durable SQLite crawl queue with priority, depth limits, exponential backoff, crash recovery
- `krypt-fetcher` — RFC 9309 `robots.txt` parser and SSRF-safe HTTP client with manual redirect revalidation
- `krypt-extractor` — HTML extraction via `scraper` (title, description, headings, main text, canonical URL, meta robots, links)
- `krypt-index-web` — typed Tantivy 0.27 web index, incremental upserts/deletions, BM25 retrieval, snippets, title prefix suggestions, real index status
- `krypt-search-api` — Axum 0.8 server (`serve` / `crawl` CLI) + end-to-end integration test

## Scaling limitations

Tantivy is an embedded full-text library, not a distributed search cluster. This
initial version runs on a single node with one SQLite frontier database and one
local web index. Moving beyond a single machine will require:
- Separating crawler workers from indexing writers
- Partitioning Tantivy indexes by shard (e.g., hash of `doc_id`)
- Adding separate schemas/indexes for `images`, `videos`, and `news`
- Replacing SQLite with PostgreSQL or a partitioned queue once write contention appears
