package com.qingliu.serial.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ScannedDevice
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.Permissions
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QChip
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineButton
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSheet
import com.qingliu.serial.ui.QText
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val TYPE_ALL = "all"
private const val TYPE_SPP = "spp"
private const val TYPE_BLE = "ble"
private const val TYPE_PAIRED = "paired"

@Composable
fun ScanScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var permOk by remember { mutableStateOf(Permissions.hasBluetooth(ctx)) }
    var btOn by remember { mutableStateOf(controller.scanner.isBluetoothEnabled()) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        permOk = Permissions.hasBluetooth(ctx)
        btOn = controller.scanner.isBluetoothEnabled()
        if (permOk && btOn) controller.startScan()
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        btOn = controller.scanner.isBluetoothEnabled()
        if (btOn) {
            controller.toast("蓝牙已开启 · 继续扫描")
            controller.startScan()
        }
    }

    // 轮询权限 / 蓝牙开关，用户从系统设置返回后界面能自动刷新
    LaunchedEffect(Unit) {
        while (isActive) {
            val hasPerm = Permissions.hasBluetooth(ctx)
            if (hasPerm != permOk) {
                permOk = hasPerm
                if (hasPerm && btOn && !controller.scanning) controller.startScan()
            }
            val on = controller.scanner.isBluetoothEnabled()
            if (on != btOn) btOn = on
            delay(600)
        }
    }
    LaunchedEffect(permOk, btOn) {
        if (permOk && btOn && !controller.scanning && controller.scanResults.isEmpty() && controller.scanError == null) {
            controller.startScan()
        }
    }
    DisposableEffect(Unit) {
        onDispose { controller.stopScan() }
    }

    var elapsed by remember { mutableStateOf(0) }
    LaunchedEffect(controller.scanning) {
        if (controller.scanning) {
            elapsed = 0
            while (isActive) {
                delay(1000)
                elapsed += 1
            }
        }
    }

    var typeFilter by remember { mutableStateOf(TYPE_ALL) }
    var fName by remember { mutableStateOf("") }
    var fMac by remember { mutableStateOf("") }
    var fUuid by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showUnnamed by remember { mutableStateOf(false) }

    val results = controller.scanResults
    val scanning = controller.scanning
    val sortedAll = results.sortedWith(
        compareByDescending<ScannedDevice> { it.bonded }.thenByDescending { it.rssi ?: -999 }
    )
    val named = sortedAll.filter { it.name.isNotBlank() }
    val unnamed = sortedAll.filter { it.name.isBlank() }
    val matches: (ScannedDevice) -> Boolean = { d ->
        var ok = true
        if (typeFilter == TYPE_SPP && d.linkType != LinkType.SPP) ok = false
        if (typeFilter == TYPE_BLE && d.linkType != LinkType.BLE) ok = false
        if (typeFilter == TYPE_PAIRED && !d.bonded) ok = false
        if (ok && fName.isNotEmpty() && !d.name.lowercase().contains(fName)) ok = false
        if (ok && fMac.isNotEmpty() && !d.mac.lowercase().startsWith(fMac)) ok = false
        if (ok && fUuid.isNotEmpty() && d.serviceUuids.none { it.lowercase().startsWith(fUuid) }) ok = false
        ok
    }
    val namedVisible = named.filter(matches)
    val unnamedVisible = unnamed.filter(matches)
    val noExtraFilter = typeFilter == TYPE_ALL && fName.isEmpty() && fMac.isEmpty() && fUuid.isEmpty()
    val summaryParts = ArrayList<String>()
    if (fName.isNotEmpty()) summaryParts += "名称“" + fName + "”"
    if (fMac.isNotEmpty()) summaryParts += "MAC " + fMac.uppercase()
    if (fUuid.isNotEmpty()) summaryParts += "UUID " + fUuid.uppercase()
    val summary = if (summaryParts.isEmpty()) "过滤条件：无" else "过滤条件：" + summaryParts.joinToString(" · ")

    val clearAllFilters: () -> Unit = {
        typeFilter = TYPE_ALL
        fName = ""
        fMac = ""
        fUuid = ""
    }

    val openProfile: (ScannedDevice) -> Unit = { d ->
        controller.stopScan()
        val existing = controller.repo.findDevice(d.mac, d.linkType)
        controller.navigate(
            Screen.Connect(
                deviceId = existing?.id ?: 0,
                mac = d.mac,
                name = d.displayName,
                linkType = d.linkType,
                bonded = d.bonded
            )
        )
    }

    QScreen(
        title = "扫描设备",
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "sliders",
                onClick = { showFilterSheet = true },
                bg = Color.Transparent,
                tint = p.text,
                description = "扫描过滤"
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 18.dp)
        ) {
            if (!permOk) {
                ScanEmptyCard(
                    icon = "shield",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "需要“附近设备”权限",
                    desc = "用于扫描和连接蓝牙设备"
                )
                Spacer(Modifier.height(14.dp))
                QButton(
                    text = "去授权",
                    onClick = { permLauncher.launch(Permissions.all()) },
                    icon = "shield-check",
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp
                )
                QButton(
                    text = "查看权限说明",
                    onClick = { controller.navigate(Screen.Privacy) },
                    icon = "book",
                    kind = QButtonKind.SECONDARY,
                    modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                    height = 46.dp
                )
            } else if (!btOn) {
                ScanEmptyCard(
                    icon = "bluetooth-off",
                    iconTint = p.amber,
                    iconBg = p.amberSoft,
                    title = "蓝牙未开启",
                    desc = "请先开启系统蓝牙"
                )
                Spacer(Modifier.height(14.dp))
                QButton(
                    text = "开启蓝牙（系统弹窗）",
                    onClick = {
                        try {
                            enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                        } catch (_: Exception) {
                            try {
                                ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {
                                controller.toast("无法打开蓝牙设置")
                            }
                        }
                    },
                    icon = "bluetooth",
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp
                )
                QButton(
                    text = "重新检测",
                    onClick = {
                        btOn = controller.scanner.isBluetoothEnabled()
                        if (btOn) controller.startScan() else controller.toast("蓝牙仍未开启")
                    },
                    icon = "refresh",
                    kind = QButtonKind.SECONDARY,
                    modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                    height = 46.dp
                )
            } else {
                val heroBrush = if (p.dark) {
                    Brush.linearGradient(listOf(p.cardAlt, Color(0xFF14282A)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFFEDF5FF), Color(0xFFE7F6F4)))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(heroBrush)
                        .border(1.dp, p.primary.copy(alpha = 0.10f), RoundedCornerShape(14.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanRadar(scanning = scanning, tint = p.primary, bg = if (p.dark) p.card else Color.White.copy(alpha = 0.72f))
                    Column(modifier = Modifier.weight(1f).padding(start = 13.dp)) {
                        QText(
                            text = if (scanning) "正在扫描附近设备…" else "扫描已停止",
                            size = 15.5.sp,
                            weight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        QText(
                            text = if (scanning) "已扫描 " + elapsed + " 秒" else "发现 " + results.size + " 台设备 · 可重新开始扫描",
                            size = 12.sp,
                            color = p.sub,
                            modifier = Modifier.padding(top = 2.dp),
                            maxLines = 2,
                            lineHeight = 16.sp
                        )
                    }
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .clickable { if (scanning) controller.stopScan() else controller.startScan() }
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        QText(if (scanning) "停止" else "重新扫描", size = 12.5.sp, color = p.primary, weight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QChip("全部", typeFilter == TYPE_ALL, { typeFilter = TYPE_ALL })
                    QChip("经典 SPP", typeFilter == TYPE_SPP, { typeFilter = TYPE_SPP })
                    QChip("BLE UART", typeFilter == TYPE_BLE, { typeFilter = TYPE_BLE })
                    QChip("已配对", typeFilter == TYPE_PAIRED, { typeFilter = TYPE_PAIRED })
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QText(summary, size = 11.5.sp, color = p.faint, maxLines = 2, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    QInlineButton("高级过滤", onClick = { showFilterSheet = true }, size = 11.5.sp)
                }

                controller.scanError?.let { err ->
                    QNotice(err, kind = QNoticeKind.RED, modifier = Modifier.padding(bottom = 8.dp))
                }

                val extraActive = !noExtraFilter
                if (namedVisible.isNotEmpty() || (noExtraFilter && unnamedVisible.isNotEmpty())) {
                    val countText = "发现 " + namedVisible.size + " 台设备" + if (noExtraFilter && unnamedVisible.isNotEmpty()) " · 另有 " + unnamedVisible.size + " 台未命名" else ""
                    QText(
                        text = countText,
                        size = 12.5.sp,
                        color = p.sub,
                        weight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 8.dp)
                    )
                    QGroupCard {
                        namedVisible.forEachIndexed { index, d ->
                            if (index > 0) QSettingDivider(inset = 62.dp)
                            ScanDeviceRow(device = d, onClick = { openProfile(d) })
                        }
                        if (noExtraFilter && unnamedVisible.isNotEmpty()) {
                            if (namedVisible.isNotEmpty()) QSettingDivider(inset = 62.dp)
                            ScanUnnamedFoldRow(count = unnamedVisible.size, expanded = showUnnamed, onToggle = { showUnnamed = !showUnnamed })
                            if (showUnnamed) {
                                unnamedVisible.forEach { d ->
                                    QSettingDivider(inset = 62.dp)
                                    ScanDeviceRow(device = d, onClick = { openProfile(d) })
                                }
                            }
                        }
                    }
                } else if (results.isNotEmpty() && namedVisible.isEmpty()) {
                    QCard(radius = 16.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.surface3),
                                contentAlignment = Alignment.Center
                            ) {
                                QIcon("filter", 28.dp, p.sub)
                            }
                            QText("没有符合条件的设备", size = 14.5.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center)
                            QButton(
                                text = "清除过滤",
                                onClick = clearAllFilters,
                                kind = QButtonKind.SECONDARY,
                                modifier = Modifier.padding(top = 10.dp),
                                height = 34.dp,
                                size = 12.sp
                            )
                        }
                    }
                } else if (results.isEmpty() && scanning) {
                    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            QIcon("scan", 18.dp, p.sub)
                            QText("正在搜索附近设备，发现后会显示在这里…", size = 12.5.sp, color = p.sub, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                } else if (results.isEmpty() && !scanning) {
                    ScanEmptyCard(
                        icon = "radar-none",
                        iconTint = p.sub,
                        iconBg = p.surface3,
                        title = "没有发现设备",
                        desc = null
                    )
                    Spacer(Modifier.height(12.dp))
                    QGroupCard {
                        ScanTipRow(1, "设备已上电，1 米以内", showDivider = false)
                        ScanTipRow(2, "经典蓝牙先在系统设置配对", showDivider = true)
                        ScanTipRow(3, "BLE 处于广播状态；非 NUS 需 Service UUID", showDivider = true)
                    }
                    QButton(
                        text = "重新扫描",
                        onClick = {
                            btOn = controller.scanner.isBluetoothEnabled()
                            if (btOn) controller.startScan()
                        },
                        icon = "refresh",
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        height = 46.dp
                    )
                    QButton(
                        text = "手动输入 MAC / UUID 连接",
                        onClick = { controller.navigate(Screen.DeviceProfileScreen()) },
                        icon = "link",
                        kind = QButtonKind.SECONDARY,
                        modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                        height = 46.dp
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        var tName by remember { mutableStateOf(fName) }
        var tMac by remember { mutableStateOf(fMac) }
        var tUuid by remember { mutableStateOf(fUuid) }
        QSheet(
            title = "扫描过滤",
            desc = "多个条件同时生效，留空不过滤",
            onDismiss = { showFilterSheet = false }
        ) {
            QField(
                value = tName,
                onValueChange = { tName = it },
                label = "设备名称包含",
                placeholder = "例如 HC-05 或 NUS"
            )
            QField(
                value = tMac,
                onValueChange = { tMac = it },
                label = "MAC 地址前缀",
                placeholder = "例如 98:D3:31",
                mono = true,
                modifier = Modifier.padding(top = 8.dp)
            )
            QField(
                value = tUuid,
                onValueChange = { tUuid = it },
                label = "服务 UUID / 短 UUID",
                placeholder = "例如 6E400001 或 FFE0",
                mono = true,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QButton(
                    text = "重置",
                    onClick = {
                        tName = ""
                        tMac = ""
                        tUuid = ""
                        clearAllFilters()
                        controller.toast("过滤条件已重置")
                    },
                    kind = QButtonKind.SECONDARY,
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
                QButton(
                    text = "应用过滤",
                    onClick = {
                        fName = tName.trim().lowercase()
                        fMac = tMac.trim().lowercase().replace('-', ':')
                        fUuid = tUuid.trim().lowercase()
                        showFilterSheet = false
                        controller.toast("过滤条件已应用")
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    }
}

@Composable
private fun ScanRadar(scanning: Boolean, tint: Color, bg: Color) {
    val transition = rememberInfiniteTransition(label = "scan-radar")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "scan-radar-p"
    )
    Box(
        modifier = Modifier.size(58.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (scanning) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = size.minDimension / 2f
                listOf(progress, (progress + 0.5f) % 1f).forEach { t ->
                    drawCircle(
                        color = tint.copy(alpha = (1f - t) * 0.34f),
                        radius = r * (0.42f + 0.56f * t),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        } else {
            Box(modifier = Modifier.size(46.dp).clip(CircleShape).border(1.dp, tint.copy(alpha = 0.18f), CircleShape))
        }
        QIcon("bluetooth", 26.dp, tint)
    }
}

@Composable
private fun ScanEmptyCard(
    icon: String,
    iconTint: Color,
    iconBg: Color,
    title: String,
    desc: String?
) {
    val p = LocalPalette.current
    QCard(radius = 16.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 26.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                QIcon(icon, 28.dp, iconTint)
            }
            QText(title, size = 16.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
            if (!desc.isNullOrBlank()) {
                QText(
                    text = desc,
                    size = 12.5.sp,
                    color = p.sub,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun ScanTipRow(no: Int, text: String, showDivider: Boolean) {
    val p = LocalPalette.current
    Column {
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(p.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                QText(no.toString(), size = 11.sp, color = p.primary, weight = FontWeight.Bold, mono = true)
            }
            QText(text, size = 12.5.sp, color = p.sub, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
private fun ScanSignalBars(rssi: Int?) {
    val p = LocalPalette.current
    val active = when {
        rssi == null -> 1
        rssi >= -60 -> 4
        rssi >= -70 -> 3
        rssi >= -80 -> 2
        else -> 1
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val heights = listOf(4.dp, 7.dp, 10.dp, 13.dp)
        heights.forEachIndexed { index, h ->
            Box(
                modifier = Modifier.width(3.dp).height(h).clip(RoundedCornerShape(1.dp))
                    .background(if (index < active) p.sub else p.border)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScanDeviceRow(device: ScannedDevice, onClick: () -> Unit) {
    val p = LocalPalette.current
    val ble = device.linkType == LinkType.BLE
    val hasNus = device.serviceUuids.any { it.startsWith("6E400001", ignoreCase = true) }
    val shortCustom = device.serviceUuids.firstOrNull {
        !it.startsWith("6E400001", ignoreCase = true) && !it.startsWith("00001101", ignoreCase = true) && !it.equals("0000FFE0-0000-1000-8000-00805F9B34FB", ignoreCase = true)
    }
    val status = when {
        device.bonded && (device.hasNus || ble) -> "已配对" + if (device.hasNus) " · NUS" else ""
        device.bonded -> "已配对"
        ble && hasNus -> "可直连 · NUS"
        ble && shortCustom != null -> "未配对 · 自定义 " + shortCustom.substring(0, minOf(8, shortCustom.length)).uppercase()
        ble && device.hasNus -> "未配对 · 自定义 FFE0"
        ble -> "未配对"
        else -> "需系统配对"
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(if (ble) p.tealSoft else p.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            QIcon(if (ble) "ble" else "bluetooth", 22.dp, if (ble) p.teal else p.primary)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
            QText(device.displayName, size = 14.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
            FlowRow(modifier = Modifier.padding(top = 2.dp)) {
                QText(device.mac, size = 11.5.sp, color = p.sub, mono = true, maxLines = 1)
                QText(" · " + status, size = 11.5.sp, color = p.sub)
            }
        }
        Column(modifier = Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScanSignalBars(device.rssi)
                QText(
                    text = device.rssi?.let { it.toString() } ?: "—",
                    size = 11.5.sp,
                    color = p.sub,
                    mono = true,
                    modifier = Modifier.padding(start = 5.dp),
                    maxLines = 1
                )
            }
            QText("dBm", size = 10.5.sp, color = p.faint, mono = true, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun ScanUnnamedFoldRow(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(p.surface3),
            contentAlignment = Alignment.Center
        ) {
            QIcon("help", 22.dp, p.sub)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QText("未命名设备", size = 14.5.sp, color = p.sub, weight = FontWeight.SemiBold)
                QText(count.toString() + " 台", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(start = 6.dp))
            }
            QText(if (expanded) "点击收起" else "已折叠", size = 11.5.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
        }
        QIcon(if (expanded) "chevron-up" else "chevron-down", 18.dp, p.faint)
    }
}
