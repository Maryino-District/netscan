package maryino.district.netscan

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import maryino.district.netscan.models.DiscoverySource
import maryino.district.netscan.models.NetworkDevice
import maryino.district.netscan.models.OpenPort
import maryino.district.netscan.models.ScanProgress
import maryino.district.netscan.models.ScanState


// ── PALETTE ──────────────────────────────────────────────────



// ── DEVICE VISUAL META ───────────────────────────────────────


// ════════════════════════════════════════════════════════════
//  ROOT SCREEN
// ════════════════════════════════════════════════════════════

@Composable
fun NetworkScannerScreen(vm: NetworkScannerViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.scanState.collectAsState()

    MaterialTheme(colorScheme = darkColorScheme(
        background = BG, surface = BG_CARD, primary = ACCENT,
        onBackground = TEXT_PRI, onSurface = TEXT_PRI
    )) {
        Scaffold(containerColor = BG, topBar = { TopBar(state) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (val s = state) {
                    is ScanState.Idle     -> IdlePane { vm.startScan(context) }
                    is ScanState.Scanning -> ScanningPane(s.progress) { vm.cancelScan() }
                    is ScanState.Done     -> ResultPane(s) { vm.startScan(context) }
                    is ScanState.Error    -> ErrorPane(s.message) { vm.startScan(context) }
                }
            }
        }
    }
}

// ── TOP BAR ──────────────────────────────────────────────────

@Composable
private fun TopBar(state: ScanState) {
    val subtitle = when (state) {
        is ScanState.Idle     -> "Готов к сканированию"
        is ScanState.Scanning -> "${state.progress.phase.label()}..."
        is ScanState.Done     -> "${state.cameras.size + state.others.size} устройств · " +
                "${(state.durationMs / 1000.0).let { "%.1f".format(it) }}с"
        is ScanState.Error    -> "Ошибка"
    }
    Column(
        Modifier.fillMaxWidth().background(BG)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(ACCENT, ACCENT2))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Radar, null, tint = BG, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("LAN Scanner", color = TEXT_PRI, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(subtitle, color = TEXT_SEC, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = BORDER, thickness = 0.5.dp)
    }
}

// ── IDLE ─────────────────────────────────────────────────────

@Composable
private fun IdlePane(onStart: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)) {
            val inf = rememberInfiniteTransition(label = "")
            val pulse by inf.animateFloat(1f, 1.18f,
                infiniteRepeatable(tween(900), RepeatMode.Reverse), "")
            val alpha by inf.animateFloat(0.12f, 0.35f,
                infiniteRepeatable(tween(900), RepeatMode.Reverse), "")
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size((180 * pulse).dp).clip(CircleShape)
                    .background(ACCENT.copy(alpha = alpha)))
                Box(Modifier.size(120.dp).clip(CircleShape)
                    .background(ACCENT.copy(alpha = 0.07f))
                    .border(1.dp, ACCENT.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Radar, null, tint = ACCENT, modifier = Modifier.size(48.dp))
                }
            }
            Spacer(Modifier.height(32.dp))
            Text("Сканер локальной сети", color = TEXT_PRI,
                fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            // Методы обнаружения
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Ping" to ACCENT, "mDNS" to Color(0xFF40C4FF),
                    "SSDP" to ACCENT2, "NetBIOS" to Color(0xFFFFD740),
                    "TTL" to Color(0xFFB388FF)).forEach { (label, color) ->
                    Box(Modifier.clip(RoundedCornerShape(5.dp))
                        .background(color.copy(alpha = 0.12f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)) {
                        Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Находит IP-камеры, роутеры, принтеры,\nNAS, Smart TV, медиаплееры и другие устройства",
                color = TEXT_SEC, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp)
            Spacer(Modifier.height(36.dp))
            Button(onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = ACCENT),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(52.dp).width(220.dp)) {
                Icon(Icons.Filled.PlayArrow, null, tint = BG)
                Spacer(Modifier.width(8.dp))
                Text("Начать сканирование", color = BG, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── SCANNING ─────────────────────────────────────────────────

@Composable
private fun ScanningPane(progress: ScanProgress, onCancel: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "")
    val angle by inf.animateFloat(0f, 360f,
        infiniteRepeatable(tween(1600, easing = LinearEasing)), "")
    val fraction = if (progress.total > 0) progress.current.toFloat() / progress.total else 0f

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {

            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.size(160.dp),
                    color = ACCENT, trackColor = BORDER,
                    strokeWidth = 3.dp, strokeCap = StrokeCap.Round
                )
                Icon(Icons.Filled.Radar, null, tint = ACCENT,
                    modifier = Modifier.size(52.dp).rotate(angle))
            }

            Spacer(Modifier.height(24.dp))

            // Фаза
            Box(Modifier.clip(RoundedCornerShape(8.dp))
                .background(ACCENT.copy(alpha = 0.1f))
                .padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(progress.phase.label(), color = ACCENT,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text("${(fraction * 100).toInt()}%", color = TEXT_PRI,
                fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text("${progress.current} / ${progress.total}", color = TEXT_SEC, fontSize = 13.sp)
            if (progress.currentIp.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(progress.currentIp, color = ACCENT.copy(alpha = 0.6f),
                    fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }

            Spacer(Modifier.height(32.dp))
            OutlinedButton(onClick = onCancel,
                border = BorderStroke(1.dp, DANGER),
                shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Filled.Stop, null, tint = DANGER, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Остановить", color = DANGER)
            }
        }
    }
}

// ── RESULTS ──────────────────────────────────────────────────

@Composable
private fun ResultPane(state: ScanState.Done, onRescan: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        // Stats
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("${state.cameras.size}", "Камеры", DANGER, Modifier.weight(1f))
            StatChip("${state.others.size}", "Устройства", ACCENT, Modifier.weight(1f))
            StatChip("${state.cameras.size + state.others.size}", "Всего", TEXT_SEC, Modifier.weight(1f))
        }

        // Tabs
        TabRow(selectedTabIndex = tab, containerColor = BG_CARD, contentColor = ACCENT,
            indicator = { tabs ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabs[tab]), color = ACCENT)
            }) {
            listOf(
                "Камеры (${state.cameras.size})" to Icons.Filled.Videocam,
                "Устройства (${state.others.size})" to Icons.Filled.Devices
            ).forEachIndexed { i, (label, icon) ->
                Tab(selected = tab == i, onClick = { tab = i }, text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null,
                            tint = if (tab == i) (if (i == 0) DANGER else ACCENT) else TEXT_DIM,
                            modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(label,
                            color = if (tab == i) TEXT_PRI else TEXT_DIM, fontSize = 12.sp)
                    }
                })
            }
        }

        val devices = if (tab == 0) state.cameras else state.others
        if (devices.isEmpty()) {
            EmptyState(if (tab == 0) "Камеры не обнаружены" else "Других устройств нет")
        } else {
            LazyColumn(Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(devices, key = { it.ip }) { DeviceCard(it) }
            }
        }

        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Button(onClick = onRescan,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ACCENT2),
                shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Refresh, null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Пересканировать", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun StatChip(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(BG_CARD)
        .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
        .padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(label, color = TEXT_SEC, fontSize = 10.sp)
        }
    }
}

