package com.qingliu.serial.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingliu.serial.AppController
import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.protocol.Checksums
import com.qingliu.serial.core.protocol.HexCodec
import com.qingliu.serial.core.protocol.HexParseResult
import com.qingliu.serial.core.protocol.ModbusBuildResult
import com.qingliu.serial.core.protocol.ModbusParseResult
import com.qingliu.serial.core.protocol.ModbusRtuMaster
import com.qingliu.serial.ui.LocalPalette
import com.qingliu.serial.ui.MainTab
import com.qingliu.serial.ui.QBytesBar
import com.qingliu.serial.ui.QCard
import com.qingliu.serial.ui.QChip
import com.qingliu.serial.ui.QField
import com.qingliu.serial.ui.QIcon
import com.qingliu.serial.ui.QInlineButton
import com.qingliu.serial.ui.QNotice
import com.qingliu.serial.ui.QNoticeKind
import com.qingliu.serial.ui.QResultBox
import com.qingliu.serial.ui.QResultButton
import com.qingliu.serial.ui.QResultHead
import com.qingliu.serial.ui.QRichText
import com.qingliu.serial.ui.QScreen
import com.qingliu.serial.ui.QSectionLabel
import com.qingliu.serial.ui.QSegmented
import com.qingliu.serial.ui.QText
import com.qingliu.serial.ui.copyToClipboard
import com.qingliu.serial.ui.readClipboard

private val ALGO_OPTIONS: List<Pair<ChecksumAlgo, String>> = listOf(
    ChecksumAlgo.CRC16_MODBUS to "CRC16-Modbus",
    ChecksumAlgo.CRC8 to "CRC8",
    ChecksumAlgo.XOR to "XOR",
    ChecksumAlgo.SUM to "累加和"
)

private val FN_OPTIONS: List<Pair<Int, String>> = listOf(
    3 to "03 读保持寄存器",
    4 to "04 读输入寄存器",
    6 to "06 写单寄存器",
    16 to "10 写多寄存器"
)

private val EXCEPTION_LEGEND: List<Pair<String, String>> = listOf(
    "01" to "非法功能：从站不支持该功能码",
    "02" to "非法数据地址：寄存器地址或数量超出范围",
    "03" to "非法数据值：写入值或数量不被接受",
    "04" to "从站设备故障：执行时发生不可恢复错误",
    "05" to "确认：请求已接受，正在处理",
    "06" to "从站设备忙：稍后重试"
)

private fun algoLabel(algo: ChecksumAlgo): String = when (algo) {
    ChecksumAlgo.CRC16_MODBUS -> "CRC16-Modbus"
    ChecksumAlgo.CRC8 -> "CRC8"
    ChecksumAlgo.XOR -> "XOR"
    ChecksumAlgo.SUM -> "累加和"
    ChecksumAlgo.NONE -> "无"
}

