package com.auragallery.app.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

data class CastDevice(
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val locationUrl: String? = null
)

class CastDiscoveryManager(private val context: Context) {

    private val nsdManager: NsdManager? by lazy {
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }

    private var activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private var multicastLock: WifiManager.MulticastLock? = null

    fun startDiscovery(
        onDevicesUpdated: (List<CastDevice>) -> Unit,
        onStatusChanged: (String) -> Unit
    ) {
        stopDiscovery()
        val found = linkedMapOf<String, CastDevice>()

        runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiManager?.createMulticastLock("AuraGalleryCastLock")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        }

        val serviceTypes = listOf(
            "_googlecast._tcp." to "Chromecast / Google TV",
            "_airplay._tcp." to "AirPlay / Smart TV",
            "_dlna._tcp." to "DLNA / Smart TV",
            "_upnp._tcp." to "UPnP Media"
        )

        val manager = nsdManager
        if (manager == null) {
            onStatusChanged("Serviço de rede local indisponível.")
            return
        }

        onStatusChanged("Buscando Smart TVs na rede Wi-Fi...")

        serviceTypes.forEach { (type, label) ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    val friendly = prettifyServiceName(serviceInfo.serviceName, label)
                    val key = "${serviceInfo.serviceName}|$type"
                    found[key] = CastDevice(
                        name = friendly,
                        protocol = label,
                        host = serviceInfo.host?.hostAddress ?: "Rede local",
                        port = serviceInfo.port
                    )
                    onDevicesUpdated(found.values.toList())

                    runCatching {
                        manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val resolvedHost = resolved.host?.hostAddress ?: ""
                                val resolvedFriendly = prettifyServiceName(resolved.serviceName, label)
                                found[key] = CastDevice(
                                    name = resolvedFriendly,
                                    protocol = label,
                                    host = resolvedHost,
                                    port = resolved.port
                                )
                                onDevicesUpdated(found.values.toList())
                            }
                        })
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    val key = "${serviceInfo.serviceName}|$type"
                    found.remove(key)
                    onDevicesUpdated(found.values.toList())
                }

                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }

            activeListeners.add(listener)
            runCatching {
                manager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }
    }

    suspend fun probeSsdpDevices(current: List<CastDevice>): List<CastDevice> = withContext(Dispatchers.IO) {
        val merged = linkedMapOf<String, CastDevice>()
        current.forEach { merged["${it.host}:${it.name}"] = it }

        runCatching {
            val address = InetAddress.getByName("239.255.255.250")
            val message = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
                ).toByteArray()

            DatagramSocket().use { socket ->
                socket.soTimeout = 1800
                val packet = DatagramPacket(message, message.size, address, 1900)
                socket.send(packet)

                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + 1800L
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val resp = DatagramPacket(buf, buf.size)
                        socket.receive(resp)
                        val text = String(resp.data, 0, resp.length)
                        val host = resp.address?.hostAddress ?: continue
                        val location = text.lines()
                            .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()

                        val deviceXmlName = location?.let { fetchFriendlyNameFromXml(it) }
                        val serverFallback = text.lines()
                            .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()
                        val friendly = deviceXmlName ?: prettifyServerBanner(serverFallback, host)

                        val key = "$host:$friendly"
                        merged[key] = CastDevice(
                            name = friendly,
                            protocol = "DLNA / Smart TV",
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
        merged.values.toList()
    }

    private fun fetchFriendlyNameFromXml(locationUrl: String): String? {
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

    private fun prettifyServiceName(raw: String?, fallbackProtocol: String): String {
        val cleaned = raw
            ?.replace(Regex("\\032"), " ")
            ?.replace(Regex("-[0-9a-fA-F]{6,}.*$"), "")
            ?.replace(Regex("(_googlecast|_airplay|_dlna).*"), "")
            ?.trim()
            .orEmpty()
        return if (cleaned.isBlank() || cleaned.length > 48) fallbackProtocol else cleaned
    }

    private fun prettifyServerBanner(banner: String?, host: String): String {
        val lower = banner.orEmpty().lowercase()
        return when {
            "samsung" in lower || "tizen" in lower -> "Samsung Smart TV"
            "lg" in lower || "webos" in lower -> "LG webOS TV"
            "sony" in lower || "bravia" in lower -> "Sony Bravia TV"
            "roku" in lower -> "Roku TV"
            "philips" in lower -> "Philips Smart TV"
            "chromecast" in lower -> "Chromecast"
            else -> "Smart TV ($host)"
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager
        if (manager != null) {
            activeListeners.forEach { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
        }
        activeListeners.clear()
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }
}
