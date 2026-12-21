package com.auragallery.app.data

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Servidor FTP (RFC-959 + PASV/EPSV/MLSD/TYPE/SIZE/RETR) com gateway HTTP integrado
 * para que qualquer navegador (PC, celular ou Smart TV) navegue e reproduza fotos/vídeos.
 */
class LocalFtpServer(private val context: Context) {

    private val running = AtomicBoolean(false)
    private var controlSocket: ServerSocket? = null
    private var httpGatewaySocket: ServerSocket? = null
    private var exposedItems: List<MediaItem> = emptyList()

    var serverUrl: String? = null
        private set
    var browserUrl: String? = null
        private set
    var port: Int = 2121
        private set
    var httpPort: Int = 8121
        private set

    fun isRunning(): Boolean = running.get()

    fun start(items: List<MediaItem>, preferredPort: Int = 2121): Pair<String, String>? {
        stop()
        val ip = getLocalWifiIp() ?: return null
        exposedItems = items

        val ftpSock = ServerSocket()
        ftpSock.reuseAddress = true
        ftpSock.bind(InetSocketAddress(ip, preferredPort))
        controlSocket = ftpSock
        port = ftpSock.localPort

        val httpSock = ServerSocket()
        httpSock.reuseAddress = true
        httpSock.bind(InetSocketAddress(ip, 0))
        httpGatewaySocket = httpSock
        httpPort = httpSock.localPort

        running.set(true)

        val ftpUrl = "ftp://$ip:$port/"
        val webUrl = "http://$ip:$httpPort/"
        serverUrl = ftpUrl
        browserUrl = webUrl

        Thread {
            while (running.get()) {
                try {
                    val client = ftpSock.accept()
                    Thread { handleFtpClient(client, ip) }.start()
                } catch (_: Exception) {
                    break
                }
            }
        }.start()

        Thread {
            while (running.get()) {
                try {
                    val client = httpSock.accept()
                    Thread { handleHttpBrowserClient(client, webUrl, ftpUrl) }.start()
                } catch (_: Exception) {
                    break
                }
            }
        }.start()

        return ftpUrl to webUrl
    }

