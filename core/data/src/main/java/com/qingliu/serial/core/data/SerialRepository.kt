package com.qingliu.serial.core.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ProtocolMode
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.RiskLevel
import com.qingliu.serial.core.model.SendHistoryItem
import com.qingliu.serial.core.model.Session
import com.qingliu.serial.core.model.TextEncoding
import com.qingliu.serial.core.protocol.HexCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SerialRepository(context: Context) {
    private val helper = AppDatabase(context)
    private val db get() = helper.writableDatabase

    private val _devices = MutableStateFlow<List<DeviceProfile>>(emptyList())
    val devices: StateFlow<List<DeviceProfile>> = _devices
    private val _commands = MutableStateFlow<List<QuickCommand>>(emptyList())
    val commands: StateFlow<List<QuickCommand>> = _commands
    private val _sessions = MutableStateFlow<List<Session>>(emptyList())
    val sessions: StateFlow<List<Session>> = _sessions
    private val _history = MutableStateFlow<List<SendHistoryItem>>(emptyList())
    val history: StateFlow<List<SendHistoryItem>> = _history

    init {
        refreshAll()
    }

    fun refreshAll() {
        _devices.value = queryDevices()
        _commands.value = queryCommands()
        _sessions.value = querySessions()
        _history.value = queryHistory()
    }

    // ---------- devices ----------
    fun saveDevice(profile: DeviceProfile): DeviceProfile {
        val existing = findDevice(profile.mac, profile.linkType)
        val values = deviceValues(profile)
        return if (existing != null) {
            val merged = profile.copy(id = existing.id, lastConnectedAt = maxOf(profile.lastConnectedAt, existing.lastConnectedAt))
            db.update("devices", deviceValues(merged), "id=?", arrayOf(existing.id.toString()))
            _devices.value = queryDevices()
            merged
        } else {
            val id = db.insert("devices", null, values)
            val saved = profile.copy(id = id)
            _devices.value = queryDevices()
            saved
        }
    }

    fun findDevice(mac: String, linkType: LinkType): DeviceProfile? {
        val cursor = db.rawQuery("SELECT * FROM devices WHERE mac=? AND link_type=? LIMIT 1", arrayOf(mac, linkType.name))
        return cursor.use { if (it.moveToFirst()) it.toDevice() else null }
    }

    fun findDeviceById(id: Long): DeviceProfile? {
        val cursor = db.rawQuery("SELECT * FROM devices WHERE id=?", arrayOf(id.toString()))
        return cursor.use { if (it.moveToFirst()) it.toDevice() else null }
    }

    fun deleteDevice(id: Long) {
        db.delete("devices", "id=?", arrayOf(id.toString()))
        _devices.value = queryDevices()
    }

    fun touchDeviceConnected(id: Long, at: Long) {
        val cv = ContentValues().apply { put("last_connected_at", at) }
        db.update("devices", cv, "id=?", arrayOf(id.toString()))
        _devices.value = queryDevices()
    }

    private fun deviceValues(p: DeviceProfile): ContentValues = ContentValues().apply {
        put("name", p.name)
        put("mac", p.mac)
        put("link_type", p.linkType.name)
        put("remark", p.remark)
        put("location", p.location)
        put("monitor_point", p.monitorPoint)
        put("owner", p.owner)
        put("hardware", p.hardware)
        put("spp_uuid", p.sppUuid)
        put("ble_service", p.bleServiceUuid)
        put("ble_rx", p.bleRxUuid)
        put("ble_tx", p.bleTxUuid)
        put("write_with_response", if (p.writeWithResponse) 1 else 0)
        put("ble_mtu", p.bleMtu.coerceIn(23, 517))
        put("connect_timeout", p.connectTimeoutSec)
        put("auto_reconnect", if (p.autoReconnect) 1 else 0)
        put("default_input_mode", p.defaultInputMode.name)
        put("default_encoding", p.defaultEncoding.name)
        put("default_ending", p.defaultEnding.name)
        put("default_protocol", p.defaultProtocol.name)
        put("default_frame_end", p.defaultFrameEnd.name)
        put("default_checksum", p.defaultChecksum.name)
        put("preview_before_send", if (p.previewBeforeSend) 1 else 0)
        put("last_connected_at", p.lastConnectedAt)
    }

    private fun queryDevices(): List<DeviceProfile> {
        val list = ArrayList<DeviceProfile>()
        db.rawQuery("SELECT * FROM devices ORDER BY last_connected_at DESC, id ASC", null).use { c ->
            while (c.moveToNext()) list += c.toDevice()
        }
        return list
    }

    private fun Cursor.toDevice(): DeviceProfile = DeviceProfile(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")) ?: "",
        mac = getString(getColumnIndexOrThrow("mac")) ?: "",
        linkType = enumOr(getString(getColumnIndexOrThrow("link_type")), LinkType.SPP),
        remark = optString("remark"),
        location = optString("location"),
        monitorPoint = optString("monitor_point"),
        owner = optString("owner"),
        hardware = optString("hardware"),
        sppUuid = getString(getColumnIndexOrThrow("spp_uuid")) ?: DeviceProfile.DEFAULT_SPP_UUID,
        bleServiceUuid = getString(getColumnIndexOrThrow("ble_service")) ?: DeviceProfile.NUS_SERVICE,
        bleRxUuid = getString(getColumnIndexOrThrow("ble_rx")) ?: DeviceProfile.NUS_RX,
        bleTxUuid = getString(getColumnIndexOrThrow("ble_tx")) ?: DeviceProfile.NUS_TX,
        writeWithResponse = getInt(getColumnIndexOrThrow("write_with_response")) != 0,
        bleMtu = optInt("ble_mtu", 247).coerceIn(23, 517),
        connectTimeoutSec = getInt(getColumnIndexOrThrow("connect_timeout")),
        autoReconnect = getInt(getColumnIndexOrThrow("auto_reconnect")) != 0,
        defaultInputMode = enumOr(getString(getColumnIndexOrThrow("default_input_mode")), InputMode.HEX),
        defaultEncoding = enumOr(getString(getColumnIndexOrThrow("default_encoding")), TextEncoding.UTF8),
        defaultEnding = enumOr(getString(getColumnIndexOrThrow("default_ending")), LineEnding.CRLF),
        defaultProtocol = enumOr(getString(getColumnIndexOrThrow("default_protocol")), ProtocolMode.PASSTHROUGH),
        defaultFrameEnd = enumOr(getString(getColumnIndexOrThrow("default_frame_end")), FrameEndRule.SILENCE_60MS),
        defaultChecksum = enumOr(getString(getColumnIndexOrThrow("default_checksum")), ChecksumAlgo.NONE),
        previewBeforeSend = getInt(getColumnIndexOrThrow("preview_before_send")) != 0,
        lastConnectedAt = getLong(getColumnIndexOrThrow("last_connected_at"))
    )

    // ---------- commands ----------
    fun saveCommand(cmd: QuickCommand): QuickCommand {
        val now = System.currentTimeMillis()
        val values = commandValues(cmd, now)
        return if (cmd.id > 0) {
            db.update("commands", values, "id=?", arrayOf(cmd.id.toString()))
            val saved = cmd.copy(updatedAt = now)
            _commands.value = queryCommands()
            saved
        } else {
            values.put("created_at", now)
            val id = db.insert("commands", null, values)
            val saved = cmd.copy(id = id, createdAt = now, updatedAt = now)
            _commands.value = queryCommands()
            saved
        }
    }

    fun deleteCommand(id: Long) {
        db.delete("commands", "id=?", arrayOf(id.toString()))
        _commands.value = queryCommands()
    }

    fun getCommand(id: Long): QuickCommand? {
        val c = db.rawQuery("SELECT * FROM commands WHERE id=?", arrayOf(id.toString()))
        return c.use { if (it.moveToFirst()) it.toCommand() else null }
    }

    private fun commandValues(c: QuickCommand, now: Long): ContentValues = ContentValues().apply {
        put("name", c.name)
        put("grp", c.group)
        put("note", c.note)
        put("mode", c.mode.name)
        put("hex", c.hex)
        put("text", c.text)
        put("encoding", c.encoding.name)
        put("ending", c.ending.name)
        put("checksum", c.checksum.name)
        put("ord", c.order.name)
        put("head_hex", c.headHex)
        put("tail_hex", c.tailHex)
        put("risk", c.risk.name)
        put("risk_note", c.riskNote)
        put("is_estop", if (c.isEstop) 1 else 0)
        put("updated_at", now)
    }

    private fun queryCommands(): List<QuickCommand> {
        val list = ArrayList<QuickCommand>()
        db.rawQuery("SELECT * FROM commands ORDER BY id ASC", null).use { c -> while (c.moveToNext()) list += c.toCommand() }
        return list
    }

    private fun Cursor.toCommand(): QuickCommand = QuickCommand(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")) ?: "",
        group = optString("grp").ifEmpty { "自定义" },
        note = optString("note"),
        mode = enumOr(getString(getColumnIndexOrThrow("mode")), InputMode.HEX),
        hex = optString("hex"),
        text = optString("text"),
        encoding = enumOr(getString(getColumnIndexOrThrow("encoding")), TextEncoding.UTF8),
        ending = enumOr(getString(getColumnIndexOrThrow("ending")), LineEnding.NONE),
        checksum = enumOr(getString(getColumnIndexOrThrow("checksum")), ChecksumAlgo.NONE),
        order = enumOr(getString(getColumnIndexOrThrow("ord")), ChecksumOrder.LITTLE),
        headHex = optString("head_hex"),
        tailHex = optString("tail_hex"),
        risk = enumOr(getString(getColumnIndexOrThrow("risk")), RiskLevel.NORMAL),
        riskNote = optString("risk_note"),
        isEstop = getInt(getColumnIndexOrThrow("is_estop")) != 0,
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at"))
    )

    // ---------- sessions & frames ----------
    fun createSession(session: Session) {
        val cv = ContentValues().apply {
            put("id", session.id)
            put("device_id", session.deviceId)
            put("device_name", session.deviceName)
            put("mac", session.mac)
            put("link_type", session.linkType.name)
            put("site", session.site)
            put("operator", session.operator)
            put("sample_id", session.sampleId)
            put("note", session.note)
            put("started_at", session.startedAt)
            put("ended_at", session.endedAt)
            put("tx_count", session.txCount)
            put("rx_count", session.rxCount)
        }
        db.insertWithOnConflict("sessions", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        _sessions.value = querySessions()
    }

    fun updateSession(session: Session) {
        val cv = ContentValues().apply {
            put("site", session.site)
            put("operator", session.operator)
            put("sample_id", session.sampleId)
            put("note", session.note)
            put("ended_at", session.endedAt)
            put("tx_count", session.txCount)
            put("rx_count", session.rxCount)
        }
        db.update("sessions", cv, "id=?", arrayOf(session.id))
        _sessions.value = querySessions()
    }

    fun finishSession(sessionId: String, endedAt: Long) {
        val cv = ContentValues().apply { put("ended_at", endedAt) }
        db.update("sessions", cv, "id=?", arrayOf(sessionId))
        _sessions.value = querySessions()
    }

    fun deleteSession(sessionId: String) {
        db.delete("frames", "session_id=?", arrayOf(sessionId))
        db.delete("sessions", "id=?", arrayOf(sessionId))
        _sessions.value = querySessions()
    }

    fun appendFrame(frame: FrameRecord): Long {
        val cv = ContentValues().apply {
            put("session_id", frame.sessionId)
            put("ts", frame.timestamp)
            put("direction", frame.direction)
            put("bytes_hex", frame.bytesHex)
            put("fmt", frame.format)
            put("note", frame.note)
            put("risk", if (frame.risk) 1 else 0)
            put("error", if (frame.error) 1 else 0)
            put("text_preview", frame.textPreview)
        }
        val id = db.insert("frames", null, cv)
        val col = if (frame.direction == "TX") "tx_count" else "rx_count"
        db.execSQL("UPDATE sessions SET $col = $col + 1 WHERE id=?", arrayOf(frame.sessionId))
        _sessions.value = querySessions()
        return id
    }

    fun getSession(sessionId: String): Session? {
        val c = db.rawQuery("SELECT * FROM sessions WHERE id=?", arrayOf(sessionId))
        return c.use { if (it.moveToFirst()) it.toSession() else null }
    }

    fun framesForSession(sessionId: String): List<FrameRecord> {
        val list = ArrayList<FrameRecord>()
        db.rawQuery("SELECT * FROM frames WHERE session_id=? ORDER BY ts ASC, id ASC", arrayOf(sessionId)).use { c ->
            while (c.moveToNext()) {
                list += FrameRecord(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    sessionId = c.getString(c.getColumnIndexOrThrow("session_id")) ?: "",
                    timestamp = c.getLong(c.getColumnIndexOrThrow("ts")),
                    direction = c.getString(c.getColumnIndexOrThrow("direction")) ?: "TX",
                    bytesHex = c.getString(c.getColumnIndexOrThrow("bytes_hex")) ?: "",
                    format = c.getString(c.getColumnIndexOrThrow("fmt")) ?: "HEX",
                    note = c.optString("note"),
                    risk = c.getInt(c.getColumnIndexOrThrow("risk")) != 0,
                    error = c.getInt(c.getColumnIndexOrThrow("error")) != 0,
                    textPreview = c.optString("text_preview")
                )
            }
        }
        return list
    }

    private fun querySessions(): List<Session> {
        val list = ArrayList<Session>()
        db.rawQuery("SELECT * FROM sessions ORDER BY started_at DESC", null).use { c ->
            while (c.moveToNext()) list += c.toSession()
        }
        return list
    }

    private fun Cursor.toSession(): Session = Session(
        id = getString(getColumnIndexOrThrow("id")) ?: "",
        deviceId = getLong(getColumnIndexOrThrow("device_id")),
        deviceName = optString("device_name"),
        mac = optString("mac"),
        linkType = enumOr(getString(getColumnIndexOrThrow("link_type")), LinkType.SPP),
        site = optString("site"),
        operator = optString("operator"),
        sampleId = optString("sample_id"),
        note = optString("note"),
        startedAt = getLong(getColumnIndexOrThrow("started_at")),
        endedAt = getLong(getColumnIndexOrThrow("ended_at")),
        txCount = getInt(getColumnIndexOrThrow("tx_count")),
        rxCount = getInt(getColumnIndexOrThrow("rx_count"))
    )

    fun clearAllLogs() {
        db.execSQL("DELETE FROM frames")
        db.execSQL("DELETE FROM sessions")
        _sessions.value = querySessions()
    }

    fun pruneLogs(retentionDays: Int, maxSessions: Int) {
        if (retentionDays > 0) {
            val cutoff = System.currentTimeMillis() - retentionDays * 24L * 3600L * 1000L
            db.execSQL("DELETE FROM frames WHERE session_id IN (SELECT id FROM sessions WHERE ended_at > 0 AND ended_at < ?)", arrayOf(cutoff.toString()))
            db.execSQL("DELETE FROM sessions WHERE ended_at > 0 AND ended_at < ?", arrayOf(cutoff.toString()))
        }
        if (maxSessions > 0) {
            val sessions = querySessions().filter { it.endedAt > 0 }
            val overflow = sessions.drop(maxSessions)
            overflow.forEach { deleteSession(it.id) }
        }
        _sessions.value = querySessions()
    }

    // ---------- history ----------
    fun addHistory(text: String, mode: InputMode) {
        if (text.isBlank()) return
        db.delete("history", "text=? AND mode=?", arrayOf(text, mode.name))
        val cv = ContentValues().apply {
            put("text", text)
            put("mode", mode.name)
            put("ts", System.currentTimeMillis())
        }
        db.insert("history", null, cv)
        val over = db.rawQuery("SELECT id FROM history ORDER BY ts DESC LIMIT -1 OFFSET 30", null).use { c ->
            val ids = ArrayList<Long>()
            while (c.moveToNext()) ids += c.getLong(0)
            ids
        }
        over.forEach { db.delete("history", "id=?", arrayOf(it.toString())) }
        _history.value = queryHistory()
    }

    fun clearHistory() {
        db.execSQL("DELETE FROM history")
        _history.value = queryHistory()
    }

    private fun queryHistory(): List<SendHistoryItem> {
        val list = ArrayList<SendHistoryItem>()
        db.rawQuery("SELECT * FROM history ORDER BY ts DESC LIMIT 30", null).use { c ->
            while (c.moveToNext()) {
                list += SendHistoryItem(
                    id = c.getLong(c.getColumnIndexOrThrow("id")),
                    text = c.getString(c.getColumnIndexOrThrow("text")) ?: "",
                    mode = enumOr(c.getString(c.getColumnIndexOrThrow("mode")), InputMode.HEX),
                    timestamp = c.getLong(c.getColumnIndexOrThrow("ts"))
                )
            }
        }
        return list
    }

    private fun Cursor.optString(col: String): String {
        val idx = getColumnIndex(col)
        return if (idx >= 0) getString(idx) ?: "" else ""
    }

    private fun Cursor.optInt(col: String, fallback: Int): Int {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getInt(idx) else fallback
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T {
        if (name == null) return fallback
        return try { enumValueOf<T>(name) } catch (e: Exception) { fallback }
    }

    fun exportConfigJson(): String = ConfigIo.exportConfig(queryDevices(), queryCommands())

    fun importConfigJson(json: String): Pair<Int, Int> {
        val parsed = ConfigIo.parseConfig(json)
        var d = 0
        var c = 0
        parsed.devices.forEach { saveDevice(it); d++ }
        parsed.commands.forEach { saveCommand(it.copy(id = 0)); c++ }
        refreshAll()
        return d to c
    }

    companion object {
        fun formatBytesHex(hex: String): String = HexCodec.format((HexCodec.parse(hex) as? com.qingliu.serial.core.protocol.HexParseResult.Ok)?.bytes ?: ByteArray(0))
    }
}
