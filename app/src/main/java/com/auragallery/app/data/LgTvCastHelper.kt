package com.auragallery.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Helper dedicado para descoberta e envio de mídia para Smart TVs LG (webOS / DLNA / DIAL).
 *
 * Modos suportados sem SDK proprietário:
 * 1. Descoberta SSDP direcionada a `urn:lge-com:service:webos-second-screen:1` e `MediaRenderer:1`.
 * 2. Envio direto via DLNA/AVTransport testando portas comuns usadas por TVs LG webOS (ex.: 1823, 1824, 1525, 1998, 9197).
 * 3. Abertura do link HTTP local no navegador da TV via DIAL (quando disponível na porta 8008/8009/36866).
 */
object LgTvCastHelper {

    suspend fun discoverLgTvs(): List<CastDevice> = withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, CastDevice>()
        val targets = listOf(
            "urn:lge-com:service:webos-second-screen:1",
            "urn:dial-multiscreen-org:service:dial:1",
            "urn:schemas-upnp-org:device:MediaRenderer:1"
        )

        runCatching {
            val address = InetAddress.getByName("239.255.255.250")
            DatagramSocket().use { socket ->
                socket.soTimeout = 1600
                for (st in targets) {
                    val message = (
                        "M-SEARCH * HTTP/1.1\r\n" +
                            "HOST: 239.255.255.250:1900\r\n" +
                            "MAN: \"ssdp:discover\"\r\n" +
                            "MX: 2\r\n" +
                            "ST: $st\r\n\r\n"
                        ).toByteArray()
                    socket.send(DatagramPacket(message, message.size, address, 1900))
                }

                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + 2000L
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val resp = DatagramPacket(buf, buf.size)
                        socket.receive(resp)
                        val text = String(resp.data, 0, resp.length)
                        val host = resp.address?.hostAddress ?: continue
                        val isLg = text.contains("lg", ignoreCase = true) ||
                            text.contains("webos", ignoreCase = true) ||
                            text.contains("lge-com", ignoreCase = true) ||
                            text.contains("netcast", ignoreCase = true)
                        if (!isLg) continue

                        val location = text.lines()
                            .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()

                        val xmlName = location?.let { fetchFriendlyName(it) }
                        val name = xmlName ?: "LG Smart TV ($host)"
                        found[host] = CastDevice(
                            name = name,
                            protocol = "LG webOS / DLNA",
                            host = host,
                            port = resp.port,
                            locationUrl = location
                        )
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                }
            }
        }
        found.values.toList()
    }

    suspend fun sendMediaToLgTv(
        streamer: LocalMediaStreamer,
        device: CastDevice,
        item: MediaItem
    ): Result<String> = withContext(Dispatchers.IO) {
        val mediaUrl = streamer.startForItem(item)
            ?: return@withContext Result.failure(
                IOException("Não foi possível iniciar o servidor local no Wi-Fi. Verifique sua conexão.")
            )

        // 1. Tenta DLNA/AVTransport (incluindo portas usadas pela LG)
        val dlnaRes = streamer.sendToDlnaDevice(device, item)
        if (dlnaRes.isSuccess) {
            return@withContext dlnaRes
        }

        // 2. Fallback: tenta DIAL (abertura do navegador/app de mídia se exposto na rede)
        val dialRes = tryDialBrowserLaunch(device.host, mediaUrl)
        if (dialRes.isSuccess) {
            return@withContext Result.success("Enviado para ${device.name} via DIAL ($mediaUrl)")
        }

        val detail = dlnaRes.exceptionOrNull()?.message ?: "A TV LG recusou o comando direto."
        Result.failure(
            IOException(
                "Não foi possível iniciar automaticamente em ${device.name}. " +
                    "Verifique se 'LG Connect Apps' ou 'DLNA' está ativo na TV. " +
                    "Detalhe: $detail. Link local pronto: $mediaUrl"
            )
        )
    }

    private fun tryDialBrowserLaunch(host: String, mediaUrl: String): Result<Unit> {
        val ports = listOf(36866, 8008, 8009)
        for (port in ports) {
            val res = runCatching {
                val url = URL("http://$host:$port/apps/Browser")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 1500
                    readTimeout = 1500
                    doOutput = true
                    setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                }
                conn.outputStream.use { it.write(mediaUrl.toByteArray()) }
                val code = conn.responseCode
                conn.disconnect()
                if (code !in 200..299) throw IOException("DIAL HTTP $code")
            }
            if (res.isSuccess) return res
        }
        return Result.failure(IOException("DIAL indisponível nesta TV LG."))
    }

    private fun fetchFriendlyName(locationUrl: String): String? {
        return runCatching {
            val conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1200
                readTimeout = 1200
            }
            val xml = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val match = Regex("<friendlyName>(.*?)</friendlyName>", RegexOption.IGNORE_CASE).find(xml)
            match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
