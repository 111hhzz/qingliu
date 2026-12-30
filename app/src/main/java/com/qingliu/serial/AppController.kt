package com.qingliu.serial

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qingliu.serial.core.data.SerialRepository
import com.qingliu.serial.core.data.SettingsStore
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ProtocolMode
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.ScannedDevice
import com.qingliu.serial.core.model.Session
import com.qingliu.serial.core.protocol.FrameAssembler
import com.qingliu.serial.core.protocol.FrameBuildResult
import com.qingliu.serial.core.protocol.FrameBuilder
import com.qingliu.serial.core.protocol.HexCodec
import com.qingliu.serial.core.protocol.ModbusParseResult
import com.qingliu.serial.core.protocol.ModbusRtuMaster
import com.qingliu.serial.core.transport.BluetoothScanner
import com.qingliu.serial.core.transport.ConnectionManager
import com.qingliu.serial.core.transport.ConnectionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface Screen {
    data object Onboarding : Screen
    data object Home : Screen
    data object Scan : Screen
    data class Connect(
        val deviceId: Long = 0,
        val mac: String = "",
        val name: String = "",
        val linkType: LinkType? = null,
        val bonded: Boolean? = null
    ) : Screen
    data object Terminal : Screen
    data object Commands : Screen
    data class CommandEdit(val commandId: Long = 0) : Screen
    data object Tasks : Screen
    data object ProtocolTools : Screen
    data object Logs : Screen
    data class SessionDetail(val sessionId: String) : Screen
    data class DeviceProfileScreen(
        val deviceId: Long = 0,
        val prefillMac: String = "",
        val prefillName: String = "",
        val prefillLink: LinkType? = null
    ) : Screen
    data object Settings : Screen
    data object Privacy : Screen
}

enum class TaskMode { LOOP, SEQUENCE }

data class LoopSettings(
    val commandId: Long = 0,
    val intervalMs: Int = 1000,
    val repeatLimit: Int = 500,
    val waitResponse: Boolean = true,
    val timeoutMs: Int = 300,
    val maxRetries: Int = 2,
    val frameEndRule: FrameEndRule = FrameEndRule.SILENCE_60MS,
    val failPauseCount: Int = 3
)

enum class StepKind { SEND, DELAY }

data class SeqStep(
    val id: Long,
    val kind: StepKind,
    val commandId: Long = 0,
    val waitResponse: Boolean = true,
    val timeoutMs: Int = 500,
    val retries: Int = 2,
    val delayMs: Int = 500
)

data class SeqSettings(
    val steps: List<SeqStep> = emptyList(),
    val loop: Boolean = false,
    val roundGapMs: Int = 2000
)

data class TaskConfig(
    val mode: TaskMode = TaskMode.LOOP,
    val loop: LoopSettings = LoopSettings(),
    val sequence: SeqSettings = SeqSettings(),
    val nextStepId: Long = 1
)

data class TaskRun(
    val mode: TaskMode,
    val stateLabel: String,
    val badge: String,
    val title: String,
    val sub: String,
    val stat1: Pair<String, String>,
    val stat2: Pair<String, String>,
    val stat3: Pair<String, String>,
    val progress: Float,
    val foot: String
)

class AppController(context: Context) {
    private val appContext = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val repo = SerialRepository(appContext)
    val settingsStore = SettingsStore(appContext)
    val connection = ConnectionManager(appContext)
    val scanner = BluetoothScanner(appContext)

    val settingsFlow get() = settingsStore.settings

    val backStack = mutableStateListOf<Screen>()
    val displayFrames = mutableStateListOf<FrameRecord>()
    val scanResults = mutableStateListOf<ScannedDevice>()
    var commandDeviceId by mutableStateOf(0L)
    var taskConfig by mutableStateOf(loadTaskConfig())
        private set
    var taskRun by mutableStateOf<TaskRun?>(null)
        private set

    var scanning by mutableStateOf(false)
        private set
    var scanError by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<Pair<Long, String>?>(null)
        private set
    var connectedAt by mutableStateOf(0L)
        private set
    var clockTick by mutableStateOf(0L)
        private set
    var lastProfile by mutableStateOf<DeviceProfile?>(null)
        private set
    var pendingTerminalInput by mutableStateOf<String?>(null)
        private set

