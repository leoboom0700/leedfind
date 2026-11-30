package app.leadfinder

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Склеивает одну и ту же компанию, найденную в разных картах. */
object Deduper {
    fun phoneKey(p: String): String? {
        val d = p.filter { it.isDigit() }
        return if (d.length >= 10) d.takeLast(10) else null
    }

    fun normName(n: String): String =
        n.lowercase().replace("ё", "е").filter { it.isLetterOrDigit() }

    private fun nameSim(a: String, b: String): Boolean {
        val x = normName(a)
        val y = normName(b)
        if (x.isEmpty() || y.isEmpty()) return false
        return x == y || (min(x.length, y.length) >= 5 && (x.contains(y) || y.contains(x)))
    }

    private fun distM(a: Lead, b: Lead): Double? {
        val la1 = a.lat; val lo1 = a.lon; val la2 = b.lat; val lo2 = b.lon
        if (la1 == null || lo1 == null || la2 == null || lo2 == null) return null
        val r = 6371000.0
        val dLa = Math.toRadians(la2 - la1)
        val dLo = Math.toRadians(lo2 - lo1)
        val h = sin(dLa / 2) * sin(dLa / 2) +
            cos(Math.toRadians(la1)) * cos(Math.toRadians(la2)) * sin(dLo / 2) * sin(dLo / 2)
        return 2 * r * asin(sqrt(h))
    }

    private fun same(a: Lead, b: Lead): Boolean {
        val d = distM(a, b)
        val ka = a.phones.mapNotNull { phoneKey(it) }.toSet()
        val kb = b.phones.mapNotNull { phoneKey(it) }.toSet()
        val shared = ka.intersect(kb).isNotEmpty()
        val sim = nameSim(a.name, b.name)
        return when {
            shared && (sim || (d != null && d < 100)) -> true
            sim && d != null && d < 200 -> true
            else -> false
        }
    }

    private fun combine(a: Lead, b: Lead): Lead {
        val best = if ((b.reviews ?: -1) > (a.reviews ?: -1)) b else a
        return Lead(
            name = a.name.ifBlank { b.name },
            address = a.address.ifBlank { b.address },
            lat = a.lat ?: b.lat,
            lon = a.lon ?: b.lon,
            phones = (a.phones + b.phones).distinctBy { phoneKey(it) ?: it },
            category = a.category.ifBlank { b.category },
            rating = best.rating ?: a.rating ?: b.rating,
            reviews = best.reviews ?: a.reviews ?: b.reviews,
            urls = (a.urls + b.urls).distinct(),
            refs = (a.refs + b.refs).distinctBy { it.key },
        )
    }

    fun merge(items: List<Lead>): List<Lead> {
        val out = ArrayList<Lead>()
        for (l in items) {
            val i = out.indexOfFirst { same(it, l) }
            if (i < 0) out.add(l) else out[i] = combine(out[i], l)
        }
        return out
    }
}
