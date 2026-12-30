package com.qingliu.serial.core.protocol

import com.qingliu.serial.core.model.ChecksumAlgo
import com.qingliu.serial.core.model.ChecksumOrder
import com.qingliu.serial.core.model.FrameEndRule
import com.qingliu.serial.core.model.InputMode
import com.qingliu.serial.core.model.LineEnding
import com.qingliu.serial.core.model.TextEncoding
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProtocolTest {
    @Test
    fun crc16KnownVectors() {
        val readTurbidity = HexCodec.parse("01 04 00 00 00 02") as HexParseResult.Ok
        assertContentEquals(byteArrayOf(0x71, 0xCB.toByte()), Checksums.computeBytes(ChecksumAlgo.CRC16_MODBUS, readTurbidity.bytes, ChecksumOrder.LITTLE))
        val startPump = HexCodec.parse("01 06 00 0A 00 01") as HexParseResult.Ok
        assertContentEquals(byteArrayOf(0x68, 0x08), Checksums.computeBytes(ChecksumAlgo.CRC16_MODBUS, startPump.bytes, ChecksumOrder.LITTLE))
        val stopPump = HexCodec.parse("01 06 00 0A 00 00") as HexParseResult.Ok
        assertContentEquals(byteArrayOf(0xA9.toByte(), 0xC8.toByte()), Checksums.computeBytes(ChecksumAlgo.CRC16_MODBUS, stopPump.bytes, ChecksumOrder.LITTLE))
    }

    @Test
    fun frameBuilderHexAndModbus() {
        val ok = FrameBuilder.build(
            "01 06 00 0A 00 01", "",
            FrameBuildConfig(mode = InputMode.HEX, checksum = ChecksumAlgo.CRC16_MODBUS, order = ChecksumOrder.LITTLE)
        )
        assertIs<FrameBuildResult.Ok>(ok)
        assertEquals("01 06 00 0A 00 01 68 08", HexCodec.format(ok.bytes))
        assertEquals(8, ok.bytes.size)
    }

    @Test
    fun frameBuilderTextAndHeadTail() {
        val ok = FrameBuilder.build(
            "", "PUMP:ON",
            FrameBuildConfig(mode = InputMode.TEXT, encoding = TextEncoding.ASCII, ending = LineEnding.CRLF, checksum = ChecksumAlgo.NONE, headHex = "AA 55", tailHex = "0D 0A")
        )
        assertIs<FrameBuildResult.Ok>(ok)
        val bytes = ok.bytes
        assertEquals(0xAA.toByte(), bytes[0])
        assertEquals(0x55.toByte(), bytes[1])
        assertContentEquals("PUMP:ON\r\n".toByteArray(Charsets.US_ASCII), ok.payload)
        assertEquals(bytes.size - 2, ok.payload.size + 2)
    }

    @Test
    fun hexErrors() {
        assertIs<HexParseResult.Error>(HexCodec.parse("ZZ"))
        assertIs<HexParseResult.Error>(HexCodec.parse("123"))
        val empty = HexCodec.parse("") as HexParseResult.Ok
        assertTrue(empty.empty)
    }

    @Test
    fun modbusRequests() {
        val read = ModbusRtuMaster.buildRequest(4, 1, 0, qty = 2)
        assertIs<ModbusBuildResult.Ok>(read)
        assertEquals("01 04 00 00 00 02 71 CB", HexCodec.format(read.bytes))
        val write = ModbusRtuMaster.buildRequest(16, 1, 0, qty = 2, valuesHex = "00 01 00 02")
        assertIs<ModbusBuildResult.Ok>(write)
        val frame = write.bytes
        assertEquals(0x01, frame[0].toInt())
        assertEquals(0x10, frame[1].toInt())
        assertEquals(4, frame[6].toInt())
        val parsed = ModbusRtuMaster.parseResponse((HexCodec.parse("01 04 04 00 F5 00 64 EA 5D") as HexParseResult.Ok).bytes)
        assertIs<ModbusParseResult.Ok>(parsed)
        assertEquals(listOf(245, 100), parsed.registers)
        val ex = ModbusRtuMaster.parseResponse((HexCodec.parse("01 86 02 C3 A1") as HexParseResult.Ok).bytes)
        assertIs<ModbusParseResult.ExceptionResponse>(ex)
        assertEquals(2, ex.code)
    }

    @Test
    fun frameAssemblerSilenceAndLineEnding() {
        val a = FrameAssembler(FrameEndRule.SILENCE_60MS, silenceMs = 60)
        assertTrue(a.feed("01 04".let { HexCodec.parse(it) as HexParseResult.Ok }.bytes, now = 100).isEmpty())
        assertTrue(a.onTick(130).isEmpty())
        val frames = a.onTick(170)
        assertEquals(1, frames.size)
        assertEquals(2, frames[0].size)

        val b = FrameAssembler(FrameEndRule.LINE_ENDING)
        val first = b.feed("OK\r\nNEXT\r".toByteArray(), now = 0)
        assertEquals(1, first.size)
        assertContentEquals("OK\r\n".toByteArray(), first[0])
        val lineFrames = b.feed("\n".toByteArray(), now = 1)
        assertEquals(1, lineFrames.size)
        assertContentEquals("NEXT\r\n".toByteArray(), lineFrames[0])
    }
}
