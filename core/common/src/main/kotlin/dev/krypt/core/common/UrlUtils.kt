package dev.krypt.core.common

import java.net.URI

sealed interface ParsedInput {
    data class Navigate(val url: String) : ParsedInput
    data class Search(val query: String, val url: String) : ParsedInput
    data object Empty : ParsedInput
}

private val DANGEROUS_SCHEMES = listOf(
    "javascript:",
    "file:",
    "data:",
    "content:",
    "vbscript:",
)

private val DOMAIN_LABEL_REGEX = Regex("^[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$")
private val TLD_REGEX = Regex("^(?:[a-zA-Z]{2,}|xn--[a-zA-Z0-9-]+)$")
private val HAS_WHITESPACE_REGEX = Regex("\\s")
private val CONTROL_CHARS_REGEX = Regex("[\\u0000-\\u001F\\u007F]")

fun parseInput(raw: String, searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO): ParsedInput {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ParsedInput.Empty

    val lower = trimmed.lowercase()

    if (lower == "about:blank") {
        return ParsedInput.Navigate("about:blank")
    }

    // Never execute dangerous schemes typed into the address bar; treat as a search query instead.
    if (DANGEROUS_SCHEMES.any { lower.startsWith(it) }) {
        return ParsedInput.Search(query = trimmed, url = searchEngine.buildSearchUrl(trimmed))
    }

    if (HAS_WHITESPACE_REGEX.containsMatchIn(trimmed) || CONTROL_CHARS_REGEX.containsMatchIn(trimmed)) {
        return ParsedInput.Search(query = trimmed, url = searchEngine.buildSearchUrl(trimmed))
    }

    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        val schemeLength = trimmed.indexOf("://")
        val normalized = trimmed.substring(0, schemeLength).lowercase() + trimmed.substring(schemeLength)
        return if (extractHost(normalized) != null) {
            ParsedInput.Navigate(normalized)
        } else {
            ParsedInput.Search(query = trimmed, url = searchEngine.buildSearchUrl(trimmed))
        }
    }

    val bareTarget = parseBareHostAuthority(trimmed)
    if (bareTarget != null) {
        val scheme = if (isLoopbackHost(bareTarget)) "http://" else "https://"
        return ParsedInput.Navigate(scheme + trimmed)
    }

    return ParsedInput.Search(query = trimmed, url = searchEngine.buildSearchUrl(trimmed))
}

fun extractHost(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return null

    val uriHost = runCatching { URI(trimmed).host }.getOrNull()
    if (!uriHost.isNullOrBlank()) {
        return normalizeExtractedHost(uriHost)
    }

    // Fallback for URLs containing characters URI rejects (e.g., underscores in subdomains).
    val schemeSep = trimmed.indexOf("://")
    if (schemeSep == -1) return null

    val afterScheme = trimmed.substring(schemeSep + 3)
    val authorityEnd = afterScheme.indexOfAny(charArrayOf('/', '?', '#'))
    val authority = if (authorityEnd == -1) afterScheme else afterScheme.substring(0, authorityEnd)
    if (authority.isEmpty()) return null

    // Strip optional userinfo ("user:pass@host").
    val hostAndPort = authority.substringAfterLast('@')
    if (hostAndPort.isEmpty()) return null

    val hostOnly = if (hostAndPort.startsWith('[')) {
        val closeBracket = hostAndPort.indexOf(']')
        if (closeBracket == -1) return null
        hostAndPort.substring(0, closeBracket + 1)
    } else {
        hostAndPort.substringBefore(':')
    }

    if (hostOnly.isBlank() || HAS_WHITESPACE_REGEX.containsMatchIn(hostOnly)) return null
    return normalizeExtractedHost(hostOnly)
}

fun displayHost(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    if (isInternalUrl(trimmed)) return if (trimmed.equals("about:blank", ignoreCase = true)) "about:blank" else trimmed
    return extractHost(trimmed)?.removePrefix("www.") ?: trimmed
}

fun isSecureUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://", ignoreCase = true) && extractHost(trimmed) != null
}

fun isInternalUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower == "about:blank" || lower.startsWith("krypt://")
}

fun sanitizeExternalUrl(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()
    if (CONTROL_CHARS_REGEX.containsMatchIn(trimmed)) return null

    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null

    val host = uri.host
    if (host.isNullOrBlank()) return null

    val schemeSep = trimmed.indexOf("://")
    if (schemeSep == -1) return null
    return scheme + trimmed.substring(schemeSep)
}

fun looksLikeUrl(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    if (HAS_WHITESPACE_REGEX.containsMatchIn(trimmed) || CONTROL_CHARS_REGEX.containsMatchIn(trimmed)) return false

    val lower = trimmed.lowercase()
    if (DANGEROUS_SCHEMES.any { lower.startsWith(it) }) return false

    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        return extractHost(trimmed) != null
    }

    return parseBareHostAuthority(trimmed) != null
}

fun isHostMatching(host: String, ruleDomain: String): Boolean {
    val normalizedHost = host.trim().lowercase().trimEnd('.')
    val normalizedRule = ruleDomain.trim().lowercase().trimStart('.').trimEnd('.')
    if (normalizedHost.isEmpty() || normalizedRule.isEmpty()) return false
    return normalizedHost == normalizedRule || normalizedHost.endsWith(".$normalizedRule")
}

private fun normalizeExtractedHost(rawHost: String): String {
    return rawHost.trim().lowercase().trimEnd('.')
}

private fun parseBareHostAuthority(input: String): String? {
    val authorityEnd = input.indexOfAny(charArrayOf('/', '?', '#'))
    val authority = if (authorityEnd == -1) input else input.substring(0, authorityEnd)
    if (authority.isEmpty() || authority.contains('@')) return null

    val host: String
    val portIndex = authority.indexOf(':')
    if (portIndex != -1) {
        if (authority.indexOf(':', portIndex + 1) != -1) return null
        host = authority.substring(0, portIndex)
        val portStr = authority.substring(portIndex + 1)
        val port = portStr.toIntOrNull() ?: return null
        if (port !in 1..65535) return null
    } else {
        host = authority
    }

    val lowerHost = host.lowercase()
    if (lowerHost == "localhost") return lowerHost
    if (isValidIpv4(lowerHost)) return lowerHost
    if (isValidDomain(lowerHost)) return lowerHost
    return null
}

private fun isLoopbackHost(host: String): Boolean {
    if (host == "localhost") return true
    if (isValidIpv4(host) && host.startsWith("127.")) return true
    return false
}

private fun isValidIpv4(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return false
    return parts.all { part ->
        if (part.isEmpty() || part.length > 3) return false
        if (!part.all { it.isDigit() }) return false
        if (part.length > 1 && part.startsWith('0')) return false
        val value = part.toIntOrNull() ?: return false
        value in 0..255
    }
}

private fun isValidDomain(host: String): Boolean {
    if (host.length > 253 || host.startsWith('.') || host.endsWith('.')) return false
    val labels = host.split('.')
    if (labels.size < 2) return false
    if (!TLD_REGEX.matches(labels.last())) return false
    return labels.all { DOMAIN_LABEL_REGEX.matches(it) }
}
