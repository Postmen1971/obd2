package de.aze.obd.core.analysis

import de.aze.obd.core.obd.MisfireCount
import kotlin.math.abs

/** Ein Messzeitpunkt mit allen in diesem Durchlauf gelesenen Werten (Schlüssel wie in [de.aze.obd.core.obd.Pids]). */
data class Sample(val timeMs: Long, val values: Map<String, Double>)

enum class FindingStatus(val label: String) {
    NOTICEABLE("Auffällig – Prüfung empfohlen"),
    OK("Unauffällig (geprüft)"),
    NOT_EVALUABLE("Nicht bewertbar"),
}

data class Finding(
    val ruleId: String,
    val title: String,
    val status: FindingStatus,
    val summary: String,
    val possibleCauses: List<String> = emptyList(),
    val nextChecks: List<String> = emptyList(),
    /** Woher kommt die Bewertungsgrenze? */
    val basis: String,
)

/**
 * Diagnose über Live-Werte.
 *
 * Grundsätze aus dem Pflichtenheft:
 * - Ergebnis ist immer ein Verdacht („Auffällig – Prüfung empfohlen“), keine Diagnose.
 * - Bewertet wird nur, wenn die Messbedingungen erfüllt sind – sonst „Nicht bewertbar“ mit Grund.
 * - Grenzen sind allgemeine Richtwerte und als solche gekennzeichnet; es werden keine
 *   fahrzeugspezifischen Sollwerte erfunden.
 */
class LiveAnalyzer(private val windowMs: Long = 20 * 60 * 1000L) {

    private val samples = ArrayDeque<Sample>()

    @Synchronized
    fun add(sample: Sample) {
        samples.addLast(sample)
        while (samples.isNotEmpty() && sample.timeMs - samples.first().timeMs > windowMs) samples.removeFirst()
    }

    @Synchronized
    fun reset() = samples.clear()

    @Synchronized
    fun evaluate(): List<Finding> {
        val list = samples.toList()
        return listOf(fuelTrim(list), warmUp(list), chargingVoltage(list))
    }

    // ---------------------------------------------------------------- Kraftstoffkorrektur

    private fun fuelTrim(list: List<Sample>): Finding {
        val title = "Gemisch (Kraftstoffkorrektur Bank 1)"
        val basis = "Allgemeiner Richtwert: Summe aus Kurz- und Langzeitkorrektur dauerhaft über ±15 %. " +
            "Steuergeräte setzen meist erst bei etwa ±25 % einen Fehler."
        if (list.none { it.values.containsKey("stft1") || it.values.containsKey("ltft1") }) {
            return Finding("fuel_trim", title, FindingStatus.NOT_EVALUABLE, "Fahrzeug liefert keine Kraftstoffkorrektur.", basis = basis)
        }
        val now = list.last().timeMs
        val qualifying = list.filter {
            now - it.timeMs <= 60_000 &&
                (it.values["coolant"] ?: -99.0) >= 80.0 &&
                (it.values["rpm"] ?: 0.0) > 400.0 &&
                it.values.containsKey("stft1") && it.values.containsKey("ltft1")
        }
        val span = if (qualifying.size >= 2) qualifying.last().timeMs - qualifying.first().timeMs else 0L
        if (qualifying.size < 10 || span < 40_000) {
            return Finding(
                "fuel_trim", title, FindingStatus.NOT_EVALUABLE,
                "Motor muss warm sein (≥ 80 °C) und mindestens 40 Sekunden laufen.",
                basis = basis,
            )
        }
        val avg = qualifying.map { it.values.getValue("stft1") + it.values.getValue("ltft1") }.average()
        val text = "Gesamtkorrektur im Mittel %+.1f %%".format(avg)
        return when {
            avg > 15.0 -> Finding(
                "fuel_trim", title, FindingStatus.NOTICEABLE,
                "$text: Das Steuergerät gibt dauerhaft deutlich mehr Kraftstoff zu – das Gemisch wäre ohne Korrektur zu mager.",
                possibleCauses = listOf("Falschluft (Unterdruckschlauch, Ansaugtrakt)", "Verschmutzter Luftmassenmesser", "Zu geringer Kraftstoffdruck", "Undichtigkeit im Abgas vor der Lambdasonde"),
                nextChecks = listOf("Korrektur im Leerlauf und bei 2500 U/min vergleichen: nur im Leerlauf hoch → eher Falschluft", "Ansaugtrakt auf Zischgeräusche/Risse prüfen"),
                basis = basis,
            )
            avg < -15.0 -> Finding(
                "fuel_trim", title, FindingStatus.NOTICEABLE,
                "$text: Das Steuergerät nimmt dauerhaft deutlich Kraftstoff weg – das Gemisch wäre ohne Korrektur zu fett.",
                possibleCauses = listOf("Undichte Einspritzdüse", "Zu hoher Kraftstoffdruck", "Luftmassenmesser misst zu wenig", "Verstopfter Luftfilter"),
                nextChecks = listOf("Luftfilter prüfen", "Verlauf bei verschiedenen Drehzahlen beobachten"),
                basis = basis,
            )
            else -> Finding("fuel_trim", title, FindingStatus.OK, "$text – im üblichen Bereich.", basis = basis)
        }
    }

