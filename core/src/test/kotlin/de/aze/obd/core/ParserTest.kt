package de.aze.obd.core

import de.aze.obd.core.elm.HexFrames
import de.aze.obd.core.elm.ObdResponse
import de.aze.obd.core.elm.ResponseStatus
import de.aze.obd.core.obd.DtcKind
import de.aze.obd.core.obd.DtcParser
import de.aze.obd.core.obd.MonitorState
import de.aze.obd.core.obd.Mode06
import de.aze.obd.core.obd.Pids
import de.aze.obd.core.obd.Readiness
import de.aze.obd.core.update.AppVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {

    private fun ok(cmd: String, raw: String) = ObdResponse(cmd, raw, ResponseStatus.OK)

    @Test
    fun rpmAndSpeedAreDecoded() {
        assertEquals(1726.0, Pids.decode(Pids.byKey("rpm")!!, ok("010C", "41 0C 1A F8"))!!, 0.01)
        assertEquals(87.0, Pids.decode(Pids.byKey("speed")!!, ok("010D", "41 0D 57"))!!, 0.01)
        assertEquals(50.0, Pids.decode(Pids.byKey("coolant")!!, ok("0105", "41 05 5A"))!!, 0.01)
        assertEquals(14.05, Pids.decode(Pids.byKey("voltage")!!, ok("0142", "41 42 36 E2"))!!, 0.001)
        assertEquals(0.0, Pids.decode(Pids.byKey("stft1")!!, ok("0106", "41 06 80"))!!, 0.01)
    }

    @Test
    fun wrongPidIsIgnored() {
        assertNull(Pids.decode(Pids.byKey("rpm")!!, ok("010C", "41 0D 57")))
        assertNull(Pids.decode(Pids.byKey("rpm")!!, ObdResponse("010C", "NO DATA", ResponseStatus.NO_DATA)))
    }

    @Test
    fun supportedBitmask() {
        val set = Pids.decodeSupported(0x00, ok("0100", "41 00 BE 1F A8 13"))
        assertTrue(0x01 in set)
        assertTrue(0x0C in set)
        assertTrue(0x0D in set)
        assertTrue(0x20 in set)
        assertFalse(0x02 in set)
    }

    @Test
    fun dtcDecodingFollowsJ2012() {
        assertEquals("P0171", DtcParser.decode(0x01, 0x71))
        assertEquals("C0035", DtcParser.decode(0x40, 0x35))
        assertEquals("B1A23", DtcParser.decode(0x9A, 0x23))
        assertEquals("U0100", DtcParser.decode(0xC1, 0x00))
        assertEquals("P0A80", DtcParser.decode(0x0A, 0x80))
    }

    @Test
    fun canSingleFrameDtcs() {
        val dtcs = DtcParser.parse(ok("03", "43 02 01 71 01 36"), DtcKind.STORED, isCan = true)
        assertEquals(listOf("P0171", "P0136"), dtcs.map { it.code })
    }

    @Test
    fun canMultiFrameDtcs() {
        val raw = "00A\r0: 43 04 01 71 01 36\r1: 03 03 0A 80 00 00 00\r\r"
        val dtcs = DtcParser.parse(ok("03", raw), DtcKind.STORED, isCan = true)
        assertEquals(listOf("P0171", "P0136", "P0303", "P0A80"), dtcs.map { it.code })
    }

    @Test
    fun nonCanDtcsWithPadding() {
        val dtcs = DtcParser.parse(ok("03", "43 01 71 00 00 00 00"), DtcKind.STORED, isCan = false)
        assertEquals(listOf("P0171"), dtcs.map { it.code })
    }

    @Test
    fun multipleEcusAnsweringSeparately() {
        val frames = HexFrames.parse("43 01 01 71\r43 01 0A 80\r")
        assertEquals(2, frames.size)
    }

    @Test
    fun readinessIsParsed() {
        val r = Readiness.parse(ok("0101", "41 01 82 07 65 04"))!!
        assertTrue(r.milOn)
        assertEquals(2, r.storedDtcCount)
        assertFalse(r.compressionIgnition)
        assertEquals(MonitorState.INCOMPLETE, r.monitors.first { it.name.startsWith("Tankentl") }.state)
        assertEquals(MonitorState.COMPLETE, r.monitors.first { it.name == "Katalysator" }.state)
    }

    @Test
    fun mode06Misfire() {
        val raw = "013\r0: 46 A4 0B 24 00 0B\r1: 00 00 FF FF A4 0C 24\r2: 00 12 00 00 FF FF 00\r"
        val m = Mode06.parseMisfire(3, ok("06A4", raw))!!
        assertEquals(18, m.currentCycle)
        assertEquals(11, m.average10Cycles)
        assertEquals(listOf(1, 2, 3, 4), Mode06.supportedCylinders(ok("06A0", "46 A0 78 00 00 00")))
    }

    @Test
    fun versionComparison() {
        assertTrue(AppVersion.isNewer("v1.0.1", "1.0.0"))
        assertTrue(AppVersion.isNewer("1.10.0", "1.9.9"))
        assertFalse(AppVersion.isNewer("v1.0.0", "1.0.0"))
        assertFalse(AppVersion.isNewer("kaputt", "1.0.0"))
    }
}
