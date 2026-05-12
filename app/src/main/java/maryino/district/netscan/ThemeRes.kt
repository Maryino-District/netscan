package maryino.district.netscan

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import maryino.district.netscan.models.DeviceType
import maryino.district.netscan.models.DiscoverySource

fun deviceIcon(type: DeviceType): ImageVector = when (type) {
        DeviceType.IP_CAMERA    -> Icons.Filled.Videocam
        DeviceType.ROUTER       -> Icons.Filled.Router
        DeviceType.PRINTER      -> Icons.Filled.Print
        DeviceType.SMART_TV     -> Icons.Filled.Tv
        DeviceType.NAS          -> Icons.Filled.Storage
        DeviceType.COMPUTER     -> Icons.Filled.Computer
        DeviceType.SMARTPHONE   -> Icons.Filled.PhoneAndroid
        DeviceType.MEDIA_PLAYER -> Icons.Filled.Cast
        DeviceType.IOT_DEVICE   -> Icons.Filled.DeviceHub
        DeviceType.RASPBERRY_PI -> Icons.Filled.Memory
        DeviceType.GAME_CONSOLE -> Icons.Filled.SportsEsports
        DeviceType.UNKNOWN      -> Icons.Filled.QuestionMark
    }

     fun deviceColor(type: DeviceType): Color = when (type) {
        DeviceType.IP_CAMERA    -> DANGER
        DeviceType.ROUTER       -> ACCENT
        DeviceType.PRINTER      -> Color(0xFFFF9800)
        DeviceType.SMART_TV     -> ACCENT2
        DeviceType.NAS          -> Color(0xFF00BFA5)
        DeviceType.COMPUTER     -> Color(0xFF82B1FF)
        DeviceType.SMARTPHONE   -> Color(0xFFB39DDB)
        DeviceType.MEDIA_PLAYER -> Color(0xFFFF6E40)
        DeviceType.IOT_DEVICE   -> WARNING
        DeviceType.RASPBERRY_PI -> Color(0xFFE91E8C)
        DeviceType.GAME_CONSOLE -> Color(0xFF69F0AE)
        DeviceType.UNKNOWN      -> TEXT_SEC
    }

     fun deviceLabel(type: DeviceType): String = when (type) {
        DeviceType.IP_CAMERA    -> "IP-камера"
        DeviceType.ROUTER       -> "Роутер"
        DeviceType.PRINTER      -> "Принтер"
        DeviceType.SMART_TV     -> "Smart TV"
        DeviceType.NAS          -> "NAS"
        DeviceType.COMPUTER     -> "Компьютер"
        DeviceType.SMARTPHONE   -> "Смартфон"
        DeviceType.MEDIA_PLAYER -> "Медиаплеер"
        DeviceType.IOT_DEVICE   -> "IoT"
        DeviceType.RASPBERRY_PI -> "Raspberry Pi"
        DeviceType.GAME_CONSOLE -> "Консоль"
        DeviceType.UNKNOWN      -> "Неизвестно"
    }

     fun sourceLabel(src: DiscoverySource): String = when (src) {
        DiscoverySource.PING      -> "PING"
        DiscoverySource.MDNS      -> "mDNS"
        DiscoverySource.SSDP      -> "SSDP"
        DiscoverySource.NETBIOS   -> "NetBIOS"
        DiscoverySource.HTTP      -> "HTTP"
        DiscoverySource.PORT_SCAN -> "PORTS"
        DiscoverySource.ARP       -> "ARP"
        DiscoverySource.TTL       -> "TTL"
    }

     fun sourceColor(src: DiscoverySource): Color = when (src) {
        DiscoverySource.MDNS      -> Color(0xFF40C4FF)
        DiscoverySource.SSDP      -> ACCENT2
        DiscoverySource.NETBIOS   -> Color(0xFFFFD740)
        DiscoverySource.HTTP      -> SUCCESS
        DiscoverySource.ARP       -> Color(0xFFFF6E40)
        DiscoverySource.TTL       -> Color(0xFFB388FF)
        DiscoverySource.PORT_SCAN -> TEXT_SEC
        DiscoverySource.PING      -> TEXT_DIM
    }

     val BG       = Color(0xFF080C10)
     val BG_CARD  = Color(0xFF0F1620)
     val BG_CARD2 = Color(0xFF141D2B)
     val ACCENT   = Color(0xFF00E5FF)
     val ACCENT2  = Color(0xFF7B61FF)
     val DANGER   = Color(0xFFFF4D6D)
     val WARNING  = Color(0xFFFFB300)
     val SUCCESS  = Color(0xFF00E676)
     val TEXT_PRI = Color(0xFFE2EEF8)
     val TEXT_SEC = Color(0xFF5E7F9A)
     val TEXT_DIM = Color(0xFF283E52)
     val BORDER   = Color(0xFF1A2A38)
