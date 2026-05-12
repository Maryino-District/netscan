package maryino.district.netscan.models

data class NetworkDevice(
    val ip: String,
    val hostname: String?,
    val mac: String?,
    val deviceType: DeviceType,
    val openPorts: List<OpenPort>,
    val rtspStreams: List<String>,
    val httpTitle: String?,
    val manufacturer: String?,
    val responseTimeMs: Long,
    val isCamera: Boolean,
    val ttl: Int?,
    val osHint: String?,
    val mdnsServices: List<String>,
    val ssdpInfo: SsdpDeviceInfo?,
    val netbiosName: String?,
    val httpHeaders: Map<String, String>,
    val discoverySources: Set<DiscoverySource>,
    val extraInfo: Map<String, String>
)