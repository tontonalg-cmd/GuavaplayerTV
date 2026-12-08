package tv.own.owntv.guava

import java.util.Locale

/**
 * Board 27, option B: the player's info lines under a film or an episode.
 *  - the provider's raw name (« FR - From - S01E04 - A Rock and… ») becomes the episode's own title;
 *  - the technical facts become ONE grey line, bitrate and engine last, so that when it is too long
 *    the ellipsis eats those first and never a fact cut in the middle.
 */
object GuavaPlayerInfo {
    /** « FR - », « EN| », « TOP : », « 4K - » … at the very start of a provider's name. */
    private val TAG_PREFIX = Regex("^\\s*[A-Z0-9]{2,4}\\s*[-|:]\\s*")
    /** « From - S01E04 - » (show and episode code) ahead of the episode's own title. */
    private val EPISODE_CODE = Regex("^.*?\\bS\\d{1,2}\\s*E\\d{1,3}\\b\\s*[-:|]?\\s*", RegexOption.IGNORE_CASE)
    private val BITRATE = Regex("\\b(k|m)bps\\b", RegexOption.IGNORE_CASE)

    /** The title to show: the raw name without its language tag nor « Show - S01E04 - »; never empty. */
    fun cleanTitle(raw: String): String {
        var t = raw.trim()
        val noTag = TAG_PREFIX.replace(t, "")
        if (noTag.isNotBlank()) t = noTag
        val noCode = EPISODE_CODE.replace(t, "")
        if (noCode.isNotBlank() && noCode.length >= 2) t = noCode
        return t.trim().trim('-', '|', ':').trim().ifBlank { raw.trim() }
    }

    /** One fact, in French when the app speaks French: « 24 FPS » → « 24 i/s », « 4.7 Mbps » → « 4,7 Mb/s ». */
    private fun localize(chip: String, french: Boolean): String {
        if (!french) return chip
        return chip
            .replace(Regex("(\\d)\\s*FPS\\b", RegexOption.IGNORE_CASE), "$1 i/s")
            .replace(Regex("(\\d)\\.(\\d)(?=\\s*[kKmM]bps)"), "$1,$2")
            .replace(Regex("\\b([kKmM])bps\\b")) { "${it.groupValues[1]}b/s" }
    }

    /** The technical line: video facts, then bitrate, then the engine (MPV / EXO). */
    fun techLine(chips: List<String>, engine: String?, separator: String, locale: Locale = Locale.getDefault()): String {
        val french = locale.language == "fr"
        val (rate, facts) = chips.filter { it.isNotBlank() }.partition { BITRATE.containsMatchIn(it) }
        return (facts + rate + listOfNotNull(engine?.takeIf { it.isNotBlank() }))
            .distinct()
            .joinToString(separator) { localize(it, french) }
    }
}
