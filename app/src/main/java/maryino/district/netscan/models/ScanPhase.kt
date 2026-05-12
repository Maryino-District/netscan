package maryino.district.netscan.models

enum class ScanPhase {
    PING, MDNS, SSDP, DETAIL;
    fun label() = when (this) {
        PING   -> "Поиск хостов"
        MDNS   -> "mDNS / Bonjour"
        SSDP   -> "UPnP / SSDP"
        DETAIL -> "Анализ устройств"
    }
}