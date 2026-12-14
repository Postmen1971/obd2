package de.aze.obd.core

import de.aze.obd.core.elm.Elm327Session
import de.aze.obd.core.guard.GuardDecision
import de.aze.obd.core.guard.ReadOnlyGuard
import de.aze.obd.core.guard.WriteBlockedException
import de.aze.obd.core.sim.SimulatedElm327
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ReadOnlyGuardTest {

    private fun allowed(cmd: String) = ReadOnlyGuard.check(cmd) == GuardDecision.Allowed

    @Test
    fun readCommandsAreAllowed() {
        listOf("010C", "01 0D", "0100", "03", "07", "0A", "0902", "06A2", "0101", "22F190", "1902FF", "1003", "3E00", "2101")
            .forEach { assertTrue("$it sollte erlaubt sein", allowed(it)) }
        listOf("ATZ", "ATE0", "ATSP0", "ATSH7E0", "ATDPN", "ATRV", "atst64")
            .forEach { assertTrue("$it sollte erlaubt sein", allowed(it)) }
    }

    @Test
    fun writeAndControlServicesAreBlocked() {
        listOf(
            "2EF19001", // Codierung schreiben
            "3B0101", // KWP schreiben
            "3101FF00", // Routine
            "2F010103", // Stellglied
            "2701", // Seed/Key
            "1002", // Programmiersitzung
            "3401", "3601", "1101", "0801", "8502", "3D00",
            "99", // unbekannt
        ).forEach { assertTrue("$it muss blockiert sein", ReadOnlyGuard.check(it) is GuardDecision.Blocked) }
    }

    @Test
    fun unknownAdapterCommandsAreBlocked() {
        listOf("ATMA", "ATPP0CSV01", "ATBRD23", "STPX", "ATLP").forEach {
            assertTrue("$it muss blockiert sein", ReadOnlyGuard.check(it) is GuardDecision.Blocked)
        }
    }

    @Test
    fun clearWithoutPermitIsBlocked() {
        assertTrue(ReadOnlyGuard.check("04") is GuardDecision.Blocked)
        assertTrue(ReadOnlyGuard.check("14FFFFFF") is GuardDecision.Blocked)
    }

    @Test
    fun permitIsSingleUse() {
        val permit = ReadOnlyGuard.issueClearPermit()
        assertEquals(GuardDecision.Allowed, ReadOnlyGuard.check("04", permit))
        assertTrue(ReadOnlyGuard.check("04", permit) is GuardDecision.Blocked)
    }

    @Test
    fun sessionBlocksAndLogs() {
        val session = Elm327Session(SimulatedElm327())
        session.initialize()
        try {
            session.send("2EF19001")
            fail("Schreibbefehl hätte blockiert werden müssen")
        } catch (e: WriteBlockedException) {
            assertEquals("2EF19001", e.command)
        }
        val last = session.log.snapshot().last()
        assertTrue(last.blocked)
    }
}
