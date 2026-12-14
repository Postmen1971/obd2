package de.aze.obd.core.obd

import de.aze.obd.core.elm.ObdResponse
import de.aze.obd.core.elm.ResponseStatus

enum class DtcKind(val label: String, val requestMode: String, val responseByte: Int) {
    STORED("Gespeichert", "03", 0x43),
    PENDING("Ausstehend", "07", 0x47),
    PERMANENT("Permanent", "0A", 0x4A),
}

data class Dtc(val code: String, val kind: DtcKind)

object DtcParser {

    /** Zwei Bytes → Fehlercode nach SAE J2012, z. B. 0x01 0x71 → P0171. */
    fun decode(a: Int, b: Int): String {
        val letter = when (a shr 6) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val d1 = (a shr 4) and 0x03
        val d2 = a and 0x0F
        return "%c%d%X%02X".format(letter, d1, d2, b)
    }

    fun parse(response: ObdResponse, kind: DtcKind, isCan: Boolean): List<Dtc> {
        if (response.status != ResponseStatus.OK) return emptyList()
        val codes = linkedSetOf<String>()
        for (frame in response.frames) {
            if (frame.isEmpty() || frame[0] != kind.responseByte) continue
            // Bei CAN folgt auf das Antwortbyte die Anzahl der Fehler.
            val start = if (isCan) 2 else 1
            var i = start
            while (i + 1 < frame.size) {
                val a = frame[i]
                val b = frame[i + 1]
                if (a != 0 || b != 0) codes += decode(a, b)
                i += 2
            }
        }
        return codes.map { Dtc(it, kind) }
    }
}
