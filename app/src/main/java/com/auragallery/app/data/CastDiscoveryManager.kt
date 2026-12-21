package com.auragallery.app.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class CastDevice(
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int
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
            "_airplay._tcp." to "AirPlay / TV",
            "_dlna._tcp." to "DLNA / Smart TV",
            "_upnp._tcp." to "UPnP Media"
        )

        val manager = nsdManager
        if (manager == null) {
            onStatusChanged("Serviço de rede local indisponível.")
            return
        }

        onStatusChanged("Buscando Smart TVs e dispositivos na rede Wi-Fi...")

        serviceTypes.forEach { (type, label) ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    val serviceName = serviceInfo.serviceName ?: "Dispositivo"
                    val key = "$serviceName|$type"
                    found[key] = CastDevice(
                        name = serviceName,
                        protocol = label,
                        host = serviceInfo.host?.hostAddress ?: "Resolvendo...",
                        port = serviceInfo.port
                    )
                    onDevicesUpdated(found.values.toList())

                    runCatching {
                        manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val resolvedHost = resolved.host?.hostAddress ?: ""
                                found[key] = CastDevice(
                                    name = resolved.serviceName ?: serviceName,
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
        current.forEach { merged["${it.host}:${it.port}:${it.name}"] = it }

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
                        val serverLine = text.lines()
                            .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()
                            ?.take(36)
                            ?: "DLNA Media Renderer"
                        val key = "$host:1900:$serverLine"
                        merged[key] = CastDevice(
                            name = serverLine,
                            protocol = "DLNA / SSDP",
                            host = host,
                            port = resp.port
                        )
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                }
            }
        }
        merged.values.toList()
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
