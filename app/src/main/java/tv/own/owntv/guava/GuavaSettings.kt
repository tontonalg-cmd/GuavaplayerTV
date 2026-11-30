package tv.own.owntv.guava

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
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
}
