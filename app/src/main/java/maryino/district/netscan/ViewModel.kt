package maryino.district.netscan

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.asStateFlow
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.collections.forEachIndexed
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import maryino.district.netscan.models.DeviceType
import maryino.district.netscan.models.DiscoverySource
import maryino.district.netscan.models.NetworkDevice
import maryino.district.netscan.models.OpenPort
import maryino.district.netscan.models.ScanPhase
import maryino.district.netscan.models.ScanProgress
import maryino.district.netscan.models.ScanState
import maryino.district.netscan.models.SsdpDeviceInfo
import java.net.*

class NetworkScannerViewModel : ViewModel() {

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private var scanJob: Job? = null

    // Заполняются параллельно со sweep-ом
    private val mdnsMap = mutableMapOf<String, MutableList<String>>()
    private val ssdpMap = mutableMapOf<String, SsdpDeviceInfo>()

    fun startScan(context: Context) {
        if (_scanState.value is ScanState.Scanning) return
        mdnsMap.clear(); ssdpMap.clear()
        scanJob = viewModelScope.launch(Dispatchers.IO) { runScan(context) }
    }

    fun cancelScan() {
        scanJob?.cancel()
        _scanState.value = ScanState.Idle
    }

    // ── PIPELINE ─────────────────────────────────────────────

