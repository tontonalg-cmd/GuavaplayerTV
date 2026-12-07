package tv.own.owntv.guava

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.room.useReaderConnection
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.koin.core.context.GlobalContext
import tv.own.owntv.core.database.OwnTVDatabase
import tv.own.owntv.core.database.dao.SeriesDao
import tv.own.owntv.core.database.dao.SourceDao
import tv.own.owntv.core.repository.SeriesRepository

/**
 * Guavaplayer (mockup 21): the TV side of « Envoyer à Guavaplayer TV ». While the app is on screen it
 * listens on the home network and announces itself (Android's network service discovery), so the phone
 * finds it without typing an address. A phone sends what it is watching — the playlist's server and the
 * provider's own id for the film, episode or channel — and this TV finds the same item in its own
 * catalogue and plays it with its own subscription. A phone it has never seen is asked about first.
 *
 *   GET  /guava/hello   who is this (app, name)
 *   POST /guava/play    JSON: deviceId, device, kind (movie|episode|live), host, remoteId, name,
 *                       seriesRemoteId, seriesName, season, episode, positionMs
 *   POST /guava/stop    the phone takes the film back
 *   POST /guava/status  JSON: deviceId, device, playing — what an accepted phone is watching (mockup 23)
 *
 * GET /guava/hello also says what this TV is playing, so the phone can show « libre » or « en lecture ».
 */
object GuavaRemoteReceiver {
    const val PORT = 8125
    const val SERVICE_TYPE = "_guavaplayer._tcp."
    private const val MAX_BODY = 16 * 1024
    private const val APPROVAL_TIMEOUT_MS = 60_000L

    sealed interface Command {
        data class Movie(val movieId: Long, val positionMs: Long, val title: String) : Command
        data class Episode(val seriesId: Long, val episodeId: Long, val positionMs: Long, val title: String) : Command
        data class Live(val channelId: Long, val title: String) : Command
        data object Stop : Command
    }

    /** A phone asking for the first time; the TV answers with [answer]. */
    class Approval(val deviceName: String) { internal val reply = CompletableDeferred<Boolean>() }

    /** What an accepted phone said it is watching; it fades out unless the phone says it again. */
    data class PhoneWatching(val device: String, val title: String, val until: Long)

    /** What this TV is playing, from the shell; null when nothing is. */
    @Volatile var nowPlaying: () -> String? = { null }

    private val _phone = MutableStateFlow<PhoneWatching?>(null)
    val phone: StateFlow<PhoneWatching?> = _phone.asStateFlow()
    private const val PHONE_STATUS_TTL_MS = 100_000L

    /** Drops the phone's line once it has stopped saying it is watching. */
    fun expirePhone() {
        val p = _phone.value ?: return
        if (System.currentTimeMillis() > p.until) _phone.value = null
    }

    /** Something to tell on screen: a film sent, or one this TV cannot find. */
    data class Notice(val sent: Boolean, val title: String, val positionMs: Long, val seq: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: ServerSocket? = null
    private var job: Job? = null
    private var nsd: NsdManager? = null
    private var nsdListener: NsdManager.RegistrationListener? = null
    private var noticeSeq = 0L

    private val _commands = MutableSharedFlow<Command>(extraBufferCapacity = 4)
    val commands: SharedFlow<Command> = _commands.asSharedFlow()

    private val _approval = MutableStateFlow<Approval?>(null)
    val approval: StateFlow<Approval?> = _approval.asStateFlow()

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    fun answer(accept: Boolean) {
        val pending = _approval.value ?: return
        _approval.value = null
        pending.reply.complete(accept)
    }

    @Synchronized
    fun start(context: Context) {
        if (socket != null) return
        val server = runCatching { ServerSocket(PORT) }.getOrNull()
            ?: runCatching { ServerSocket(0) }.getOrNull()
            ?: return
        socket = server
        job = scope.launch {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                launch { runCatching { client.use { handle(it) } } }
            }
        }
        announce(context.applicationContext, server.localPort)
    }

