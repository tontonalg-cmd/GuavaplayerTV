package tv.own.owntv.guava

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import tv.own.owntv.R
import tv.own.owntv.core.live.EpgNowNext
import tv.own.owntv.ui.components.GuavaPink
import tv.own.owntv.ui.format.rememberSystemTimeFormatter
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageText

/**
 * Guavaplayer's channel banner over live video, as TiviMate draws it: the remote's keys and the clock along
 * the top, and along the bottom the channel logo beside the programme on air in large type — times,
 * progress, minutes left, channel number and name, the summary, then what comes next. Shown for a few
 * seconds when a channel starts and on every channel change, with the player's controls hidden.
 */
@Composable
fun GuavaZapBanner(
    number: Int?,
    name: String,
    logoUrl: String?,
    epg: EpgNowNext?,
    modifier: Modifier = Modifier,
) {
    val formatTime = rememberSystemTimeFormatter()
    val nowMs = remember(epg, name) { System.currentTimeMillis() }
    val now = epg?.now
    val ink = Color.White
    val muted = Color(0xFFD7DED9)
    val shade = Color(0xFF08100B)

    Box(modifier.fillMaxSize()) {
        // Top: the keys that work right now, and the time.
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(shade.copy(alpha = 0.92f), shade.copy(alpha = 0.7f), Color.Transparent)))
                .padding(start = 56.mpx, end = 56.mpx, top = 30.mpx, bottom = 60.mpx),
            horizontalArrangement = Arrangement.spacedBy(14.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyPill(stringResource(R.string.guava_banner_key_updown), stringResource(R.string.guava_banner_change_channel))
            KeyPill(stringResource(R.string.guava_banner_key_ok), stringResource(R.string.guava_banner_channel_list))
            KeyPill(stringResource(R.string.guava_banner_key_back), stringResource(R.string.guava_banner_home), highlight = true)
            Box(Modifier.weight(1f))
            Text(formatTime(nowMs), style = stageText(34, 700), color = ink)
        }

        // Bottom: the programme on air, in large type.
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, shade.copy(alpha = 0.88f), shade.copy(alpha = 0.97f), shade.copy(alpha = 0.97f))))
                .padding(start = 72.mpx, end = 72.mpx, top = 150.mpx, bottom = 48.mpx),
            horizontalArrangement = Arrangement.spacedBy(40.mpx),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                Modifier.padding(bottom = 50.mpx).size(170.mpx).clip(RoundedCornerShape(22.mpx)).background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                if (!logoUrl.isNullOrBlank()) {
                    AsyncImage(model = logoUrl, contentDescription = null, modifier = Modifier.fillMaxSize().padding(14.mpx))
                } else {
                    Text(name.take(3).uppercase(), style = stageText(44, 800), color = ink)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.mpx)) {
                Text(now?.title ?: name, style = stageText(52, 800), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(22.mpx), verticalAlignment = Alignment.CenterVertically) {
                    if (now != null) {
                        Text(stringResource(R.string.content_live_time_range, formatTime(now.startMs), formatTime(now.stopMs)), style = stageText(28, 500), color = ink)
                        val span = (now.stopMs - now.startMs).toFloat()
                        if (span > 0f) {
                            val progress = ((nowMs - now.startMs) / span).coerceIn(0f, 1f)
                            Box(Modifier.width(150.mpx).height(8.mpx).clip(RoundedCornerShape(4.mpx)).background(Color.White.copy(alpha = 0.25f))) {
                                Box(Modifier.fillMaxWidth(progress).height(8.mpx).clip(RoundedCornerShape(4.mpx)).background(GuavaPink))
                            }
                        }
                        val left = ((now.stopMs - nowMs) / 60_000L).toInt()
                        if (left in 1..600) Text(stringResource(R.string.guava_banner_minutes_left, left), style = stageText(28, 500), color = muted)
                    }
                    Text(
                        listOfNotNull(number?.toString(), name).joinToString(stringResource(R.string.content_epg_bits_separator)),
                        style = stageText(28, 800), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                now?.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = stageText(26, 500), color = muted, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 1500.mpx))
                }
                epg?.next?.let { next ->
                    Text(
                        stringResource(R.string.guava_banner_next, stringResource(R.string.content_live_time_range, formatTime(next.startMs), formatTime(next.stopMs)), next.title),
                        style = stageText(26, 600), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyPill(key: String, label: String, highlight: Boolean = false) {
    val fg = if (highlight) Color(0xFF2A0F18) else Color.White
    Row(
        Modifier.height(56.mpx).clip(RoundedCornerShape(28.mpx))
            .background(if (highlight) GuavaPink else Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 22.mpx),
        horizontalArrangement = Arrangement.spacedBy(10.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(key, style = stageText(24, 800), color = fg, fontWeight = FontWeight.ExtraBold)
        Text(label, style = stageText(24, 500), color = fg)
    }
}
