package de.aze.obd.core.diag

import de.aze.obd.core.elm.ResponseStatus
import de.aze.obd.core.guard.ReadOnlyGuard
import de.aze.obd.core.obd.Dtc
import de.aze.obd.core.obd.Pids

data class ClearPreconditions(
    val rpm: Double?,
    val speed: Double?,
) {
    val engineOff: Boolean get() = (rpm ?: 0.0) < 1.0
    val stopped: Boolean get() = (speed ?: 0.0) < 1.0
    val ok: Boolean get() = engineOff && stopped

    val problems: List<String>
        get() = buildList {
            if (!engineOff) add("Motor läuft (%.0f U/min). Bitte Motor aus, Zündung an – beim Hybrid: nicht im READY-Modus.".format(rpm))
            if (!stopped) add("Fahrzeug fährt (%.0f km/h). Bitte anhalten.".format(speed))
        }
}

data class ClearResult(
    val before: List<Dtc>,
    val after: List<Dtc>,
    val adapterAccepted: Boolean,
    val message: String,
) {
    val cleared: List<Dtc> get() = before.filter { b -> after.none { it.code == b.code } }
    val remaining: List<Dtc> get() = after.filter { a -> before.any { it.code == a.code } }
    val newAfterClear: List<Dtc> get() = after.filter { a -> before.none { it.code == a.code } }
}

/**
 * Abgesicherter Ablauf zum Fehlerlöschen (Pflichtenheft Kap. 1 und 11):
 * 1. Vorbedingungen prüfen (Motor aus, Fahrzeug steht)
 * 2. Bericht muss vorher gespeichert sein
 * 3. Nutzer muss ausdrücklich bestätigen
 * 4. Löschen mit einmaliger Erlaubnis
 * 5. Erneut auslesen und vergleichen
 */
class ClearDtcFlow(private val service: DiagnosticService) {

    fun checkPreconditions(): ClearPreconditions {
        val rpm = Pids.byKey("rpm")?.let { service.readPid(it) }
        val speed = Pids.byKey("speed")?.let { service.readPid(it) }
        return ClearPreconditions(rpm, speed)
    }

    fun execute(
        before: DtcScan,
        reportSaved: Boolean,
        userConfirmed: Boolean,
        settleMs: Long = 2000,
    ): ClearResult {
        require(reportSaved) { "Vor dem Löschen muss ein Diagnosebericht gespeichert sein." }
        require(userConfirmed) { "Löschen nur nach ausdrücklicher Bestätigung." }
        val pre = checkPreconditions()
        check(pre.ok) { pre.problems.joinToString(" ") }

        val permit = ReadOnlyGuard.issueClearPermit()
        val response = service.session.sendWithPermit("04", permit)
        val accepted = response.status == ResponseStatus.OK &&
            response.frames.any { it.isNotEmpty() && it[0] == 0x44 }

        if (settleMs > 0) Thread.sleep(settleMs)
        val after = service.readDtcs()

        val message = when {
            !accepted && response.status == ResponseStatus.NO_DATA ->
                "Das Steuergerät hat den Löschbefehl nicht bestätigt (keine Antwort)."
            !accepted -> "Das Steuergerät hat den Löschbefehl abgelehnt: ${response.message ?: response.raw}"
            after.dtcs.isEmpty() -> "Alle Fehler wurden gelöscht."
            else -> "Löschbefehl ausgeführt – einige Fehler sind noch oder wieder vorhanden."
        }
        return ClearResult(before.dtcs, after.dtcs, accepted, message)
    }
}
