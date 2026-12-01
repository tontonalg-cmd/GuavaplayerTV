package tv.own.owntv.guava

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import java.io.File
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Guavaplayer: a still of the live channel, for the simple Home's TV tile (mockup 10 B). While a live
 * channel plays full screen the shell asks for a small copy of the video surface every so often; the
 * last good one is kept on disk with the channel it came from. Best-effort: a surface the system
 * cannot copy (tunnelled playback, protected content) just leaves the previous still in place.
 */
object GuavaFrameGrab {
    private const val FILE = "guava_last_live.jpg"
    private const val PREFS = "guavaplayer"
    private const val KEY_CHANNEL = "last_live_capture_channel"
    private const val W = 640
    private const val H = 360

    @Volatile private var current: WeakReference<SurfaceView>? = null

    private val _version = MutableStateFlow(0L)

    /** Changes each time a new still is saved, so the tile reloads it. */
    val version: StateFlow<Long> = _version.asStateFlow()

    /** The video surfaces call these as their surface comes and goes; the newest one is copied. */
    fun attach(view: SurfaceView) { current = WeakReference(view) }
    fun detach(view: SurfaceView) { if (current?.get() === view) current = null }

    fun file(context: Context): File = File(context.filesDir, FILE)

    /** The channel the saved still shows, or null when there is none yet. */
    fun capturedChannel(context: Context): Long? {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_CHANNEL, -1L)
        return id.takeIf { it >= 0 && file(context).exists() }
    }

    fun capture(context: Context, channelId: Long) {
        val view = current?.get() ?: return
        if (!view.isAttachedToWindow || view.width <= 0 || view.holder.surface?.isValid != true) return
        val app = context.applicationContext
        val bmp = runCatching { Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return
        runCatching {
            PixelCopy.request(view, bmp, { result ->
                if (result != PixelCopy.SUCCESS || isMostlyBlack(bmp)) { bmp.recycle(); return@request }
                Thread {
                    runCatching {
                        val tmp = File(app.filesDir, "$FILE.tmp")
                        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                        tmp.renameTo(file(app))
                        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_CHANNEL, channelId).apply()
                        _version.value = System.currentTimeMillis()
                    }
                    bmp.recycle()
                }.start()
            }, Handler(Looper.getMainLooper()))
        }.onFailure { bmp.recycle() }
    }

    /** A copy of a surface the system will not read comes back black: not worth keeping. */
    private fun isMostlyBlack(bmp: Bitmap): Boolean {
        var bright = 0
        for (y in 1..8) for (x in 1..8) {
            val p = bmp.getPixel(x * W / 9, y * H / 9)
            val lum = ((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)
            if (lum > 60) bright++
        }
        return bright < 4
    }
}
