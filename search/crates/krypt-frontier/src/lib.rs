use std::path::Path;

use krypt_search_common::{extract_domain, normalize_url, SearchError};
use rusqlite::{params, Connection, OptionalExtension, Row};
use serde::{Deserialize, Serialize};

const BASE_RETRY_DELAY_MS: i64 = 60_000;
const MAX_RETRY_DELAY_MS: i64 = 86_400_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum CrawlStatus {
    Pending,
    InProgress,
    Done,
    Failed,
    SkippedRobots,
}

impl CrawlStatus {
    pub fn as_str(&self) -> &'static str {
        match self {
            Self::Pending => "pending",
            Self::InProgress => "in_progress",
            Self::Done => "done",
            Self::Failed => "failed",
            Self::SkippedRobots => "skipped_robots",
        }
    }

    fn from_db(value: &str) -> Result<Self, SearchError> {
        match value {
            "pending" => Ok(Self::Pending),
            "in_progress" => Ok(Self::InProgress),
            "done" => Ok(Self::Done),
            "failed" => Ok(Self::Failed),
            "skipped_robots" => Ok(Self::SkippedRobots),
            other => Err(SearchError::Storage(format!("unknown crawl status: {other}"))),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FrontierEntry {
    pub url: String,
    pub host: String,
    pub discovery_source: String,
    pub priority: i32,
    pub depth: u32,
    pub first_seen_ms: i64,
    pub last_crawl_ms: Option<i64>,
    pub next_eligible_ms: i64,
    pub status: CrawlStatus,
    pub retry_count: u32,
    pub last_http_status: Option<u16>,
    pub content_hash: Option<String>,
}

pub struct CrawlFrontier {
    conn: Connection,
}

impl CrawlFrontier {
    pub fn open(path: &Path) -> Result<Self, SearchError> {
        let conn = Connection::open(path).map_err(storage_err)?;
        let frontier = Self { conn };
        frontier.init_schema()?;
        Ok(frontier)
    }

    pub fn open_in_memory() -> Result<Self, SearchError> {
        let conn = Connection::open_in_memory().map_err(storage_err)?;
        let frontier = Self { conn };
        frontier.init_schema()?;
        Ok(frontier)
    }

    fn init_schema(&self) -> Result<(), SearchError> {
        self.conn
            .execute_batch(
                "
                PRAGMA journal_mode = WAL;
                PRAGMA busy_timeout = 5000;

                CREATE TABLE IF NOT EXISTS frontier (
                    url TEXT PRIMARY KEY,
                    host TEXT NOT NULL,
                    discovery_source TEXT NOT NULL,
                    priority INTEGER NOT NULL DEFAULT 0,
                    depth INTEGER NOT NULL DEFAULT 0,
                    first_seen_ms INTEGER NOT NULL,
                    last_crawl_ms INTEGER,
                    next_eligible_ms INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    retry_count INTEGER NOT NULL DEFAULT 0,
                    last_http_status INTEGER,
                    content_hash TEXT
                );

                CREATE INDEX IF NOT EXISTS idx_frontier_schedule
                    ON frontier (status, next_eligible_ms, priority DESC);
                ",
            )
            .map_err(storage_err)?;
        Ok(())
    }

    /// Normalizes and inserts a URL into the frontier if within `max_depth` and not already present.
    /// Returns `Ok(true)` if a new row was inserted, `Ok(false)` if skipped due to dedup or depth limit.
    pub fn enqueue(
        &self,
        raw_url: &str,
        discovery_source: &str,
        priority: i32,
        depth: u32,
        max_depth: u32,
        now_ms: i64,
    ) -> Result<bool, SearchError> {
        let url = normalize_url(raw_url)?;
        if depth > max_depth {
            return Ok(false);
        }
        let host = extract_domain(&url)
            .ok_or_else(|| SearchError::InvalidUrl(format!("missing host in {url}")))?;

        let changed = self
            .conn
            .execute(
                "
                INSERT OR IGNORE INTO frontier (
                    url, host, discovery_source, priority, depth,
                    first_seen_ms, last_crawl_ms, next_eligible_ms,
                    status, retry_count, last_http_status, content_hash
                )
                VALUES (?1, ?2, ?3, ?4, ?5, ?6, NULL, ?6, ?7, 0, NULL, NULL)
                ",
                params![
                    url,
                    host,
                    discovery_source,
                    priority,
                    depth,
                    now_ms,
                    CrawlStatus::Pending.as_str(),
                ],
            )
            .map_err(storage_err)?;

        Ok(changed > 0)
    }

    /// Atomically claims the highest-priority eligible `Pending` URL and marks it `InProgress`.
    pub fn claim_next(&self, now_ms: i64) -> Result<Option<FrontierEntry>, SearchError> {
        let tx = self.conn.unchecked_transaction().map_err(storage_err)?;

        let candidate = tx
            .query_row(
                "
                SELECT
                    url, host, discovery_source, priority, depth,
                    first_seen_ms, last_crawl_ms, next_eligible_ms,
                    status, retry_count, last_http_status, content_hash
                FROM frontier
                WHERE status = ?1 AND next_eligible_ms <= ?2
                ORDER BY priority DESC, next_eligible_ms ASC, first_seen_ms ASC
                LIMIT 1
                ",
                params![CrawlStatus::Pending.as_str(), now_ms],
                row_to_entry,
            )
            .optional()
            .map_err(storage_err)?;

        let Some(mut entry) = candidate else {
            tx.commit().map_err(storage_err)?;
            return Ok(None);
        };

        tx.execute(
            "UPDATE frontier SET status = ?1 WHERE url = ?2",
            params![CrawlStatus::InProgress.as_str(), entry.url],
        )
        .map_err(storage_err)?;

        tx.commit().map_err(storage_err)?;

        entry.status = CrawlStatus::InProgress;
        Ok(Some(entry))
    }

    pub fn mark_done(
        &self,
        url: &str,
        http_status: u16,
        content_hash: Option<&str>,
        now_ms: i64,
        recrawl_after_ms: i64,
    ) -> Result<(), SearchError> {
        let normalized = normalize_url(url)?;
        let next_eligible = now_ms.saturating_add(recrawl_after_ms);
        self.conn
            .execute(
                "
                UPDATE frontier
                SET status = ?1,
                    last_http_status = ?2,
                    content_hash = ?3,
                    last_crawl_ms = ?4,
                    next_eligible_ms = ?5,
                    retry_count = 0
                WHERE url = ?6
                ",
                params![
                    CrawlStatus::Done.as_str(),
                    i64::from(http_status),
                    content_hash,
                    now_ms,
                    next_eligible,
                    normalized,
                ],
            )
            .map_err(storage_err)?;
        Ok(())
    }

    /// Records a crawl failure. Re-queues as `Pending` with exponential backoff until `max_retries`
    /// is exceeded, after which the entry stays `Failed`.
    pub fn mark_failed(
        &self,
        url: &str,
        http_status: Option<u16>,
        now_ms: i64,
        max_retries: u32,
    ) -> Result<(), SearchError> {
        let normalized = normalize_url(url)?;
        let current_retries: Option<u32> = self
            .conn
            .query_row(
                "SELECT retry_count FROM frontier WHERE url = ?1",
                params![normalized],
                |row| row.get(0),
            )
            .optional()
            .map_err(storage_err)?;

        let Some(retry_count) = current_retries else {
            return Ok(());
        };

        let next_retry = retry_count.saturating_add(1);
        let status_code = http_status.map(i64::from);

        if next_retry > max_retries {
            self.conn
                .execute(
                    "
                    UPDATE frontier
                    SET status = ?1,
                        retry_count = ?2,
                        last_http_status = ?3,
                        last_crawl_ms = ?4
                    WHERE url = ?5
                    ",
                    params![
                        CrawlStatus::Failed.as_str(),
                        next_retry,
                        status_code,
                        now_ms,
                        normalized,
                    ],
                )
                .map_err(storage_err)?;
        } else {
            let delay_ms = retry_backoff_ms(next_retry);
            let next_eligible = now_ms.saturating_add(delay_ms);
            self.conn
                .execute(
                    "
                    UPDATE frontier
                    SET status = ?1,
                        retry_count = ?2,
                        last_http_status = ?3,
                        last_crawl_ms = ?4,
                        next_eligible_ms = ?5
                    WHERE url = ?6
                    ",
                    params![
                        CrawlStatus::Pending.as_str(),
                        next_retry,
                        status_code,
                        now_ms,
                        next_eligible,
                        normalized,
                    ],
                )
                .map_err(storage_err)?;
        }

        Ok(())
    }

    pub fn mark_robots_skipped(&self, url: &str, now_ms: i64) -> Result<(), SearchError> {
        let normalized = normalize_url(url)?;
        self.conn
            .execute(
                "
                UPDATE frontier
                SET status = ?1,
                    last_crawl_ms = ?2
                WHERE url = ?3
                ",
                params![CrawlStatus::SkippedRobots.as_str(), now_ms, normalized],
            )
            .map_err(storage_err)?;
        Ok(())
    }

    /// Resets any `InProgress` rows back to `Pending` after a crash or restart.
    pub fn recover_in_progress(&self) -> Result<usize, SearchError> {
        let changed = self
            .conn
            .execute(
                "UPDATE frontier SET status = ?1 WHERE status = ?2",
                params![CrawlStatus::Pending.as_str(), CrawlStatus::InProgress.as_str()],
            )
            .map_err(storage_err)?;
        Ok(changed)
    }

    pub fn count_by_status(&self, status: CrawlStatus) -> Result<u64, SearchError> {
        let count: i64 = self
            .conn
            .query_row(
                "SELECT COUNT(*) FROM frontier WHERE status = ?1",
                params![status.as_str()],
                |row| row.get(0),
            )
            .map_err(storage_err)?;
        Ok(count.max(0) as u64)
    }
}

fn retry_backoff_ms(attempt: u32) -> i64 {
    let shift = attempt.saturating_sub(1).min(16);
    BASE_RETRY_DELAY_MS
        .saturating_mul(1_i64 << shift)
        .min(MAX_RETRY_DELAY_MS)
}

fn row_to_entry(row: &Row<'_>) -> rusqlite::Result<FrontierEntry> {
    let status_str: String = row.get(8)?;
    let status = CrawlStatus::from_db(&status_str).map_err(|err| {
        rusqlite::Error::FromSqlConversionFailure(
            8,
            rusqlite::types::Type::Text,
            Box::new(err),
        )
    })?;
    let last_http_status: Option<i64> = row.get(10)?;

    Ok(FrontierEntry {
        url: row.get(0)?,
        host: row.get(1)?,
        discovery_source: row.get(2)?,
        priority: row.get(3)?,
        depth: row.get(4)?,
        first_seen_ms: row.get(5)?,
        last_crawl_ms: row.get(6)?,
        next_eligible_ms: row.get(7)?,
        status,
        retry_count: row.get(9)?,
        last_http_status: last_http_status.map(|code| code as u16),
        content_hash: row.get(11)?,
    })
}

fn storage_err(err: rusqlite::Error) -> SearchError {
    SearchError::Storage(err.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn deduplicates_normalized_urls_and_respects_depth_limit() {
        let frontier = CrawlFrontier::open_in_memory().unwrap();
        assert!(frontier
            .enqueue("HTTPS://Example.COM/page/?utm_source=x#top", "seed", 10, 0, 2, 1000)
            .unwrap());
        assert!(!frontier
            .enqueue("https://example.com/page", "link", 20, 1, 2, 1001)
            .unwrap());
        assert!(!frontier
            .enqueue("https://example.com/deep", "link", 5, 3, 2, 1002)
            .unwrap());
        assert_eq!(frontier.count_by_status(CrawlStatus::Pending).unwrap(), 1);
    }

    #[test]
    fn claims_highest_priority_eligible_url_first() {
        let frontier = CrawlFrontier::open_in_memory().unwrap();
        frontier
            .enqueue("https://example.com/low", "seed", 1, 0, 3, 1000)
            .unwrap();
        frontier
            .enqueue("https://example.com/high", "seed", 50, 0, 3, 1000)
            .unwrap();
        frontier
            .enqueue("https://example.com/future", "seed", 100, 0, 3, 5000)
            .unwrap();

        let first = frontier.claim_next(2000).unwrap().unwrap();
        assert_eq!(first.url, "https://example.com/high");
        assert_eq!(first.status, CrawlStatus::InProgress);

        let second = frontier.claim_next(2000).unwrap().unwrap();
        assert_eq!(second.url, "https://example.com/low");

        assert!(frontier.claim_next(2000).unwrap().is_none());

        let third = frontier.claim_next(5000).unwrap().unwrap();
        assert_eq!(third.url, "https://example.com/future");
    }

    #[test]
    fn marks_done_and_robots_skipped() {
        let frontier = CrawlFrontier::open_in_memory().unwrap();
        frontier
            .enqueue("https://example.com/ok", "seed", 10, 0, 2, 1000)
            .unwrap();
        frontier
            .enqueue("https://example.com/blocked", "seed", 5, 0, 2, 1000)
            .unwrap();

        let ok = frontier.claim_next(1000).unwrap().unwrap();
        frontier
            .mark_done(&ok.url, 200, Some("abc123"), 1500, 60_000)
            .unwrap();

        let blocked = frontier.claim_next(1500).unwrap().unwrap();
        frontier.mark_robots_skipped(&blocked.url, 1600).unwrap();

        assert_eq!(frontier.count_by_status(CrawlStatus::Done).unwrap(), 1);
        assert_eq!(
            frontier.count_by_status(CrawlStatus::SkippedRobots).unwrap(),
            1
        );
        assert_eq!(frontier.count_by_status(CrawlStatus::Pending).unwrap(), 0);
    }

    #[test]
    fn retries_with_exponential_backoff_then_stays_failed() {
        let frontier = CrawlFrontier::open_in_memory().unwrap();
        let url = "https://example.com/flaky";
        frontier.enqueue(url, "seed", 10, 0, 2, 0).unwrap();

        // Attempt 1 fails -> backoff 60_000 ms
        let entry = frontier.claim_next(0).unwrap().unwrap();
        frontier.mark_failed(&entry.url, Some(503), 1_000, 2).unwrap();
        assert_eq!(frontier.count_by_status(CrawlStatus::Pending).unwrap(), 1);
        assert!(frontier.claim_next(60_999).unwrap().is_none());

        // Attempt 2 fails -> backoff 120_000 ms
        let entry = frontier.claim_next(61_000).unwrap().unwrap();
        assert_eq!(entry.retry_count, 1);
        frontier.mark_failed(&entry.url, Some(502), 61_000, 2).unwrap();
        assert!(frontier.claim_next(180_999).unwrap().is_none());

        // Attempt 3 fails -> exceeds max_retries=2, stays Failed
        let entry = frontier.claim_next(181_000).unwrap().unwrap();
        assert_eq!(entry.retry_count, 2);
        frontier.mark_failed(&entry.url, Some(500), 181_000, 2).unwrap();
        assert_eq!(frontier.count_by_status(CrawlStatus::Failed).unwrap(), 1);
        assert_eq!(frontier.count_by_status(CrawlStatus::Pending).unwrap(), 0);
    }

    #[test]
    fn recovers_in_progress_rows_back_to_pending() {
        let frontier = CrawlFrontier::open_in_memory().unwrap();
        frontier
            .enqueue("https://example.com/a", "seed", 10, 0, 2, 1000)
            .unwrap();
        frontier
            .enqueue("https://example.com/b", "seed", 5, 0, 2, 1000)
            .unwrap();

        let _ = frontier.claim_next(1000).unwrap().unwrap();
        let _ = frontier.claim_next(1000).unwrap().unwrap();
        assert_eq!(frontier.count_by_status(CrawlStatus::InProgress).unwrap(), 2);

        let recovered = frontier.recover_in_progress().unwrap();
        assert_eq!(recovered, 2);
        assert_eq!(frontier.count_by_status(CrawlStatus::InProgress).unwrap(), 0);
        assert_eq!(frontier.count_by_status(CrawlStatus::Pending).unwrap(), 2);
    }
}