// ════════════════════════════════════════════════════════════
//  DEVICE CARD
// ════════════════════════════════════════════════════════════

@Composable
private fun DeviceCard(device: NetworkDevice) {
    var expanded by remember { mutableStateOf(false) }
    val accent = deviceColor(device.deviceType)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BG_CARD)
            .border(1.dp,
                if (device.isCamera) DANGER.copy(alpha = 0.45f) else BORDER,
                RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
    ) {
        // ── Header ────────────────────────────────────────
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.11f))
                .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center) {
                Icon(deviceIcon(device.deviceType), null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(device.ip, color = TEXT_PRI, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.width(8.dp))
                    TypeBadge(deviceLabel(device.deviceType), accent)
                }
                Spacer(Modifier.height(3.dp))
                // Имя устройства: hostname, NetBIOS, SSDP friendlyName — берём первое доступное
                val displayName = listOfNotNull(
                    device.ssdpInfo?.friendlyName,
                    device.hostname,
                    device.netbiosName,
                    device.manufacturer
                ).firstOrNull() ?: "Без имени"
                Text(displayName, color = TEXT_SEC, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                null, tint = TEXT_DIM, modifier = Modifier.size(20.dp))
        }

        // ── Discovery source badges ───────────────────────
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
            .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            device.discoverySources
                .sortedBy { it.ordinal }
                .forEach { src ->
                    val c = sourceColor(src)
                    Box(Modifier.clip(RoundedCornerShape(4.dp))
                        .background(c.copy(alpha = 0.1f))
                        .border(0.5.dp, c.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text(sourceLabel(src), color = c, fontSize = 9.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
        }

        // ── Quick chips ───────────────────────────────────
        Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
            .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (device.responseTimeMs > 0)
                InfoChip("${device.responseTimeMs}мс", Icons.Outlined.Timer, TEXT_SEC)
            InfoChip("${device.openPorts.size} портов", Icons.Outlined.LockOpen, TEXT_SEC)
            device.osHint?.let { InfoChip(it.substringBefore(" /"), Icons.Outlined.Computer, TEXT_SEC) }
            if (device.rtspStreams.isNotEmpty())
                InfoChip("RTSP", Icons.Outlined.Videocam, SUCCESS)
            device.ssdpInfo?.modelName?.let { InfoChip(it.take(12), Icons.Outlined.Info, ACCENT2) }
            device.netbiosName?.let { InfoChip(it.take(12), Icons.Outlined.Badge, Color(0xFFFFD740)) }
        }

        // ── Expanded ──────────────────────────────────────
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.fillMaxWidth().background(BG_CARD2)
                .padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {

                // SSDP / UPnP блок
                device.ssdpInfo?.let { ssdp ->
                    if (listOfNotNull(ssdp.friendlyName, ssdp.manufacturer,
                            ssdp.modelName, ssdp.deviceType).isNotEmpty()) {
                        DetailSection("UPnP / SSDP", sourceColor(DiscoverySource.SSDP)) {
                            ssdp.friendlyName?.let { KeyValue("Имя", it) }
                            ssdp.manufacturer?.let { KeyValue("Производитель", it) }
                            ssdp.modelName?.let { KeyValue("Модель", it) }
                            ssdp.deviceType?.let { KeyValue("Тип UPnP", it) }
                        }
                    }
                }

                // mDNS сервисы
                if (device.mdnsServices.isNotEmpty()) {
                    DetailSection("mDNS / Bonjour", sourceColor(DiscoverySource.MDNS)) {
                        device.mdnsServices.forEach { svc ->
                            Text(svc, color = Color(0xFF40C4FF),
                                fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                // ОС и сеть
                if (device.ttl != null || device.netbiosName != null ||
                    device.mac != null || device.hostname != null) {
                    DetailSection("Сеть и ОС", TEXT_SEC) {
                        device.ttl?.let { KeyValue("TTL", "$it → ${device.osHint ?: "?"}", Color(0xFFB388FF)) }
                        device.netbiosName?.let { KeyValue("NetBIOS", it, Color(0xFFFFD740)) }
                        device.hostname?.let { KeyValue("Hostname", it) }
                        device.mac?.let { KeyValue("MAC", it) }
                        device.manufacturer?.let { KeyValue("Производитель", it) }
                    }
                }

                // HTTP заголовки
                if (device.httpHeaders.isNotEmpty() || device.httpTitle != null) {
                    DetailSection("HTTP", sourceColor(DiscoverySource.HTTP)) {
                        device.httpTitle?.let { KeyValue("Заголовок", it) }
                        device.httpHeaders.entries.take(4).forEach { (k, v) ->
                            KeyValue(k.replaceFirstChar { it.uppercase() }, v)
                        }
                    }
                }

                // RTSP потоки
                if (device.rtspStreams.isNotEmpty()) {
                    DetailSection("RTSP потоки", SUCCESS) {
                        device.rtspStreams.forEach { url ->
                            Text(url, color = SUCCESS, fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Открытые порты
                if (device.openPorts.isNotEmpty()) {
                    DetailSection("Открытые порты", TEXT_DIM) {
                        device.openPorts.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { PortChip(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── REUSABLE COMPONENTS ───────────────────────────────────────

@Composable
private fun DetailSection(
    title: String,
    titleColor: Color = TEXT_DIM,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title.uppercase(), color = titleColor.copy(alpha = 0.7f),
            fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        content()
    }
}

@Composable
private fun KeyValue(key: String, value: String, valueColor: Color = TEXT_PRI) {
    Row(Modifier.fillMaxWidth()) {
        Text("$key: ", color = TEXT_SEC, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.widthIn(min = 90.dp))
        Text(value, color = valueColor, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TypeBadge(label: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.14f))
        .padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(label, color = color, fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
    }
}

@Composable
private fun InfoChip(text: String, icon: ImageVector, color: Color) {
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.07f))
        .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(10.dp))
        Text(text, color = color, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun PortChip(port: OpenPort) {
    val color = when {
        port.port in listOf(554, 8554)        -> SUCCESS
        port.port in listOf(34567, 37777)     -> DANGER
        port.port in listOf(80, 443, 8080)    -> ACCENT
        port.port in listOf(22, 3389)         -> Color(0xFF82B1FF)
        port.port in listOf(631, 9100)        -> Color(0xFFFF9800)
        port.port in listOf(1883, 8883)       -> WARNING
        else                                   -> TEXT_DIM
    }
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.09f))
        .border(0.5.dp, color.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
        .padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${port.port}", color = color, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(port.service, color = TEXT_DIM, fontSize = 8.sp)
        }
    }
}

// ── EMPTY / ERROR ─────────────────────────────────────────────

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.SearchOff, null, tint = TEXT_DIM, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text(message, color = TEXT_SEC, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ErrorPane(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Filled.ErrorOutline, null, tint = DANGER, modifier = Modifier.size(52.dp))
            Spacer(Modifier.height(16.dp))
            Text("Ошибка", color = TEXT_PRI, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(message, color = TEXT_SEC, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = DANGER)) {
                Text("Повторить", color = Color.White)
            }
        }
    }
}