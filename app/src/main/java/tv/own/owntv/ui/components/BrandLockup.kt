package tv.own.owntv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import tv.own.owntv.R
import tv.own.owntv.ui.theme.OwnTVTheme

/** Guava pink accent of the "player" half of the wordmark (same as the TV banner). */
private val GuavaPink = Color(0xFFF7A1B9)

/**
 * Theme-adaptive "Guava player" wordmark, drawn from brand tokens so it stays legible on both
 * themes: the guava mark, "Guava" in the primary text colour and "player" in guava pink.
 */
@Composable
fun BrandLockup(
    modifier: Modifier = Modifier,
    markSize: Int = 36,
    textSize: Int = 26,
) {
    val colors = OwnTVTheme.colors
    val own = stringResource(R.string.brand_own)
    val tv = stringResource(R.string.brand_tv)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Guava mark (same artwork as the launcher icon and the TV banner)
        Image(
            painter = painterResource(R.drawable.ic_guava_mark),
            contentDescription = null,
            modifier = Modifier.size(markSize.dp),
        )
        Text(
            text = buildAnnotatedString {
                withStyle(androidx.compose.ui.text.SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                    append(own)
                }
                withStyle(androidx.compose.ui.text.SpanStyle(color = GuavaPink, fontWeight = FontWeight.Medium)) {
                    append(tv)
                }
            },
            fontSize = textSize.sp,
        )
    }
}
