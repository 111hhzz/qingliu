package com.qingliu.serial.core.data

import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.DeviceProfile
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.LinkType
import com.qingliu.serial.core.model.ProtocolMode
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.RiskLevel
import com.qingliu.serial.core.model.TextEncoding
import org.json.JSONArray
import org.json.JSONObject

data class ConfigData(val devices: List<DeviceProfile>, val commands: List<QuickCommand>)

object ConfigIo {
    fun exportConfig(devices: List<DeviceProfile>, commands: List<QuickCommand>): String {
        val root = JSONObject()
        root.put("schema", "qingliu-config/v1")
        val dArr = JSONArray()
        devices.forEach { d ->
            val o = JSONObject()
            o.put("name", d.name)
            o.put("mac", d.mac)
            o.put("link_type", d.linkType.name)
            o.put("remark", d.remark)
            o.put("location", d.location)
            o.put("monitor_point", d.monitorPoint)
            o.put("owner", d.owner)
            o.put("hardware", d.hardware)
            o.put("spp_uuid", d.sppUuid)
            o.put("ble_service", d.bleServiceUuid)
            o.put("ble_rx", d.bleRxUuid)
            o.put("ble_tx", d.bleTxUuid)
            o.put("write_with_response", d.writeWithResponse)
            o.put("ble_mtu", d.bleMtu)
            o.put("connect_timeout", d.connectTimeoutSec)
            o.put("auto_reconnect", d.autoReconnect)
            o.put("default_input_mode", d.defaultInputMode.name)
            o.put("default_encoding", d.defaultEncoding.name)
            o.put("default_ending", d.defaultEnding.name)
            o.put("default_protocol", d.defaultProtocol.name)
            o.put("default_frame_end", d.defaultFrameEnd.name)
            o.put("default_checksum", d.defaultChecksum.name)
            o.put("preview_before_send", d.previewBeforeSend)
            dArr.put(o)
        }
        root.put("devices", dArr)
        val cArr = JSONArray()
        commands.forEach { c ->
            val o = JSONObject()
            o.put("name", c.name)
            o.put("group", c.group)
            o.put("note", c.note)
            o.put("mode", c.mode.name)
            o.put("hex", c.hex)
            o.put("text", c.text)
            o.put("encoding", c.encoding.name)
            o.put("ending", c.ending.name)
            o.put("checksum", c.checksum.name)
            o.put("order", c.order.name)
            o.put("head_hex", c.headHex)
            o.put("tail_hex", c.tailHex)
            o.put("risk", c.risk.name)
            o.put("risk_note", c.riskNote)
            o.put("is_estop", c.isEstop)
            cArr.put(o)
        }
        root.put("commands", cArr)
        return root.toString(2)
    }

    fun parseConfig(json: String): ConfigData {
        val root = JSONObject(json)
        val devices = ArrayList<DeviceProfile>()
        val commands = ArrayList<QuickCommand>()
        root.optJSONArray("devices")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name")
                val mac = o.optString("mac")
                if (name.isBlank() || mac.isBlank()) continue
                devices += DeviceProfile(
                    name = name,
                    mac = mac.uppercase(),
                    linkType = enumOrNull<LinkType>(o.optString("link_type")) ?: LinkType.SPP,
                    remark = o.optString("remark"),
                    location = o.optString("location"),
                    monitorPoint = o.optString("monitor_point"),
                    owner = o.optString("owner"),
                    hardware = o.optString("hardware"),
                    sppUuid = o.optString("spp_uuid").ifBlank { DeviceProfile.DEFAULT_SPP_UUID },
                    bleServiceUuid = o.optString("ble_service").ifBlank { DeviceProfile.NUS_SERVICE },
                    bleRxUuid = o.optString("ble_rx").ifBlank { DeviceProfile.NUS_RX },
                    bleTxUuid = o.optString("ble_tx").ifBlank { DeviceProfile.NUS_TX },
                    writeWithResponse = o.optBoolean("write_with_response", true),
                    bleMtu = o.optInt("ble_mtu", 247).coerceIn(23, 517),
                    connectTimeoutSec = o.optInt("connect_timeout", 8).coerceIn(2, 60),
                    autoReconnect = o.optBoolean("auto_reconnect", true),
                    defaultInputMode = enumOrNull<InputMode>(o.optString("default_input_mode")) ?: InputMode.HEX,
                    defaultEncoding = enumOrNull<TextEncoding>(o.optString("default_encoding")) ?: TextEncoding.UTF8,
                    defaultEnding = enumOrNull<LineEnding>(o.optString("default_ending")) ?: LineEnding.CRLF,
                    defaultProtocol = enumOrNull<ProtocolMode>(o.optString("default_protocol")) ?: ProtocolMode.PASSTHROUGH,
                    defaultFrameEnd = enumOrNull<FrameEndRule>(o.optString("default_frame_end")) ?: FrameEndRule.SILENCE_60MS,
                    defaultChecksum = enumOrNull<ChecksumAlgo>(o.optString("default_checksum")) ?: ChecksumAlgo.NONE,
                    previewBeforeSend = o.optBoolean("preview_before_send", true)
                )
            }
        }
        root.optJSONArray("commands")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name")
                if (name.isBlank()) continue
                commands += QuickCommand(
                    name = name,
                    group = o.optString("group").ifBlank { "自定义" },
                    note = o.optString("note"),
                    mode = enumOrNull<InputMode>(o.optString("mode")) ?: InputMode.HEX,
                    hex = o.optString("hex"),
                    text = o.optString("text"),
                    encoding = enumOrNull<TextEncoding>(o.optString("encoding")) ?: TextEncoding.UTF8,
                    ending = enumOrNull<LineEnding>(o.optString("ending")) ?: LineEnding.NONE,
                    checksum = enumOrNull<ChecksumAlgo>(o.optString("checksum")) ?: ChecksumAlgo.NONE,
                    order = enumOrNull<ChecksumOrder>(o.optString("order")) ?: ChecksumOrder.LITTLE,
                    headHex = o.optString("head_hex"),
                    tailHex = o.optString("tail_hex"),
                    risk = enumOrNull<RiskLevel>(o.optString("risk")) ?: RiskLevel.NORMAL,
                    riskNote = o.optString("risk_note"),
                    isEstop = o.optBoolean("is_estop", false)
                )
            }
        }
        return ConfigData(devices, commands)
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? {
        if (name.isNullOrBlank()) return null
        return try { enumValueOf<T>(name) } catch (e: Exception) { null }
    }
}
