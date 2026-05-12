package maryino.district.netscan

import maryino.district.netscan.models.DeviceType

 val ALL_PORTS = listOf(
    21 to "FTP", 22 to "SSH", 23 to "Telnet", 25 to "SMTP",
    53 to "DNS", 80 to "HTTP", 110 to "POP3", 139 to "NetBIOS",
    143 to "IMAP", 443 to "HTTPS", 445 to "SMB", 548 to "AFP",
    554 to "RTSP", 631 to "IPP", 3389 to "RDP",
    3702 to "ONVIF-DISC", 5000 to "UPnP/ONVIF", 5357 to "WSDAPI",
    7547 to "TR-069", 8000 to "HTTP-CAM", 8080 to "HTTP-ALT",
    8443 to "HTTPS-ALT", 8554 to "RTSP-ALT", 8888 to "HTTP-CAM",
    9000 to "HTTP-CAM", 9100 to "RAW-PRINT",
    34567 to "DVR", 37777 to "DVR-DATA",
    49152 to "UPnP", 1883 to "MQTT", 8883 to "MQTT-SSL"
)

 val OUI_MAP = mapOf(
    // Cameras
    "00:1A:9F" to "Hikvision",   "8C:E7:48" to "Hikvision",
    "44:19:B6" to "Hikvision",   "C0:56:E3" to "Hikvision",
    "BC:AD:28" to "Dahua",       "E0:50:8B" to "Dahua",
    "00:12:12" to "Axis",        "00:40:8C" to "Axis",
    "AC:CC:8E" to "Reolink",     "00:1E:06" to "Foscam",
    "00:26:14" to "Amcrest",     "D4:F5:47" to "Amcrest",
    // Network
    "B4:A2:EB" to "Ubiquiti",    "FC:EC:DA" to "Ubiquiti",
    "00:50:F1" to "TP-Link",     "98:DA:C4" to "TP-Link",
    "50:C7:BF" to "TP-Link",     "00:1D:7E" to "Cisco",
    "00:90:FB" to "Cisco",       "00:1E:49" to "Netgear",
    "A0:40:A0" to "Netgear",     "C4:04:15" to "Asus",
    "04:D4:C4" to "Asus",        "20:AA:4B" to "Xiaomi",
    // Apple
    "28:CF:E9" to "Apple",       "3C:22:FB" to "Apple",
    "A4:C3:F0" to "Apple",       "F8:FF:C2" to "Apple",
    // Samsung
    "00:12:47" to "Samsung",     "8C:77:12" to "Samsung",
    "F4:7B:5E" to "Samsung",
    // Computers & SBC
    "00:15:5D" to "Microsoft",   "00:E0:4C" to "Realtek",
    "B8:27:EB" to "Raspberry Pi","DC:A6:32" to "Raspberry Pi",
    "E4:5F:01" to "Raspberry Pi",
    // Printers
    "00:00:48" to "Canon",       "00:1E:8F" to "Canon",
    "00:17:C8" to "HP",          "00:1B:A9" to "HP",
    "00:00:74" to "Ricoh",       "00:26:73" to "Epson",
    // Media
    "54:60:09" to "Google",      "F4:F5:D8" to "Google",
    "00:1D:BA" to "Sony",        "78:84:3C" to "Sony"
)

 val MDNS_TO_TYPE = mapOf(
    "_airplay._tcp"          to DeviceType.MEDIA_PLAYER,
    "_raop._tcp"             to DeviceType.MEDIA_PLAYER,
    "_googlecast._tcp"       to DeviceType.MEDIA_PLAYER,
    "_amzn-alexa._tcp"       to DeviceType.IOT_DEVICE,
    "_ipp._tcp"              to DeviceType.PRINTER,
    "_ipps._tcp"             to DeviceType.PRINTER,
    "_pdl-datastream._tcp"   to DeviceType.PRINTER,
    "_printer._tcp"          to DeviceType.PRINTER,
    "_smb._tcp"              to DeviceType.NAS,
    "_afpovertcp._tcp"       to DeviceType.NAS,
    "_nfs._tcp"              to DeviceType.NAS,
    "_ssh._tcp"              to DeviceType.COMPUTER,
    "_rdp._tcp"              to DeviceType.COMPUTER,
    "_workstation._tcp"      to DeviceType.COMPUTER,
    "_daap._tcp"             to DeviceType.COMPUTER,
    "_onvif._tcp"            to DeviceType.IP_CAMERA,
    "_rtsp._tcp"             to DeviceType.IP_CAMERA,
    "_axis-video._tcp"       to DeviceType.IP_CAMERA,
    "_androidtvremote._tcp"  to DeviceType.SMART_TV,
    "_androidtvremote2._tcp" to DeviceType.SMART_TV,
    "_xbox._tcp"             to DeviceType.GAME_CONSOLE,
    "_psn._tcp"              to DeviceType.GAME_CONSOLE
)

 val SSDP_TYPE_HINTS = mapOf(
    "InternetGatewayDevice" to DeviceType.ROUTER,
    "MediaRenderer"         to DeviceType.MEDIA_PLAYER,
    "MediaServer"           to DeviceType.NAS,
    "Camera"                to DeviceType.IP_CAMERA,
    "VideoCamera"           to DeviceType.IP_CAMERA,
    "Printer"               to DeviceType.PRINTER,
    "Scanner"               to DeviceType.PRINTER,
    "BasicDevice"           to DeviceType.IOT_DEVICE
)

 val SERVER_HINTS = mapOf(
    "hikvision"      to DeviceType.IP_CAMERA,
    "dahua"          to DeviceType.IP_CAMERA,
    "axis"           to DeviceType.IP_CAMERA,
    "reolink"        to DeviceType.IP_CAMERA,
    "ipc"            to DeviceType.IP_CAMERA,
    "dvr"            to DeviceType.IP_CAMERA,
    "nvr"            to DeviceType.IP_CAMERA,
    "synology"       to DeviceType.NAS,
    "qnap"           to DeviceType.NAS,
    "openmediavault" to DeviceType.NAS,
    "dd-wrt"         to DeviceType.ROUTER,
    "openwrt"        to DeviceType.ROUTER,
    "mikrotik"       to DeviceType.ROUTER,
    "uhttpd"         to DeviceType.ROUTER,
    "cups"           to DeviceType.PRINTER,
    "jetdirect"      to DeviceType.PRINTER,
    "raspbian"       to DeviceType.RASPBERRY_PI,
    "raspberry"      to DeviceType.RASPBERRY_PI,
    "windows"        to DeviceType.COMPUTER,
    "iis"            to DeviceType.COMPUTER
)

 val CAMERA_FINGERPRINTS = listOf(
    "hikvision", "dahua", "axis", "foscam", "reolink",
    "amcrest", "swann", "lorex", "vivotek", "hanwha",
    "pelco", "bosch", "avigilon", "geovision", "uniview",
    "ipcamera", "ip camera", "webcam", "dvr", "nvr",
    "onvif", "rtsp://", "videoserver", "surveillance",
    "netcam", "wansview", "zosi", "tapo", "ezviz", "wyze", "arlo"
)

 val PING_PARALLELISM = 50
 val PORT_PARALLELISM = 20
 val PING_TIMEOUT     = 800
 val PORT_TIMEOUT     = 500
 val HTTP_TIMEOUT     = 2000
 val SSDP_TIMEOUT     = 3000
 val MDNS_WAIT_MS     = 3000L
 val NB_TIMEOUT       = 1000