package tv.own.owntv.guava

import tv.own.owntv.R

/**
 * Guavaplayer's own accent colours (mockup 14), offered first in Settings › Appearance › Accent color,
 * before OwnTV's presets. They are stored as a custom accent (hex), which OwnTV already supports.
 */
enum class GuavaAccents(val hex: String, val labelRes: Int) {
    FLESH("#FF7F6E", R.string.guava_accent_flesh),
    PINK("#FF8FAB", R.string.guava_accent_pink),
    RASPBERRY("#E0457A", R.string.guava_accent_raspberry);

    val argb: Long get() = 0xFF000000L or hex.removePrefix("#").toLong(16)

    companion object {
        /** The accent a new install starts with: « Chair de goyave ». */
        val DEFAULT = FLESH
        val all: List<GuavaAccents> = entries
    }
}
