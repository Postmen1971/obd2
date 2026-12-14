package de.aze.obd.core.obd

import de.aze.obd.core.elm.ObdResponse

enum class MonitorState(val label: String) {
    COMPLETE("Abgeschlossen"),
    INCOMPLETE("Nicht abgeschlossen"),
}

data class Monitor(val name: String, val state: MonitorState)

/** Status aus Modus 01 PID 0x01: Motorkontrollleuchte, Fehleranzahl, Bereitschaftstests. */
data class Readiness(
    val milOn: Boolean,
    val storedDtcCount: Int,
    val compressionIgnition: Boolean,
    val monitors: List<Monitor>,
) {
    val incompleteCount: Int get() = monitors.count { it.state == MonitorState.INCOMPLETE }

    companion object {
        private val sparkNames = listOf(
            "Katalysator", "Beheizter Katalysator", "Tankentlüftung (EVAP)", "Sekundärluft",
            "Klimaanlage", "Lambdasonden", "Lambdasonden-Heizung", "Abgasrückführung (AGR/VVT)",
        )
        private val compressionNames = listOf(
            "NMHC-Katalysator", "NOx/SCR-Nachbehandlung", null, "Ladedruck",
            null, "Abgassensor", "Partikelfilter", "AGR/VVT",
        )
        private val continuousNames = listOf("Zündaussetzer", "Kraftstoffsystem", "Bauteile")

        fun parse(response: ObdResponse): Readiness? {
            val frame = response.frames.firstOrNull { it.size >= 6 && it[0] == 0x41 && it[1] == 0x01 } ?: return null
            val a = frame[2]
            val b = frame[3]
            val c = frame[4]
            val d = frame[5]
            val compression = (b and 0x08) != 0
            val monitors = mutableListOf<Monitor>()
            for (i in 0 until 3) {
                if ((b and (1 shl i)) != 0) {
                    val incomplete = (b and (1 shl (i + 4))) != 0
                    monitors += Monitor(continuousNames[i], if (incomplete) MonitorState.INCOMPLETE else MonitorState.COMPLETE)
                }
            }
            val names = if (compression) compressionNames else sparkNames
            for (i in 0 until 8) {
                val name = names[i] ?: continue
                if ((c and (1 shl i)) != 0) {
                    val incomplete = (d and (1 shl i)) != 0
                    monitors += Monitor(name, if (incomplete) MonitorState.INCOMPLETE else MonitorState.COMPLETE)
                }
            }
            return Readiness(
                milOn = (a and 0x80) != 0,
                storedDtcCount = a and 0x7F,
                compressionIgnition = compression,
                monitors = monitors,
            )
        }
    }
}