private fun hh(b: Byte): String = (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
private fun hx(bytes: ByteArray): String = bytes.joinToString(" ") { hh(it) }
private fun preview0x(bytes: ByteArray): String = bytes.joinToString(" ") { "0x" + hh(it) }
private fun hex4(v: Int): String = v.toString(16).uppercase().padStart(4, '0')

private data class CsInfo(
    val label: String,
    val value: String,
    val bytes: ByteArray,
    val orderNote: String
)

private fun csInfo(algo: ChecksumAlgo, order: ChecksumOrder, data: ByteArray): CsInfo {
    val bytes = Checksums.computeBytes(algo, data, order)
    return when (algo) {
        ChecksumAlgo.CRC16_MODBUS -> CsInfo(
            label = "CRC-16/MODBUS",
            value = Checksums.valueLabel(algo, Checksums.crc16Modbus(data)),
            bytes = bytes,
            orderNote = if (order == ChecksumOrder.LITTLE) "小端 · 低字节在前" else "大端 · 高字节在前"
        )
        ChecksumAlgo.CRC8 -> CsInfo("CRC-8/ATM", Checksums.valueLabel(algo, Checksums.crc8Atm(data)), bytes, "1 字节，无字节序")
        ChecksumAlgo.XOR -> CsInfo("XOR 异或校验", Checksums.valueLabel(algo, Checksums.xor(data)), bytes, "1 字节，无字节序")
        ChecksumAlgo.SUM -> CsInfo("累加和（低 8 位）", Checksums.valueLabel(algo, Checksums.sum8(data)), bytes, "1 字节，无字节序")
        ChecksumAlgo.NONE -> CsInfo("无", "—", bytes, "")
    }
}

private sealed interface VerifyState {
    val kind: QNoticeKind
    val text: String

    data class Plain(override val text: String) : VerifyState {
        override val kind: QNoticeKind = QNoticeKind.PLAIN
    }

    data class Green(override val text: String) : VerifyState {
        override val kind: QNoticeKind = QNoticeKind.GREEN
    }

    data class Red(override val text: String) : VerifyState {
        override val kind: QNoticeKind = QNoticeKind.RED
    }
}

private fun verifyFrame(
    rawInput: String,
    algo: ChecksumAlgo,
    order: ChecksumOrder,
    headBytes: ByteArray,
    tailBytes: ByteArray
): VerifyState {
    val raw = HexCodec.parse(rawInput)
    if (raw is HexParseResult.Error) return VerifyState.Plain("完整帧 HEX 格式有误：" + raw.message)
    val ok = raw as HexParseResult.Ok
    if (ok.empty) return VerifyState.Plain("输入完整帧后自动校验")
    var bytes = ok.bytes
    if (headBytes.isNotEmpty() && bytes.size >= headBytes.size && headBytes.indices.all { bytes[it] == headBytes[it] }) {
        bytes = bytes.copyOfRange(headBytes.size, bytes.size)
    }
    if (tailBytes.isNotEmpty() && bytes.size >= tailBytes.size && tailBytes.indices.all { bytes[bytes.size - tailBytes.size + it] == tailBytes[it] }) {
        bytes = bytes.copyOfRange(0, bytes.size - tailBytes.size)
    }
    val csLen = Checksums.computeBytes(algo, ByteArray(0), order).size
    if (bytes.size <= csLen) return VerifyState.Red("帧长度不足：除校验字节外没有可校验的数据。")
    val payload = bytes.copyOfRange(0, bytes.size - csLen)
    val got = bytes.copyOfRange(bytes.size - csLen, bytes.size)
    val want = Checksums.computeBytes(algo, payload, order)
    val name = algoLabel(algo)
    return if (got.contentEquals(want)) {
        VerifyState.Green("校验通过 · 数据 " + payload.size + " 字节 · 校验字节 " + hx(got) + " 与 " + name + " 计算值一致。")
    } else {
        VerifyState.Red("校验失败 · 数据 " + payload.size + " 字节 · 帧末校验字节 " + hx(got) + "，按 " + name + " 计算应为 " + hx(want))
    }
}

@Composable
fun ProtocolToolsScreen(controller: AppController) {
    var tab by remember { mutableStateOf(0) }

    QScreen(
        title = "协议工具",
        main = true,
        bottomBar = { AppBottomBar(controller, MainTab.TOOLS) }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
        ) {
            QSegmented(
                options = listOf(0, 1),
                selected = tab,
                label = { if (it == 0) "校验 / 组帧" else "Modbus 主站" },
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth(),
                icon = { if (it == 0) "shield-check" else "cpu" }
            )
            Spacer(Modifier.height(2.dp))
            if (tab == 0) ChecksumPanel(controller) else ModbusPanel(controller)
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChecksumPanel(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current

    var input by remember { mutableStateOf("01 03 00 00 00 02") }
    var head by remember { mutableStateOf("") }
    var tail by remember { mutableStateOf("") }
    var algo by remember { mutableStateOf(ChecksumAlgo.CRC16_MODBUS) }
    var order by remember { mutableStateOf(ChecksumOrder.LITTLE) }
    var verifyInput by remember { mutableStateOf("01 03 04 00 F5 00 64 EB EA") }

    val dataParsed = remember(input) { HexCodec.parse(input) }
    val headParsed = remember(head) { HexCodec.parse(head) }
    val tailParsed = remember(tail) { HexCodec.parse(tail) }

    val parseError: String? = when {
        dataParsed is HexParseResult.Error -> dataParsed.message
        headParsed is HexParseResult.Error -> "帧头：" + headParsed.message
        tailParsed is HexParseResult.Error -> "帧尾：" + tailParsed.message
        else -> null
    }
    val dataBytes: ByteArray = (dataParsed as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
    val headBytes: ByteArray = (headParsed as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
    val tailBytes: ByteArray = (tailParsed as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
    val isEmptyData = dataParsed is HexParseResult.Ok && dataParsed.empty

    val info = remember(algo, order, dataBytes) { csInfo(algo, order, dataBytes) }
    val frame: ByteArray? = if (parseError == null && !isEmptyData) headBytes + dataBytes + info.bytes + tailBytes else null
    val frameHex = frame?.let { hx(it) } ?: ""

    val verifyState = remember(parseError, verifyInput, algo, order, head, tail) {
        if (parseError != null) VerifyState.Plain("先修正上方 HEX 格式")
        else verifyFrame(verifyInput, algo, order, headBytes, tailBytes)
    }

    QSectionLabel("帧校验与组帧")
    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
        QField(
            value = input,
            onValueChange = { input = it },
            label = "待校验数据（HEX）",
            mono = true,
            singleLine = false,
            minHeight = 68.dp,
            textMinHeight = 40.dp,
            textSize = 13.5.sp
        )
        val hintText: String
        val hintColor: Color
        when {
            parseError != null -> {
                hintText = "格式有误：" + parseError
                hintColor = p.danger
            }
            isEmptyData -> {
                hintText = "尚未输入数据"
                hintColor = p.faint
            }
            else -> {
                hintText = dataBytes.size.toString() + " 字节 · " + preview0x(dataBytes)
                hintColor = p.faint
            }
        }
        QText(hintText, size = 11.5.sp, color = hintColor, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))

        QText("校验算法", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ALGO_OPTIONS.forEach { (value, label) ->
                QChip(text = label, selected = algo == value, onClick = { algo = value }, small = true)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QText("字节序", size = 11.5.sp, color = p.faint, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            QSegmented(
                options = listOf(ChecksumOrder.LITTLE, ChecksumOrder.BIG),
                selected = order,
                label = { if (it == ChecksumOrder.LITTLE) "小端 · 低字节在前" else "大端 · 高字节在前" },
                onSelect = { order = it },
                modifier = Modifier.weight(1f),
                compact = true
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QField(
                value = head,
                onValueChange = { head = it },
                modifier = Modifier.weight(1f),
                label = "帧头（可选 HEX）",
                placeholder = "如 AA 55",
                mono = true,
                textSize = 12.5.sp
            )
            QField(
                value = tail,
                onValueChange = { tail = it },
                modifier = Modifier.weight(1f),
                label = "帧尾（可选 HEX）",
                placeholder = "如 0D 0A",
                mono = true,
                textSize = 12.5.sp
            )
        }
    }

    QResultBox(modifier = Modifier.padding(top = 10.dp)) {
        QResultHead("组帧结果", if (frame != null) frame.size.toString() + " B" else "—")
        when {
            parseError != null -> {
                QBytesBar(data = ByteArray(0), dark = true, message = "HEX 格式有误", messageRisk = true)
                QText(parseError, size = 11.5.sp, color = Color.White.copy(alpha = 0.74f), lineHeight = 18.sp, modifier = Modifier.padding(top = 9.dp))
            }
            isEmptyData -> {
                QBytesBar(data = ByteArray(0), dark = true, message = "等待输入数据")
                QText("输入 HEX 字节后自动组帧", size = 11.5.sp, color = Color.White.copy(alpha = 0.74f), lineHeight = 18.sp, modifier = Modifier.padding(top = 9.dp))
            }
            else -> {
                QBytesBar(data = dataBytes, head = headBytes, crc = info.bytes, tail = tailBytes, dark = true)
                val detail: AnnotatedString = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF1F6FC))) { append(info.label) }
                    append(" = ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF1F6FC))) { append(info.value) }
                    append(" → " + info.orderNote + " ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF1F6FC))) { append(hx(info.bytes)) }
                    if (headBytes.isNotEmpty()) append(" · 帧头 " + hx(headBytes))
                    if (tailBytes.isNotEmpty()) append(" · 帧尾 " + hx(tailBytes))
                }
                QRichText(
                    text = detail,
                    size = 11.5.sp,
                    color = Color.White.copy(alpha = 0.74f),
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 9.dp)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QResultButton(
                text = "复制 HEX",
                icon = "copy",
                onClick = {
                    if (frameHex.isNotEmpty()) {
                        val ok = copyToClipboard(ctx, frameHex)
                        controller.toast(if (ok) "已复制 " + (frame?.size ?: 0) + " B" else "复制失败，请手动选择文本")
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = frame != null
            )
            QResultButton(
                text = "去终端发送",
                icon = "terminal",
                light = true,
                onClick = { if (frame != null) controller.openInTerminal(frameHex) },
                modifier = Modifier.weight(1f),
                enabled = frame != null
            )
        }
    }

    QSectionLabel("校验已有帧")
    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
        QField(
            value = verifyInput,
            onValueChange = { verifyInput = it },
            label = "完整帧（HEX）",
            mono = true,
            singleLine = false,
            minHeight = 68.dp,
            textMinHeight = 40.dp,
            textSize = 13.5.sp
        )
        QNotice(
            text = verifyState.text,
            kind = verifyState.kind,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

@Composable
private fun ModbusPanel(controller: AppController) {
    val p = LocalPalette.current
    val ctx = LocalContext.current

    var fn by remember { mutableStateOf(3) }
    var addrText by remember { mutableStateOf("1") }
    var startText by remember { mutableStateOf("0") }
    var qtyText by remember { mutableStateOf("2") }
    var valueText by remember { mutableStateOf("1") }
    var valsText by remember { mutableStateOf("00 01 00 02") }
    var qty10Text by remember { mutableStateOf("2") }
    var respInput by remember { mutableStateOf("") }

    val build: ModbusBuildResult = remember(fn, addrText, startText, qtyText, valueText, valsText, qty10Text) {
        val addr = ModbusRtuMaster.parseNumber(addrText)
        val start = ModbusRtuMaster.parseNumber(startText)
        when {
            addr == null -> ModbusBuildResult.Error("从站地址需为 1–247 的整数")
            start == null -> ModbusBuildResult.Error("起始地址需为 0–65535 的整数")
            fn == 3 || fn == 4 -> {
                val qty = ModbusRtuMaster.parseNumber(qtyText)
                if (qty == null) ModbusBuildResult.Error("寄存器数量需为 1–125 的整数")
                else ModbusRtuMaster.buildRequest(fn = fn, slave = addr, start = start, qty = qty)
            }
            fn == 6 -> {
                val v = ModbusRtuMaster.parseNumber(valueText)
                if (v == null) ModbusBuildResult.Error("写入值需为 0–65535 的整数（可用 0x 前缀）")
                else ModbusRtuMaster.buildRequest(fn = fn, slave = addr, start = start, value = v)
            }
            else -> {
                val qty = ModbusRtuMaster.parseNumber(qty10Text)
                if (qty == null) ModbusBuildResult.Error("寄存器数量需为 1–123 的整数")
                else ModbusRtuMaster.buildRequest(fn = fn, slave = addr, start = start, qty = qty, valuesHex = valsText)
            }
        }
    }

    val reqOk = build as? ModbusBuildResult.Ok
    val startInt = ModbusRtuMaster.parseNumber(startText) ?: 0
    val valueInt = ModbusRtuMaster.parseNumber(valueText) ?: 0
    val hint = when (fn) {
        3 -> "地址 0 对应 40001"
        4 -> "地址 0 对应 30001"
        else -> ""
    }

    QSectionLabel("请求构造")
    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
        QText("功能码", size = 11.5.sp, color = p.faint, modifier = Modifier.padding(bottom = 6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FN_OPTIONS.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { (value, label) ->
                        QChip(
                            text = label,
                            selected = fn == value,
                            onClick = { fn = value },
                            small = true,
                            alignStart = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QField(
                value = addrText,
                onValueChange = { addrText = it },
                modifier = Modifier.weight(1f),
                label = "从站地址（1–247）",
                mono = true,
                keyboardType = KeyboardType.Number
            )
            QField(
                value = startText,
                onValueChange = { startText = it },
                modifier = Modifier.weight(1f),
                label = "起始地址",
                mono = true,
                keyboardType = KeyboardType.Number
            )
        }

        if (fn == 3 || fn == 4) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    modifier = Modifier.weight(1f),
                    label = "寄存器数量",
                    mono = true,
                    keyboardType = KeyboardType.Number
                )
                Spacer(Modifier.weight(1f))
            }
        } else if (fn == 6) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    modifier = Modifier.weight(1f),
                    label = "写入值",
                    mono = true
                )
                Spacer(Modifier.weight(1f))
            }
        } else {
            QField(
                value = valsText,
                onValueChange = { valsText = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = "写入值（HEX）",
                mono = true
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QField(
                    value = qty10Text,
                    onValueChange = { qty10Text = it },
                    modifier = Modifier.width(132.dp),
                    label = "寄存器数量",
                    mono = true,
                    keyboardType = KeyboardType.Number
                )
                Spacer(Modifier.weight(1f))
            }
        }
        if (hint.isNotEmpty()) {
            QText(hint, size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 8.dp))
        }
    }

    QResultBox(modifier = Modifier.padding(top = 10.dp)) {
        val ok = build as? ModbusBuildResult.Ok
        QResultHead("将发送的请求帧", if (ok != null) ok.bytes.size.toString() + " B" else "—")
        if (ok != null) {
            val body = ok.bytes.copyOfRange(0, ok.bytes.size - 2)
            val crcBytes = ok.bytes.copyOfRange(ok.bytes.size - 2, ok.bytes.size)
            val crcValue = Checksums.crc16Modbus(body)
            QBytesBar(data = body, crc = crcBytes, dark = true)
            val detail = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF1F6FC))) { append(ok.summary) }
                append(" · CRC16 " + hex4(crcValue) + "（小端 " + hh(crcBytes[0]) + " " + hh(crcBytes[1]) + "）")
            }
            QRichText(
                text = detail,
                size = 11.5.sp,
                color = Color.White.copy(alpha = 0.74f),
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 9.dp)
            )
        } else {
            val err = (build as ModbusBuildResult.Error).message
            QBytesBar(data = ByteArray(0), dark = true, message = "参数有误", messageRisk = true)
            QText(err, size = 11.5.sp, color = Color.White.copy(alpha = 0.74f), lineHeight = 18.sp, modifier = Modifier.padding(top = 9.dp))
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QResultButton(
                text = "复制 HEX",
                icon = "copy",
                onClick = {
                    if (ok != null) {
                        val done = copyToClipboard(ctx, hx(ok.bytes))
                        controller.toast(if (done) "已复制 " + ok.bytes.size + " B" else "复制失败，请手动选择文本")
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = ok != null
            )
            QResultButton(
                text = "通过当前设备发送",
                icon = "send",
                light = true,
                onClick = {
                    if (ok != null) controller.sendBytes(ok.bytes, "Modbus 请求", false, false, null, null, notify = true)
                },
                modifier = Modifier.weight(1f),
                enabled = ok != null
            )
        }
    }

    QSectionLabel("响应解析")
    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
        val respParsed = remember(respInput) { HexCodec.parse(respInput) }
        val respBytes: ByteArray = (respParsed as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
        val respEmpty = respInput.isBlank() || (respParsed is HexParseResult.Ok && respParsed.empty)
        val parsed: ModbusParseResult? = if (!respEmpty && respBytes.isNotEmpty()) {
            remember(respBytes) { ModbusRtuMaster.parseResponse(respBytes) }
        } else null

        val title: String = when {
            respParsed is HexParseResult.Error -> "响应帧格式有误"
            respEmpty -> "等待响应帧"
            parsed is ModbusParseResult.Ok -> {
                val f = parsed.function.toString().padStart(2, '0')
                if (parsed.registers.isNotEmpty()) "从站 " + parsed.slave + " · 功能 " + f + " · " + parsed.registers.size + " 个寄存器"
                else "写入成功 · 从站 " + parsed.slave + " · 功能 " + f + " · " + (if (parsed.function == 16) "多寄存器" else "单寄存器")
            }
            parsed is ModbusParseResult.ExceptionResponse -> "异常响应 · 从站 " + parsed.slave + " · 功能 " + parsed.function.toString().padStart(2, '0')
            parsed is ModbusParseResult.Error -> "响应解析失败"
            else -> "等待响应帧"
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(32.dp).height(32.dp).clip(RoundedCornerShape(9.dp)).background(p.tealSoft),
                contentAlignment = Alignment.Center
            ) {
                QIcon("activity", 18.dp, p.teal)
            }
            QText(title, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.weight(1f).padding(start = 10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QText("响应帧（HEX）", size = 11.5.sp, color = p.faint, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
            QInlineButton(
                text = "从剪贴板粘贴",
                onClick = {
                    val clip = readClipboard(ctx)
                    if (clip == null) controller.toast("剪贴板为空")
                    else respInput = clip.trim()
                },
                size = 12.sp
            )
        }
        QField(
            value = respInput,
            onValueChange = { respInput = it },
            placeholder = "如 01 03 04 00 F5 00 64 EA 5D",
            mono = true,
            singleLine = false,
            minHeight = 62.dp,
            textMinHeight = 38.dp,
            textSize = 13.sp
        )

        when {
            respEmpty -> {
                QText(
                    "粘贴设备返回的响应帧后自动解析；也可以在发送请求后，从终端复制响应帧到这里。",
                    size = 11.5.sp,
                    color = p.faint,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 9.dp)
                )
            }
            respParsed is HexParseResult.Error -> {
                QNotice("HEX 格式有误：" + respParsed.message, kind = QNoticeKind.RED, modifier = Modifier.padding(top = 9.dp))
            }
            parsed is ModbusParseResult.Error -> {
                QNotice(parsed.message, kind = QNoticeKind.RED, modifier = Modifier.padding(top = 9.dp))
            }
            parsed is ModbusParseResult.ExceptionResponse -> {
                val code = parsed.code.toString().padStart(2, '0')
                val fnNorm = parsed.function.toString(16).uppercase().padStart(2, '0')
                val fnRaw = (parsed.function or 0x80).toString(16).uppercase().padStart(2, '0')
                QNotice(
                    "Modbus 异常码 " + code + " · " + parsed.message + " · 功能码 0x" + fnRaw + " = 0x" + fnNorm + " | 0x80",
                    kind = QNoticeKind.RED,
                    modifier = Modifier.padding(top = 9.dp)
                )
            }
            parsed is ModbusParseResult.Ok -> {
                val rows = ArrayList<Triple<String, String, String>>()
                if (parsed.registers.isNotEmpty()) {
                    val base = ModbusRtuMaster.registerDisplayBase(parsed.function, startInt)
                    parsed.registers.forEachIndexed { index, v ->
                        rows += Triple((base + index).toString(), "0x" + hex4(startInt + index) + " · 0x" + hex4(v), v.toString())
                    }
                } else if (parsed.function == 6) {
                    val base = ModbusRtuMaster.registerDisplayBase(6, startInt)
                    rows += Triple(base.toString(), "0x" + hex4(startInt) + " · 0x" + hex4(valueInt), valueInt.toString())
                } else if (parsed.function == 16) {
                    val valsParsed = HexCodec.parse(valsText)
                    val payload = (valsParsed as? HexParseResult.Ok)?.bytes ?: ByteArray(0)
                    val base = ModbusRtuMaster.registerDisplayBase(16, startInt)
                    var i = 0
                    while (i + 1 < payload.size) {
                        val v = ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
                        rows += Triple((base + i / 2).toString(), "0x" + hex4(startInt + i / 2) + " · 0x" + hex4(v), v.toString())
                        i += 2
                    }
                }
                if (rows.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        rows.forEachIndexed { index, (ra, rh, rv) ->
                            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                QText(ra, size = 12.5.sp, color = p.sub, weight = FontWeight.SemiBold, mono = true, modifier = Modifier.width(58.dp))
                                QText(rh, size = 12.sp, color = p.sub, mono = true, modifier = Modifier.weight(1f).padding(start = 8.dp, end = 8.dp))
                                QText(rv, size = 12.5.sp, color = p.text, weight = FontWeight.Bold, mono = true, maxLines = 1)
                            }
                        }
                    }
                }
                val frameData = if (parsed.raw.size > 2) parsed.raw.copyOfRange(0, parsed.raw.size - 2) else parsed.raw
                val frameCrc = if (parsed.raw.size > 2) parsed.raw.copyOfRange(parsed.raw.size - 2, parsed.raw.size) else ByteArray(0)
                Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    QBytesBar(data = frameData, crc = frameCrc)
                }
                val echoed = parsed.function == 6 && reqOk != null && reqOk.bytes.contentEquals(parsed.raw)
                val note = if (echoed) "设备回显与请求一致 · 共 " + parsed.raw.size + " 字节" else "共 " + parsed.raw.size + " 字节"
                QText(note, size = 11.5.sp, color = p.faint, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }

    QSectionLabel("异常码")
    QCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            EXCEPTION_LEGEND.forEach { (code, text) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.width(34.dp).height(20.dp).clip(RoundedCornerShape(6.dp)).background(p.dangerSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        QText(code, size = 11.sp, color = p.danger, weight = FontWeight.Bold, mono = true)
                    }
                    QText(text, size = 12.sp, color = p.sub, lineHeight = 18.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                }
            }
        }
        QText(
            "示例：01 86 02 C3 A1 → 非法数据地址",
            size = 11.5.sp,
            color = p.faint,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
