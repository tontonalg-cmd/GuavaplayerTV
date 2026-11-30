package tv.own.owntv.guava

import androidx.compose.foundation.background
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

/**
 * Guavaplayer simple mode Home: a greeting and three big D-pad tiles (Live TV, Movies, Series). Search
 * stays in the shell's top bar. Each tile opens its section; the Live TV tile also names the last
 * watched channel, and a held OK on it plays that channel again.
 */
@Composable
fun SimpleHomeScreen(
    lastChannel: ChannelEntity?,
    onOpenSection: (MainSection) -> Unit,
    onResumeLastChannel: (ChannelEntity) -> Unit,
    onChildFocused: () -> Unit,
    onEntryHook: (((() -> Boolean)?) -> Unit)?,
    contentStart: Dp,
    modifier: Modifier = Modifier,
) {
    val firstTile = remember { FocusRequester() }
    // The rail hands focus to the content through this hook (the same contract as OwnTV's Home).
    DisposableEffect(onEntryHook) {
        onEntryHook?.invoke { runCatching { firstTile.requestFocus() }.getOrDefault(false) }
        onDispose { onEntryHook?.invoke(null) }
    }
    val greeting = when (remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }) {
        in 5..11 -> R.string.simple_home_good_morning
        in 12..17 -> R.string.simple_home_good_afternoon
        else -> R.string.simple_home_good_evening
    }

    Column(
        modifier = modifier
            .onFocusChanged { if (it.hasFocus) onChildFocused() }
            .padding(start = contentStart, end = 64.mpx, top = 120.mpx, bottom = 40.mpx),
    ) {
        Text(stringResource(greeting), style = stageText(46, 800), color = StageColors.Text)
        Text(stringResource(R.string.simple_home_question), style = stageText(26, 500), color = StageColors.Muted)
        Spacer(Modifier.height(32.mpx))
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(36.mpx),
        ) {
            SimpleTile(
                icon = OwnTVIcon.LIVE_TV,
                title = stringResource(R.string.common_nav_live_tv),
                subtitle = stringResource(R.string.simple_home_live_subtitle),
                onClick = { onOpenSection(MainSection.LIVE_TV) },
                onLongClick = lastChannel?.let { ch -> { onResumeLastChannel(ch) } },
                modifier = Modifier.focusRequester(firstTile),
            ) {
                if (lastChannel != null) LastChannelBadge(lastChannel)
            }
            SimpleTile(
                icon = OwnTVIcon.MOVIES,
                title = stringResource(R.string.common_nav_movies),
                subtitle = stringResource(R.string.simple_home_movies_subtitle),
                onClick = { onOpenSection(MainSection.MOVIES) },
            )
            SimpleTile(
                icon = OwnTVIcon.SERIES,
                title = stringResource(R.string.common_nav_series),
                subtitle = stringResource(R.string.simple_home_series_subtitle),
                onClick = { onOpenSection(MainSection.SERIES) },
            )
        }
        Spacer(Modifier.height(24.mpx))
        Text(
            stringResource(R.string.simple_home_hint),
            style = stageText(20, 500),
            color = StageColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RowScope.SimpleTile(
    icon: OwnTVIcon,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    extra: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(32.mpx)
    StageSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        radius = 32.mpx,
        focusStyle = StageFocus.PRIMARY,
        idle = Modifier.background(StageColors.ControlFill, shape),
        contentAlignment = Alignment.Center,
        modifier = modifier.weight(1f).fillMaxHeight(),
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxSize().padding(28.mpx),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            OwnTVIcon(icon, tint = if (focused) Color.White else GuavaPink, modifier = Modifier.size(104.mpx))
            Spacer(Modifier.height(22.mpx))
            Text(title, style = stageText(40, 800), color = if (focused) Color.White else StageColors.Text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.mpx))
            Text(subtitle, style = stageText(22, 500), color = if (focused) Color.White.copy(alpha = 0.85f) else StageColors.Muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.mpx))
            extra()
        }
    }
}

@Composable
private fun LastChannelBadge(channel: ChannelEntity) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.mpx))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 14.mpx, vertical = 9.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!channel.logoUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier.size(width = 52.mpx, height = 34.mpx).clip(RoundedCornerShape(6.mpx)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.mpx),
                )
            }
            Spacer(Modifier.width(10.mpx))
        }
        Text(
            stringResource(R.string.simple_home_last_channel, channel.name),
            style = stageText(19, 600),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
