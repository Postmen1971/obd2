package de.aze.obd.core

import de.aze.obd.core.analysis.FindingStatus
import de.aze.obd.core.analysis.LiveAnalyzer
import de.aze.obd.core.analysis.Sample
import de.aze.obd.core.diag.ClearDtcFlow
import de.aze.obd.core.diag.DiagnosticService
import de.aze.obd.core.elm.Elm327Session
import de.aze.obd.core.obd.Pids
import de.aze.obd.core.sim.SimulatedElm327
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kompletter Ablauf gegen den Demo-Adapter – genau der Code, der später im Auto läuft. */
class DemoFlowTest {

    private var now = 1_000_000L
    private val sim = SimulatedElm327(clock = { now })
    private val session = Elm327Session(sim)
    private val service = DiagnosticService(session)

    @Test
    fun connectsAndReadsSupportedPids() {
        val info = session.initialize()
        assertTrue(info.isCan)
        val supported = service.readSupportedPids()
        assertTrue(0x0C in supported)
        assertTrue(0x42 in supported)
        assertTrue(0x5B in supported)
    }

    @Test
    fun readsDtcsAndReadiness() {
        session.initialize()
        val scan = service.readDtcs()
        val codes = scan.dtcs.map { it.code }
        assertTrue("P0171" in codes)
        assertTrue("P0136" in codes)
        assertTrue("P0303" in codes)
        assertTrue(scan.readiness!!.milOn)
    }

    @Test
    fun clearRequiresEngineOffAndShowsReturningFault() {
        session.initialize()
        now += 60_000
        val before = service.readDtcs()
        val flow = ClearDtcFlow(service)

        assertFalse("Motor läuft → Löschen nicht erlaubt", flow.checkPreconditions().ok)

        sim.ignitionOnly = true
        assertTrue(flow.checkPreconditions().ok)

        val result = flow.execute(before, reportSaved = true, userConfirmed = true, settleMs = 0)
        assertTrue(result.adapterAccepted)
        // Direkt nach dem Löschen: alles weg
        assertTrue(result.after.isEmpty())

        now += 5_000
        val later = service.readDtcs()
        assertEquals(listOf("P0136"), later.dtcs.map { it.code })
        assertTrue("Bereitschaftstests nach dem Löschen unvollständig", later.readiness!!.incompleteCount >= 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun clearWithoutReportIsRejected() {
        session.initialize()
        sim.ignitionOnly = true
        ClearDtcFlow(service).execute(service.readDtcs(), reportSaved = false, userConfirmed = true, settleMs = 0)
    }

    @Test
    fun liveAnalysisFindsLeanMixtureAfterWarmUp() {
        session.initialize()
        val analyzer = LiveAnalyzer()
        val keys = listOf("rpm", "speed", "coolant", "stft1", "ltft1", "voltage")
        repeat(600) {
            now += 500
            val values = keys.associateWith { service.readPid(Pids.byKey(it)!!)!! }
            analyzer.add(Sample(now, values))
        }
        val findings = analyzer.evaluate().associateBy { it.ruleId }
        assertEquals(FindingStatus.NOTICEABLE, findings.getValue("fuel_trim").status)
        assertEquals(FindingStatus.OK, findings.getValue("charging").status)
        assertEquals(FindingStatus.NOT_EVALUABLE, findings.getValue("warm_up").status)
    }

    @Test
    fun misfireAndHybridBlocks() {
        session.initialize()
        val misfire = LiveAnalyzer.evaluateMisfire(service.readMisfireCounts())
        assertEquals(FindingStatus.NOTICEABLE, misfire.status)
        assertTrue(misfire.summary.contains("Zylinder 3"))

        val blocks = LiveAnalyzer.evaluateHybridBlocks(sim.hybridBlockVoltages())
        assertEquals(FindingStatus.NOTICEABLE, blocks.status)
        assertTrue(blocks.summary.contains("Nr. 9"))
    }
}
