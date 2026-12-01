package tv.own.owntv.guava

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.paging.PagingSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import tv.own.owntv.core.database.dao.MovieDao
import tv.own.owntv.core.database.dao.SeriesDao
import tv.own.owntv.core.database.dao.SourceDao
import tv.own.owntv.core.database.entity.MovieEntity
import tv.own.owntv.core.database.entity.SeriesEntity
import tv.own.owntv.core.model.MediaType
import tv.own.owntv.core.repository.activeSourceIds
import tv.own.owntv.core.settings.SettingsRepository

/** The newest movies and series of the profile's active playlists, for the simple-mode Home. */
data class GuavaLatestContent(val movies: List<MovieEntity> = emptyList(), val series: List<SeriesEntity> = emptyList())

/**
 * Reads the first page of the "date added" lists the Movies and Series screens already sort by, so
 * no new query is needed. Re-read when the profile changes or the screen comes back.
 */
@Composable
fun rememberGuavaLatest(profileId: Long?, key: Any?, count: Int = 12): State<GuavaLatestContent> {
    val settings: SettingsRepository = koinInject()
    val sourceDao: SourceDao = koinInject()
    val movieDao: MovieDao = koinInject()
    val seriesDao: SeriesDao = koinInject()
    return produceState(GuavaLatestContent(), profileId, key) {
        val pid = profileId ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val movieIds = activeSourceIds(settings, sourceDao, pid, MediaType.MOVIE)
                val seriesIds = activeSourceIds(settings, sourceDao, pid, MediaType.SERIES)
                GuavaLatestContent(
                    movies = if (movieIds.isEmpty()) emptyList() else firstPage(movieDao.pagingAllDateAdded(movieIds), count),
                    series = if (seriesIds.isEmpty()) emptyList() else firstPage(seriesDao.pagingAllDateAdded(seriesIds), count),
                )
            }.getOrDefault(GuavaLatestContent())
        }
    }
}

private suspend fun <T : Any> firstPage(source: PagingSource<Int, T>, count: Int): List<T> {
    val result = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = count, placeholdersEnabled = false))
    return (result as? PagingSource.LoadResult.Page)?.data.orEmpty().take(count)
}
