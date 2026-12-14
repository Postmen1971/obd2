package de.aze.obd.core.knowledge

/**
 * Erklärung eines Fehlercodes.
 * [possibleCauses] sind ausdrücklich Möglichkeiten – keine Diagnose.
 */
data class DtcInfo(
    val code: String,
    val title: String,
    val system: String,
    val meaning: String,
    val possibleCauses: List<String>,
    val checks: List<String>,
    val source: String,
    val certainty: String,
)

/**
 * Eingebaute Wissensbasis für generische Fehlercodes (SAE J2012 / ISO 15031-6).
 * Herstellerspezifische Codes werden nur nach ihrer Struktur eingeordnet –
 * ohne erfundene Bedeutung.
 */
object DtcKnowledge {

    private const val SOURCE_GENERIC = "Generische Bedeutung nach SAE J2012 / ISO 15031-6"
    private const val CERTAIN = "Codebedeutung genormt; Ursachen sind Möglichkeiten und müssen geprüft werden"

    private data class Entry(val title: String, val system: String, val causes: List<String>, val checks: List<String>)

    private val o2Checks = listOf("Stecker und Kabel der Sonde auf Schäden und Korrosion prüfen", "Sondenspannung im Live-Dashboard beobachten", "Abgasanlage vor der Sonde auf Undichtigkeit prüfen")

