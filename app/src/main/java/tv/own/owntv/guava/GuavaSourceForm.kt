package tv.own.owntv.guava

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import tv.own.owntv.R
import tv.own.owntv.features.settings.SettingHelp
import tv.own.owntv.features.settings.SettingValue
import tv.own.owntv.features.settings.StageSettingRow
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.stage.StageFocus
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * Board 26: the add-a-source form's big « Start import » button, right under the password — where
 * the remote arrives going down — instead of the side panel's pill at the top right.
 * Drawn in the accent even unfocused so it reads as THE button of the page; until the form can be
 * sent it stays in place, greyed, and says what is missing.
 */
@Composable
fun GuavaImportButton(
    label: String,
    canStart: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val a = stageAccent
    val shape = RoundedCornerShape(18.mpx)
    StageSurface(
        onClick = { if (canStart) onClick() },
        radius = 18.mpx,
        focusStyle = StageFocus.PRIMARY,
        idle = Modifier.background(if (canStart) a.accent else StageColors.ControlFill, shape),
        contentAlignment = Alignment.Center,
        modifier = modifier
            .focusRequester(focusRequester)
            .padding(top = 10.mpx, bottom = 6.mpx)
            .fillMaxWidth()
            .height(84.mpx),
    ) { _ ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.mpx, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.mpx),
        ) {
            val ink = if (canStart) a.onAccent else StageColors.Muted
            OwnTVIcon(OwnTVIcon.DOWNLOADS, ink, Modifier.size(28.mpx))
            Text(
                if (canStart) label else stringResource(R.string.guava_import_fill_fields),
                style = stageText(if (canStart) 26 else 21, 800),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Board 26: the row that unfolds (or folds) everything but the essentials. */
@Composable
fun GuavaAdvancedOptionsRow(open: Boolean, changed: Boolean, onToggle: () -> Unit, help: SettingHelp) {
    StageSettingRow(
        icon = OwnTVIcon.GEAR,
        title = stringResource(if (open) R.string.guava_advanced_options_hide else R.string.guava_advanced_options),
        desc = stringResource(if (changed) R.string.guava_advanced_options_changed else R.string.guava_advanced_options_desc),
        value = SettingValue.Custom {
            OwnTVIcon(if (open) OwnTVIcon.CHEVRON_UP else OwnTVIcon.CHEVRON_DOWN, StageColors.Muted, Modifier.size(22.mpx))
        },
        onClick = onToggle,
        // The small accent dot: something in there differs from the defaults.
        pinned = changed && !open,
        help = help,
    )
}
