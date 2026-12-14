package de.aze.obd.core.guard

import java.util.concurrent.atomic.AtomicLong

/** Ergebnis der Prüfung einer Befehlszeile. */
sealed interface GuardDecision {
    data object Allowed : GuardDecision
    data class Blocked(val reason: String) : GuardDecision
}

/**
 * Einmalige Erlaubnis für genau einen Löschbefehl (OBD-Modus 04 oder UDS/KWP 0x14).
 *
 * Der Konstruktor ist `internal`: Außerhalb des Kern-Moduls – also auch in der
 * Oberfläche – kann keine Erlaubnis erzeugt werden. Nur
 * [de.aze.obd.core.diag.ClearDtcFlow] stellt sie aus, nachdem Bericht und
 * Bestätigung vorliegen.
 */
class ClearDtcPermit internal constructor(val id: Long) {
    @Volatile
    internal var used: Boolean = false
}

/**
 * Technische Schreibsperre (Pflichtenheft Kapitel 11).
 *
 * Arbeitet mit einer Positivliste: Erlaubt ist nur, was ausdrücklich als
 * lesend bekannt ist. Alles Unbekannte wird blockiert. Die Sperre sitzt in der
 * Kommunikationsschicht – ausgeblendete Schaltflächen allein genügen nicht.
 */
object ReadOnlyGuard {

    private val permitCounter = AtomicLong(0)

    internal fun issueClearPermit(): ClearDtcPermit = ClearDtcPermit(permitCounter.incrementAndGet())

    /** Erlaubte ELM327-/STN-Adapterbefehle (nur Konfiguration des Adapters, nichts am Fahrzeug). */
    private val allowedAdapterCommands = listOf(
        "ATZ", "ATWS", "ATD", "ATI", "AT@1", "ATRV",
        "ATE0", "ATE1", "ATL0", "ATL1", "ATS0", "ATS1", "ATH0", "ATH1",
        "ATCAF0", "ATCAF1", "ATAT0", "ATAT1", "ATAT2", "ATM0",
        "ATDP", "ATDPN", "ATPC",
        "STI", "STDI",
    )

    /** Befehle mit Parameter: Präfix + Hex-Argument. */
    private val allowedAdapterPrefixes = listOf(
        "ATSP", // Protokoll wählen
        "ATTP", // Protokoll versuchen
        "ATST", // Timeout
        "ATSH", // Header setzen (Ziel-Steuergerät wählen)
        "ATCRA", // CAN-Empfangsfilter
    )

    /** OBD-II-Modi, die nur lesen. */
    private val readOnlyObdModes = mapOf(
        0x01 to "Aktuelle Daten",
        0x02 to "Freeze-Frame",
        0x03 to "Gespeicherte Fehler",
        0x05 to "Lambdasonden-Testergebnisse",
        0x06 to "Testergebnisse (On-Board-Monitoring)",
        0x07 to "Ausstehende Fehler",
        0x09 to "Fahrzeuginformationen",
        0x0A to "Permanente Fehler",
    )

    /** UDS/KWP-Dienste, die nur lesen. */
    private val readOnlyServices = mapOf(
        0x17 to "KWP: Fehlerstatus lesen",
        0x18 to "KWP: Fehler nach Status lesen",
        0x19 to "UDS: Fehlerinformationen lesen",
        0x1A to "KWP: Steuergeräte-Identifikation lesen",
        0x21 to "KWP: Daten nach lokaler ID lesen",
        0x22 to "UDS: Daten nach ID lesen",
        0x3E to "Tester-Present (Verbindung halten)",
    )

    private val clearServices = setOf(0x04, 0x14)

    /** Bekannte Schreib-/Eingriffsdienste mit verständlicher Begründung. */
    private val knownBlocked = mapOf(
        0x08 to "Modus 08 steuert Bordsysteme an",
        0x11 to "Steuergeräte-Reset",
        0x27 to "Sicherheitszugang (Seed/Key) – Voraussetzung für Schreibzugriffe",
        0x28 to "Kommunikationssteuerung",
        0x2E to "Daten schreiben (WriteDataByIdentifier) – Codierung",
        0x2F to "Ein-/Ausgänge ansteuern (Stellgliedtest)",
        0x31 to "Routine starten (z. B. Anlernen, Stellgliedtest)",
        0x34 to "Download anfordern (Programmierung)",
        0x35 to "Upload anfordern",
        0x36 to "Datenübertragung (Programmierung)",
        0x37 to "Übertragung beenden (Programmierung)",
        0x3B to "KWP: Daten schreiben – Codierung",
        0x3D to "Speicher schreiben",
        0x85 to "Fehlerspeicherung abschalten",
    )

    /**
     * Prüft eine Befehlszeile.
     * @param permit nur für einen Löschbefehl nötig; wird dabei verbraucht.
     */
    fun check(line: String, permit: ClearDtcPermit? = null): GuardDecision {
        val cmd = line.uppercase().replace(" ", "")
        if (cmd.isEmpty()) return GuardDecision.Blocked("Leerer Befehl")

        if (cmd.startsWith("AT") || cmd.startsWith("ST")) {
            if (cmd in allowedAdapterCommands) return GuardDecision.Allowed
            for (prefix in allowedAdapterPrefixes) {
                if (cmd.startsWith(prefix) && cmd.length > prefix.length &&
                    cmd.substring(prefix.length).all { it.isHexDigit() }
                ) return GuardDecision.Allowed
            }
            return GuardDecision.Blocked("Adapterbefehl $cmd ist nicht freigegeben")
        }

        if (!cmd.all { it.isHexDigit() } || cmd.length % 2 != 0 || cmd.length < 2) {
            return GuardDecision.Blocked("Ungültiges Befehlsformat")
        }

        val service = cmd.substring(0, 2).toInt(16)

        if (service in readOnlyObdModes || service in readOnlyServices) return GuardDecision.Allowed

        if (service == 0x10) {
            // Diagnosesitzung: nur Standard (01) und erweitert (03) – nie Programmierung (02)
            val sub = cmd.getOrNull(2)?.let { cmd.substring(2, minOf(4, cmd.length)) }
            return if (sub == "01" || sub == "03") GuardDecision.Allowed
            else GuardDecision.Blocked("Diagnosesitzung $sub ist nicht freigegeben (Programmiersitzung gesperrt)")
        }

        if (service in clearServices) {
            if (permit == null) return GuardDecision.Blocked("Fehler löschen nur über den abgesicherten Löschablauf")
            synchronized(permit) {
                if (permit.used) return GuardDecision.Blocked("Lösch-Erlaubnis wurde bereits verwendet")
                permit.used = true
            }
            return GuardDecision.Allowed
        }

        val reason = knownBlocked[service] ?: "Unbekannter Dienst 0x%02X".format(service)
        return GuardDecision.Blocked("Gesperrt: $reason")
    }

    private fun Char.isHexDigit() = this in '0'..'9' || this in 'A'..'F'
}

class WriteBlockedException(val command: String, val reason: String) :
    Exception("Befehl \"$command\" blockiert: $reason")
