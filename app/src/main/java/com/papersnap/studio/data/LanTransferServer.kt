package com.papersnap.studio.data

import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight, zero-internet embedded HTTP server that shares a single exported PDF over the
 * local Wi-Fi / hotspot LAN via a short-lived tokenized URL.
 */
class LanTransferServer(
    private val file: File,
    private val displayName: String,
    private val mimeType: String = "application/pdf",
    private val onDownloadCountChanged: (Int) -> Unit = {}
) {
    private val running = AtomicBoolean(false)
    private val downloads = AtomicInteger(0)
    private val token = buildToken()
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null

    var url: String? = null
        private set

    fun start(): String? {
        if (running.get()) return url
        val ip = findLocalLanIpv4() ?: return null
        return runCatching {
            val ss = ServerSocket(0)
            serverSocket = ss
            running.set(true)
            val boundUrl = "http://$ip:${ss.localPort}/$token"
            url = boundUrl
            executor.execute { acceptLoop(ss) }
            boundUrl
        }.getOrNull()
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor.shutdownNow()
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (running.get() && !ss.isClosed) {
            val socket = runCatching { ss.accept() }.getOrNull() ?: break
            executor.execute { handleClient(socket) }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                val method = parts.getOrNull(0).orEmpty().uppercase(Locale.US)
                val rawPath = parts.getOrNull(1).orEmpty().substringBefore('?')
                if (method != "GET" && method != "HEAD") {
                    sendText(s.getOutputStream(), 405, "Method Not Allowed", "text/plain", "Method Not Allowed")
                    return
                }
                // Consume remaining HTTP headers
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }

                val out = s.getOutputStream()
                when (rawPath) {
                    "/$token", "/$token/" -> {
                        val sizeLabel = formatBytes(file.length())
                        val safeName = escapeHtml(displayName)
                        val html = """
                            <!doctype html>
                            <html lang="en"><head>
                            <meta charset="utf-8">
                            <meta name="viewport" content="width=device-width,initial-scale=1">
                            <title>$safeName · PaperSnap Studio</title>
                            <style>
                            body{margin:0;font-family:system-ui,-apple-system,sans-serif;background:#0c201d;color:#eef6f3;display:flex;min-height:100vh;align-items:center;justify-content:center;padding:20px}
                            .card{max-width:420px;width:100%;background:#13312c;border:1px solid #285950;border-radius:18px;padding:28px;text-align:center;box-shadow:0 18px 40px rgba(0,0,0,.35)}
                            h1{font-size:20px;margin:0 0 8px;word-break:break-word}
                            p{color:#9fd8c5;font-size:13px;margin:0 0 22px}
                            a.btn{display:inline-block;background:#1f9a7b;color:#fff;text-decoration:none;font-weight:700;padding:13px 26px;border-radius:12px;font-size:15px}
                            a.btn:hover{background:#178569}
                            small{display:block;margin-top:18px;color:#7ca89a;font-size:11px}
                            </style></head><body><div class="card">
                            <h1>$safeName</h1>
                            <p>PaperSnap Studio · Offline Wi-Fi Transfer · $sizeLabel</p>
                            <a class="btn" href="/$token/download">Download File</a>
                            <small>Only reachable on your local Wi-Fi while the app dialog stays open.</small>
                            </div></body></html>
                        """.trimIndent()
                        sendText(out, 200, "OK", "text/html; charset=utf-8", html)
                    }

                    "/$token/download" -> {
                        if (!file.exists()) {
                            sendText(out, 404, "Not Found", "text/plain", "File missing")
                            return
                        }
                        val safeFile = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "document.pdf" }
                        val header = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: ").append(mimeType).append("\r\n")
                            append("Content-Length: ").append(file.length()).append("\r\n")
                            append("Content-Disposition: attachment; filename=\"").append(safeFile).append("\"\r\n")
                            append("Cache-Control: no-store\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(header.toByteArray(Charsets.US_ASCII))
                        if (method == "GET") {
                            FileInputStream(file).use { fis ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val n = fis.read(buf)
                                    if (n <= 0) break
                                    out.write(buf, 0, n)
                                }
                            }
                            val next = downloads.incrementAndGet()
                            onDownloadCountChanged(next)
                        }
                        out.flush()
                    }

                    else -> sendText(out, 404, "Not Found", "text/plain", "Invalid or expired link")
                }
            }
        }
    }

    private fun sendText(out: OutputStream, code: Int, reason: String, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bytes.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }

    private fun buildToken(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return buildString(12) {
            repeat(12) { append(alphabet[rnd.nextInt(alphabet.length)]) }
        }
    }

    companion object {
        fun findLocalLanIpv4(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            var fallback: String? = null
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        val name = nif.name.lowercase(Locale.ROOT)
                        if (name.contains("wlan") || name.contains("ap") || name.contains("eth")) {
                            return@runCatching ip
                        }
                        if (fallback == null) fallback = ip
                    }
                }
            }
            fallback
        }.getOrNull()
    }
}
