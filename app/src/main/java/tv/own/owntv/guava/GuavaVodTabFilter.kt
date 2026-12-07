package tv.own.owntv.guava

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * Guavaplayer (mockups 16–17): the languages and genres to tick on Films or Séries, for one tab. Fed by
 * the tab's view model with its profile, its provider categories and their title counts; the "All"
 * list then shows only [allowed] (null = everything).
 */
class GuavaVodTabFilter(
    scope: CoroutineScope,
    private val profileId: StateFlow<Long>,
    categories: Flow<List<Pair<Long, String>>>,
    counts: Flow<Map<Long, Int>>,
    private val series: Boolean,
) {
    private val cats: StateFlow<List<Pair<Long, String>>> = categories.stateIn(scope, SharingStarted.Eagerly, emptyList())
    private val n: StateFlow<Map<Long, Int>> = counts.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** The languages found in the category names, French first. */
    val langOptions: StateFlow<List<GuavaVodFilter.LangOption>> = combine(cats, n) { list, counts ->
        val byLang = linkedMapOf<String, Int>()
        list.forEach { (id, name) ->
            GuavaVodFilter.parse(name).langs.filter { it != GuavaVodFilter.MULTI }
                .forEach { byLang[it] = (byLang[it] ?: 0) + (counts[id] ?: 0) }
        }
        GuavaVodFilter.orderLangs(byLang.map { (k, v) -> GuavaVodFilter.LangOption(k, v) })
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Ticked languages; empty = all. Never chosen: French when the playlist has it. */
    val langs: StateFlow<Set<String>> = combine(profileId, GuavaSettings.vodFilterChanges, langOptions) { p, _, options ->
        val codes = options.map { it.code }.toSet()
        (GuavaSettings.vodLangs(p, series) ?: if ("FR" in codes) setOf("FR") else emptySet()).filter { it in codes }.toSet()
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    val genresOff: StateFlow<Set<String>> = combine(profileId, GuavaSettings.vodFilterChanges) { p, _ ->
        GuavaSettings.vodGenresOff(p, series)
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** The categories "All" keeps, or null when the filter keeps everything. */
    val allowed: StateFlow<Set<Long>?> = combine(cats, langs, genresOff) { list, l, off ->
        if (list.isEmpty()) null else GuavaVodFilter.allowedCategories(list, l, off)
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    val genreOptions: StateFlow<List<GuavaVodFilter.GenreOption>> = combine(cats, n, langs, genresOff) { list, counts, l, off ->
        GuavaVodFilter.genreOptions(list, counts, l, off)
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun toggleLang(code: String?) {
        val p = profileId.value
        if (p < 0) return
        val now = langs.value
        GuavaSettings.setVodLangs(
            p, series,
            when {
                code == null -> emptySet()
                code in now -> now - code
                else -> now + code
            },
        )
    }

    fun setGenre(key: String, on: Boolean) {
        val p = profileId.value
        if (p < 0) return
        val off = genresOff.value
        GuavaSettings.setVodGenresOff(p, series, if (on) off - key else off + key)
    }

    fun setAllGenres(on: Boolean) {
        val p = profileId.value
        if (p < 0) return
        val shown = genreOptions.value.map { it.key }.toSet()
        val off = genresOff.value
        GuavaSettings.setVodGenresOff(p, series, if (on) off - shown else off + shown)
    }
}
