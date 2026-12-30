package com.qingliu.serial.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.data.ExportFormat
import com.qingliu.serial.core.data.SessionExporter
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.Session
import com.qingliu.serial.ui.Fmt
import com.qingliu.serial.ui.FrameRow
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.MainTab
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
import com.qingliu.serial.ui.QKv
import com.qingliu.serial.ui.QProgress
import com.qingliu.serial.ui.QRow
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSearchBox
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSheet
import com.qingliu.serial.ui.QSwitch
import com.qingliu.serial.ui.QText
import com.qingliu.serial.ui.copyToClipboard
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun sameDay(a: Long, b: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = a }
    val c2 = Calendar.getInstance().apply { timeInMillis = b }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun isYesterday(ts: Long): Boolean {
    val y = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val t = Calendar.getInstance().apply { timeInMillis = ts }
    return t.get(Calendar.YEAR) == y.get(Calendar.YEAR) && t.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

private fun dayStart(ts: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun mdLabel(ts: Long): String = SimpleDateFormat("M 月 d 日", Locale.US).format(Date(ts))
private fun hmLabel(ts: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(ts))

private fun dayGroupLabel(dayTs: Long): String = when {
    sameDay(dayTs, System.currentTimeMillis()) -> "今天 · " + mdLabel(dayTs)
    isYesterday(dayTs) -> "昨天 · " + mdLabel(dayTs)
    else -> "更早 · " + mdLabel(dayTs)
}

private fun sessionTimeLabel(s: Session): String {
    val start = hmLabel(s.startedAt)
    if (s.isRunning) return start + " 起"
    val range = start + "–" + hmLabel(s.endedAt)
    return when {
        sameDay(s.startedAt, System.currentTimeMillis()) -> range
        isYesterday(s.startedAt) -> "昨天 " + range
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(s.startedAt)) + "–" + hmLabel(s.endedAt)
    }
}

private fun frameTokenCount(f: FrameRecord): Int =
    f.bytesHex.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

private fun fmtSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024f / 1024f)
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> bytes.toString() + " B"
}

private fun dbSizeBytes(ctx: android.content.Context): Long {
    return try {
        val base = ctx.getDatabasePath("qingliu.db")
        listOf(base, File(base.path + "-wal"), File(base.path + "-shm")).sumOf { if (it.exists()) it.length() else 0L }
    } catch (e: Exception) {
        0L
    }
}

private fun sessionSearchMatch(s: Session, q: String): Boolean {
    if (q.isEmpty()) return true
    return listOf(s.id, s.deviceName, s.site, s.operator, s.sampleId, s.note, s.mac).any { it.lowercase().contains(q) }
}

private fun dayQuotaBytes(settings: com.qingliu.serial.core.model.AppSettings): Long = when {
    settings.retentionDays >= 36500 -> 200L * 1024L * 1024L
    settings.retentionSessions <= 50 -> 10L * 1024L * 1024L
    settings.retentionSessions <= 200 -> 30L * 1024L * 1024L
    settings.retentionSessions <= 500 -> 100L * 1024L * 1024L
    else -> 200L * 1024L * 1024L
}

