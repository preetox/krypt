# Search API (`v1`)

Base URL in local dev: `http://127.0.0.1:8787`

## Endpoints

### `GET /health`
Returns `200 OK` `{ "status": "ok" }`.

### `GET /ready`
Returns `200 OK` `{ "status": "ready", "web_documents": <count> }`.

### `GET /v1/search/status`
Returns real `IndexStatus` JSON (`vertical`, `schema_version`, `document_count`, `index_size_bytes`, `last_commit_epoch_ms`, `pending_docs`).

### `GET /v1/search/web`
Query parameters:
- `query` (required, max 512 chars)
- `limit` (optional, default `10`, clamped `1..=50`)
- `cursor` (optional numeric offset, default `0`)
- `domain` (optional exact domain filter)

Response:
```json
{
  "query": "example",
  "vertical": "web",
  "results": [],
  "next_cursor": null,
  "estimated_total": 0,
  "search_time_ms": 1
}
```

### `GET /v1/suggest`
Query parameters:
- `q` (prefix string)
- `limit` (optional, default `6`, clamped `1..=10`)

Suggestions come strictly from indexed document titles — no third-party suggestion providers.

## Privacy

The API does not log individual user search queries, does not require accounts, and does not forward requests to Google, Bing, Brave, DuckDuckGo, or any external search engine.
