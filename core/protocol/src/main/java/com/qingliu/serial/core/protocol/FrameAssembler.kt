package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.FrameEndRule
import java.io.ByteArrayOutputStream

class FrameAssembler(
    private val rule: FrameEndRule = FrameEndRule.SILENCE_60MS,
    private val silenceMs: Long = 60,
    private val fixedLength: Int = 0
) {
    private val buffer = ByteArrayOutputStream()
    private var lastByteAt = 0L

    @Synchronized
    fun feed(bytes: ByteArray, now: Long = System.currentTimeMillis()): List<ByteArray> {
        if (bytes.isEmpty()) return emptyList()
        buffer.write(bytes)
        lastByteAt = now
        val out = ArrayList<ByteArray>()
        when (rule) {
            FrameEndRule.LINE_ENDING -> {
                while (true) {
                    val data = buffer.toByteArray()
                    val idx = data.indexOf(10.toByte())
                    if (idx < 0) break
                    out += data.copyOfRange(0, idx + 1)
                    buffer.reset()
                    if (idx + 1 < data.size) buffer.write(data, idx + 1, data.size - idx - 1)
                }
            }
            FrameEndRule.FIXED_LENGTH -> {
                if (fixedLength > 0) {
                    while (buffer.size() >= fixedLength) {
                        val data = buffer.toByteArray()
                        out += data.copyOfRange(0, fixedLength)
                        buffer.reset()
                        if (data.size > fixedLength) buffer.write(data, fixedLength, data.size - fixedLength)
                    }
                }
            }
            else -> Unit
        }
        return out
    }

    @Synchronized
    fun onTick(now: Long): List<ByteArray> {
        if (buffer.size() == 0) return emptyList()
        if ((rule == FrameEndRule.SILENCE_60MS || rule == FrameEndRule.CRC_HEADER) && now - lastByteAt >= silenceMs) {
            val data = buffer.toByteArray()
            buffer.reset()
            return listOf(data)
        }
        return emptyList()
    }

    @Synchronized
    fun flush(): ByteArray? {
        if (buffer.size() == 0) return null
        val data = buffer.toByteArray()
        buffer.reset()
        return data
    }

    @Synchronized
    fun clear() {
        buffer.reset()
    }
}
