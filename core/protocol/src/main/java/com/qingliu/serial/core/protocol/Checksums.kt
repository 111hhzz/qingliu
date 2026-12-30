package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder

object Checksums {
    fun crc16Modbus(data: ByteArray): Int {
        var crc = 0xFFFF
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if (crc and 1 != 0) (crc ushr 1) xor 0xA001 else crc ushr 1
            }
        }
        return crc and 0xFFFF
    }

    fun crc8Atm(data: ByteArray): Int {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if (crc and 0x80 != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF
            }
        }
        return crc and 0xFF
    }

    fun xor(data: ByteArray): Int {
        var x = 0
        for (b in data) x = x xor (b.toInt() and 0xFF)
        return x and 0xFF
    }

    fun sum8(data: ByteArray): Int {
        var s = 0
        for (b in data) s = (s + (b.toInt() and 0xFF)) and 0xFF
        return s
    }

    fun computeBytes(algo: ChecksumAlgo, data: ByteArray, order: ChecksumOrder): ByteArray {
        return when (algo) {
            ChecksumAlgo.NONE -> ByteArray(0)
            ChecksumAlgo.CRC16_MODBUS -> {
                val c = crc16Modbus(data)
                if (order == ChecksumOrder.LITTLE) byteArrayOf((c and 0xFF).toByte(), ((c shr 8) and 0xFF).toByte())
                else byteArrayOf(((c shr 8) and 0xFF).toByte(), (c and 0xFF).toByte())
            }
            ChecksumAlgo.CRC8 -> byteArrayOf(crc8Atm(data).toByte())
            ChecksumAlgo.XOR -> byteArrayOf(xor(data).toByte())
            ChecksumAlgo.SUM -> byteArrayOf(sum8(data).toByte())
        }
    }

    fun valueLabel(algo: ChecksumAlgo, value: Int): String = when (algo) {
        ChecksumAlgo.NONE -> "无"
        ChecksumAlgo.CRC16_MODBUS -> "0x" + value.toString(16).uppercase().padStart(4, '0')
        else -> "0x" + value.toString(16).uppercase().padStart(2, '0')
    }

    fun scalar(algo: ChecksumAlgo, data: ByteArray): Int = when (algo) {
        ChecksumAlgo.NONE -> 0
        ChecksumAlgo.CRC16_MODBUS -> crc16Modbus(data)
        ChecksumAlgo.CRC8 -> crc8Atm(data)
        ChecksumAlgo.XOR -> xor(data)
        ChecksumAlgo.SUM -> sum8(data)
    }
}
