package dev.krypt.privacy

import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isHostMatching
import dev.krypt.core.common.isInternalUrl

enum class ResourceType {
    SCRIPT,
    IMAGE,
    XHR,
    SUBDOCUMENT,
    STYLESHEET,
    FONT,
    MEDIA,
    OTHER,
}

data class FilterRule(
    val domain: String,
    val isException: Boolean,
    val category: BlockCategory,
    val thirdPartyOnly: Boolean,
    val resourceTypes: Set<ResourceType>,
)

data class FilterResult(
    val blocked: Boolean,
    val matchedDomain: String? = null,
    val category: BlockCategory? = null,
    val reason: String,
)

class DomainFilterEngine(
    rules: List<FilterRule>,
) {
    private val blockRulesByDomain: Map<String, List<FilterRule>>
    private val exceptionRulesByDomain: Map<String, List<FilterRule>>

    val blockRuleCount: Int
    val exceptionRuleCount: Int

    init {
        val blocks = LinkedHashMap<String, MutableList<FilterRule>>()
        val exceptions = LinkedHashMap<String, MutableList<FilterRule>>()
        var blockCount = 0
        var exceptionCount = 0

        for (rawRule in rules) {
            val domain = rawRule.domain.trim().lowercase().trimStart('.').trimEnd('.')
            if (domain.isEmpty()) continue
            val rule = rawRule.copy(domain = domain)
            if (rule.isException) {
                exceptions.getOrPut(domain) { mutableListOf() }.add(rule)
                exceptionCount++
            } else {
                blocks.getOrPut(domain) { mutableListOf() }.add(rule)
                blockCount++
            }
        }

        blockRulesByDomain = blocks
        exceptionRulesByDomain = exceptions
        blockRuleCount = blockCount
        exceptionRuleCount = exceptionCount
    }

    fun shouldBlock(
        requestUrl: String,
        pageUrl: String?,
        resourceType: ResourceType = ResourceType.OTHER,
        privacySettings: PrivacySettings = PrivacySettings(),
    ): FilterResult {
        if (privacySettings.trackingProtectionLevel == TrackingProtectionLevel.OFF) {
            return FilterResult(blocked = false, reason = "Tracking protection is off")
        }

        if (isInternalUrl(requestUrl)) {
            return FilterResult(blocked = false, reason = "Internal URL")
        }

        if (!pageUrl.isNullOrBlank() && privacySettings.isSiteExcepted(pageUrl)) {
            return FilterResult(blocked = false, reason = "Site is allowlisted by user")
        }

        val requestHost = extractHost(requestUrl)
            ?: return FilterResult(blocked = false, reason = "No host to evaluate")

        val pageHost = pageUrl?.takeIf { it.isNotBlank() && !isInternalUrl(it) }?.let(::extractHost)
        val isThirdParty = if (pageHost != null) isThirdPartyRequest(requestHost, pageHost) else false

        val candidateDomains = domainSuffixes(requestHost)

        for (candidate in candidateDomains) {
            val exceptions = exceptionRulesByDomain[candidate] ?: continue
            val matched = exceptions.firstOrNull { ruleMatches(it, isThirdParty, resourceType) }
            if (matched != null) {
                return FilterResult(
                    blocked = false,
                    matchedDomain = matched.domain,
                    category = matched.category,
                    reason = "Allowlisted by @@||${matched.domain}^",
                )
            }
        }

        for (candidate in candidateDomains) {
            val blockRules = blockRulesByDomain[candidate] ?: continue
            val matched = blockRules.firstOrNull { rule ->
                ruleMatches(rule, isThirdParty, resourceType) &&
                    isCategoryEnabled(rule.category, privacySettings) &&
                    isAllowedByProtectionLevel(privacySettings.trackingProtectionLevel, pageHost, isThirdParty)
            }
            if (matched != null) {
                return FilterResult(
                    blocked = true,
                    matchedDomain = matched.domain,
                    category = matched.category,
                    reason = "Blocked by ||${matched.domain}^ (${matched.category.name.lowercase()})",
                )
            }
        }

        return FilterResult(blocked = false, reason = "No matching rule")
    }

    private fun ruleMatches(
        rule: FilterRule,
        isThirdParty: Boolean,
        resourceType: ResourceType,
    ): Boolean {
        if (rule.thirdPartyOnly && !isThirdParty) return false
        if (rule.resourceTypes.isNotEmpty() && resourceType !in rule.resourceTypes) return false
        return true
    }

    private fun isCategoryEnabled(category: BlockCategory, settings: PrivacySettings): Boolean {
        return when (category) {
            BlockCategory.AD -> settings.adFilteringEnabled
            BlockCategory.FINGERPRINTER -> settings.blockFingerprinting
            BlockCategory.CRYPTOMINER -> settings.blockCryptominers
            BlockCategory.SOCIAL -> settings.blockSocialTrackers
            BlockCategory.TRACKER,
            BlockCategory.ANALYTICS,
            BlockCategory.COOKIE,
            BlockCategory.SAFE_BROWSING,
            BlockCategory.OTHER,
            -> true
        }
    }

    private fun isAllowedByProtectionLevel(
        level: TrackingProtectionLevel,
        pageHost: String?,
        isThirdParty: Boolean,
    ): Boolean {
        return when (level) {
            TrackingProtectionLevel.OFF -> false
            TrackingProtectionLevel.STANDARD -> pageHost == null || isThirdParty
            TrackingProtectionLevel.STRICT -> true
        }
    }

    private fun isThirdPartyRequest(requestHost: String, pageHost: String): Boolean {
        if (isHostMatching(requestHost, pageHost) || isHostMatching(pageHost, requestHost)) {
            return false
        }
        return registrableDomainKey(requestHost) != registrableDomainKey(pageHost)
    }

    private fun registrableDomainKey(host: String): String {
        val labels = host.trim().lowercase().trimEnd('.').split('.')
        if (labels.size <= 2) return labels.joinToString(".")
        val lastTwo = labels.takeLast(2).joinToString(".")
        return if (lastTwo in TWO_PART_PUBLIC_SUFFIXES && labels.size >= 3) {
            labels.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    private fun domainSuffixes(host: String): List<String> {
        val labels = host.trim().lowercase().trimEnd('.').split('.')
        val result = ArrayList<String>(labels.size)
        for (i in labels.indices) {
            val suffix = labels.subList(i, labels.size).joinToString(".")
            if (suffix.isNotEmpty()) {
                result.add(suffix)
            }
        }
        return result
    }

    companion object {
        private val DOMAIN_RULE_CHARS_REGEX = Regex("^[a-z0-9.-]+$")

        private val TWO_PART_PUBLIC_SUFFIXES = setOf(
            "co.uk", "org.uk", "ac.uk", "gov.uk",
            "com.au", "net.au", "org.au",
            "co.jp", "ne.jp", "or.jp",
            "co.nz", "com.br", "co.in",
        )

        fun parseRules(
            lines: Sequence<String>,
            defaultCategory: BlockCategory = BlockCategory.TRACKER,
        ): DomainFilterEngine {
            val rules = mutableListOf<FilterRule>()
            for (rawLine in lines) {
                parseRuleLine(rawLine, defaultCategory)?.let(rules::add)
            }
            return DomainFilterEngine(rules)
        }

        private fun parseRuleLine(rawLine: String, defaultCategory: BlockCategory): FilterRule? {
            val line = rawLine.trim()
            if (line.isEmpty()) return null
            if (line.startsWith('!') || line.startsWith('[')) return null

            // Ignore cosmetic/element-hiding rules in this network-level domain engine.
            if (line.contains("##") || line.contains("#@#") || line.contains("#?#") || line.contains("#$#")) {
                return null
            }

            val isException = line.startsWith("@@")
            val body = if (isException) line.removePrefix("@@") else line
            if (!body.startsWith("||")) return null

            val withoutPrefix = body.removePrefix("||")
            val optionsSeparator = withoutPrefix.indexOf('$')
            val targetPart = if (optionsSeparator == -1) {
                withoutPrefix
            } else {
                withoutPrefix.substring(0, optionsSeparator)
            }
            val optionsPart = if (optionsSeparator == -1) {
                ""
            } else {
                withoutPrefix.substring(optionsSeparator + 1)
            }

            val domainPart = targetPart.trimEnd('^').lowercase()
            if (domainPart.isEmpty() || domainPart.contains('/') || domainPart.contains('*')) {
                return null
            }
            if (!DOMAIN_RULE_CHARS_REGEX.matches(domainPart) || !domainPart.contains('.')) {
                return null
            }

            var thirdPartyOnly = false
            val resourceTypes = mutableSetOf<ResourceType>()

            if (optionsPart.isNotBlank()) {
                val options = optionsPart.split(',')
                for (rawOption in options) {
                    val option = rawOption.trim().lowercase()
                    when (option) {
                        "third-party", "3p" -> thirdPartyOnly = true
                        "script" -> resourceTypes.add(ResourceType.SCRIPT)
                        "image" -> resourceTypes.add(ResourceType.IMAGE)
                        "xmlhttprequest", "xhr" -> resourceTypes.add(ResourceType.XHR)
                        "subdocument" -> resourceTypes.add(ResourceType.SUBDOCUMENT)
                        "stylesheet" -> resourceTypes.add(ResourceType.STYLESHEET)
                        "font" -> resourceTypes.add(ResourceType.FONT)
                        "media" -> resourceTypes.add(ResourceType.MEDIA)
                        "other" -> resourceTypes.add(ResourceType.OTHER)
                    }
                }
            }

            return FilterRule(
                domain = domainPart,
                isException = isException,
                category = defaultCategory,
                thirdPartyOnly = thirdPartyOnly,
                resourceTypes = resourceTypes,
            )
        }
    }
}

/**
 * Minimal curated starter domain list for local testing and baseline protection.
 * Pending downloadable EasyList/EasyPrivacy subscription updates in M3.
 */
object StarterFilterLists {
    val adDomains: List<String> = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adnxs.com",
        "pubmatic.com",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
    )

    val analyticsAndTrackerDomains: List<String> = listOf(
        "google-analytics.com",
        "googletagmanager.com",
        "scorecardresearch.com",
        "hotjar.com",
        "segment.io",
        "mixpanel.com",
        "amplitude.com",
        "quantserve.com",
    )

    val socialTrackerDomains: List<String> = listOf(
        "connect.facebook.net",
        "analytics.tiktok.com",
        "platform.twitter.com",
        "snap.licdn.com",
    )

    val fingerprinterDomains: List<String> = listOf(
        "fpjs.io",
        "fingerprintjs.com",
        "iovation.com",
    )

    val cryptominerDomains: List<String> = listOf(
        "coinhive.com",
        "coin-hive.com",
        "cryptoloot.pro",
    )

    fun buildRules(): List<FilterRule> = buildList {
        adDomains.forEach { domain ->
            add(FilterRule(domain, isException = false, category = BlockCategory.AD, thirdPartyOnly = true, resourceTypes = emptySet()))
        }
        analyticsAndTrackerDomains.forEach { domain ->
            add(FilterRule(domain, isException = false, category = BlockCategory.ANALYTICS, thirdPartyOnly = true, resourceTypes = emptySet()))
        }
        socialTrackerDomains.forEach { domain ->
            add(FilterRule(domain, isException = false, category = BlockCategory.SOCIAL, thirdPartyOnly = true, resourceTypes = emptySet()))
        }
        fingerprinterDomains.forEach { domain ->
            add(FilterRule(domain, isException = false, category = BlockCategory.FINGERPRINTER, thirdPartyOnly = false, resourceTypes = emptySet()))
        }
        cryptominerDomains.forEach { domain ->
            add(FilterRule(domain, isException = false, category = BlockCategory.CRYPTOMINER, thirdPartyOnly = false, resourceTypes = emptySet()))
        }
    }

    fun buildDefaultEngine(): DomainFilterEngine = DomainFilterEngine(buildRules())
}
