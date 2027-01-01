//! SSRF protection helpers for validating outbound crawler requests.

use std::net::{IpAddr, Ipv4Addr, Ipv6Addr, SocketAddr};

use krypt_search_common::SearchError;
use url::Url;

/// Returns `true` only if `ip` is a globally routable public IP address.
///
/// Rejects loopback, private RFC 1918, link-local, unspecified, broadcast,
/// multicast, CGNAT (`100.64.0.0/10`), documentation/benchmark ranges,
/// IPv6 unique-local (`fc00::/7`), IPv6 link-local (`fe80::/10`), and
/// IPv4-mapped IPv6 addresses targeting any non-public IPv4 address.
pub fn is_public_ip(ip: IpAddr) -> bool {
    match ip {
        IpAddr::V4(v4) => is_public_ipv4(v4),
        IpAddr::V6(v6) => is_public_ipv6(v6),
    }
}

fn is_public_ipv4(ip: Ipv4Addr) -> bool {
    let o = ip.octets();

    // Unspecified: 0.0.0.0/8
    if o[0] == 0 {
        return false;
    }
    // Private RFC 1918: 10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16
    if ip.is_private() {
        return false;
    }
    // CGNAT (RFC 6598): 100.64.0.0/10
    if o[0] == 100 && (64..=127).contains(&o[1]) {
        return false;
    }
    // Loopback: 127.0.0.0/8
    if ip.is_loopback() {
        return false;
    }
    // Link-local: 169.254.0.0/16
    if ip.is_link_local() {
        return false;
    }
    // IETF Protocol Assignments: 192.0.0.0/24
    if o[0] == 192 && o[1] == 0 && o[2] == 0 {
        return false;
    }
    // TEST-NET-1: 192.0.2.0/24
    if o[0] == 192 && o[1] == 0 && o[2] == 2 {
        return false;
    }
    // Benchmarking: 198.18.0.0/15
    if o[0] == 198 && (o[1] == 18 || o[1] == 19) {
        return false;
    }
    // TEST-NET-2: 198.51.100.0/24
    if o[0] == 198 && o[1] == 51 && o[2] == 100 {
        return false;
    }
    // TEST-NET-3: 203.0.113.0/24
    if o[0] == 203 && o[1] == 0 && o[2] == 113 {
        return false;
    }
    // Multicast: 224.0.0.0/4
    if ip.is_multicast() {
        return false;
    }
    // Reserved for future use: 240.0.0.0/4 & Broadcast: 255.255.255.255
    if o[0] >= 240 || ip.is_broadcast() {
        return false;
    }

    true
}

fn is_public_ipv6(ip: Ipv6Addr) -> bool {
    // Check IPv4-mapped IPv6 (::ffff:a.b.c.d) against IPv4 rules.
    if let Some(mapped) = ip.to_ipv4_mapped() {
        return is_public_ipv4(mapped);
    }

    // Loopback (::1), unspecified (::), multicast (ff00::/8)
    if ip.is_loopback() || ip.is_unspecified() || ip.is_multicast() {
        return false;
    }

    let segs = ip.segments();

    // Unique-local (fc00::/7)
    if (segs[0] & 0xfe00) == 0xfc00 {
        return false;
    }

    // Link-local unicast (fe80::/10)
    if (segs[0] & 0xffc0) == 0xfe80 {
        return false;
    }

    // Documentation prefix (2001:db8::/32)
    if segs[0] == 0x2001 && segs[1] == 0x0db8 {
        return false;
    }

    true
}