    private var currentSessionId: String? = null
    private var currentDevice: DeviceProfile? = null
    private var assembler: FrameAssembler? = null
    @Volatile
    private var lastTxAt = 0L
    private var scanJob: Job? = null
    private var taskJob: Job? = null
    private var taskToken = 0L
    @Volatile
    private var rxSeq = 0L

    init {
        backStack.add(if (settingsStore.settings.value.onboarded) Screen.Home else Screen.Onboarding)
        scope.launch {
            val s = settingsStore.settings.value
            repo.pruneLogs(s.retentionDays, s.retentionSessions)
        }
        scope.launch {
            connection.state.collect { st -> handleState(st) }
        }
        scope.launch {
            connection.incoming.collect { bytes -> handleIncoming(bytes) }
        }
        scope.launch {
            while (isActive) {
                delay(40)
                val asm = assembler
                if (asm != null) {
                    asm.onTick(System.currentTimeMillis()).forEach { recordRx(it) }
                }
            }
        }
        scope.launch {
            while (isActive) {
                delay(500)
                if (connectedAt > 0) clockTick = System.currentTimeMillis()
            }
        }
    }

    // ---------- navigation ----------
    fun navigate(screen: Screen) {
        if (backStack.lastOrNull() == screen) return
        backStack.add(screen)
    }

    fun replaceTop(screen: Screen) {
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
        backStack.add(screen)
    }

    fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun resetTo(screen: Screen) {
        backStack.clear()
        backStack.add(screen)
    }

    fun switchTab(screen: Screen) {
        if (backStack.size == 1 && backStack.firstOrNull() == screen) return
        stopScan()
        backStack.clear()
        backStack.add(screen)
    }

    /** 协议工具“去终端发送”：把组好的 HEX 帧带到终端输入框（HEX 模式）。 */
    fun openInTerminal(hex: String) {
        pendingTerminalInput = hex
        navigate(Screen.Terminal)
    }

    fun consumePendingTerminalInput(): String? {
        val v = pendingTerminalInput
        pendingTerminalInput = null
        return v
    }

    fun finishOnboarding() {
        settingsStore.update { it.copy(onboarded = true) }
        resetTo(Screen.Home)
    }

    fun toast(text: String) {
        message = Pair(System.nanoTime(), text)
    }

    fun clearMessage() {
        message = null
    }

    // ---------- connection state ----------
    private fun handleState(st: ConnectionState) {
        when (st) {
            is ConnectionState.Connected -> {
                if (currentSessionId == null) startSession(st.profile)
                syncForegroundService()
            }
            is ConnectionState.Connecting, is ConnectionState.Reconnecting -> {
                if (currentSessionId != null) endSession()
                stopTaskQuiet()
            }
            is ConnectionState.Disconnected -> {
                if (currentSessionId != null) endSession()
                stopTaskQuiet()
                ConnectedDeviceService.stop(appContext)
            }
            is ConnectionState.Failed -> {
                if (currentSessionId != null) endSession()
                stopTaskQuiet()
                ConnectedDeviceService.stop(appContext)
                toast("连接失败：" + st.message)
            }
        }
    }

    fun onSettingsChangedTriggers() {
        syncForegroundService()
    }

    private fun syncForegroundService() {
        val st = connection.state.value
        if (st is ConnectionState.Connected && settingsStore.settings.value.foregroundService) {
            ConnectedDeviceService.start(appContext, st.profile.name)
        } else {
            ConnectedDeviceService.stop(appContext)
        }
    }

    private fun startSession(profile: DeviceProfile) {
        val now = System.currentTimeMillis()
        val id = "S-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now)) + "-" + (now % 1000L).toString().padStart(3, '0')
        val session = Session(
            id = id,
            deviceId = profile.id,
            deviceName = profile.name,
            mac = profile.mac,
            linkType = profile.linkType,
            startedAt = now,
            endedAt = 0
        )
        repo.createSession(session)
        currentSessionId = id
        currentDevice = profile
        connectedAt = now
        clockTick = now
        displayFrames.clear()
        assembler = FrameAssembler(rule = profile.defaultFrameEnd, silenceMs = 60, fixedLength = 8)
        if (profile.id > 0) repo.touchDeviceConnected(profile.id, now)
    }