    @Synchronized
    fun stop() {
        runCatching { nsdListener?.let { nsd?.unregisterService(it) } }
        nsdListener = null
        runCatching { socket?.close() }
        socket = null
        job?.cancel()
        job = null
        _phone.value = null
        answer(false)
    }

    private fun tvName(context: Context): String =
        runCatching { android.provider.Settings.Global.getString(context.contentResolver, "device_name") }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: Build.MODEL

    private fun announce(context: Context, port: Int) {
        val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "Guavaplayer · " + tvName(context)
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) {}
        }
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }.onSuccess {
            nsd = manager
            nsdListener = listener
        }
    }

    private suspend fun handle(client: Socket) {
        client.soTimeout = 15_000
        val input = BufferedInputStream(client.getInputStream())
        val requestLine = readLine(input) ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1].substringBefore('?')
        var length = 0
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0 && line.substring(0, colon).trim().equals("content-length", ignoreCase = true)) {
                length = line.substring(colon + 1).trim().toIntOrNull() ?: 0
            }
        }
        when {
            method == "GET" && path == "/guava/hello" -> {
                val playing = runCatching { nowPlaying() }.getOrNull().orEmpty()
                send(client, 200, JSONObject().put("app", "guavaplayer-tv").put("v", 1).put("playing", playing).toString())
            }
            method == "POST" && path == "/guava/status" -> {
                val body = runCatching { JSONObject(readBody(input, length.coerceIn(0, MAX_BODY))) }.getOrNull()
                // Only a phone already accepted: a status never asks « Accepter ce téléphone ? ».
                if (body == null || !GuavaSettings.isTrustedPhone(body.optString("deviceId"))) {
                    send(client, 403, status("refused"))
                    return
                }
                val title = body.optString("playing").take(80)
                _phone.value = if (title.isBlank()) null else PhoneWatching(
                    device = body.optString("device").ifBlank { "?" }.take(40),
                    title = title,
                    until = System.currentTimeMillis() + PHONE_STATUS_TTL_MS,
                )
                send(client, 200, status("ok"))
            }
            method == "POST" && (path == "/guava/play" || path == "/guava/stop") -> {
                val body = runCatching { JSONObject(readBody(input, length.coerceIn(0, MAX_BODY))) }.getOrNull()
                if (body == null) { send(client, 400, status("bad")); return }
                if (!allowed(body)) { send(client, 403, status("refused")); return }
                if (path == "/guava/stop") {
                    _commands.tryEmit(Command.Stop)
                    send(client, 200, status("ok"))
                    return
                }
                val command = runCatching { resolve(body) }.getOrNull()
                val title = body.optString("name")
                if (command == null) {
                    _notice.value = Notice(sent = false, title = title, positionMs = 0, seq = ++noticeSeq)
                    send(client, 404, status("notfound"))
                } else {
                    // The phone hands over: it has stopped, so its « regarde … » line goes now.
                    _phone.value = null
                    _commands.tryEmit(command)
                    _notice.value = Notice(sent = true, title = title, positionMs = body.optLong("positionMs"), seq = ++noticeSeq)
                    send(client, 200, status("ok"))
                }
            }
            else -> send(client, 404, status("unknown"))
        }
    }

    private fun status(value: String) = JSONObject().put("status", value).toString()

    /** A phone already accepted, or one the person in front of the TV accepts now. */
    private suspend fun allowed(body: JSONObject): Boolean {
        val deviceId = body.optString("deviceId")
        if (deviceId.isBlank()) return false
        if (GuavaSettings.isTrustedPhone(deviceId)) return true
        if (_approval.value != null) return false
        val ask = Approval(body.optString("device").ifBlank { "?" }.take(40))
        _approval.value = ask
        val yes = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { ask.reply.await() } ?: false
        if (_approval.value === ask) _approval.value = null
        if (yes) GuavaSettings.trustPhone(deviceId)
        return yes
    }

    private fun hostOf(url: String): String =
        runCatching { URI(url.trim()).host }.getOrNull()?.lowercase()
            ?: url.substringAfter("://").substringBefore('/').substringBefore(':').lowercase()

    /** The same item in this TV's own catalogue: the provider's id first, the name if the playlist has none. */
    private suspend fun resolve(body: JSONObject): Command? {
        val koin = GlobalContext.get()
        val db = koin.get<OwnTVDatabase>()
        val sources = koin.get<SourceDao>().observeAll().first()
        val host = body.optString("host").lowercase()
        val ids = sources.filter { hostOf(it.url) == host }.ifEmpty { sources }.map { it.id }
        if (ids.isEmpty()) return null
        val inList = ids.joinToString(",")
        val remoteId = body.optString("remoteId")
        val name = body.optString("name")
        val position = body.optLong("positionMs").coerceAtLeast(0)
        return when (body.optString("kind")) {
            "movie" -> find(db, "movies", inList, remoteId, name)?.let { Command.Movie(it, position, name) }
            "live" -> find(db, "channels", inList, remoteId, name)?.let { Command.Live(it, name) }
            "episode" -> {
                val seriesId = find(db, "series", inList, body.optString("seriesRemoteId"), body.optString("seriesName")) ?: return null
                val season = body.optInt("season")
                val number = body.optInt("episode")
                val episodeSql = "SELECT id FROM episodes WHERE seriesId = ? AND seasonNumber = ? AND episodeNumber = ? LIMIT 1"
                var episodeId = one(db, episodeSql, seriesId, season.toLong(), number.toLong())
                if (episodeId == null) {
                    // This TV may never have opened the show: fetch its episodes from the provider first.
                    val show = koin.get<SeriesDao>().getSeriesById(seriesId) ?: return null
                    runCatching { koin.get<SeriesRepository>().loadEpisodes(show) }
                    episodeId = one(db, episodeSql, seriesId, season.toLong(), number.toLong())
                }
                episodeId?.let { Command.Episode(seriesId, it, position, name) }
            }
            else -> null
        }
    }

    private suspend fun find(db: OwnTVDatabase, table: String, inList: String, remoteId: String, name: String): Long? {
        if (remoteId.isNotBlank()) {
            one(db, "SELECT id FROM $table WHERE sourceId IN ($inList) AND remoteId = ? LIMIT 1", remoteId)?.let { return it }
        }
        if (name.isNotBlank()) {
            one(db, "SELECT id FROM $table WHERE sourceId IN ($inList) AND name = ? LIMIT 1", name)?.let { return it }
        }
        return null
    }

    private suspend fun one(db: OwnTVDatabase, sql: String, vararg args: Any): Long? = db.useReaderConnection { c ->
        c.usePrepared(sql) { st ->
            args.forEachIndexed { i, a -> if (a is Long) st.bindLong(i + 1, a) else st.bindText(i + 1, a.toString()) }
            if (st.step()) st.getLong(0) else null
        }
    }

    private fun send(client: Socket, code: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val reason = when (code) { 200 -> "OK"; 400 -> "Bad Request"; 403 -> "Forbidden"; else -> "Not Found" }
        val head = "HTTP/1.1 $code $reason\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
        client.getOutputStream().apply { write(head.toByteArray(Charsets.US_ASCII)); write(bytes); flush() }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) return out.toString(Charsets.UTF_8.name()).trimEnd('\r')
            if (out.size() < 4096) out.write(b)
        }
    }

    private fun readBody(input: BufferedInputStream, length: Int): String {
        val buf = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(buf, read, length - read)
            if (n <= 0) break
            read += n
        }
        return String(buf, 0, read, Charsets.UTF_8)
    }
}