    // ---------------------------------------------------------------- Warmlauf / Thermostat

    private fun warmUp(list: List<Sample>): Finding {
        val title = "Warmlauf (Thermostat)"
        val basis = "Allgemeiner Richtwert: Nach 15 Minuten Fahrt sollte die Kühlmitteltemperatur über 70 °C liegen. " +
            "Bei Hybriden und sehr kaltem Wetter kann es länger dauern."
        if (list.none { it.values.containsKey("coolant") }) {
            return Finding("warm_up", title, FindingStatus.NOT_EVALUABLE, "Fahrzeug liefert keine Kühlmitteltemperatur.", basis = basis)
        }
        var drivingMs = 0L
        for (i in 1 until list.size) {
            if ((list[i].values["speed"] ?: 0.0) > 20.0) drivingMs += list[i].timeMs - list[i - 1].timeMs
        }
        val coolant = list.last().values["coolant"]
        if (drivingMs < 15 * 60 * 1000L || coolant == null) {
            val minutes = drivingMs / 60_000
            return Finding(
                "warm_up", title, FindingStatus.NOT_EVALUABLE,
                "Braucht 15 Minuten Fahrt über 20 km/h (bisher $minutes min).",
                basis = basis,
            )
        }
        val ambient = list.last().values["ambient"]
        return if (coolant < 70.0) {
            Finding(
                "warm_up", title, FindingStatus.NOTICEABLE,
                "Nach ${drivingMs / 60_000} Minuten Fahrt nur %.0f °C Kühlmitteltemperatur.".format(coolant) +
                    (ambient?.let { " Außentemperatur %.0f °C.".format(it) } ?: ""),
                possibleCauses = listOf("Thermostat klemmt offen", "Kühlmitteltemperatursensor misst falsch", "Niedriger Kühlmittelstand"),
                nextChecks = listOf("Kühlmittelstand bei kaltem Motor prüfen", "Funktioniert die Heizung richtig?"),
                basis = basis,
            )
        } else {
            Finding("warm_up", title, FindingStatus.OK, "Betriebstemperatur erreicht (%.0f °C).".format(coolant), basis = basis)
        }
    }

    // ---------------------------------------------------------------- Bordspannung

    private fun chargingVoltage(list: List<Sample>): Finding {
        val title = "Bordspannung beim Laden"
        val basis = "Allgemeiner Richtwert für 12-V-Bordnetze bei laufendem Motor bzw. Hybrid im READY-Modus: 13,0–15,0 V."
        if (list.none { it.values.containsKey("voltage") }) {
            return Finding("charging", title, FindingStatus.NOT_EVALUABLE, "Fahrzeug liefert keine Steuergerätespannung (PID 0x42).", basis = basis)
        }
        val now = list.last().timeMs
        val running = list.filter {
            now - it.timeMs <= 30_000 && (it.values["rpm"] ?: 0.0) > 400.0 && it.values.containsKey("voltage")
        }
        if (running.size < 5) {
            return Finding("charging", title, FindingStatus.NOT_EVALUABLE, "Motor muss mindestens 30 Sekunden laufen.", basis = basis)
        }
        val avg = running.map { it.values.getValue("voltage") }.average()
        val text = "Mittel %.2f V".format(avg)
        return when {
            avg < 13.0 -> Finding(
                "charging", title, FindingStatus.NOTICEABLE, "$text – die Bordnetzbatterie wird vermutlich zu wenig geladen.",
                possibleCauses = listOf("Lichtmaschine bzw. DC/DC-Wandler (Hybrid)", "Schlechte Masse- oder Plusverbindung", "Sehr hoher Stromverbrauch"),
                nextChecks = listOf("Batteriepole und Masseband prüfen", "Spannung direkt an der Batterie messen"),
                basis = basis,
            )
            avg > 15.0 -> Finding(
                "charging", title, FindingStatus.NOTICEABLE, "$text – Spannung höher als üblich.",
                possibleCauses = listOf("Laderegler", "Ladegerät/Starthilfe angeschlossen"),
                nextChecks = listOf("Spannung direkt an der Batterie messen"),
                basis = basis,
            )
            else -> Finding("charging", title, FindingStatus.OK, "$text – im üblichen Bereich.", basis = basis)
        }
    }

