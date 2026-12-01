package tv.own.owntv.guava

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import tv.own.owntv.core.database.entity.MovieEntity
import tv.own.owntv.core.database.entity.SeriesEntity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import java.util.Calendar
import tv.own.owntv.R
import tv.own.owntv.core.database.entity.ChannelEntity
import tv.own.owntv.core.nav.MainSection
import tv.own.owntv.ui.components.GuavaPink
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.stage.StageFocus
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageText

/** One card of the "Latest additions" row. */
sealed interface SimpleLatest {
    val addedAt: Long
    data class Movie(val movie: MovieEntity) : SimpleLatest { override val addedAt get() = movie.addedAt ?: 0L }
    data class Series(val series: SeriesEntity) : SimpleLatest { override val addedAt get() = series.addedAt ?: 0L }
}

/**
 * Guavaplayer simple mode Home (mockup 7, revised): no side rail, the app's own fixed wallpaper behind
 * — a greeting, a large search field and a settings button at the top; three big tiles (Live TV with
 * the last channel, Movies and Series filled with their newest posters); then a row of the latest
 * additions, movies and series mixed.
 */
@Composable
fun SimpleHomeScreen(
    lastChannel: ChannelEntity?,
    latestMovies: List<MovieEntity>,
    latestSeries: List<SeriesEntity>,
    onOpenSection: (MainSection) -> Unit,
    onResumeLastChannel: (ChannelEntity) -> Unit,
    onOpenMovie: (MovieEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onChildFocused: () -> Unit,
    onEntryHook: (((() -> Boolean)?) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val firstTile = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    DisposableEffect(onEntryHook) {
        onEntryHook?.invoke { runCatching { firstTile.requestFocus() }.getOrDefault(false) }
        onDispose { onEntryHook?.invoke(null) }
    }
    // No rail to hand focus over: the screen takes it itself as it opens.
    LaunchedEffect(Unit) {
        repeat(4) { runCatching { firstTile.requestFocus() }; kotlinx.coroutines.delay(120) }
    }
    val greeting = when (remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }) {
        in 5..11 -> R.string.simple_home_good_morning
        in 12..17 -> R.string.simple_home_good_afternoon
        else -> R.string.simple_home_good_evening
    }
    val latest = remember(latestMovies, latestSeries) {
        (latestMovies.map { SimpleLatest.Movie(it) } + latestSeries.map { SimpleLatest.Series(it) })
            .sortedByDescending { it.addedAt }
    }
    val moviePosters = remember(latestMovies) { latestMovies.mapNotNull { it.posterUrl?.takeIf(String::isNotBlank) }.take(3) }
    val seriesPosters = remember(latestSeries) { latestSeries.mapNotNull { it.posterUrl?.takeIf(String::isNotBlank) }.take(3) }

    Column(
        modifier.onFocusChanged { if (it.hasFocus) onChildFocused() }
            .padding(start = 64.mpx, end = 64.mpx, top = 40.mpx, bottom = 30.mpx)
            // ◀ at the left edge has no rail to go to: stay put.
            .onKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) { focusManager.moveFocus(FocusDirection.Left); true } else false
            },
    ) {
        // 1. Greeting, search, settings (the clock and profile stay in the shell's corner).
        Row(Modifier.fillMaxWidth().padding(end = 340.mpx), verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(stringResource(greeting), style = stageText(40, 800), color = StageColors.Text, maxLines = 1)
                Text(stringResource(R.string.simple_home_question), style = stageText(22, 500), color = StageColors.Muted, maxLines = 1)
            }
            Spacer(Modifier.width(36.mpx))
            StageSurface(
                onClick = { onOpenSection(MainSection.SEARCH) },
                radius = 36.mpx,
                focusStyle = StageFocus.FX,
                idle = Modifier.background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(36.mpx)),
                modifier = Modifier.weight(1f).height(72.mpx),
            ) { focused ->
                Row(Modifier.padding(horizontal = 26.mpx), verticalAlignment = Alignment.CenterVertically) {
                    OwnTVIcon(OwnTVIcon.SEARCH, GuavaPink, Modifier.size(28.mpx))
                    Spacer(Modifier.width(16.mpx))
                    Text(stringResource(R.string.simple_home_search), style = stageText(22, 500), color = if (focused) Color.White else StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(18.mpx))
            StageSurface(
                onClick = { onOpenSection(MainSection.SETTINGS) },
                radius = 36.mpx,
                focusStyle = StageFocus.FX,
                idle = Modifier.background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(36.mpx)),
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(72.mpx),
            ) { focused ->
                OwnTVIcon(OwnTVIcon.GEAR, if (focused) Color.White else StageColors.Muted, Modifier.size(32.mpx))
            }
        }
        Spacer(Modifier.height(30.mpx))

        // 2. The three big tiles.
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(30.mpx)) {
            PictureTile(
                title = stringResource(R.string.common_nav_live_tv),
                subtitle = lastChannel?.let { stringResource(R.string.simple_home_last_channel, it.name) } ?: stringResource(R.string.simple_home_live_subtitle),
                onClick = { onOpenSection(MainSection.LIVE_TV) },
                onLongClick = lastChannel?.let { ch -> { onResumeLastChannel(ch) } },
                modifier = Modifier.focusRequester(firstTile),
            ) {
                val logo = lastChannel?.logoUrl
                if (!logo.isNullOrBlank()) {
                    AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.align(Alignment.Center).padding(bottom = 80.mpx).size(170.mpx))
                } else {
                    OwnTVIcon(OwnTVIcon.LIVE_TV, GuavaPink, Modifier.align(Alignment.Center).padding(bottom = 80.mpx).size(110.mpx))
                }
                Badge(stringResource(R.string.simple_home_badge_live), live = true, modifier = Modifier.align(Alignment.TopStart).padding(18.mpx))
            }
            PictureTile(
                title = stringResource(R.string.common_nav_movies),
                subtitle = stringResource(R.string.simple_home_movies_subtitle),
                onClick = { onOpenSection(MainSection.MOVIES) },
            ) { PosterStrip(moviePosters, OwnTVIcon.MOVIES) }
            PictureTile(
                title = stringResource(R.string.common_nav_series),
                subtitle = stringResource(R.string.simple_home_series_subtitle),
                onClick = { onOpenSection(MainSection.SERIES) },
            ) { PosterStrip(seriesPosters, OwnTVIcon.SERIES) }
        }

        // 3. Latest additions: the newest movies and series, mixed.
        if (latest.isNotEmpty()) {
            Spacer(Modifier.height(22.mpx))
            Text(stringResource(R.string.simple_home_latest), style = stageText(26, 800), color = StageColors.Text)
            Spacer(Modifier.height(12.mpx))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(20.mpx)) {
                items(latest, key = { r -> when (r) { is SimpleLatest.Movie -> "m" + r.movie.id; is SimpleLatest.Series -> "s" + r.series.id } }) { r ->
                    LatestCard(r, onClick = { when (r) { is SimpleLatest.Movie -> onOpenMovie(r.movie); is SimpleLatest.Series -> onOpenSeries(r.series) } })
                }
            }
        }
    }
}

