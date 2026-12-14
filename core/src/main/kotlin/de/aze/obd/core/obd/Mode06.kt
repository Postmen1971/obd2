package de.aze.obd.core.obd

import de.aze.obd.core.elm.ObdResponse
import de.aze.obd.core.elm.ResponseStatus

/** Zündaussetzer-Zähler eines Zylinders aus Modus 06 (nur CAN). */
data class MisfireCount(val cylinder: Int, val currentCycle: Int?, val average10Cycles: Int?)

/**
 * Modus 06 (On-Board-Monitoring-Testergebnisse) nach SAE J1979 für CAN.
 * Zündaussetzer: MID 0xA2 = Zylinder 1 … 0xAD = Zylinder 12,
 * TID 0x0B = gemittelte Aussetzer der letzten 10 Fahrzyklen,
 * TID 0x0C = Aussetzer im aktuellen/letzten Fahrzyklus.
 */
object Mode06 {
    const val MISFIRE_SUPPORT_MID = 0xA0

    fun misfireCommand(cylinder: Int): String = "06%02X".format(0xA1 + cylinder)

    /** Welche Zylinder-MIDs meldet das Fahrzeug? (Bitmaske ab MID 0xA1) */
    fun supportedCylinders(response: ObdResponse): List<Int> {
        if (response.status != ResponseStatus.OK) return emptyList()
        val frame = response.frames.firstOrNull { it.size >= 6 && it[0] == 0x46 && it[1] == MISFIRE_SUPPORT_MID }
            ?: return emptyList()
        val cylinders = mutableListOf<Int>()
        for (i in 0 until 32) {
            val byte = frame[2 + i / 8]
            if ((byte and (0x80 shr (i % 8))) != 0) {
                val mid = MISFIRE_SUPPORT_MID + i + 1
                if (mid in 0xA2..0xAD) cylinders += mid - 0xA1
            }
        }
        return cylinders
    }

    fun parseMisfire(cylinder: Int, response: ObdResponse): MisfireCount? {
        if (response.status != ResponseStatus.OK) return null
        val mid = 0xA1 + cylinder
        var current: Int? = null
        var average: Int? = null
        for (frame in response.frames) {
            if (frame.isEmpty() || frame[0] != 0x46) continue
            var i = 1
            while (i + 9 <= frame.size) {
                val recMid = frame[i]
                val tid = frame[i + 1]
                val value = frame[i + 3] * 256 + frame[i + 4]
                if (recMid == mid) {
                    when (tid) {
                        0x0B -> average = value
                        0x0C -> current = value
                    }
                }
                i += 9
            }
        }
        if (current == null && average == null) return null
        return MisfireCount(cylinder, current, average)
    }
}