    companion object {

        /** Zündaussetzer-Auswertung aus Modus-06-Zählern. */
        fun evaluateMisfire(counts: List<MisfireCount>): Finding {
            val title = "Zündaussetzer je Zylinder (Modus 06)"
            val basis = "Zähler des Motorsteuergeräts. Auffällig, wenn ein Zylinder mindestens 5 Aussetzer hat " +
                "und mehr als doppelt so viele wie der Durchschnitt der übrigen."
            val usable = counts.filter { (it.currentCycle ?: it.average10Cycles) != null }
            if (usable.size < 2) {
                return Finding("misfire", title, FindingStatus.NOT_EVALUABLE, "Fahrzeug liefert keine Zündaussetzer-Zähler über Modus 06.", basis = basis)
            }
            val value = { m: MisfireCount -> (m.currentCycle ?: m.average10Cycles ?: 0) }
            val suspicious = usable.filter { m ->
                val others = usable.filter { it.cylinder != m.cylinder }.map(value)
                val avg = if (others.isEmpty()) 0.0 else others.average()
                value(m) >= 5 && value(m) > 2 * avg
            }
            val overview = usable.joinToString(", ") { "Zyl. ${it.cylinder}: ${value(it)}" }
            return if (suspicious.isNotEmpty()) {
                val cyl = suspicious.joinToString(" und ") { it.cylinder.toString() }
                Finding(
                    "misfire", title, FindingStatus.NOTICEABLE,
                    "Zylinder $cyl fällt auf ($overview).",
                    possibleCauses = listOf("Zündkerze", "Zündspule", "Einspritzdüse", "Kompressionsverlust"),
                    nextChecks = listOf("Zündspule mit einem Nachbarzylinder tauschen und erneut prüfen – wandert der Fehler mit, ist es die Spule"),
                    basis = basis,
                )
            } else {
                Finding("misfire", title, FindingStatus.OK, "Keine auffällige Häufung ($overview).", basis = basis)
            }
        }

        /** Hybridbatterie: Spreizung der Blockspannungen. */
        fun evaluateHybridBlocks(blockVoltages: List<Double>): Finding {
            val title = "Hybridbatterie – Blockspannungen"
            val basis = "Erfahrungswert aus der Hybrid-Praxis: Spreizung über 0,3 V zwischen stärkstem und schwächstem Block " +
                "deutet auf einen schwachen Block hin. Nicht vom Hersteller bestätigt."
            if (blockVoltages.size < 2) {
                return Finding("hv_blocks", title, FindingStatus.NOT_EVALUABLE, "Keine Blockspannungen verfügbar.", basis = basis)
            }
            val max = blockVoltages.max()
            val min = blockVoltages.min()
            val spread = max - min
            val weakest = blockVoltages.indexOf(min) + 1
            val text = "Spreizung %.2f V (%.2f–%.2f V)".format(spread, min, max)
            return if (abs(spread) > 0.3) {
                Finding(
                    "hv_blocks", title, FindingStatus.NOTICEABLE,
                    "$text. Schwächster Block: Nr. $weakest.",
                    possibleCauses = listOf("Gealterter Batterieblock", "Ungleiche Kühlung (Lüfter/Ansaugung zugesetzt)"),
                    nextChecks = listOf("Lüfteransaugung der Hybridbatterie reinigen lassen", "Messung unter Last und nach einer Fahrt wiederholen", "Hybrid-Fachwerkstatt"),
                    basis = basis,
                )
            } else {
                Finding("hv_blocks", title, FindingStatus.OK, "$text – Blöcke gleichmäßig.", basis = basis)
            }
        }
    }
}
