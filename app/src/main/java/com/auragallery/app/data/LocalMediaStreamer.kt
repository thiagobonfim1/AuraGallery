package com.auragallery.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.HttpURLConnection

class LocalMediaStreamer(private val context: Context) {

    @Volatile
    private var running = false
    private var serverSocket: ServerSocket? = null
    private var streamUrl: String? = null

    fun startForItem(item: MediaItem): String? {
        stop()
        val localIp = getLocalWifiIp() ?: return null
        val socket = ServerSocket(0)
        serverSocket = socket
        running = true

        val url = "http://$localIp:${socket.localPort}/media"
        streamUrl = url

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
            val input = sock.getInputStream().bufferedReader()
            val requestLine = input.readLine() ?: return
            var line: String? = input.readLine()
            while (!line.isNullOrBlank()) {
                line = input.readLine()
            }

            val isHead = requestLine.startsWith("HEAD", ignoreCase = true)
            val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() } ?: return

            val out = sock.getOutputStream()
            val headers = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: ${item.mimeType}\r\n")
                append("Content-Length: ${bytes.size}\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray())
            if (!isHead) {
                out.write(bytes)
            }
            out.flush()
        }
    }

    suspend fun sendToDlnaDevice(device: CastDevice, item: MediaItem): Result<String> = withContext(Dispatchers.IO) {
        val location = device.locationUrl
            ?: return@withContext Result.failure(IOException("Dispositivo sem endpoint DLNA/AVTransport."))

        val mediaUrl = startForItem(item)
            ?: return@withContext Result.failure(IOException("Não foi possível obter o IP Wi-Fi local."))

        val baseUrl = URL(location)
        val controlUrl = URL(baseUrl, "/upnp/control/AVTransport")

        val soapBody = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
      <InstanceID>0</InstanceID>
      <CurrentURI>$mediaUrl</CurrentURI>
      <CurrentURIMetaData></CurrentURIMetaData>
    </u:SetAVTransportURI>
  </s:Body>
</s:Envelope>"""

        runCatching {
            val conn = (controlUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "text/xml; charset=utf-8")
                setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI\"")
            }
            conn.outputStream.use { it.write(soapBody.toByteArray()) }
            val code = conn.responseCode
            conn.disconnect()
            if (code !in 200..299) {
                throw IOException("TV recusou o envio DLNA (HTTP $code).")
            }

            val playBody = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:Play xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
      <InstanceID>0</InstanceID>
      <Speed>1</Speed>
    </u:Play>
  </s:Body>
</s:Envelope>"""

            val playConn = (controlUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "text/xml; charset=utf-8")
                setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#Play\"")
            }
            playConn.outputStream.use { it.write(playBody.toByteArray()) }
            playConn.responseCode
            playConn.disconnect()

            "Enviado para ${device.name} via DLNA ($mediaUrl)"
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
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(':') == false) {
                        return addr.hostAddress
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
        streamUrl = null
    }
}
