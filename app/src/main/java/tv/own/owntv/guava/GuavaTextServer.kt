package tv.own.owntv.guava

import android.content.Context
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tv.own.owntv.R

/**
 * Guavaplayer (mockup 12): a tiny web server on the home network so a phone can type into the text
 * field open on the TV. One session at a time, behind a random code in the address; it only exists
 * while the "how do you want to type?" window is on screen.
 *
 *   GET  /t/<code>         the page (title, current text)
 *   POST /t/<code>/text    the text as typed, sent live
 *   POST /t/<code>/done    the final text: the TV validates
 */
object GuavaTextServer {
    /** What the phone sent: the text, whether it asked to validate, and a counter so equal texts still update. */
    data class Incoming(val text: String, val done: Boolean, val seq: Long)

    private const val PREFERRED_PORT = 8124
    private const val MAX_BODY = 8 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: ServerSocket? = null
    private var job: Job? = null
    private var code: String = ""
    @Volatile private var title: String = ""
    @Volatile private var current: String = ""
    @Volatile private var password: Boolean = false
    private var seq = 0L

    private val _incoming = MutableStateFlow<Incoming?>(null)
    val incoming: StateFlow<Incoming?> = _incoming.asStateFlow()

    /** Starts a session for one field and returns the address for the phone, or null without a network. */
    @Synchronized
    fun open(context: Context, fieldTitle: String, text: String, isPassword: Boolean): String? {
        close()
        title = fieldTitle
        current = text
        password = isPassword
        _incoming.value = null
        code = randomCode()
        val server = runCatching { ServerSocket(PREFERRED_PORT) }.getOrNull()
            ?: runCatching { ServerSocket(0) }.getOrNull()
            ?: return null
        socket = server
        val page = pageTemplate(context.applicationContext)
        job = scope.launch {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                launch { runCatching { client.use { handle(it, page) } } }
            }
        }
        val base = tv.own.owntv.core.companion.CompanionLink.lanUrl(server.localPort)
        return base.trimEnd('/') + "/t/" + code
    }

    /** The TV side changed the text (typed with the remote): the page shows it on its next load. */
    fun updateCurrent(text: String) { current = text }

    /** Closes the session only if it is still the one behind [url]: a field that leaves never ends the next one's. */
    @Synchronized
    fun close(url: String?) {
        if (url != null && url.endsWith("/t/$code")) close()
    }

    @Synchronized
    fun close() {
        runCatching { socket?.close() }
        socket = null
        job?.cancel()
        job = null
    }

    private fun handle(client: Socket, page: String) {
        client.soTimeout = 10_000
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
        val prefix = "/t/$code"
        when {
            code.isEmpty() || !path.startsWith(prefix) -> send(client, 404, "text/plain", "")
            method == "GET" && (path == prefix || path == "$prefix/") -> send(client, 200, "text/html", fill(page))
            method == "POST" && (path == "$prefix/text" || path == "$prefix/done") -> {
                val body = readBody(input, length.coerceIn(0, MAX_BODY))
                current = body
                synchronized(this) { seq++; _incoming.value = Incoming(body, path.endsWith("/done"), seq) }
                send(client, 200, "text/plain", "ok")
            }
            else -> send(client, 404, "text/plain", "")
        }
    }

    private fun pageTemplate(context: Context): String {
        val raw = runCatching { context.assets.open("guava_text_entry.html").bufferedReader().use { it.readText() } }.getOrDefault("")
        return raw
            .replace("{{waiting}}", esc(context.getString(R.string.guava_entry_page_waiting)))
            .replace("{{hint}}", esc(context.getString(R.string.guava_entry_page_hint)))
            .replace("{{send}}", esc(context.getString(R.string.guava_entry_page_send)))
            .replace("{{sent}}", escJs(context.getString(R.string.guava_entry_page_sent)))
            .replace("{{lost}}", escJs(context.getString(R.string.guava_entry_page_lost)))
    }

    private fun fill(page: String): String = page
        .replace("{{title}}", esc(title))
        .replace("{{value}}", esc(current))
        .replace("{{type}}", if (password) "password" else "text")

    // Text placed inside a '…' string of the page's script: an apostrophe ("La TV n'écoute plus") used to
    // end the string early and stop the whole script, so nothing typed on the phone ever reached the TV.
    private fun escJs(s: String) = s.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\u003c")

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun send(client: Socket, code: Int, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val status = if (code == 200) "200 OK" else "404 Not Found"
        val head = "HTTP/1.1 $status\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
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

    private fun randomCode(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return buildString { repeat(6) { append(alphabet[rnd.nextInt(alphabet.length)]) } }
    }
}
