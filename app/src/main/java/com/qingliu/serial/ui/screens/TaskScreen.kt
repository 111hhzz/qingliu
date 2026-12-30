package com.qingliu.serial.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.LoopSettings
import com.qingliu.serial.Screen
import com.qingliu.serial.SeqSettings
import com.qingliu.serial.SeqStep
import com.qingliu.serial.StepKind
import com.qingliu.serial.TaskConfig
import com.qingliu.serial.TaskMode
import com.qingliu.serial.TaskRun
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.HexCase
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.protocol.FrameBuildResult
import com.qingliu.serial.core.protocol.FrameBuilder
import com.qingliu.serial.core.protocol.HexCodec
import com.qingliu.serial.core.transport.ConnectionState
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.QButton
import com.qingliu.serial.ui.QButtonKind
import com.qingliu.serial.ui.QBytesBar
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QGroupCard
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QIconButton
import com.qingliu.serial.ui.QInlineNumber
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QProgress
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
import java.util.Locale

private fun Modifier.taskDashed(color: Color, radius: Dp): Modifier = drawBehind {
    val w = 1.dp.toPx()
    val r = radius.toPx() - w / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(w / 2f, w / 2f),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(r.coerceAtLeast(0f), r.coerceAtLeast(0f)),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
    )
}

private fun endRuleShort(rule: FrameEndRule): String = if (rule == FrameEndRule.CRC_HEADER) "CRC·帧头" else rule.label

private fun endRuleDesc(rule: FrameEndRule): String = when (rule) {
    FrameEndRule.SILENCE_60MS -> "最后 1 字节后静默 60 ms"
    FrameEndRule.LINE_ENDING -> "收到 \\n 或 \\r\\n 结束"
    FrameEndRule.FIXED_LENGTH -> "收满固定长度结束"
    FrameEndRule.CRC_HEADER -> "按帧头、长度与 CRC 判定"
}

private fun secText(ms: Int): String {
    val s = ms / 1000.0
    return if (s == s.toLong().toDouble()) s.toLong().toString() else String.format(Locale.US, "%.1f", s)
}

private fun stepTitle(step: SeqStep, cmd: QuickCommand?): String =
    if (step.kind == StepKind.DELAY) "固定延时 " + step.delayMs + " ms" else (cmd?.name ?: "指令已删除")

