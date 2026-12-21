package com.auragallery.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL

class LocalMediaStreamer(private val context: Context) {

    @Volatile
    private var running = false
    private var serverSocket: ServerSocket? = null
    private var currentStreamUrl: String? = null

    fun getCurrentStreamUrl(): String? = currentStreamUrl

    fun startForItem(item: MediaItem): String? {
        stop()
        val localIp = getLocalWifiIp() ?: return null
        val socket = ServerSocket(0)
        serverSocket = socket
        running = true

        val ext = when {
            item.mimeType.contains("mp4", true) -> "mp4"
            item.mimeType.contains("webm", true) -> "webm"
            item.mimeType.contains("png", true) -> "png"
            item.mimeType.contains("webp", true) -> "webp"
            else -> "jpg"
        }
        val url = "http://$localIp:${socket.localPort}/media.$ext"
        currentStreamUrl = url

        Thread {
            while (running) {
                try {
                    val client: Socket = socket.accept()
                    Thread { handleClient(client, item) }.start()
                } catch (_: IOException) {
                    break
                }
            }
        }.start()

        return url
    }

    private fun handleClient(client: Socket, item: MediaItem) {
        client.use { sock ->
            val reader = sock.getInputStream().bufferedReader()
            val requestLine = reader.readLine() ?: return
            var rangeHeader: String? = null
            var line: String? = reader.readLine()
            while (!line.isNullOrBlank()) {
                if (line.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line.substringAfter(":").trim()
                }
                line = reader.readLine()
            }

            val isHead = requestLine.startsWith("HEAD", ignoreCase = true)
            val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() } ?: return
            val totalSize = bytes.size
            val out = sock.getOutputStream()

            val rangeMatch = rangeHeader?.let {
                Regex("bytes=(\\d+)-(\\d*)").find(it)
            }

            if (rangeMatch != null) {
                val start = rangeMatch.groupValues[1].toIntOrNull()?.coerceIn(0, (totalSize - 1).coerceAtLeast(0)) ?: 0
                val endRaw = rangeMatch.groupValues[2].toIntOrNull()
                val end = (endRaw ?: (totalSize - 1)).coerceIn(start, (totalSize - 1).coerceAtLeast(0))
                val chunkLen = (end - start + 1).coerceAtLeast(0)

                val headers = buildString {
                    append("HTTP/1.1 206 Partial Content\r\n")
                    append("Content-Type: ${item.mimeType}\r\n")
                    append("Content-Range: bytes $start-$end/$totalSize\r\n")
                    append("Content-Length: $chunkLen\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headers.toByteArray())
                if (!isHead && chunkLen > 0) {
                    out.write(bytes, start, chunkLen)
                }
            } else {
                val headers = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: ${item.mimeType}\r\n")
                    append("Content-Length: $totalSize\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headers.toByteArray())
                if (!isHead) {
                    out.write(bytes)
                }
            }
            out.flush()
        }
    }

    suspend fun sendToDlnaDevice(device: CastDevice, item: MediaItem): Result<String> = withContext(Dispatchers.IO) {
        val location = device.locationUrl
        val mediaUrl = startForItem(item)
            ?: return@withContext Result.failure(
                IOException("Não foi possível obter o IP Wi-Fi local. Verifique se o Wi-Fi está conectado.")
            )

        val controlUrls = buildControlCandidates(location, device.host)
        if (controlUrls.isEmpty()) {
            return@withContext Result.failure(
                IOException("Dispositivo '${device.name}' não expôs endpoint DLNA/AVTransport. Use o link HTTP local ou o espelhamento da tela.")
            )
        }

        var lastError = "A TV não respondeu ao comando DLNA."
        for (controlUrl in controlUrls) {
            val result = tryAvTransport(controlUrl, mediaUrl, item.mimeType)
            if (result.isSuccess) {
                return@withContext Result.success("Enviado para ${device.name} via DLNA ($mediaUrl)")
            } else {
                lastError = result.exceptionOrNull()?.message ?: lastError
            }
        }

        Result.failure(
            IOException("Falha ao enviar para ${device.name}: $lastError. Link local disponível: $mediaUrl")
        )
    }

    private fun buildControlCandidates(location: String?, host: String): List<URL> {
        val urls = mutableListOf<URL>()
        if (!location.isNullOrBlank()) {
            runCatching {
                val base = URL(location)
                val conn = (base.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 1500
                    readTimeout = 1500
                }
                val xml = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val serviceBlocks = Regex("<service>(.*?)</service>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .findAll(xml)
                for (block in serviceBlocks) {
                    val text = block.groupValues[1]
                    if (text.contains("AVTransport", ignoreCase = true)) {
                        val ctrl = Regex("<controlURL>(.*?)</controlURL>", RegexOption.IGNORE_CASE)
                            .find(text)?.groupValues?.getOrNull(1)?.trim()
                        if (!ctrl.isNullOrBlank()) {
                            urls.add(URL(base, ctrl))
                        }
                    }
                }
            }
        }
        val fallbackHosts = buildList {
            if (!location.isNullOrBlank()) runCatching { add(URL(location).let { "${it.protocol}://${it.host}:${if (it.port > 0) it.port else 80}" }) }
            if (host.isNotBlank() && host != "Rede local") {
                add("http://$host:9197")
                add("http://$host:1823")
                add("http://$host:1824")
                add("http://$host:1525")
                add("http://$host:1998")
                add("http://$host:7676")
                add("http://$host:1400")
                add("http://$host:52235")
            }
        }.distinct()

        val paths = listOf(
            "/upnp/control/AVTransport1",
            "/upnp/control/AVTransport",
            "/AVTransport/ctrl",
            "/dmr/control/AVTransport"
        )
        for (baseStr in fallbackHosts) {
            for (path in paths) {
                runCatching { urls.add(URL(baseStr.trimEnd('/') + path)) }
            }
        }
        return urls.distinctBy { it.toString() }
    }

    private fun tryAvTransport(controlUrl: URL, mediaUrl: String, mimeType: String): Result<Unit> {
        val isVideo = mimeType.startsWith("video", true)
        val protoInfo = if (isVideo) "http-get:*:video/mp4:*" else "http-get:*:image/jpeg:*"
        val upnpClass = if (isVideo) "object.item.videoItem" else "object.item.imageItem"
        val metaData = "&lt;DIDL-Lite xmlns=&quot;urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/&quot; xmlns:dc=&quot;http://purl.org/dc/elements/1.1/&quot; xmlns:upnp=&quot;urn:schemas-upnp-org:metadata-1-0/upnp/&quot;&gt;&lt;item id=&quot;0&quot; parentID=&quot;-1&quot; restricted=&quot;1&quot;&gt;&lt;dc:title&gt;AuraGallery&lt;/dc:title&gt;&lt;upnp:class&gt;$upnpClass&lt;/upnp:class&gt;&lt;res protocolInfo=&quot;$protoInfo&quot;&gt;$mediaUrl&lt;/res&gt;&lt;/item&gt;&lt;/DIDL-Lite&gt;"

        val setUriBody = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
            "<s:Body><u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">" +
            "<InstanceID>0</InstanceID><CurrentURI>$mediaUrl</CurrentURI><CurrentURIMetaData>$metaData</CurrentURIMetaData>" +
            "</u:SetAVTransportURI></s:Body></s:Envelope>"

        return runCatching {
            val conn = (controlUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2200
                readTimeout = 2200
                doOutput = true
                setRequestProperty("Content-Type", "text/xml; charset=utf-8")
                setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI\"")
            }
            conn.outputStream.use { it.write(setUriBody.toByteArray()) }
            val code = conn.responseCode
            conn.disconnect()
            if (code !in 200..299) {
                throw IOException("HTTP $code em ${controlUrl.path}")
            }

            val playBody = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
                "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
                "<s:Body><u:Play xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">" +
                "<InstanceID>0</InstanceID><Speed>1</Speed>" +
                "</u:Play></s:Body></s:Envelope>"

            val playConn = (controlUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2200
                readTimeout = 2200
                doOutput = true
                setRequestProperty("Content-Type", "text/xml; charset=utf-8")
                setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#Play\"")
            }
            playConn.outputStream.use { it.write(playBody.toByteArray()) }
            playConn.responseCode
            playConn.disconnect()
        }
    }

    private fun getLocalWifiIp(): String? {
        return runCatching {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr: InetAddress = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(":") == false) {
                        val ip = addr.hostAddress ?: continue
                        if (!ip.startsWith("127.")) return ip
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        currentStreamUrl = null
    }
}
