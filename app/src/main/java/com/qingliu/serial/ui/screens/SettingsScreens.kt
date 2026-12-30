package com.qingliu.serial.ui.screens

import android.content.Context
import android.content.Intent
import android.Manifest
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.Screen
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.DisplayEncoding
import com.qingliu.serial.core.model.HexCase
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.ThemeMode
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.MainTab
import com.qingliu.serial.ui.Permissions
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QDialog
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSelectOption
import com.qingliu.serial.ui.QSelectSheet
import com.qingliu.serial.ui.QSettingDivider
import com.qingliu.serial.ui.QSettingRow
import com.qingliu.serial.ui.QSwitch
import com.qingliu.serial.ui.QText
import java.util.Locale

private fun openAppDetails(context: Context) {
    try {
        val intent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

private fun retentionLabel(days: Int, sessions: Int): String =
    if (days >= 36500) "不自动清理" else days.toString() + " 天 / " + sessions + " 个会话"

@Composable
fun SettingsScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val settings by controller.settingsFlow.collectAsState()
    val sessions by controller.repo.sessions.collectAsState()
    var picker by remember { mutableStateOf<String?>(null) }
    var showClearLogs by remember { mutableStateOf(false) }
    var showClearHistory by remember { mutableStateOf(false) }

    val dbSize = remember(sessions.size) {
        try {
            ctx.getDatabasePath("qingliu.db").length()
        } catch (_: Exception) {
            0L
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(controller.repo.exportConfigJson().toByteArray(Charsets.UTF_8))
                }
                controller.toast("已导出配置")
            } catch (e: Exception) {
                controller.toast("导出失败：" + (e.message ?: "写入失败"))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val result = controller.repo.importConfigJson(text)
                controller.toast("已导入 " + result.first + " 台设备、" + result.second + " 条命令")
            } catch (e: Exception) {
                controller.toast("导入失败：" + (e.message ?: "文件格式有误"))
            }
        }
    }

    QScreen(
        title = "设置",
        main = true,
        actions = {
            QIconButton(
                icon = "shield-check",
                onClick = { controller.navigate(Screen.Privacy) },
                tint = p.teal,
                bg = p.tealSoft,
                description = "隐私与权限"
            )
        },
        bottomBar = { AppBottomBar(controller, MainTab.SETTINGS) }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            val privacyShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier.fillMaxWidth().clip(privacyShape)
                    .background(
                        if (p.dark) Brush.linearGradient(listOf(p.tealSoft, p.primarySoft))
                        else Brush.linearGradient(listOf(Color(0xFFECFAF6), Color(0xFFF2F7FF)))
                    )
                    .border(1.dp, if (p.dark) p.border else Color(0x290A9486), privacyShape)
                    .clickable { controller.navigate(Screen.Privacy) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(p.tealSoft),
                    contentAlignment = Alignment.Center
                ) {
                    QIcon("lock", 20.dp, p.teal)
                }
                QText(
                    "隐私与权限",
                    size = 15.sp,
                    weight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp).weight(1f)
                )
                QIcon("chevron-right", 18.dp, p.teal)
            }

            QSectionLabel("权限与设备状态")
            QGroupCard {
                val btGranted = Permissions.hasBluetooth(ctx)
                QSettingRow(
                    icon = "bluetooth",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "附近设备权限",
                    subtitle = "扫描并连接蓝牙",
                    trailingText = if (btGranted) "已允许" else "未授权",
                    trailingColor = if (btGranted) p.green else p.danger,
                    trailingIcon = if (btGranted) "check" else null,
                    trailingIconTint = p.green,
                    showChevron = true,
                    onClick = { openAppDetails(ctx) }
                )
                QSettingDivider()
                val notifGranted = if (Build.VERSION.SDK_INT >= 33) {
                    Permissions.isGranted(ctx, Manifest.permission.POST_NOTIFICATIONS)
                } else true
                QSettingRow(
                    icon = "info",
                    iconTint = p.violet,
                    iconBg = p.violetSoft,
                    title = "通知权限",
                    subtitle = "连接期间显示设备与断线提醒",
                    trailingText = if (notifGranted) "已允许" else "未授权",
                    trailingColor = if (notifGranted) p.green else p.danger,
                    trailingIcon = if (notifGranted) "check" else null,
                    trailingIconTint = p.green,
                    showChevron = true,
                    onClick = {
                        try {
                            val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, ctx.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(intent)
                        } catch (_: Exception) {
                            openAppDetails(ctx)
                        }
                    }
                )
                QSettingDivider()
                val btOn = controller.scanner.isBluetoothEnabled()
                QSettingRow(
                    icon = "bluetooth",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "系统蓝牙",
                    trailingText = if (btOn) "已开启" else "未开启",
                    trailingColor = if (btOn) p.green else p.danger,
                    trailingIcon = if (btOn) "check" else null,
                    trailingIconTint = p.green,
                    onClick = {
                        try {
                            ctx.startActivity(Intent(AndroidSettings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                            controller.toast("无法打开系统设置")
                        }
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield",
                    iconTint = p.amber,
                    iconBg = p.amberSoft,
                    title = "后台保活自检",
                    trailingText = "建议检查",
                    trailingColor = p.amber,
                    showChevron = true,
                    onClick = {
                        try {
                            ctx.startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                            openAppDetails(ctx)
                        }
                    }
                )
            }

            QSectionLabel("连接与保活")
            QGroupCard {
                QSettingRow(
                    icon = "refresh",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "断线自动重连",
                    subtitle = "不自动重发指令",
                    trailing = {
                        QSwitch(
                            checked = settings.autoReconnect,
                            onCheckedChange = { v -> controller.settingsStore.update { it.copy(autoReconnect = v) } }
                        )
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield-check",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "前台服务保活",
                    trailing = {
                        QSwitch(
                            checked = settings.foregroundService,
                            onCheckedChange = { v ->
                                controller.settingsStore.update { it.copy(foregroundService = v) }
                                controller.onSettingsChangedTriggers()
                            }
                        )
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "timer",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "重连退避",
                    subtitle = "最多 3 次 · 手动重连不受限",
                    trailingText = "1 / 2 / 4 秒"
                )
            }

            QSectionLabel("发送默认值")
            QGroupCard {
                QSettingRow(
                    icon = "eye",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "普通指令发送前预览",
                    trailing = {
                        QSwitch(
                            checked = settings.previewNormal,
                            onCheckedChange = { v -> controller.settingsStore.update { it.copy(previewNormal = v) } }
                        )
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "hash",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "默认输入模式",
                    trailingText = settings.defaultInputMode.label,
                    showChevron = true,
                    onClick = { picker = "inputMode" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "file-text",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "默认显示编码",
                    trailingText = settings.displayEncoding.label,
                    showChevron = true,
                    onClick = { picker = "displayEncoding" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield-check",
                    iconTint = p.amber,
                    iconBg = p.amberSoft,
                    title = "默认追加校验",
                    trailingText = settings.defaultChecksum.label,
                    showChevron = true,
                    onClick = { picker = "checksum" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "timer",
                    iconTint = p.violet,
                    iconBg = p.violetSoft,
                    title = "最小发送间隔",
                    trailingText = settings.minGapMs.toString() + " ms",
                    showChevron = true,
                    onClick = { picker = "gap" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "timer",
                    iconTint = p.violet,
                    iconBg = p.violetSoft,
                    title = "同帧冷却",
                    trailingText = settings.cooldownMs.toString() + " ms",
                    showChevron = true,
                    onClick = { picker = "cooldown" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "shield",
                    iconTint = p.danger,
                    iconBg = p.dangerSoft,
                    title = "高风险二次确认",
                    subtitle = "每次按住确认",
                    trailingText = "始终开启",
                    trailingColor = p.danger,
                    trailingIcon = "lock",
                    trailingIconTint = p.danger
                )
            }

            QSectionLabel("日志与存储")
            QGroupCard {
                QSettingRow(
                    icon = "history",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "自动清理",
                    trailingText = retentionLabel(settings.retentionDays, settings.retentionSessions),
                    showChevron = true,
                    onClick = { picker = "retention" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "refresh",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "立即清理过期记录",
                    showChevron = true,
                    onClick = {
                        val s = controller.settingsStore.settings.value
                        controller.repo.pruneLogs(s.retentionDays, s.retentionSessions)
                        controller.toast("已清理过期记录")
                    }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "folder",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "当前占用",
                    trailingText = formatSize(dbSize)
                )
                QSettingDivider()
                QSettingRow(
                    icon = "download",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "导出配置（JSON）",
                    subtitle = "档案、命令与默认值，不含日志",
                    showChevron = true,
                    onClick = { exportLauncher.launch("qingliu-config.json") }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "upload",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "导入配置（JSON）",
                    subtitle = "合并到当前数据，不自动发送命令",
                    showChevron = true,
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "trash",
                    iconTint = p.danger,
                    iconBg = p.dangerSoft,
                    title = "清空全部日志",
                    titleColor = p.danger,
                    showChevron = true,
                    onClick = { showClearLogs = true }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "trash",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "清空发送历史",
                    showChevron = true,
                    onClick = { showClearHistory = true }
                )
            }

            QSectionLabel("外观与关于")
            QGroupCard {
                QSettingRow(
                    icon = "eye",
                    iconTint = p.violet,
                    iconBg = p.violetSoft,
                    title = "主题",
                    trailingText = settings.theme.label,
                    showChevron = true,
                    onClick = { picker = "theme" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "hash",
                    iconTint = p.primary,
                    iconBg = p.primarySoft,
                    title = "HEX 字母",
                    trailingText = settings.hexCase.label,
                    showChevron = true,
                    onClick = { picker = "hexCase" }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "book",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "开源许可",
                    subtitle = "MIUIX 0.9.4 · Apache-2.0",
                    showChevron = true,
                    onClick = { controller.navigate(Screen.Privacy) }
                )
                QSettingDivider()
                QSettingRow(
                    icon = "info",
                    iconTint = p.sub,
                    iconBg = p.surface3,
                    title = "版本",
                    trailingText = "1.0.0 (100)"
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    when (picker) {
        "inputMode" -> QSelectSheet(
            title = "默认输入模式",
            desc = "新设备与新会话的默认输入方式",
            options = listOf(
                QSelectOption(InputMode.HEX, "HEX", "十六进制字节", "hash", p.primary, p.primarySoft),
                QSelectOption(InputMode.TEXT, "文本", "按编码与行结束符发送", "file-text", p.teal, p.tealSoft)
            ),
            selected = settings.defaultInputMode,
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(defaultInputMode = v) }
                controller.toast("默认输入模式：" + v.label)
            }
        )
        "displayEncoding" -> QSelectSheet(
            title = "默认显示编码",
            desc = "日志的主显示方式",
            options = DisplayEncoding.values().map { e ->
                QSelectOption(e, e.label, e.desc, "file-text", p.teal, p.tealSoft)
            },
            selected = settings.displayEncoding,
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(displayEncoding = v) }
                controller.toast("默认显示编码：" + v.label)
            }
        )
        "checksum" -> QSelectSheet(
            title = "默认追加校验",
            desc = "新设备档案的初始值",
            options = listOf(
                QSelectOption(ChecksumAlgo.NONE, "无", "不追加校验"),
                QSelectOption(ChecksumAlgo.CRC16_MODBUS, "CRC16-Modbus", "多项式 0xA001，初值 0xFFFF，小端"),
                QSelectOption(ChecksumAlgo.CRC8, "CRC8", "CRC-8/ATM · poly 0x07，初值 0x00"),
                QSelectOption(ChecksumAlgo.XOR, "XOR", "逐字节异或"),
                QSelectOption(ChecksumAlgo.SUM, "累加和", "逐字节求和")
            ),
            selected = settings.defaultChecksum,
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(defaultChecksum = v) }
                controller.toast("默认追加校验：" + v.label)
            }
        )
        "gap" -> {
            val gapValues = (listOf(50, 100, 200, 500) + settings.minGapMs).distinct()
            val gapDesc = mapOf(
                50 to "需确认设备能承受高速写入",
                100 to "默认，适合多数蓝牙串口设备",
                200 to "适合低速单片机或继电器设备",
                500 to "适合老旧的 9600 bps 设备"
            )
            QSelectSheet(
                title = "最小发送间隔",
                desc = "两次写入之间的最小间隔",
                options = gapValues.map { ms ->
                    QSelectOption(ms, ms.toString() + " ms", gapDesc[ms] ?: "当前使用值", "timer", p.violet, p.violetSoft)
                },
                selected = settings.minGapMs,
                onDismiss = { picker = null },
                onPick = { v ->
                    controller.settingsStore.update { it.copy(minGapMs = v) }
                    controller.toast("最小发送间隔：" + v + " ms")
                }
            )
        }
        "cooldown" -> {
            val coolValues = (listOf(200, 400, 800, 1200, 2000) + settings.cooldownMs).distinct()
            val coolDesc = mapOf(
                200 to "响应较快，适合轻量指令",
                400 to "较快的同帧冷却",
                800 to "默认，避免同帧连点",
                1200 to "更保守的防连点间隔",
                2000 to "高延迟设备或继电器场景"
            )
            QSelectSheet(
                title = "同帧冷却",
                desc = "同一帧在冷却时间内不会再次发送",
                options = coolValues.map { ms ->
                    QSelectOption(ms, ms.toString() + " ms", coolDesc[ms] ?: "当前使用值", "timer", p.violet, p.violetSoft)
                },
                selected = settings.cooldownMs,
                onDismiss = { picker = null },
                onPick = { v ->
                    controller.settingsStore.update { it.copy(cooldownMs = v) }
                    controller.toast("同帧冷却：" + v + " ms")
                }
            )
        }
        "retention" -> QSelectSheet(
            title = "日志自动清理",
            desc = "达上限时清理最旧的已结束会话",
            options = listOf(
                QSelectOption(Pair(7, 50), "7 天 / 50 个会话", "占用最小"),
                QSelectOption(Pair(30, 200), "30 天 / 200 个会话", "默认"),
                QSelectOption(Pair(90, 500), "90 天 / 500 个会话", "约 40–60 MB"),
                QSelectOption(Pair(36500, 1000000), "不自动清理（手动管理）", "全部手动删除")
            ),
            selected = if (settings.retentionDays >= 36500) Pair(36500, 1000000) else Pair(settings.retentionDays, settings.retentionSessions),
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(retentionDays = v.first, retentionSessions = v.second) }
                controller.toast("日志自动清理：" + retentionLabel(v.first, v.second))
            }
        )
        "theme" -> QSelectSheet(
            title = "主题",
            desc = "MIUIX 支持深色；原型仅展示浅色",
            options = listOf(
                QSelectOption(ThemeMode.SYSTEM, "跟随系统", "跟随系统深浅色", "eye", p.violet, p.violetSoft),
                QSelectOption(ThemeMode.LIGHT, "浅色", "明亮环境更清晰", "eye", p.violet, p.violetSoft),
                QSelectOption(ThemeMode.DARK, "深色", "夜间降低亮度", "eye", p.violet, p.violetSoft)
            ),
            selected = settings.theme,
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(theme = v) }
                controller.toast("主题：" + v.label)
            }
        )
        "hexCase" -> QSelectSheet(
            title = "HEX 字母",
            desc = "日志与发送预览中的十六进制大小写",
            options = listOf(
                QSelectOption(HexCase.UPPER, "大写", "A–F", "hash", p.primary, p.primarySoft),
                QSelectOption(HexCase.LOWER, "小写", "a–f", "hash", p.primary, p.primarySoft)
            ),
            selected = settings.hexCase,
            onDismiss = { picker = null },
            onPick = { v ->
                controller.settingsStore.update { it.copy(hexCase = v) }
                controller.toast("HEX 字母：" + v.label)
            }
        )
    }

    if (showClearLogs) {
        QDialog(
            title = "清空全部会话日志？",
            onDismiss = { showClearLogs = false },
            confirmText = "清空全部日志",
            danger = true,
            onConfirm = {
                showClearLogs = false
                controller.repo.clearAllLogs()
                controller.toast("已清空全部日志")
            },
            content = {
                QText(
                    "将删除 " + sessions.size + " 个会话及其收发记录（约 " + formatSize(dbSize) + "）。设备档案、快捷命令与设置会保留。不可撤销。",
                    size = 13.sp,
                    color = p.sub,
                    lineHeight = 20.sp
                )
            }
        )
    }

    if (showClearHistory) {
        QDialog(
            title = "清空发送历史",
            onDismiss = { showClearHistory = false },
            confirmText = "清空",
            danger = true,
            onConfirm = {
                showClearHistory = false
                controller.repo.clearHistory()
                controller.toast("已清空发送历史")
            },
            content = {
                QText("仅清空终端里的最近发送记录，不影响会话日志。", size = 13.sp, color = p.sub)
            }
        )
    }
}

@Composable
fun PrivacyScreen(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current

    QScreen(title = "隐私与权限", onBack = { controller.back() }) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QSectionLabel("权限清单")
            QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                val items = listOf(
                    Pair("BLUETOOTH_SCAN", "发现附近蓝牙设备（Android 12+）"),
                    Pair("BLUETOOTH_CONNECT", "连接设备、读取状态、读写 GATT 特征"),
                    Pair("ACCESS_FINE_LOCATION", "Android 11 及以下蓝牙扫描需要；不记录位置（仅 ≤ Android 11）"),
                    Pair("FOREGROUND_SERVICE", "连接期间保持蓝牙链路"),
                    Pair("FOREGROUND_SERVICE_CONNECTED_DEVICE", "已连接设备类型（Android 14+）"),
                    Pair("POST_NOTIFICATIONS", "Android 13+ 前台服务通知；拒绝后仍可连接（可选）"),
                    Pair("BLUETOOTH / BLUETOOTH_ADMIN", "Android 11 及以下蓝牙访问（仅 ≤ Android 11）")
                )
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                    }
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        QText(item.first, size = 12.sp, mono = true, weight = FontWeight.SemiBold)
                        QText(item.second, size = 12.sp, color = p.sub, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }

            QSectionLabel("数据在哪里")
            QCard(color = if (p.dark) p.card else Color(0xFF0D1A2C), padding = PaddingValues(16.dp)) {
                DataStep("1", "蓝牙收发", "内存与系统蓝牙栈处理，不落盘")
                Spacer(Modifier.height(14.dp))
                DataStep("2", "本机日志", "会话与 TX/RX 写入应用私有数据库，按保留策略清理")
                Spacer(Modifier.height(14.dp))
                DataStep("3", "由你主动导出", "仅在你导出或分享时，经系统组件写出 TXT / CSV / JSON")
            }

            QSectionLabel("第三方组件与许可")
            QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                LicenseRow("MIUIX（Miuix）0.9.4", "Apache-2.0")
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                LicenseRow("AndroidX / Jetpack Compose", "Apache-2.0")
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
                LicenseRow("Kotlin / 协程", "Apache-2.0")
            }

            QButton(
                "打开系统应用设置",
                onClick = { openAppDetails(ctx) },
                modifier = Modifier.fillMaxWidth(),
                height = 44.dp,
                size = 13.sp,
                kind = QButtonKind.SECONDARY
            )
            QText(
                "清流串口 1.0.0",
                size = 11.sp,
                color = p.faint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun DataStep(no: String, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            QText(no, size = 11.sp, color = Color.White, weight = FontWeight.Bold, mono = true)
        }
        Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
            QText(title, size = 14.sp, color = Color.White, weight = FontWeight.SemiBold)
            QText(desc, size = 12.sp, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun LicenseRow(title: String, license: String) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QText(title, size = 14.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, p.border, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            QText(license, size = 10.sp, color = p.sub)
        }
    }
}
