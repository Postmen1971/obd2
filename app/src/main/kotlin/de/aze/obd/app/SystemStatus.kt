package de.aze.obd.app

import de.aze.obd.core.analysis.Finding
import de.aze.obd.core.analysis.FindingStatus
import de.aze.obd.core.diag.DtcScan
import de.aze.obd.core.obd.Dtc
import de.aze.obd.core.obd.DtcKind

enum class Health(val label: String) {
    FAULT("Fehler"),
    WARNING("Prüfen"),
    OK("In Ordnung"),
    UNKNOWN("Nicht geprüft"),
}

enum class VehicleSystem(val title: String, val findingIds: Set<String>) {
    ENGINE("Motor & Zündung", setOf("misfire")),
    MIXTURE("Gemisch & Luft", setOf("fuel_trim")),
    COOLING("Kühlung", setOf("warm_up")),
    EXHAUST("Abgas & Katalysator", emptySet()),
    ELECTRIC("Elektrik & Netzwerk", setOf("charging")),
    HYBRID("Hybridsystem", setOf("hv_blocks"));

    /** Zuordnung generischer Fehlercodes (SAE J2012) zum System. */
    fun matches(code: String): Boolean {
        if (code.isEmpty()) return false
        if (code[0] == 'U') return this == ELECTRIC
        if (code[0] != 'P' || code.length < 5) return false
        val n = code.substring(1, 3)
        val num = code.substring(1).toIntOrNull(16) ?: -1
        return when (this) {
            ENGINE -> n == "03"
            MIXTURE -> n == "01" && num !in 0x0115..0x0128 || n == "02"
            COOLING -> num in 0x0115..0x0128
            EXHAUST -> n == "04"
            ELECTRIC -> n == "05" && num in 0x0560..0x0569 || n == "06"
            HYBRID -> n == "0A" || n == "0B" || n == "0C"
        }
    }
}

data class SystemHealth(val system: VehicleSystem, val health: Health, val detail: String)

object SystemStatus {

    /**
     * Grün nur, wenn der Bereich tatsächlich geprüft wurde (Pflichtenheft Kap. 5).
     * Fehlercodes zählen als geprüft, sobald der Fehlerspeicher gelesen wurde.
     */
    fun evaluate(scan: DtcScan?, findings: List<Finding>, extra: List<Finding?>, hasHybrid: Boolean): List<SystemHealth> {
        val allFindings = (findings + extra.filterNotNull()).associateBy { it.ruleId }
        return VehicleSystem.entries
            .filter { it != VehicleSystem.HYBRID || hasHybrid }
            .map { sys ->
                val dtcs: List<Dtc> = scan?.dtcs.orEmpty().filter { sys.matches(it.code) }
                val sysFindings = sys.findingIds.mapNotNull { allFindings[it] }
                val noticeable = sysFindings.filter { it.status == FindingStatus.NOTICEABLE }
                val hardFault = dtcs.any { it.kind != DtcKind.PENDING }
                when {
                    hardFault -> SystemHealth(sys, Health.FAULT, dtcs.joinToString(" · ") { it.code })
                    dtcs.isNotEmpty() || noticeable.isNotEmpty() -> SystemHealth(
                        sys, Health.WARNING,
                        (dtcs.map { "${it.code} ausstehend" } + noticeable.map { "Auffälliger Messwert" }).joinToString(" · "),
                    )
                    scan != null -> SystemHealth(sys, Health.OK, "Keine Fehler gespeichert")
                    else -> SystemHealth(sys, Health.UNKNOWN, "Fehlerspeicher noch nicht gelesen")
                }
            }
    }
}
