@file:OptIn(ExperimentalLayoutApi::class)

package com.qingliu.serial.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.DisplayEncoding
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.HexCase
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.TextEncoding
import com.qingliu.serial.core.protocol.FrameBuildConfig
import com.qingliu.serial.core.protocol.FrameBuildResult
import com.qingliu.serial.core.protocol.FrameBuilder
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.Fmt
import com.qingliu.serial.ui.FrameRow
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
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QNoticeRow
import com.qingliu.serial.ui.QRichText
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSearchBox
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSettingRow
import com.qingliu.serial.ui.QSheet
import com.qingliu.serial.ui.QTag
import com.qingliu.serial.ui.QText
import java.util.Locale

data class SendPayload(
    val title: String,
    val bytes: ByteArray,
    val label: String,
    val note: String,
    val risk: Boolean,
    val estop: Boolean,
    val historyText: String?,
    val historyMode: InputMode?,
    val notify: Boolean,
    val riskNote: String = "",
    val cmdDesc: String = ""
)

private fun frameByteCount(f: FrameRecord): Int =
    f.bytesHex.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

private fun shortAlgo(a: ChecksumAlgo): String = when (a) {
    ChecksumAlgo.NONE -> "无校验"
    ChecksumAlgo.CRC16_MODBUS -> "CRC16"
    ChecksumAlgo.CRC8 -> "CRC8"
    ChecksumAlgo.XOR -> "XOR"
    ChecksumAlgo.SUM -> "SUM"
}

private fun displayEncodingChipLabel(e: DisplayEncoding): String = when (e) {
    DisplayEncoding.AUTO -> "自动 · HEX + 文本"
    DisplayEncoding.HEX_ONLY -> "仅 HEX"
    DisplayEncoding.UTF8 -> "仅 UTF-8"
    DisplayEncoding.ASCII -> "仅 ASCII"
    DisplayEncoding.GBK -> "仅 GBK"
}

private fun endingChipLabel(e: LineEnding): String = when (e) {
    LineEnding.NONE -> "无"
    LineEnding.LF -> "\\n"
    LineEnding.CRLF -> "\\r\\n"
    LineEnding.CR -> "\\r"
}