    private fun endSession() {
        val asm = assembler
        assembler = null
        if (asm != null) {
            val pending = asm.flush()
            if (pending != null && pending.isNotEmpty()) recordRx(pending)
        }
        val sid = currentSessionId
        currentSessionId = null
        connectedAt = 0
        if (sid != null) {
            repo.finishSession(sid, System.currentTimeMillis())
            val s = settingsStore.settings.value
            scope.launch { repo.pruneLogs(s.retentionDays, s.retentionSessions) }
        }
    }

    fun currentSession(): Session? {
        val sid = currentSessionId ?: return null
        return repo.sessions.value.firstOrNull { it.id == sid }
    }

    // ---------- receive / frames ----------
    private fun handleIncoming(bytes: ByteArray) {
        val asm = assembler ?: return
        asm.feed(bytes).forEach { recordRx(it) }
    }

    private fun recordRx(bytes: ByteArray) {
        rxSeq++
        val sid = currentSessionId ?: return
        val profile = currentDevice
        var note = ""
        var error = false
        if (profile?.defaultProtocol == ProtocolMode.MODBUS) {
            when (val p = ModbusRtuMaster.parseResponse(bytes)) {
                is ModbusParseResult.Ok -> {
                    note = if (p.registers.isNotEmpty()) {
                        "Modbus: " + p.registers.mapIndexed { i, v ->
                            "[" + i + "] " + v + " / 0x" + v.toString(16).uppercase().padStart(4, '0')
                        }.joinToString("  ")
                    } else {
                        "Modbus 写确认"
                    }
                }
                is ModbusParseResult.ExceptionResponse -> {
                    note = "Modbus 异常：" + p.message
                    error = true
                }
                is ModbusParseResult.Error -> {
                    note = "Modbus 解析：" + p.message
                    error = true
                }
            }
        }
        recordFrame("RX", bytes, sid, note, false, error)
    }

    private fun recordFrame(
        direction: String,
        bytes: ByteArray,
        sessionId: String,
        note: String,
        risk: Boolean,
        error: Boolean
    ) {
        val ts = System.currentTimeMillis()
        val hex = HexCodec.formatCase(bytes, settingsStore.settings.value.hexCase)
        val rec = FrameRecord(
            sessionId = sessionId,
            timestamp = ts,
            direction = direction,
            bytesHex = hex,
            format = "HEX",
            note = note,
            risk = risk,
            error = error,
            textPreview = textPreview(bytes)
        )
        repo.appendFrame(rec)
        displayFrames.add(rec)
        while (displayFrames.size > 600) displayFrames.removeAt(0)
    }

    private fun textPreview(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return try {
            val s = String(bytes, Charsets.UTF_8)
            if (s.isEmpty()) return ""
            var ok = true
            for (ch in s) {
                val c = ch.code
                if (c == 10 || c == 13 || c == 9) continue
                if (c < 32 || c == 127 || ch == 0xFFFD.toChar()) {
                    ok = false
                    break
                }
            }
            if (ok) s.trim() else ""
        } catch (e: Exception) {
            ""
        }
    }

    /** 清屏：只清空当前显示，不删除数据库中的会话记录。 */
    fun clearTerminalView() {
        displayFrames.clear()
    }

    // ---------- connect / send ----------
    fun connect(profile: DeviceProfile, openTerminal: Boolean = true) {
        lastProfile = profile
        if (openTerminal) navigate(Screen.Terminal)
        connection.connect(profile)
    }

    fun reconnectLast() {
        val p = lastProfile ?: repo.devices.value.firstOrNull()
        if (p == null) {
            toast("请先添加或扫描设备")
            return
        }
        connect(p)
    }

    fun disconnect() {
        connection.disconnect()
    }

