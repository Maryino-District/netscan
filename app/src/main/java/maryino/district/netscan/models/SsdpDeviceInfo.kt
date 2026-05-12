package maryino.district.netscan.models

data class SsdpDeviceInfo(
    val friendlyName: String?,
    val manufacturer: String?,
    val modelName: String?,
    val deviceType: String?,   // "MediaRenderer", "InternetGatewayDevice" и т.д.
    val udn: String?,
    val location: String?
)