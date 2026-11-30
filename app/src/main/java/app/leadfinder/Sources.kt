package app.leadfinder

import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.min

interface LeadSource {
    val source: Source
    suspend fun search(q: SearchQuery, st: AppSettings, http: OkHttpClient, progress: (String) -> Unit): List<Lead>
}

fun sourceOf(s: Source): LeadSource = when (s) {
    Source.GOOGLE -> GoogleSource
    Source.YANDEX -> YandexSource
    Source.GIS -> GisSource
}

/** Google Places API (New), Text Search. Не более 60 результатов на запрос (3 страницы по 20). */
object GoogleSource : LeadSource {
    override val source = Source.GOOGLE
    private const val MASK = "places.id,places.displayName,places.formattedAddress,places.location," +
        "places.internationalPhoneNumber,places.nationalPhoneNumber,places.websiteUri,places.rating," +
        "places.userRatingCount,places.googleMapsUri,places.primaryTypeDisplayName,places.businessStatus," +
        "nextPageToken"

    override suspend fun search(q: SearchQuery, st: AppSettings, http: OkHttpClient, progress: (String) -> Unit): List<Lead> {
        if (st.googleKey.isBlank()) throw SourceException(SourceException.Kind.NO_KEY, "нужен ключ Google Places API (Настройки)")
        val out = ArrayList<Lead>()
        var token: String? = null
        var page = 0
        do {
            page++
            progress("стр. $page · найдено ${out.size}")
            val body = JSONObject().put("textQuery", q.text).put("languageCode", "ru").put("pageSize", 20)
            token?.let { body.put("pageToken", it) }
            if (q.hasCenter) {
                val center = JSONObject().put("latitude", q.lat ?: 0.0).put("longitude", q.lon ?: 0.0)
                val radius = min((q.radiusKm ?: 1.0) * 1000, 50000.0)
                body.put("locationBias", JSONObject().put("circle", JSONObject().put("center", center).put("radius", radius)))
            }
            val req = Request.Builder()
                .url("https://places.googleapis.com/v1/places:searchText")
                .header("X-Goog-Api-Key", st.googleKey)
                .header("X-Goog-FieldMask", MASK)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            val json = Http.json(Http.get(http, req))
            for (p in json.optJSONArray("places").objects()) {
                if (p.s("businessStatus") == "CLOSED_PERMANENTLY") continue
                val id = p.s("id")
                val loc = p.optJSONObject("location")
                val phone = p.s("internationalPhoneNumber").ifBlank { p.s("nationalPhoneNumber") }
                out += Lead(
                    name = p.optJSONObject("displayName")?.s("text").orEmpty(),
                    address = p.s("formattedAddress"),
                    lat = loc?.d("latitude"),
                    lon = loc?.d("longitude"),
                    phones = if (phone.isBlank()) emptyList() else listOf(phone),
                    category = p.optJSONObject("primaryTypeDisplayName")?.s("text").orEmpty(),
                    rating = p.d("rating"),
                    reviews = p.i("userRatingCount") ?: 0, // Google не отдаёт поле, когда отзывов нет
                    urls = listOf(p.s("websiteUri")).filter { it.isNotBlank() },
                    refs = listOf(SourceRef(Source.GOOGLE, id, p.s("googleMapsUri").ifBlank { "https://www.google.com/maps/place/?q=place_id:$id" })),
                )
            }
            token = json.s("nextPageToken").ifBlank { null }
            if (token != null) delay(st.delayMs)
        } while (token != null && out.size < st.maxPerSource)
        return out
    }
}

/** Яндекс: API Поиска по организациям (search-maps.yandex.ru). Рейтинг этот API не отдаёт. */
object YandexSource : LeadSource {
    override val source = Source.YANDEX

