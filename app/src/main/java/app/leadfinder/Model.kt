package app.leadfinder

enum class Source(val label: String) { GOOGLE("Google"), YANDEX("Яндекс"), GIS("2ГИС") }

enum class WebsiteStatus(val label: String) {
    NONE("Сайта нет"),
    SOCIAL_ONLY("Только соцсети/мессенджеры"),
    REAL("Есть сайт")
}

data class SourceRef(val source: Source, val id: String, val url: String) {
    val key: String get() = "${source.name}:$id"
}

data class Lead(
    val name: String,
    val address: String,
    val lat: Double?,
    val lon: Double?,
    val phones: List<String>,
    val category: String,
    val rating: Double?,
    val reviews: Int?,
    val urls: List<String>,
    val refs: List<SourceRef>,
) {
    val website: WebsiteStatus get() = WebsiteClassifier.classify(urls)
    val sources: List<Source> get() = refs.map { it.source }.distinct()
    val primaryKey: String get() = refs.minOfOrNull { it.key } ?: name
    fun isFavorite(favs: Set<String>): Boolean = refs.any { it.key in favs }
}

/** Всё, что вводит пользователь на экране поиска. Поля-числа хранятся строками. */
data class Form(
    val niche: String = "",
    val city: String = "",
    val sources: Set<Source> = Source.values().toSet(),
    val lat: String = "",
    val lon: String = "",
    val radiusKm: String = "",
    val includeSocial: Boolean = true,
    val needPhone: Boolean = true,
    val minRating: String = "",
    val maxRating: String = "",
    val minReviews: String = "",
    val maxReviews: String = "",
) {
    fun siteOk(w: WebsiteStatus): Boolean =
        w == WebsiteStatus.NONE || (includeSocial && w == WebsiteStatus.SOCIAL_ONLY)
}

data class SearchQuery(
    val niche: String,
    val city: String,
    val sources: Set<Source>,
    val lat: Double?,
    val lon: Double?,
    val radiusKm: Double?,
) {
    val hasCenter: Boolean get() = lat != null && lon != null && (radiusKm ?: 0.0) > 0
    val text: String get() = listOf(niche, city).filter { it.isNotBlank() }.joinToString(" ")
}

data class AppSettings(
    val googleKey: String = "",
    val yandexKey: String = "",
    val gisKey: String = "",
    val proxy: String = "",
    val delayMs: Long = 400,
    val maxPerSource: Int = 120,
)

fun String.num(): Double? = trim().replace(',', '.').toDoubleOrNull()
