use std::env;
use std::fs;
use std::net::SocketAddr;
use std::path::Path;
use std::sync::Arc;

use krypt_fetcher::{FetchConfig, SafeFetcher};
use krypt_frontier::CrawlFrontier;
use krypt_index_images::ImageIndex;
use krypt_index_news::NewsIndex;
use krypt_index_videos::VideoIndex;
use krypt_index_web::WebIndex;
use krypt_search_api::{build_router, crawl_seed_pages, AppState};
use tokio::net::TcpListener;

const DEFAULT_BIND: &str = "127.0.0.1:8787";
const FRONTIER_PATH: &str = "./data/frontier.db";
const WEB_INDEX_DIR: &str = "./data/web-index";
const IMAGES_INDEX_DIR: &str = "./data/images-index";
const VIDEOS_INDEX_DIR: &str = "./data/videos-index";
const NEWS_INDEX_DIR: &str = "./data/news-index";
const DEFAULT_MAX_PAGES: usize = 25;
const DEFAULT_MAX_DEPTH: u32 = 2;

#[tokio::main]
async fn main() {
    tracing_subscriber::fmt::init();

    let args: Vec<String> = env::args().skip(1).collect();
    let command = args.first().map(String::as_str).unwrap_or("serve");

    if let Err(err) = run(command, &args[args.len().min(1)..]).await {
        tracing::error!(error = %err, "krypt-search-server exited with error");
        std::process::exit(1);
    }
}

async fn run(command: &str, rest: &[String]) -> Result<(), Box<dyn std::error::Error>> {
    ensure_parent_dir(Path::new(FRONTIER_PATH))?;
    let frontier = CrawlFrontier::open(Path::new(FRONTIER_PATH))?;
    let web_index = Arc::new(WebIndex::open(Path::new(WEB_INDEX_DIR))?);
    let images_index = Arc::new(ImageIndex::open(Path::new(IMAGES_INDEX_DIR))?);
    let videos_index = Arc::new(VideoIndex::open(Path::new(VIDEOS_INDEX_DIR))?);
    let news_index = Arc::new(NewsIndex::open(Path::new(NEWS_INDEX_DIR))?);

    match command {
        "serve" => {
            let bind = env::var("KRYPT_SEARCH_BIND").unwrap_or_else(|_| DEFAULT_BIND.to_string());
            let addr: SocketAddr = bind.parse()?;
            let listener = TcpListener::bind(addr).await?;
            tracing::info!(%addr, "starting krypt-search-server");

            let app = build_router(AppState {
                web_index,
                images_index,
                videos_index,
                news_index,
            });
            axum::serve(listener, app).await?;
        }
        "crawl" => {
            if rest.is_empty() {
                return Err("usage: krypt-search-server crawl <url1> [url2 ...]".into());
            }
            frontier.recover_in_progress()?;
            let fetcher = SafeFetcher::new(FetchConfig::default())?;
            let indexed = crawl_seed_pages(
                &frontier,
                &fetcher,
                &web_index,
                rest,
                DEFAULT_MAX_PAGES,
                DEFAULT_MAX_DEPTH,
            )
            .await?;
            tracing::info!(indexed, "crawl completed");
        }
        other => {
            return Err(format!("unknown command '{other}' (expected 'serve' or 'crawl')").into());
        }
    }

    Ok(())
}

fn ensure_parent_dir(path: &Path) -> std::io::Result<()> {
    if let Some(parent) = path.parent() {
        if !parent.as_os_str().is_empty() {
            fs::create_dir_all(parent)?;
        }
    }
    Ok(())
}