@Composable
fun LogsScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val settings by controller.settingsFlow.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    val tick = controller.clockTick

    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var deviceFilter by remember { mutableStateOf("all") }
    var exportOpen by remember { mutableStateOf(false) }
    var pendingName by remember { mutableStateOf("") }
    var pendingContent by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingContent.toByteArray(Charsets.UTF_8))
                }
                controller.toast("已导出 " + pendingName)
            } catch (e: Exception) {
                controller.toast("导出失败：" + (e.message ?: "写入文件失败"))
            }
        }
    }

    val cur = sessions.firstOrNull { it.isRunning }
    val dbBytes = remember(sessions.size, tick) { dbSizeBytes(ctx) }
    val quota = dayQuotaBytes(settings)
    val retentionLabel = if (settings.retentionDays >= 36500) "不自动清理" else "保留最近 " + settings.retentionDays + " 天"

    val deviceNames = sessions.map { it.deviceName.ifBlank { "未命名设备" } }.distinct()
    val effDevice = if (deviceFilter == "all" || deviceFilter in deviceNames) deviceFilter else "all"
    val q = query.trim().lowercase()
    val filtered = sessions.filter { s ->
        val name = s.deviceName.ifBlank { "未命名设备" }
        (effDevice == "all" || name == effDevice) && sessionSearchMatch(s, q)
    }.sortedByDescending { it.startedAt }

    val grouped = filtered.groupBy { dayStart(it.startedAt) }.toList().sortedByDescending { it.first }

    val clearFilters: () -> Unit = {
        query = ""
        deviceFilter = "all"
    }

    QScreen(
        title = "记录",
        main = true,
        actions = {
            QIconButton(
                icon = "search",
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                size = 36.dp,
                iconSize = 19.dp,
                tint = if (searchOpen) p.primary else p.sub,
                bg = p.cardAlt,
                borderColor = p.border,
                description = "搜索会话"
            )
        },
        bottomBar = { AppBottomBar(controller, MainTab.LOGS) }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 18.dp)
        ) {
            if (searchOpen) {
                Box(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    QSearchBox(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索会话：编号、设备、采样点、操作人、备注"
                    )
                }
            }

            // 本地日志存储卡
            QCard(radius = 16.dp, padding = PaddingValues(horizontal = 15.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(p.tealSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        QIcon("history", 20.dp, p.teal)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                        QText("本地日志", size = 14.sp, weight = FontWeight.SemiBold)
                        QText(
                            text = sessions.size.toString() + " 个会话 · " + retentionLabel,
                            size = 12.sp,
                            color = p.sub,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                        QText(fmtSize(dbBytes), size = 15.sp, weight = FontWeight.Bold, mono = true, maxLines = 1)
                        QText("本机占用", size = 10.5.sp, color = p.faint, modifier = Modifier.padding(top = 1.dp))
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 11.dp)) {
                    QProgress(
                        fraction = if (quota > 0) (dbBytes.toFloat() / quota.toFloat()).coerceIn(0f, 1f) else 0f,
                        color = p.teal
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    QText(
                        text = "上限约 " + fmtSize(quota) + " · 可在设置中调整保留策略",
                        size = 10.8.sp,
                        color = p.faint,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    QInlineButton(
                        text = "日志设置 ›",
                        onClick = { controller.switchTab(Screen.Settings) },
                        size = 12.sp
                    )
                }

                if (cur != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (p.dark) p.primarySoft.copy(alpha = 0.55f) else Color(0xFFF2F8FF))
                            .clickable { controller.navigate(Screen.Terminal) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(p.green))
                        Column(modifier = Modifier.weight(1f).padding(start = 9.dp)) {
                            QText("进行中 · " + cur.id, size = 12.5.sp, weight = FontWeight.SemiBold, color = if (p.dark) p.primary else Color(0xFF164F9F), maxLines = 1)
                            QText(
                                text = cur.deviceName.ifBlank { "未命名设备" } + " · " +
                                    Fmt.duration((tick - cur.startedAt).coerceAtLeast(0)) + " · " + (cur.txCount + cur.rxCount) + " 帧",
                                size = 11.5.sp,
                                color = p.sub,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 1.dp)
                            )
                        }
                        QText("进入终端 ›", size = 11.5.sp, color = p.primary, weight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }

            QSectionLabel(
                text = "会话",
                trailing = {
                    QInlineButton(
                        text = "导出筛选结果 (" + filtered.size + ")",
                        onClick = {
                            if (filtered.isEmpty()) controller.toast("当前没有可导出的会话")
                            else exportOpen = true
                        },
                        size = 12.sp
                    )
                }
            )

            if (sessions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QChip("全部", effDevice == "all", { deviceFilter = "all" })
                    deviceNames.forEach { name ->
                        QChip(if (name.length > 8) name.take(8) + "…" else name, effDevice == name, { deviceFilter = name })
                    }
                }
            }

            if (sessions.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                QCard(radius = 16.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 26.dp)) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.surface3),
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon("history", 28.dp, p.faint)
                        }
                        QText("还没有会话记录", size = 16.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
                        QText(
                            "连接设备后会自动创建会话，收发帧会记录在这里并可导出。",
                            size = 12.5.sp,
                            color = p.sub,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                        QButton(
                            text = "扫描附近设备",
                            onClick = { controller.navigate(Screen.Scan) },
                            icon = "scan",
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                            height = 42.dp,
                            size = 13.sp
                        )
                    }
                }
            } else if (filtered.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                QCard(radius = 16.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.surface3),
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon("search", 28.dp, p.sub)
                        }
                        QText("没有匹配的会话", size = 15.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center)
                        QButton(
                            text = "清除筛选",
                            onClick = clearFilters,
                            kind = QButtonKind.SECONDARY,
                            modifier = Modifier.padding(top = 10.dp),
                            height = 34.dp,
                            size = 12.sp
                        )
                    }
                }
            } else {
                grouped.forEach { (day, list) ->
                    QSectionLabel(
                        text = dayGroupLabel(day),
                        trailing = {
                            QText(list.size.toString() + " 个会话", size = 11.5.sp, color = p.faint, maxLines = 1)
                        }
                    )
                    list.forEach { s ->
                        SessionCard(session = s, onClick = { controller.navigate(Screen.SessionDetail(s.id)) })
                    }
                }
            }
        }
    }

    if (exportOpen) {
        QSheet(
            title = "导出筛选结果",
            desc = "共 " + filtered.size + " 个会话" +
                (if (effDevice != "all") " · 设备 " + effDevice else "") +
                (if (q.isNotEmpty()) " · 搜索“" + query.trim() + "”" else ""),
            onDismiss = { exportOpen = false }
        ) {
            ExportFormatOption(format = ExportFormat.JSON, selected = null) { startBundleExport(controller, ctx, filtered, ExportFormat.JSON, exportLauncher, { pendingName = it }, { pendingContent = it }); exportOpen = false }
            ExportFormatOption(format = ExportFormat.CSV, selected = null) { startBundleExport(controller, ctx, filtered, ExportFormat.CSV, exportLauncher, { pendingName = it }, { pendingContent = it }); exportOpen = false }
            ExportFormatOption(format = ExportFormat.TXT, selected = null) { startBundleExport(controller, ctx, filtered, ExportFormat.TXT, exportLauncher, { pendingName = it }, { pendingContent = it }); exportOpen = false }
            QButton(
                text = "取消",
                onClick = { exportOpen = false },
                kind = QButtonKind.SECONDARY,
                modifier = Modifier.fillMaxWidth().padding(top = 15.dp),
                height = 46.dp
            )
        }
    }
}

