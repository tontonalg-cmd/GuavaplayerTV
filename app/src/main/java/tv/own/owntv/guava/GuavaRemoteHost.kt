package tv.own.owntv.guava

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.own.owntv.R
import tv.own.owntv.ui.stage.StagePill
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * Everything « Envoyer à Guavaplayer TV » shows on the TV (mockup 21): the receiver runs while the app is
 * on screen, a phone seen for the first time is asked about, and a small bubble says what was sent.
 * [onCommand] plays (or stops) through the shell's own paths.
 */
@Composable
fun GuavaRemoteHost(
    nowPlaying: () -> String?,
    onPhoneStarted: () -> Unit,
    onCommand: suspend (GuavaRemoteReceiver.Command) -> Unit,
) {
    GuavaRemoteReceiver.nowPlaying = nowPlaying
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> GuavaRemoteReceiver.start(context)
                Lifecycle.Event.ON_STOP -> GuavaRemoteReceiver.stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) GuavaRemoteReceiver.start(context)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            GuavaRemoteReceiver.stop()
        }
    }
    val run by rememberUpdatedState(onCommand)
    LaunchedEffect(Unit) { GuavaRemoteReceiver.commands.collect { runCatching { run(it) } } }

    val approval by GuavaRemoteReceiver.approval.collectAsStateWithLifecycle()
    approval?.let { ApprovalDialog(it.deviceName) }

    val notice by GuavaRemoteReceiver.notice.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf<GuavaRemoteReceiver.Notice?>(null) }
    LaunchedEffect(notice) {
        val n = notice ?: return@LaunchedEffect
        shown = n
        delay(6_000)
        if (shown == n) shown = null
    }
    shown?.let { NoticeBubble(it) }

    // Option 4 of mockup 23: the phone's line fades out once it stops saying it is watching.
    val phone by GuavaRemoteReceiver.phone.collectAsStateWithLifecycle()
    // Only when the phone starts something (or changes title), not at each of its 15-second reminders.
    val phoneTitle = phone?.title
    val started by rememberUpdatedState(onPhoneStarted)
    LaunchedEffect(phoneTitle) { if (phoneTitle != null) started() }
    LaunchedEffect(phone) {
        while (phone != null) {
            delay(15_000)
            GuavaRemoteReceiver.expirePhone()
        }
    }
}

/**
 * Mockup 24: what an accepted phone is watching, as a pill in the top-right row — the same shape and
 * height as the others, with an orange edge so it reads at a glance from the sofa.
 */
@Composable
fun GuavaPhonePill(phone: GuavaRemoteReceiver.PhoneWatching) {
    StagePill(
        text = phone.title,
        small = phone.device,
        icon = tv.own.owntv.ui.components.OwnTVIcon.PHONE,
        onClick = {},
        // Information only: the D-pad never stops on it.
        modifier = Modifier.widthIn(max = 360.mpx)
            .focusProperties { canFocus = false }
            .border(2.mpx, Color(0xFFFFB020), RoundedCornerShape(50))
            .background(Color(0x33FFB020), RoundedCornerShape(50)),
    )
}

@Composable
private fun ApprovalDialog(deviceName: String) {
    val accept = remember { FocusRequester() }
    Dialog(onDismissRequest = { GuavaRemoteReceiver.answer(false) }) {
        BackHandler { GuavaRemoteReceiver.answer(false) }
        Column(
            Modifier.width(620.mpx).background(Color(0xF7121A17), RoundedCornerShape(22.mpx)).padding(28.mpx),
            verticalArrangement = Arrangement.spacedBy(12.mpx),
        ) {
            Text(stringResource(R.string.guava_remote_accept_title), style = stageText(26, 800), color = StageColors.Text)
            Text(
                stringResource(R.string.guava_remote_accept_body, deviceName),
                style = stageText(18, 500), color = StageColors.Muted, maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 8.mpx), horizontalArrangement = Arrangement.spacedBy(14.mpx)) {
                StagePill(
                    text = stringResource(R.string.guava_remote_accept_yes),
                    onClick = { GuavaRemoteReceiver.answer(true) },
                    modifier = Modifier.focusRequester(accept),
                    highlighted = true,
                )
                StagePill(text = stringResource(R.string.guava_remote_accept_no), onClick = { GuavaRemoteReceiver.answer(false) })
            }
        }
    }
    LaunchedEffect(Unit) { delay(150); runCatching { accept.requestFocus() } }
}

@Composable
private fun NoticeBubble(notice: GuavaRemoteReceiver.Notice) {
    val accent = stageAccent.accent
    Popup(alignment = Alignment.BottomEnd, properties = PopupProperties(focusable = false)) {
        Column(
            Modifier.padding(end = 40.mpx, bottom = 40.mpx).width(460.mpx)
                .background(Color(0xF2121A17), RoundedCornerShape(18.mpx)).padding(18.mpx),
            verticalArrangement = Arrangement.spacedBy(6.mpx),
        ) {
            Text(
                stringResource(if (notice.sent) R.string.guava_remote_sent else R.string.guava_remote_notfound),
                style = stageText(15, 800), color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val title = if (notice.sent && notice.positionMs > 0) {
                stringResource(R.string.guava_remote_resume_at, notice.title, formatPosition(notice.positionMs))
            } else {
                notice.title
            }
            Text(title, style = stageText(19, 800), color = StageColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun formatPosition(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
