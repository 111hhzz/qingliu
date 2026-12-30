package com.qingliu.serial.core.model

enum class LinkType(val label: String) { SPP("经典 SPP"), BLE("BLE UART") }

enum class ChecksumAlgo(val label: String) {
    NONE("无"),
    CRC16_MODBUS("CRC16-Modbus"),
    CRC8("CRC8"),
    XOR("XOR"),
    SUM("累加和")
}

enum class ChecksumOrder(val label: String) { LITTLE("小端 · 低字节在前"), BIG("大端 · 高字节在前") }

enum class InputMode(val label: String) { HEX("HEX"), TEXT("文本") }

enum class TextEncoding(val label: String) { UTF8("UTF-8"), ASCII("ASCII"), GBK("GBK") }

enum class DisplayEncoding(val label: String, val desc: String) {
    AUTO("自动 · HEX + 文本", "HEX 为主，附文本解码"),
    HEX_ONLY("仅 HEX", "仅原始十六进制"),
    UTF8("UTF-8", "按 UTF-8 解码"),
    ASCII("ASCII", "按 ASCII 解码"),
    GBK("GBK", "按 GBK 解码")
}

enum class LineEnding(val label: String) { NONE("无"), LF("\\n"), CRLF("\\r\\n"), CR("\\r") }

enum class RiskLevel { NORMAL, HIGH }

enum class ProtocolMode(val label: String) {
    PASSTHROUGH("原始字节透传"),
    CHECKSUM("校验帧"),
    MODBUS("Modbus RTU 主站")
}

enum class FrameEndRule(val label: String) {
    SILENCE_60MS("静默 60 ms"),
    LINE_ENDING("行尾换行"),
    FIXED_LENGTH("固定长度"),
    CRC_HEADER("CRC / 帧头匹配")
}

enum class HexCase(val label: String) { UPPER("大写"), LOWER("小写") }

enum class ThemeMode(val label: String) { SYSTEM("跟随系统"), LIGHT("浅色"), DARK("深色") }

data class DeviceProfile(
    val id: Long = 0,
    val name: String = "",
    val mac: String = "",
    val linkType: LinkType = LinkType.SPP,
    val remark: String = "",
    val location: String = "",
    val monitorPoint: String = "",
    val owner: String = "",
    val hardware: String = "",
    val sppUuid: String = DEFAULT_SPP_UUID,
    val bleServiceUuid: String = NUS_SERVICE,
    val bleRxUuid: String = NUS_RX,
    val bleTxUuid: String = NUS_TX,
    val writeWithResponse: Boolean = true,
    val bleMtu: Int = 247,
    val connectTimeoutSec: Int = 8,
    val autoReconnect: Boolean = true,
    val defaultInputMode: InputMode = InputMode.HEX,
    val defaultEncoding: TextEncoding = TextEncoding.UTF8,
    val defaultEnding: LineEnding = LineEnding.CRLF,
    val defaultProtocol: ProtocolMode = ProtocolMode.PASSTHROUGH,
    val defaultFrameEnd: FrameEndRule = FrameEndRule.SILENCE_60MS,
    val defaultChecksum: ChecksumAlgo = ChecksumAlgo.NONE,
    val previewBeforeSend: Boolean = true,
    val lastConnectedAt: Long = 0
) {
    companion object {
        const val DEFAULT_SPP_UUID = "00001101-0000-1000-8000-00805F9B34FB"
        const val NUS_SERVICE = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
        const val NUS_RX = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
        const val NUS_TX = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"
    }
}

data class QuickCommand(
    val id: Long = 0,
    val name: String = "",
    val group: String = "自定义",
    val note: String = "",
    val mode: InputMode = InputMode.HEX,
    val hex: String = "",
    val text: String = "",
    val encoding: TextEncoding = TextEncoding.UTF8,
    val ending: LineEnding = LineEnding.NONE,
    val checksum: ChecksumAlgo = ChecksumAlgo.CRC16_MODBUS,
    val order: ChecksumOrder = ChecksumOrder.LITTLE,
    val headHex: String = "",
    val tailHex: String = "",
    val risk: RiskLevel = RiskLevel.NORMAL,
    val riskNote: String = "",
    val isEstop: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
) {
    val isHighRisk: Boolean get() = risk == RiskLevel.HIGH
}

data class Session(
    val id: String,
    val deviceId: Long = 0,
    val deviceName: String = "",
    val mac: String = "",
    val linkType: LinkType = LinkType.SPP,
    val site: String = "",
    val operator: String = "",
    val sampleId: String = "",
    val note: String = "",
    val startedAt: Long = 0,
    val endedAt: Long = 0,
    val txCount: Int = 0,
    val rxCount: Int = 0
) {
    val isRunning: Boolean get() = endedAt == 0L
}

data class FrameRecord(
    val id: Long = 0,
    val sessionId: String,
    val timestamp: Long,
    val direction: String,
    val bytesHex: String,
    val format: String = "HEX",
    val note: String = "",
    val risk: Boolean = false,
    val error: Boolean = false,
    val textPreview: String = ""
)

data class SendHistoryItem(val id: Long = 0, val text: String, val mode: InputMode, val timestamp: Long)

data class AppSettings(
    val onboarded: Boolean = false,
    val previewNormal: Boolean = true,
    val defaultInputMode: InputMode = InputMode.HEX,
    val defaultEncoding: TextEncoding = TextEncoding.UTF8,
    val displayEncoding: DisplayEncoding = DisplayEncoding.AUTO,
    val defaultChecksum: ChecksumAlgo = ChecksumAlgo.NONE,
    val minGapMs: Int = 100,
    val cooldownMs: Int = 800,
    val retentionDays: Int = 30,
    val retentionSessions: Int = 200,
    val autoReconnect: Boolean = true,
    val foregroundService: Boolean = true,
    val hexCase: HexCase = HexCase.UPPER,
    val theme: ThemeMode = ThemeMode.SYSTEM
)

data class ScannedDevice(
    val name: String,
    val mac: String,
    val rssi: Int? = null,
    val linkType: LinkType = LinkType.SPP,
    val bonded: Boolean = false,
    val serviceUuids: List<String> = emptyList(),
    val lastSeen: Long = 0
) {
    val displayName: String get() = name.ifBlank { "未命名设备" }
    val hasNus: Boolean get() = serviceUuids.any { it.startsWith("6E400001", ignoreCase = true) || it.startsWith("FFE0", ignoreCase = true) || it.startsWith("0000FFE0", ignoreCase = true) }
}