    private val entries: Map<String, Entry> = mapOf(
        "P0100" to Entry("Luftmassenmesser – Stromkreis", "Luftzufuhr", listOf("Stecker/Kabel des Luftmassenmessers", "Luftmassenmesser defekt"), listOf("Stecker prüfen", "Live-Wert Luftmasse im Leerlauf beobachten")),
        "P0101" to Entry("Luftmassenmesser – Messbereich/Funktion", "Luftzufuhr", listOf("Verschmutzter Luftmassenmesser", "Falschluft nach dem Luftmassenmesser", "Verstopfter Luftfilter"), listOf("Luftfilter und Ansaugschläuche prüfen", "Luftmasse und Kraftstoffkorrektur live vergleichen")),
        "P0102" to Entry("Luftmassenmesser – Signal zu niedrig", "Luftzufuhr", listOf("Unterbrechung/Masseschluss in der Leitung", "Luftmassenmesser defekt"), listOf("Stecker und Leitungen prüfen")),
        "P0103" to Entry("Luftmassenmesser – Signal zu hoch", "Luftzufuhr", listOf("Kurzschluss nach Plus", "Luftmassenmesser defekt"), listOf("Stecker und Leitungen prüfen")),
        "P0110" to Entry("Ansauglufttemperatursensor – Stromkreis", "Luftzufuhr", listOf("Stecker/Kabel", "Sensor defekt"), listOf("Live-Wert mit Außentemperatur bei kaltem Motor vergleichen")),
        "P0115" to Entry("Kühlmitteltemperatursensor – Stromkreis", "Kühlung", listOf("Stecker/Kabel", "Sensor defekt"), listOf("Live-Wert bei kaltem Motor mit Außentemperatur vergleichen")),
        "P0116" to Entry("Kühlmitteltemperatursensor – Messbereich/Funktion", "Kühlung", listOf("Sensor liefert unplausible Werte", "Thermostat"), listOf("Temperaturverlauf beim Warmfahren beobachten")),
        "P0117" to Entry("Kühlmitteltemperatursensor – Signal zu niedrig", "Kühlung", listOf("Kurzschluss nach Masse", "Sensor defekt"), listOf("Stecker und Leitungen prüfen")),
        "P0118" to Entry("Kühlmitteltemperatursensor – Signal zu hoch", "Kühlung", listOf("Unterbrechung der Leitung", "Sensor defekt"), listOf("Stecker und Leitungen prüfen")),
        "P0120" to Entry("Drosselklappen-/Pedalstellungssensor A – Stromkreis", "Luftzufuhr", listOf("Stecker/Kabel", "Sensor in der Drosselklappeneinheit"), listOf("Drosselklappenwert live beim Gasgeben beobachten")),
        "P0125" to Entry("Kühlmitteltemperatur zu niedrig für geregelten Betrieb", "Kühlung", listOf("Thermostat öffnet zu früh", "Kühlmitteltemperatursensor"), listOf("Warmlaufverhalten im Live-Dashboard prüfen")),
        "P0128" to Entry("Kühlmitteltemperatur unter Thermostat-Regeltemperatur", "Kühlung", listOf("Thermostat klemmt offen", "Kühlmitteltemperatursensor", "Niedriger Kühlmittelstand"), listOf("Kühlmittelstand prüfen", "Temperaturverlauf beim Warmfahren beobachten")),
        "P0130" to Entry("Lambdasonde – Stromkreis (Bank 1, Sonde 1)", "Gemischaufbereitung", listOf("Sonde defekt", "Stecker/Kabel", "Undichtigkeit im Abgas"), o2Checks),
        "P0133" to Entry("Lambdasonde – träge Reaktion (Bank 1, Sonde 1)", "Gemischaufbereitung", listOf("Gealterte Sonde", "Undichtigkeit im Abgas vor der Sonde", "Falschluft"), o2Checks),
        "P0135" to Entry("Lambdasonde – Heizung Stromkreis (Bank 1, Sonde 1)", "Gemischaufbereitung", listOf("Heizung der Sonde defekt", "Sicherung/Relais", "Stecker/Kabel"), listOf("Sicherung prüfen", "Stecker der Sonde prüfen")),
        "P0136" to Entry("Lambdasonde – Stromkreis (Bank 1, Sonde 2)", "Abgasnachbehandlung", listOf("Sonde nach Katalysator defekt", "Stecker/Kabel", "Undichtigkeit im Abgas"), o2Checks),
        "P0141" to Entry("Lambdasonde – Heizung Stromkreis (Bank 1, Sonde 2)", "Abgasnachbehandlung", listOf("Heizung der Sonde defekt", "Sicherung/Relais", "Stecker/Kabel"), listOf("Sicherung prüfen", "Stecker der Sonde prüfen")),
        "P0171" to Entry("System zu mager (Bank 1)", "Gemischaufbereitung", listOf("Falschluft (Unterdruckschlauch, Ansaugtrakt)", "Verschmutzter Luftmassenmesser", "Zu geringer Kraftstoffdruck", "Undichtigkeit im Abgas vor der Lambdasonde"), listOf("Kraftstoffkorrekturen im Live-Dashboard ansehen (Leerlauf und 2500 U/min vergleichen)", "Ansaugtrakt auf Undichtigkeit prüfen")),
        "P0172" to Entry("System zu fett (Bank 1)", "Gemischaufbereitung", listOf("Undichte Einspritzdüse", "Zu hoher Kraftstoffdruck", "Luftmassenmesser misst zu wenig", "Verstopfter Luftfilter"), listOf("Kraftstoffkorrekturen live ansehen", "Luftfilter prüfen")),
        "P0300" to Entry("Zündaussetzer – mehrere/zufällige Zylinder", "Zündung", listOf("Zündkerzen", "Zündspulen", "Gemischproblem", "Kompressionsverlust"), listOf("Zündaussetzer-Prüfung (Modus 06) in der Analyse starten", "Zündkerzen prüfen")),
        "P0301" to Entry("Zündaussetzer Zylinder 1", "Zündung", listOf("Zündkerze", "Zündspule", "Einspritzdüse", "Kompression"), listOf("Zündspule mit anderem Zylinder tauschen und beobachten, ob der Fehler mitwandert")),
        "P0302" to Entry("Zündaussetzer Zylinder 2", "Zündung", listOf("Zündkerze", "Zündspule", "Einspritzdüse", "Kompression"), listOf("Zündspule mit anderem Zylinder tauschen und beobachten, ob der Fehler mitwandert")),
        "P0303" to Entry("Zündaussetzer Zylinder 3", "Zündung", listOf("Zündkerze", "Zündspule", "Einspritzdüse", "Kompression"), listOf("Zündspule mit anderem Zylinder tauschen und beobachten, ob der Fehler mitwandert")),
        "P0304" to Entry("Zündaussetzer Zylinder 4", "Zündung", listOf("Zündkerze", "Zündspule", "Einspritzdüse", "Kompression"), listOf("Zündspule mit anderem Zylinder tauschen und beobachten, ob der Fehler mitwandert")),
        "P0325" to Entry("Klopfsensor 1 – Stromkreis", "Zündung", listOf("Stecker/Kabel", "Sensor defekt oder falsch angezogen"), listOf("Stecker prüfen")),
        "P0335" to Entry("Kurbelwellen-Positionssensor A – Stromkreis", "Motormechanik/Sensorik", listOf("Sensor defekt", "Stecker/Kabel", "Geberrad beschädigt"), listOf("Stecker prüfen", "Drehzahlsignal live beim Starten beobachten")),
        "P0340" to Entry("Nockenwellen-Positionssensor A – Stromkreis (Bank 1)", "Motormechanik/Sensorik", listOf("Sensor defekt", "Stecker/Kabel"), listOf("Stecker prüfen")),
        "P0401" to Entry("Abgasrückführung – Durchfluss zu gering", "Abgasnachbehandlung", listOf("AGR-Ventil verkokt", "AGR-Kanäle zugesetzt"), listOf("Werkstattprüfung des AGR-Systems")),
        "P0420" to Entry("Katalysator-Wirkungsgrad unter Schwellwert (Bank 1)", "Abgasnachbehandlung", listOf("Katalysator gealtert", "Lambdasonde nach Katalysator", "Undichtigkeit im Abgas", "Zündaussetzer haben den Katalysator geschädigt"), listOf("Zuerst Zündaussetzer und Gemischfehler ausschließen", "Abgasanlage auf Undichtigkeit prüfen")),
        "P0440" to Entry("Tankentlüftung – Fehlfunktion", "Tankentlüftung", listOf("Tankdeckel", "Undichtigkeit in Schläuchen", "Ventile der Tankentlüftung"), listOf("Tankdeckel prüfen und richtig schließen")),
        "P0441" to Entry("Tankentlüftung – falscher Spülstrom", "Tankentlüftung", listOf("Spülventil defekt", "Schlauch undicht oder geknickt"), listOf("Schläuche prüfen")),
        "P0442" to Entry("Tankentlüftung – kleines Leck", "Tankentlüftung", listOf("Tankdeckel undicht", "Kleine Undichtigkeit in Schläuchen"), listOf("Tankdeckel prüfen und richtig schließen")),
        "P0455" to Entry("Tankentlüftung – großes Leck", "Tankentlüftung", listOf("Tankdeckel fehlt/offen", "Schlauch abgerutscht"), listOf("Tankdeckel prüfen", "Schläuche prüfen")),
        "P0456" to Entry("Tankentlüftung – sehr kleines Leck", "Tankentlüftung", listOf("Tankdeckel-Dichtung", "Feine Undichtigkeit"), listOf("Tankdeckel prüfen")),
        "P0500" to Entry("Geschwindigkeitssensor A", "Fahrwerk/Getriebe", listOf("Sensor defekt", "Stecker/Kabel"), listOf("Geschwindigkeit im Live-Dashboard mit Tacho vergleichen")),
        "P0505" to Entry("Leerlaufregelung – Fehlfunktion", "Luftzufuhr", listOf("Verschmutzte Drosselklappe", "Falschluft"), listOf("Leerlaufdrehzahl live beobachten")),
        "P0562" to Entry("Systemspannung zu niedrig", "Elektrik", listOf("Schwache 12-V-Batterie", "Ladesystem (Lichtmaschine bzw. DC/DC-Wandler beim Hybrid)", "Schlechte Masseverbindung"), listOf("Bordspannung bei laufendem System im Live-Dashboard prüfen", "Batterie testen lassen")),
        "P0563" to Entry("Systemspannung zu hoch", "Elektrik", listOf("Laderegler", "Fremdstarthilfe/Ladegerät"), listOf("Bordspannung im Live-Dashboard prüfen")),
        "P0600" to Entry("Serielle Kommunikationsverbindung", "Steuergeräte", listOf("Kommunikation zwischen Steuergeräten gestört"), listOf("Werkstattdiagnose")),
        "P0606" to Entry("Steuergeräte-Prozessor", "Steuergeräte", listOf("Internes Problem des Motorsteuergeräts", "Spannungsversorgung"), listOf("Bordspannung prüfen", "Werkstattdiagnose")),
        "P0700" to Entry("Getriebesteuerung meldet Fehler", "Getriebe", listOf("Fehler im Getriebesteuergerät gespeichert"), listOf("Getriebesteuergerät auslesen (Herstellerdiagnose)")),
        "P0A80" to Entry("Hybridbatterie – Batteriepack ersetzen", "Hybrid", listOf("Ein oder mehrere Batterieblöcke weichen ab (Alterung)", "Batterielüfter/Kühlung zugesetzt"), listOf("Hybrid-Batteriekühlung/Lüfter reinigen lassen", "Blockspannungen von einer Hybrid-Werkstatt prüfen lassen")),
        "U0100" to Entry("Kommunikation mit Motorsteuergerät verloren", "Netzwerk", listOf("CAN-Leitung", "Spannungsversorgung des Steuergeräts", "Steckverbindung"), listOf("Bordspannung prüfen", "Werkstattdiagnose")),
        "U0121" to Entry("Kommunikation mit ABS-Steuergerät verloren", "Netzwerk", listOf("CAN-Leitung", "Spannungsversorgung des ABS-Steuergeräts"), listOf("Werkstattdiagnose")),
    )

