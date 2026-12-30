package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.QuickCommand
import com.qingliu.serial.core.model.TextEncoding

data class FrameBuildConfig(
    val mode: InputMode = InputMode.HEX,
    val encoding: TextEncoding = TextEncoding.UTF8,
    val ending: LineEnding = LineEnding.NONE,
    val checksum: ChecksumAlgo = ChecksumAlgo.NONE,
    val order: ChecksumOrder = ChecksumOrder.LITTLE,
    val headHex: String = "",
    val tailHex: String = ""
)

sealed interface FrameBuildResult {
    data class Ok(
        val bytes: ByteArray,
        val payload: ByteArray,
        val headBytes: ByteArray,
        val checksumBytes: ByteArray,
        val tailBytes: ByteArray,
        val label: String,
        val note: String
    ) : FrameBuildResult

    data class Error(val message: String) : FrameBuildResult
}

object FrameBuilder {
    fun build(hexInput: String, textInput: String, config: FrameBuildConfig): FrameBuildResult {
        val head = parseOptionalHex(config.headHex, "帧头")
        if (head is HexParseResult.Error) return FrameBuildResult.Error("帧头格式有误：${head.message}")
        val tail = parseOptionalHex(config.tailHex, "帧尾")
        if (tail is HexParseResult.Error) return FrameBuildResult.Error("帧尾格式有误：${tail.message}")
        val headBytes = (head as HexParseResult.Ok).bytes
        val tailBytes = (tail as HexParseResult.Ok).bytes

        val payload: ByteArray = when (config.mode) {
            InputMode.HEX -> {
                when (val r = HexCodec.parse(hexInput)) {
                    is HexParseResult.Error -> return FrameBuildResult.Error(r.message)
                    is HexParseResult.Ok -> {
                        if (r.bytes.isEmpty()) return FrameBuildResult.Error("请输入至少 1 个 HEX 字节")
                        r.bytes
                    }
                }
            }
            InputMode.TEXT -> {
                val r = TextCodec.encode(textInput, config.encoding, config.ending)
                if (r.isFailure) return FrameBuildResult.Error(r.exceptionOrNull()?.message ?: "文本编码失败")
                r.getOrThrow()
            }
        }

        val checksum = Checksums.computeBytes(config.checksum, payload, config.order)
        val all = headBytes + payload + checksum + tailBytes

        val parts = ArrayList<String>()
        if (config.mode == InputMode.HEX) parts += "${payload.size} 字节 HEX"
        else {
            val endingLabel = when (config.ending) {
                LineEnding.NONE -> " · 无换行"
                else -> " · 行结束符 " + config.ending.label
            }
            parts += config.encoding.label + if (checksum.isNotEmpty() || config.ending != LineEnding.NONE) endingLabel else ""
        }
        if (config.checksum != ChecksumAlgo.NONE) {
            parts += "+ ${config.checksum.label}" + if (config.checksum == ChecksumAlgo.CRC16_MODBUS) "（${if (config.order == ChecksumOrder.LITTLE) "小端" else "大端"}）" else ""
        }
        if (headBytes.isNotEmpty()) parts += "帧头 " + HexCodec.format(headBytes)
        if (tailBytes.isNotEmpty()) parts += "帧尾 " + HexCodec.format(tailBytes)

        val note = buildString {
            append("共 ${all.size} 字节")
            if (checksum.isNotEmpty()) {
                val inputLen = all.size - checksum.size - headBytes.size - tailBytes.size
                append(" = 输入 $inputLen + 校验 ${checksum.size}")
            }
            if (headBytes.isNotEmpty()) append(" + 帧头 ${headBytes.size}")
            if (tailBytes.isNotEmpty()) append(" + 帧尾 ${tailBytes.size}")
            if (checksum.isEmpty()) append("，无校验")
        }

        return FrameBuildResult.Ok(
            bytes = all,
            payload = payload,
            headBytes = headBytes,
            checksumBytes = checksum,
            tailBytes = tailBytes,
            label = parts.joinToString(" · "),
            note = note
        )
    }

    fun buildForCommand(command: QuickCommand): FrameBuildResult {
        return build(
            hexInput = command.hex,
            textInput = command.text,
            config = FrameBuildConfig(
                mode = command.mode,
                encoding = command.encoding,
                ending = command.ending,
                checksum = command.checksum,
                order = command.order,
                headHex = command.headHex,
                tailHex = command.tailHex
            )
        )
    }

    private fun parseOptionalHex(input: String, label: String): HexParseResult {
        val r = HexCodec.parse(input)
        if (r is HexParseResult.Ok) return r
        return HexParseResult.Error((r as HexParseResult.Error).message)
    }
}
