package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget

class DomainMatcher(
    extraTikTokDomains: Set<String> = emptySet(),
) {
    private val tikTokSuffixes: Set<String> = (DEFAULT_TIKTOK_DOMAINS + extraTikTokDomains)
        .map { normalize(it) }
        .filter { it.isNotEmpty() }
        .toSet()

    fun isTikTokDomain(domain: String): Boolean {
        val normalized = normalize(domain)
        if (normalized.isEmpty()) return false
        return tikTokSuffixes.any { suffix ->
            normalized == suffix || normalized.endsWith(".$suffix")
        }
    }

    fun matchTarget(domain: String): BlockTarget? =
        if (isTikTokDomain(domain)) BlockTarget.TIKTOK else null

    companion object {
        val DEFAULT_TIKTOK_DOMAINS: Set<String> = setOf(
            "tiktok.com",
            "tiktokv.com",
            "tiktokv.us",
            "tiktokcdn.com",
            "tiktokcdn-us.com",
            "tiktokcdn-eu.com",
            "tiktokcdn-in.com",
            "tiktokw.us",
            "tiktokw.eu",
            "ttwstatic.com",
            "musical.ly",
            "muscdn.com",
            "byteoversea.com",
            "ibytedtos.com",
            "ibyteimg.com",
            "ipstatp.com",
            "snssdk.com",
            "douyin.com",
            "douyincdn.com",
            "douyinpic.com",
            "douyinvod.com",
            "iesdouyin.com",
        )

        internal fun normalize(raw: String): String =
            raw.trim().lowercase().trimEnd('.')
    }
}
