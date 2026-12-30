package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder

sealed interface ModbusBuildResult {
    data class Ok(val bytes: ByteArray, val summary: String) : ModbusBuildResult
    data class Error(val message: String) : ModbusBuildResult
}

sealed interface ModbusParseResult {
    data class Ok(val slave: Int, val function: Int, val registers: List<Int>, val raw: ByteArray, val byteCount: Int = 0) : ModbusParseResult
    data class ExceptionResponse(val slave: Int, val function: Int, val code: Int, val message: String) : ModbusParseResult
    data class Error(val message: String) : ModbusParseResult
}

object ModbusRtuMaster {
    fun buildRequest(fn: Int, slave: Int, start: Int, qty: Int = 1, value: Int = 0, valuesHex: String = ""): ModbusBuildResult {
        if (slave !in 1..247) return ModbusBuildResult.Error("从站地址需为 1–247 的整数")
        if (start !in 0..65535) return ModbusBuildResult.Error("起始地址需为 0–65535 的整数")
        val pdu = ArrayList<Int>()
        pdu += slave
        when (fn) {
            3, 4 -> {
                if (qty !in 1..125) return ModbusBuildResult.Error("寄存器数量需为 1–125 的整数")
                pdu += fn
                pdu += (start shr 8) and 0xFF
                pdu += start and 0xFF
                pdu += (qty shr 8) and 0xFF
                pdu += qty and 0xFF
            }
            6 -> {
                if (value !in 0..65535) return ModbusBuildResult.Error("写入值需为 0–65535 的整数（可用 0x 前缀）")
                pdu += 6
                pdu += (start shr 8) and 0xFF
                pdu += start and 0xFF
                pdu += (value shr 8) and 0xFF
                pdu += value and 0xFF
            }
            16 -> {
                if (qty !in 1..123) return ModbusBuildResult.Error("寄存器数量需为 1–123 的整数")
                val parsed = HexCodec.parse(valuesHex)
                if (parsed is HexParseResult.Error) return ModbusBuildResult.Error("写入值格式有误：${parsed.message}")
                val payload = (parsed as HexParseResult.Ok).bytes
                if (payload.size != qty * 2) return ModbusBuildResult.Error("写入值字节数（${payload.size}）需等于 数量 × 2（${qty * 2}）")
                pdu += 16
                pdu += (start shr 8) and 0xFF
                pdu += start and 0xFF
                pdu += (qty shr 8) and 0xFF
                pdu += qty and 0xFF
                pdu += qty * 2
                payload.forEach { pdu += it.toInt() and 0xFF }
            }
            else -> return ModbusBuildResult.Error("暂只支持 03 / 04 / 06 / 10 功能码")
        }
        val body = pdu.map { it.toByte() }.toByteArray()
        val crc = Checksums.computeBytes(ChecksumAlgo.CRC16_MODBUS, body, ChecksumOrder.LITTLE)
        val frame = body + crc
        val fnNames = mapOf(3 to "读保持寄存器", 4 to "读输入寄存器", 6 to "写单寄存器", 16 to "写多寄存器")
        val summary = buildString {
            append("从站 $slave · 功能 ${fn.toString().padStart(2, '0')} ${fnNames[fn] ?: ""} · 起始 $start")
            if (fn == 3 || fn == 4 || fn == 16) append(" · 数量 $qty")
            if (fn == 6) append(" · 写入值 $value (0x${value.toString(16).uppercase().padStart(4, '0')})")
        }
        return ModbusBuildResult.Ok(frame, summary)
    }

    fun parseResponse(response: ByteArray): ModbusParseResult {
        if (response.size < 5) return ModbusParseResult.Error("响应帧过短")
        val withoutCrc = response.copyOfRange(0, response.size - 2)
        val wantCrc = Checksums.computeBytes(ChecksumAlgo.CRC16_MODBUS, withoutCrc, ChecksumOrder.LITTLE)
        val gotCrc = response.copyOfRange(response.size - 2, response.size)
        if (!wantCrc.contentEquals(gotCrc)) return ModbusParseResult.Error("CRC 校验失败")
        val slave = response[0].toInt() and 0xFF
        val func = response[1].toInt() and 0xFF
        if (func and 0x80 != 0) {
            val code = if (response.size > 2) response[2].toInt() and 0xFF else 0
            return ModbusParseResult.ExceptionResponse(slave, func and 0x7F, code, exceptionText(code))
        }
        return when (func) {
            3, 4 -> {
                val byteCount = response[2].toInt() and 0xFF
                if (response.size < 3 + byteCount + 2) return ModbusParseResult.Error("响应字节数不足")
                val regs = ArrayList<Int>()
                var i = 0
                while (i + 1 < byteCount) {
                    val hi = response[3 + i].toInt() and 0xFF
                    val lo = response[3 + i + 1].toInt() and 0xFF
                    regs += (hi shl 8) or lo
                    i += 2
                }
                ModbusParseResult.Ok(slave, func, regs, response, byteCount)
            }
            6, 16 -> ModbusParseResult.Ok(slave, func, emptyList(), response)
            else -> ModbusParseResult.Error("未支持的功能码 ${func.toString(16)}")
        }
    }

    fun exceptionText(code: Int): String = when (code) {
        1 -> "非法功能：从站不支持该功能码"
        2 -> "非法数据地址：寄存器地址或数量超出范围"
        3 -> "非法数据值：写入值或数量不被接受"
        4 -> "从站设备故障"
        5 -> "确认：请求已接受，正在处理"
        6 -> "从站设备忙：稍后重试"
        8 -> "存储奇偶性差错"
        10 -> "网关路径不可用"
        11 -> "网关目标设备响应失败"
        else -> "未知异常码"
    }

    fun registerDisplayBase(fn: Int, start: Int): Int = (if (fn == 4) 30001 else 40001) + start

    fun parseNumber(input: String): Int? {
        val s = input.trim()
        if (s.isEmpty()) return null
        return try {
            when {
                s.startsWith("0x", ignoreCase = true) -> s.substring(2).toIntOrNull(16)
                else -> s.toLongOrNull()?.takeIf { it in 0..65535 }?.toInt()
            }
        } catch (e: Exception) { null }
    }
}
