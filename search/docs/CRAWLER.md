# Crawler & Safety

## User-Agent

`KRYPTBot/0.1 (+https://github.com/preetox/krypt)`

## RFC 9309 robots.txt

- Matches the specific `KRYPTBot` user-agent token (case-insensitive) and falls back to `*`.
- Applies longest-match precedence between `Allow` and `Disallow` (ties favor `Allow`).
- Supports wildcard `*` and end-anchor `$`.
- Extracts `Crawl-delay:` and `Sitemap:` directives.
- Respects `<meta name="robots" content="noindex, nofollow">` during extraction.

## SSRF protection

Before every request **and every redirect hop**:
1. Only `http` and `https` schemes are allowed.
2. DNS is resolved explicitly via `tokio::net::lookup_host`.
3. If **any** resolved IP is loopback (`127.0.0.0/8`, `::1`), RFC 1918 private (`10/8`, `172.16/12`, `192.168/16`), link-local (`169.254/16`, `fe80::/10`), CGNAT (`100.64/10`), unspecified, broadcast, multicast, or an IPv4-mapped IPv6 address targeting any of those, the request is rejected.
4. Redirects are handled manually (`redirect::Policy::none()`) up to a strict hop limit.
5. Response bodies are capped at 2 MB and restricted to HTML/XHTML (or plain text for `robots.txt`).
6. Page JavaScript is never executed by the crawler.

The `allow_private_for_tests` flag exists solely for local fixture integration tests and defaults to `false`.