@Composable
fun TasksScreen(controller: AppController) {
    val p = LocalPalette.current
    val commands by controller.repo.commands.collectAsState()
    val state by controller.connection.state.collectAsState()
    val cfg = controller.taskConfig
    val run = controller.taskRun
    val loop = cfg.loop
    val seq = cfg.sequence
    val running = run != null
    val normalCommands = commands.filter { !it.isHighRisk && !it.isEstop }
    val cmdMap = remember(commands) { commands.associateBy { it.id } }
    val connectedName = (state as? ConnectionState.Connected)?.profile?.name ?: "未连接设备"

    var loopSheet by remember { mutableStateOf(false) }
    var endRuleSheet by remember { mutableStateOf(false) }
    var addStepSheet by remember { mutableStateOf(false) }
    var stepMenu by remember { mutableStateOf<SeqStep?>(null) }
    var stepEdit by remember { mutableStateOf<SeqStep?>(null) }

    var intervalText by remember { mutableStateOf(loop.intervalMs.toString()) }
    var limitText by remember { mutableStateOf(loop.repeatLimit.toString()) }
    var timeoutText by remember { mutableStateOf(loop.timeoutMs.toString()) }
    var retryText by remember { mutableStateOf(loop.maxRetries.toString()) }
    var failText by remember { mutableStateOf(loop.failPauseCount.toString()) }
    var roundGapText by remember { mutableStateOf(seq.roundGapMs.toString()) }

    val setLoop: (LoopSettings) -> Unit = { l -> controller.updateTaskConfig(controller.taskConfig.copy(loop = l)) }
    val setSeq: (SeqSettings) -> Unit = { s -> controller.updateTaskConfig(controller.taskConfig.copy(sequence = s)) }

    LaunchedEffect(commands.size, loop.commandId, normalCommands.map { it.id }) {
        val cur = controller.taskConfig.loop
        if (normalCommands.isEmpty()) {
            if (cur.commandId != 0L) controller.updateTaskConfig(controller.taskConfig.copy(loop = cur.copy(commandId = 0)))
        } else if (normalCommands.none { it.id == cur.commandId }) {
            controller.updateTaskConfig(controller.taskConfig.copy(loop = cur.copy(commandId = normalCommands.first().id)))
        }
    }

    val loopCmd = normalCommands.firstOrNull { it.id == loop.commandId }
    val loopResult = loopCmd?.let { FrameBuilder.buildForCommand(it) }
    val totalMs = seq.steps.sumOf { s ->
        if (s.kind == StepKind.DELAY) s.delayMs else if (s.waitResponse) s.timeoutMs else 0
    }

    val switchMode: (TaskMode) -> Unit = { m ->
        if (m != controller.taskConfig.mode) {
            if (controller.taskRun != null) controller.stopTask(notify = false)
            controller.updateTaskConfig(controller.taskConfig.copy(mode = m))
        }
    }

    QScreen(
        title = "自动任务",
        subtitle = connectedName,
        onBack = { controller.back() },
        actions = {
            QIconButton(
                icon = "zap",
                onClick = { controller.navigate(Screen.Commands) },
                size = 36.dp,
                iconSize = 19.dp,
                tint = p.text,
                bg = Color.Transparent,
                borderColor = null,
                description = "快捷命令"
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().background(p.card.copy(alpha = 0.97f))) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    QButton(
                        text = if (running) "停止任务" else if (cfg.mode == TaskMode.LOOP) "开始循环发送" else "开始顺序任务",
                        icon = if (running) "stop" else "play",
                        kind = if (running) QButtonKind.DANGER else QButtonKind.PRIMARY,
                        onClick = { if (running) controller.stopTask() else controller.startCurrentTask() },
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
            // 运行状态卡片
            RunCard(run, connectedName)

            // 模式切换
            QSegmented(
                options = listOf(TaskMode.LOOP, TaskMode.SEQUENCE),
                selected = cfg.mode,
                label = { if (it == TaskMode.LOOP) "循环发送" else "顺序任务" },
                icon = { if (it == TaskMode.LOOP) "repeat" else "list" },
                onSelect = switchMode,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )

            if (cfg.mode == TaskMode.LOOP) {
                QSectionLabel("循环设置")
                QGroupCard {
                    QSettingRow(
                        icon = "zap",
                        iconTint = p.primary,
                        iconBg = p.primarySoft,
                        title = "发送指令",
                        trailingText = loopCmd?.name ?: "未选择",
                        trailingColor = if (loopCmd == null) p.faint else p.sub,
                        showChevron = true,
                        onClick = { loopSheet = true }
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(p.line2))
                    Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(p.surface3),
                                contentAlignment = Alignment.Center
                            ) {
                                QIcon("hash", 19.dp, p.sub)
                            }
                            QText("实际发送字节", size = 14.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (p.dark) p.cardAlt else Color.White).border(1.dp, p.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 9.dp, vertical = 8.dp)
                        ) {
                            when {
                                loopCmd == null -> QBytesBar(ByteArray(0), message = "请选择循环指令")
                                loopResult is FrameBuildResult.Ok -> QBytesBar(
                                    data = loopResult.payload,
                                    head = loopResult.headBytes,
                                    crc = loopResult.checksumBytes,
                                    tail = loopResult.tailBytes
                                )
                                else -> QBytesBar(ByteArray(0), message = "指令内容待完善", messageRisk = true)
                            }
                        }
                    }
                    QSettingDivider()
                    QSettingRow(
                        icon = "timer",
                        iconTint = p.violet,
                        iconBg = p.violetSoft,
                        title = "发送间隔",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                QInlineNumber(
                                    value = intervalText,
                                    onValueChange = { t ->
                                        intervalText = t
                                        setLoop(loop.copy(intervalMs = t.toIntOrNull() ?: 0))
                                    },
                                    width = 62.dp
                                )
                                Spacer(Modifier.width(5.dp))
                                QText("ms", size = 11.sp, color = p.faint)
                            }
                        }
                    )
                    QSettingDivider()
                    QSettingRow(
                        icon = "repeat",
                        iconTint = p.primary,
                        iconBg = p.primarySoft,
                        title = "重复次数",
                        subtitle = "0 = 无限循环",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                QInlineNumber(
                                    value = limitText,
                                    onValueChange = { t ->
                                        limitText = t
                                        setLoop(loop.copy(repeatLimit = t.toIntOrNull() ?: 0))
                                    },
                                    width = 62.dp
                                )
                                Spacer(Modifier.width(5.dp))
                                QText("次", size = 11.sp, color = p.faint)
                            }
                        }
                    )
                }

                QSectionLabel("响应与失败处理")
                QGroupCard {
                    QSettingRow(
                        icon = "activity",
                        iconTint = p.teal,
                        iconBg = p.tealSoft,
                        title = "发送后等待响应",
                        trailing = {
                            QSwitch(
                                checked = loop.waitResponse,
                                onCheckedChange = { on ->
                                    setLoop(loop.copy(waitResponse = on))
                                    controller.toast(if (on) "发送后等待完整响应再发下一条" else "不等待响应，按固定间隔连续发送")
                                }
                            )
                        }
                    )
                    QSettingDivider()
                    Box(modifier = Modifier.alpha(if (loop.waitResponse) 1f else 0.5f)) {
                        QSettingRow(
                            icon = "clock",
                            iconTint = p.amber,
                            iconBg = p.amberSoft,
                            title = "响应超时",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QInlineNumber(
                                        value = timeoutText,
                                        onValueChange = { t ->
                                            timeoutText = t
                                            setLoop(loop.copy(timeoutMs = t.toIntOrNull() ?: 0))
                                        },
                                        width = 62.dp,
                                        enabled = loop.waitResponse
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    QText("ms", size = 11.sp, color = p.faint)
                                }
                            }
                        )
                    }
                    QSettingDivider()
                    Box(modifier = Modifier.alpha(if (loop.waitResponse) 1f else 0.5f)) {
                        QSettingRow(
                            icon = "refresh",
                            iconTint = p.amber,
                            iconBg = p.amberSoft,
                            title = "最大重试次数",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QInlineNumber(
                                        value = retryText,
                                        onValueChange = { t ->
                                            retryText = t
                                            setLoop(loop.copy(maxRetries = t.toIntOrNull() ?: 0))
                                        },
                                        width = 54.dp,
                                        enabled = loop.waitResponse
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    QText("次", size = 11.sp, color = p.faint)
                                }
                            }
                        )
                    }
                    QSettingDivider()
                    QSettingRow(
                        icon = "filter",
                        iconTint = p.primary,
                        iconBg = p.primarySoft,
                        title = "帧结束判定",
                        trailingText = endRuleShort(loop.frameEndRule),
                        trailingColor = p.sub,
                        showChevron = true,
                        onClick = { endRuleSheet = true }
                    )
                    QSettingDivider()
                    Box(modifier = Modifier.alpha(if (loop.waitResponse) 1f else 0.5f)) {
                        QSettingRow(
                            icon = "alert",
                            iconTint = p.danger,
                            iconBg = p.dangerSoft,
                            title = "连续失败后暂停",
                            subtitle = "0 = 不暂停",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    QInlineNumber(
                                        value = failText,
                                        onValueChange = { t ->
                                            failText = t
                                            setLoop(loop.copy(failPauseCount = t.toIntOrNull() ?: 0))
                                        },
                                        width = 54.dp,
                                        enabled = loop.waitResponse
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    QText("次", size = 11.sp, color = p.faint)
                                }
                            }
                        )
                    }
                }
            } else {
                QSectionLabel(
                    text = "执行步骤",
                    trailing = {
                        QText(
                            text = seq.steps.size.toString() + " 步 · 预计约 " + secText(totalMs) + " 秒/轮",
                            size = 11.5.sp,
                            color = p.sub,
                            maxLines = 1
                        )
                    }
                )
                if (seq.steps.isEmpty()) {
                    QGroupCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp)) {
                            QText("还没有执行步骤", size = 14.sp, weight = FontWeight.SemiBold)
                            QText("添加普通指令或固定延时，按顺序依次执行。", size = 11.5.sp, color = p.sub, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                } else {
                    QGroupCard {
                        seq.steps.forEachIndexed { index, step ->
                            if (index > 0) QSettingDivider(inset = 14.dp)
                            StepRow(index = index, step = step, cmd = cmdMap[step.commandId], onMenu = { stepMenu = step })
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp)
                        .clip(RoundedCornerShape(12.dp)).background(p.card.copy(alpha = 0.55f))
                        .taskDashed(if (p.dark) p.faint else Color(0xFFC9D3DF), 12.dp)
                        .clickable { addStepSheet = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    QIcon("plus", 17.dp, p.primary)
                    Spacer(Modifier.width(6.dp))
                    QText("添加步骤", size = 13.5.sp, color = p.primary, weight = FontWeight.SemiBold)
                }

                Box(modifier = Modifier.padding(top = 10.dp)) {
                    QGroupCard {
                        QSettingRow(
                            icon = "repeat",
                            iconTint = p.violet,
                            iconBg = p.violetSoft,
                            title = "整组循环",
                            trailing = {
                                QSwitch(checked = seq.loop, onCheckedChange = { on -> setSeq(seq.copy(loop = on)) })
                            }
                        )
                        QSettingDivider()
                        Box(modifier = Modifier.alpha(if (seq.loop) 1f else 0.5f)) {
                            QSettingRow(
                                icon = "clock",
                                iconTint = p.sub,
                                iconBg = p.surface3,
                                title = "轮间间隔",
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        QInlineNumber(
                                            value = roundGapText,
                                            onValueChange = { t ->
                                                roundGapText = t
                                                setSeq(seq.copy(roundGapMs = t.toIntOrNull() ?: 0))
                                            },
                                            width = 62.dp,
                                            enabled = seq.loop
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        QText("ms", size = 11.sp, color = p.faint)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            QNotice(
                text = "高风险指令不可加入自动任务；断线即停，重连不续跑。",
                kind = QNoticeKind.AMBER,
                icon = "shield",
                modifier = Modifier.padding(top = 14.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (loopSheet) {
        if (normalCommands.isEmpty()) {
            QSheet(title = "循环发送指令", desc = "仅普通指令可选", onDismiss = { loopSheet = false }) {
                QNotice("暂无普通快捷命令。高风险与急停指令不可加入自动任务。", kind = QNoticeKind.AMBER, icon = "shield")
                QButton(
                    text = "去新建快捷命令",
                    onClick = { loopSheet = false; controller.navigate(Screen.Commands) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    height = 44.dp
                )
            }
        } else {
            QSelectSheet(
                title = "循环发送指令",
                desc = "仅普通指令可选",
                options = normalCommands.map { c ->
                    val sub = when (val r = FrameBuilder.buildForCommand(c)) {
                        is FrameBuildResult.Ok -> HexCodec.formatCase(r.bytes, HexCase.UPPER)
                        is FrameBuildResult.Error -> "无效应答/内容：" + r.message
                    }
                    QSelectOption(
                        value = c.id,
                        label = c.name,
                        desc = sub,
                        icon = "zap",
                        iconTint = p.primary,
                        iconBg = p.primarySoft
                    )
                },
                selected = loopCmd?.id,
                onDismiss = { loopSheet = false },
                onPick = { id ->
                    val picked = normalCommands.firstOrNull { it.id == id }
                    setLoop(loop.copy(commandId = id))
                    if (picked != null) controller.toast("循环发送指令已切换为「" + picked.name + "」")
                }
            )
        }
    }

    if (endRuleSheet) {
        QSelectSheet(
            title = "帧结束判定",
            options = FrameEndRule.entries.map { QSelectOption(value = it, label = it.label, desc = endRuleDesc(it)) },
            selected = loop.frameEndRule,
            onDismiss = { endRuleSheet = false },
            onPick = { rule ->
                setLoop(loop.copy(frameEndRule = rule))
                controller.toast("帧结束判定：" + rule.label)
            }
        )
    }

    if (addStepSheet) {
        QSheet(title = "添加步骤", onDismiss = { addStepSheet = false }) {
            val addStep: (SeqStep, String) -> Unit = { step, label ->
                val cur = controller.taskConfig
                val id = cur.nextStepId
                val withId = step.copy(id = id)
                controller.updateTaskConfig(
                    cur.copy(
                        sequence = cur.sequence.copy(steps = cur.sequence.steps + withId),
                        nextStepId = id + 1
                    )
                )
                addStepSheet = false
                controller.toast("已添加步骤：" + label)
            }
            if (normalCommands.isEmpty()) {
                QText("暂无普通快捷命令，可先添加固定延时或去新建命令。", size = 12.sp, color = p.sub, modifier = Modifier.padding(bottom = 8.dp))
            } else {
                normalCommands.forEach { c ->
                    TaskOptRow(
                        icon = "zap",
                        tint = p.primary,
                        bg = p.primarySoft,
                        title = c.name,
                        desc = "等待响应 · 超时 500 ms · 重试 2 次",
                        trailingIcon = "plus",
                        onClick = {
                            addStep(
                                SeqStep(id = 0, kind = StepKind.SEND, commandId = c.id, waitResponse = true, timeoutMs = 500, retries = 2),
                                c.name
                            )
                        }
                    )
                }
            }
            listOf(500, 1000, 1500).forEach { ms ->
                TaskOptRow(
                    icon = "clock",
                    tint = p.violet,
                    bg = p.violetSoft,
                    title = "固定延时 " + ms + " ms",
                    desc = "仅等待",
                    trailingIcon = "plus",
                    onClick = {
                        addStep(SeqStep(id = 0, kind = StepKind.DELAY, delayMs = ms), "固定延时 " + ms + " ms")
                    }
                )
            }
        }
    }

    stepMenu?.let { step ->
        val index = seq.steps.indexOfFirst { it.id == step.id }
        val title = stepTitle(step, cmdMap[step.commandId])
        QSheet(title = title, desc = if (index >= 0) "步骤 " + (index + 1) + " / " + seq.steps.size else null, onDismiss = { stepMenu = null }) {
            QGroupCard {
                TaskOptRow(
                    icon = "arrow-left",
                    tint = p.primary,
                    bg = p.primarySoft,
                    title = "上移",
                    desc = null,
                    trailingIcon = "chevron-right",
                    enabled = index > 0,
                    onClick = {
                        if (index > 0) {
                            val list = seq.steps.toMutableList()
                            val tmp = list[index - 1]
                            list[index - 1] = list[index]
                            list[index] = tmp
                            setSeq(seq.copy(steps = list))
                        }
                        stepMenu = null
                    }
                )
                QSettingDivider(inset = 14.dp)
                TaskOptRow(
                    icon = "arrow-right",
                    tint = p.primary,
                    bg = p.primarySoft,
                    title = "下移",
                    desc = null,
                    trailingIcon = "chevron-right",
                    enabled = index in 0 until seq.steps.size - 1,
                    onClick = {
                        if (index >= 0 && index < seq.steps.size - 1) {
                            val list = seq.steps.toMutableList()
                            val tmp = list[index + 1]
                            list[index + 1] = list[index]
                            list[index] = tmp
                            setSeq(seq.copy(steps = list))
                        }
                        stepMenu = null
                    }
                )
                QSettingDivider(inset = 14.dp)
                TaskOptRow(
                    icon = "edit",
                    tint = p.primary,
                    bg = p.primarySoft,
                    title = "编辑步骤",
                    desc = null,
                    trailingIcon = "chevron-right",
                    onClick = {
                        stepMenu = null
                        stepEdit = step
                    }
                )
                QSettingDivider(inset = 14.dp)
                TaskOptRow(
                    icon = "trash",
                    tint = p.danger,
                    bg = p.dangerSoft,
                    title = "删除步骤",
                    titleColor = p.danger,
                    desc = null,
                    trailingIcon = "chevron-right",
                    onClick = {
                        setSeq(seq.copy(steps = seq.steps.filter { it.id != step.id }))
                        stepMenu = null
                        controller.toast("已删除步骤")
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    stepEdit?.let { step ->
        StepEditSheet(
            step = step,
            cmdName = cmdMap[step.commandId]?.name,
            onDismiss = { stepEdit = null },
            onSave = { updated ->
                val cur = controller.taskConfig
                controller.updateTaskConfig(
                    cur.copy(sequence = cur.sequence.copy(steps = cur.sequence.steps.map { if (it.id == updated.id) updated else it }))
                )
                stepEdit = null
                controller.toast("步骤已保存")
            }
        )
    }
}

@Composable
private fun RunCard(run: TaskRun?, connectedName: String) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    if (run == null) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(shape).background(p.card)
                .border(1.dp, p.border, shape).padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(p.surface3),
                contentAlignment = Alignment.Center
            ) {
                QIcon("repeat", 21.dp, p.sub)
            }
            Column(modifier = Modifier.padding(start = 11.dp)) {
                QText("当前未运行", size = 14.5.sp, weight = FontWeight.SemiBold)
                QText(connectedName, size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 2.dp))
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().clip(shape).background(if (p.dark) p.card else Color.White)
                .border(1.dp, p.danger.copy(alpha = 0.32f), shape).padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(p.danger))
                QText(
                    run.stateLabel,
                    size = 12.sp,
                    color = p.danger,
                    weight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 7.dp).weight(1f),
                    maxLines = 1
                )
                QText(run.badge, size = 11.sp, color = p.danger, mono = true, weight = FontWeight.Bold)
            }
            QText(run.title, size = 18.sp, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 10.dp))
            QText(run.sub, size = 11.5.sp, color = p.sub, mono = true, maxLines = 2, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RunStat(run.stat1.first, run.stat1.second, Modifier.weight(1f))
                RunStat(run.stat2.first, run.stat2.second, Modifier.weight(1f))
                RunStat(run.stat3.first, run.stat3.second, Modifier.weight(1f))
            }
            QProgress(run.progress, p.danger, modifier = Modifier.padding(top = 12.dp))
            if (run.foot.isNotBlank()) {
                QText(run.foot, size = 11.sp, color = p.faint, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun RunStat(value: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier = modifier) {
        QText(value, size = 15.sp, weight = FontWeight.Bold, mono = true, maxLines = 1)
        QText(label, size = 11.sp, color = p.faint, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}

@Composable
private fun StepBadge(text: String, blue: Boolean = false) {
    val p = LocalPalette.current
    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (blue) p.primarySoft else p.surface3).padding(horizontal = 7.dp, vertical = 2.dp)) {
        QText(text, size = 10.sp, color = if (blue) p.primary else p.sub, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepRow(index: Int, step: SeqStep, cmd: QuickCommand?, onMenu: () -> Unit) {
    val p = LocalPalette.current
    val isDelay = step.kind == StepKind.DELAY
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier.size(26.dp).clip(CircleShape).background(if (isDelay) p.violetSoft else p.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            QText(
                (index + 1).toString(),
                size = 12.sp,
                weight = FontWeight.Bold,
                mono = true,
                color = if (isDelay) p.violet else p.primary
            )
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp, top = 2.dp)) {
            QText(
                text = stepTitle(step, cmd),
                size = 14.sp,
                weight = FontWeight.SemiBold,
                color = if (!isDelay && cmd == null) p.danger else p.text,
                maxLines = 1
            )
            FlowRow(
                modifier = Modifier.padding(top = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isDelay) {
                    StepBadge("不发送，仅等待")
                } else {
                    StepBadge(if (step.waitResponse) "发送后等待响应" else "仅发送", blue = step.waitResponse)
                    if (step.waitResponse) {
                        StepBadge("超时 " + step.timeoutMs + " ms")
                        StepBadge("重试 " + step.retries + " 次")
                    }
                }
            }
            if (!isDelay) {
                if (cmd == null) {
                    QText("指令已被删除，请编辑或删除该步骤", size = 10.8.sp, color = p.danger, modifier = Modifier.padding(top = 5.dp))
                } else {
                    when (val r = FrameBuilder.buildForCommand(cmd)) {
                        is FrameBuildResult.Ok -> QText(
                            HexCodec.formatCase(r.bytes, HexCase.UPPER),
                            size = 10.8.sp,
                            color = p.sub,
                            mono = true,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                        is FrameBuildResult.Error -> QText(
                            "无效：" + r.message,
                            size = 10.8.sp,
                            color = p.danger,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                }
            }
        }
        QIconButton(
            icon = "more-vertical",
            onClick = onMenu,
            size = 30.dp,
            iconSize = 16.dp,
            tint = p.faint,
            bg = Color.Transparent,
            borderColor = null,
            description = "步骤操作"
        )
    }
}

@Composable
private fun TaskOptRow(
    icon: String,
    tint: Color,
    bg: Color,
    title: String,
    desc: String?,
    trailingIcon: String? = null,
    titleColor: Color = LocalPalette.current.text,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            QIcon(icon, 18.dp, tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
            QText(title, size = 14.sp, weight = FontWeight.SemiBold, color = titleColor, maxLines = 1)
            if (!desc.isNullOrBlank()) {
                QText(desc, size = 11.5.sp, color = p.sub, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (trailingIcon != null) {
            QIcon(trailingIcon, 16.dp, p.faint)
        }
    }
}

@Composable
private fun StepEditSheet(
    step: SeqStep,
    cmdName: String?,
    onDismiss: () -> Unit,
    onSave: (SeqStep) -> Unit
) {
    val p = LocalPalette.current
    var waitResponse by remember(step.id) { mutableStateOf(step.waitResponse) }
    var timeoutText by remember(step.id) { mutableStateOf(step.timeoutMs.toString()) }
    var retryText by remember(step.id) { mutableStateOf(step.retries.toString()) }
    var delayText by remember(step.id) { mutableStateOf(step.delayMs.toString()) }
    var error by remember(step.id) { mutableStateOf<String?>(null) }
    val isDelay = step.kind == StepKind.DELAY

    QSheet(
        title = if (isDelay) "编辑固定延时" else "编辑步骤",
        desc = if (isDelay) "仅等待，不发送数据" else (cmdName ?: "指令已删除"),
        onDismiss = onDismiss
    ) {
        if (isDelay) {
            QField(
                value = delayText,
                onValueChange = { delayText = it.filter { ch -> ch.isDigit() } },
                label = "固定延时（ms）",
                placeholder = "500",
                mono = true,
                keyboardType = KeyboardType.Number,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            QGroupCard {
                QSettingRow(
                    icon = "activity",
                    iconTint = p.teal,
                    iconBg = p.tealSoft,
                    title = "发送后等待响应",
                    trailing = { QSwitch(checked = waitResponse, onCheckedChange = { waitResponse = it }) }
                )
            }
            if (waitResponse) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QField(
                        value = timeoutText,
                        onValueChange = { timeoutText = it.filter { ch -> ch.isDigit() } },
                        label = "响应超时（ms）",
                        placeholder = "500",
                        mono = true,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    QField(
                        value = retryText,
                        onValueChange = { retryText = it.filter { ch -> ch.isDigit() } },
                        label = "最大重试次数",
                        placeholder = "2",
                        mono = true,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (error != null) {
            QText(error ?: "", size = 12.sp, color = p.danger, modifier = Modifier.padding(top = 8.dp))
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f), kind = QButtonKind.SECONDARY, height = 44.dp)
            QButton(
                text = "保存修改",
                icon = "check",
                onClick = {
                    if (isDelay) {
                        val ms = delayText.toIntOrNull()
                        if (ms == null || ms !in 50..600000) {
                            error = "固定延时需为 50–600000 的整数毫秒"
                        } else {
                            onSave(step.copy(delayMs = ms))
                        }
                    } else {
                        val timeout = timeoutText.toIntOrNull()
                        val retries = retryText.toIntOrNull()
                        if (waitResponse && (timeout == null || timeout !in 50..60000)) {
                            error = "响应超时需为 50–60000 的整数毫秒"
                        } else if (waitResponse && (retries == null || retries !in 0..10)) {
                            error = "最大重试次数需为 0–10 的整数"
                        } else {
                            onSave(
                                step.copy(
                                    waitResponse = waitResponse,
                                    timeoutMs = timeout ?: step.timeoutMs,
                                    retries = retries ?: step.retries
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                height = 44.dp
            )
        }
    }
}
