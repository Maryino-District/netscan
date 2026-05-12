package maryino.district.netscan.models

data class ScanProgress(
    val current: Int,
    val total: Int,
    val phase: ScanPhase = ScanPhase.PING,
    val currentIp: String = ""
)