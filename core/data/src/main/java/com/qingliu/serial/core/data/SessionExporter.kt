package com.qingliu.serial.core.data

import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.Session
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val label: String, val ext: String) {
    JSON("JSON · 结构化日志", "json"),
    CSV("CSV · 表格日志", "csv"),
    TXT("TXT · 纯文本日志", "txt")
}

object SessionExporter {
    private fun fmtTime(ts: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date(ts))
    private fun fmtShort(ts: Long): String = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(ts))
    private fun fmtDate(ts: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ts))

    fun build(format: ExportFormat, session: Session, frames: List<FrameRecord>, includeMeta: Boolean, includeRaw: Boolean): String = when (format) {
        ExportFormat.JSON -> toJson(session, frames, includeMeta, includeRaw)
        ExportFormat.CSV -> toCsv(session, frames, includeMeta, includeRaw)
        ExportFormat.TXT -> toTxt(session, frames, includeMeta, includeRaw)
    }

    fun toJson(session: Session, frames: List<FrameRecord>, includeMeta: Boolean, includeRaw: Boolean): String {
        val root = JSONObject()
        root.put("schema", "field-session/v1")
        root.put("session_id", session.id)
        if (includeMeta) {
            root.put("sample_id", session.sampleId)
            root.put("site", session.site)
            root.put("operator", session.operator)
            root.put("note", session.note)
        }
        val dev = JSONObject()
        dev.put("id", "dev_${session.deviceId}")
        dev.put("name", session.deviceName)
        dev.put("mac", session.mac)
        dev.put("transport", session.linkType.name)
        root.put("device", dev)
        root.put("started_at", fmtTime(session.startedAt))
        root.put("ended_at", if (session.endedAt > 0) fmtTime(session.endedAt) else JSONObject.NULL)
        val arr = JSONArray()
        frames.forEach { f ->
            val o = JSONObject()
            o.put("timestamp", fmtTime(f.timestamp))
            o.put("direction", f.direction)
            if (includeRaw) {
                o.put("hex", f.bytesHex)
                o.put("text", f.textPreview.ifBlank { JSONObject.NULL })
            }
            o.put("format", f.format)
            o.put("note", f.note)
            o.put("risk", f.risk)
            o.put("error", f.error)
            if (includeMeta) o.put("sample_id", session.sampleId)
            arr.put(o)
        }
        root.put("frames", arr)
        return root.toString(2)
    }

    fun toCsv(session: Session, frames: List<FrameRecord>, includeMeta: Boolean, includeRaw: Boolean): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val headers = ArrayList<String>()
        headers += "timestamp"; headers += "direction"
        if (includeMeta) { headers += "device_id"; headers += "device_name"; headers += "mac" }
        headers += "encoding"; headers += "hex"; headers += "text"; headers += "note"; headers += "risk"
        if (includeMeta) headers += "sample_id"
        sb.append(headers.joinToString(",")).append('\n')
        frames.forEach { f ->
            val cols = ArrayList<String>()
            cols += fmtTime(f.timestamp)
            cols += f.direction
            if (includeMeta) {
                cols += "dev_${session.deviceId}"
                cols += session.deviceName
                cols += session.mac
            }
            cols += f.format
            cols += f.bytesHex
            cols += f.textPreview
            cols += f.note
            cols += f.risk.toString()
            if (includeMeta) cols += session.sampleId
            sb.append(cols.joinToString(",") { csvCell(it) }).append('\n')
        }
        return sb.toString()
    }

    fun toTxt(session: Session, frames: List<FrameRecord>, includeMeta: Boolean, includeRaw: Boolean): String {
        val sb = StringBuilder()
        if (includeMeta) {
            sb.append("会话: ${session.id} | 采样点: ${session.site} | 操作人: ${session.operator}\n")
        }
        sb.append("设备: ${session.deviceName} (${session.linkType.name}, ${session.mac})\n")
        sb.append("时间: ${fmtDate(session.startedAt)} - ${if (session.endedAt > 0) fmtDate(session.endedAt) else "进行中"} | ${frames.size} 帧\n")
        if (includeMeta && session.note.isNotBlank()) sb.append("备注: ${session.note}\n")
        sb.append('\n')
        frames.forEach { f ->
            sb.append("[${fmtShort(f.timestamp)}] ${f.direction} ")
            if (includeRaw) sb.append(f.bytesHex)
            if (f.note.isNotBlank()) sb.append(" | ${f.note}")
            if (f.risk) sb.append(" | 高风险")
            if (f.error) sb.append(" | 异常")
            sb.append('\n')
        }
        return sb.toString()
    }

    /** 多会话合并导出（记录页“导出筛选结果”）。 */
    fun buildBundle(
        format: ExportFormat,
        items: List<Pair<Session, List<FrameRecord>>>,
        includeMeta: Boolean = true,
        includeRaw: Boolean = true
    ): String = when (format) {
        ExportFormat.JSON -> {
            val root = JSONObject()
            root.put("schema", "field-session-bundle/v1")
            root.put("exported_at", fmtTime(System.currentTimeMillis()))
            root.put("session_count", items.size)
            val arr = JSONArray()
            items.forEach { (s, frames) -> arr.put(JSONObject(toJson(s, frames, includeMeta, includeRaw))) }
            root.put("sessions", arr)
            root.toString(2)
        }
        ExportFormat.CSV -> {
            val sb = StringBuilder()
            items.forEachIndexed { index, (s, frames) ->
                if (index == 0) sb.append(toCsv(s, frames, includeMeta, includeRaw))
                else sb.append('\n').append(toCsv(s, frames, includeMeta, includeRaw).removePrefix("\uFEFF"))
            }
            sb.toString()
        }
        ExportFormat.TXT -> items.joinToString("\n\n") { (s, frames) -> toTxt(s, frames, includeMeta, includeRaw) }
    }

    private fun csvCell(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }
}