/// Validates that `url` uses `http`/`https` and resolves exclusively to
/// public IP addresses (unless `allow_private_for_tests` is `true`).
pub async fn validate_fetch_target(
    url: &Url,
    allow_private_for_tests: bool,
) -> Result<Vec<SocketAddr>, SearchError> {
    match url.scheme() {
        "http" | "https" => {}
        other => {
            return Err(SearchError::InvalidUrl(format!(
                "unsupported scheme '{other}'"
            )));
        }
    }

    let host = url
        .host_str()
        .ok_or_else(|| SearchError::InvalidUrl("URL is missing a host".to_string()))?;

    let port = url
        .port_or_known_default()
        .ok_or_else(|| SearchError::InvalidUrl("URL is missing a valid port".to_string()))?;

    let lookup_target = format!("{host}:{port}");
    let addrs: Vec<SocketAddr> = tokio::net::lookup_host(&lookup_target)
        .await
        .map_err(|err| SearchError::Fetch(format!("DNS lookup failed for {host}: {err}")))?
        .collect();

    if addrs.is_empty() {
        return Err(SearchError::Fetch(format!(
            "DNS lookup returned no addresses for {host}"
        )));
    }

    if !allow_private_for_tests {
        for addr in &addrs {
            if !is_public_ip(addr.ip()) {
                return Err(SearchError::BlockedByPolicy(format!(
                    "target {host} resolved to non-public IP {}",
                    addr.ip()
                )));
            }
        }
    }

    Ok(addrs)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::str::FromStr;

    fn ip(s: &str) -> IpAddr {
        IpAddr::from_str(s).expect("valid IP literal")
    }

    #[test]
    fn blocks_non_public_ipv4() {
        assert!(!is_public_ip(ip("0.0.0.0")));
        assert!(!is_public_ip(ip("0.1.2.3")));
        assert!(!is_public_ip(ip("127.0.0.1")));
        assert!(!is_public_ip(ip("127.255.255.254")));
        assert!(!is_public_ip(ip("10.0.0.1")));
        assert!(!is_public_ip(ip("172.16.0.1")));
        assert!(!is_public_ip(ip("172.31.255.254")));
        assert!(!is_public_ip(ip("192.168.1.1")));
        assert!(!is_public_ip(ip("169.254.169.254")));
        assert!(!is_public_ip(ip("100.64.0.1")));
        assert!(!is_public_ip(ip("100.127.255.254")));
        assert!(!is_public_ip(ip("192.0.2.1")));
        assert!(!is_public_ip(ip("198.18.0.1")));
        assert!(!is_public_ip(ip("198.51.100.1")));
        assert!(!is_public_ip(ip("203.0.113.1")));
        assert!(!is_public_ip(ip("224.0.0.1")));
        assert!(!is_public_ip(ip("240.0.0.1")));
        assert!(!is_public_ip(ip("255.255.255.255")));
    }

    #[test]
    fn blocks_non_public_ipv6_and_mapped() {
        assert!(!is_public_ip(ip("::")));
        assert!(!is_public_ip(ip("::1")));
        assert!(!is_public_ip(ip("fc00::1")));
        assert!(!is_public_ip(ip("fd12:3456:789a::1")));
        assert!(!is_public_ip(ip("fe80::1")));
        assert!(!is_public_ip(ip("ff02::1")));
        assert!(!is_public_ip(ip("2001:db8::1")));
        // IPv4-mapped IPv6 pointing at private/loopback/link-local
        assert!(!is_public_ip(ip("::ffff:127.0.0.1")));
        assert!(!is_public_ip(ip("::ffff:10.0.0.1")));
        assert!(!is_public_ip(ip("::ffff:169.254.169.254")));
        assert!(!is_public_ip(ip("::ffff:192.168.0.1")));
    }

    #[test]
    fn allows_public_ips() {
        assert!(is_public_ip(ip("1.1.1.1")));
        assert!(is_public_ip(ip("8.8.8.8")));
        assert!(is_public_ip(ip("93.184.216.34")));
        assert!(is_public_ip(ip("172.15.255.255")));
        assert!(is_public_ip(ip("172.32.0.1")));
        assert!(is_public_ip(ip("100.63.255.255")));
        assert!(is_public_ip(ip("100.128.0.1")));
        assert!(is_public_ip(ip("2606:2800:220:1:248:1893:25c8:1946")));
        assert!(is_public_ip(ip("::ffff:93.184.216.34")));
    }

    #[tokio::test]
    async fn validate_fetch_target_blocks_loopback_and_bad_scheme() {
        let ftp = Url::parse("ftp://example.com/file").unwrap();
        assert!(validate_fetch_target(&ftp, false).await.is_err());

        let local = Url::parse("http://127.0.0.1:8080/").unwrap();
        assert!(validate_fetch_target(&local, false).await.is_err());
        assert!(validate_fetch_target(&local, true).await.is_ok());
    }
}
