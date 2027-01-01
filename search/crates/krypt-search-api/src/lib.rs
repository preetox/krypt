use std::collections::HashMap;
use std::sync::Arc;
use std::time::{SystemTime, UNIX_EPOCH};

use axum::extract::{Query, State};
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use axum::routing::get;
use axum::{Json, Router};
use krypt_extractor::extract_html;
use krypt_fetcher::{RobotsPolicy, SafeFetcher};
use krypt_frontier::CrawlFrontier;
use krypt_index_images::ImageIndex;
use krypt_index_news::NewsIndex;
use krypt_index_videos::VideoIndex;
use krypt_index_web::{WebDocument, WebIndex};
use krypt_search_common::{
    content_hash_hex, doc_id_for_url, extract_domain, normalize_url, SearchError,
};
use serde::{Deserialize, Serialize};
use url::Url;

const MAX_QUERY_CHARS: usize = 512;
const DEFAULT_SEARCH_LIMIT: usize = 10;
const MAX_SEARCH_LIMIT: usize = 50;
const DEFAULT_SUGGEST_LIMIT: usize = 6;
const MAX_SUGGEST_LIMIT: usize = 20;
const DEFAULT_RECRAWL_AFTER_MS: i64 = 86_400_000;
const DEFAULT_MAX_RETRIES: u32 = 2;

#[derive(Clone)]
pub struct AppState {
    pub web_index: Arc<WebIndex>,
    pub images_index: Arc<ImageIndex>,
    pub videos_index: Arc<VideoIndex>,
    pub news_index: Arc<NewsIndex>,
}

#[derive(Debug, Deserialize)]
struct SearchWebParams {
    query: Option<String>,
    limit: Option<usize>,
    cursor: Option<String>,
    domain: Option<String>,
}

#[derive(Debug, Deserialize)]
struct SearchImagesParams {
    query: Option<String>,
    limit: Option<usize>,
    cursor: Option<String>,
    format: Option<String>,
    domain: Option<String>,
    min_width: Option<u32>,
}

#[derive(Debug, Deserialize)]
struct SearchVideosParams {
    query: Option<String>,
    limit: Option<usize>,
    cursor: Option<String>,
    domain: Option<String>,
    max_duration_secs: Option<u32>,
}

#[derive(Debug, Deserialize)]
struct SearchNewsParams {
    query: Option<String>,
    limit: Option<usize>,
    cursor: Option<String>,
    publisher: Option<String>,
    published_after: Option<i64>,
}

#[derive(Debug, Deserialize)]
struct SuggestParams {
    q: Option<String>,
    limit: Option<usize>,
}

#[derive(Debug, Serialize)]
struct HealthResponse {
    status: &'static str,
}

#[derive(Debug, Serialize)]
struct ReadyResponse {
    status: &'static str,
    web_documents: u64,
}

#[derive(Debug, Serialize)]
struct SuggestResponse {
    query: String,
    suggestions: Vec<String>,
}

#[derive(Debug, Serialize)]
struct ErrorBody {
    error: String,
}

pub fn build_router(state: AppState) -> Router {
    Router::new()
        .route("/health", get(health_handler))
        .route("/ready", get(ready_handler))
        .route("/v1/search/status", get(status_handler))
        .route("/v1/search/web", get(search_web_handler))
        .route("/v1/search/images", get(search_images_handler))
        .route("/v1/search/videos", get(search_videos_handler))
        .route("/v1/search/news", get(search_news_handler))
        .route("/v1/suggest", get(suggest_handler))
        .with_state(state)
}

async fn health_handler() -> Json<HealthResponse> {
    Json(HealthResponse { status: "ok" })
}