    fun explain(code: String): DtcInfo {
        val c = code.uppercase()
        entries[c]?.let { e ->
            return DtcInfo(
                code = c, title = e.title, system = e.system,
                meaning = "Das Steuergerät hat gemeldet: ${e.title}.",
                possibleCauses = e.causes, checks = e.checks,
                source = SOURCE_GENERIC, certainty = CERTAIN,
            )
        }
        return generic(c)
    }

    private fun generic(code: String): DtcInfo {
        val area = when (code.firstOrNull()) {
            'P' -> "Antrieb (Motor, Getriebe, Hybrid)"
            'C' -> "Fahrwerk (z. B. ABS, Lenkung)"
            'B' -> "Karosserie (z. B. Airbag, Komfort, Licht)"
            'U' -> "Netzwerk/Kommunikation"
            else -> "Unbekannter Bereich"
        }
        val d = code.getOrNull(1)
        val manufacturer = if (code.firstOrNull() == 'P') d == '1' || d == '3' else d == '1' || d == '2'
        val sub = if (code.firstOrNull() == 'P' && !manufacturer) when (code.getOrNull(2)) {
            '0', '1', '2' -> "Kraftstoff- und Luftzumessung"
            '3' -> "Zündung / Zündaussetzer"
            '4' -> "Abgasnachbehandlung"
            '5' -> "Geschwindigkeit, Leerlauf, Hilfseingänge"
            '6' -> "Steuergerät und Ausgänge"
            '7', '8', '9' -> "Getriebe"
            'A', 'B', 'C' -> "Hybridantrieb"
            else -> null
        } else null
        return DtcInfo(
            code = code,
            title = if (manufacturer) "Herstellerspezifischer Code" else "Code nicht in der eingebauten Wissensbasis",
            system = listOfNotNull(area, sub).joinToString(" – "),
            meaning = if (manufacturer)
                "Die genaue Bedeutung legt der Hersteller fest. AZE OBD zeigt keine geratene Bedeutung an."
            else
                "Für diesen genormten Code ist noch keine Erklärung hinterlegt.",
            possibleCauses = emptyList(),
            checks = listOf("Code in Herstellerunterlagen oder bei einer Werkstatt nachschlagen"),
            source = "Einordnung nur nach Code-Struktur (SAE J2012)",
            certainty = "Bedeutung unbekannt",
        )
    }
}