    fun saveDeviceAndConnect(profile: DeviceProfile, openTerminal: Boolean = true): DeviceProfile {
        val saved = repo.saveDevice(profile)
        connect(saved, openTerminal)
        return saved
    }

    fun sendBytes(
        bytes: ByteArray,
        note: String,
        risk: Boolean,
        bypassCooldown: Boolean = false,
        historyText: String? = null,
        historyMode: InputMode? = null,
        notify: Boolean = false,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        scope.launch {
            val ok = transmit(bytes, note, risk, bypassCooldown, historyText, historyMode)
            if (ok && notify) toast("已发送 " + bytes.size + " 字节")
            onDone?.invoke(ok)
        }
    }

    private suspend fun transmit(
        bytes: ByteArray,
        note: String,
        risk: Boolean,
        bypassCooldown: Boolean,
        historyText: String?,
        historyMode: InputMode?
    ): Boolean {
        val s = settingsStore.settings.value
        val st = connection.state.value
        if (st !is ConnectionState.Connected) {
            toast("未连接设备")
            return false
        }
        val now = System.currentTimeMillis()
        if (!bypassCooldown) {
            if (lastTxAt > 0 && now - lastTxAt < s.cooldownMs) {
                toast("发送冷却中，请稍候")
                return false
            }
        } else {
            val gap = s.minGapMs.toLong()
            if (lastTxAt > 0 && now - lastTxAt < gap) {
                delay(gap - (now - lastTxAt))
            }
        }
        val res = connection.send(bytes)
        return if (res.isSuccess) {
            lastTxAt = System.currentTimeMillis()
            val sid = currentSessionId
            if (sid != null) recordFrame("TX", bytes, sid, note, risk, false)
            if (historyText != null && historyMode != null) repo.addHistory(historyText, historyMode)
            true
        } else {
            toast("发送失败：" + (res.exceptionOrNull()?.message ?: "未知错误"))
            val sid = currentSessionId
            if (sid != null) recordFrame("TX", bytes, sid, "发送失败", risk, true)
            false
        }
    }

