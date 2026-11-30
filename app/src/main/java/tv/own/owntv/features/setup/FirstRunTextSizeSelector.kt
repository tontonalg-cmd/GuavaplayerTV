package tv.own.owntv.features.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tv.own.owntv.R
import tv.own.owntv.features.settings.data.SettingsRepository
import tv.own.owntv.ui.components.FocusableSurface
import tv.own.owntv.ui.theme.FontCustomization
import tv.own.owntv.ui.theme.OwnTVTheme

/** The three first-run text sizes (main app text, in percent of the default size). */
private val TextSizeChoices = listOf(
    100 to R.string.setup_text_size_normal,
    120 to R.string.setup_text_size_large,
    140 to R.string.setup_text_size_extra_large,
)

/**
 * Guavaplayer: text size chosen on the welcome screen, right under the language, so a viewer who reads
 * small text with difficulty can fix it before anything else. It writes the same setting as
 * Settings › Font customization › Font size, and applies live.
 */
@Composable
fun FirstRunTextSizeSelector(modifier: Modifier = Modifier) {
    val settings = koinInject<SettingsRepository>()
    val scope = rememberCoroutineScope()
    val fonts by settings.fontCustomization.collectAsStateWithLifecycle(initialValue = FontCustomization())
    val colors = OwnTVTheme.colors
    // The stored size may be any 5 % step (set later in Settings): highlight the nearest choice.
    val selected = TextSizeChoices.minByOrNull { (pct, _) -> kotlin.math.abs(pct - fonts.sizePercent) }?.first

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.setup_text_size),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.height(84.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextSizeChoices.forEachIndexed { index, (pct, label) ->
                val isSelected = pct == selected
                FocusableSurface(
                    onClick = { scope.launch { settings.setFontCustomization(fonts.copy(sizePercent = pct)) } },
                    modifier = Modifier.width(128.dp).height(72.dp),
                    selected = isSelected,
                    shape = RoundedCornerShape(18.dp),
                    focusedContainerColor = colors.primaryContainer,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    selectedContainerColor = colors.secondaryContainer,
                    focusedScale = 1.05f,
                ) { focused ->
                    val fg = when {
                        focused -> colors.onPrimaryContainer
                        isSelected -> colors.onSecondaryContainer
                        else -> colors.onSurface
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.setup_text_size_sample),
                            fontSize = (20 + index * 6).sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                        )
                        Text(text = stringResource(label), fontSize = 14.sp, color = fg)
                    }
                }
            }
        }
    }
}