    override suspend fun search(q: SearchQuery, st: AppSettings, http: OkHttpClient, progress: (String) -> Unit): List<Lead> {
        if (st.yandexKey.isBlank()) throw SourceException(SourceException.Kind.NO_KEY, "нужен ключ API Поиска по организациям (Настройки)")
        val out = ArrayList<Lead>()
        var skip = 0
        do {
            progress("позиция $skip · найдено ${out.size}")
            val ub = "https://search-maps.yandex.ru/v1/".toHttpUrl().newBuilder()
                .addQueryParameter("apikey", st.yandexKey)
                .addQueryParameter("text", q.text)
                .addQueryParameter("lang", "ru_RU")
                .addQueryParameter("type", "biz")
                .addQueryParameter("results", "50")
                .addQueryParameter("skip", skip.toString())
            if (q.hasCenter) {
                val lat0 = q.lat ?: 0.0
                val lon0 = q.lon ?: 0.0
                val rk = q.radiusKm ?: 1.0
                val dLat = rk * 2 / 111.0
                val dLon = rk * 2 / (111.0 * cos(Math.toRadians(lat0)).coerceAtLeast(0.1))
                ub.addQueryParameter("ll", "$lon0,$lat0").addQueryParameter("spn", "$dLon,$dLat").addQueryParameter("rspn", "1")
            }
            val json = Http.json(Http.get(http, Request.Builder().url(ub.build()).build()))
            val features = json.optJSONArray("features").objects()
            for (f in features) {
                val meta = f.optJSONObject("properties")?.optJSONObject("CompanyMetaData") ?: continue
                val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates")
                val lon = coords?.optDouble(0)?.takeUnless { it.isNaN() }
                val lat = coords?.optDouble(1)?.takeUnless { it.isNaN() }
                val id = meta.s("id")
                val urls = buildList {
                    meta.s("url").takeIf { it.isNotBlank() }?.let { add(it) }
                    meta.optJSONArray("Links").objects().forEach { l -> l.s("href").takeIf { it.isNotBlank() }?.let { add(it) } }
                }
                out += Lead(
                    name = meta.s("name"),
                    address = meta.s("address"),
                    lat = lat, lon = lon,
                    phones = meta.optJSONArray("Phones").objects().map { it.s("formatted") }.filter { it.isNotBlank() },
                    category = meta.optJSONArray("Categories").objects().map { it.s("name") }.filter { it.isNotBlank() }.take(2).joinToString(", "),
                    rating = null, reviews = null,
                    urls = urls,
                    refs = listOf(SourceRef(Source.YANDEX, id, "https://yandex.ru/maps/org/$id")),
                )
            }
            skip += 50
            if (features.size == 50) delay(st.delayMs)
        } while (features.size == 50 && out.size < st.maxPerSource && skip < 500)
        return out
    }
}

/** 2ГИС Places API 3.0 (catalog.api.2gis.com). */
object GisSource : LeadSource {
    override val source = Source.GIS
    private const val BASE = "https://catalog.api.2gis.com"
    private const val FIELDS = "items.point,items.contact_groups,items.rubrics,items.reviews,items.address_name"
    private val socialHosts = mapOf(
        "vkontakte" to "vk.com", "instagram" to "instagram.com", "facebook" to "facebook.com",
        "telegram" to "t.me", "whatsapp" to "wa.me", "viber" to "viber.com",
        "youtube" to "youtube.com", "odnoklassniki" to "ok.ru", "twitter" to "twitter.com"
    )

    private fun contactUrl(type: String, v: String): String {
        if (v.startsWith("http", ignoreCase = true) || (v.contains('.') && v.contains('/'))) return v
        val host = socialHosts[type] ?: return v
        return "https://$host/${v.trimStart('/', '@')}"
    }

