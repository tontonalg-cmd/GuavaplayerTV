package tv.own.owntv.guava

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import tv.own.owntv.R
import tv.own.owntv.ui.components.GuavaPink
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageText

/**
 * Guavaplayer (mockup 12): opened by OK on any text field, before the Fire TV keyboard. On the left,
 * "Type with the remote" (the usual keyboard, where the mic dictates) and "Validate"; on the right, a
 * QR code and an address so a phone on the same Wi-Fi types instead — the text arrives on the TV as
 * it is typed, and "Send and validate" on the phone closes this window.
 */
@Composable
fun GuavaTextEntryDialog(
    title: String,
    value: String,
    password: Boolean,
    onValueChange: (String) -> Unit,
    onUseKeyboard: () -> Unit,
    onValidate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val url = remember { GuavaTextServer.open(context, title, value, password) }
    DisposableEffect(url) { onDispose { GuavaTextServer.close(url) } }
    val qr = remember(url) { url?.let { tv.own.owntv.core.companion.CompanionLink.renderQr(it, 360) } }
    var fromPhone by remember { mutableStateOf(false) }
    val incoming by GuavaTextServer.incoming.collectAsStateWithLifecycle()
    LaunchedEffect(incoming) {
        val msg = incoming ?: return@LaunchedEffect
        fromPhone = true
        onValueChange(msg.text)
        if (msg.done) onValidate()
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() } }

    tv.own.owntv.ui.stage.StagePopup(onDismiss = onDismiss, title = title, width = 1060.mpx, scroll = false) {
        // The text so far (dots for a password), marked when it came from the phone.
        Row(
            Modifier.fillMaxWidth().height(64.mpx)
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(14.mpx))
                .padding(horizontal = 18.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shown = if (password) "•".repeat(value.length) else value
            Text(
                shown.ifEmpty { stringResource(R.string.guava_entry_empty) },
                style = stageText(22, 600),
                color = if (shown.isEmpty()) StageColors.Dim else StageColors.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (fromPhone) Text(stringResource(R.string.guava_entry_received), style = stageText(15, 700), color = GuavaPink, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.mpx), horizontalArrangement = Arrangement.spacedBy(24.mpx)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.mpx)) {
                tv.own.owntv.ui.stage.StagePopupOption(
                    title = stringResource(R.string.guava_entry_keyboard),
                    subtitle = stringResource(R.string.guava_entry_keyboard_sub),
                    onClick = onUseKeyboard,
                    modifier = Modifier.focusRequester(first),
                    leading = { tv.own.owntv.ui.stage.StagePopupIcon(OwnTVIcon.PENCIL) },
                )
                tv.own.owntv.ui.stage.StagePopupOption(
                    title = stringResource(R.string.guava_entry_validate),
                    subtitle = stringResource(R.string.guava_entry_validate_sub),
                    onClick = onValidate,
                    leading = { tv.own.owntv.ui.stage.StagePopupIcon(OwnTVIcon.CHECK) },
                )
            }
            Column(
                Modifier.width(360.mpx)
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.mpx))
                    .padding(18.mpx),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.mpx),
            ) {
                Text(stringResource(R.string.guava_entry_phone), style = stageText(20, 800), color = StageColors.Text, textAlign = TextAlign.Center)
                if (qr != null && url != null) {
                    Box(Modifier.background(Color.White, RoundedCornerShape(12.mpx)).padding(10.mpx)) {
                        Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(220.mpx))
                    }
                    Text(
                        stringResource(R.string.guava_entry_phone_sub, url.removePrefix("http://")),
                        style = stageText(15, 500), color = StageColors.Muted, textAlign = TextAlign.Center,
                    )
                } else {
                    Text(stringResource(R.string.guava_entry_no_network), style = stageText(15, 500), color = StageColors.Muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * Guavaplayer (mockup 19): while the keyboard is open on a text field, a small card in the top right
 * corner with the QR code, so a phone on the same Wi-Fi can type instead. It never takes the focus
 * (the remote stays on the keyboard); the text arrives as it is typed, and "Send and validate" on the
 * phone calls [onDone].
 */
@Composable
fun GuavaPhoneTypeCard(
    title: String,
    value: String,
    password: Boolean,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val url = remember { GuavaTextServer.open(context, title, value, password) }
    DisposableEffect(url) { onDispose { GuavaTextServer.close(url) } }
    val qr = remember(url) { url?.let { tv.own.owntv.core.companion.CompanionLink.renderQr(it, 240) } }
    val incoming by GuavaTextServer.incoming.collectAsStateWithLifecycle()
    LaunchedEffect(incoming) {
        val msg = incoming ?: return@LaunchedEffect
        onValueChange(msg.text)
        if (msg.done) onDone()
    }
    if (qr == null || url == null) return
    // Bottom right of the screen, lifted above the on-screen keyboard so it never covers a key (mockup 20 A):
    // anchored to the window, not to the field, which it used to sit on.
    val keyboard = rememberKeyboardHeightPx()
    val imeBottom = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
    val lift = maxOf(keyboard, imeBottom)
    val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 24.mpx.roundToPx() }
    val position = remember(lift, margin) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ) = androidx.compose.ui.unit.IntOffset(
                x = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(0),
                y = (windowSize.height - lift - popupContentSize.height - margin).coerceAtLeast(0),
            )
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = position,
        properties = androidx.compose.ui.window.PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        Row(
            Modifier.width(420.mpx)
                .background(Color(0xF0121A17), RoundedCornerShape(18.mpx))
                .padding(14.mpx),
            horizontalArrangement = Arrangement.spacedBy(14.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.background(Color.White, RoundedCornerShape(10.mpx)).padding(6.mpx)) {
                Image(qr.asImageBitmap(), contentDescription = null, modifier = Modifier.size(120.mpx))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.mpx)) {
                Text(stringResource(R.string.guava_entry_phone), style = stageText(18, 800), color = StageColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.guava_entry_phone_sub, url.removePrefix("http://")), style = stageText(14, 500), color = StageColors.Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Height in pixels of whatever the on-screen keyboard hides at the bottom of the window, 0 when it is closed. */
@Composable
private fun rememberKeyboardHeightPx(): Int {
    val view = androidx.compose.ui.platform.LocalView.current
    var height by remember { mutableStateOf(0) }
    DisposableEffect(view) {
        val root = view.rootView
        val frame = android.graphics.Rect()
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
            root.getWindowVisibleDisplayFrame(frame)
            val hidden = root.height - frame.bottom
            // Below a sixth of the screen it is a navigation or status bar, not a keyboard.
            height = if (hidden > root.height / 6) hidden else 0
        }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        listener.onGlobalLayout()
        onDispose { root.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    return height
}