@Composable
private fun RowScope.PictureTile(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    picture: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(30.mpx)
    StageSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        radius = 30.mpx,
        focusStyle = StageFocus.POSTER,
        idle = Modifier.background(Color.Black.copy(alpha = 0.35f), shape),
        modifier = modifier.weight(1f).fillMaxHeight(),
    ) { focused ->
        Box(Modifier.fillMaxSize().clip(shape)) {
            picture()
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF208100B), Color(0xF208100B))))
                    .padding(start = 26.mpx, end = 26.mpx, top = 40.mpx, bottom = 22.mpx),
            ) {
                Text(title, style = stageText(36, 800), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = stageText(19, 500), color = if (focused) Color.White else Color(0xFFD7DED9), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The newest posters side by side, filling the tile above its title; the section's icon when none. */
@Composable
private fun BoxScope.PosterStrip(posters: List<String>, fallback: OwnTVIcon) {
    if (posters.isEmpty()) {
        OwnTVIcon(fallback, GuavaPink, Modifier.align(Alignment.Center).padding(bottom = 80.mpx).size(110.mpx))
        return
    }
    Row(
        Modifier.fillMaxSize().padding(start = 16.mpx, end = 16.mpx, top = 16.mpx, bottom = 100.mpx),
        horizontalArrangement = Arrangement.spacedBy(10.mpx),
    ) {
        posters.forEach { url ->
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.mpx)).background(Color(0xFF0F2218)),
            )
        }
    }
}

@Composable
private fun Badge(text: String, live: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        style = stageText(15, 800),
        color = Color.White,
        modifier = modifier.clip(RoundedCornerShape(10.mpx)).background(if (live) Color(0xFFE5484D) else Color.Black.copy(alpha = 0.65f)).padding(horizontal = 10.mpx, vertical = 4.mpx),
    )
}

@Composable
private fun LatestCard(r: SimpleLatest, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.mpx)
    val (name, image, badge) = when (r) {
        is SimpleLatest.Movie -> Triple(r.movie.name, r.movie.backdropUrl ?: r.movie.posterUrl, R.string.simple_home_badge_movie)
        is SimpleLatest.Series -> Triple(r.series.name, r.series.backdropUrl ?: r.series.posterUrl, R.string.simple_home_badge_series)
    }
    StageSurface(
        onClick = onClick,
        radius = 16.mpx,
        focusStyle = StageFocus.POSTER,
        idle = Modifier.background(Color.Black.copy(alpha = 0.35f), shape),
        modifier = Modifier.size(300.mpx, 170.mpx),
    ) { _ ->
        Box(Modifier.fillMaxSize().clip(shape)) {
            if (!image.isNullOrBlank()) {
                AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Badge(stringResource(badge), live = false, modifier = Modifier.align(Alignment.TopStart).padding(10.mpx))
            Text(
                name,
                style = stageText(17, 700),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(start = 12.mpx, end = 12.mpx, top = 24.mpx, bottom = 10.mpx),
            )
        }
    }
}
