package com.qingliu.serial.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.data.ConfigIo
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.HexCase
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.RiskLevel
import com.qingliu.serial.core.model.TextEncoding
import com.qingliu.serial.core.protocol.FrameBuildConfig
import com.qingliu.serial.core.protocol.FrameBuildResult
import com.qingliu.serial.core.protocol.FrameBuilder
import com.qingliu.serial.core.protocol.HexCodec
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QBytesBar
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QChip
import com.qingliu.serial.ui.QDialog
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QHoldButton
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineButton
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QSelectOption
import com.qingliu.serial.ui.QSelectSheet
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSettingRow
import com.qingliu.serial.ui.QSheet
import com.qingliu.serial.ui.QSwitch
import com.qingliu.serial.ui.QText

private data class CmdPayload(val cmd: QuickCommand, val result: FrameBuildResult.Ok)

private data class PendingImport(
    val sourceLabel: String,
    val jsonRaw: String? = null,
    val deviceCount: Int = 0,
    val commands: List<QuickCommand> = emptyList()
)

private fun buildLabel(cmd: QuickCommand): String {
    val modeText = if (cmd.mode == InputMode.HEX) "HEX" else "文本"
    return when (val r = FrameBuilder.buildForCommand(cmd)) {
        is FrameBuildResult.Ok -> modeText + " · " + r.bytes.size + " B"
        is FrameBuildResult.Error -> modeText + " · 待完善"
    }
}

