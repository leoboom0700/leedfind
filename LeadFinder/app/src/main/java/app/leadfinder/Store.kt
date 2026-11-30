package app.leadfinder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Store(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("leadfinder", Context.MODE_PRIVATE)

    fun settings() = AppSettings(
        googleKey = p.getString("gk", "") ?: "",
        yandexKey = p.getString("yk", "") ?: "",
        gisKey = p.getString("dk", "") ?: "",
        proxy = p.getString("proxy", "") ?: "",
        delayMs = p.getLong("delay", 400),
        maxPerSource = p.getInt("max", 120),
    )

    fun saveSettings(s: AppSettings) {
        p.edit().putString("gk", s.googleKey.trim()).putString("yk", s.yandexKey.trim())
            .putString("dk", s.gisKey.trim()).putString("proxy", s.proxy.trim())
            .putLong("delay", s.delayMs).putInt("max", s.maxPerSource).apply()
    }

    fun favorites(): Set<String> = p.getStringSet("favs", emptySet())?.toSet() ?: emptySet()
    fun saveFavorites(s: Set<String>) { p.edit().putStringSet("favs", s).apply() }

    fun form(): Form {
        val s = p.getString("form", null)
        if (s.isNullOrBlank()) return Form()
        return try {
            val o = JSONObject(s)
            val arr = o.optJSONArray("sources")
            val src = if (arr == null) Source.values().toSet()
            else (0 until arr.length()).mapNotNull { runCatching { Source.valueOf(arr.getString(it)) }.getOrNull() }.toSet()
            Form(
                niche = o.optString("niche"), city = o.optString("city"), sources = src,
                lat = o.optString("lat"), lon = o.optString("lon"), radiusKm = o.optString("radiusKm"),
                includeSocial = o.optBoolean("includeSocial", true), needPhone = o.optBoolean("needPhone", true),
                minRating = o.optString("minRating"), maxRating = o.optString("maxRating"),
                minReviews = o.optString("minReviews"), maxReviews = o.optString("maxReviews"),
            )
        } catch (e: Exception) {
            Form()
        }
    }

    fun saveForm(f: Form) {
        val o = JSONObject()
            .put("niche", f.niche).put("city", f.city)
            .put("sources", JSONArray(f.sources.map { it.name }))
            .put("lat", f.lat).put("lon", f.lon).put("radiusKm", f.radiusKm)
            .put("includeSocial", f.includeSocial).put("needPhone", f.needPhone)
            .put("minRating", f.minRating).put("maxRating", f.maxRating)
            .put("minReviews", f.minReviews).put("maxReviews", f.maxReviews)
        p.edit().putString("form", o.toString()).apply()
    }
}
