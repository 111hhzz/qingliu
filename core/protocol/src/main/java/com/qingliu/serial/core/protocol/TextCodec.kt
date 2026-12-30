package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.TextEncoding
import java.nio.charset.Charset

object TextCodec {
    fun charsetOf(encoding: TextEncoding): Charset = when (encoding) {
        TextEncoding.UTF8 -> Charsets.UTF_8
        TextEncoding.ASCII -> Charsets.US_ASCII
        TextEncoding.GBK -> try { Charset.forName("GBK") } catch (e: Exception) { Charsets.UTF_8 }
    }

    fun encode(text: String, encoding: TextEncoding, ending: LineEnding): Result<ByteArray> {
        if (text.isEmpty()) return Result.failure(IllegalArgumentException("请输入文本内容"))
        if (encoding == TextEncoding.ASCII && text.any { it.code > 0x7F }) {
            return Result.failure(IllegalArgumentException("ASCII 编码只能包含英文字符；中文请改用 UTF-8"))
        }
        val charset = if (encoding == TextEncoding.GBK) {
            try { Charset.forName("GBK") } catch (e: Exception) {
                return Result.failure(IllegalArgumentException("当前环境不支持 GBK 编码"))
            }
        } else charsetOf(encoding)
        val body = text.toByteArray(charset)
        val endingBytes = when (ending) {
            LineEnding.NONE -> ByteArray(0)
            LineEnding.LF -> byteArrayOf(10)
            LineEnding.CRLF -> byteArrayOf(13, 10)
            LineEnding.CR -> byteArrayOf(13)
        }
        return Result.success(body + endingBytes)
    }

    fun decode(bytes: ByteArray, encoding: TextEncoding): String = String(bytes, charsetOf(encoding))

    fun printableAscii(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        if (bytes.all { val v = it.toInt() and 0xFF; v == 9 || v == 10 || v == 13 || v in 32..126 }) {
            return String(bytes, Charsets.US_ASCII)
        }
        return ""
    }
}
