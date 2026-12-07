package tv.own.owntv.guava

/**
 * Guavaplayer: what was typed in the "add a playlist" form at the last Start import, kept in memory only
 * (never written to disk) so that coming back after a failed import (wrong password, address…) finds the
 * form filled instead of empty. Cleared as soon as an import succeeds.
 */
object GuavaSourceDraft {
    data class Draft(
        val kind: String,
        val name: String,
        val server: String,
        val username: String,
        val password: String,
        val m3uUrl: String,
        val portalUrl: String,
        val mac: String,
        val epgUrl: String,
        val userAgent: String,
        val referer: String,
    )

    @Volatile var last: Draft? = null
        private set

    fun save(draft: Draft) { last = draft }

    fun clear() { last = null }

    /**
     * An address typed without "http://" or "https://" gets "http://" in front, so nobody has to type it.
     * Blank text and local files ("/sdcard/…") are left as they are.
     */
    fun withScheme(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty() || s.startsWith("/") || s.contains("://")) return s
        return "http://$s"
    }
}
