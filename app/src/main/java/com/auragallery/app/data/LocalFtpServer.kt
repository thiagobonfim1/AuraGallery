package com.auragallery.app.data

import android.content.Context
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
 * Servidor FTP local leve para acesso direto por Smart TVs, VLC, Kodi ou gerenciadores de arquivos.
 * Expõe os itens da galeria (ou o item atual em destaque) via ftp://<ip>:<porta>/
 */
class LocalFtpServer(private val context: Context) {

    private val running = AtomicBoolean(false)
    private var controlSocket: ServerSocket? = null
    private var exposedItems: List<MediaItem> = emptyList()
    var serverUrl: String? = null
        private set
    var port: Int = 2121
        private set

    fun isRunning(): Boolean = running.get()

    fun start(items: List<MediaItem>, preferredPort: Int = 2121): String? {
        stop()
        val ip = getLocalWifiIp() ?: return null
        exposedItems = items

        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(ip, preferredPort))
        controlSocket = socket
        port = socket.localPort
        running.set(true)

        val url = "ftp://$ip:$port/"
        serverUrl = url

        Thread {
            while (running.get()) {
                try {
                    val client = socket.accept()
                    Thread { handleClient(client, ip) }.start()
                } catch (_: Exception) {
                    break
                }
            }
        }.start()

        return url
    }

    private fun handleClient(client: Socket, localIp: String) {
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

            while (running.get()) {
                val line = reader.readLine() ?: break
                val parts = line.trim().split(" ", limit = 2)
                val cmd = parts[0].uppercase()
                val arg = parts.getOrNull(1)?.trim().orEmpty()

                when (cmd) {
                    "USER" -> send("331 Anonymous login ok, send password")
                    "PASS" -> send("230 Login successful")
                    "SYST" -> send("215 UNIX Type: L8")
                    "FEAT" -> send("211 End")
                    "PWD", "XPWD" -> send("257 \"$currentDir\" is current directory")
                    "TYPE" -> send("200 Type set")
                    "CWD" -> {
                        currentDir = if (arg.isBlank() || arg == "/") "/" else "/${arg.trim('/')}"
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
                    "LIST", "NLST" -> {
                        val srv = passiveSocket
                        if (srv == null) {
                            send("425 Use PASV first")
                        } else {
                            send("150 Opening data connection")
                            runCatching {
                                srv.soTimeout = 5000
                                srv.accept().use { dataSock ->
                                    val dw = BufferedWriter(OutputStreamWriter(dataSock.getOutputStream()))
                                    exposedItems.take(200).forEach { item ->
                                        val safeName = sanitizeName(item)
                                        if (cmd == "NLST") {
                                            dw.write("$safeName\r\n")
                                        } else {
                                            val size = item.sizeBytes.coerceAtLeast(1L)
                                            dw.write("-rw-r--r-- 1 aura aura $size Dec 21 12:00 $safeName\r\n")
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
                        val target = exposedItems.firstOrNull { sanitizeName(it).equals(arg.trim('/'), ignoreCase = true) }
                        if (srv == null) {
                            send("425 Use PASV first")
                        } else if (target == null) {
                            runCatching { srv.close() }
                            passiveSocket = null
                            send("550 File not found")
                        } else {
                            send("150 Opening binary mode transfer")
                            runCatching {
                                srv.soTimeout = 8000
                                srv.accept().use { dataSock ->
                                    context.contentResolver.openInputStream(target.uri)?.use { input ->
                                        input.copyTo(dataSock.getOutputStream())
                                    }
                                    dataSock.getOutputStream().flush()
                                }
                                send("226 Transfer complete")
                            }.onFailure {
                                send("426 Transfer aborted")
                            }
                            runCatching { srv.close() }
                            passiveSocket = null
                        }
                    }
                    "SIZE" -> {
                        val target = exposedItems.firstOrNull { sanitizeName(it).equals(arg.trim('/'), ignoreCase = true) }
                        if (target != null) send("213 ${target.sizeBytes.coerceAtLeast(1L)}")
                        else send("550 File not found")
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
                    if (!addr.isLoopbackAddress && !ip.contains(':') && !ip.startsWith("127.")) {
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
        controlSocket = null
        serverUrl = null
    }
}