private fun startBundleExport(
    controller: AppController,
    ctx: android.content.Context,
    sessions: List<Session>,
    format: ExportFormat,
    launcher: androidx.activity.result.ActivityResultLauncher<String>,
    setName: (String) -> Unit,
    setContent: (String) -> Unit
) {
    try {
        val items = sessions.map { s -> s to controller.repo.framesForSession(s.id) }
        val content = SessionExporter.buildBundle(format, items, true, true)
        val name = "qingliu_logs_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + "." + format.ext
        setName(name)
        setContent(content)
        launcher.launch(name)
    } catch (e: Exception) {
        controller.toast("无法打开文件选择器")
    }
}

@Composable
private fun SessionCard(session: Session, onClick: () -> Unit) {
    val p = LocalPalette.current
    val ble = session.linkType == LinkType.BLE
    val frames = session.txCount + session.rxCount
    QCard(
        radius = 14.dp,
        padding = PaddingValues(start = 14.dp, end = 13.dp, top = 13.dp, bottom = 12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        onClick = onClick
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QText(session.id, size = 11.5.sp, color = p.sub, weight = FontWeight.SemiBold, mono = true, maxLines = 1)
            if (session.isRunning) {
                Row(
                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(p.greenSoft)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(p.green))
                    QText("进行中", size = 10.5.sp, color = p.green, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            QText(sessionTimeLabel(session), size = 11.sp, color = p.faint, maxLines = 1)
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(9.dp)).background(if (ble) p.tealSoft else p.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                QIcon(if (ble) "ble" else "bluetooth", 15.dp, if (ble) p.teal else p.primary)
            }
            QText(
                text = session.deviceName.ifBlank { "未命名设备" } + (if (session.site.isNotBlank()) " · " + session.site else ""),
                size = 14.5.sp,
                weight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 7.dp)
            )
        }
        val meta = session.linkType.label + " · " + frames + " 帧" + (if (session.operator.isNotBlank()) " · 操作人 " + session.operator else "")
        QText(meta, size = 11.5.sp, color = p.sub, maxLines = 1, modifier = Modifier.padding(top = 5.dp))
        if (session.note.isNotBlank()) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                QIcon("edit", 13.dp, p.faint, modifier = Modifier.padding(top = 1.dp))
                QText(session.note, size = 12.sp, color = p.sub, lineHeight = 18.sp, maxLines = 2, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun ExportFormatOption(format: ExportFormat, selected: Boolean?, onClick: () -> Unit) {
    val p = LocalPalette.current
    val info: ExportFormatInfo = when (format) {
        ExportFormat.JSON -> ExportFormatInfo("JSON · 结构化日志", "字段完整，便于程序处理", "file-code", p.primary, p.primarySoft)
        ExportFormat.CSV -> ExportFormatInfo("CSV · 表格日志", "UTF-8 · 适合 Excel / WPS", "file-text", p.teal, p.tealSoft)
        ExportFormat.TXT -> ExportFormatInfo("TXT · 纯文本日志", "便于打印与粘贴", "clipboard", p.amber, p.amberSoft)
    }
    val title = info.title
    val desc = info.desc
    val icon = info.icon
    val tint = info.tint
    val bg = info.bg
    val isSel = selected == true
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (isSel) (if (p.dark) p.primarySoft else Color(0xFFF2F7FF)) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = if (isSel) 10.dp else 2.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 18.dp, tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
            QText(title, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
            QText(desc, size = 11.5.sp, color = p.sub, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        if (selected == null) {
            QIcon("chevron-right", 18.dp, p.faint)
        } else {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape)
                    .background(if (isSel) p.primary else Color.Transparent)
                    .border(1.8.dp, if (isSel) p.primary else Color(0xFFB7C2CF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSel) QIcon("check", 13.dp, Color.White)
            }
        }
    }
}

private data class ExportFormatInfo(
    val title: String,
    val desc: String,
    val icon: String,
    val tint: Color,
    val bg: Color
)

@Composable
fun SessionDetailScreen(controller: AppController, sessionId: String) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val settings by controller.settingsFlow.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    val session = sessions.firstOrNull { it.id == sessionId }

    if (session == null) {
        QScreen(title = "会话详情", onBack = { controller.back() }) {
            Column(modifier = Modifier.padding(16.dp)) {
                QCard {
                    QText("会话不存在或已删除", size = 14.sp, color = p.sub)
                }
            }
        }
        return
    }

    var frames by remember { mutableStateOf(controller.repo.framesForSession(sessionId)) }
    LaunchedEffect(session.txCount, session.rxCount, session.endedAt) {
        frames = controller.repo.framesForSession(sessionId)
    }

    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var exportOpen by remember { mutableStateOf(false) }
    var sessionOpen by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(ExportFormat.JSON) }
    var includeMeta by remember { mutableStateOf(true) }
    var includeRaw by remember { mutableStateOf(true) }
    var pendingName by remember { mutableStateOf("") }
    var pendingContent by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingContent.toByteArray(Charsets.UTF_8))
                }
                controller.toast("已导出 " + pendingName)
            } catch (e: Exception) {
                controller.toast("导出失败：" + (e.message ?: "写入文件失败"))
            }
        }
    }

    val q = search.trim().lowercase()
    val compactQ = q.replace(" ", "")
    val visibleFrames = frames.filter { f ->
        val okFilter = when (filter) {
            "risk" -> f.risk
            "error" -> f.error
            "tx" -> f.direction == "TX"
            "rx" -> f.direction == "RX"
            else -> true
        }
        val okQ = q.isEmpty() ||
            f.bytesHex.lowercase().contains(q) ||
            (compactQ.isNotEmpty() && f.bytesHex.lowercase().replace(" ", "").contains(compactQ)) ||
            f.textPreview.lowercase().contains(q) ||
            f.note.lowercase().contains(q) ||
            f.direction.lowercase() == q
        okFilter && okQ
    }
    val noQuery = filter == "all" && q.isEmpty()
    val shownFrames: List<FrameRecord> = if (noQuery && visibleFrames.size > 300) visibleFrames.takeLast(300) else visibleFrames
    val countLabel = when {
        !noQuery -> "匹配 " + visibleFrames.size + " 条"
        visibleFrames.size > 300 -> "最近 " + shownFrames.size + " 条 / " + frames.size + " 帧"
        else -> "共 " + frames.size + " 帧"
    }

    val totalBytes = remember(frames) { frames.sumOf { frameTokenCount(it).toLong() } }
    val sizeText = fmtSize(totalBytes)
    val txTotal = remember(frames) { frames.count { it.direction == "TX" } }
    val rxTotal = remember(frames) { frames.count { it.direction == "RX" } }

    val exportContent = remember(format, frames, includeMeta, includeRaw, session) {
        SessionExporter.build(format, session, frames, includeMeta, includeRaw)
    }
    val previewLabel = when (format) {
        ExportFormat.JSON -> "JSON · field-session/v1"
        ExportFormat.CSV -> "CSV · UTF-8 with BOM"
        ExportFormat.TXT -> "TXT · 纯文本"
    }

    val doExportFile = {
        val name = "qingliu_" + session.id + "." + format.ext
        pendingName = name
        pendingContent = exportContent
        try {
            exportLauncher.launch(name)
        } catch (e: Exception) {
            controller.toast("无法打开文件选择器")
        }
    }
    val doShare = {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "清流串口会话 " + session.id)
                putExtra(Intent.EXTRA_TEXT, exportContent)
            }
            ctx.startActivity(Intent.createChooser(intent, "分享会话").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            controller.toast("无法分享")
        }
    }

    QScreen(
        title = "会话详情",
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "download",
                onClick = { exportOpen = true },
                size = 34.dp,
                iconSize = 18.dp,
                tint = p.sub,
                bg = Color.Transparent,
                borderColor = null,
                description = "导出会话"
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    QButton(
                        text = "现场信息",
                        onClick = { sessionOpen = true },
                        modifier = Modifier.weight(1f),
                        kind = QButtonKind.SECONDARY,
                        height = 46.dp,
                        icon = "edit"
                    )
                    QButton(
                        text = "导出日志",
                        onClick = { exportOpen = true },
                        modifier = Modifier.weight(1f),
                        height = 46.dp,
                        icon = "download"
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // 会话摘要卡
            QCard(radius = 16.dp, padding = PaddingValues(horizontal = 15.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    QText(session.id, size = 12.sp, color = p.sub, weight = FontWeight.SemiBold, mono = true, maxLines = 1)
                    if (session.isRunning) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp)).background(p.greenSoft)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(p.green))
                            QText("进行中", size = 10.5.sp, color = p.green, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    val durMin = if (session.endedAt > 0) ((session.endedAt - session.startedAt) / 60000L).coerceAtLeast(0) else 0L
                    val timeLabel = if (session.isRunning) {
                        hmLabel(session.startedAt) + " 起"
                    } else {
                        hmLabel(session.startedAt) + "–" + hmLabel(session.endedAt) + " · " + durMin + " 分钟"
                    }
                    QText(timeLabel, size = 11.sp, color = p.faint, mono = true, maxLines = 1)
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ble = session.linkType == LinkType.BLE
                    Box(
                        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(if (ble) p.tealSoft else p.primarySoft),
                        contentAlignment = Alignment.Center
                    ) {
                        QIcon(if (ble) "ble" else "bluetooth", 15.dp, if (ble) p.teal else p.primary)
                    }
                    QText(
                        text = session.deviceName.ifBlank { "未命名设备" } + (if (session.site.isNotBlank()) " · " + session.site else ""),
                        size = 16.sp,
                        weight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(start = 7.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    QKv("样本编号", session.sampleId.ifBlank { "—" }, modifier = Modifier.weight(1f), mono = true, valueSize = 12.5.sp)
                    QKv("操作人", session.operator.ifBlank { "未填写" }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    QKv("链路 / 设备 MAC", session.linkType.label + " · " + session.mac, modifier = Modifier.weight(1f), valueSize = 11.5.sp)
                    QKv("记录量", frames.size.toString() + " 帧 · " + sizeText, modifier = Modifier.weight(1f))
                }
                Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(1.dp).background(p.line2))
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    QIcon("edit", 13.dp, p.faint)
                    QText(
                        text = session.note.ifBlank { "（无现场备注）" },
                        size = 12.sp,
                        color = if (session.note.isBlank()) p.faint else p.sub,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f).padding(start = 6.dp, end = 6.dp)
                    )
                    QInlineButton("编辑", onClick = { sessionOpen = true }, size = 12.sp)
                }
            }

            QSectionLabel(
                text = "收发记录",
                trailing = { QText(countLabel, size = 11.5.sp, color = p.faint, maxLines = 1) }
            )
            QSearchBox(value = search, onValueChange = { search = it }, placeholder = "搜索关键字或 HEX")
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QChip("全部", filter == "all", { filter = "all" }, small = true)
                QChip("高风险", filter == "risk", { filter = "risk" }, small = true)
                QChip("异常", filter == "error", { filter = "error" }, small = true)
                QChip("仅 TX", filter == "tx", { filter = "tx" }, small = true)
                QChip("仅 RX", filter == "rx", { filter = "rx" }, small = true)
            }

            if (shownFrames.isEmpty()) {
                QCard(radius = 16.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 20.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.surface3),
                            contentAlignment = Alignment.Center
                        ) {
                            QIcon("search", 28.dp, p.sub)
                        }
                        QText(
                            text = if (frames.isEmpty()) "本会话没有收发帧" else "没有匹配的记录",
                            size = 14.5.sp,
                            weight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 10.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                if (noQuery && visibleFrames.size > 300) {
                    QText(
                        "仅显示最近 " + shownFrames.size + " 帧，完整内容请导出。",
                        size = 11.sp,
                        color = p.faint,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                shownFrames.forEach { f ->
                    FrameRow(f, settings.displayEncoding)
                }
            }

            QButton(
                text = "删除会话",
                onClick = { showDelete = true },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                height = 44.dp,
                kind = QButtonKind.DANGER_SOFT
            )
        }
    }

    // ---------- 导出日志面板 ----------
    if (exportOpen) {
        QSheet(
            title = "导出会话日志",
            desc = session.id + " · " + session.deviceName.ifBlank { "未命名设备" } + " · " + frames.size + " 帧（TX " + txTotal + " / RX " + rxTotal + "）",
            onDismiss = { exportOpen = false }
        ) {
            ExportFormatOption(format = ExportFormat.JSON, selected = format == ExportFormat.JSON) { format = ExportFormat.JSON }
            ExportFormatOption(format = ExportFormat.CSV, selected = format == ExportFormat.CSV) { format = ExportFormat.CSV }
            ExportFormatOption(format = ExportFormat.TXT, selected = format == ExportFormat.TXT) { format = ExportFormat.TXT }

            QSectionLabel("包含内容")
            QGroupCard {
                QRow(
                    title = "现场元信息",
                    subtitle = "采样点、样本编号、操作人、备注",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    trailing = { QSwitch(checked = includeMeta, onCheckedChange = { includeMeta = it }) }
                )
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(p.line2))
                QRow(
                    title = "原始 HEX 与文本解码",
                    subtitle = "关闭后仅导出时间与方向",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    trailing = { QSwitch(checked = includeRaw, onCheckedChange = { includeRaw = it }) }
                )
            }

            QSectionLabel(
                text = "格式预览",
                trailing = { QText(previewLabel, size = 11.5.sp, color = p.faint, maxLines = 1) }
            )
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F2036)).padding(12.dp)
            ) {
                val previewText = if (exportContent.length > 1500) exportContent.take(1500) + "\n…（完整内容请导出后查看）" else exportContent
                QText(
                    text = previewText,
                    size = 10.5.sp,
                    color = Color(0xFFD7E8FF),
                    mono = true,
                    lineHeight = 16.sp,
                    maxLines = 70
                )
            }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QButton(
                    text = "分享",
                    onClick = { doShare() },
                    icon = "share",
                    kind = QButtonKind.SECONDARY,
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
                QButton(
                    text = "导出到文件",
                    onClick = { doExportFile() },
                    icon = "download",
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    }

    // ---------- 现场信息面板 ----------
    if (sessionOpen) {
        var sSite by remember { mutableStateOf(session.site) }
        var sOperator by remember { mutableStateOf(session.operator) }
        var sSample by remember { mutableStateOf(session.sampleId) }
        var sNote by remember { mutableStateOf(session.note) }
        QSheet(title = "现场信息", desc = "随日志导出", onDismiss = { sessionOpen = false }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QField(value = sSite, onValueChange = { sSite = it }, label = "采样点", placeholder = "如 取水口 2#", modifier = Modifier.weight(1f))
                QField(value = sOperator, onValueChange = { sOperator = it }, label = "操作人", placeholder = "如 陈工", modifier = Modifier.weight(1f))
            }
            QField(value = sSample, onValueChange = { sSample = it }, label = "样本编号", mono = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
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
                    text = "保存修改",
                    onClick = {
                        controller.repo.updateSession(
                            session.copy(
                                site = sSite.trim(),
                                operator = sOperator.trim(),
                                sampleId = sSample.trim(),
                                note = sNote.trim()
                            )
                        )
                        sessionOpen = false
                        controller.toast("已保存")
                    },
                    icon = "check",
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    }

    if (showDelete) {
        QDialog(
            title = "删除会话",
            onDismiss = { showDelete = false },
            confirmText = "删除",
            danger = true,
            onConfirm = {
                showDelete = false
                controller.repo.deleteSession(sessionId)
                controller.toast("已删除会话")
                controller.back()
            },
            content = {
                QText("将删除该会话及其 " + frames.size + " 帧收发记录，不可恢复。", size = 13.sp, color = p.sub, lineHeight = 20.sp)
            }
        )
    }
}
