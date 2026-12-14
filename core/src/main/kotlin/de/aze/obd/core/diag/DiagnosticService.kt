package de.aze.obd.core.diag

import de.aze.obd.core.elm.Elm327Session
import de.aze.obd.core.elm.ResponseStatus
import de.aze.obd.core.obd.Dtc
import de.aze.obd.core.obd.DtcKind
import de.aze.obd.core.obd.DtcParser
import de.aze.obd.core.obd.MisfireCount
import de.aze.obd.core.obd.Mode06
import de.aze.obd.core.obd.PidDef
import de.aze.obd.core.obd.Pids
import de.aze.obd.core.obd.Readiness

data class DtcScan(
    val timeMs: Long,
    val dtcs: List<Dtc>,
    val readiness: Readiness?,
    /** Modi, die das Fahrzeug nicht beantwortet hat (z. B. Modus 0A bei älteren Fahrzeugen). */
    val unanswered: List<DtcKind>,
)

/** Lesende Diagnosefunktionen auf Basis einer [Elm327Session]. */
class DiagnosticService(val session: Elm327Session) {

    private val isCan: Boolean get() = session.adapterInfo?.isCan ?: true

    /** Vom Fahrzeug gemeldete Modus-01-PIDs (über die Bitmasken 0x00, 0x20, 0x40 …). */
    fun readSupportedPids(): Set<Int> {
        val supported = mutableSetOf<Int>()
        var base = 0x00
        while (base <= 0xA0) {
            val response = session.send("01%02X".format(base))
            if (response.status != ResponseStatus.OK) break
            val set = Pids.decodeSupported(base, response)
            if (set.isEmpty()) break
            supported += set
            if ((base + 0x20) !in set) break
            base += 0x20
        }
        return supported
    }

    fun readPid(def: PidDef): Double? = Pids.decode(def, session.send(def.command))

    fun readDtcs(): DtcScan {
        val all = mutableListOf<Dtc>()
        val unanswered = mutableListOf<DtcKind>()
        for (kind in DtcKind.entries) {
            val response = session.send(kind.requestMode, 5000)
            when (response.status) {
                ResponseStatus.OK -> all += DtcParser.parse(response, kind, isCan)
                ResponseStatus.NO_DATA -> Unit // keine Fehler dieser Art
                ResponseStatus.ERROR -> unanswered += kind
            }
        }
        val readiness = Readiness.parse(session.send("0101"))
        return DtcScan(System.currentTimeMillis(), all, readiness, unanswered)
    }

    /** Zündaussetzer-Zähler aller unterstützten Zylinder (nur CAN-Fahrzeuge). */
    fun readMisfireCounts(): List<MisfireCount> {
        if (!isCan) return emptyList()
        val cylinders = Mode06.supportedCylinders(session.send("06%02X".format(Mode06.MISFIRE_SUPPORT_MID)))
        return cylinders.mapNotNull { cyl -> Mode06.parseMisfire(cyl, session.send(Mode06.misfireCommand(cyl))) }
    }
}
