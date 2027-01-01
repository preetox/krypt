use krypt_url::{is_host_matching, parse_input, sanitize_external_url, SearchEngine};
use std::hint::black_box;
use std::time::Instant;

fn main() {
    let inputs = [
        "https://developer.mozilla.org/en-US/docs/Web/API",
        "github.com/mozilla/geckoview",
        "localhost:3000/dashboard",
        "rust android uniffi browser architecture",
        "javascript:alert(1)",
        "file:///etc/passwd",
        "127.0.0.1:8080/health",
        "www.wikipedia.org/wiki/Rust_(programming_language)",
        "privacy first android browser",
        "https://duckduckgo.com/?q=krypt",
    ];
    let iterations = 50_000usize;

    let start = Instant::now();
    let mut nav_count = 0usize;
    for _ in 0..iterations {
        for input in &inputs {
            if matches!(
                parse_input(black_box(input), SearchEngine::DuckDuckGo),
                krypt_url::ParsedInput::Navigate { .. }
            ) {
                nav_count += 1;
            }
        }
    }
    let parse_elapsed = start.elapsed();

    let host_start = Instant::now();
    let mut match_count = 0usize;
    for _ in 0..iterations {
        if is_host_matching(black_box("a.b.tracker.example.com"), black_box("tracker.example.com"))
        {
            match_count += 1;
        }
        if is_host_matching(black_box("nottracker.example.com"), black_box("tracker.example.com")) {
            match_count += 1;
        }
    }
    let host_elapsed = host_start.elapsed();

    let san_start = Instant::now();
    let mut safe_count = 0usize;
    for _ in 0..iterations {
        for input in &inputs {
            if sanitize_external_url(Some(black_box(input))).is_some() {
                safe_count += 1;
            }
        }
    }
    let san_elapsed = san_start.elapsed();

    let total_parse_calls = iterations * inputs.len();
    println!(
        "krypt-url parse_input: {} calls in {:.2} ms ({:.0} ns/op, nav_count={})",
        total_parse_calls,
        parse_elapsed.as_secs_f64() * 1000.0,
        parse_elapsed.as_nanos() as f64 / total_parse_calls as f64,
        nav_count
    );
    let total_host_calls = iterations * 2;
    println!(
        "krypt-url is_host_matching: {} calls in {:.2} ms ({:.0} ns/op, matches={})",
        total_host_calls,
        host_elapsed.as_secs_f64() * 1000.0,
        host_elapsed.as_nanos() as f64 / total_host_calls as f64,
        match_count
    );
    println!(
        "krypt-url sanitize_external_url: {} calls in {:.2} ms ({:.0} ns/op, safe={})",
        total_parse_calls,
        san_elapsed.as_secs_f64() * 1000.0,
        san_elapsed.as_nanos() as f64 / total_parse_calls as f64,
        safe_count
    );
}