async fn ready_handler(State(state): State<AppState>) -> Response {
    match state.web_index.status() {
        Ok(status) => (
            StatusCode::OK,
            Json(ReadyResponse {
                status: "ready",
                web_documents: status.document_count,
            }),
        )
            .into_response(),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

async fn status_handler(State(state): State<AppState>) -> Response {
    match state.web_index.status() {
        Ok(status) => (StatusCode::OK, Json(status)).into_response(),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

async fn search_web_handler(
    State(state): State<AppState>,
    Query(params): Query<SearchWebParams>,
) -> Response {
    let query = match params.query {
        Some(q) => q,
        None => {
            return error_response(
                StatusCode::BAD_REQUEST,
                "missing required query parameter 'query'",
            )
        }
    };

    if query.chars().count() > MAX_QUERY_CHARS {
        return error_response(
            StatusCode::BAD_REQUEST,
            format!("query exceeds maximum length of {MAX_QUERY_CHARS} characters"),
        );
    }

    let limit = params
        .limit
        .unwrap_or(DEFAULT_SEARCH_LIMIT)
        .clamp(1, MAX_SEARCH_LIMIT);

    let offset = match params.cursor.as_deref().map(str::trim).filter(|c| !c.is_empty()) {
        Some(raw) => match raw.parse::<usize>() {
            Ok(val) => val,
            Err(_) => {
                return error_response(
                    StatusCode::BAD_REQUEST,
                    format!("invalid cursor value '{raw}'"),
                )
            }
        },
        None => 0,
    };

    let domain_filter = params
        .domain
        .as_deref()
        .map(str::trim)
        .filter(|d| !d.is_empty());

    match state.web_index.search(&query, domain_filter, limit, offset) {
        Ok(resp) => (StatusCode::OK, Json(resp)).into_response(),
        Err(SearchError::InvalidQuery(msg)) => error_response(StatusCode::BAD_REQUEST, msg),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

async fn search_images_handler(
    State(state): State<AppState>,
    Query(params): Query<SearchImagesParams>,
) -> Response {
    let query = match params.query {
        Some(q) => q,
        None => {
            return error_response(
                StatusCode::BAD_REQUEST,
                "missing required query parameter 'query'",
            )
        }
    };

    if query.chars().count() > MAX_QUERY_CHARS {
        return error_response(
            StatusCode::BAD_REQUEST,
            format!("query exceeds maximum length of {MAX_QUERY_CHARS} characters"),
        );
    }

    let limit = params
        .limit
        .unwrap_or(DEFAULT_SEARCH_LIMIT)
        .clamp(1, MAX_SEARCH_LIMIT);

    let offset = match parse_cursor(params.cursor.as_deref()) {
        Ok(val) => val,
        Err(resp) => return resp,
    };

    let format_filter = params
        .format
        .as_deref()
        .map(str::trim)
        .filter(|f| !f.is_empty());
    let domain_filter = params
        .domain
        .as_deref()
        .map(str::trim)
        .filter(|d| !d.is_empty());

    match state.images_index.search(
        &query,
        format_filter,
        domain_filter,
        params.min_width,
        limit,
        offset,
    ) {
        Ok(resp) => (StatusCode::OK, Json(resp)).into_response(),
        Err(SearchError::InvalidQuery(msg)) => error_response(StatusCode::BAD_REQUEST, msg),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

async fn search_videos_handler(
    State(state): State<AppState>,
    Query(params): Query<SearchVideosParams>,
) -> Response {
    let query = match params.query {
        Some(q) => q,
        None => {
            return error_response(
                StatusCode::BAD_REQUEST,
                "missing required query parameter 'query'",
            )
        }
    };

    if query.chars().count() > MAX_QUERY_CHARS {
        return error_response(
            StatusCode::BAD_REQUEST,
            format!("query exceeds maximum length of {MAX_QUERY_CHARS} characters"),
        );
    }

    let limit = params
        .limit
        .unwrap_or(DEFAULT_SEARCH_LIMIT)
        .clamp(1, MAX_SEARCH_LIMIT);

    let offset = match parse_cursor(params.cursor.as_deref()) {
        Ok(val) => val,
        Err(resp) => return resp,
    };

    let domain_filter = params
        .domain
        .as_deref()
        .map(str::trim)
        .filter(|d| !d.is_empty());

    match state.videos_index.search(
        &query,
        domain_filter,
        params.max_duration_secs,
        limit,
        offset,
    ) {
        Ok(resp) => (StatusCode::OK, Json(resp)).into_response(),
        Err(SearchError::InvalidQuery(msg)) => error_response(StatusCode::BAD_REQUEST, msg),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

async fn search_news_handler(
    State(state): State<AppState>,
    Query(params): Query<SearchNewsParams>,
) -> Response {
    let query = match params.query {
        Some(q) => q,
        None => {
            return error_response(
                StatusCode::BAD_REQUEST,
                "missing required query parameter 'query'",
            )
        }
    };

    if query.chars().count() > MAX_QUERY_CHARS {
        return error_response(
            StatusCode::BAD_REQUEST,
            format!("query exceeds maximum length of {MAX_QUERY_CHARS} characters"),
        );
    }

    let limit = params
        .limit
        .unwrap_or(DEFAULT_SEARCH_LIMIT)
        .clamp(1, MAX_SEARCH_LIMIT);

    let offset = match parse_cursor(params.cursor.as_deref()) {
        Ok(val) => val,
        Err(resp) => return resp,
    };

    let publisher_filter = params
        .publisher
        .as_deref()
        .map(str::trim)
        .filter(|p| !p.is_empty());

    match state.news_index.search(
        &query,
        publisher_filter,
        params.published_after,
        limit,
        offset,
    ) {
        Ok(resp) => (StatusCode::OK, Json(resp)).into_response(),
        Err(SearchError::InvalidQuery(msg)) => error_response(StatusCode::BAD_REQUEST, msg),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

fn parse_cursor(cursor: Option<&str>) -> Result<usize, Response> {
    match cursor.map(str::trim).filter(|c| !c.is_empty()) {
        Some(raw) => raw.parse::<usize>().map_err(|_| {
            error_response(
                StatusCode::BAD_REQUEST,
                format!("invalid cursor value '{raw}'"),
            )
        }),
        None => Ok(0),
    }
}

async fn suggest_handler(
    State(state): State<AppState>,
    Query(params): Query<SuggestParams>,
) -> Response {
    let q = params.q.unwrap_or_default();
    if q.chars().count() > MAX_QUERY_CHARS {
        return error_response(
            StatusCode::BAD_REQUEST,
            format!("query exceeds maximum length of {MAX_QUERY_CHARS} characters"),
        );
    }

    let limit = params
        .limit
        .unwrap_or(DEFAULT_SUGGEST_LIMIT)
        .clamp(1, MAX_SUGGEST_LIMIT);

    match state.web_index.suggest(&q, limit) {
        Ok(suggestions) => (
            StatusCode::OK,
            Json(SuggestResponse {
                query: q,
                suggestions,
            }),
        )
            .into_response(),
        Err(err) => error_response(StatusCode::INTERNAL_SERVER_ERROR, err.to_string()),
    }
}

fn error_response(status: StatusCode, message: impl Into<String>) -> Response {
    (
        status,
        Json(ErrorBody {
            error: message.into(),
        }),
    )
        .into_response()
}

/// Runs the end-to-end crawl -> robots check -> extract -> index pipeline.
///
/// Discovered links are restricted to the same host by default. Returns the
/// number of pages indexed into `index`.
pub async fn crawl_seed_pages(
    frontier: &CrawlFrontier,
    fetcher: &SafeFetcher,
    index: &WebIndex,
    seeds: &[String],
    max_pages: usize,
    max_depth: u32,
) -> Result<usize, SearchError> {
    let now_ms = current_epoch_ms();
    for seed in seeds {
        let _ = frontier.enqueue(seed, "seed", 100, 0, max_depth, now_ms)?;
    }

    let mut robots_cache: HashMap<String, RobotsPolicy> = HashMap::new();
    let mut indexed_count = 0usize;

    for _ in 0..max_pages {
        let loop_now_ms = current_epoch_ms();
        let Some(entry) = frontier.claim_next(loop_now_ms)? else {
            break;
        };

        let parsed_url = match Url::parse(&entry.url) {
            Ok(url) => url,
            Err(err) => {
                tracing::warn!(url = %entry.url, error = %err, "skipping unparseable frontier URL");
                frontier.mark_failed(&entry.url, None, loop_now_ms, DEFAULT_MAX_RETRIES)?;
                continue;
            }
        };

        let origin_key = origin_string(&parsed_url);
        let policy = if let Some(cached) = robots_cache.get(&origin_key) {
            cached.clone()
        } else {
            let fetched_policy = fetch_robots_policy(fetcher, &parsed_url).await;
            robots_cache.insert(origin_key, fetched_policy.clone());
            fetched_policy
        };

        let path_and_query = match parsed_url.query() {
            Some(q) => format!("{}?{q}", parsed_url.path()),
            None => parsed_url.path().to_string(),
        };

        if !policy.is_allowed(&path_and_query) {
            tracing::info!(url = %entry.url, "skipped URL disallowed by robots.txt");
            frontier.mark_robots_skipped(&entry.url, loop_now_ms)?;
            continue;
        }

        let fetched = match fetcher.fetch_html(&parsed_url).await {
            Ok(page) => page,
            Err(err) => {
                tracing::warn!(url = %entry.url, error = %err, "failed to fetch page");
                frontier.mark_failed(&entry.url, None, loop_now_ms, DEFAULT_MAX_RETRIES)?;
                continue;
            }
        };

        if !(200..300).contains(&fetched.status) {
            tracing::info!(url = %entry.url, status = fetched.status, "skipping non-2xx page");
            frontier.mark_failed(
                &entry.url,
                Some(fetched.status),
                loop_now_ms,
                DEFAULT_MAX_RETRIES,
            )?;
            continue;
        }

        let extracted = extract_html(&fetched.body, &fetched.final_url);
        let content_hash = content_hash_hex(&extracted.main_text);

        if !extracted.nofollow && entry.depth < max_depth {
            for link in &extracted.internal_links {
                let _ = frontier.enqueue(
                    link,
                    "internal_link",
                    10,
                    entry.depth.saturating_add(1),
                    max_depth,
                    loop_now_ms,
                );
            }
        }

        if !extracted.noindex {
            let normalized_final = normalize_url(&fetched.final_url)
                .unwrap_or_else(|_| entry.url.clone());
            let canonical_url = extracted
                .canonical_url
                .as_deref()
                .and_then(|c| normalize_url(c).ok())
                .unwrap_or_else(|| normalized_final.clone());
            let domain = extract_domain(&normalized_final).unwrap_or_else(|| entry.host.clone());
            let doc_id = doc_id_for_url(&normalized_final);

            let doc = WebDocument {
                doc_id,
                url: normalized_final,
                canonical_url,
                domain,
                title: extracted.title,
                description: extracted.description.unwrap_or_default(),
                content: extracted.main_text,
                headings: extracted.headings.join(" "),
                language: extracted.language.unwrap_or_else(|| "und".to_string()),
                published_at: None,
                crawled_at_ms: loop_now_ms,
                content_hash: content_hash.clone(),
            };

            index.upsert_documents(&[doc])?;
            indexed_count += 1;
        }

        frontier.mark_done(
            &entry.url,
            fetched.status,
            Some(&content_hash),
            loop_now_ms,
            DEFAULT_RECRAWL_AFTER_MS,
        )?;
    }

    Ok(indexed_count)
}

async fn fetch_robots_policy(fetcher: &SafeFetcher, target_url: &Url) -> RobotsPolicy {
    let Ok(robots_url) = target_url.join("/robots.txt") else {
        return RobotsPolicy::allow_all();
    };

    match fetcher.fetch_robots(&robots_url).await {
        Ok(page) if (200..300).contains(&page.status) => {
            RobotsPolicy::parse(&page.body, &fetcher.config().user_agent)
        }
        Ok(page) => {
            tracing::debug!(
                url = %robots_url,
                status = page.status,
                "no active robots.txt returned; defaulting to allow"
            );
            RobotsPolicy::allow_all()
        }
        Err(err) => {
            tracing::debug!(
                url = %robots_url,
                error = %err,
                "failed to fetch robots.txt; defaulting to allow"
            );
            RobotsPolicy::allow_all()
        }
    }
}

fn origin_string(url: &Url) -> String {
    let scheme = url.scheme();
    let host = url.host_str().unwrap_or_default();
    match url.port() {
        Some(port) => format!("{scheme}://{host}:{port}"),
        None => format!("{scheme}://{host}"),
    }
}

fn current_epoch_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}