    // ---------- scan ----------
    fun startScan() {
        if (scanning) return
        scanResults.clear()
        scanError = null
        scanning = true
        scanJob = scope.launch {
            try {
                scanner.scan(12000).collect { d -> mergeScan(d) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                scanError = e.message ?: "扫描失败"
            } finally {
                scanning = false
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        scanning = false
    }

    private fun mergeScan(d: ScannedDevice) {
        val i = scanResults.indexOfFirst { it.mac == d.mac }
        if (i < 0) {
            scanResults.add(d)
        } else {
            val prev = scanResults[i]
            val merged = prev.copy(
                name = d.name.ifBlank { prev.name },
                rssi = d.rssi ?: prev.rssi,
                linkType = if (d.hasNus && prev.linkType == LinkType.SPP) d.linkType else prev.linkType,
                bonded = prev.bonded || d.bonded,
                serviceUuids = (prev.serviceUuids + d.serviceUuids).distinct(),
                lastSeen = d.lastSeen
            )
            scanResults[i] = merged
        }
    }

    // ---------- tasks ----------
    private fun loadTaskConfig(): TaskConfig {
        val raw = settingsStore.readRaw("taskConfig")
        if (raw.isNullOrBlank()) return TaskConfig()
        return try {
            val o = JSONObject(raw)
            val mode = if (o.optString("mode") == "SEQUENCE") TaskMode.SEQUENCE else TaskMode.LOOP
            val l = o.optJSONObject("loop") ?: JSONObject()
            val loop = LoopSettings(
                commandId = l.optLong("commandId", 0),
                intervalMs = l.optInt("intervalMs", 1000),
                repeatLimit = l.optInt("repeatLimit", 500),
                waitResponse = l.optBoolean("waitResponse", true),
                timeoutMs = l.optInt("timeoutMs", 300),
                maxRetries = l.optInt("maxRetries", 2),
                frameEndRule = runCatching { FrameEndRule.valueOf(l.optString("frameEndRule")) }.getOrDefault(FrameEndRule.SILENCE_60MS),
                failPauseCount = l.optInt("failPauseCount", 3)
            )
            val sq = o.optJSONObject("sequence") ?: JSONObject()
            val steps = ArrayList<SeqStep>()
            sq.optJSONArray("steps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val isDelay = s.optString("kind") == "DELAY"
                    steps += SeqStep(
                        id = s.optLong("id", i + 1L),
                        kind = if (isDelay) StepKind.DELAY else StepKind.SEND,
                        commandId = s.optLong("commandId", 0),
                        waitResponse = s.optBoolean("waitResponse", true),
                        timeoutMs = s.optInt("timeoutMs", 500),
                        retries = s.optInt("retries", 2),
                        delayMs = s.optInt("delayMs", 500)
                    )
                }
            }
            val seq = SeqSettings(steps = steps, loop = sq.optBoolean("loop", false), roundGapMs = sq.optInt("roundGapMs", 2000))
            TaskConfig(
                mode = mode,
                loop = loop,
                sequence = seq,
                nextStepId = maxOf(o.optLong("nextStepId", 1L), (steps.maxOfOrNull { it.id } ?: 0L) + 1L)
            )
        } catch (e: Exception) {
            TaskConfig()
        }
    }

    private fun persistTaskConfig(cfg: TaskConfig) {
        try {
            val o = JSONObject()
            o.put("mode", cfg.mode.name)
            o.put("loop", JSONObject().apply {
                put("commandId", cfg.loop.commandId)
                put("intervalMs", cfg.loop.intervalMs)
                put("repeatLimit", cfg.loop.repeatLimit)
                put("waitResponse", cfg.loop.waitResponse)
                put("timeoutMs", cfg.loop.timeoutMs)
                put("maxRetries", cfg.loop.maxRetries)
                put("frameEndRule", cfg.loop.frameEndRule.name)
                put("failPauseCount", cfg.loop.failPauseCount)
            })
            val steps = JSONArray()
            cfg.sequence.steps.forEach { s ->
                steps.put(JSONObject().apply {
                    put("id", s.id)
                    put("kind", s.kind.name)
                    put("commandId", s.commandId)
                    put("waitResponse", s.waitResponse)
                    put("timeoutMs", s.timeoutMs)
                    put("retries", s.retries)
                    put("delayMs", s.delayMs)
                })
            }
            o.put("sequence", JSONObject().apply {
                put("steps", steps)
                put("loop", cfg.sequence.loop)
                put("roundGapMs", cfg.sequence.roundGapMs)
            })
            o.put("nextStepId", cfg.nextStepId)
            settingsStore.writeRaw("taskConfig", o.toString())
        } catch (_: Exception) {
        }
    }

    fun updateTaskConfig(cfg: TaskConfig) {
        taskConfig = cfg
        persistTaskConfig(cfg)
    }

    private fun secLabel(ms: Int): String {
        val s = ms / 1000.0
        return if (s == s.toLong().toDouble()) s.toLong().toString() + " s" else String.format(Locale.US, "%.1f s", s)
    }

    private fun ensureConnectedForTask(): Boolean {
        if (connection.state.value !is ConnectionState.Connected) {
            toast("请先连接设备")
            return false
        }
        return true
    }

    private fun requireNormalCommand(id: Long): Pair<QuickCommand, ByteArray>? {
        if (id <= 0L) {
            toast("请选择发送指令")
            return null
        }
        val cmd = repo.getCommand(id)
        if (cmd == null) {
            toast("指令不存在或已删除")
            return null
        }
        if (cmd.isHighRisk || cmd.isEstop) {
            toast("高风险指令不可加入自动任务")
            return null
        }
        return when (val r = FrameBuilder.buildForCommand(cmd)) {
            is FrameBuildResult.Error -> {
                toast("指令「" + cmd.name + "」无效：" + r.message)
                null
            }
            is FrameBuildResult.Ok -> Pair(cmd, r.bytes)
        }
    }

    /** 发送后等待响应：超过 timeoutMs 未收到新 RX 帧即超时。 */
    private suspend fun awaitResponse(since: Long, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (currentCoroutineContext().isActive) {
            if (rxSeq > since) return true
            if (System.currentTimeMillis() >= deadline) return false
            delay(10)
        }
        return false
    }

    private fun loopRun(
        cmd: QuickCommand,
        hex: String,
        sent: Int,
        limit: Int,
        lastRespMs: Long,
        nextLabel: String,
        foot: String
    ): TaskRun {
        val deviceName = lastProfile?.name?.ifBlank { "当前设备" } ?: "当前设备"
        return TaskRun(
            mode = TaskMode.LOOP,
            stateLabel = "正在运行 · 循环发送",
            badge = "循环",
            title = cmd.name,
            sub = deviceName + " · " + hex,
            stat1 = Pair(if (limit == 0) sent.toString() + " / ∞" else sent.toString() + " / " + limit, "已发送"),
            stat2 = Pair(if (lastRespMs > 0) lastRespMs.toString() + " ms" else "—", "最近响应"),
            stat3 = Pair(nextLabel, "下次发送"),
            progress = if (limit == 0) 1f else (sent.toFloat() / limit).coerceIn(0f, 1f),
            foot = foot
        )
    }

    fun startCurrentTask() {
        if (!ensureConnectedForTask()) return
        when (taskConfig.mode) {
            TaskMode.LOOP -> startLoopTask()
            TaskMode.SEQUENCE -> startSequenceTask()
        }
    }

    private fun startLoopTask() {
        val cfg = taskConfig.loop
        val built = requireNormalCommand(cfg.commandId) ?: return
        val cmd = built.first
        val bytes = built.second
        val interval = cfg.intervalMs.coerceIn(50, 3600000)
        val limit = cfg.repeatLimit.coerceIn(0, 99999)
        val timeout = cfg.timeoutMs.coerceIn(50, 60000)
        val retries = cfg.maxRetries.coerceIn(0, 10)
        val wait = cfg.waitResponse
        val failPause = cfg.failPauseCount.coerceIn(0, 99)
        stopTaskQuiet()
        // 任务运行期间按任务配置的帧结束判定进行接收分帧，结束后恢复设备档案默认值
        if (currentSessionId != null) {
            assembler = FrameAssembler(rule = cfg.frameEndRule, silenceMs = 60, fixedLength = 8)
        }
        val token = ++taskToken
        val hex = HexCodec.formatCase(bytes, settingsStore.settings.value.hexCase)
        taskRun = loopRun(cmd, hex, 0, limit, 0, "—", if (limit == 0) "无限循环 · 手动停止" else "")
        taskJob = scope.launch {
            var sent = 0
            var consecutiveFail = 0
            var lastRespMs = 0L
            var lastFoot = if (limit == 0) "无限循环 · 手动停止" else ""
            try {
                while (isActive && token == taskToken && connection.state.value is ConnectionState.Connected) {
                    val nextAt = System.currentTimeMillis() + interval
                    var attempt = 0
                    var sentThisRound = false
                    while (isActive && token == taskToken && attempt <= retries) {
                        val seq = rxSeq
                        val ok = transmit(bytes, "任务：" + cmd.name, false, true, null, null)
                        if (!ok) {
                            attempt++
                            if (attempt <= retries) {
                                lastFoot = "发送失败 · 重试 " + attempt + " / " + retries
                                loopRun(cmd, hex, sent, limit, lastRespMs, "—", lastFoot).let { taskRun = it }
                                delay(50)
                            }
                            continue
                        }
                        if (!wait) {
                            lastRespMs = 0
                            sentThisRound = true
                            break
                        }
                        val t0 = System.currentTimeMillis()
                        val got = awaitResponse(seq, timeout.toLong())
                        if (got) {
                            lastRespMs = System.currentTimeMillis() - t0
                            sentThisRound = true
                            break
                        }
                        attempt++
                        if (attempt <= retries) {
                            lastFoot = "响应超时 · 重试 " + attempt + " / " + retries
                            loopRun(cmd, hex, sent, limit, lastRespMs, "—", lastFoot).let { taskRun = it }
                            delay(10)
                        }
                    }
                    if (sentThisRound) {
                        sent++
                        consecutiveFail = 0
                        lastFoot = if (limit == 0) "无限循环 · 手动停止" else ""
                        taskRun = loopRun(cmd, hex, sent, limit, lastRespMs, "—", lastFoot)
                        if (limit in 1..sent) {
                            toast("循环任务已完成 " + limit + " 次")
                            break
                        }
                    } else {
                        consecutiveFail++
                        if (failPause > 0 && consecutiveFail >= failPause) {
                            toast("连续失败 " + consecutiveFail + " 次，任务已暂停")
                            break
                        }
                        lastFoot = "失败 " + consecutiveFail + " 次" + (if (failPause > 0) " · 连续 " + failPause + " 次后暂停" else "")
                        taskRun = loopRun(cmd, hex, sent, limit, lastRespMs, "—", lastFoot)
                    }
                    while (isActive && token == taskToken && connection.state.value is ConnectionState.Connected) {
                        val remain = nextAt - System.currentTimeMillis()
                        if (remain <= 0) break
                        val label = String.format(Locale.US, "%.1f s", remain / 1000.0)
                        taskRun = loopRun(cmd, hex, sent, limit, lastRespMs, label, lastFoot)
                        delay(minOf(remain, 100L))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (token == taskToken) {
                    taskJob = null
                    taskRun = null
                    resetAssemblerToProfile()
                }
            }
        }
    }

    private data class ResolvedStep(val step: SeqStep, val cmd: QuickCommand?, val bytes: ByteArray?)

    private fun startSequenceTask() {
        val cfg = taskConfig.sequence
        if (cfg.steps.isEmpty()) {
            toast("请先添加执行步骤")
            return
        }
        val resolved = ArrayList<ResolvedStep>()
        for (s in cfg.steps) {
            if (s.kind == StepKind.DELAY) {
                if (s.delayMs <= 0) {
                    toast("固定延时需大于 0 ms")
                    return
                }
                resolved += ResolvedStep(s, null, null)
            } else {
                val cmd = repo.getCommand(s.commandId)
                if (cmd == null) {
                    toast("步骤中的指令不存在或已删除")
                    return
                }
                if (cmd.isHighRisk || cmd.isEstop) {
                    toast("高风险指令不可加入自动任务：" + cmd.name)
                    return
                }
                val bytes = when (val r = FrameBuilder.buildForCommand(cmd)) {
                    is FrameBuildResult.Error -> {
                        toast("指令「" + cmd.name + "」无效：" + r.message)
                        return
                    }
                    is FrameBuildResult.Ok -> r.bytes
                }
                resolved += ResolvedStep(s, cmd, bytes)
            }
        }
        val loop = cfg.loop
        val roundGap = cfg.roundGapMs.coerceIn(0, 3600000)
        stopTaskQuiet()
        val token = ++taskToken
        val n = resolved.size
        val subLine = resolved.joinToString(" → ") { rs ->
            if (rs.step.kind == StepKind.DELAY) "延时 " + secLabel(rs.step.delayMs) else (rs.cmd?.name ?: "指令")
        }
        fun seqRun(title: String, stepNo: Int, progress: Float, elapsedMs: Long, retriesUsed: Int, foot: String) = TaskRun(
            mode = TaskMode.SEQUENCE,
            stateLabel = "正在运行 · 顺序任务",
            badge = "顺序",
            title = title,
            sub = subLine,
            stat1 = Pair(stepNo.toString() + " / " + n, "当前步骤"),
            stat2 = Pair(secLabel(elapsedMs.toInt()), "本轮已用"),
            stat3 = Pair(retriesUsed.toString() + " 次", "重试次数"),
            progress = progress,
            foot = foot
        )
        taskRun = seqRun("准备开始", 0, 0f, 0, 0, "顺序任务")
        taskJob = scope.launch {
            var rounds = 0
            try {
                while (isActive && token == taskToken && connection.state.value is ConnectionState.Connected) {
                    val roundStart = System.currentTimeMillis()
                    var retriesUsed = 0
                    var failedStep: String? = null
                    for ((idx, rs) in resolved.withIndex()) {
                        if (!isActive || token != taskToken || connection.state.value !is ConnectionState.Connected) break
                        val st = rs.step
                        val progress = (idx + 1).toFloat() / n
                        val stepNo = idx + 1
                        if (st.kind == StepKind.DELAY) {
                            val endAt = System.currentTimeMillis() + st.delayMs
                            while (isActive && token == taskToken && connection.state.value is ConnectionState.Connected) {
                                val remain = endAt - System.currentTimeMillis()
                                val elapsed = System.currentTimeMillis() - roundStart
                                taskRun = seqRun(
                                    "固定延时 " + secLabel(st.delayMs) + "（步骤 " + stepNo + " / " + n + "）",
                                    stepNo, progress, elapsed, retriesUsed,
                                    "不发送，仅等待 · 剩余 " + secLabel(remain.coerceAtLeast(0).toInt())
                                )
                                if (remain <= 0) break
                                delay(minOf(remain, 100L))
                            }
                        } else {
                            val cmd = rs.cmd!!
                            val bytes = rs.bytes!!
                            val timeout = st.timeoutMs.coerceIn(50, 60000)
                            val retries = st.retries.coerceIn(0, 10)
                            val title = cmd.name + "（步骤 " + stepNo + " / " + n + "）"
                            var attempt = 0
                            var success = false
                            while (isActive && token == taskToken && attempt <= retries) {
                                taskRun = seqRun(title, stepNo, progress, System.currentTimeMillis() - roundStart, retriesUsed, if (st.waitResponse) "等待" + cmd.name + "响应" else "发送中")
                                val seq = rxSeq
                                val ok = transmit(bytes, "任务：" + cmd.name, false, true, null, null)
                                if (!ok) {
                                    attempt++
                                    if (attempt <= retries) {
                                        retriesUsed++
                                        taskRun = seqRun(title, stepNo, progress, System.currentTimeMillis() - roundStart, retriesUsed, "发送失败 · 重试 " + attempt + " / " + retries)
                                        delay(50)
                                    }
                                    continue
                                }
                                if (!st.waitResponse) {
                                    success = true
                                    break
                                }
                                val got = awaitResponse(seq, timeout.toLong())
                                if (got) {
                                    success = true
                                    break
                                }
                                attempt++
                                if (attempt <= retries) {
                                    retriesUsed++
                                    taskRun = seqRun(title, stepNo, progress, System.currentTimeMillis() - roundStart, retriesUsed, "响应超时 · 重试 " + attempt + " / " + retries)
                                    delay(10)
                                }
                            }
                            if (!success) {
                                failedStep = cmd.name
                                break
                            }
                        }
                    }
                    if (failedStep != null) {
                        toast("步骤「" + failedStep + "」失败，顺序任务已停止")
                        break
                    }
                    if (!isActive || token != taskToken || connection.state.value !is ConnectionState.Connected) break
                    rounds++
                    if (!loop) {
                        toast("顺序任务已完成 1 轮")
                        break
                    }
                    val gapEnd = System.currentTimeMillis() + roundGap
                    while (isActive && token == taskToken && connection.state.value is ConnectionState.Connected) {
                        val remain = gapEnd - System.currentTimeMillis()
                        taskRun = seqRun("第 " + rounds + " 轮已完成", n, 1f, 0, 0, "轮间间隔 · 剩余 " + secLabel(remain.coerceAtLeast(0).toInt()))
                        if (remain <= 0) break
                        delay(minOf(remain, 100L))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (token == taskToken) {
                    taskJob = null
                    taskRun = null
                }
            }
        }
    }

    fun stopTask(notify: Boolean = true) {
        val wasRunning = taskRun != null
        stopTaskQuiet()
        if (wasRunning && notify) toast("任务已停止")
    }

    private fun stopTaskQuiet() {
        val wasRunning = taskRun != null
        taskToken++
        taskJob?.cancel()
        taskJob = null
        taskRun = null
        if (wasRunning) resetAssemblerToProfile()
    }

    private fun resetAssemblerToProfile() {
        if (currentSessionId != null) {
            val rule = lastProfile?.defaultFrameEnd ?: FrameEndRule.SILENCE_60MS
            assembler = FrameAssembler(rule = rule, silenceMs = 60, fixedLength = 8)
        }
    }
}