@Composable
fun CommandsScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val commands by controller.repo.commands.collectAsState()
    val devices by controller.repo.devices.collectAsState()
    val settings by controller.settingsFlow.collectAsState()
    val state by controller.connection.state.collectAsState()

    val connectedProfile = (state as? ConnectionState.Connected)?.profile
    val connected = connectedProfile != null
    val savedConnected = connectedProfile?.let { cp -> devices.firstOrNull { it.mac.equals(cp.mac, ignoreCase = true) && it.linkType == cp.linkType } }
    var selectedId by remember { mutableStateOf(if (controller.commandDeviceId != 0L) controller.commandDeviceId else (savedConnected?.id ?: devices.firstOrNull()?.id ?: 0L)) }
    val selectedDevice: DeviceProfile? = devices.firstOrNull { it.id == selectedId } ?: savedConnected ?: connectedProfile ?: devices.firstOrNull()
    val targetDevice: DeviceProfile? = connectedProfile ?: selectedDevice
    val selectedConnected = connectedProfile != null && selectedDevice != null && connectedProfile.mac.equals(selectedDevice.mac, ignoreCase = true) && connectedProfile.linkType == selectedDevice.linkType

    var selectedGroup by remember { mutableStateOf("all") }
    var deviceSheet by remember { mutableStateOf(false) }
    var ioSheet by remember { mutableStateOf(false) }
    var previewPayload by remember { mutableStateOf<CmdPayload?>(null) }
    var riskPayload by remember { mutableStateOf<CmdPayload?>(null) }
    var menuCmd by remember { mutableStateOf<QuickCommand?>(null) }
    var deleteTarget by remember { mutableStateOf<QuickCommand?>(null) }
    var pendingImport by remember { mutableStateOf<PendingImport?>(null) }

    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(controller.repo.exportConfigJson().toByteArray(Charsets.UTF_8))
                }
                controller.toast("已导出当前配置（JSON）")
            } catch (e: Exception) {
                controller.toast("导出失败：" + (e.message ?: "写入失败"))
            }
        }
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(buildCommandsCsv(commands).toByteArray(Charsets.UTF_8))
                }
                controller.toast("已导出 " + commands.size + " 条命令（CSV）")
            } catch (e: Exception) {
                controller.toast("导出失败：" + (e.message ?: "写入失败"))
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val text = raw.trimStart(bomChar(), 32.toChar(), 9.toChar(), 10.toChar(), 13.toChar())
                val label = uri.lastPathSegment ?: "所选文件"
                if (text.startsWith("{")) {
                    val parsed = ConfigIo.parseConfig(text)
                    if (parsed.devices.isEmpty() && parsed.commands.isEmpty()) {
                        controller.toast("文件中没有可导入的数据")
                    } else {
                        pendingImport = PendingImport(label, text, parsed.devices.size, parsed.commands)
                    }
                } else {
                    val list = parseCommandsCsv(text)
                    if (list.isEmpty()) {
                        controller.toast("CSV 中没有可导入的命令")
                    } else {
                        pendingImport = PendingImport(label, null, 0, list)
                    }
                }
            } catch (e: Exception) {
                controller.toast("读取失败：" + (e.message ?: "文件格式有误"))
            }
        }
    }

    val sendPayload: (CmdPayload) -> Unit = { payload ->
        previewPayload = null
        riskPayload = null
        val cmd = payload.cmd
        controller.sendBytes(
            bytes = payload.result.bytes,
            note = "快捷命令：" + cmd.name,
            risk = cmd.isHighRisk || cmd.isEstop,
            bypassCooldown = cmd.isEstop,
            historyText = null,
            historyMode = null,
            notify = false,
            onDone = { ok ->
                if (ok) controller.toast("已发送「" + cmd.name + "」" + payload.result.bytes.size + " B · 已写入本地审计记录")
            }
        )
    }

    val handleSend: (QuickCommand) -> Unit = { cmd ->
        when (val r = FrameBuilder.buildForCommand(cmd)) {
            is FrameBuildResult.Error -> controller.toast(r.message)
            is FrameBuildResult.Ok -> {
                val payload = CmdPayload(cmd, r)
                if (cmd.isEstop || cmd.isHighRisk) {
                    riskPayload = payload
                } else if (settings.previewNormal) {
                    previewPayload = payload
                } else {
                    sendPayload(payload)
                }
            }
        }
    }

    val groups = commands.groupBy { it.group.ifBlank { "自定义" } }
    val visible = if (selectedGroup == "all") commands else commands.filter { it.group.ifBlank { "自定义" } == selectedGroup }
    val highCount = commands.count { it.isHighRisk || it.isEstop }

    QScreen(
        title = "快捷命令",
        onBack = { controller.back() },
        actions = {
            QInlineButton(
                text = "导入/导出",
                onClick = { ioSheet = true },
                size = 13.5.sp
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 20.dp)
        ) {
            // 当前设备头卡
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                    .background(p.card).border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .clickable { deviceSheet = true }
                    .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ble = selectedDevice?.linkType == LinkType.BLE
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (ble) p.tealSoft else p.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    QIcon(if (ble) "ble" else "bluetooth", 20.dp, if (ble) p.teal else p.primary)
                }
                Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                    QText(selectedDevice?.name ?: "未选择设备", size = 14.5.sp, weight = FontWeight.Bold, maxLines = 1)
                    QText(
                        text = commands.size.toString() + " 条命令 · " + highCount + " 条高风险 · " + (if (selectedConnected) "已连接" else "未连接"),
                        size = 11.sp,
                        color = p.sub,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                QIcon("chevron-down", 17.dp, p.sub)
            }

            // 分组筛选
            if (groups.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QChip(text = "全部 " + commands.size, selected = selectedGroup == "all", onClick = { selectedGroup = "all" })
                    groups.forEach { (g, list) ->
                        QChip(text = g + " " + list.size, selected = selectedGroup == g, onClick = { selectedGroup = g })
                    }
                }
            }

            QSectionLabel("命令列表")
            if (commands.isEmpty()) {
                QCard {
                    QText("还没有快捷命令", size = 15.sp, weight = FontWeight.SemiBold)
                    QText("把常用指令保存为快捷命令：可预览实际字节，高风险指令按住 1.5 秒确认。", size = 12.sp, color = p.sub, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                    QButton("新建命令", icon = "plus", onClick = { controller.navigate(Screen.CommandEdit()) }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), height = 42.dp)
                }
            } else if (visible.isEmpty()) {
                QCard {
                    QText("该分组下没有命令", size = 14.sp, weight = FontWeight.SemiBold)
                    QText("可切换到其他分组，或新建一条快捷命令。", size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visible.forEach { cmd ->
                        CmdCard(
                            cmd = cmd,
                            onClickSend = { handleSend(cmd) },
                            onMenu = { menuCmd = cmd }
                        )
                    }
                }
            }

            // 新建快捷命令（列表为空时由空状态卡片提供入口，避免重复）
            if (commands.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(44.dp)
                        .clip(RoundedCornerShape(12.dp)).background(p.card.copy(alpha = 0.55f))
                        .then(Modifier.border(1.dp, p.border, RoundedCornerShape(12.dp)))
                        .clickable { controller.navigate(Screen.CommandEdit()) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    QIcon("plus", 17.dp, p.primary)
                    Spacer(Modifier.width(6.dp))
                    QText("新建快捷命令", size = 13.5.sp, color = p.primary, weight = FontWeight.SemiBold)
                }
            }

            QNotice(
                text = "高风险指令不可加入自动任务。",
                kind = QNoticeKind.PLAIN,
                icon = "shield",
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }

    // 切换设备档案
    if (deviceSheet) {
        QSheet(title = "切换设备档案", onDismiss = { deviceSheet = false }) {
            if (devices.isEmpty()) {
                QNotice("还没有设备档案，先扫描或手动添加设备。", kind = QNoticeKind.PLAIN, icon = "info")
                QButton(
                    text = "去添加设备",
                    icon = "scan",
                    onClick = { deviceSheet = false; controller.navigate(Screen.Scan) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    height = 46.dp
                )
            } else {
                QGroupCard {
                    devices.forEachIndexed { index, d ->
                        if (index > 0) QSettingDivider(inset = 14.dp)
                        val ble = d.linkType == LinkType.BLE
                        val dConnected = connectedProfile != null && connectedProfile.mac.equals(d.mac, ignoreCase = true) && connectedProfile.linkType == d.linkType
                        SheetOptRow(
                            icon = if (ble) "ble" else "bluetooth",
                            tint = if (ble) p.teal else p.primary,
                            bg = if (ble) p.tealSoft else p.primarySoft,
                            title = d.name,
                            desc = d.linkType.label + " · " + commands.size + " 条 · " + highCount + " 条高风险 · " + (if (dConnected) "已连接" else "未连接"),
                            selected = d.id == selectedDevice?.id,
                            onClick = {
                                selectedId = d.id
                                controller.commandDeviceId = d.id
                                deviceSheet = false
                                controller.toast("已切换到「" + d.name + "」")
                            }
                        )
                    }
                }
                QButton(
                    text = "完成",
                    onClick = { deviceSheet = false },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    height = 46.dp
                )
            }
        }
    }

    // 导入导出
    if (ioSheet) {
        QSheet(title = "导入 / 导出快捷命令", onDismiss = { ioSheet = false }) {
            QGroupCard {
                SheetOptRow(
                    icon = "file-code",
                    tint = p.primary,
                    bg = p.primarySoft,
                    title = "导出当前设备（JSON）",
                    desc = "完整命令字段与设备档案",
                    trailingIcon = "download",
                    onClick = {
                        ioSheet = false
                        val base = (selectedDevice?.name ?: "commands").replace(Regex("[\\\\/:*?\"<>|\\s]+"), "-")
                        jsonExportLauncher.launch("qingliu-" + base + ".json")
                    }
                )
                QSettingDivider(inset = 14.dp)
                SheetOptRow(
                    icon = "file-text",
                    tint = p.teal,
                    bg = p.tealSoft,
                    title = "导出 CSV 表格",
                    desc = "适合批量维护 · 共 " + commands.size + " 条",
                    trailingIcon = "download",
                    onClick = {
                        ioSheet = false
                        csvExportLauncher.launch("qingliu-commands.csv")
                    }
                )
                QSettingDivider(inset = 14.dp)
                SheetOptRow(
                    icon = "upload",
                    tint = p.amber,
                    bg = p.amberSoft,
                    title = "导入快捷命令",
                    desc = "支持 JSON / CSV · 导入前预览",
                    trailingIcon = "chevron-right",
                    onClick = {
                        ioSheet = false
                        importLauncher.launch(arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    }
                )
            }
            QNotice(
                text = "导入不会自动发送命令。",
                kind = QNoticeKind.PLAIN,
                icon = "shield",
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }

    // 导入预览
    pendingImport?.let { imp ->
        QSheet(title = "导入预览", desc = imp.sourceLabel, onDismiss = { pendingImport = null }) {
            if (imp.jsonRaw != null) {
                QNotice(
                    text = "将导入 " + imp.deviceCount + " 台设备档案、" + imp.commands.size + " 条快捷命令。",
                    kind = QNoticeKind.BLUE,
                    icon = "info"
                )
            } else {
                QNotice(
                    text = "将导入 " + imp.commands.size + " 条快捷命令。",
                    kind = QNoticeKind.BLUE,
                    icon = "info"
                )
            }
            if (imp.commands.isNotEmpty()) {
                Box(modifier = Modifier.padding(top = 10.dp)) {
                    QGroupCard {
                        imp.commands.take(12).forEachIndexed { index, c ->
                            if (index > 0) QSettingDivider(inset = 14.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QText(c.name, size = 13.5.sp, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                                if (c.isHighRisk || c.isEstop) {
                                    QText(if (c.isEstop) "急停" else "高风险", size = 10.5.sp, color = p.danger, weight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(6.dp))
                                }
                                QText(c.group.ifBlank { "自定义" }, size = 11.sp, color = p.sub, maxLines = 1)
                            }
                        }
                        if (imp.commands.size > 12) {
                            QSettingDivider(inset = 14.dp)
                            QText(
                                "另有 " + (imp.commands.size - 12) + " 条未在此展开",
                                size = 11.5.sp,
                                color = p.sub,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
            QNotice(
                text = "导入不会自动发送命令。确认后会写入本地命令库，可再按需编辑。",
                kind = QNoticeKind.AMBER,
                icon = "shield",
                modifier = Modifier.padding(top = 12.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QButton(text = "取消", onClick = { pendingImport = null }, modifier = Modifier.weight(1f), kind = QButtonKind.SECONDARY, height = 46.dp)
                QButton(
                    text = if (imp.jsonRaw != null) "导入配置" else "导入 " + imp.commands.size + " 条",
                    icon = "check",
                    onClick = {
                        try {
                            if (imp.jsonRaw != null) {
                                val res = controller.repo.importConfigJson(imp.jsonRaw)
                                controller.toast("已导入 " + res.first + " 台设备、" + res.second + " 条命令")
                            } else {
                                imp.commands.forEach { c -> controller.repo.saveCommand(c.copy(id = 0)) }
                                controller.toast("已导入 " + imp.commands.size + " 条快捷命令")
                            }
                        } catch (e: Exception) {
                            controller.toast("导入失败：" + (e.message ?: "文件格式有误"))
                        }
                        pendingImport = null
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    }

    // 普通发送预览
    previewPayload?.let { payload ->
        val cmd = payload.cmd
        QSheet(
            title = cmd.name + " · 发送预览",
            desc = cmd.note.ifBlank { payload.result.label },
            onDismiss = { previewPayload = null }
        ) {
            DestCard(profile = targetDevice, connected = connected)
            if (!connected) {
                QNotice(
                    text = "尚未连接设备，连接后才能发送这条指令。",
                    kind = QNoticeKind.AMBER,
                    icon = "alert",
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Box(modifier = Modifier.padding(top = 10.dp)) {
                PayloadBox(title = "实际发送内容", result = payload.result, riskData = false)
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QButton(text = "取消", onClick = { previewPayload = null }, modifier = Modifier.weight(1f), kind = QButtonKind.SECONDARY, height = 46.dp)
                QButton(
                    text = "发送指令",
                    icon = "send",
                    enabled = connected,
                    onClick = { sendPayload(payload) },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    }

    // 高风险确认
    riskPayload?.let { payload ->
        val cmd = payload.cmd
        QSheet(
            title = "确认发送：" + cmd.name,
            desc = cmd.name + " · " + cmd.group.ifBlank { "自定义" } + if (cmd.isEstop) " · 急停指令" else " · 高风险",
            onDismiss = { riskPayload = null },
            leadingIcon = "alert",
            leadingTint = p.danger,
            leadingBg = p.dangerSoft
        ) {
            QNotice(
                text = cmd.riskNote.ifBlank { "该指令会改变设备状态，请确认现场条件后再发送。" },
                kind = QNoticeKind.RED,
                icon = "alert"
            )
            if (!connected) {
                QNotice(
                    text = "尚未连接设备，连接后才能发送这条指令。",
                    kind = QNoticeKind.AMBER,
                    icon = "alert",
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Box(modifier = Modifier.padding(top = 10.dp)) {
                PayloadBox(title = "将发送的原始字节", result = payload.result, riskData = true)
            }
            QHoldButton(
                text = "按住 1.5 秒 · 确认发送",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = connected,
                onConfirm = { sendPayload(payload) }
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                QText("松手即取消 · 不可加入自动任务", size = 11.sp, color = p.sub)
            }
            QButton(
                text = "取消，不发送",
                onClick = { riskPayload = null },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                kind = QButtonKind.SECONDARY,
                height = 46.dp
            )
        }
    }

    // 命令操作菜单
    menuCmd?.let { cmd ->
        val bytesText = when (val r = FrameBuilder.buildForCommand(cmd)) {
            is FrameBuildResult.Ok -> " · " + r.bytes.size + " B"
            is FrameBuildResult.Error -> ""
        }
        QSheet(
            title = cmd.name,
            desc = cmd.group.ifBlank { "自定义" } + " · " + (if (cmd.mode == InputMode.HEX) "HEX" else "文本") + bytesText + (if (cmd.isEstop) " · 急停" else if (cmd.isHighRisk) " · 高风险" else ""),
            onDismiss = { menuCmd = null }
        ) {
            QGroupCard {
                SheetMenuRow(
                    icon = "edit",
                    tint = p.primary,
                    bg = p.primarySoft,
                    title = "编辑命令",
                    onClick = {
                        menuCmd = null
                        controller.navigate(Screen.CommandEdit(cmd.id))
                    }
                )
                QSettingDivider(inset = 14.dp)
                SheetMenuRow(
                    icon = "copy",
                    tint = p.violet,
                    bg = p.violetSoft,
                    title = "复制为新命令",
                    onClick = {
                        val copy = cmd.copy(id = 0, name = cmd.name + " 副本", createdAt = 0, updatedAt = 0)
                        controller.repo.saveCommand(copy)
                        menuCmd = null
                        controller.toast("已复制为「" + copy.name + "」")
                    }
                )
                QSettingDivider(inset = 14.dp)
                SheetMenuRow(
                    icon = "trash",
                    tint = p.danger,
                    bg = p.dangerSoft,
                    title = "删除命令",
                    titleColor = p.danger,
                    onClick = {
                        menuCmd = null
                        deleteTarget = cmd
                    }
                )
            }
        }
    }

    // 删除确认
    deleteTarget?.let { cmd ->
        QDialog(
            title = "删除「" + cmd.name + "」？",
            onDismiss = { deleteTarget = null },
            confirmText = "删除",
            danger = true,
            onConfirm = {
                controller.repo.deleteCommand(cmd.id)
                deleteTarget = null
                controller.toast("已删除「" + cmd.name + "」")
            }
        ) {
            QText("删除后不影响历史日志；顺序任务中的引用会失效。", size = 13.sp, color = p.sub, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun CmdCard(cmd: QuickCommand, onClickSend: () -> Unit, onMenu: () -> Unit) {
    val p = LocalPalette.current
    val risk = cmd.isHighRisk || cmd.isEstop
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (risk) p.danger.copy(alpha = 0.32f) else p.border
    val result = FrameBuilder.buildForCommand(cmd)

    Column(
        modifier = Modifier.fillMaxWidth().clip(shape).background(p.card).border(1.dp, borderColor, shape)
            .pointerInput(cmd.id, cmd.updatedAt) { detectTapGestures(onLongPress = { onMenu() }) }
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QText(cmd.name, size = 15.sp, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            if (risk) {
                Row(
                    modifier = Modifier.padding(start = 7.dp).clip(RoundedCornerShape(6.dp)).background(p.dangerSoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QIcon("alert", 11.dp, p.danger)
                    QText(if (cmd.isEstop) "急停" else "高风险", size = 10.sp, color = p.danger, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp), maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            QIconButton(
                icon = "more",
                onClick = onMenu,
                size = 30.dp,
                iconSize = 17.dp,
                tint = p.sub,
                bg = Color.Transparent,
                borderColor = null,
                description = cmd.name + " 更多操作"
            )
        }
        val desc = cmd.note.ifBlank {
            when (result) {
                is FrameBuildResult.Ok -> result.label
                is FrameBuildResult.Error -> "指令内容待完善"
            }
        }
        QText(
            text = desc,
            size = 11.5.sp,
            color = if (result is FrameBuildResult.Error) p.danger else p.sub,
            lineHeight = 17.sp,
            maxLines = 2,
            modifier = Modifier.padding(top = 3.dp, end = 6.dp)
        )
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(10.dp))
                .background(if (p.dark) p.cardAlt else Color.White).border(1.dp, p.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 8.dp)
        ) {
            when (result) {
                is FrameBuildResult.Ok -> QBytesBar(
                    data = result.payload,
                    head = result.headBytes,
                    crc = result.checksumBytes,
                    tail = result.tailBytes,
                    riskData = risk
                )
                is FrameBuildResult.Error -> QBytesBar(ByteArray(0), message = "待完善", messageRisk = true)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                QText(
                    text = buildLabel(cmd),
                    size = 11.sp,
                    color = p.faint,
                    mono = false
                )
                if (risk) {
                    QText(
                        text = " · 始终二次确认 · 不可自动任务",
                        size = 10.5.sp,
                        color = p.danger
                    )
                }
            }
            Row(
                modifier = Modifier.height(34.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (risk) p.dangerSoft else p.primarySoft)
                    .clickable { onClickSend() }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QText(
                    text = if (risk) "确认发送" else "预览并发送",
                    size = 12.sp,
                    color = if (risk) p.danger else p.primary,
                    weight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.width(5.dp))
                QIcon(if (risk) "shield" else "send", 14.dp, if (risk) p.danger else p.primary)
            }
        }
    }
}

@Composable
private fun DestCard(profile: DeviceProfile?, connected: Boolean) {
    val p = LocalPalette.current
    val isBle = profile?.linkType == LinkType.BLE
    val tint = if (isBle) p.teal else p.primary
    val bg = if (isBle) p.tealSoft else p.primarySoft
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(12.dp)).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(if (isBle) "ble" else "bluetooth", 19.dp, tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            QText(profile?.name ?: "未选择设备", size = 13.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
            QText(
                text = (profile?.linkType?.label ?: "—") + " · " + (profile?.mac?.ifBlank { "未填写 MAC" } ?: "未绑定设备"),
                size = 10.8.sp,
                color = p.sub,
                mono = false,
                maxLines = 2,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(
            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(999.dp))
                .background(if (connected) p.greenSoft else p.amberSoft)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (connected) p.green else p.amber))
            QText(
                text = if (connected) "在线" else "未连接",
                size = 10.5.sp,
                color = if (connected) p.green else p.amber,
                weight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PayloadBox(title: String, result: FrameBuildResult.Ok, riskData: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (p.dark) p.cardAlt else Color.White).border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QText(title, size = 11.5.sp, color = p.sub, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            QText(result.bytes.size.toString() + " B", size = 10.8.sp, color = p.sub, mono = true)
        }
        QBytesBar(
            data = result.payload,
            head = result.headBytes,
            crc = result.checksumBytes,
            tail = result.tailBytes,
            riskData = riskData,
            modifier = Modifier.padding(top = 8.dp)
        )
        QText(result.label, size = 11.sp, color = p.faint, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun SheetOptRow(
    icon: String,
    tint: Color,
    bg: Color,
    title: String,
    desc: String,
    selected: Boolean = false,
    trailingIcon: String? = null,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (selected) (if (p.dark) p.primarySoft else Color(0xFFF2F7FF)) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 18.dp, tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
            QText(title, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
            QText(desc, size = 11.5.sp, color = p.sub, lineHeight = 16.sp, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        if (selected) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(p.primary),
                contentAlignment = Alignment.Center
            ) {
                QIcon("check", 13.dp, Color.White)
            }
        } else if (trailingIcon != null) {
            QIcon(trailingIcon, 16.dp, p.faint)
        }
    }
}

@Composable
private fun SheetMenuRow(
    icon: String,
    tint: Color,
    bg: Color,
    title: String,
    titleColor: Color = LocalPalette.current.text,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 17.dp, tint)
        }
        QText(title, size = 14.sp, weight = FontWeight.SemiBold, color = titleColor, modifier = Modifier.weight(1f).padding(start = 11.dp))
        QIcon("chevron-right", 15.dp, p.faint)
    }
}

// ---------- 编辑命令页 ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandEditScreen(controller: AppController, commandId: Long) {
    val p = LocalPalette.current
    val settings by controller.settingsFlow.collectAsState()
    val initial = remember(commandId) { if (commandId > 0) controller.repo.getCommand(commandId) else null }

    var name by remember(commandId) { mutableStateOf(initial?.name ?: "") }
    var group by remember(commandId) { mutableStateOf(initial?.group?.ifBlank { "采样控制" } ?: "采样控制") }
    var note by remember(commandId) { mutableStateOf(initial?.note ?: "") }
    var mode by remember(commandId) { mutableStateOf(initial?.mode ?: InputMode.HEX) }
    var hex by remember(commandId) { mutableStateOf(initial?.hex ?: "") }
    var text by remember(commandId) { mutableStateOf(initial?.text ?: "") }
    var encoding by remember(commandId) { mutableStateOf(initial?.encoding ?: TextEncoding.UTF8) }
    var ending by remember(commandId) { mutableStateOf(initial?.ending ?: LineEnding.CRLF) }
    var checksum by remember(commandId) { mutableStateOf(initial?.checksum ?: ChecksumAlgo.CRC16_MODBUS) }
    var order by remember(commandId) { mutableStateOf(initial?.order ?: ChecksumOrder.LITTLE) }
    var headHex by remember(commandId) { mutableStateOf(initial?.headHex ?: "") }
    var tailHex by remember(commandId) { mutableStateOf(initial?.tailHex ?: "") }
    var highRisk by remember(commandId) { mutableStateOf(initial?.risk == RiskLevel.HIGH) }
    var estop by remember(commandId) { mutableStateOf(initial?.isEstop ?: false) }
    var riskNote by remember(commandId) { mutableStateOf(initial?.riskNote ?: "") }
    var groupSheet by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }

    val build: FrameBuildResult? = if ((mode == InputMode.HEX && hex.isBlank()) || (mode == InputMode.TEXT && text.isEmpty())) {
        null
    } else {
        FrameBuilder.build(
            hexInput = if (mode == InputMode.HEX) hex else "",
            textInput = if (mode == InputMode.TEXT) text else "",
            config = FrameBuildConfig(
                mode = mode,
                encoding = encoding,
                ending = ending,
                checksum = checksum,
                order = order,
                headHex = headHex,
                tailHex = tailHex
            )
        )
    }
    val ok = build as? FrameBuildResult.Ok
    val buildError = (build as? FrameBuildResult.Error)?.message
    val hexMalformed = mode == InputMode.HEX && hex.isNotBlank() && build is FrameBuildResult.Error &&
        buildError != null && !buildError.contains("帧头") && !buildError.contains("帧尾")

    val summary: String = if (ok == null) "" else {
        val parts = ArrayList<String>()
        if (mode == InputMode.HEX) {
            parts += ok.payload.size.toString() + " 字节 HEX"
        } else {
            parts += encoding.label + (if (ending == LineEnding.NONE) " · 无换行" else " · 行结束符 " + ending.label)
        }
        if (checksum != ChecksumAlgo.NONE) {
            parts += "+ " + checksum.label + (if (checksum == ChecksumAlgo.CRC16_MODBUS) "（" + (if (order == ChecksumOrder.LITTLE) "小端" else "大端") + "）" else "（1 字节）")
        }
        if (ok.headBytes.isNotEmpty()) parts += "帧头 " + headHex.trim().uppercase()
        if (ok.tailBytes.isNotEmpty()) parts += "帧尾 " + tailHex.trim().uppercase()
        parts.joinToString(" · ")
    }

    val hintText: String = when {
        ok != null -> {
            if (ok.checksumBytes.isEmpty() && ok.headBytes.isEmpty() && ok.tailBytes.isEmpty()) {
                "共 " + ok.bytes.size + " 字节，无校验"
            } else {
                val segs = ArrayList<String>()
                segs += "输入 " + ok.payload.size
                if (ok.checksumBytes.isNotEmpty()) segs += "校验 " + ok.checksumBytes.size
                if (ok.headBytes.isNotEmpty()) segs += "帧头 " + ok.headBytes.size
                if (ok.tailBytes.isNotEmpty()) segs += "帧尾 " + ok.tailBytes.size
                "共 " + ok.bytes.size + " 字节 = " + segs.joinToString(" + ")
            }
        }
        hexMalformed -> "格式有误：" + (buildError ?: "HEX 格式不正确")
        buildError != null -> buildError
        else -> ""
    }

    val groupOptions = (listOf("采样控制", "校准", "安全", "自定义") + listOfNotNull(group.takeIf { it.isNotBlank() && it !in listOf("采样控制", "校准", "安全", "自定义") })).distinct()

    val save: () -> Unit = {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            controller.toast("请填写命令名称")
        } else {
            when (val r = build) {
                null -> controller.toast(if (mode == InputMode.HEX) "请输入至少 1 个 HEX 字节" else "请输入文本内容")
                is FrameBuildResult.Error -> controller.toast(r.message)
                is FrameBuildResult.Ok -> {
                    val defaultRiskNote = "该指令会改变设备状态，请确认现场条件后再发送。"
                    val cmd = QuickCommand(
                        id = initial?.id ?: 0,
                        name = trimmed,
                        group = group.trim().ifBlank { "自定义" },
                        note = note.trim(),
                        mode = mode,
                        hex = if (mode == InputMode.HEX) hex.trim() else "",
                        text = if (mode == InputMode.TEXT) text else "",
                        encoding = encoding,
                        ending = ending,
                        checksum = checksum,
                        order = order,
                        headHex = headHex.trim(),
                        tailHex = tailHex.trim(),
                        risk = if (highRisk || estop) RiskLevel.HIGH else RiskLevel.NORMAL,
                        riskNote = if (highRisk || estop) riskNote.trim().ifBlank { defaultRiskNote } else "",
                        isEstop = estop,
                        createdAt = initial?.createdAt ?: 0
                    )
                    controller.repo.saveCommand(cmd)
                    controller.toast("已保存「" + trimmed + "」")
                    controller.back()
                }
            }
        }
    }

    QScreen(
        title = if (commandId > 0) "编辑命令" else "新建命令",
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "info",
                onClick = { controller.toast("文本和 HEX 二选一；校验按输入数据计算后追加。") },
                size = 34.dp,
                iconSize = 18.dp,
                tint = p.sub,
                bg = Color.Transparent,
                borderColor = null,
                description = "编辑说明"
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (commandId > 0) {
                        QIconButton(
                            icon = "trash",
                            onClick = { deleteOpen = true },
                            size = 46.dp,
                            iconSize = 19.dp,
                            tint = p.danger,
                            bg = p.dangerSoft,
                            borderColor = p.danger.copy(alpha = 0.22f),
                            description = "删除命令"
                        )
                    }
                    QButton(
                        text = "保存命令",
                        icon = "check",
                        onClick = save,
                        modifier = Modifier.weight(1f),
                        height = 46.dp
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 18.dp)
        ) {
            // 实时预览
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (p.dark) p.card else Color.White).border(1.dp, p.border, RoundedCornerShape(14.dp))
                    .padding(13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QText("实际发送字节 · 实时预览", size = 11.5.sp, color = p.sub, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    QText(if (ok != null) ok.bytes.size.toString() + " B" else "—", size = 10.8.sp, color = p.sub, mono = true)
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) {
                    if (ok != null) {
                        QBytesBar(
                            data = ok.payload,
                            head = ok.headBytes,
                            crc = ok.checksumBytes,
                            tail = ok.tailBytes,
                            riskData = highRisk
                        )
                    } else {
                        QBytesBar(
                            ByteArray(0),
                            message = if (hexMalformed) "HEX 格式有误" else "待完善",
                            messageRisk = hexMalformed || buildError != null
                        )
                    }
                }
                if (ok != null) {
                    QText(summary, size = 11.sp, color = p.text, weight = FontWeight.SemiBold, lineHeight = 16.sp, modifier = Modifier.padding(top = 9.dp))
                } else if (buildError != null) {
                    QText(buildError, size = 11.sp, color = p.danger, lineHeight = 16.sp, modifier = Modifier.padding(top = 9.dp))
                }
            }
            QText(
                text = hintText,
                size = 11.sp,
                color = if (hexMalformed) p.danger else p.faint,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp)
            )

            QSectionLabel("基本信息")
            QGroupCard {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, top = 12.dp, bottom = 12.dp)) {
                    QField(
                        value = name,
                        onValueChange = { if (it.length <= 24) name = it },
                        label = "命令名称",
                        placeholder = "如 启动采样泵",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(8.dp))
                            .clickable { groupSheet = true }.padding(horizontal = 2.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QText("分组", size = 13.sp, color = p.sub, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        QText(group.ifBlank { "自定义" }, size = 13.5.sp, weight = FontWeight.SemiBold)
                        QIcon("chevron-down", 15.dp, p.faint, modifier = Modifier.padding(start = 4.dp))
                    }
                    QField(
                        value = note,
                        onValueChange = { note = it },
                        label = "备注",
                        placeholder = "可选，例如：默认 1 档",
                        singleLine = false,
                        textMinHeight = 42.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                }
            }

            QSectionLabel("指令内容")
            QGroupCard {
                Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                    QSegmented(
                        options = listOf(InputMode.TEXT, InputMode.HEX),
                        selected = mode,
                        label = { it.label },
                        icon = { if (it == InputMode.TEXT) "file-text" else "hash" },
                        onSelect = { m ->
                            if (m != mode) {
                                mode = m
                                checksum = if (m == InputMode.HEX) ChecksumAlgo.CRC16_MODBUS else ChecksumAlgo.NONE
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mode == InputMode.HEX) {
                        QField(
                            value = hex,
                            onValueChange = { hex = it },
                            label = "HEX 字节",
                            placeholder = "如 01 06 00 0A 00 01",
                            mono = true,
                            singleLine = false,
                            textMinHeight = 58.dp,
                            textSize = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                                .then(if (hexMalformed) Modifier.border(1.dp, p.danger, RoundedCornerShape(10.dp)) else Modifier)
                        )
                        QText(
                            text = if (hexMalformed) "格式有误：" + (buildError ?: "") else "成对 0-9 / A-F，空格可选",
                            size = 11.sp,
                            color = if (hexMalformed) p.danger else p.faint,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else {
                        QField(
                            value = text,
                            onValueChange = { text = it },
                            label = "文本内容",
                            placeholder = "如 PUMP:ON",
                            singleLine = false,
                            textMinHeight = 44.dp,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        )
                        QText("字符编码", size = 11.sp, color = p.faint, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextEncoding.entries.forEach { e ->
                                QChip(text = e.label, selected = encoding == e, onClick = { encoding = e }, small = true)
                            }
                        }
                        QText("行结束符", size = 11.sp, color = p.faint, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LineEnding.entries.forEach { e ->
                                QChip(text = e.label, selected = ending == e, onClick = { ending = e }, small = true)
                            }
                        }
                    }
                }
            }

            QSectionLabel("校验与组帧")
            QGroupCard {
                Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                    QText("自动追加校验", size = 11.sp, color = p.faint, modifier = Modifier.padding(bottom = 6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChecksumAlgo.entries.forEach { a ->
                            QChip(text = a.label, selected = checksum == a, onClick = { checksum = a }, small = true)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QText("字节序", size = 11.sp, color = p.faint, modifier = Modifier.padding(end = 8.dp))
                        QSegmented(
                            options = listOf(ChecksumOrder.LITTLE, ChecksumOrder.BIG),
                            selected = order,
                            label = { if (it == ChecksumOrder.LITTLE) "小端 · 低字节在前" else "大端 · 高字节在前" },
                            onSelect = { order = it },
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QField(
                            value = headHex,
                            onValueChange = { headHex = it },
                            label = "帧头（可选 HEX）",
                            placeholder = "如 AA 55",
                            mono = true,
                            singleLine = true,
                            textSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        QField(
                            value = tailHex,
                            onValueChange = { tailHex = it },
                            label = "帧尾（可选 HEX）",
                            placeholder = "如 0D 0A",
                            mono = true,
                            singleLine = true,
                            textSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            QSectionLabel("安全")
            QGroupCard {
                Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                    QText("风险等级", size = 11.sp, color = p.faint, modifier = Modifier.padding(bottom = 6.dp))
                    QSegmented(
                        options = listOf(false, true),
                        selected = highRisk,
                        label = { if (it) "高风险指令" else "普通指令" },
                        icon = { if (it) "alert" else "check-circle" },
                        onSelect = { r ->
                            highRisk = r
                            if (!r) estop = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            QText("发送前预览", size = 13.5.sp, weight = FontWeight.SemiBold)
                            QText(
                                text = if (highRisk) "始终先预览并按住 1.5 秒确认" else "发送前显示实际字节与目标设备",
                                size = 11.5.sp,
                                color = p.sub,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        QSwitch(
                            checked = if (highRisk) true else settings.previewNormal,
                            onCheckedChange = { on ->
                                if (!highRisk) {
                                    controller.settingsStore.update { s -> s.copy(previewNormal = on) }
                                    controller.toast(if (on) "普通指令发送前先预览" else "普通指令直接发送")
                                }
                            },
                            enabled = !highRisk
                        )
                    }
                    if (highRisk) {
                        Box(modifier = Modifier.padding(top = 8.dp)) {
                            QNotice(
                                text = "高风险指令需按住 1.5 秒确认，不可加入自动任务。发送前显示原始 HEX 与目标设备。",
                                kind = QNoticeKind.RED,
                                icon = "alert"
                            )
                        }
                        QSettingRow(
                            icon = "siren",
                            iconTint = p.danger,
                            iconBg = p.dangerSoft,
                            title = "设为急停指令",
                            subtitle = "终端会话条常驻红色急停按钮，跳过同帧冷却，始终按住 1.5 秒确认",
                            trailing = {
                                QSwitch(
                                    checked = estop,
                                    onCheckedChange = { on ->
                                        estop = on
                                        if (on) highRisk = true
                                    }
                                )
                            }
                        )
                        QField(
                            value = riskNote,
                            onValueChange = { riskNote = it },
                            label = "风险说明",
                            placeholder = "例如：会改变传感器校准参数",
                            singleLine = false,
                            textMinHeight = 40.dp,
                            textSize = 12.5.sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (groupSheet) {
        QSelectSheet(
            title = "命令分组",
            options = groupOptions.map { QSelectOption(value = it, label = it) },
            selected = group,
            onDismiss = { groupSheet = false },
            onPick = { group = it }
        )
    }

    if (deleteOpen) {
        QDialog(
            title = "删除「" + name.trim().ifBlank { "未命名命令" } + "」？",
            onDismiss = { deleteOpen = false },
            confirmText = "删除",
            danger = true,
            onConfirm = {
                if (initial != null) controller.repo.deleteCommand(initial.id)
                deleteOpen = false
                controller.toast("已删除命令")
                controller.back()
            }
        ) {
            QText("删除后不影响历史日志；顺序任务中的引用会失效。", size = 13.sp, color = p.sub, lineHeight = 19.sp)
        }
    }
}

// ---------- CSV 导入导出辅助 ----------

private fun bomChar(): Char = 65279.toChar()

private const val CSV_HEADER = "name,group,note,mode,hex,text,encoding,ending,checksum,order,headHex,tailHex,risk,riskNote,isEstop"

private fun csvEscape(s: String): String {
    val q = 34.toChar()
    val qq = q.toString() + q
    return if (s.contains(',') || s.contains(q) || s.contains(10.toChar()) || s.contains(13.toChar())) {
        q + s.replace(q.toString(), qq) + q
    } else s
}

private fun buildCommandsCsv(commands: List<QuickCommand>): String {
    val sb = StringBuilder()
    sb.append(bomChar())
    sb.append(CSV_HEADER).append(13.toChar()).append(10.toChar())
    commands.forEach { c ->
        val fields = listOf(
            c.name, c.group, c.note, c.mode.name, c.hex, c.text, c.encoding.name, c.ending.name,
            c.checksum.name, c.order.name, c.headHex, c.tailHex, c.risk.name, c.riskNote,
            if (c.isEstop) "true" else "false"
        )
        sb.append(fields.joinToString(",") { csvEscape(it) }).append(13.toChar()).append(10.toChar())
    }
    return sb.toString()
}

private fun csvRows(text: String): List<List<String>> {
    val rows = ArrayList<List<String>>()
    var row = ArrayList<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    val quote = 34.toChar()
    val comma = 44.toChar()
    val cr = 13.toChar()
    val nl = 10.toChar()
    while (i < text.length) {
        val ch = text[i]
        if (inQuotes) {
            if (ch == quote) {
                if (i + 1 < text.length && text[i + 1] == quote) {
                    cur.append(quote)
                    i++
                } else {
                    inQuotes = false
                }
            } else {
                cur.append(ch)
            }
        } else {
            when (ch) {
                quote -> inQuotes = true
                comma -> {
                    row.add(cur.toString())
                    cur.setLength(0)
                }
                cr -> {
                }
                nl -> {
                    row.add(cur.toString())
                    cur.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = ArrayList()
                }
                else -> cur.append(ch)
            }
        }
        i++
    }
    if (cur.isNotEmpty() || row.isNotEmpty()) {
        row.add(cur.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
    }
    return rows
}

private fun parseMode(s: String): InputMode = if (s.trim().uppercase() == "TEXT" || s.trim() == "文本") InputMode.TEXT else InputMode.HEX

private fun parseEncoding(s: String): TextEncoding = when (s.trim().uppercase().replace("-", "")) {
    "ASCII" -> TextEncoding.ASCII
    "GBK" -> TextEncoding.GBK
    else -> TextEncoding.UTF8
}

private fun parseEnding(s: String): LineEnding = when (s.trim().uppercase()) {
    "LF" -> LineEnding.LF
    "CRLF" -> LineEnding.CRLF
    "CR" -> LineEnding.CR
    else -> LineEnding.NONE
}

private fun parseChecksum(s: String): ChecksumAlgo = when (s.trim().uppercase().replace("-", "_").replace(" ", "")) {
    "CRC16_MODBUS", "CRC16MODBUS", "CRC16" -> ChecksumAlgo.CRC16_MODBUS
    "CRC8", "CRC8ATM" -> ChecksumAlgo.CRC8
    "XOR" -> ChecksumAlgo.XOR
    "SUM", "累加和" -> ChecksumAlgo.SUM
    else -> ChecksumAlgo.NONE
}

private fun parseOrder(s: String): ChecksumOrder {
    val t = s.trim()
    return if (t.uppercase().startsWith("B") || t.contains("大端")) ChecksumOrder.BIG else ChecksumOrder.LITTLE
}

private fun parseRisk(s: String): RiskLevel {
    val t = s.trim()
    return if (t.uppercase().contains("HIGH") || t.contains("高风险")) RiskLevel.HIGH else RiskLevel.NORMAL
}

private fun parseBool(s: String): Boolean {
    val t = s.trim().lowercase()
    return t == "true" || t == "1" || t == "yes" || t == "是"
}

private fun parseCommandsCsv(text: String): List<QuickCommand> {
    val rows = csvRows(text)
    if (rows.isEmpty()) return emptyList()
    val start = if (rows[0].isNotEmpty() && rows[0][0].trim().equals("name", ignoreCase = true)) 1 else 0
    val out = ArrayList<QuickCommand>()
    for (idx in start until rows.size) {
        val r = rows[idx]
        if (r.size < 2) continue
        fun cell(i: Int): String = r.getOrElse(i) { "" }
        val name = cell(0).trim()
        if (name.isBlank()) continue
        out += QuickCommand(
            name = name.take(24),
            group = cell(1).trim().ifBlank { "自定义" },
            note = cell(2).trim(),
            mode = parseMode(cell(3)),
            hex = cell(4).trim(),
            text = cell(5),
            encoding = parseEncoding(cell(6)),
            ending = parseEnding(cell(7)),
            checksum = parseChecksum(cell(8)),
            order = parseOrder(cell(9)),
            headHex = cell(10).trim(),
            tailHex = cell(11).trim(),
            risk = parseRisk(cell(12)),
            riskNote = cell(13).trim(),
            isEstop = parseBool(cell(14))
        )
    }
    return out
}