    private suspend fun findRegion(city: String, st: AppSettings, http: OkHttpClient): String? = try {
        val url = "$BASE/2.0/region/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", city).addQueryParameter("key", st.gisKey).build()
        val json = Http.json(Http.get(http, Request.Builder().url(url).build()))
        json.optJSONObject("result")?.optJSONArray("items").objects().firstOrNull()?.s("id")?.ifBlank { null }
    } catch (e: SourceException) {
        if (e.kind == SourceException.Kind.AUTH) throw e else null
    }

    override suspend fun search(q: SearchQuery, st: AppSettings, http: OkHttpClient, progress: (String) -> Unit): List<Lead> {
        if (st.gisKey.isBlank()) throw SourceException(SourceException.Kind.NO_KEY, "нужен ключ 2ГИС Places API (Настройки)")
        var regionId: String? = null
        if (!q.hasCenter && q.city.isNotBlank()) {
            progress("определяю город…")
            regionId = findRegion(q.city, st, http)
        }
        val text = if (regionId != null || q.city.isBlank()) q.niche else q.text
        val out = ArrayList<Lead>()
        var page = 1
        while (out.size < st.maxPerSource) {
            progress("стр. $page · найдено ${out.size}")
            val ub = "$BASE/3.0/items".toHttpUrl().newBuilder()
                .addQueryParameter("q", text)
                .addQueryParameter("type", "branch")
                .addQueryParameter("fields", FIELDS)
                .addQueryParameter("page_size", "50")
                .addQueryParameter("page", page.toString())
                .addQueryParameter("key", st.gisKey)
            regionId?.let { ub.addQueryParameter("region_id", it) }
            if (q.hasCenter) {
                ub.addQueryParameter("point", "${q.lon ?: 0.0},${q.lat ?: 0.0}")
                ub.addQueryParameter("radius", min((q.radiusKm ?: 1.0) * 1000, 40000.0).toInt().toString())
            }
            val json = Http.json(Http.get(http, Request.Builder().url(ub.build()).build()))
            val meta = json.optJSONObject("meta")
            val code = meta?.optInt("code", 200) ?: 200
            if (code == 404) break
            if (code != 200) {
                throw SourceException(SourceException.Kind.HTTP, "2ГИС: ${meta?.optJSONObject("error")?.s("message") ?: "код $code"}")
            }
            val result = json.optJSONObject("result")
            val items = result?.optJSONArray("items").objects()
            if (items.isEmpty()) break
            for (it in items) {
                val phones = ArrayList<String>()
                val urls = ArrayList<String>()
                for (g in it.optJSONArray("contact_groups").objects()) {
                    for (c in g.optJSONArray("contacts").objects()) {
                        val type = c.s("type")
                        val value = c.s("value")
                        val txt = c.s("text")
                        when (type) {
                            "phone" -> (txt.ifBlank { value }).takeIf { x -> x.isNotBlank() }?.let { x -> phones.add(x) }
                            "email", "fax", "skype", "icq", "jabber", "pobox" -> {}
                            "website" -> urls.add(value.ifBlank { txt })
                            else -> urls.add(contactUrl(type, value.ifBlank { txt }))
                        }
                    }
                }
                val rev = it.optJSONObject("reviews")
                val count = rev?.i("general_review_count") ?: 0
                val point = it.optJSONObject("point")
                val id = it.s("id")
                out += Lead(
                    name = it.s("name"),
                    address = it.s("address_name"),
                    lat = point?.d("lat"), lon = point?.d("lon"),
                    phones = phones,
                    category = it.optJSONArray("rubrics").objects().map { r -> r.s("name") }.filter { n -> n.isNotBlank() }.take(2).joinToString(", "),
                    rating = rev?.d("general_rating")?.takeIf { count > 0 },
                    reviews = count,
                    urls = urls,
                    refs = listOf(SourceRef(Source.GIS, id, "https://2gis.ru/firm/${id.substringBefore('_')}")),
                )
            }
            val total = result?.optInt("total", 0) ?: 0
            if (page * 50 >= total) break
            page++
            delay(st.delayMs)
        }
        return out
    }
}