    private suspend fun runScan(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val t0 = System.currentTimeMillis()

            val subnet = getSubnet(context) ?: run {
                _scanState.value = ScanState.Error(
                    "Не удалось определить подсеть.\nПроверьте Wi-Fi и разрешение Location."
                )
                return@launch
            }

            val hosts = (1..254).map { "$subnet.$it" }
            val total = hosts.size

            // Запускаем mDNS и SSDP сразу, не ждём — они работают параллельно со сканом
            val mdnsJob = launch { runMdnsDiscovery(context) }
            val ssdpJob = launch { runSsdpDiscovery() }

            // ── Фаза 1: Ping sweep ─────────────────────────────
            _scanState.value = ScanState.Scanning(ScanProgress(0, total, ScanPhase.PING))
            val aliveHosts = mutableListOf<Pair<String, Long>>()

            hosts.chunked(PING_PARALLELISM).forEachIndexed { idx, chunk ->
                if (!isActive) return@launch
                val results = chunk.map { ip ->
                    async {
                        val t = System.currentTimeMillis()
                        val alive = pingHost(ip)
                        Triple(ip, alive, System.currentTimeMillis() - t)
                    }
                }.awaitAll()
                results.filter { it.second }.forEach { aliveHosts.add(it.first to it.third) }
                _scanState.value = ScanState.Scanning(
                    ScanProgress(
                        ((idx + 1) * PING_PARALLELISM).coerceAtMost(total),
                        total, ScanPhase.PING, chunk.last()
                    )
                )
            }
            if (!isActive) return@launch

            // ── Фаза 2: ждём mDNS ──────────────────────────────
            _scanState.value =
                ScanState.Scanning(ScanProgress(aliveHosts.size, total, ScanPhase.MDNS))
            withTimeoutOrNull(MDNS_WAIT_MS) { mdnsJob.join() }
            mdnsJob.cancel()

            // ── Фаза 3: ждём SSDP ──────────────────────────────
            _scanState.value =
                ScanState.Scanning(ScanProgress(aliveHosts.size, total, ScanPhase.SSDP))
            withTimeoutOrNull(1500L) { ssdpJob.join() }
            ssdpJob.cancel()

            // Добавляем хосты из discovery, которых не нашёл ping
            val extraHosts = (mdnsMap.keys + ssdpMap.keys)
                .filter { ip -> aliveHosts.none { it.first == ip } }
                .map { it to 0L }
            val allHosts = (aliveHosts + extraHosts).distinctBy { it.first }

            // ── Фаза 4: детальный анализ ───────────────────────
            val devices = mutableListOf<NetworkDevice>()
            allHosts.chunked(PORT_PARALLELISM).forEachIndexed { idx, chunk ->
                if (!isActive) return@launch
                _scanState.value = ScanState.Scanning(
                    ScanProgress(
                        idx * PORT_PARALLELISM, allHosts.size,
                        ScanPhase.DETAIL, chunk.first().first
                    )
                )
                devices.addAll(chunk.map { (ip, rtt) -> async { analyzeHost(ip, rtt) } }.awaitAll())
            }

            val cameras = devices.filter { it.isCamera }.sortedBy { it.ip }
            val others = devices.filter { !it.isCamera }.sortedBy { it.ip }
            _scanState.value = ScanState.Done(cameras, others, System.currentTimeMillis() - t0)
        }
    }

    // ════════════════════════════════════════════════════════
    //  mDNS / Bonjour  (NsdManager)
    // ════════════════════════════════════════════════════════

    private suspend fun runMdnsDiscovery(context: Context) = coroutineScope {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return@coroutineScope
        MDNS_TO_TYPE.keys.map { serviceType ->
            launch { discoverMdnsType(nsd, serviceType) }
        }.joinAll()
    }

    private suspend fun discoverMdnsType(nsd: NsdManager, serviceType: String) {
        val found = mutableListOf<NsdServiceInfo>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String)  {}
            override fun onDiscoveryStopped(t: String)  {}
            override fun onServiceFound(i: NsdServiceInfo) { found.add(i) }
            override fun onServiceLost(i: NsdServiceInfo)  {}
            override fun onStartDiscoveryFailed(t: String, c: Int) {}
            override fun onStopDiscoveryFailed(t: String, c: Int)  {}
        }
        try {
            nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            delay(2000)
            nsd.stopServiceDiscovery(listener)
        } catch (e: Exception) { return }

        found.forEach { info ->
            resolveNsdService(nsd, info, serviceType)
        }
    }

    private suspend fun resolveNsdService(
        nsd: NsdManager, info: NsdServiceInfo, serviceType: String
    ) = suspendCancellableCoroutine<Unit> { cont ->
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, code: Int) {
                    cont.resume(Unit) {}
                }
                override fun onServiceResolved(si: NsdServiceInfo) {
                    val ip = si.host?.hostAddress
                    if (ip != null) {
                        synchronized(mdnsMap) {
                            mdnsMap.getOrPut(ip) { mutableListOf() }.add(serviceType)
                        }
                    }
                    cont.resume(Unit) {}
                }
            })
        } catch (e: Exception) { cont.resume(Unit) {} }
    }

    // ════════════════════════════════════════════════════════
    //  SSDP / UPnP  (UDP multicast 239.255.255.250:1900)
    // ════════════════════════════════════════════════════════

    private suspend fun runSsdpDiscovery() = withContext(Dispatchers.IO) {
        val ADDR = "239.255.255.250"
        val PORT = 1900
        val msearch = "M-SEARCH * HTTP/1.1\r\nHOST: $ADDR:$PORT\r\n" +
                "MAN: \"ssdp:discover\"\r\nMX: 3\r\nST: ssdp:all\r\n\r\n"

        try {
            val socket = MulticastSocket(PORT).apply {
                soTimeout = SSDP_TIMEOUT
                joinGroup(InetAddress.getByName(ADDR))
            }
            val data = msearch.toByteArray()
            socket.send(DatagramPacket(data, data.size, InetAddress.getByName(ADDR), PORT))

            val buf = ByteArray(4096)
            val deadline = System.currentTimeMillis() + SSDP_TIMEOUT
            while (System.currentTimeMillis() < deadline && isActive) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    socket.receive(pkt)
                    val ip = pkt.address.hostAddress ?: continue
                    parseSsdpResponse(ip, String(pkt.data, 0, pkt.length))
                } catch (e: SocketTimeoutException) { break }
            }
            socket.close()
        } catch (_: Exception) {}
    }

    private fun parseSsdpResponse(ip: String, response: String) {
        val headers = response.lines()
            .filter { ':' in it }
            .associate { line ->
                val i = line.indexOf(':')
                line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
            }
        val location = headers["location"]
        val info = location?.let { fetchSsdpXml(it) }
            ?: SsdpDeviceInfo(
                friendlyName = null,
                manufacturer = headers["server"],
                modelName = null,
                deviceType = (headers["st"] ?: headers["nt"] ?: "")
                    .substringAfterLast(":").substringBefore(":"),
                udn = headers["usn"],
                location = location
            )
        synchronized(ssdpMap) { ssdpMap[ip] = info }
    }

    private fun fetchSsdpXml(location: String): SsdpDeviceInfo? = try {
        val conn = (URL(location).openConnection() as HttpURLConnection).apply {
            connectTimeout = 1500; readTimeout = 1500
        }
        val xml = conn.inputStream.bufferedReader().readText()
        conn.disconnect()
        fun tag(n: String) = Regex("<$n[^>]*>([^<]+)</$n>", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.get(1)?.trim()
        SsdpDeviceInfo(
            friendlyName = tag("friendlyName"),
            manufacturer = tag("manufacturer"),
            modelName = tag("modelName"),
            deviceType = tag("deviceType")?.substringAfterLast(":")?.substringBefore(":"),
            udn = tag("UDN"),
            location = location
        )
    } catch (_: Exception) { null }

    // ════════════════════════════════════════════════════════
    //  NetBIOS Name Service  (UDP 137)
    // ════════════════════════════════════════════════════════

    // NODE STATUS REQUEST — кодировка имени "*" (wildcard)
    private val NB_QUERY = byteArrayOf(
        0x82.toByte(), 0x28.toByte(), 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x20,
        0x43, 0x4b, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
        0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
        0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
        0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
        0x00, 0x00, 0x21, 0x00, 0x01
    )

    private fun queryNetbiosName(ip: String): String? {
        return try {
            val sock = DatagramSocket().apply { soTimeout = NB_TIMEOUT }
            sock.send(DatagramPacket(NB_QUERY, NB_QUERY.size, InetAddress.getByName(ip), 137))
            val buf = ByteArray(1024)
            val recv = DatagramPacket(buf, buf.size)
            sock.receive(recv)
            sock.close()
            // offset 56 = num_names, offset 57+ = name records (18 bytes each)
            val data = recv.data
            if (recv.length < 57) return null
            val numNames = data[56].toInt() and 0xFF
            if (numNames == 0) return null
            // Первые 15 байт = имя (с пробелами), 16-й байт = тип
            val name = String(data.sliceArray(57..71)).trimEnd().trim()
            name.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    // ════════════════════════════════════════════════════════
    //  TTL probe  (ping via Runtime.exec)
    // ════════════════════════════════════════════════════════

    private fun probeTtl(ip: String): Int? = try {
        val proc = Runtime.getRuntime().exec(arrayOf("ping", "-c", "1", "-W", "1", ip))
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        // "64 bytes from x.x.x.x: icmp_seq=1 ttl=64 time=1.2 ms"
        Regex("ttl=(\\d+)", RegexOption.IGNORE_CASE).find(out)?.groupValues?.get(1)?.toIntOrNull()
    } catch (_: Exception) { null }

    private fun ttlToOs(ttl: Int) = when {
        ttl <= 64  -> "Linux / Android / iOS"
        ttl <= 128 -> "Windows"
        ttl <= 255 -> "Сетевое устройство (роутер / камера)"
        else       -> "Неизвестно"
    }

    // ════════════════════════════════════════════════════════
    //  HOST ANALYSIS
    // ════════════════════════════════════════════════════════

    private suspend fun analyzeHost(ip: String, rttMs: Long): NetworkDevice = coroutineScope {
        val sources = mutableSetOf<DiscoverySource>()
        if (rttMs > 0) sources.add(DiscoverySource.PING)

        // Всё параллельно
        val hostnameD  = async { resolveHostname(ip) }
        val macD       = async { getMac(ip) }
        val ttlD       = async { probeTtl(ip) }
        val netbiosD   = async { queryNetbiosName(ip) }
        val portsD     = ALL_PORTS.distinctBy { it.first }.map { (port, svc) ->
            async(Dispatchers.IO) {
                if (isPortOpen(ip, port)) OpenPort(port, svc, grabBanner(ip, port)) else null
            }
        }

        val hostname  = hostnameD.await()
        val mac       = macD.await()
        val ttl       = ttlD.await()
        val netbios   = netbiosD.await()
        val openPorts = portsD.awaitAll().filterNotNull()

        if (mac != null)     sources.add(DiscoverySource.ARP)
        if (netbios != null) sources.add(DiscoverySource.NETBIOS)
        if (ttl != null)     sources.add(DiscoverySource.TTL)
        if (openPorts.isNotEmpty()) sources.add(DiscoverySource.PORT_SCAN)

        val osHint = ttl?.let { ttlToOs(it) }

        // HTTP deep fingerprint
        val httpResult = listOf(80, 8080, 8000, 8888, 443, 8443).firstNotNullOfOrNull { port ->
            if (openPorts.any { it.port == port }) fetchHttpDeep(ip, port) else null
        }
        val httpTitle   = httpResult?.first
        val httpHeaders = httpResult?.second ?: emptyMap()
        if (httpResult != null) sources.add(DiscoverySource.HTTP)

        // RTSP
        val rtspStreams = if (openPorts.any { it.port == 554 || it.port == 8554 })
            buildRtspUrls(ip, openPorts) else emptyList()

        // Discovery overlay
        val mdnsServices = synchronized(mdnsMap) { mdnsMap[ip]?.toList() } ?: emptyList()
        val ssdpInfo     = synchronized(ssdpMap) { ssdpMap[ip] }
        if (mdnsServices.isNotEmpty()) sources.add(DiscoverySource.MDNS)
        if (ssdpInfo != null)          sources.add(DiscoverySource.SSDP)

        val manufacturer = mac?.let { guessManufacturer(it) } ?: ssdpInfo?.manufacturer

        val deviceType = classify(
            openPorts, httpTitle, httpHeaders, manufacturer,
            rtspStreams, hostname, mdnsServices, ssdpInfo, osHint, netbios
        )

        NetworkDevice(
            ip = ip,
            hostname = hostname ?: netbios,
            mac = mac,
            deviceType = deviceType,
            openPorts = openPorts,
            rtspStreams = rtspStreams,
            httpTitle = httpTitle,
            manufacturer = manufacturer,
            responseTimeMs = rttMs,
            isCamera = deviceType == DeviceType.IP_CAMERA,
            ttl = ttl,
            osHint = osHint,
            mdnsServices = mdnsServices,
            ssdpInfo = ssdpInfo,
            netbiosName = netbios,
            httpHeaders = httpHeaders,
            discoverySources = sources,
            extraInfo = buildExtra(
                openPorts, httpTitle, manufacturer, ttl, osHint,
                netbios, ssdpInfo, mdnsServices
            )
        )
    }

    // ════════════════════════════════════════════════════════
    //  HTTP DEEP FINGERPRINTING
    // ════════════════════════════════════════════════════════

    private fun fetchHttpDeep(ip: String, port: Int): Pair<String?, Map<String, String>>? = try {
        val proto = if (port == 443 || port == 8443) "https" else "http"
        val conn = (URL("$proto://$ip:$port/").openConnection() as HttpURLConnection).apply {
            connectTimeout = HTTP_TIMEOUT; readTimeout = HTTP_TIMEOUT
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }

        val wantedHeaders = setOf("server", "x-powered-by", "www-authenticate",
            "x-generator", "x-device-type")
        val headers = conn.headerFields
            .filterKeys { it != null }
            .mapKeys { it.key!!.lowercase() }
            .filterKeys { it in wantedHeaders }
            .mapValues { it.value.firstOrNull() ?: "" }

        val body = try { conn.inputStream.bufferedReader().readText().take(5000) }
        catch (_: Exception) { "" }
        conn.disconnect()

        val title = Regex("<title[^>]*>([^<]{1,200})</title>", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.get(1)?.trim()
            ?: if (CAMERA_FINGERPRINTS.any { body.lowercase().contains(it) })
                "[Camera Web Interface]" else null

        Pair(title, headers)
    } catch (_: Exception) { null }

    // ════════════════════════════════════════════════════════
    //  CLASSIFICATION  (multi-source priority)
    // ════════════════════════════════════════════════════════

    private fun classify(
        ports: List<OpenPort>,
        httpTitle: String?,
        httpHeaders: Map<String, String>,
        manufacturer: String?,
        rtspStreams: List<String>,
        hostname: String?,
        mdnsServices: List<String>,
        ssdpInfo: SsdpDeviceInfo?,
        osHint: String?,
        netbios: String?
    ): DeviceType {
        val title    = httpTitle?.lowercase()     ?: ""
        val mfr      = manufacturer?.lowercase()  ?: ""
        val host     = hostname?.lowercase()      ?: ""
        val nb       = netbios?.lowercase()       ?: ""
        val portSet  = ports.map { it.port }.toSet()
        val banners  = ports.mapNotNull { it.banner }.joinToString(" ").lowercase()
        val server   = httpHeaders["server"]?.lowercase() ?: ""
        val ssdpType = ssdpInfo?.deviceType?.lowercase()  ?: ""
        val ssdpMfr  = ssdpInfo?.manufacturer?.lowercase() ?: ""
        val ssdpModel= ssdpInfo?.modelName?.lowercase()    ?: ""

        // 1. mDNS — самый точный источник
        mdnsServices
            .mapNotNull { MDNS_TO_TYPE[it] }
            .groupingBy { it }.eachCount()
            .maxByOrNull { it.value }
            ?.key?.takeIf { it != DeviceType.UNKNOWN }
            ?.let { return it }

        // 2. SSDP deviceType
        SSDP_TYPE_HINTS.entries
            .firstOrNull { ssdpType.contains(it.key.lowercase()) }
            ?.value?.let { return it }

        // 3. HTTP Server header
        SERVER_HINTS.entries
            .firstOrNull { server.contains(it.key) }
            ?.value?.let { return it }

        // 4. Camera scoring
        val camScore = listOf(
            CAMERA_FINGERPRINTS.any { title.contains(it) }   to 10,
            CAMERA_FINGERPRINTS.any { mfr.contains(it) }     to 8,
            rtspStreams.isNotEmpty()                           to 7,
            portSet.contains(554)                                   to 5,
            portSet.contains(8554)                                   to 4,
            portSet.contains(34567)                                   to 6,
            portSet.contains(37777)                                   to 5,
            CAMERA_FINGERPRINTS.any { banners.contains(it) }  to 4,
            CAMERA_FINGERPRINTS.any { host.contains(it) }     to 3,
            CAMERA_FINGERPRINTS.any { ssdpModel.contains(it) } to 5,
            CAMERA_FINGERPRINTS.any { ssdpMfr.contains(it) }  to 5
        ).filter { it.first }.sumOf { it.second }
        if (camScore >= 5) return DeviceType.IP_CAMERA

        // 5. Router
        if (7547 in portSet || (53 in portSet && 80 in portSet) ||
            listOf("router", "gateway", "fritzbox", "openwrt", "dd-wrt",
                "mikrotik", "ubnt", "edgerouter").any { title.contains(it) || server.contains(it) })
            return DeviceType.ROUTER

        // 6. Printer
        if (9100 in portSet || 631 in portSet ||
            listOf("printer", "laserjet", "cups", "jetdirect", "canon",
                "epson", "ricoh", "xerox", "brother").any { title.contains(it) || mfr.contains(it) })
            return DeviceType.PRINTER

        // 7. NAS
        if ((445 in portSet && 548 in portSet) ||
            listOf("synology", "qnap", "nas", "diskstation", "openmediavault",
                "unraid", "truenas").any { title.contains(it) || server.contains(it) })
            return DeviceType.NAS

        // 8. Smart TV
        if (listOf("smart tv", "samsung tv", "lg tv", "webos",
                "tizen", "bravia", "vizio", "hisense").any { title.contains(it) })
            return DeviceType.SMART_TV

        // 9. Media player
        if (listOf("chromecast", "google cast", "apple tv", "fire tv",
                "shield", "roku").any { title.contains(it) || ssdpModel.contains(it) })
            return DeviceType.MEDIA_PLAYER

        // 10. Raspberry Pi
        if (mfr.contains("raspberry") || server.contains("raspberry") ||
            listOf("raspbian", "pi-hole").any { title.contains(it) })
            return DeviceType.RASPBERRY_PI

        // 11. Computer: RDP или SMB+NetBIOS
        if (3389 in portSet || (22 in portSet && 445 in portSet) || nb.isNotBlank())
            return DeviceType.COMPUTER

        // 12. Smartphone (по hostname)
        if (listOf("iphone", "ipad", "android", "pixel",
                "galaxy", "oneplus").any { host.contains(it) })
            return DeviceType.SMARTPHONE

        // 13. Game console
        if (listOf("playstation", "xbox", "nintendo").any { title.contains(it) || host.contains(it) })
            return DeviceType.GAME_CONSOLE

        // 14. IoT (MQTT)
        if (1883 in portSet || 8883 in portSet) return DeviceType.IOT_DEVICE

        // 15. TTL fallback: если TTL~255 и есть веб — скорее всего сетевое железо
        if (osHint?.contains("Сетевое") == true && 80 in portSet) return DeviceType.ROUTER

        return DeviceType.UNKNOWN
    }

    // ════════════════════════════════════════════════════════
    //  LOW-LEVEL UTILS
    // ════════════════════════════════════════════════════════

    private fun getSubnet(context: Context): String? {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val ip = wm?.connectionInfo?.ipAddress ?: return null
        if (ip == 0) return null
        return "%d.%d.%d".format(ip and 0xff, (ip shr 8) and 0xff, (ip shr 16) and 0xff)
    }

    private fun pingHost(ip: String): Boolean = try {
        InetAddress.getByName(ip).isReachable(PING_TIMEOUT)
    } catch (_: Exception) {
        try { Socket().use { it.connect(InetSocketAddress(ip, 80), PING_TIMEOUT) }; true }
        catch (_: Exception) { false }
    }

    private fun isPortOpen(ip: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(ip, port), PORT_TIMEOUT) }; true
    } catch (_: Exception) { false }

    private fun grabBanner(ip: String, port: Int): String? = try {
        Socket().use { s ->
            s.connect(InetSocketAddress(ip, port), PORT_TIMEOUT)
            s.soTimeout = 300
            val buf = ByteArray(256)
            val n = s.getInputStream().read(buf)
            if (n > 0) String(buf, 0, n).trim().take(200) else null
        }
    } catch (_: Exception) { null }

    private fun resolveHostname(ip: String): String? = try {
        InetAddress.getByName(ip).canonicalHostName.takeIf { it != ip }
    } catch (_: Exception) { null }

    private fun getMac(ip: String): String? = try {
        java.io.File("/proc/net/arp").readLines().drop(1)
            .firstOrNull { it.trimStart().startsWith(ip) }
            ?.split("\\s+".toRegex())?.getOrNull(3)?.uppercase()
            ?.takeIf { it != "00:00:00:00:00:00" }
    } catch (_: Exception) { null }

    private fun guessManufacturer(mac: String): String? {
        val a = mac.take(8).uppercase()
        val b = mac.take(6).chunked(2).joinToString(":").uppercase()
        return OUI_MAP[a] ?: OUI_MAP[b]
    }

    private fun buildRtspUrls(ip: String, ports: List<OpenPort>): List<String> {
        val port = if (ports.any { it.port == 554 }) 554 else 8554
        return listOf("/", "/stream1", "/stream2",
            "/live/ch00_0", "/cam/realmonitor?channel=1&subtype=0",
            "/h264Preview_01_main", "/axis-media/media.amp"
        ).map { "rtsp://$ip:$port$it" }.take(3)
    }

    private fun buildExtra(
        ports: List<OpenPort>, httpTitle: String?, manufacturer: String?,
        ttl: Int?, osHint: String?, netbios: String?,
        ssdpInfo: SsdpDeviceInfo?, mdnsServices: List<String>
    ): Map<String, String> = buildMap {
        httpTitle?.let { put("Веб-интерфейс", it) }
        manufacturer?.let { put("Производитель", it) }
        ttl?.let { put("TTL", "$it") }
        osHint?.let { put("ОС (по TTL)", it) }
        netbios?.let { put("NetBIOS имя", it) }
        ssdpInfo?.friendlyName?.let { put("UPnP имя", it) }
        ssdpInfo?.modelName?.let { put("Модель", it) }
        ssdpInfo?.manufacturer?.let { put("Производитель (UPnP)", it) }
        if (mdnsServices.isNotEmpty()) put("mDNS сервисы", mdnsServices.joinToString(", "))
        if (ports.any { it.port == 554 }) put("RTSP", "порт 554 открыт")
        if (ports.any { it.port == 34567 }) put("DVR", "Dahua/совместимый")
        ports.firstOrNull { it.banner != null }?.let { put("Баннер (${it.service})", it.banner!!) }
        put("Открытых портов", "${ports.size}")
    }
}