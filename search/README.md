# KRYPT Search

An independent, Rust-based search backend for KRYPT (`search/` workspace, kept completely separate from the Android browser runtime and `rust/` core crates).

## Current status

Early vertical slice (`0.1.0`):
- **Working today:** URL canonicalization, SQLite crawl frontier, RFC 9309 `robots.txt` compliance, SSRF-safe HTTP fetcher, HTML extraction & boilerplate stripping, Tantivy 0.27 web index (BM25 + snippets + prefix suggestions), Axum 0.8 HTTP API, and an end-to-end fixture crawl-to-search test.
- **Not built yet:** dedicated `images`, `videos`, and `news` indexes, near-duplicate SimHash/MinHash detection, ranking evaluation dataset (NDCG/MRR), admin dashboard, and Android search result UI wired to a hosted KRYPT Search endpoint.

This is a single-node starting point, **not** an internet-wide index.

## Running locally

```sh
cd search
cargo test --workspace
cargo run -p krypt-search-api -- crawl https://example.com
cargo run -p krypt-search-api -- serve
```

Default bind address is `127.0.0.1:8787` (override with `KRYPT_SEARCH_BIND`).
Operational state and indexes are stored in `search/data/` (gitignored).

## Docs

- [docs/SEARCH_ARCHITECTURE.md](docs/SEARCH_ARCHITECTURE.md)
- [docs/CRAWLER.md](docs/CRAWLER.md)
- [docs/RANKING.md](docs/RANKING.md)
- [docs/API.md](docs/API.md)
