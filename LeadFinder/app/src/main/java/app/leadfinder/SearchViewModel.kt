package app.leadfinder

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

data class UiState(
    val form: Form = Form(),
    val running: Boolean = false,
    val started: Boolean = false,
    val phase: String = "",
    val sourceLines: Map<Source, String> = emptyMap(),
    val leads: List<Lead> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val onlyFavs: Boolean = false,
    val message: String? = null,
)

private fun inRange(v: Double?, lo: Double?, hi: Double?): Boolean =
    (lo == null && hi == null) || (v != null && (lo == null || v >= lo) && (hi == null || v <= hi))

/** Фильтры применяются к уже найденным данным, поэтому их можно менять без нового поиска. */
fun UiState.visible(): List<Lead> {
    val minR = form.minRating.num(); val maxR = form.maxRating.num()
    val minV = form.minReviews.num(); val maxV = form.maxReviews.num()
    return leads.filter { l ->
        form.siteOk(l.website) &&
            (!form.needPhone || l.phones.isNotEmpty()) &&
            inRange(l.rating, minR, maxR) &&
            inRange(l.reviews?.toDouble(), minV, maxV) &&
            (!onlyFavs || l.isFavorite(favorites))
    }
}

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val _ui = MutableStateFlow(UiState(form = store.form(), favorites = store.favorites()))
    val ui: StateFlow<UiState> = _ui
    private var job: Job? = null

    val settings: AppSettings get() = store.settings()
    fun saveSettings(s: AppSettings) = store.saveSettings(s)

    fun updateForm(t: (Form) -> Form) {
        _ui.update { it.copy(form = t(it.form)) }
        store.saveForm(_ui.value.form)
    }

    fun setOnlyFavs(v: Boolean) = _ui.update { it.copy(onlyFavs = v) }

    fun toggleFav(l: Lead) {
        _ui.update { s ->
            val favs = if (l.isFavorite(s.favorites)) s.favorites - l.refs.map { it.key }.toSet()
            else s.favorites + l.primaryKey
            s.copy(favorites = favs)
        }
        store.saveFavorites(_ui.value.favorites)
    }

    fun stop() { job?.cancel() }

    private fun msg(t: String): Boolean { _ui.update { it.copy(message = t) }; return false }

    /** Возвращает false, если поиск не запущен из-за незаполненной формы. */
    fun search(): Boolean {
        val f = _ui.value.form
        val lat = f.lat.num(); val lon = f.lon.num(); val r = f.radiusKm.num()
        val center = lat != null && lon != null && r != null && r > 0
        if (f.niche.isBlank()) return msg("Укажите нишу, например «стоматология».")
        if (f.city.isBlank() && !center) return msg("Укажите город или задайте широту, долготу и радиус.")
        if (f.sources.isEmpty()) return msg("Выберите хотя бы один источник.")

        val q = SearchQuery(f.niche.trim(), f.city.trim(), f.sources, if (center) lat else null, if (center) lon else null, if (center) r else null)
        job?.cancel()
        job = viewModelScope.launch {
            val st = store.settings()
            val http = Http.client(st)
            val mutex = Mutex()
            val collected = ArrayList<Lead>()
            _ui.update {
                it.copy(running = true, started = true, message = null, leads = emptyList(), phase = "Идёт поиск",
                    sourceLines = q.sources.associateWith { "в очереди" })
            }
            try {
                coroutineScope {
                    q.sources.map { s ->
                        async {
                            val got = runSource(sourceOf(s), q, st, http)
                            mutex.withLock {
                                collected += got
                                _ui.update { it.copy(phase = "Объединяю дубликаты, проверяю сайты") }
                                val merged = withContext(Dispatchers.Default) { Deduper.merge(collected) }
                                _ui.update { it.copy(leads = merged, phase = "Идёт поиск") }
                            }
                        }
                    }.awaitAll()
                }
                _ui.update { it.copy(phase = "Готово") }
            } catch (e: CancellationException) {
                _ui.update { it.copy(phase = "Остановлено") }
                throw e
            } finally {
                _ui.update { it.copy(running = false) }
            }
        }
        return true
    }

    private suspend fun runSource(src: LeadSource, q: SearchQuery, st: AppSettings, http: OkHttpClient): List<Lead> {
        fun line(t: String) { _ui.update { it.copy(sourceLines = it.sourceLines + (src.source to t)) } }
        return try {
            line("запрос…")
            val r = src.search(q, st, http) { line(it) }
            line("готово: ${r.size}")
            r
        } catch (e: CancellationException) {
            throw e
        } catch (e: SourceException) {
            line("ошибка: ${e.message}")
            emptyList()
        } catch (e: Exception) {
            line("сбой: ${e.message ?: e.javaClass.simpleName}")
            emptyList()
        }
    }
}
