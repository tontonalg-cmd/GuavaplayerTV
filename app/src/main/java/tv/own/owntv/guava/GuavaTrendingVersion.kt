package tv.own.owntv.guava

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tv.own.owntv.core.database.dao.CategoryDao
import tv.own.owntv.core.database.dao.MovieDao
import tv.own.owntv.core.database.dao.SeriesDao
import tv.own.owntv.core.database.dao.TrendingCatalogRow
import tv.own.owntv.core.home.TrendingHomeItem

/**
 * Board 28: which version of a trending title « Lire » opens, and the tag that says it.
 *
 * Order (decided 8/12/2026): 1) a version in the app's language (FR) → « VF »; 2) a multi-language or
 * subtitled version (« MULTI-SUBS », « MULTI », « VOSTFR ») → « VOSTFR »; 3) anything else stays, with
 * a clearly visible « VO » tag. Core already prefers the app's language, but ranks an untagged version
 * (« TOP – Clayface », in « TOP MOVIES BLURAY (MULTI-SUBS) ») after English; this fixes that.
 * Only the same title (same signature, year ±1) in the active playlists is ever swapped in.
 */
object GuavaTrendingVersion {
    enum class Kind { VF, VOSTFR, VO }

    private val _kinds = MutableStateFlow<Map<String, Kind>>(emptyMap())
    /** Keyed by [TrendingHomeItem.stableKey]. */
    val kinds: StateFlow<Map<String, Kind>> = _kinds

    private val subtitled = Regex("""(?i)(?<!\p{L})(vostfr|vost|st\s?fr|sub\s?fr|subfrench|multi[-\s]?subs?)(?!\p{L})""")

    private fun kindOf(categoryName: String?, rawName: String, preferred: String): Kind {
        val texts = listOfNotNull(categoryName, rawName)
        val langs = texts.flatMap { GuavaVodFilter.parse(it).langs }.toSet()
        return when {
            preferred in langs -> Kind.VF
            GuavaVodFilter.MULTI in langs || texts.any { subtitled.containsMatchIn(it) } -> Kind.VOSTFR
            else -> Kind.VO
        }
    }

    /** Runs on an IO thread: a handful of indexed queries per trending title. */
    suspend fun refine(
        items: List<TrendingHomeItem>,
        preferredLanguage: String,
        movieSourceIds: List<Long>,
        seriesSourceIds: List<Long>,
        movieDao: MovieDao,
        seriesDao: SeriesDao,
        categoryDao: CategoryDao,
    ): List<TrendingHomeItem> {
        val preferred = preferredLanguage.uppercase()
        val catNames = HashMap<Long, String?>()
        suspend fun catName(id: Long?): String? = id?.let { k -> catNames.getOrPut(k) { runCatching { categoryDao.getById(k)?.name }.getOrNull() } }
        val kinds = HashMap<String, Kind>()
        val out = items.map { item ->
            runCatching {
                val isMovie = item is TrendingHomeItem.Movie
                val (signature, year, current) = when (item) {
                    is TrendingHomeItem.Movie -> Triple(item.movie.titleSignature, item.movie.parsedYear, kindOf(catName(item.movie.categoryId), item.movie.name, preferred))
                    is TrendingHomeItem.Series -> Triple(item.series.titleSignature, item.series.parsedYear, kindOf(catName(item.series.categoryId), item.series.name, preferred))
                }
                if (current == Kind.VF || signature.isBlank()) {
                    kinds[item.stableKey] = current
                    return@runCatching item
                }
                val rows: List<TrendingCatalogRow> = (if (isMovie) movieSourceIds else seriesSourceIds).flatMap { sid ->
                    if (isMovie) movieDao.trendingExact(sid, listOf(signature)) else seriesDao.trendingExact(sid, listOf(signature))
                }.filter { r -> year == null || r.parsedYear == null || kotlin.math.abs(r.parsedYear!! - year) <= 1 }
                val best = rows.map { it to kindOf(catName(it.categoryId), it.name, preferred) }
                    .minByOrNull { it.second.ordinal }
                if (best == null || best.second.ordinal >= current.ordinal) {
                    kinds[item.stableKey] = current
                    return@runCatching item
                }
                val row = best.first
                val swapped = when (item) {
                    is TrendingHomeItem.Movie -> movieDao.getById(row.id)?.let {
                        item.copy(snapshot = item.snapshot.copy(sourceId = it.sourceId, providerItemId = it.id, providerRawName = it.name), movie = it)
                    }
                    is TrendingHomeItem.Series -> seriesDao.getSeriesById(row.id)?.let {
                        item.copy(snapshot = item.snapshot.copy(sourceId = it.sourceId, providerItemId = it.id, providerRawName = it.name), series = it)
                    }
                }
                kinds[item.stableKey] = if (swapped != null) best.second else current
                swapped ?: item
            }.getOrDefault(item)
        }
        _kinds.value = kinds
        return out
    }
}
