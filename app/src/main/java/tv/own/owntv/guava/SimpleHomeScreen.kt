package tv.own.owntv.guava

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import tv.own.owntv.core.launcher.LauncherContinuationItem
import tv.own.owntv.core.launcher.LauncherContinuationKind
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

/** One card of the "Resume" row: a channel, or a movie / episode with its progress. */
sealed interface SimpleResume {
    data class Live(val channel: ChannelEntity) : SimpleResume
    data class Vod(val item: LauncherContinuationItem) : SimpleResume
}

/**
 * Guavaplayer simple mode Home (mockup 7, revised): no side rail, the app's own fixed wallpaper behind
 * — a greeting, a large search field and a settings button at the top; three big tiles (Live TV with
 * the last channel, Movies and Series filled with their newest posters); then a "Resume" row of the
 * last channels, movies and episodes.
 */
@Composable
fun SimpleHomeScreen(
    lastChannel: ChannelEntity?,
    lastGuide: tv.own.owntv.core.live.EpgNowNext?,
    latestMovies: List<MovieEntity>,
    latestSeries: List<SeriesEntity>,
    recentLive: List<ChannelEntity>,
    continueMovies: List<LauncherContinuationItem>,
    continueSeries: List<LauncherContinuationItem>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayVod: (LauncherContinuationItem) -> Unit,
    onOpenSection: (MainSection) -> Unit,
    onResumeLastChannel: (ChannelEntity) -> Unit,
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
    val resume = remember(recentLive, continueMovies, continueSeries) {
        val vod = (continueMovies + continueSeries).sortedByDescending { it.lastEngagementAt }
        buildList<SimpleResume> {
            recentLive.firstOrNull()?.let { add(SimpleResume.Live(it)) }
            vod.take(8).forEach { add(SimpleResume.Vod(it)) }
            recentLive.drop(1).take(4).forEach { add(SimpleResume.Live(it)) }
        }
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
                LiveStill(lastChannel, lastGuide)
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

        // 3. Resume: the last channels, movies and episodes, newest first.
        if (resume.isNotEmpty()) {
            Spacer(Modifier.height(22.mpx))
            Text(stringResource(R.string.simple_home_resume), style = stageText(26, 800), color = StageColors.Text)
            Spacer(Modifier.height(12.mpx))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(20.mpx)) {
                items(resume, key = { r -> when (r) { is SimpleResume.Live -> "l" + r.channel.id; is SimpleResume.Vod -> "v" + r.item.stableKey } }) { r ->
                    ResumeCard(r, onClick = { when (r) { is SimpleResume.Live -> onPlayChannel(r.channel); is SimpleResume.Vod -> onPlayVod(r.item) } })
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
private fun ResumeCard(r: SimpleResume, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.mpx)
    StageSurface(
        onClick = onClick,
        radius = 16.mpx,
        focusStyle = StageFocus.POSTER,
        idle = Modifier.background(Color.Black.copy(alpha = 0.35f), shape),
        modifier = Modifier.size(300.mpx, 170.mpx),
    ) { _ ->
        Box(Modifier.fillMaxSize().clip(shape)) {
            when (r) {
                is SimpleResume.Live -> {
                    if (!r.channel.logoUrl.isNullOrBlank()) {
                        AsyncImage(model = r.channel.logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.align(Alignment.Center).padding(bottom = 30.mpx).size(100.mpx))
                    }
                    Badge(stringResource(R.string.simple_home_badge_live), live = true, modifier = Modifier.align(Alignment.TopStart).padding(10.mpx))
                }
                is SimpleResume.Vod -> {
                    if (!r.item.posterUrl.isNullOrBlank()) {
                        AsyncImage(model = r.item.posterUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Badge(
                        stringResource(if (r.item.kind == LauncherContinuationKind.EPISODE) R.string.simple_home_badge_series else R.string.simple_home_badge_movie),
                        live = false,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.mpx),
                    )
                }
            }
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(start = 12.mpx, end = 12.mpx, top = 24.mpx, bottom = 10.mpx),
            ) {
                val sep = stringResource(R.string.content_epg_bits_separator)
                val title = when (r) {
                    is SimpleResume.Live -> r.channel.name
                    is SimpleResume.Vod -> listOfNotNull(r.item.containerTitle?.takeIf { r.item.kind == LauncherContinuationKind.EPISODE }, r.item.title).joinToString(sep)
                }
                Text(title, style = stageText(17, 700), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (r is SimpleResume.Vod && r.item.durationMs > 0) {
                    val progress = (r.item.positionMs.toFloat() / r.item.durationMs).coerceIn(0f, 1f)
                    Spacer(Modifier.height(6.mpx))
                    Box(Modifier.fillMaxWidth().height(5.mpx).clip(RoundedCornerShape(3.mpx)).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxWidth(progress).height(5.mpx).background(GuavaPink))
                    }
                }
            }
        }
    }
}

/**
 * The TV tile's picture (mockup 10 B): the still saved the last time this channel played full screen,
 * or a guava gradient before there is one; over it, a small card with the channel's logo, the
 * programme on air now and how far through it is.
 */
@Composable
private fun BoxScope.LiveStill(channel: ChannelEntity?, guide: tv.own.owntv.core.live.EpgNowNext?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val version by GuavaFrameGrab.version.collectAsStateWithLifecycle()
    val still = remember(channel?.id, version) {
        channel?.let { ch -> GuavaFrameGrab.file(context).takeIf { GuavaFrameGrab.capturedChannel(context) == ch.id } }
    }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1E3D2A), Color(0xFF6B3A4E)))))
    if (still != null) {
        AsyncImage(
            model = coil3.request.ImageRequest.Builder(context)
                .data(android.net.Uri.fromFile(still))
                .memoryCacheKey("guava-live-still-$version-${still.lastModified()}")
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        OwnTVIcon(OwnTVIcon.LIVE_TV, Color.White.copy(alpha = 0.25f), Modifier.align(Alignment.Center).padding(bottom = 90.mpx).size(110.mpx))
    }
    if (channel == null) return
    val now = guide?.now
    Column(
        Modifier.align(Alignment.BottomStart).padding(start = 16.mpx, end = 16.mpx, bottom = 120.mpx).fillMaxWidth()
            .clip(RoundedCornerShape(14.mpx)).background(Color(0xC708100B))
            .padding(horizontal = 12.mpx, vertical = 10.mpx),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(model = channel.logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(54.mpx, 36.mpx))
                Spacer(Modifier.width(10.mpx))
            }
            Text(now?.title ?: channel.name, style = stageText(19, 800), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        if (now != null && now.stopMs > now.startMs) {
            val nowMs = remember(guide) { System.currentTimeMillis() }
            val progress = ((nowMs - now.startMs).toFloat() / (now.stopMs - now.startMs)).coerceIn(0f, 1f)
            val left = ((now.stopMs - nowMs) / 60_000L).toInt().coerceAtLeast(0)
            Spacer(Modifier.height(8.mpx))
            Box(Modifier.fillMaxWidth().height(5.mpx).clip(RoundedCornerShape(3.mpx)).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(progress).height(5.mpx).background(GuavaPink))
            }
            Spacer(Modifier.height(4.mpx))
            Text(stringResource(R.string.guava_banner_minutes_left, left), style = stageText(14, 500), color = Color(0xFFD7DED9), maxLines = 1)
        }
    }
}
