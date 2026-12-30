package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.HexCase

sealed interface HexParseResult {
    data class Ok(val bytes: ByteArray, val empty: Boolean = false) : HexParseResult
    data class Error(val message: String) : HexParseResult
}

object HexCodec {
    fun parse(input: String): HexParseResult {
        val clean = input.trim().replace(Regex("0x", RegexOption.IGNORE_CASE), "").replace(Regex("[\\s,;:\\-]+"), "")
        if (clean.isEmpty()) return HexParseResult.Ok(ByteArray(0), empty = true)
        if (!clean.matches(Regex("^[0-9a-fA-F]+$"))) return HexParseResult.Error("只能包含 0-9、A-F 和分隔空格")
        if (clean.length % 2 != 0) return HexParseResult.Error("HEX 字节必须是偶数位，例如 01 06")
        val bytes = ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return HexParseResult.Ok(bytes)
    }

    fun format(bytes: ByteArray, upper: Boolean = true): String {
        val hex = bytes.joinToString(" ") { b ->
            val s = (b.toInt() and 0xFF).toString(16).padStart(2, '0')
            if (upper) s.uppercase() else s.lowercase()
        }
        return hex
    }

    fun formatCase(bytes: ByteArray, case: HexCase): String = format(bytes, case == HexCase.UPPER)

    fun byteToInt(b: Byte): Int = b.toInt() and 0xFF

    fun previewBytes(hex: String, count: Int = 8): String {
        val r = parse(hex)
        if (r !is HexParseResult.Ok) return hex
        return format(r.bytes.copyOfRange(0, minOf(count, r.bytes.size)))
    }
}
