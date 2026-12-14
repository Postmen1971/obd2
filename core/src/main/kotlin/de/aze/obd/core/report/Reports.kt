package de.aze.obd.core.report

import de.aze.obd.core.diag.DtcScan
import de.aze.obd.core.elm.AdapterInfo
import de.aze.obd.core.knowledge.DtcKnowledge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosisReport {

    fun text(
        scan: DtcScan,
        adapter: AdapterInfo?,
        liveValues: Map<String, String>,
        simulated: Boolean,
        appVersion: String,
    ): String = buildString {
        val date = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY).format(Date(scan.timeMs))
        appendLine("AZE OBD – Diagnosebericht")
        appendLine("Erstellt: $date   App-Version: $appVersion")
        if (simulated) appendLine("*** DEMO – keine echten Fahrzeugdaten ***")
        appendLine()
        adapter?.let {
            appendLine("Adapter: ${it.identification}")
            appendLine("Protokoll: ${it.protocol}")
            it.batteryVoltage?.let { v -> appendLine("Spannung am Adapter: $v") }
            appendLine()
        }
        scan.readiness?.let { r ->
            appendLine("Motorkontrollleuchte: ${if (r.milOn) "AN" else "aus"}   Gespeicherte Fehler laut Steuergerät: ${r.storedDtcCount}")
            appendLine("Bereitschaftstests:")
            r.monitors.forEach { appendLine("  - ${it.name}: ${it.state.label}") }
            appendLine()
        }
        appendLine("Fehlercodes (${scan.dtcs.size}):")
        if (scan.dtcs.isEmpty()) appendLine("  keine")
        scan.dtcs.forEach { dtc ->
            val info = DtcKnowledge.explain(dtc.code)
            appendLine("  ${dtc.code} [${dtc.kind.label}] ${info.title} (${info.system})")
        }
        if (scan.unanswered.isNotEmpty()) {
            appendLine("Nicht beantwortet: ${scan.unanswered.joinToString { it.label }}")
        }
        if (liveValues.isNotEmpty()) {
            appendLine()
            appendLine("Messwerte zum Zeitpunkt des Berichts:")
            liveValues.forEach { (k, v) -> appendLine("  $k: $v") }
        }
        appendLine()
        appendLine("Hinweis: Ursachen sind Möglichkeiten, keine gesicherte Diagnose.")
    }
}

/** Aufzeichnung einer Messfahrt als CSV (Semikolon, deutsches Dezimalkomma – öffnet direkt in Excel). */
class MeasurementRecorder {
    private val rows = mutableListOf<Pair<Long, Map<String, Double>>>()
    private val keys = linkedSetOf<String>()
    val startMs: Long = System.currentTimeMillis()

    @Synchronized
    fun add(timeMs: Long, values: Map<String, Double>) {
        keys += values.keys
        rows += timeMs to values
    }

    @Synchronized
    fun size(): Int = rows.size

    @Synchronized
    fun toCsv(labels: (String) -> String = { it }): String = buildString {
        append("Zeit_s")
        keys.forEach { append(';').append(labels(it)) }
        append('\n')
        for ((t, values) in rows) {
            append(formatNumber((t - startMs) / 1000.0, 2))
            keys.forEach { k ->
                append(';')
                values[k]?.let { append(formatNumber(it, 3)) }
            }
            append('\n')
        }
    }

    private fun formatNumber(v: Double, decimals: Int): String =
        String.format(Locale.GERMANY, "%.${decimals}f", v)
}
