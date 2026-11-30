package app.leadfinder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

class SourceException(val kind: Kind, message: String) : Exception(message) {
    enum class Kind { NO_KEY, AUTH, RATE_LIMIT, CAPTCHA, NETWORK, HTTP, PARSE }
}

fun JSONObject.s(k: String): String = if (isNull(k)) "" else optString(k, "").trim()
fun JSONObject.d(k: String): Double? = if (isNull(k)) null else optDouble(k).takeUnless { it.isNaN() }
fun JSONObject.i(k: String): Int? = if (isNull(k)) null else optInt(k)
fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

object Http {
    fun client(s: AppSettings): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
        val parts = s.proxy.trim().split(":")
        val port = parts.getOrNull(1)?.toIntOrNull()
        if (parts.size == 2 && parts[0].isNotBlank() && port != null) {
            b.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(parts[0].trim(), port)))
        }
        return b.build()
    }

    fun json(text: String): JSONObject = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw SourceException(SourceException.Kind.PARSE, "не удалось разобрать ответ: ${text.take(100)}")
    }

    /** GET/POST с таймаутами, 2 повторами на 429/5xx/сетевые сбои и отменой по кнопке «Остановить». */
    suspend fun get(c: OkHttpClient, req: Request): String = withContext(Dispatchers.IO) {
        var lastReason = "сеть"
        var lastKind = SourceException.Kind.NETWORK
        for (attempt in 0..2) {
            ensureActive()
            val call = c.newCall(req)
            val h = coroutineContext.job.invokeOnCompletion { if (it != null) call.cancel() }
            try {
                call.execute().use { r ->
                    val body = r.body?.string().orEmpty()
                    val captcha = body.contains("captcha", ignoreCase = true)
                    when {
                        r.isSuccessful -> {
                            if (body.trimStart().startsWith("<")) {
                                throw SourceException(
                                    SourceException.Kind.CAPTCHA,
                                    "источник вернул HTML (капча или блокировка) — увеличьте паузу или включите прокси"
                                )
                            }
                            return@withContext body
                        }
                        captcha -> throw SourceException(SourceException.Kind.CAPTCHA, "капча (HTTP ${r.code}) — подождите или смените IP/прокси")
                        r.code == 401 || r.code == 403 ->
                            throw SourceException(SourceException.Kind.AUTH, "доступ запрещён (${r.code}): проверьте ключ, включённый API и лимиты. ${body.take(120)}")
                        r.code == 429 -> { lastReason = "лимит запросов (429)"; lastKind = SourceException.Kind.RATE_LIMIT }
                        r.code >= 500 -> { lastReason = "сервер ответил ${r.code}"; lastKind = SourceException.Kind.NETWORK }
                        else -> throw SourceException(SourceException.Kind.HTTP, "HTTP ${r.code}: ${body.take(160)}")
                    }
                }
            } catch (e: IOException) {
                ensureActive()
                lastReason = e.message ?: "нет связи"
                lastKind = SourceException.Kind.NETWORK
            } finally {
                h.dispose()
            }
            if (attempt < 2) delay(1500L * (attempt + 1))
        }
        throw SourceException(lastKind, lastReason)
    }
}
