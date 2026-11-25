package org.fossify.messages.classifier

enum class LinkRisk {
    SHORTENER,
    IP_ADDRESS,
    LOOKALIKE_CHARACTERS,
    HIDDEN_HOST,
    LONG_ADDRESS,
    ODD_EXTENSION,
    BRAND_LOOKALIKE,
}

/** A link that looks risky. [host] is the real address the link leads to. */
data class LinkFinding(val url: String, val host: String, val risks: List<LinkRisk>)

/**
 * Judges links by their shape alone. The app has no internet permission, so nothing is looked up: a link is
 * flagged only when its text has a known tell of a scam, never because a site was found to be bad.
 */
object LinkSafety {
    private const val LONG_ADDRESS_LABELS = 5
    private const val MIN_LABELS_FOR_SUBDOMAIN = 3
    private const val EXTENSION_START = "xn--"

    private val URL = Regex(
        "(?:https?://)?(?:[a-z0-9-]+\\.)+(?:ir|com|net|org|app|me|link|xyz|top|click|icu|cfd|shop|online|site|info|" +
            "biz|cc|ws|tk|ml|ga|cf|gq|live|vip|work|club|co|io|in|ly|gl|to|gd|at|buzz|cyou|sbs|monster)" +
            "(?::\\d+)?(?:/[^\\s]*)?|https?://\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d+)?(?:/[^\\s]*)?",
        RegexOption.IGNORE_CASE
    )
    private val IP_HOST = Regex("\\d{1,3}(?:\\.\\d{1,3}){3}")
    private val SCHEME = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)

    private val SHORTENERS = setOf(
        "bit.ly", "cutt.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "goo.gl", "ow.ly", "shorturl.at", "tiny.cc",
    )
    private val ODD_EXTENSIONS = setOf(
        "xyz", "top", "click", "icu", "cfd", "tk", "ml", "ga", "cf", "gq", "buzz", "cyou", "sbs", "monster",
    )
    private val BRAND_WORDS = listOf(
        "melli", "mellat", "saman", "parsian", "pasargad", "sepah", "tejarat", "refah", "keshavarzi", "maskan",
        "shaparak", "ayandeh", "digikala", "snapp", "irancell",
    )

    /** Findings for every risky link in [body]. Empty when there is none. */
    fun assess(body: String): List<LinkFinding> {
        return URL.findAll(body).mapNotNull { assessUrl(it.value.trimEnd('.', ',', ')', '،')) }.toList()
    }

    /** The finding for one link, or null when its shape is ordinary. */
    fun assessUrl(url: String): LinkFinding? {
        val host = hostOf(url)
        val risks = buildList {
            if (host in SHORTENERS) add(LinkRisk.SHORTENER)
            if (IP_HOST.matches(host)) add(LinkRisk.IP_ADDRESS)
            if (host.split('.').any { it.startsWith(EXTENSION_START) }) add(LinkRisk.LOOKALIKE_CHARACTERS)
            if (hasUserInfo(url)) add(LinkRisk.HIDDEN_HOST)
            if (host.split('.').size >= LONG_ADDRESS_LABELS) add(LinkRisk.LONG_ADDRESS)
            if (host.substringAfterLast('.') in ODD_EXTENSIONS) add(LinkRisk.ODD_EXTENSION)
            if (imitatesBrand(host)) add(LinkRisk.BRAND_LOOKALIKE)
        }
        return if (risks.isEmpty()) null else LinkFinding(url, host, risks)
    }

    /** The host a link leads to, lowercase, without scheme, credentials, port or path. */
    fun hostOf(url: String): String {
        val withoutScheme = url.replace(SCHEME, "")
        val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return authority.substringAfterLast('@').substringBefore(':').lowercase().trimEnd('.')
    }

    private fun hasUserInfo(url: String): Boolean {
        val withoutScheme = url.replace(SCHEME, "")
        return withoutScheme.substringBefore('/').contains('@')
    }

    /**
     * A bank or service name inside the address, but not as the site's own name: "melli.secure-login.xyz" or
     * "bank-melli.com" imitate a brand, while "bankmellat.ir" and "digikala.com" carry it as their own name.
     */
    private fun imitatesBrand(host: String): Boolean {
        val labels = host.split('.')
        if (labels.size < 2) return false
        val siteName = labels[labels.size - 2]
        return BRAND_WORDS.any { brand ->
            val inSubdomain = labels.size >= MIN_LABELS_FOR_SUBDOMAIN &&
                labels.dropLast(2).any { it.contains(brand) } && !siteName.contains(brand)
            val mixedName = siteName.contains(brand) && siteName.any { it == '-' || it.isDigit() }
            inSubdomain || mixedName
        }
    }
}
