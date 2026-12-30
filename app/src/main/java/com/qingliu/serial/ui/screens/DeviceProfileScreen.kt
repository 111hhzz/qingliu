package com.qingliu.serial.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.DisplayEncoding
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ProtocolMode
import com.qingliu.serial.core.model.Session
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.Fmt
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QChip
import com.qingliu.serial.ui.QDialog
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineButton
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QSelectOption
import com.qingliu.serial.ui.QSelectSheet
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSettingRow
import com.qingliu.serial.ui.QSheet
import com.qingliu.serial.ui.QSwitch
import com.qingliu.serial.ui.QTag
import com.qingliu.serial.ui.QText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun endingLabel(e: LineEnding): String = when (e) {
    LineEnding.NONE -> "无"
    LineEnding.LF -> "\\n"
    LineEnding.CRLF -> "\\r\\n"
    LineEnding.CR -> "\\r"
}

private fun endingDesc(e: LineEnding): String = when (e) {
    LineEnding.NONE -> "不追加行结束符"
    LineEnding.LF -> "LF（0x0A）"
    LineEnding.CRLF -> "CRLF（0x0D 0x0A）"
    LineEnding.CR -> "CR（0x0D）"
}

private fun protocolDesc(m: ProtocolMode): String = when (m) {
    ProtocolMode.PASSTHROUGH -> "不改写任何字节"
    ProtocolMode.CHECKSUM -> "追加 CRC16 / CRC8 / XOR / 累加和"
    ProtocolMode.MODBUS -> "03 / 04 / 06 / 10 请求与解析"
}

private fun frameEndTitle(r: FrameEndRule): String = when (r) {
    FrameEndRule.SILENCE_60MS -> "静默 60 ms（推荐）"
    FrameEndRule.LINE_ENDING -> "行尾换行"
    FrameEndRule.FIXED_LENGTH -> "固定长度"
    FrameEndRule.CRC_HEADER -> "CRC / 帧头匹配"
}

private fun frameEndDesc(r: FrameEndRule): String = when (r) {
    FrameEndRule.SILENCE_60MS -> "最后 1 字节后静默 60 ms"
    FrameEndRule.LINE_ENDING -> "收到 \\n 或 \\r\\n 结束"
    FrameEndRule.FIXED_LENGTH -> "收满固定长度结束"
    FrameEndRule.CRC_HEADER -> "按帧头、长度与 CRC 判定"
}

private fun checksumTitle(a: ChecksumAlgo): String = if (a == ChecksumAlgo.NONE) "无" else a.label

private fun checksumDesc(a: ChecksumAlgo): String = when (a) {
    ChecksumAlgo.NONE -> "不追加校验字节"
    ChecksumAlgo.CRC16_MODBUS -> "多项式 0xA001，初值 0xFFFF，小端"
    ChecksumAlgo.CRC8 -> "CRC-8/ATM · poly 0x07，初值 0x00"
    ChecksumAlgo.XOR -> "逐字节异或"
    ChecksumAlgo.SUM -> "累加和（低 8 位）"
}

private fun sessionShortRange(s: Session): String {
    val hm = SimpleDateFormat("HH:mm", Locale.US)
    val start = hm.format(Date(s.startedAt))
    val end = if (s.endedAt > 0) hm.format(Date(s.endedAt)) else "进行中"
    return start + "–" + end
}

