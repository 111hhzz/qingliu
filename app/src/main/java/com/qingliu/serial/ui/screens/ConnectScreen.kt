package com.qingliu.serial.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.Fmt
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.Permissions
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineNumber
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSettingRow
import com.qingliu.serial.ui.QSwitch
import com.qingliu.serial.ui.QText

@SuppressLint("MissingPermission")
private fun isBondedDevice(ctx: Context, mac: String): Boolean {
    return try {
        if (mac.isBlank() || !Permissions.hasBluetooth(ctx)) return false
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return false
        @Suppress("DEPRECATION")
        val bonded = adapter.bondedDevices ?: return false
        bonded.any { it.address.equals(mac, ignoreCase = true) }
    } catch (e: Exception) {
        false
    }
}

private fun isMacValid(mac: String): Boolean {
    val s = mac.trim().uppercase()
    if (s.length != 17) return false
    return s.split(':').size == 6 && s.split(':').all { part -> part.length == 2 && part.all { ch -> ch in '0'..'9' || ch in 'A'..'F' } }
}

@Composable
fun ConnectScreen(controller: AppController, req: Screen.Connect) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val devices by controller.repo.devices.collectAsState()
    val state by controller.connection.state.collectAsState()
    val favorites by controller.settingsStore.favorites.collectAsState()

    val base: DeviceProfile? = remember(req) {
        if (req.deviceId > 0) {
            controller.repo.findDeviceById(req.deviceId) ?: buildFromReq(controller, req)
        } else if (req.mac.isNotBlank()) {
            buildFromReq(controller, req)
        } else {
            val st = controller.connection.state.value
            if (st is ConnectionState.Connected) {
                val saved = controller.repo.findDevice(st.profile.mac, st.profile.linkType)
                saved ?: st.profile
            } else {
                controller.repo.devices.value.firstOrNull()
            }
        }
    }

    if (base == null) {
        QScreen(title = "连接设备", onBack = { controller.back() }) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 18.dp)
            ) {
                QCard {
                    QText("还没有可连接的设备", size = 15.sp, weight = FontWeight.SemiBold)
                    QText("扫描附近蓝牙设备，或手动建立设备档案后再连接。", size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QButton("扫描附近设备", icon = "scan", onClick = { controller.navigate(Screen.Scan) }, modifier = Modifier.weight(1f), height = 42.dp, size = 13.sp)
                        QButton("手动添加", icon = "plus", onClick = { controller.navigate(Screen.DeviceProfileScreen()) }, modifier = Modifier.weight(1f), height = 42.dp, size = 13.sp, kind = QButtonKind.SECONDARY)
                    }
                }
            }
        }
        return
    }

    val key = base.id.toString() + "|" + base.mac + "|" + req.deviceId + "|" + (req.linkType?.name ?: "")
    var profile by remember(key) { mutableStateOf(base) }
    var saveProfile by remember(key) { mutableStateOf(true) }
    var autoEnter by remember(key) { mutableStateOf(true) }
    val bonded = req.bonded ?: remember(profile.mac) { isBondedDevice(ctx, profile.mac) }
    val isBle = profile.linkType == LinkType.BLE
    val connected = state is ConnectionState.Connected &&
        (state as ConnectionState.Connected).profile.mac.equals(profile.mac, ignoreCase = true) &&
        (state as ConnectionState.Connected).profile.linkType == profile.linkType
    val connecting = (state is ConnectionState.Connecting && (state as ConnectionState.Connecting).profile.mac.equals(profile.mac, ignoreCase = true)) ||
        (state is ConnectionState.Reconnecting && (state as ConnectionState.Reconnecting).profile.mac.equals(profile.mac, ignoreCase = true))
    val fav = profile.mac.uppercase() in favorites
    val iconTint = if (isBle) p.teal else p.primary
    val iconBg = if (isBle) p.tealSoft else p.primarySoft
    val lastText = if (profile.lastConnectedAt > 0) Fmt.relative(profile.lastConnectedAt) else "尚未连接"
    val writeSub = if (profile.writeWithResponse) "设备逐包回执（默认）" else "更高吞吐，无逐包回执"

    val doConnect: () -> Unit = {
        val mac = profile.mac.trim().uppercase()
        val name = profile.name.trim().ifBlank { "未命名设备" }
        if (!isMacValid(mac)) {
            controller.toast("MAC 地址格式有误，应为 6 组两位十六进制")
        } else if (!isBle && profile.sppUuid.isBlank()) {
            controller.toast("SPP 服务 UUID 不能为空")
        } else if (isBle && (profile.bleServiceUuid.isBlank() || profile.bleRxUuid.isBlank() || profile.bleTxUuid.isBlank())) {
            controller.toast("BLE 的 Service / RX / TX UUID 均不能为空")
        } else {
            val clean = profile.copy(
                name = name,
                mac = mac,
                connectTimeoutSec = profile.connectTimeoutSec.coerceIn(2, 60),
                bleMtu = profile.bleMtu.coerceIn(23, 517),
                lastConnectedAt = if (profile.id > 0) profile.lastConnectedAt else 0
            )
            if (saveProfile) {
                controller.saveDeviceAndConnect(clean, autoEnter)
            } else {
                controller.connect(clean.copy(id = 0), autoEnter)
            }
        }
    }

    QScreen(
        title = "连接设备",
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "book",
                onClick = {
                    if (profile.id > 0) controller.navigate(Screen.DeviceProfileScreen(deviceId = profile.id))
                    else controller.navigate(Screen.DeviceProfileScreen(prefillMac = profile.mac, prefillName = profile.name, prefillLink = profile.linkType))
                },
                size = 36.dp,
                iconSize = 19.dp,
                tint = p.text,
                bg = Color.Transparent,
                borderColor = null,
                description = "打开设备档案"
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    if (connecting) {
                        QNotice(
                            text = "正在连接… " + (if (isBle) "发现服务 → 订阅通知 → 协商 MTU" else "建立 RFCOMM 通道"),
                            kind = QNoticeKind.BLUE,
                            icon = "link",
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    QButton(
                        text = when {
                            connecting -> if (isBle) "正在连接并发现服务…" else "正在连接…"
                            !bonded -> "配对并连接"
                            isBle -> "连接 BLE 并进入终端"
                            else -> "连接并进入终端"
                        },
                        icon = "link",
                        enabled = !connecting,
                        onClick = doConnect,
                        modifier = Modifier.fillMaxWidth(),
                        height = 50.dp,
                        size = 15.5.sp
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 18.dp)
        ) {
            if (!bonded) {
                QNotice(
                    text = "该设备尚未配对。连接时由系统弹窗完成配对。",
                    kind = QNoticeKind.AMBER,
                    icon = "info",
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            // 设备头卡
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                    .background(p.card).border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    QIcon(if (isBle) "ble" else "bluetooth", 22.dp, iconTint)
                }
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QText(profile.name.ifBlank { "未命名设备" }, size = 15.5.sp, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        val badgeText = if (connected) "已连接" else if (bonded) "已配对" else "未配对"
                        val badgeColor = if (connected) p.primary else if (bonded) p.green else p.amber
                        val badgeBg = if (connected) p.primarySoft else if (bonded) p.greenSoft else p.amberSoft
                        Box(
                            modifier = Modifier.padding(start = 7.dp).clip(RoundedCornerShape(6.dp)).background(badgeBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (connected || bonded) {
                                    QIcon("check", 10.dp, badgeColor)
                                    Spacer(Modifier.width(2.dp))
                                }
                                QText(badgeText, size = 10.sp, color = badgeColor, weight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    Row(modifier = Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        QText(profile.mac.ifBlank { "未填写 MAC" }, size = 11.5.sp, color = p.sub, mono = true, maxLines = 1)
                        Box(Modifier.padding(horizontal = 6.dp).size(2.dp).clip(RoundedCornerShape(1.dp)).background(p.faint))
                        QText(lastText, size = 11.5.sp, color = p.sub, maxLines = 1)
                    }
                }
                QIconButton(
                    icon = if (fav) "star-filled" else "star",
                    onClick = {
                        if (profile.mac.isBlank()) {
                            controller.toast("请先填写 MAC 地址")
                        } else {
                            val on = controller.settingsStore.toggleFavorite(profile.mac)
                            controller.toast(if (on) "已收藏为常用设备" else "已取消收藏")
                        }
                    },
                    size = 36.dp,
                    iconSize = 19.dp,
                    tint = if (fav) p.amber else p.faint,
                    bg = Color.Transparent,
                    borderColor = null,
                    description = if (fav) "取消收藏" else "收藏设备"
                )
            }

            QSectionLabel("链路类型")
            QSegmented(
                options = listOf(LinkType.SPP, LinkType.BLE),
                selected = profile.linkType,
                label = { it.label },
                icon = { if (it == LinkType.BLE) "ble" else "bluetooth" },
                onSelect = { lt -> if (lt != profile.linkType) profile = profile.copy(linkType = lt) },
                modifier = Modifier.fillMaxWidth()
            )

            if (!isBle) {
                Box(modifier = Modifier.padding(top = 12.dp)) {
                    QGroupCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                QText("RFCOMM 服务 UUID", size = 13.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                QText(
                                    "恢复默认",
                                    size = 11.5.sp,
                                    color = p.primary,
                                    weight = FontWeight.SemiBold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            profile = profile.copy(sppUuid = DeviceProfile.DEFAULT_SPP_UUID)
                                            controller.toast("已恢复默认 SPP UUID")
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                            QField(
                                value = profile.sppUuid,
                                onValueChange = { profile = profile.copy(sppUuid = it) },
                                mono = true,
                                singleLine = false,
                                placeholder = DeviceProfile.DEFAULT_SPP_UUID,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                        }
                    }
                }
                Box(modifier = Modifier.padding(top = 10.dp)) {
                    QGroupCard {
                        QSettingRow(
                            icon = "timer",
                            iconTint = p.primary,
                            iconBg = p.primarySoft,
                            title = "连接超时",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QInlineNumber(
                                        value = profile.connectTimeoutSec.toString(),
                                        onValueChange = { t -> profile = profile.copy(connectTimeoutSec = t.toIntOrNull() ?: 0) },
                                        width = 52.dp
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    QText("秒", size = 11.sp, color = p.faint)
                                }
                            }
                        )
                        QSettingDivider()
                        QSettingRow(
                            icon = "refresh",
                            iconTint = p.teal,
                            iconBg = p.tealSoft,
                            title = "断线自动重连",
                            subtitle = "最多 3 次 · 不重发指令",
                            trailing = { QSwitch(checked = profile.autoReconnect, onCheckedChange = { profile = profile.copy(autoReconnect = it) }) }
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.padding(top = 12.dp)) {
                    QGroupCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                QText("GATT 串口配置", size = 13.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                QText(
                                    "填入 NUS 默认",
                                    size = 11.5.sp,
                                    color = p.primary,
                                    weight = FontWeight.SemiBold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            profile = profile.copy(
                                                bleServiceUuid = DeviceProfile.NUS_SERVICE,
                                                bleRxUuid = DeviceProfile.NUS_RX,
                                                bleTxUuid = DeviceProfile.NUS_TX
                                            )
                                            controller.toast("已填入 Nordic UART Service 默认 UUID")
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                            QField(
                                value = profile.bleServiceUuid,
                                onValueChange = { profile = profile.copy(bleServiceUuid = it) },
                                label = "Service UUID",
                                placeholder = DeviceProfile.NUS_SERVICE,
                                mono = true,
                                singleLine = false,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                            QField(
                                value = profile.bleRxUuid,
                                onValueChange = { profile = profile.copy(bleRxUuid = it) },
                                label = "RX · 写入特征（手机 → 设备）",
                                placeholder = DeviceProfile.NUS_RX,
                                mono = true,
                                singleLine = false,
                                modifier = Modifier.fillMaxWidth().padding(top = 9.dp)
                            )
                            QField(
                                value = profile.bleTxUuid,
                                onValueChange = { profile = profile.copy(bleTxUuid = it) },
                                label = "TX · 通知特征（设备 → 手机）",
                                placeholder = DeviceProfile.NUS_TX,
                                mono = true,
                                singleLine = false,
                                modifier = Modifier.fillMaxWidth().padding(top = 9.dp)
                            )
                        }
                    }
                }
                Box(modifier = Modifier.padding(top = 10.dp)) {
                    QGroupCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 13.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(p.tealSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    QIcon("send", 18.dp, p.teal)
                                }
                                Column(modifier = Modifier.padding(start = 12.dp)) {
                                    QText("写入方式", size = 14.5.sp, weight = FontWeight.SemiBold)
                                    QText(writeSub, size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                            QSegmented(
                                options = listOf(true, false),
                                selected = profile.writeWithResponse,
                                label = { if (it) "With Response" else "Without Response" },
                                onSelect = { profile = profile.copy(writeWithResponse = it) },
                                compact = true,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                            )
                        }
                        QSettingDivider()
                        QSettingRow(
                            icon = "layers",
                            iconTint = p.violet,
                            iconBg = p.violetSoft,
                            title = "请求 MTU",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QInlineNumber(
                                        value = profile.bleMtu.toString(),
                                        onValueChange = { t -> profile = profile.copy(bleMtu = t.toIntOrNull() ?: 0) },
                                        width = 54.dp
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    QText("B", size = 11.sp, color = p.faint)
                                }
                            }
                        )
                        QSettingDivider()
                        QSettingRow(
                            icon = "refresh",
                            iconTint = p.primary,
                            iconBg = p.primarySoft,
                            title = "断线自动重连",
                            trailing = { QSwitch(checked = profile.autoReconnect, onCheckedChange = { profile = profile.copy(autoReconnect = it) }) }
                        )
                    }
                }
            }

            QSectionLabel("连接选项")
            QGroupCard {
                QSettingRow(
                    icon = "save",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "保存为设备档案",
                    subtitle = if (profile.id > 0) "更新已有档案" else "新设备写入本地档案",
                    trailing = { QSwitch(checked = saveProfile, onCheckedChange = { saveProfile = it }) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "terminal",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "连接后自动进入终端",
                    trailing = { QSwitch(checked = autoEnter, onCheckedChange = { autoEnter = it }) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "连接后自动发送指令",
                    trailingText = "始终关闭",
                    trailingColor = p.faint
                )
            }

            if (isBle) {
                QText(
                    text = "MTU 可设 23–517 B，实际协商值由设备决定，写入分片按协商结果自动计算。",
                    size = 11.sp,
                    color = p.faint,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp)
                )
            } else {
                QText(
                    text = "连接超时可设 2–60 秒；默认使用标准 SPP UUID 00001101-0000-1000-8000-00805F9B34FB。",
                    size = 11.sp,
                    color = p.faint,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun buildFromReq(controller: AppController, req: Screen.Connect): DeviceProfile {
    val link = req.linkType ?: LinkType.SPP
    val existing = controller.repo.findDevice(req.mac, link)
    if (existing != null) return existing
    return DeviceProfile(
        id = 0,
        name = req.name.ifBlank { req.mac.uppercase() },
        mac = req.mac.uppercase(),
        linkType = link
    )
}
