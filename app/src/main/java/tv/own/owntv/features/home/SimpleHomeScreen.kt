package tv.own.owntv.features.home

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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import java.util.Calendar
import tv.own.owntv.R
import tv.own.owntv.core.database.entity.ChannelEntity
import tv.own.owntv.features.shell.MainSection
import tv.own.owntv.ui.components.FocusableSurface
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.theme.OwnTVTheme

/** Guava pink accent, shared with the launcher icon, TV banner and wordmark. */
private val GuavaPink = Color(0xFFF7A1B9)

/**
 * Guavaplayer simple mode Home: three big D-pad tiles (Live TV, Movies, Series) under a greeting.
 * Search stays in the shell's top bar (▲ from the tiles). Each tile opens its section; the Live TV tile
 * also names the last watched channel so the viewer knows where they left off.
 */
@Composable
fun SimpleHomeScreen(
    lastChannel: ChannelEntity?,
    onOpenSection: (MainSection) -> Unit,
    onResumeLastChannel: (ChannelEntity) -> Unit,
    onChildFocused: () -> Unit,
    firstTileFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = OwnTVTheme.colors
    val greeting = when (remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }) {
        in 5..11 -> R.string.simple_home_good_morning
        in 12..17 -> R.string.simple_home_good_afternoon
        else -> R.string.simple_home_good_evening
    }

    // Land the D-pad on the Live TV tile when Home opens (cold start falls through to here after the
    // player is closed with BACK, so focus must never be left on nothing).
    LaunchedEffect(Unit) { runCatching { firstTileFocusRequester.requestFocus() } }

    Column(
        modifier = modifier
            .onFocusChanged { if (it.hasFocus) onChildFocused() }
            .padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        Text(
            text = stringResource(greeting),
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface,
        )
        Text(
            text = stringResource(R.string.simple_home_question),
            fontSize = 22.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            SimpleTile(
                icon = OwnTVIcon.LIVE_TV,
                title = stringResource(R.string.common_nav_live_tv),
                subtitle = stringResource(R.string.simple_home_live_subtitle),
                onClick = { onOpenSection(MainSection.LIVE_TV) },
                onLongClick = lastChannel?.let { ch -> { onResumeLastChannel(ch) } },
                modifier = Modifier.focusRequester(firstTileFocusRequester),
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
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.simple_home_hint),
            fontSize = 18.sp,
            color = colors.onSurfaceVariant,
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
    val colors = OwnTVTheme.colors
    FocusableSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
            .weight(1f)
            .fillMaxHeight(),
        shape = RoundedCornerShape(28.dp),
        unfocusedContainerColor = colors.surfaceContainer,
        focusedContainerColor = colors.primaryContainer,
        focusedScale = 1.04f,
        glowElevation = 12,
    ) { focused ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            OwnTVIcon(
                icon = icon,
                tint = if (focused) GuavaPink else colors.primary,
                modifier = Modifier.size(88.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = if (focused) colors.onPrimaryContainer else colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 20.sp,
                color = if (focused) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            extra()
        }
    }
}

@Composable
private fun LastChannelBadge(channel: ChannelEntity) {
    val colors = OwnTVTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerHighest.copy(alpha = 0.85f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!channel.logoUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = stringResource(R.string.simple_home_last_channel, channel.name),
            fontSize = 17.sp,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
