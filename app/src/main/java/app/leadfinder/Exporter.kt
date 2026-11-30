package app.leadfinder

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporter {
    enum class Format(val ext: String, val mime: String, val label: String) {
        CSV_SEMI("csv", "text/csv", "CSV, разделитель «;» (Excel RU)"),
        CSV_COMMA("csv", "text/csv", "CSV, разделитель «,»"),
        JSON("json", "application/json", "JSON")
    }

    private val HEADER = listOf(
        "Название", "Источники", "Адрес", "Широта", "Долгота", "Телефоны", "Категория",
        "Рейтинг", "Отзывы", "Статус сайта", "Ссылки на сайт/соцсети", "Карточки"
    )

    /** Ячейка CSV: кавычки удваиваются, поле с разделителем/кавычкой/переводом строки берётся в кавычки. */
    fun cell(v: String, d: Char, guard: Boolean = true): String {
        var s = v
        if (guard && s.isNotEmpty() && s[0] in "=+-@\t\r") s = "'$s" // защита от формул в Excel
        val needQuote = s.any { it == d || it == '"' || it == '\n' || it == '\r' }
        return if (needQuote) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    private fun num(v: Double?, digits: Int, comma: Boolean): String {
        if (v == null) return ""
        val s = "%.${digits}f".format(Locale.US, v)
        return if (comma) s.replace('.', ',') else s
    }

    /** UTF-8 с BOM, строки через CRLF. При «;» десятичный разделитель — запятая (русская локаль Excel). */
    fun csv(leads: List<Lead>, d: Char = ';'): String {
        val comma = d == ';'
        val sb = StringBuilder("\uFEFF")
        fun row(cells: List<String>) { sb.append(cells.joinToString(d.toString())).append("\r\n") }
        row(HEADER.map { cell(it, d) })
        for (l in leads) {
            row(
                listOf(
                    cell(l.name, d),
                    cell(l.sources.joinToString(" + ") { it.label }, d),
                    cell(l.address, d),
                    cell(num(l.lat, 6, comma), d, false),
                    cell(num(l.lon, 6, comma), d, false),
                    cell(l.phones.joinToString(", "), d, false),
                    cell(l.category, d),
                    cell(num(l.rating, 1, comma), d, false),
                    cell(l.reviews?.toString().orEmpty(), d, false),
                    cell(l.website.label, d),
                    cell(l.urls.filter { it.isNotBlank() }.joinToString(" "), d),
                    cell(l.refs.joinToString(" ") { it.url }, d),
                )
            )
        }
        return sb.toString()
    }

    fun json(leads: List<Lead>): String {
        val arr = JSONArray()
        for (l in leads) {
            arr.put(
                JSONObject()
                    .put("name", l.name)
                    .put("sources", JSONArray(l.sources.map { it.label }))
                    .put("address", l.address)
                    .put("lat", l.lat ?: JSONObject.NULL)
                    .put("lon", l.lon ?: JSONObject.NULL)
                    .put("phones", JSONArray(l.phones))
                    .put("category", l.category)
                    .put("rating", l.rating ?: JSONObject.NULL)
                    .put("reviews", l.reviews ?: JSONObject.NULL)
                    .put("website_status", l.website.name)
                    .put("urls", JSONArray(l.urls))
                    .put("cards", JSONArray(l.refs.map { JSONObject().put("source", it.source.label).put("id", it.id).put("url", it.url) }))
            )
        }
        return arr.toString(2)
    }

    fun share(ctx: Context, leads: List<Lead>, f: Format) {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(dir, "leads_$stamp.${f.ext}")
        val text = when (f) {
            Format.CSV_SEMI -> csv(leads, ';')
            Format.CSV_COMMA -> csv(leads, ',')
            Format.JSON -> json(leads)
        }
        file.writeText(text, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = f.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Экспорт лидов").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
