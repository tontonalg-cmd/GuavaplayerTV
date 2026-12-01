package tv.own.owntv.guava

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import tv.own.owntv.core.database.dao.SourceDao
import tv.own.owntv.core.epg.EpgSourceStore
import tv.own.owntv.core.model.SourceType
import tv.own.owntv.core.parser.XtreamClient
import tv.own.owntv.core.sync.work.EpgSyncScheduler

/**
 * Guavaplayer: the provider's TV guide works straight away, as in TiviMate. OwnTV only downloads a guide
 * the user adds in Settings › EPG sources; here, once an Xtream playlist has finished its first import,
 * its own `xmltv.php` feed (or the playlist's manual EPG URL) is added to the EPG sources and one
 * download is started. Its progress shows in the shell's sync pill like any guide refresh.
 *
 * Once per playlist: removing the entry afterwards is respected, it is never put back.
 */
object GuavaEpgAuto {
    private const val TAG = "GuavaEpgAuto"

    fun start(scope: CoroutineScope) {
        scope.launch {
            runCatching {
                val koin = GlobalContext.get()
                val sources = koin.get<SourceDao>()
                val store = koin.get<EpgSourceStore>()
                val scheduler = koin.get<EpgSyncScheduler>()
                val xtream = koin.get<XtreamClient>()
                sources.observeAll().collect { list ->
                    list.filter { it.type == SourceType.XTREAM && (it.lastSyncAt ?: 0L) > 0L && !GuavaSettings.isEpgAutoDone(it.id) }
                        .forEach { source ->
                            runCatching {
                                val url = source.epgUrl?.takeIf { it.isNotBlank() } ?: xtream.xmltvUrl(source)
                                val already = store.getAll().any { it.url == url }
                                if (!already) {
                                    val epg = store.ensure(source.name, url, source.userAgent)
                                    scheduler.enqueueSync(epg.id, "guavaplayer-auto")
                                }
                                GuavaSettings.markEpgAutoDone(source.id)
                            }.onFailure { Log.w(TAG, "Auto EPG failed for source ${source.id}", it) }
                        }
                }
            }.onFailure { Log.w(TAG, "Auto EPG watcher stopped", it) }
        }
    }
}
