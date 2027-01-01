use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Arc;

use axum::http::header::CONTENT_TYPE;
use axum::http::StatusCode;
use axum::response::IntoResponse;
use axum::routing::get;
use axum::Router;
use krypt_fetcher::{FetchConfig, SafeFetcher};
use krypt_frontier::{CrawlFrontier, CrawlStatus};
use krypt_index_images::ImageIndex;
use krypt_index_news::NewsIndex;
use krypt_index_videos::VideoIndex;
use krypt_index_web::WebIndex;
use krypt_search_api::{build_router, crawl_seed_pages, AppState};
use krypt_search_common::{IndexStatus, SearchResponse};
use serde::Deserialize;
use tokio::net::TcpListener;

#[derive(Debug, Deserialize)]
struct SuggestBody {
    query: String,
    suggestions: Vec<String>,
}

#[tokio::test]
async fn crawls_fixture_site_obeys_robots_and_serves_search_api() {
    let private_hits = Arc::new(AtomicUsize::new(0));
    let private_hits_handler = Arc::clone(&private_hits);

    let fixture_app = Router::new()
        .route(
            "/robots.txt",
            get(|| async {
                (
                    StatusCode::OK,
                    [(CONTENT_TYPE, "text/plain; charset=utf-8")],
                    "User-agent: *\nAllow: /guide\nDisallow: /private\n",
                )
                    .into_response()
            }),
        )
        .route(
            "/guide",
            get(|| async {
                (
                    StatusCode::OK,
                    [(CONTENT_TYPE, "text/html; charset=utf-8")],
                    r#"<!doctype html>
<html lang="en">
<head>
  <title>Tantivy Indexing Guide</title>
  <meta name="description" content="How to build a private web search index with Tantivy.">
</head>
<body>
  <main>
    <h1>Tantivy Search Fundamentals</h1>
    <p>Tantivy provides fast BM25 full-text ranking in pure Rust.</p>
    <a href="/rust">Read about Rust</a>
    <a href="/private">Restricted area</a>
  </main>
</body>
</html>"#,
                )
                    .into_response()
            }),
        )
        .route(
            "/rust",
            get(|| async {
                (
                    StatusCode::OK,
                    [(CONTENT_TYPE, "text/html; charset=utf-8")],
                    r#"<!doctype html>
<html lang="en">
<head>
  <title>Rust Systems Programming</title>
  <meta name="description" content="Memory-safe performance for search infrastructure.">
</head>
<body>
  <main>
    <h1>Why Rust</h1>
    <p>Rust empowers reliable crawling and indexing services.</p>
  </main>
</body>
</html>"#,
                )
                    .into_response()
            }),
        )
        .route(
            "/private",
            get(move || {
                let counter = Arc::clone(&private_hits_handler);
                async move {
                    counter.fetch_add(1, Ordering::SeqCst);
                    (
                        StatusCode::OK,
                        [(CONTENT_TYPE, "text/html; charset=utf-8")],
                        "<html><head><title>Secret</title></head><body><p>Should not be crawled</p></body></html>",
                    )
                        .into_response()
                }
            }),
        );

    let fixture_listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
    let fixture_addr = fixture_listener.local_addr().unwrap();
    let fixture_handle = tokio::spawn(async move {
        axum::serve(fixture_listener, fixture_app).await.unwrap();
    });

    let frontier = CrawlFrontier::open_in_memory().unwrap();
    let web_index = Arc::new(WebIndex::open_in_memory().unwrap());
    let fetcher = SafeFetcher::new(FetchConfig {
        allow_private_for_tests: true,
        ..FetchConfig::default()
    })
    .unwrap();

    let seeds = vec![format!("http://{fixture_addr}/guide")];
    let indexed = crawl_seed_pages(&frontier, &fetcher, &web_index, &seeds, 10, 2)
        .await
        .unwrap();

    assert_eq!(indexed, 2, "expected /guide and /rust to be indexed");
    assert_eq!(
        private_hits.load(Ordering::SeqCst),
        0,
        "/private must never be fetched when disallowed by robots.txt"
    );
    assert_eq!(
        frontier
            .count_by_status(CrawlStatus::SkippedRobots)
            .unwrap(),
        1
    );

    let api_app = build_router(AppState {
        web_index: Arc::clone(&web_index),
        images_index: Arc::new(ImageIndex::open_in_memory().unwrap()),
        videos_index: Arc::new(VideoIndex::open_in_memory().unwrap()),
        news_index: Arc::new(NewsIndex::open_in_memory().unwrap()),
    });
    let api_listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
    let api_addr = api_listener.local_addr().unwrap();
    let api_handle = tokio::spawn(async move {
        axum::serve(api_listener, api_app).await.unwrap();
    });

    let client = reqwest::Client::new();

    let search_text = client
        .get(format!("http://{api_addr}/v1/search/web?query=tantivy"))
        .send()
        .await
        .unwrap()
        .text()
        .await
        .unwrap();
    let search_resp: SearchResponse = serde_json::from_str(&search_text).unwrap();
    assert_eq!(search_resp.vertical, "web");
    assert_eq!(search_resp.results.len(), 1);
    assert!(search_resp.results[0].url.ends_with("/guide"));
    assert!(search_resp.results[0].title.contains("Tantivy"));

    let suggest_text = client
        .get(format!("http://{api_addr}/v1/suggest?q=rus"))
        .send()
        .await
        .unwrap()
        .text()
        .await
        .unwrap();
    let suggest_resp: SuggestBody = serde_json::from_str(&suggest_text).unwrap();
    assert_eq!(suggest_resp.query, "rus");
    assert_eq!(suggest_resp.suggestions, vec!["Rust Systems Programming"]);

    let status_text = client
        .get(format!("http://{api_addr}/v1/search/status"))
        .send()
        .await
        .unwrap()
        .text()
        .await
        .unwrap();
    let status_resp: IndexStatus = serde_json::from_str(&status_text).unwrap();
    assert_eq!(status_resp.vertical, "web");
    assert_eq!(status_resp.document_count, 2);
    assert_eq!(status_resp.schema_version, 1);

    api_handle.abort();
    fixture_handle.abort();
}
