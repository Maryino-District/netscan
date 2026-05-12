package maryino.district.netscan.models

import maryino.district.netscan.models.NetworkDevice
import maryino.district.netscan.models.ScanProgress

sealed class ScanState {
    object Idle : ScanState()
    data class Scanning(val progress: ScanProgress) : ScanState()
    data class Done(
        val cameras: List<NetworkDevice>,
        val others: List<NetworkDevice>,
        val durationMs: Long
    ) : ScanState()
    data class Error(val message: String) : ScanState()
}