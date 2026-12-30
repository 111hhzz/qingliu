package com.qingliu.serial.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.core.model.DisplayEncoding
import com.qingliu.serial.core.model.FrameRecord
import com.qingliu.serial.core.model.TextEncoding
import com.qingliu.serial.core.protocol.HexCodec
import com.qingliu.serial.core.protocol.HexParseResult
import com.qingliu.serial.core.protocol.TextCodec

/** 会话日志 / 终端中的一条收发帧，布局对齐原型 .log-item（左侧色条、元信息行、HEX 行、解码说明）。 */
@Composable
fun FrameRow(frame: FrameRecord, display: DisplayEncoding = DisplayEncoding.AUTO) {
    val p = LocalPalette.current
    val tx = frame.direction == "TX"
    val barColor = when {
        frame.error -> p.amber
        frame.risk -> p.danger
        tx -> p.primary
        else -> p.teal
    }
    val cardBg = when {
        frame.error -> if (p.dark) Color(0xFF2A2318) else Color(0xFFFFFBF2)
        frame.risk -> if (p.dark) Color(0xFF2B1B1D) else Color(0xFFFFF8F8)
        else -> p.card
    }
    val dirBg = when {
        frame.error -> p.amberSoft
        frame.risk -> p.dangerSoft
        tx -> p.primarySoft
        else -> p.tealSoft
    }
    val dirFg = when {
        frame.error -> p.amber
        frame.risk -> p.danger
        tx -> p.primary
        else -> p.teal
    }

    val bytes = remember(frame.bytesHex) {
        (HexCodec.parse(frame.bytesHex) as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
    }
    val hexTokens = remember(frame.bytesHex) { frame.bytesHex.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val byteCount = if (bytes.isNotEmpty()) bytes.size else hexTokens.size

    val decoded: Pair<String?, String?> = remember(frame.bytesHex, frame.textPreview, display) {
        when (display) {
            DisplayEncoding.AUTO -> {
                if (frame.textPreview.isNotBlank()) frame.textPreview to ("文本解码 · 原始 " + byteCount + " 字节")
                else null to null
            }
            DisplayEncoding.HEX_ONLY -> null to null
            else -> {
                val enc = when (display) {
                    DisplayEncoding.UTF8 -> TextEncoding.UTF8
                    DisplayEncoding.ASCII -> TextEncoding.ASCII
                    else -> TextEncoding.GBK
                }
                val text = try {
                    String(bytes, TextCodec.charsetOf(enc)).trim()
                } catch (e: Exception) {
                    ""
                }
                val name = when (display) {
                    DisplayEncoding.UTF8 -> "UTF-8"
                    DisplayEncoding.ASCII -> "ASCII"
                    else -> "GBK"
                }
                if (text.isNotEmpty() && text.none { it == '\uFFFD' || (it.code < 32 && it.code != 9 && it.code != 10 && it.code != 13) }) {
                    text to ("按 " + name + " 解码 · 原始 " + byteCount + " 字节")
                } else {
                    null to ("无法按 " + name + " 解码，可切换为“仅 HEX”查看原始字节")
                }
            }
        }
    }

    val showHex = when (display) {
        DisplayEncoding.HEX_ONLY -> true
        DisplayEncoding.AUTO -> decoded.first == null
        else -> false
    }
    val crcColor = if (p.dark) p.amber else Color(0xFF9A5B04)
    val hexAnnotated = remember(frame.bytesHex, p.dark, frame.format) {
        buildAnnotatedString {
            hexTokens.forEachIndexed { i, tok ->
                if (i > 0) append(" ")
                val isCrc = frame.format == "HEX" && hexTokens.size > 2 && i >= hexTokens.size - 2
                withStyle(SpanStyle(color = if (isCrc) crcColor else p.text)) { append(tok) }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp)
            .clip(RoundedCornerShape(12.dp)).background(cardBg)
            .border(1.dp, p.line2, RoundedCornerShape(12.dp))
            .drawBehind {
                drawRect(color = barColor, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 13.dp, end = 12.dp, top = 9.dp, bottom = 10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.height(18.dp).widthIn(min = 27.dp).clip(RoundedCornerShape(6.dp)).background(dirBg).padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    QText(frame.direction, size = 10.5.sp, color = dirFg, weight = FontWeight.Bold, mono = true, maxLines = 1)
                }
                QText(
                    Fmt.clock(frame.timestamp),
                    size = 10.8.sp,
                    color = p.faint,
                    mono = true,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
                QText(
                    byteCount.toString() + " B",
                    size = 10.8.sp,
                    color = p.faint,
                    mono = true,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Box(
                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(5.dp)).background(p.surface3)
                        .padding(horizontal = 5.dp).padding(vertical = 1.dp)
                ) {
                    QText(frame.format, size = 10.sp, color = p.faint, weight = FontWeight.SemiBold, maxLines = 1)
                }
                if (frame.note.isNotBlank()) {
                    QText(
                        text = frame.note,
                        size = 11.5.sp,
                        color = p.sub,
                        weight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (frame.risk) QTag("高风险", p.danger, p.dangerSoft, modifier = Modifier.padding(start = 4.dp))
                if (frame.error) QTag("异常", p.danger, p.dangerSoft, modifier = Modifier.padding(start = 4.dp))
            }

            if (showHex) {
                QRichText(
                    text = hexAnnotated,
                    size = 13.sp,
                    lineHeight = 21.sp,
                    mono = true,
                    weight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            val mainText = decoded.first
            if (mainText != null) {
                QText(
                    text = mainText,
                    size = 12.5.sp,
                    weight = FontWeight.SemiBold,
                    mono = true,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
            if (display != DisplayEncoding.HEX_ONLY) {
                val decodeNote = decoded.second
                if (decodeNote != null) {
                    QText(
                        text = decodeNote,
                        size = 11.5.sp,
                        color = p.faint,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (frame.note.isNotBlank()) {
                    QText(
                        text = frame.note,
                        size = 12.sp,
                        color = if (frame.error) p.danger else p.sub,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