    private fun handleFtpClient(client: Socket, localIp: String) {
        client.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))

            fun send(msg: String) {
                writer.write("$msg\r\n")
                writer.flush()
            }

            send("220 AuraGallery FTP Server Ready")

            var passiveSocket: ServerSocket? = null
            var currentDir = "/"
            var restOffset = 0L

            while (running.get()) {
                val line = reader.readLine() ?: break
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val parts = trimmed.split(" ", limit = 2)
                val cmd = parts[0].uppercase()
                val arg = parts.getOrNull(1)?.trim().orEmpty()

                when (cmd) {
                    "USER" -> send("331 Anonymous login ok, send password")
                    "PASS", "ACCT", "REIN" -> send("230 Login successful")
                    "SYST" -> send("215 UNIX Type: L8")
                    "FEAT" -> {
                        send("211-Features:")
                        send(" PASV")
                        send(" EPSV")
                        send(" SIZE")
                        send(" REST STREAM")
                        send(" UTF8")
                        send("211 End")
                    }
                    "OPTS" -> send("200 UTF8 ON")
                    "PWD", "XPWD" -> send("257 \"$currentDir\" is current directory")
                    "TYPE", "MODE", "STRU", "ALLO", "NOOP" -> send("200 Command okay")
                    "REST" -> {
                        restOffset = arg.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        send("350 Restarting at $restOffset")
                    }
                    "CWD", "XCWD", "CDUP" -> {
                        currentDir = if (cmd == "CDUP" || arg.isBlank() || arg == "/" || arg == "..") "/"
                        else "/${arg.trim('/')}"
                        send("250 Directory changed to $currentDir")
                    }
                    "PASV" -> {
                        runCatching { passiveSocket?.close() }
                        val dataSrv = ServerSocket(0)
                        passiveSocket = dataSrv
                        val p = dataSrv.localPort
                        val p1 = p / 256
                        val p2 = p % 256
                        val ipComma = localIp.replace('.', ',')
                        send("227 Entering Passive Mode ($ipComma,$p1,$p2)")
                    }
                    "EPSV" -> {
                        runCatching { passiveSocket?.close() }
                        val dataSrv = ServerSocket(0)
                        passiveSocket = dataSrv
                        send("229 Entering Extended Passive Mode (|||${dataSrv.localPort}|)")
                    }
                    "LIST", "NLST", "MLSD" -> {
                        val srv = passiveSocket
                        if (srv == null) {
                            send("425 Use PASV or EPSV first")
                        } else {
                            send("150 Opening data connection")
                            runCatching {
                                srv.soTimeout = 6000
                                srv.accept().use { dataSock ->
                                    val dw = BufferedWriter(OutputStreamWriter(dataSock.getOutputStream()))
                                    exposedItems.take(300).forEach { item ->
                                        val name = sanitizeName(item)
                                        val size = item.sizeBytes.coerceAtLeast(1L)
                                        when (cmd) {
                                            "NLST" -> dw.write("$name\r\n")
                                            "MLSD" -> dw.write("type=file;size=$size; $name\r\n")
                                            else -> dw.write("-rw-r--r-- 1 aura aura $size Dec 21 12:00 $name\r\n")
                                        }
                                    }
                                    dw.flush()
                                }
                            }
                            runCatching { srv.close() }
                            passiveSocket = null
                            send("226 Transfer complete")
                        }
                    }
                    "RETR" -> {
                        val srv = passiveSocket
                        val cleanArg = arg.trim('/').substringAfterLast('/')
                        val target = exposedItems.firstOrNull { sanitizeName(it).equals(cleanArg, ignoreCase = true) }
                        if (srv == null) {
                            send("425 Use PASV or EPSV first")
                        } else if (target == null) {
                            runCatching { srv.close() }
                            passiveSocket = null
                            send("550 File not found")
                        } else {
                            send("150 Opening binary mode transfer")
                            runCatching {
                                srv.soTimeout = 10000
                                srv.accept().use { dataSock ->
                                    context.contentResolver.openInputStream(target.uri)?.use { raw ->
                                        val bis = BufferedInputStream(raw)
                                        if (restOffset > 0L) bis.skip(restOffset)
                                        val bos = BufferedOutputStream(dataSock.getOutputStream())
                                        bis.copyTo(bos)
                                        bos.flush()
                                    }
                                }
                                restOffset = 0L
                                send("226 Transfer complete")
                            }.onFailure {
                                restOffset = 0L
                                send("426 Transfer aborted")
                            }
                            runCatching { srv.close() }
                            passiveSocket = null
                        }
                    }
                    "SIZE" -> {
                        val cleanArg = arg.trim('/').substringAfterLast('/')
                        val target = exposedItems.firstOrNull { sanitizeName(it).equals(cleanArg, ignoreCase = true) }
                        if (target != null) send("213 ${target.sizeBytes.coerceAtLeast(1L)}")
                        else send("550 File not found")
                    }
                    "ABOR" -> {
                        runCatching { passiveSocket?.close() }
                        passiveSocket = null
                        send("226 Aborted")
                    }
                    "QUIT" -> {
                        send("221 Goodbye")
                        break
                    }
                    else -> send("502 Command not implemented")
                }
            }
            runCatching { passiveSocket?.close() }
        }
    }

    private fun handleHttpBrowserClient(client: Socket, webUrl: String, ftpUrl: String) {
        client.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val reqLine = reader.readLine() ?: return
            var rangeHeader: String? = null
            var line: String? = reader.readLine()
            while (!line.isNullOrBlank()) {
                if (line.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line.substringAfter(":").trim()
                }
                line = reader.readLine()
            }

            val path = reqLine.split(" ").getOrNull(1)?.substringBefore("?") ?: "/"
            val out = BufferedOutputStream(sock.getOutputStream())

            if (path.startsWith("/media/")) {
                val idStr = path.removePrefix("/media/").substringBefore("/")
                val item = exposedItems.firstOrNull { it.id.toString() == idStr }
                if (item == null) {
                    val body = "Arquivo não encontrado".toByteArray()
                    out.write(("HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray())
                    out.write(body)
                    out.flush()
                    return
                }
                val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() } ?: ByteArray(0)
                val total = bytes.size
                val match = rangeHeader?.let { Regex("bytes=(\\d+)-(\\d*)").find(it) }
                if (match != null && total > 0) {
                    val start = match.groupValues[1].toIntOrNull()?.coerceIn(0, total - 1) ?: 0
                    val end = (match.groupValues[2].toIntOrNull() ?: (total - 1)).coerceIn(start, total - 1)
                    val len = end - start + 1
                    val headers = "HTTP/1.1 206 Partial Content\r\nContent-Type: ${item.mimeType}\r\nContent-Range: bytes $start-$end/$total\r\nContent-Length: $len\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n"
                    out.write(headers.toByteArray())
                    out.write(bytes, start, len)
                } else {
                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: ${item.mimeType}\r\nContent-Length: $total\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n"
                    out.write(headers.toByteArray())
                    out.write(bytes)
                }
                out.flush()
                return
            }

            val html = buildString {
                append("<!doctype html><html lang=\"pt-BR\"><head><meta charset=\"utf-8\"><meta name=\"viewport\"><title>AuraGallery</title>")
                append("<style>body{font-family:sans-serif;background:#111;color:#eee;margin:16px}a{color:#7dd3fc}li{margin:10px 0;padding:8px;background:#1e1e1e;border-radius:8px;list-style:none}</style></head><body>")
                append("<h2>AuraGallery — Navegador &amp; FTP</h2>")
                append("<p>FTP direto (VLC / Kodi / clientes): <b>$ftpUrl</b> (anônimo)</p>")
                append("<p>Link HTTP (qualquer navegador / Smart TV): <b>$webUrl</b></p><ul>")
                exposedItems.take(200).forEach { item ->
                    val safeTitle = item.displayName.replace("<", "&lt;").replace(">", "&gt;")
                    val mediaHref = "/media/${item.id}/${sanitizeName(item)}"
                    append("<li><a href=\"$mediaHref\" target=\"_blank\">$safeTitle</a>")
                    if (item.isVideo) {
                        append("<div><video src=\"$mediaHref\" controls preload=\"metadata\" style=\"max-width:100%;margin-top:8px\"></video></div>")
                    } else {
                        append("<div><img src=\"$mediaHref\" loading=\"lazy\" style=\"max-width:320px;margin-top:8px;border-radius:6px\"/></div>")
                    }
                    append("</li>")
                }
                append("</ul></body></html>")
            }.toByteArray(Charsets.UTF_8)

            val headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n"
            out.write(headers.toByteArray())
            out.write(html)
            out.flush()
        }
    }

    private fun sanitizeName(item: MediaItem): String {
        val base = item.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (base.isBlank()) "media_${item.id}" else base
    }

    private fun getLocalWifiIp(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr: InetAddress = addrs.nextElement()
                    val ip = addr.hostAddress ?: continue
                    if (!addr.isLoopbackAddress && !ip.contains(":") && !ip.startsWith("127.")) {
                        return ip
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun stop() {
        running.set(false)
        runCatching { controlSocket?.close() }
        runCatching { httpGatewaySocket?.close() }
        controlSocket = null
        httpGatewaySocket = null
        serverUrl = null
        browserUrl = null
    }
}
