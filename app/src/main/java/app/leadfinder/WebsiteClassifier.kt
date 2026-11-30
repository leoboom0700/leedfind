package app.leadfinder

/**
 * Определяет, есть ли у бизнеса настоящий сайт.
 * Пустые значения, null, пробелы, заглушки ("-", "нет") и мусор без домена считаются отсутствием ссылки.
 * Соцсети, мессенджеры, агрегаторы и карточки карт — это не сайт (SOCIAL_ONLY).
 */
object WebsiteClassifier {
    data class Url(val host: String, val path: String)

    private val aggregatorHosts = listOf(
        "vk.com", "vk.ru", "vk.cc", "vkontakte.ru", "ok.ru",
        "t.me", "telegram.me", "telegram.org", "telegram.dog",
        "instagram.com", "facebook.com", "fb.com", "fb.me", "m.me", "threads.net",
        "wa.me", "whatsapp.com", "viber.com", "viber.click",
        "youtube.com", "youtu.be", "tiktok.com", "twitter.com", "x.com", "pinterest.com", "dzen.ru",
        "avito.ru", "youla.ru", "hh.ru", "zoon.ru", "yell.ru", "flamp.ru", "profi.ru",
        "tripadvisor.com", "tripadvisor.ru",
        "2gis.ru", "2gis.com", "2gis.kz", "2gis.ae", "2gis.kg", "2gis.uz",
        "g.page", "goo.gl", "maps.app.goo.gl", "maps.google.com", "maps.yandex.ru", "maps.yandex.com",
        "linktr.ee", "taplink.cc", "taplink.at", "taplink.ru"
    )
    private val yandexHosts = listOf("yandex.ru", "yandex.com", "yandex.kz", "yandex.by", "yandex.uz", "ya.ru")
    private val googleHosts = listOf("google.com", "google.ru", "google.kz", "google.by")
    private val yandexMapPaths = listOf("/maps", "/web-maps", "/profile", "/sprav", "/uslugi")
    private val placeholders = setOf("-", "—", "–", "нет", "нету", "null", "none", "n/a", "na", "отсутствует")
    private val splitter = Regex("[\\s,;]+")

    fun parse(raw: String?): List<Url> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(splitter).mapNotNull { parseOne(it) }
    }

    private fun parseOne(token: String): Url? {
        var s = token.trim().trim('"', '\'', '<', '>', '(', ')')
        if (s.isEmpty() || s.lowercase() in placeholders) return null
        val lower = s.lowercase()
        if (lower.startsWith("mailto:") || lower.startsWith("tel:")) return null
        s = s.substringAfter("://", s).removePrefix("//")
        val cut = s.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val hostPort = if (cut < 0) s else s.substring(0, cut)
        val path = if (cut < 0) "" else s.substring(cut)
        val host = hostPort.substringAfterLast('@').substringBefore(':').lowercase().removePrefix("www.").trimEnd('.')
        if (!host.contains('.') || !host.split('.').all { it.isNotEmpty() }) return null
        return Url(host, path)
    }

    private fun matches(host: String, d: String) = host == d || host.endsWith(".$d")

    fun isAggregator(u: Url): Boolean {
        if (aggregatorHosts.any { matches(u.host, it) }) return true
        val p = u.path.lowercase()
        if (yandexHosts.any { matches(u.host, it) } && yandexMapPaths.any { p.startsWith(it) }) return true
        if (googleHosts.any { matches(u.host, it) } && p.startsWith("/maps")) return true
        return false
    }

    fun classify(rawUrls: List<String?>): WebsiteStatus {
        val parsed = rawUrls.flatMap { parse(it) }
        return when {
            parsed.isEmpty() -> WebsiteStatus.NONE
            parsed.all { isAggregator(it) } -> WebsiteStatus.SOCIAL_ONLY
            else -> WebsiteStatus.REAL
        }
    }
}