@Composable
fun TerminalScreen(controller: AppController) {
    val p = LocalPalette.current
    val settings by controller.settingsFlow.collectAsState()
    val state by controller.connection.state.collectAsState()
    val commands by controller.repo.commands.collectAsState()
    val history by controller.repo.history.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    val frames = controller.displayFrames
    val tick = controller.clockTick

    val profile: DeviceProfile? = when (val st = state) {
        is ConnectionState.Connected -> st.profile
        is ConnectionState.Connecting -> st.profile
        is ConnectionState.Reconnecting -> st.profile
        is ConnectionState.Failed -> st.profile
        else -> controller.lastProfile
    }
    val connected = state is ConnectionState.Connected
    val rssi = (state as? ConnectionState.Connected)?.rssi
    val cur = sessions.firstOrNull { it.isRunning }
    val elapsed = if (controller.connectedAt > 0) (tick - controller.connectedAt).coerceAtLeast(0) else 0L

    var mode by remember { mutableStateOf(settings.defaultInputMode) }
    var input by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf(settings.defaultEncoding) }
    var ending by remember { mutableStateOf(LineEnding.CRLF) }
    var checksum by remember { mutableStateOf(settings.defaultChecksum) }
    var order by remember { mutableStateOf(ChecksumOrder.LITTLE) }
    var headHex by remember { mutableStateOf("") }
    var tailHex by remember { mutableStateOf("") }

    var paused by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var sendSettingsOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var sessionOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var estopOpen by remember { mutableStateOf(false) }
    var previewPayload by remember { mutableStateOf<SendPayload?>(null) }
    var riskPayload by remember { mutableStateOf<SendPayload?>(null) }

    LaunchedEffect(profile?.id, profile?.mac) {
        if (profile != null) {
            mode = profile.defaultInputMode
            encoding = profile.defaultEncoding
            ending = profile.defaultEnding
            checksum = profile.defaultChecksum
        }
    }

    // 协议工具“去终端发送”带入的 HEX 帧
    val pendingInput = controller.pendingTerminalInput
    LaunchedEffect(pendingInput) {
        if (pendingInput != null) {
            val v = controller.consumePendingTerminalInput()
            if (v != null) {
                mode = InputMode.HEX
                input = v
            }
        }
    }

    val buildConfig = FrameBuildConfig(
        mode = mode,
        encoding = encoding,
        ending = ending,
        checksum = checksum,
        order = order,
        headHex = headHex,
        tailHex = tailHex
    )
    val built: FrameBuildResult? = if (input.isBlank()) {
        null
    } else {
        FrameBuilder.build(
            hexInput = if (mode == InputMode.HEX) input else "",
            textInput = if (mode == InputMode.TEXT) input else "",
            config = buildConfig
        )
    }

    val composerPayload: SendPayload? = (built as? FrameBuildResult.Ok)?.let { ok ->
        SendPayload(
            title = "发送到 " + (profile?.name ?: "设备"),
            bytes = ok.bytes,
            label = ok.label,
            note = ok.note,
            risk = false,
            estop = false,
            historyText = input.trim(),
            historyMode = mode,
            notify = true,
            cmdDesc = ok.label
        )
    }
    val canSend = connected && composerPayload != null

    val sendPayload: (SendPayload) -> Unit = { payload ->
        previewPayload = null
        riskPayload = null
        controller.sendBytes(
            bytes = payload.bytes,
            note = if (payload.risk) payload.title + (if (payload.riskNote.isNotBlank()) " · " + payload.riskNote else "") else payload.note,
            risk = payload.risk,
            bypassCooldown = payload.estop,
            historyText = payload.historyText,
            historyMode = payload.historyMode,
            notify = payload.notify
        )
    }

    val handleCommand: (QuickCommand) -> Unit = { cmd ->
        when (val r = FrameBuilder.buildForCommand(cmd)) {
            is FrameBuildResult.Error -> controller.toast(r.message)
            is FrameBuildResult.Ok -> {
                val payload = SendPayload(
                    title = cmd.name,
                    bytes = r.bytes,
                    label = r.label,
                    note = r.note,
                    risk = cmd.isHighRisk || cmd.isEstop,
                    estop = cmd.isEstop,
                    historyText = null,
                    historyMode = null,
                    notify = true,
                    riskNote = cmd.riskNote,
                    cmdDesc = cmd.note.ifBlank { r.label }
                )
                when {
                    cmd.isEstop -> estopOpen = true
                    cmd.isHighRisk -> riskPayload = payload
                    settings.previewNormal -> previewPayload = payload
                    else -> sendPayload(payload)
                }
            }
        }
    }

    val estopCommand = commands.firstOrNull { it.isEstop }
    val estopResult: FrameBuildResult? = remember(estopCommand?.id, estopCommand?.updatedAt) {
        estopCommand?.let { FrameBuilder.buildForCommand(it) }
    }

    val q = searchQuery.trim().lowercase()
    val compactQ = q.replace(" ", "")
    val visibleFrames: List<FrameRecord> = if (q.isEmpty()) {
        frames.toList()
    } else {
        frames.filter { f ->
            f.bytesHex.lowercase().contains(q) ||
                (compactQ.isNotEmpty() && f.bytesHex.lowercase().replace(" ", "").contains(compactQ)) ||
                f.textPreview.lowercase().contains(q) ||
                f.note.lowercase().contains(q) ||
                f.direction.lowercase() == q
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(frames.size, paused, searchQuery) {
        if (!paused && searchQuery.isBlank() && visibleFrames.isNotEmpty()) {
            listState.animateScrollToItem(visibleFrames.size - 1)
        }
    }

    val totalBytes = remember(frames.size) { frames.sumOf { frameByteCount(it) } }
    val sizeText = if (totalBytes >= 1024) String.format(Locale.US, "%.1f KB", totalBytes / 1024f) else totalBytes.toString() + " B"

    val statusText = when (val st = state) {
        is ConnectionState.Connected -> st.profile.linkType.label + " · 已连接" + (rssi?.let { " · " + it + " dBm" } ?: "")
        is ConnectionState.Connecting -> "正在连接…"
        is ConnectionState.Reconnecting -> "连接已断开，正在重连（" + st.attempt + "/" + st.maxAttempts + "）"
        is ConnectionState.Failed -> "连接失败"
        else -> if (profile != null) profile.linkType.label + " · 未连接" else "未选择设备"
    }

    val sendSummary = mode.label + " · " + settings.hexCase.label + " · " + if (checksum == ChecksumAlgo.NONE) "无校验" else "+" + shortAlgo(checksum)

    val buildTip: String = when {
        mode == InputMode.TEXT -> "按 " + encoding.label + " 编码" +
            (if (ending != LineEnding.NONE) " · 行结束符 " + ending.label else "") +
            (if (checksum != ChecksumAlgo.NONE) " · 追加 " + checksum.label else "")
        checksum != ChecksumAlgo.NONE -> "自动追加 " + checksum.label +
            (if (checksum == ChecksumAlgo.CRC16_MODBUS) "（" + (if (order == ChecksumOrder.LITTLE) "小端" else "大端") + "）" else "")
        headHex.isNotBlank() || tailHex.isNotBlank() -> "按原样发送，附帧头 / 帧尾"
        else -> "不追加校验，按原样发送"
    }

    QScreen(
        title = profile?.name ?: "终端",
        subtitleContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (connected) p.green else p.faint))
                QText(statusText, size = 11.sp, color = p.sub, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
            }
        },
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "more",
                onClick = { moreOpen = true },
                size = 34.dp,
                iconSize = 20.dp,
                tint = p.sub,
                bg = Color.Transparent,
                borderColor = null,
                description = "更多操作"
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            when (val st = state) {
                is ConnectionState.Connecting -> TerminalBanner("正在连接 " + st.profile.name + "…", null) {}
                is ConnectionState.Reconnecting -> TerminalBanner("连接已断开，正在重连（" + st.attempt + "/" + st.maxAttempts + "）…", null) {}
                is ConnectionState.Failed -> TerminalBanner("连接失败：" + st.message, "重试") { controller.reconnectLast() }
                is ConnectionState.Disconnected -> {
                    if (controller.lastProfile != null) {
                        TerminalBanner("连接已断开", "重连") { controller.reconnectLast() }
                    } else {
                        TerminalBanner("尚未连接设备，请先从设备页连接", null) {}
                    }
                }
                is ConnectionState.Connected -> Unit
            }

            // 会话条：会话信息 + 急停 + 编辑现场信息
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    QText(
                        text = if (cur != null) cur.id + (if (cur.site.isNotBlank()) " · " + cur.site else "") else "未开始会话",
                        size = 13.sp,
                        weight = FontWeight.SemiBold,
                        mono = cur != null,
                        maxLines = 1
                    )
                    QText(
                        text = "会话 " + Fmt.duration(elapsed) + " · RX " + (cur?.rxCount ?: 0) + " 帧 · TX " + (cur?.txCount ?: 0) + " 帧",
                        size = 11.5.sp,
                        color = p.sub,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier.height(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (p.dark) p.dangerSoft else Color(0xFFFFE9EA))
                        .border(1.dp, p.danger.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .clickable { estopOpen = true }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QIcon("siren", 16.dp, p.danger)
                    Spacer(Modifier.width(4.dp))
                    QText("急停", size = 12.5.sp, color = p.danger, weight = FontWeight.Bold, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                QIconButton(
                    icon = "edit",
                    onClick = { sessionOpen = true },
                    size = 34.dp,
                    iconSize = 17.dp,
                    tint = p.sub,
                    bg = Color.Transparent,
                    borderColor = null,
                    description = "编辑现场信息"
                )
            }

            // 日志工具条
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QText("会话日志", size = 13.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
                QText(
                    text = "共 " + frames.size + " 帧 · " + sizeText,
                    size = 11.sp,
                    color = p.sub,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    QIconButton(
                        icon = "search",
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = if (searchOpen) p.primary else p.sub,
                        bg = Color.Transparent,
                        borderColor = null,
                        description = "搜索日志"
                    )
                    QIconButton(
                        icon = if (paused) "play" else "pause",
                        onClick = { paused = !paused },
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = if (paused) p.primary else p.sub,
                        bg = Color.Transparent,
                        borderColor = null,
                        description = if (paused) "恢复自动滚动" else "暂停自动滚动"
                    )
                    QIconButton(
                        icon = "trash",
                        onClick = { clearOpen = true },
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = p.sub,
                        bg = Color.Transparent,
                        borderColor = null,
                        description = "清空当前显示"
                    )
                }
            }
            if (paused && searchQuery.isBlank()) {
                QText(
                    text = "已暂停自动滚动，新日志仍会追加",
                    size = 10.8.sp,
                    color = p.amber,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp)
                )
            }
            if (searchOpen) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    QSearchBox(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "搜索关键字或 HEX"
                    )
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))
                    .background(p.terminalBg).border(1.dp, p.border, RoundedCornerShape(16.dp))
            ) {
                when {
                    frames.isEmpty() -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            QIcon("terminal", 28.dp, p.faint)
                            QText("暂无收发数据", size = 13.sp, color = p.faint, modifier = Modifier.padding(top = 8.dp))
                            QText(
                                if (connected) "发送指令或等待设备返回" else "连接设备后可收发数据",
                                size = 11.sp,
                                color = p.faint,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    visibleFrames.isEmpty() -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            QIcon("search", 24.dp, p.faint)
                            QText("没有匹配的日志", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 1.dp)
                        ) {
                            itemsIndexed(visibleFrames) { _, frame ->
                                FrameRow(frame, settings.displayEncoding)
                            }
                        }
                    }
                }
            }

            // 快捷命令条
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                commands.forEach { cmd ->
                    val danger = cmd.isEstop || cmd.isHighRisk
                    Row(
                        modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (danger) (if (p.dark) p.dangerSoft else Color(0xFFFFF7F7)) else p.card)
                            .border(1.dp, if (danger) p.danger.copy(alpha = 0.22f) else p.border, RoundedCornerShape(10.dp))
                            .clickable { handleCommand(cmd) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (danger) p.danger else p.primary))
                        Spacer(Modifier.width(5.dp))
                        QText(cmd.name, size = 12.sp, color = if (danger) p.danger else p.text, weight = FontWeight.Medium, maxLines = 1)
                    }
                }
                if (commands.isEmpty()) {
                    Row(
                        modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.primarySoft)
                            .clickable { controller.navigate(Screen.Commands) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QIcon("plus", 14.dp, p.primary)
                        Spacer(Modifier.width(4.dp))
                        QText("添加快捷命令", size = 12.sp, color = p.primary, weight = FontWeight.Medium, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.card)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .clickable { historyOpen = true }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QIcon("history", 14.dp, p.sub)
                    Spacer(Modifier.width(5.dp))
                    QText("发送历史", size = 12.sp, color = p.text, weight = FontWeight.Medium, maxLines = 1)
                }
                if (commands.isNotEmpty()) {
                    Row(
                        modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.primarySoft)
                            .clickable { controller.navigate(Screen.Commands) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QText("全部 " + commands.size + " 条", size = 12.sp, color = p.primary, weight = FontWeight.Medium, maxLines = 1)
                        QIcon("chevron-right", 14.dp, p.primary)
                    }
                }
            }

            // 发送区
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                Column(modifier = Modifier.fillMaxWidth().background(if (p.dark) p.card else Color.White).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier.width(118.dp).clip(RoundedCornerShape(11.dp))
                                .background(if (p.dark) p.surface3 else Color(0xFFE8EDF2)).padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(InputMode.TEXT, InputMode.HEX, ).forEach { m ->
                                val active = mode == m
                                Box(
                                    modifier = Modifier.weight(1f).height(29.dp).clip(RoundedCornerShape(8.dp))
                                        .background(if (active) p.card else Color.Transparent)
                                        .clickable { mode = m },
                                    contentAlignment = Alignment.Center
                                ) {
                                    QText(m.label, size = 12.sp, color = if (active) p.text else p.sub, weight = if (active) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(p.cardAlt)
                                .border(1.dp, p.border, RoundedCornerShape(10.dp))
                                .clickable { sendSettingsOpen = true }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QIcon("sliders", 14.dp, p.sub)
                            Spacer(Modifier.width(5.dp))
                            QText(sendSummary, size = 11.5.sp, color = p.sub, weight = FontWeight.Medium, maxLines = 1)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val wrapShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier.weight(1f).height(44.dp).clip(wrapShape).background(p.cardAlt)
                                .border(1.dp, p.border, wrapShape).padding(horizontal = 13.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (input.isEmpty()) {
                                QText(
                                    text = if (mode == InputMode.HEX) "输入 HEX，如 01 03 00 00 00 02" else "输入文本",
                                    size = 12.5.sp,
                                    color = p.faint,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = { input = it },
                                enabled = connected,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = if (connected) p.text else p.faint,
                                    fontSize = if (mode == InputMode.HEX) 13.5.sp else 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = if (mode == InputMode.HEX) FontFamily.Monospace else null
                                ),
                                cursorBrush = SolidColor(p.primary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.size(44.dp).clip(wrapShape)
                                .background(if (canSend) p.primary else p.primary.copy(alpha = 0.35f))
                                .clickable(enabled = canSend) {
                                    val payload = composerPayload
                                    if (payload != null) {
                                        if (settings.previewNormal) previewPayload = payload else sendPayload(payload)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon("send", 20.dp, Color.White, description = "发送")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val tipText: String
                        val tipColor: Color
                        when {
                            !connected -> {
                                tipText = "未连接设备，无法发送"
                                tipColor = p.danger
                            }
                            built is FrameBuildResult.Error -> {
                                tipText = built.message
                                tipColor = p.danger
                            }
                            built is FrameBuildResult.Ok -> {
                                tipText = buildTip
                                tipColor = p.sub
                            }
                            else -> {
                                tipText = if (mode == InputMode.HEX) "输入 HEX 字节后可直接发送" else "输入文本，按 " + encoding.label + " 编码"
                                tipColor = p.faint
                            }
                        }
                        QText(tipText, size = 10.8.sp, color = tipColor, maxLines = 1, modifier = Modifier.weight(1f).padding(end = 8.dp))
                        if (built is FrameBuildResult.Ok) {
                            QText(
                                text = built.payload.size.toString() + " B → " + built.bytes.size + " B",
                                size = 10.8.sp,
                                color = p.sub,
                                mono = true,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------- 发送与显示设置 ----------
    if (sendSettingsOpen) {
        QSheet(
            title = "发送与显示设置",
            desc = "仅影响之后的发送与显示",
            onDismiss = { sendSettingsOpen = false }
        ) {
            QSectionLabel("字符编码")
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextEncoding.values().forEach { e ->
                    QChip(text = e.label, selected = encoding == e, onClick = {
                        encoding = e
                        controller.settingsStore.update { it.copy(defaultEncoding = e) }
                    }, small = true)
                }
            }

            QSectionLabel("行结束符（文本模式）")
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LineEnding.values().forEach { e ->
                    QChip(text = endingChipLabel(e), selected = ending == e, onClick = { ending = e }, small = true)
                }
            }

            QSectionLabel("HEX 字母大小写")
            QSegmented(
                options = listOf(HexCase.UPPER, HexCase.LOWER),
                selected = settings.hexCase,
                label = { if (it == HexCase.UPPER) "大写 A-F" else "小写 a-f" },
                onSelect = { v -> controller.settingsStore.update { it.copy(hexCase = v) } },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )

            QSectionLabel("自动追加校验")
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChecksumAlgo.values().forEach { a ->
                    val label = if (a == ChecksumAlgo.NONE) "无" else a.label
                    QChip(text = label, selected = checksum == a, onClick = {
                        checksum = a
                        controller.settingsStore.update { it.copy(defaultChecksum = a) }
                    }, small = true)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                QText("校验字节序", size = 11.5.sp, color = p.faint, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                QSegmented(
                    options = listOf(ChecksumOrder.LITTLE, ChecksumOrder.BIG),
                    selected = order,
                    label = { if (it == ChecksumOrder.LITTLE) "小端 · 低字节在前" else "大端 · 高字节在前" },
                    onSelect = { order = it },
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QField(
                    value = headHex,
                    onValueChange = { headHex = it },
                    modifier = Modifier.weight(1f),
                    label = "帧头（可选 HEX）",
                    placeholder = "如 AA 55",
                    mono = true,
                    textSize = 12.sp
                )
                QField(
                    value = tailHex,
                    onValueChange = { tailHex = it },
                    modifier = Modifier.weight(1f),
                    label = "帧尾（可选 HEX）",
                    placeholder = "如 0D 0A",
                    mono = true,
                    textSize = 12.sp
                )
            }

            QSectionLabel("接收显示编码")
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DisplayEncoding.values().forEach { e ->
                    QChip(text = displayEncodingChipLabel(e), selected = settings.displayEncoding == e, onClick = {
                        controller.settingsStore.update { it.copy(displayEncoding = e) }
                    }, small = true)
                }
            }

            QSectionLabel("防连点冷却")
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "关闭", 500 to "0.5 秒", 800 to "0.8 秒", 1200 to "1.2 秒").forEach { (ms, label) ->
                    QChip(text = label, selected = settings.cooldownMs == ms, onClick = {
                        controller.settingsStore.update { it.copy(cooldownMs = ms) }
                    }, small = true)
                }
            }

            QButton(
                text = "完成",
                onClick = { sendSettingsOpen = false },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                height = 46.dp
            )
        }
    }

    // ---------- 普通指令发送预览 ----------
    previewPayload?.let { pv ->
        QSheet(
            title = pv.title,
            desc = if (pv.cmdDesc.isNotBlank()) pv.cmdDesc else pv.note,
            onDismiss = { previewPayload = null }
        ) {
            DestCard(profile, connected)
            PayloadBox(
                label = "实际发送内容",
                bytes = pv.bytes,
                crcCount = 2,
                decodeHead = pv.note,
                decodeRest = pv.label,
                modifier = Modifier.padding(top = 10.dp)
            )
            if (!connected) {
                QNotice("当前未连接设备，发送将失败", kind = QNoticeKind.RED, modifier = Modifier.padding(top = 10.dp))
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QButton(
                    text = "取消",
                    onClick = { previewPayload = null },
                    kind = QButtonKind.SECONDARY,
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
                QButton(
                    text = "发送指令",
                    onClick = {
                        previewPayload = null
                        sendPayload(pv)
                    },
                    icon = "send",
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
                    enabled = connected
                )
            }
        }
    }

    // ---------- 高风险指令确认 ----------
    riskPayload?.let { rv ->
        QSheet(
            title = "确认发送高风险指令",
            desc = rv.title + " · " + (profile?.name ?: "当前设备"),
            onDismiss = { riskPayload = null },
            leadingIcon = "alert",
            leadingTint = p.danger,
            leadingBg = p.dangerSoft
        ) {
            QNotice(
                text = if (rv.riskNote.isNotBlank()) rv.riskNote else "该指令会改变设备状态，请确认现场安全后再发送。",
                kind = QNoticeKind.RED,
                icon = "alert"
            )
            DestCard(profile, connected, modifier = Modifier.padding(top = 10.dp))
            PayloadBox(
                label = "将发送的原始字节",
                bytes = rv.bytes,
                crcCount = 2,
                decodeHead = rv.note,
                decodeRest = rv.label,
                modifier = Modifier.padding(top = 10.dp),
                riskData = true
            )
            QHoldButton(
                text = "按住 1.5 秒 · 确认发送",
                durationMs = 1500L,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                enabled = connected,
                onConfirm = {
                    riskPayload = null
                    sendPayload(rv)
                }
            )
            QText(
                text = "松手即取消 · 不可加入自动任务",
                size = 11.5.sp,
                color = p.faint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            if (!connected) {
                QNotice("当前未连接设备，无法发送", kind = QNoticeKind.RED, modifier = Modifier.padding(top = 8.dp))
            }
            QButton(
                text = "取消，不发送",
                onClick = { riskPayload = null },
                kind = QButtonKind.SECONDARY,
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                height = 46.dp
            )
        }
    }

    // ---------- 急停确认 ----------
    if (estopOpen) {
        QSheet(
            title = "发送急停指令？",
            desc = (profile?.name ?: "当前设备") + " · 预设急停帧",
            onDismiss = { estopOpen = false },
            leadingIcon = "siren",
            leadingTint = p.danger,
            leadingBg = p.dangerSoft
        ) {
            when {
                estopCommand == null -> {
                    QNotice(
                        text = "尚未配置急停指令。请在“快捷命令”中把一条指令设为急停并填写急停帧，这里的急停按钮才会发送对应字节。",
                        kind = QNoticeKind.AMBER,
                        icon = "alert"
                    )
                    QButton(
                        text = "去配置急停指令",
                        onClick = {
                            estopOpen = false
                            controller.navigate(Screen.Commands)
                        },
                        icon = "zap",
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        height = 46.dp
                    )
                }
                estopResult is FrameBuildResult.Error -> {
                    QNotice("急停帧配置有误：" + estopResult.message, kind = QNoticeKind.RED, icon = "alert")
                }
                estopResult is FrameBuildResult.Ok -> {
                    val note = estopCommand.riskNote.ifBlank { "立即停止设备动作并保持安全状态。不会断开蓝牙。" }
                    QNotice(note, kind = QNoticeKind.RED, icon = "alert")
                    PayloadBox(
                        label = "将发送的原始字节",
                        bytes = estopResult.bytes,
                        crcCount = 2,
                        decodeHead = estopResult.note,
                        decodeRest = estopResult.label,
                        modifier = Modifier.padding(top = 10.dp),
                        riskData = true
                    )
                    QHoldButton(
                        text = "按住 1.5 秒 · 发送急停",
                        durationMs = 1500L,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        enabled = connected,
                        onConfirm = {
                            estopOpen = false
                            sendPayload(
                                SendPayload(
                                    title = estopCommand.name,
                                    bytes = estopResult.bytes,
                                    label = estopResult.label,
                                    note = estopResult.note,
                                    risk = true,
                                    estop = true,
                                    historyText = null,
                                    historyMode = null,
                                    notify = true,
                                    riskNote = note,
                                    cmdDesc = estopCommand.note
                                )
                            )
                        }
                    )
                    QText(
                        text = "松手即取消",
                        size = 11.5.sp,
                        color = p.faint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                    if (!connected) {
                        QNotice("当前未连接设备，无法发送急停", kind = QNoticeKind.RED, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            QButton(
                text = "取消",
                onClick = { estopOpen = false },
                kind = QButtonKind.SECONDARY,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                height = 46.dp
            )
        }
    }

    // ---------- 现场信息 ----------
    if (sessionOpen) {
        var sSite by remember { mutableStateOf(cur?.site ?: "") }
        var sOperator by remember { mutableStateOf(cur?.operator ?: "") }
        var sSample by remember { mutableStateOf(cur?.sampleId ?: "") }
        var sNote by remember { mutableStateOf(cur?.note ?: "") }
        QSheet(
            title = "现场信息",
            desc = "随日志导出",
            onDismiss = { sessionOpen = false }
        ) {
            if (cur == null) {
                QNotice("当前没有进行中的会话，连接设备后可填写现场信息。", kind = QNoticeKind.AMBER)
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QField(
                        value = sSite,
                        onValueChange = { sSite = it },
                        label = "采样点",
                        placeholder = "如 取水口 2#",
                        modifier = Modifier.weight(1f)
                    )
                    QField(
                        value = sOperator,
                        onValueChange = { sOperator = it },
                        label = "操作人",
                        placeholder = "如 陈工",
                        modifier = Modifier.weight(1f)
                    )
                }
                QField(
                    value = sSample,
                    onValueChange = { sSample = it },
                    label = "样本编号",
                    mono = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                QField(
                    value = sNote,
                    onValueChange = { sNote = it },
                    label = "现场备注",
                    singleLine = false,
                    minHeight = 70.dp,
                    textMinHeight = 46.dp,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QButton(
                        text = "取消",
                        onClick = { sessionOpen = false },
                        kind = QButtonKind.SECONDARY,
                        modifier = Modifier.weight(1f),
                        height = 46.dp
                    )
                    QButton(
                        text = "保存到会话",
                        onClick = {
                            controller.repo.updateSession(
                                cur.copy(
                                    site = sSite.trim(),
                                    operator = sOperator.trim(),
                                    sampleId = sSample.trim(),
                                    note = sNote.trim()
                                )
                            )
                            sessionOpen = false
                            controller.toast("已保存到会话")
                        },
                        icon = "check",
                        modifier = Modifier.weight(1f),
                        height = 46.dp
                    )
                }
            }
        }
    }

    // ---------- 更多操作 ----------
    if (moreOpen) {
        QSheet(title = "会话操作", onDismiss = { moreOpen = false }) {
            QGroupCard {
                QSettingRow(
                    icon = "zap", iconTint = p.primary, iconBg = p.primarySoft, title = "快捷命令",
                    showChevron = true, onClick = { moreOpen = false; controller.navigate(Screen.Commands) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "repeat", iconTint = p.violet, iconBg = p.violetSoft, title = "自动与顺序任务",
                    showChevron = true, onClick = { moreOpen = false; controller.navigate(Screen.Tasks) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "book", iconTint = p.sub, iconBg = p.surface3, title = "设备档案",
                    showChevron = true, onClick = {
                        moreOpen = false
                        if (profile != null) controller.navigate(Screen.DeviceProfileScreen(deviceId = profile.id, prefillMac = profile.mac, prefillName = profile.name, prefillLink = profile.linkType))
                        else controller.navigate(Screen.DeviceProfileScreen())
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "download", iconTint = p.teal, iconBg = p.tealSoft, title = "导出当前会话",
                    showChevron = true, onClick = {
                        moreOpen = false
                        val sid = cur?.id
                        if (sid != null) controller.navigate(Screen.SessionDetail(sid)) else controller.toast("当前没有可导出的会话")
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "history", iconTint = p.violet, iconBg = p.violetSoft, title = "发送历史", subtitle = "点击回填，不自动发送",
                    showChevron = true, onClick = { moreOpen = false; historyOpen = true }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "trash", iconTint = p.sub, iconBg = p.surface3, title = "清空当前显示", subtitle = "仅清屏，不删记录",
                    showChevron = true, onClick = { moreOpen = false; clearOpen = true }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "power", iconTint = p.danger, iconBg = p.dangerSoft, title = "断开连接", titleColor = p.danger,
                    showChevron = true, onClick = {
                        moreOpen = false
                        if (connected) {
                            controller.disconnect()
                            controller.toast("已断开连接")
                        } else {
                            controller.toast("当前未连接")
                        }
                    }
                )
            }
        }
    }

    // ---------- 发送历史 ----------
    if (historyOpen) {
        QSheet(title = "发送历史", desc = "最近 30 条 · 点击回填", onDismiss = { historyOpen = false }) {
            if (history.isEmpty()) {
                QText("暂无发送历史。手动发送的内容会记录在这里，方便再次回填。", size = 12.5.sp, color = p.sub, lineHeight = 19.sp)
            } else {
                QGroupCard {
                    history.take(30).forEachIndexed { index, h ->
                        if (index > 0) QSettingDivider(inset = 12.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    mode = h.mode
                                    input = h.text
                                    historyOpen = false
                                    controller.toast("已回填到输入框，未发送")
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QTag(if (h.mode == InputMode.HEX) "HEX" else "文本", p.primary, p.primarySoft)
                            QText(
                                text = h.text,
                                size = 13.sp,
                                weight = FontWeight.Medium,
                                mono = h.mode == InputMode.HEX,
                                maxLines = 1,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            QText(Fmt.clockShort(h.timestamp), size = 11.sp, color = p.faint, mono = true, maxLines = 1)
                        }
                    }
                }
            }
            QButton(
                text = "关闭",
                onClick = { historyOpen = false },
                kind = QButtonKind.SECONDARY,
                modifier = Modifier.fillMaxWidth().padding(top = 15.dp),
                height = 46.dp
            )
        }
    }

    // ---------- 清空当前显示 ----------
    if (clearOpen) {
        QDialog(
            title = "清空当前显示？",
            onDismiss = { clearOpen = false },
            confirmText = "清空显示",
            danger = true,
            onConfirm = {
                clearOpen = false
                controller.clearTerminalView()
                controller.toast("已清空当前显示，已保存的记录不受影响")
            },
            content = {
                QText("只清空当前显示，已保存的记录不受影响。", size = 13.sp, color = p.sub, lineHeight = 20.sp)
            }
        )
    }
}

@Composable
private fun DestCard(profile: DeviceProfile?, connected: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val ble = profile?.linkType == LinkType.BLE
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.cardAlt)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (ble) p.tealSoft else p.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            QIcon(if (ble) "ble" else "bluetooth", 18.dp, if (ble) p.teal else p.primary)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            QText(profile?.name ?: "未选择设备", size = 13.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
            QText(
                text = (profile?.linkType?.label ?: "SPP") + " · " + (profile?.mac ?: "—") + " · " + if (connected) "已连接" else "未连接",
                size = 11.sp,
                color = p.faint,
                mono = true,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (connected) p.green else p.faint))
            QText(
                text = if (connected) "在线" else "离线",
                size = 11.5.sp,
                color = if (connected) p.green else p.faint,
                weight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun PayloadBox(
    label: String,
    bytes: ByteArray,
    crcCount: Int,
    decodeHead: String,
    decodeRest: String,
    modifier: Modifier = Modifier,
    riskData: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0F2036)).padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            QText(label, size = 11.5.sp, color = Color.White.copy(alpha = 0.62f), weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            QText(bytes.size.toString() + " B", size = 10.8.sp, color = Color.White.copy(alpha = 0.6f), mono = true, maxLines = 1)
        }
        val crcLen = crcCount.coerceAtMost(bytes.size)
        val dataLen = bytes.size - crcLen
        QBytesBar(
            data = bytes.copyOfRange(0, dataLen),
            crc = bytes.copyOfRange(dataLen, bytes.size),
            dark = true,
            riskData = riskData
        )
        val rich = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF1F6FC))) { append(decodeHead) }
            if (decodeRest.isNotEmpty()) append(" · " + decodeRest)
        }
        QRichText(
            text = rich,
            size = 11.5.sp,
            color = Color.White.copy(alpha = 0.72f),
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 9.dp)
        )
    }
}

@Composable
private fun TerminalBanner(text: String, actionText: String?, onAction: () -> Unit) {
    val p = LocalPalette.current
    val fg = if (p.dark) p.amber else Color(0xFF7C4B08)
    QNoticeRow(
        kind = QNoticeKind.AMBER,
        icon = "alert",
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QText(text, size = 12.5.sp, color = fg, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            if (actionText != null) {
                Box(
                    modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (p.dark) p.card else Color.White).clickable { onAction() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    QText(actionText, size = 11.5.sp, color = p.text, weight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
