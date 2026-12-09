package tv.own.owntv.guava

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Guavaplayer's own settings, kept in the app (OwnTV's SettingsRepository ships inside the binary
 * core library and cannot take new keys). Small and per profile, like OwnTV's startup choice.
 */
object GuavaSettings {
    private const val PREFS = "guavaplayer"
    private var prefs: SharedPreferences? = null
    private val changes = MutableStateFlow(0)

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private fun simpleKey(profileId: Long) = "simple_mode_$profileId"

    /** Simple mode: big-tile Home, a short nav rail, and a cold start on the last watched channel. */
    fun simpleMode(profileId: Long): Flow<Boolean> =
        changes.map { prefs?.getBoolean(simpleKey(profileId), false) ?: false }.distinctUntilChanged()

    fun isSimpleMode(profileId: Long): Boolean = prefs?.getBoolean(simpleKey(profileId), false) ?: false

    fun setSimpleMode(profileId: Long, enabled: Boolean) {
        prefs?.edit()?.putBoolean(simpleKey(profileId), enabled)?.apply()
        changes.value++
    }

    private const val DEFAULTS_KEY = "defaults_v1"

    /**
     * Guavaplayer's starting look, applied once per install: the Cinematic Movies & Series layout (big
     * artwork at the top, the grid below; OwnTV keeps the old side-by-side panels after an update), and
     * bigger text for reading from the couch — interface zoom 100 % instead of 90 %, text 115 %. Zoom and
     * text are only raised while they are still at OwnTV's defaults, so a size someone chose is kept.
     */
    suspend fun applyDefaultsOnce(
        settings: tv.own.owntv.core.settings.SettingsRepository,
        clearMetadataCache: suspend () -> Unit = {},
    ) {
        applyDefaultsV7Once(settings)
        applyDefaultsV8Once(settings)
        applyDefaultsV6Once(settings)
        applyDefaultsV5Once(settings, clearMetadataCache)
        applyDefaultsV2Once(settings)
        applyDefaultsV3Once(settings)
        applyDefaultsV4Once(settings)
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_KEY, false)) return
        settings.setVodLayout(tv.own.owntv.core.settings.SettingsRepository.VodLayout.CINEMATIC)
        if (settings.uiZoomPercent.first() == tv.own.owntv.core.theme.UiZoom.DEFAULT) settings.setUiZoomPercent(100)
        val fonts = settings.fontCustomization.first()
        if (fonts.sizePercent == tv.own.owntv.core.theme.UiFontScale.DEFAULT) settings.setFontCustomization(fonts.copy(sizePercent = 115))
        p.edit().putBoolean(DEFAULTS_KEY, true).apply()
    }

    private fun epgAutoKey(sourceId: Long) = "epg_auto_$sourceId"
    fun isEpgAutoDone(sourceId: Long): Boolean = prefs?.getBoolean(epgAutoKey(sourceId), false) ?: true
    fun markEpgAutoDone(sourceId: Long) { prefs?.edit()?.putBoolean(epgAutoKey(sourceId), true)?.apply() }

    /** Guavaplayer's own TMDB relay (a Cloudflare Worker holding the TMDB key); the path segment is its token. */
    const val GUAVA_METADATA_SERVER = "https://guava-tmdb.tontonalg.workers.dev/HyssIdisfbAz6XAn"

    private const val DEFAULTS_V7_KEY = "defaults_v7"
    private const val DEFAULTS_V8_KEY = "defaults_v8"

    /**
     * Eighth batch, once per install (asked 9/12/2026): Films and Séries open on all titles each time the
     * app starts, not on the category picked last time. A newcomer who had once opened « Historique »
     * saw 5 films and thought the rest were gone. Live TV keeps its last category (zapping habit).
     * Still switchable in Paramètres › Listes for whoever wants it back.
     */
    suspend fun applyDefaultsV8Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V8_KEY, false)) return
        settings.setRememberCategoryMovies(false)
        settings.setRememberCategorySeries(false)
        p.edit().putBoolean(DEFAULTS_V8_KEY, true).apply()
    }

    /**
     * Seventh batch, once per install: film and series details and the trending row come through
     * Guavaplayer's own relay, since OwnTV's shared server does not answer forks. Only when no personal
     * TMDB key and no server of one's own are set, so someone's own choice is kept.
     */
    suspend fun applyDefaultsV7Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V7_KEY, false)) return
        val cfg = settings.metadataConfig()
        if (cfg.customServerUrl.isBlank() && cfg.tmdbApiKey.isBlank()) {
            settings.setMetadataServerUrl(GUAVA_METADATA_SERVER)
            rebuildTrendingSoon()
        }
        p.edit().putBoolean(DEFAULTS_V7_KEY, true).apply()
    }

    /**
     * After an update the trending row would otherwise wait for the next catalogue sync to try the relay;
     * this builds it once in the background for every playlist already added. A fresh install has no
     * playlist yet, and its first sync builds the row by itself.
     */
    private fun rebuildTrendingSoon() {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val koin = org.koin.core.context.GlobalContext.get()
                val sources = koin.get<tv.own.owntv.core.database.dao.SourceDao>().observeAll().first()
                val trending = koin.get<tv.own.owntv.core.trending.TrendingRepository>()
                sources.forEach { source -> runCatching { trending.refresh(source.id) } }
            }
        }
    }

    private const val DEFAULTS_V6_KEY = "defaults_v6"

    /**
     * Sixth batch, once per install: Guavaplayer's accent, « Chair de goyave » (mockup 14 B), in place of
     * OwnTV's teal. Only while the accent is still OwnTV's default, so a colour someone chose is kept.
     */
    suspend fun applyDefaultsV6Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V6_KEY, false)) return
        if (settings.customAccent.first().isBlank() && settings.accent.first() == tv.own.owntv.core.theme.AccentColor.TEAL) {
            settings.setCustomAccent(GuavaAccents.DEFAULT.hex)
        }
        p.edit().putBoolean(DEFAULTS_V6_KEY, true).apply()
    }

    private const val DEFAULTS_V5_KEY = "defaults_v5"

    /**
     * Fifth batch, once per install: movie and series summaries from TMDB in French (OwnTV asks TMDB in
     * English unless told otherwise), with TMDB enrichment on. Only when no language was chosen yet; the
     * cached English summaries are dropped so the French ones come in.
     */
    suspend fun applyDefaultsV5Once(settings: tv.own.owntv.core.settings.SettingsRepository, clearMetadataCache: suspend () -> Unit) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V5_KEY, false)) return
        if (settings.metadataMode.first() == tv.own.owntv.core.metadata.MetadataMode.PROVIDER) {
            settings.setMetadataMode(tv.own.owntv.core.metadata.MetadataMode.PROVIDER_PLUS_TMDB)
        }
        if (settings.metadataLanguage.first().isBlank()) {
            settings.setMetadataLanguage("fr")
            runCatching { clearMetadataCache() }
        }
        p.edit().putBoolean(DEFAULTS_V5_KEY, true).apply()
    }

    private const val DEFAULTS_V4_KEY = "defaults_v4"

    /** Fourth batch, once per install: the TV Guide's preview plays the focused channel, not only on OK. */
    suspend fun applyDefaultsV4Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V4_KEY, false)) return
        settings.setGuidePreviewOnOk(false)
        p.edit().putBoolean(DEFAULTS_V4_KEY, true).apply()
    }

    private const val DEFAULTS_V3_KEY = "defaults_v3"

    /** Third batch, once per install: Live TV with the categories always on screen, and sound in previews. */
    suspend fun applyDefaultsV3Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V3_KEY, false)) return
        settings.setLiveLayout(tv.own.owntv.core.settings.SettingsRepository.LiveLayout.SEPARATE)
        settings.setLivePreviewAudio(true)
        p.edit().putBoolean(DEFAULTS_V3_KEY, true).apply()
    }

    private const val DEFAULTS_V2_KEY = "defaults_v2"

    /** Second batch of starting choices, once per install: the nav rail runs the full screen height. */
    suspend fun applyDefaultsV2Once(settings: tv.own.owntv.core.settings.SettingsRepository) {
        val p = prefs ?: return
        if (p.getBoolean(DEFAULTS_V2_KEY, false)) return
        settings.setNavLength(tv.own.owntv.core.settings.SettingsRepository.NavLength.FULL)
        p.edit().putBoolean(DEFAULTS_V2_KEY, true).apply()
    }

    // ---- Library filter (mockups 16–17): ticked languages and unticked genres, per profile and per tab. ----

    private val vodChanges = MutableStateFlow(0)
    private fun langsKey(profileId: Long, series: Boolean) = "vod_langs_${profileId}_${if (series) "s" else "m"}"
    private fun genresOffKey(profileId: Long, series: Boolean) = "vod_genres_off_${profileId}_${if (series) "s" else "m"}"

    /** null until chosen: the list then starts on French when the playlist has it. */
    fun vodLangs(profileId: Long, series: Boolean): Set<String>? = prefs?.getStringSet(langsKey(profileId, series), null)?.toSet()
    fun setVodLangs(profileId: Long, series: Boolean, langs: Set<String>) {
        prefs?.edit()?.putStringSet(langsKey(profileId, series), langs)?.apply()
        vodChanges.value++
    }
    fun vodGenresOff(profileId: Long, series: Boolean): Set<String> = prefs?.getStringSet(genresOffKey(profileId, series), null)?.toSet() ?: emptySet()
    fun setVodGenresOff(profileId: Long, series: Boolean, off: Set<String>) {
        prefs?.edit()?.putStringSet(genresOffKey(profileId, series), off)?.apply()
        vodChanges.value++
    }

    /** Ticks on every change of the Library filter. */
    val vodFilterChanges: Flow<Int> get() = vodChanges

    // --- Phones allowed to send films and channels to this TV (mockup 21) ---
    private const val TRUSTED_PHONES_KEY = "trusted_phones"
    fun isTrustedPhone(deviceId: String): Boolean =
        deviceId.isNotBlank() && (prefs?.getStringSet(TRUSTED_PHONES_KEY, null)?.contains(deviceId) == true)
    fun trustPhone(deviceId: String) {
        val p = prefs ?: return
        val set = (p.getStringSet(TRUSTED_PHONES_KEY, null) ?: emptySet()).toMutableSet()
        set += deviceId
        p.edit().putStringSet(TRUSTED_PHONES_KEY, set).apply()
    }
}