@Composable
fun DeviceProfileScreen(controller: AppController, screen: Screen.DeviceProfileScreen) {
    val p = LocalPalette.current
    val globalSettings by controller.settingsFlow.collectAsState()
    val state by controller.connection.state.collectAsState()
    val favorites by controller.settingsStore.favorites.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    val commands by controller.repo.commands.collectAsState()
    val existing = remember(screen.deviceId) {
        if (screen.deviceId > 0) controller.repo.findDeviceById(screen.deviceId) else null
    }

    var name by remember { mutableStateOf(existing?.name ?: screen.prefillName) }
    var mac by remember { mutableStateOf(existing?.mac ?: screen.prefillMac) }
    var linkType by remember { mutableStateOf(existing?.linkType ?: screen.prefillLink ?: LinkType.SPP) }
    var remark by remember { mutableStateOf(existing?.remark ?: "") }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    var monitorPoint by remember { mutableStateOf(existing?.monitorPoint ?: "") }
    var owner by remember { mutableStateOf(existing?.owner ?: "") }
    var hardware by remember { mutableStateOf(existing?.hardware ?: "") }
    var sppUuid by remember { mutableStateOf(existing?.sppUuid ?: DeviceProfile.DEFAULT_SPP_UUID) }
    var bleService by remember { mutableStateOf(existing?.bleServiceUuid ?: DeviceProfile.NUS_SERVICE) }
    var bleRx by remember { mutableStateOf(existing?.bleRxUuid ?: DeviceProfile.NUS_RX) }
    var bleTx by remember { mutableStateOf(existing?.bleTxUuid ?: DeviceProfile.NUS_TX) }
    var writeWithResponse by remember { mutableStateOf(existing?.writeWithResponse ?: true) }
    var timeoutText by remember { mutableStateOf((existing?.connectTimeoutSec ?: 8).toString()) }
    var autoReconnect by remember { mutableStateOf(existing?.autoReconnect ?: globalSettings.autoReconnect) }
    var defaultMode by remember { mutableStateOf(existing?.defaultInputMode ?: globalSettings.defaultInputMode) }
    var defaultEnding by remember { mutableStateOf(existing?.defaultEnding ?: LineEnding.CRLF) }
    var defaultProtocol by remember { mutableStateOf(existing?.defaultProtocol ?: ProtocolMode.PASSTHROUGH) }
    var defaultFrameEnd by remember { mutableStateOf(existing?.defaultFrameEnd ?: FrameEndRule.SILENCE_60MS) }
    var defaultChecksum by remember { mutableStateOf(existing?.defaultChecksum ?: globalSettings.defaultChecksum) }
    var previewBeforeSend by remember { mutableStateOf(existing?.previewBeforeSend ?: true) }

    var picker by remember { mutableStateOf<String?>(null) }
    var linkSheet by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    fun buildProfile(): DeviceProfile? {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            controller.toast("请填写设备名称")
            return null
        }
        val cleanMac = mac.trim().uppercase()
        if (!Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$").matches(cleanMac)) {
            controller.toast("MAC 地址格式应为 AA:BB:CC:DD:EE:FF")
            return null
        }
        val timeout = timeoutText.trim().toIntOrNull()
        if (timeout == null || timeout !in 2..60) {
            controller.toast("连接超时需为 2–60 的整数秒")
            return null
        }
        val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        if (linkType == LinkType.SPP) {
            if (!uuidRegex.matches(sppUuid.trim())) {
                controller.toast("SPP UUID 格式有误")
                return null
            }
        } else {
            if (!uuidRegex.matches(bleService.trim()) || !uuidRegex.matches(bleRx.trim()) || !uuidRegex.matches(bleTx.trim())) {
                controller.toast("BLE UUID 格式有误")
                return null
            }
        }
        return DeviceProfile(
            id = existing?.id ?: 0,
            name = trimmedName,
            mac = cleanMac,
            linkType = linkType,
            remark = remark.trim(),
            location = location.trim(),
            monitorPoint = monitorPoint.trim(),
            owner = owner.trim(),
            hardware = hardware.trim(),
            sppUuid = sppUuid.trim(),
            bleServiceUuid = bleService.trim(),
            bleRxUuid = bleRx.trim(),
            bleTxUuid = bleTx.trim(),
            writeWithResponse = writeWithResponse,
            connectTimeoutSec = timeout,
            autoReconnect = autoReconnect,
            defaultInputMode = defaultMode,
            defaultEncoding = globalSettings.defaultEncoding,
            defaultEnding = defaultEnding,
            defaultProtocol = defaultProtocol,
            defaultFrameEnd = defaultFrameEnd,
            defaultChecksum = defaultChecksum,
            previewBeforeSend = previewBeforeSend,
            lastConnectedAt = existing?.lastConnectedAt ?: 0
        )
    }

    val connectedToThis = existing != null && state is ConnectionState.Connected && (state as ConnectionState.Connected).profile.id == existing.id
    val favKey = mac.trim().uppercase()
    val favOn = existing != null && favKey in favorites

    val recentSessions = remember(existing?.id, sessions.size, sessions.firstOrNull()?.txCount) {
        if (existing == null) emptyList() else sessions.filter { it.deviceId == existing.id }.sortedByDescending { it.startedAt }.take(2)
    }
    val lastTx: Pair<Session, FrameRecord>? = remember(existing?.id, sessions.size, recentSessions.firstOrNull()?.txCount) {
        if (existing == null) null else {
            var found: Pair<Session, FrameRecord>? = null
            val list = controller.repo.sessions.value.filter { it.deviceId == existing.id }.sortedByDescending { it.startedAt }.take(4)
            for (s in list) {
                val frames = controller.repo.framesForSession(s.id).filter { it.direction == "TX" && !it.error }
                val last = frames.lastOrNull()
                if (last != null) {
                    found = s to last
                    break
                }
            }
            found
        }
    }

    QScreen(
        title = "设备档案",
        subtitle = if (existing == null) "新建设备" else null,
        onBack = { controller.back() },
        actions = {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                    val profile = buildProfile() ?: return@clickable
                    controller.repo.saveDevice(profile)
                    controller.toast("已保存")
                    controller.back()
                }.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                QText("保存", size = 14.5.sp, color = p.primary, weight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp)
        ) {
            // 顶部设备头卡
            QCard(radius = 16.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    val ble = linkType == LinkType.BLE
                    Box(
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(if (ble) p.tealSoft else p.primarySoft),
                        contentAlignment = Alignment.Center
                    ) {
                        QIcon(if (ble) "ble" else "bluetooth", 24.dp, if (ble) p.teal else p.primary)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            QText(
                                text = name.ifBlank { "未命名设备" },
                                size = 17.sp,
                                weight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (connectedToThis) {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(p.greenSoft)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(p.green))
                                    QText("已连接", size = 10.5.sp, color = p.green, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
                                }
                            }
                            QTag(
                                linkType.label,
                                if (ble) p.teal else p.primary,
                                if (ble) p.tealSoft else p.primarySoft,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        QText(
                            text = mac.ifBlank { "未设置 MAC" },
                            size = 11.5.sp,
                            color = p.sub,
                            mono = true,
                            maxLines = 2,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    QIconButton(
                        icon = if (favOn) "star-filled" else "star",
                        onClick = {
                            if (favKey.length < 17) {
                                controller.toast("请先填写 MAC 地址")
                            } else {
                                val on = controller.settingsStore.toggleFavorite(favKey)
                                controller.toast(if (on) "已收藏" else "已取消收藏")
                            }
                        },
                        size = 34.dp,
                        iconSize = 19.dp,
                        tint = if (favOn) p.amber else p.faint,
                        bg = Color.Transparent,
                        borderColor = null,
                        description = if (favOn) "取消收藏" else "收藏设备"
                    )
                }
            }

            // 基本信息
            QSectionLabel("基本信息")
            QGroupCard {
                ProfileInputRow(
                    icon = "tag", tint = p.primary, bg = p.primarySoft,
                    title = "设备名称", value = name, onChange = { name = it }, placeholder = "如 采样泵控制器", maxLen = 24
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "hash", tint = p.primary, bg = p.primarySoft,
                    title = "MAC 地址", value = mac, mono = true, placeholder = "AA:BB:CC:DD:EE:FF",
                    onChange = { value -> mac = value.uppercase().filter { it.isDigit() || it in 'A'..'F' || it == ':' }.take(17) },
                    maxLen = 17
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "edit", tint = p.sub, bg = p.surface3,
                    title = "备注", value = remark, onChange = { remark = it }, placeholder = "如 Modbus 从站 1", maxLen = 60
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "map-pin", tint = p.teal, bg = p.tealSoft,
                    title = "安装位置", value = location, onChange = { location = it }, placeholder = "可选", maxLen = 30
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "droplet", tint = p.teal, bg = p.tealSoft,
                    title = "监测点", value = monitorPoint, onChange = { monitorPoint = it }, placeholder = "可选", maxLen = 30
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "user", tint = p.violet, bg = p.violetSoft,
                    title = "负责人", value = owner, onChange = { owner = it }, placeholder = "可选", maxLen = 20
                )
                QSettingDivider()
                ProfileInputRow(
                    icon = "cpu", tint = p.amber, bg = p.amberSoft,
                    title = "硬件版本", value = hardware, onChange = { hardware = it }, placeholder = "如 v2.3 · 固件 1.7", maxLen = 30
                )
            }

            // 通信默认值
            QSectionLabel("通信默认值")
            QGroupCard {
                QSettingRow(
                    icon = "link", iconTint = p.primary, iconBg = p.primarySoft,
                    title = "链路与 UUID", trailingText = linkType.label, showChevron = true,
                    onClick = { linkSheet = true }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "hash", iconTint = p.primary, iconBg = p.primarySoft,
                    title = "默认输入模式", trailingText = defaultMode.label, showChevron = true,
                    onClick = { picker = "inputMode" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "eye", iconTint = p.teal, iconBg = p.tealSoft,
                    title = "接收显示编码", trailingText = globalSettings.displayEncoding.label, showChevron = true,
                    onClick = { picker = "displayEncoding" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "list", iconTint = p.sub, iconBg = p.surface3,
                    title = "默认换行符（文本）", trailingText = endingLabel(defaultEnding), showChevron = true,
                    onClick = { picker = "ending" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "cpu", iconTint = p.amber, iconBg = p.amberSoft,
                    title = "协议模式", trailingText = defaultProtocol.label, showChevron = true,
                    onClick = { picker = "protocol" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "filter", iconTint = p.teal, iconBg = p.tealSoft,
                    title = "帧结束判定", trailingText = defaultFrameEnd.label, showChevron = true,
                    onClick = { picker = "frameEnd" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield-check", iconTint = p.violet, iconBg = p.violetSoft,
                    title = "默认追加校验", trailingText = checksumTitle(defaultChecksum), showChevron = true,
                    onClick = { picker = "checksum" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "refresh", iconTint = p.teal, iconBg = p.tealSoft,
                    title = "断线自动重连", subtitle = "不自动重发指令",
                    trailing = { QSwitch(checked = autoReconnect, onCheckedChange = { autoReconnect = it }) }
                )
            }

            // 快捷命令与安全
            QSectionLabel("快捷命令与安全")
            QGroupCard {
                QSettingRow(
                    icon = "zap", iconTint = p.primary, iconBg = p.primarySoft,
                    title = "快捷命令组", trailingText = commands.size.toString() + " 条", showChevron = true,
                    onClick = { controller.navigate(Screen.Commands) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "eye", iconTint = p.teal, iconBg = p.tealSoft,
                    title = "发送前预览",
                    trailing = { QSwitch(checked = previewBeforeSend, onCheckedChange = { previewBeforeSend = it }) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield", iconTint = p.danger, iconBg = p.dangerSoft,
                    title = "高风险二次确认", subtitle = "每次按住确认，不可加入自动任务",
                    trailingText = "始终开启", trailingColor = p.danger, trailingIcon = "lock", trailingIconTint = p.danger
                )
            }

            // 最近会话
            QSectionLabel("最近会话")
            QGroupCard {
                if (recentSessions.isEmpty()) {
                    QSettingRow(
                        icon = "history", iconTint = p.faint, iconBg = p.surface3,
                        title = "暂无会话记录", subtitle = "连接该设备后会自动记录收发会话"
                    )
                } else {
                    recentSessions.forEachIndexed { index, s ->
                        if (index > 0) QSettingDivider()
                        QSettingRow(
                            icon = "history", iconTint = p.teal, iconBg = p.tealSoft,
                            title = s.id + " · " + sessionShortRange(s),
                            subtitle = (s.txCount + s.rxCount).toString() + " 帧" +
                                (if (s.operator.isNotBlank()) " · 操作人 " + s.operator else "") +
                                (if (s.site.isNotBlank()) " · " + s.site else ""),
                            showChevron = true,
                            trailing = {
                                if (s.isRunning) {
                                    Row(
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(p.greenSoft)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(p.green))
                                        QText("进行中", size = 10.5.sp, color = p.green, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
                                    }
                                }
                            },
                            onClick = { controller.navigate(Screen.SessionDetail(s.id)) }
                        )
                    }
                }
                QSettingDivider()
                QSettingRow(
                    icon = "gauge", iconTint = p.primary, iconBg = p.primarySoft,
                    title = "最近成功指令",
                    subtitle = if (lastTx != null) {
                        lastTx.second.note.ifBlank { "TX 指令" } + " · " + Fmt.clock(lastTx.second.timestamp)
                    } else "暂无已发送的指令记录",
                    trailingText = lastTx?.second?.bytesHex?.let { if (it.length > 23) it.take(23) + "…" else it },
                    trailingColor = p.text
                )
            }

            // 危险操作
            QSectionLabel("危险操作")
            QGroupCard {
                QSettingRow(
                    icon = "trash", iconTint = p.danger, iconBg = p.dangerSoft,
                    title = "删除设备档案", titleColor = p.danger, showChevron = true,
                    onClick = {
                        if (existing != null) showDelete = true
                        else controller.toast("新设备尚未保存，无需删除")
                    }
                )
            }

            if (existing != null && connectedToThis) {
                QButton(
                    text = "进入终端",
                    onClick = { controller.navigate(Screen.Terminal) },
                    icon = "terminal",
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    height = 48.dp
                )
            } else {
                QButton(
                    text = "保存并连接",
                    onClick = {
                        val profile = buildProfile() ?: return@QButton
                        controller.saveDeviceAndConnect(profile)
                    },
                    icon = "plug",
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    height = 48.dp
                )
            }
            QText(
                text = "保存并连接会先保存档案，再建立蓝牙连接并进入终端。",
                size = 11.sp,
                color = p.faint,
                modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp)
            )
        }
    }

    // ---------- 链路与 UUID 面板 ----------
    if (linkSheet) {
        QSheet(
            title = "链路与 UUID",
            desc = "连接设备时使用的链路、特征与超时",
            onDismiss = { linkSheet = false }
        ) {
            QSegmented(
                options = listOf(LinkType.SPP, LinkType.BLE),
                selected = linkType,
                label = { it.label },
                onSelect = { linkType = it },
                modifier = Modifier.fillMaxWidth(),
                icon = { if (it == LinkType.SPP) "bluetooth" else "ble" }
            )
            if (linkType == LinkType.SPP) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QText("RFCOMM 服务 UUID", size = 12.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    QInlineButton(
                        text = "恢复默认",
                        onClick = { sppUuid = DeviceProfile.DEFAULT_SPP_UUID },
                        size = 12.sp
                    )
                }
                QField(value = sppUuid, onValueChange = { sppUuid = it }, mono = true, textSize = 12.5.sp)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QText("GATT 串口配置", size = 12.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    QInlineButton(
                        text = "填入 NUS 默认",
                        onClick = {
                            bleService = DeviceProfile.NUS_SERVICE
                            bleRx = DeviceProfile.NUS_RX
                            bleTx = DeviceProfile.NUS_TX
                        },
                        size = 12.sp
                    )
                }
                QField(value = bleService, onValueChange = { bleService = it }, label = "Service UUID", mono = true, textSize = 12.5.sp)
                QField(value = bleRx, onValueChange = { bleRx = it }, label = "RX · 写入特征（手机 → 设备）", mono = true, textSize = 12.5.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                QField(value = bleTx, onValueChange = { bleTx = it }, label = "TX · 通知特征（设备 → 手机）", mono = true, textSize = 12.5.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                QSectionLabel("写入方式")
                QSegmented(
                    options = listOf(true, false),
                    selected = writeWithResponse,
                    label = { if (it) "With Response" else "Without Response" },
                    onSelect = { writeWithResponse = it },
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
                QText(
                    text = if (writeWithResponse) "设备逐包回执（默认）" else "不等待回执，吞吐更高但无重传保障",
                    size = 11.5.sp,
                    color = p.faint,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            QSectionLabel("连接选项")
            Row(verticalAlignment = Alignment.CenterVertically) {
                QText("连接超时", size = 14.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                QField(
                    value = timeoutText,
                    onValueChange = { v -> timeoutText = v.filter { it.isDigit() }.take(2) },
                    mono = true,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.width(72.dp)
                )
                QText("秒", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(start = 6.dp))
            }
            QText("允许范围 2–60 秒", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 6.dp))

            QButton(
                text = "完成",
                onClick = { linkSheet = false },
                modifier = Modifier.fillMaxWidth().padding(top = 15.dp),
                height = 46.dp
            )
        }
    }

    // ---------- 选择面板 ----------
    when (picker) {
        "inputMode" -> QSelectSheet<InputMode>(
            title = "默认输入模式",
            desc = "新会话的默认输入模式",
            options = listOf(
                QSelectOption(InputMode.HEX, "HEX", "十六进制字节"),
                QSelectOption(InputMode.TEXT, "文本", "按字符编码与行结束符发送")
            ),
            selected = defaultMode,
            onDismiss = { picker = null },
            onPick = {
                defaultMode = it
                controller.toast("默认输入模式：" + it.label)
            }
        )
        "displayEncoding" -> QSelectSheet<DisplayEncoding>(
            title = "接收显示编码",
            desc = "会话日志的主显示方式",
            options = DisplayEncoding.values().map { QSelectOption(it, it.label, it.desc) },
            selected = globalSettings.displayEncoding,
            onDismiss = { picker = null },
            onPick = {
                controller.settingsStore.update { s -> s.copy(displayEncoding = it) }
                controller.toast("接收显示编码：" + it.label)
            }
        )
        "ending" -> QSelectSheet<LineEnding>(
            title = "默认换行符",
            desc = "仅文本输入模式生效",
            options = LineEnding.values().map { QSelectOption(it, endingLabel(it), endingDesc(it)) },
            selected = defaultEnding,
            onDismiss = { picker = null },
            onPick = {
                defaultEnding = it
                controller.toast("默认换行符：" + endingLabel(it))
            }
        )
        "protocol" -> QSelectSheet<ProtocolMode>(
            title = "协议模式",
            desc = "新会话的默认收发方式",
            options = ProtocolMode.values().map { QSelectOption(it, it.label, protocolDesc(it)) },
            selected = defaultProtocol,
            onDismiss = { picker = null },
            onPick = {
                defaultProtocol = it
                controller.toast("协议模式：" + it.label)
            }
        )
        "frameEnd" -> QSelectSheet<FrameEndRule>(
            title = "帧结束判定",
            desc = "顺序任务与等待响应用",
            options = FrameEndRule.values().map { QSelectOption(it, frameEndTitle(it), frameEndDesc(it)) },
            selected = defaultFrameEnd,
            onDismiss = { picker = null },
            onPick = {
                defaultFrameEnd = it
                controller.toast("帧结束判定：" + it.label)
            }
        )
        "checksum" -> QSelectSheet<ChecksumAlgo>(
            title = "默认追加校验",
            desc = "新会话默认追加的校验算法",
            options = ChecksumAlgo.values().map { QSelectOption(it, checksumTitle(it), checksumDesc(it)) },
            selected = defaultChecksum,
            onDismiss = { picker = null },
            onPick = {
                defaultChecksum = it
                controller.toast("默认追加校验：" + checksumTitle(it))
            }
        )
    }

    // ---------- 删除确认 ----------
    if (showDelete && existing != null) {
        QDialog(
            title = "删除「" + existing.name + "」档案？",
            onDismiss = { showDelete = false },
            confirmText = "删除档案",
            danger = true,
            onConfirm = {
                showDelete = false
                if (connectedToThis) controller.disconnect()
                controller.repo.deleteDevice(existing.id)
                controller.toast("已删除设备档案")
                controller.back()
            },
            content = {
                QText("将删除该设备档案；历史会话日志会保留。", size = 13.sp, color = p.sub, lineHeight = 20.sp)
            }
        )
    }
}

@Composable
private fun ProfileInputRow(
    icon: String,
    tint: Color,
    bg: Color,
    title: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "未填写",
    mono: Boolean = false,
    maxLen: Int = 40
) {
    val p = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 19.dp, tint)
        }
        QText(title, size = 14.5.sp, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
        Box(modifier = Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterEnd) {
            if (value.isEmpty()) {
                QText(placeholder, size = 12.5.sp, color = p.faint, maxLines = 1, textAlign = TextAlign.End)
            }
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= maxLen) onChange(it) },
                singleLine = true,
                textStyle = TextStyle(
                    color = p.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = if (mono) FontFamily.Monospace else null,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(p.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
