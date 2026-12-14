# AZE OBD – KI-gestützte Fahrzeugdiagnose

> Projektziel: Eine verständliche, modulare Android-Diagnose-App, die Fahrzeuge und OBD-Adapter erkennt, Fehler erklärt, Live-Daten auswertet und vorhandene Codiermöglichkeiten ausschließlich lesend ermittelt und dokumentiert.

## Stand der Umsetzung – Version 1.0

| Bereich | Stand |
|---|---|
| Live-Dashboard (Kacheln, Rundinstrumente, Verlauf, Min/Max, Ansichten zum Filtern) | ✅ |
| Messfahrt aufnehmen, CSV-Export und Teilen | ✅ (Wiedergabe in der App folgt) |
| Fehlercodes lesen: gespeichert, ausstehend, permanent + Bereitschaftstests | ✅ |
| Fehlererklärung (generische Codes nach SAE J2012, Ursachen als Möglichkeiten) | ✅ ~45 Codes, Rest ehrlich als „unbekannt“ |
| Fehler löschen mit Absicherung (Vorbedingungen, Bericht, Bestätigung, Neu-Auslesen) | ✅ |
| Diagnose über Live-Werte (Gemisch, Warmlauf, Bordspannung, Zündaussetzer Modus 06) | ✅ |
| Hybridbatterie-Blockspannungen | ✅ Analyse fertig, echte Toyota-Abfragen folgen im Hybrid-Modul (nur Demo) |
| Technische Schreibsperre in der Kommunikationsschicht + Befehlsprotokoll | ✅ |
| Demo-Modus (simuliertes Hybridfahrzeug) | ✅ |
| App-Update über GitHub Releases | ✅ |
| Bluetooth Classic (ELM327, OBDLink, vLinker …) | ✅ |
| Bluetooth LE, USB-C, HSN/TSN, Herstellersteuergeräte, KI-Erklärdienst | geplant |

### Projektaufbau

- `core/` – reines Kotlin ohne Android: Protokoll (ELM327, ISO-TP-Rahmen), `ReadOnlyGuard` (Schreibsperre per Positivliste), PIDs, Fehlercodes, Readiness, Modus 06, Live-Analyse, Lösch-Ablauf, Demo-Simulator, Berichte. Vollständig mit Unit-Tests abgedeckt.
- `app/` – Android-Oberfläche (Jetpack Compose), Bluetooth-Transport, Updater.

Die Schreibsperre sitzt im Kern: Erlaubt sind nur bekannte Lesedienste. Fehlerlöschen (Modus 04 / 0x14) geht ausschließlich mit einer einmaligen Erlaubnis, die nur der abgesicherte Lösch-Ablauf ausstellen kann. Codieren (0x2E/0x3B), Routinen, Stellgliedtests, Seed/Key und Programmierung werden blockiert und protokolliert.

### Bauen

```
./gradlew :core:test          # Tests
./gradlew :app:assembleDebug  # Test-APK
```

Jeder Push baut automatisch (GitHub Actions → „Build & Test“). Die Test-APK liegt dort unter „Artifacts“.

### Releases & Updates

Einmalig: In GitHub unter *Settings → Secrets and variables → Actions* vier Secrets anlegen:
`AZE_KEYSTORE_BASE64`, `AZE_KEYSTORE_PASSWORD`, `AZE_KEY_ALIAS`, `AZE_KEY_PASSWORD`.
Der Signaturschlüssel muss für alle Versionen gleich bleiben – Sicherungskopie gut aufbewahren!

Neue Version: *Actions → Release → Run workflow* → Versionsnummer (z. B. `1.0.1`) und Neuerungen eingeben. Die installierte App findet das Update selbst und installiert es auf Knopfdruck.

---

## Zielplattform und Geräte

- **Betriebssystem:** Android.
- **Entwicklung:** Native Android-App mit Kotlin.
- **Geräteklassen:** Android-Smartphones und Android-Tablets.
- **Tablet-Unterstützung:** Die Oberfläche wird responsiv entwickelt und soll sowohl im Hoch- als auch im Querformat funktionieren. Auf Tablets sollen Dashboard, Steuergeräteübersicht, Live-Diagramme und Fehlerdetails den zusätzlichen Bildschirmplatz sinnvoll nutzen.
- **Keine festgelegte Tablet-Marke oder ein bestimmtes Modell:** AZE OBD soll nicht an Samsung, Lenovo oder einen anderen Hersteller gebunden sein. Entscheidend sind Android-Kompatibilität, Bluetooth-Unterstützung und – für kabelgebundene Adapter – USB-Host/OTG.
- **iPhone/iPad:** iOS und iPadOS sind nicht Teil der ersten Entwicklungsstufe.
- **Android-Mindestversion und konkrete Tablet-Kompatibilitätsliste:** Noch festzulegen und vor Veröffentlichung mit den verwendeten Bluetooth- und USB-OBD-Adaptern praktisch zu testen.

### Bedienung: konsequent für Touchscreens

- Die gesamte App wird für direkte Bedienung mit dem Finger entwickelt – ohne Maus oder Tastatur.
- Schaltflächen, Menüs, Register und andere Bedienelemente erhalten ausreichend große, gut erreichbare Touch-Flächen und klare Abstände.
- Texte, Messwerte und Beschriftungen bleiben auf kleinen Smartphone-Displays gut lesbar; keine winzigen Symbole oder eng angeordneten Bedienelemente.
- Häufig benötigte Funktionen wie Fahrzeugscan, Fehlerübersicht, Live-Daten und Codier-Explorer sind mit wenigen Fingertipps erreichbar.
- Wichtige Aktionen werden eindeutig beschriftet. Sicherheitsinformationen dürfen nicht nur durch Farbe oder kleine Symbole vermittelt werden.
- Auf kleinen Displays werden Inhalte sinnvoll untereinander angeordnet und nicht in zu schmale Spalten gedrängt.
- Die Bedienbarkeit wird auf realen Android-Handys und Tablets mit unterschiedlichen Displaygrößen getestet.

## 1. Leitprinzipien

- **KI als Erklär- und Analysehilfe:** Die KI erklärt Fehler, Messwerte und technische Zusammenhänge in verständlichem Deutsch. Sie darf keine Messwerte, Fahrzeugdaten oder Diagnoseergebnisse erfinden.
- **Sicherheit vor Funktionsumfang:** In der ersten Ausbaustufe sind keine Schreibzugriffe auf Fahrzeugsteuergeräte erlaubt.
- **Keine Steuergeräteprogrammierung:** Kein Flashen, keine Firmware-Updates und kein Überschreiben von Steuergerätesoftware.
- **Codierung nur lesend:** AZE OBD darf vorhandene Codierungen auslesen und anzeigen, welche Anpassungen für die erkannte Fahrzeug-/Steuergerätevariante grundsätzlich verfügbar erscheinen. Es darf zunächst keine Codierung oder Anpassung schreiben.
- **Fehlerlöschen getrennt behandeln:** Fehlercodes werden standardmäßig nur gelesen. Eine spätere Löschfunktion muss ausdrücklich freigeschaltet, klar erklärt und vor jeder Ausführung separat bestätigt werden.
- **Fähigkeiten ehrlich anzeigen:** Nicht unterstützte oder nicht geprüfte Funktionen werden ausdrücklich als solche gekennzeichnet.

## 2. Fahrzeugidentifikation

### HSN und TSN
- Eingabe der HSN (Feld 2.1) und TSN (Feld 2.2) aus der deutschen Zulassungsbescheinigung Teil I.
- Online-Abfrage einer geeigneten Fahrzeugdatenquelle.
- Anzeige von Hersteller, Modell, Baureihe, Motorisierung, Antriebsart, Leistung, Hubraum und Bauzeitraum, soweit verfügbar.
- Herkunft, Aktualität und Unsicherheit der Zuordnung sichtbar machen.
- Bei mehreren Treffern Auswahl durch den Nutzer; keine automatische falsche Festlegung.

HSN/TSN identifiziert eine Fahrzeugvariante, nicht zwingend jede Ausstattung oder jedes verbaute Steuergerät. Deshalb ergänzen wir die Identifikation durch die tatsächliche Steuergeräteabfrage.

### Ergänzende Identifikation
- Optionale FIN/VIN-Eingabe oder -Auslesung nur nach Zustimmung.
- Steuergeräte-Identifikation: Bezeichnung, Adresse, Teilenummer, Hardware-/Softwarestand und weitere tatsächlich gelieferte Kennungen.
- Fahrzeugprofil mit erkannter Ausstattung und Diagnosehistorie lokal speichern.

## 3. Adapter-Unterstützung und automatische Erkennung

AZE OBD soll möglichst viele gängige OBD-II-Adapter unterstützen und nicht auf ein Fabrikat festgelegt sein.

**Verbindungen:** Bluetooth Classic, Bluetooth Low Energy (BLE) und USB-C-Direktanschluss über USB-Host/OTG.

**Adapter-Manager – Ablauf:**
1. Verfügbare USB- und Bluetooth-Geräte erkennen.
2. Verbindung herstellen und Adaptertyp ermitteln, soweit technisch auslesbar.
3. Firmware, Chipsatz und unterstützte Befehle/Protokolle ermitteln, soweit verfügbar.
4. Einen ungefährlichen Kommunikationstest durchführen.
5. Tatsächlich verfügbare Fähigkeiten prüfen.
6. Passendes Transport- und Kommunikationsprofil auswählen.
7. Kompatibilitätsbericht für genau diese Fahrzeug-/Adapterkombination anzeigen.

**Adapterfamilien als Entwicklungsziele:** ELM327-kompatible Adapter, STN-basierte Adapter, OBDLink, USB-OBD-Interfaces, Bluetooth-Classic- und BLE-Adapter sowie CAN-Interfaces und Herstellerinterfaces mit dokumentierten Schnittstellen.

Eine Unterstützung jedes denkbaren Adapters kann nicht garantiert werden. Proprietäre oder geschlossene Protokolle können Grenzen setzen. Fähigkeiten werden nicht allein anhand eines Produktnamens behauptet, sondern soweit möglich technisch getestet.

## 4. Adapter-Kompatibilitätsbericht

Für jede Fahrzeug-/Adapterkombination werden Funktionen einzeln ausgewiesen:

- Motorsteuergerät erreichbar / nicht erreichbar / nicht geprüft
- Fehlercodes lesen: unterstützt / nicht unterstützt
- Live-Motordaten: unterstützt / teilweise unterstützt / nicht unterstützt
- Hersteller-Steuergeräte: Umfang der erreichbaren Steuergeräte
- Hybrid-Batteriedaten: unterstützt / teilweise unterstützt / nicht unterstützt
- Codierungen auslesen: unterstützt / nicht unterstützt
- Codiermöglichkeiten katalogisieren: unterstützt / teilweise unterstützt / nicht unterstützt
- Codierungen schreiben: **in Version 1 gesperrt**
- Steuergeräte programmieren/flashen: **nicht Bestandteil des Projekts**

Die Anzeige unterscheidet „nicht unterstützt“, „nicht erreichbar“, „nicht geprüft“ und „vom Fahrzeug nicht angeboten“.

## 5. Dashboard

Das Dashboard zeigt Fahrzeugprofil, Verbindungsstatus, erkannten Adapter, dessen Fähigkeiten, erreichbare Steuergeräte, Fehlerstatus, letzte Diagnose und wichtige Live-Messwerte.

Statusfarben:
- Rot: bestätigter Fehler
- Gelb: Auffälligkeit oder Prüfung erforderlich
- Grün: erfolgreich geprüfter Bereich ohne festgestellten Fehler
- Grau: nicht erreichbar, nicht unterstützt oder nicht geprüft

Grün darf nur erscheinen, wenn der Bereich tatsächlich erfolgreich geprüft wurde.

## 6. Diagnose und KI-Fehlererklärung

**Diagnosefunktionen:**
- Gesamtscan aller erreichbaren und unterstützten Steuergeräte
- Fehlercodes und Status auslesen
- Fehlerhistorie speichern und vergleichen
- Freeze-Frame-Daten anzeigen, sofern bereitgestellt
- Steuergeräteinformationen auslesen
- Diagnosebericht erstellen

**Jeder Fehler soll – soweit die Datenlage es erlaubt – erklären:**
1. Fehlercode und Originaltext
2. Bedeutung in einfachem Deutsch
3. betroffenes System und Bauteil
4. Aufgabe und Einbauort des Bauteils
5. mögliche Ursachen, ausdrücklich als Möglichkeiten gekennzeichnet
6. sinnvolle Prüfreihenfolge und benötigte Messmittel
7. mögliche Reparaturwege
8. grobe Kostenorientierung als unverbindliche Schätzung
9. Datenbasis, Quellen und Unsicherheitsgrad

**Beispiel Ultraschall-Parksensor:** Bei mehreren Sensoren soll die App den konkreten Sensor identifizieren, etwa „hinten rechts außen“, sofern das Steuergerät diese Information liefert. Die App erklärt Funktion, Einbauort, Fehlerbild und Prüfungen. Ist die genaue Position unbekannt, darf sie nicht raten.

**KI-Sicherheitsregeln:** Messwerte und Fehlercodes werden unverändert aus der Diagnoseebene übernommen. KI-Erklärungen werden von gemessenen Fakten getrennt. Keine definitive Diagnose allein aus einem Fehlercode; keine erfundenen Sollwerte, Pinbelegungen, Einbauorte oder Reparaturkosten.

## 7. Grafische Fahrzeug- und Systemansichten

- Fahrzeugansichten von vorne, hinten und seitlich.
- Fehler an bekannten Bauteilpositionen markieren.
- Steuergeräte-Topologie als Systemübersicht.
- Antippen eines Markers öffnet Fehlererklärung und Messwerte.
- Rot = Fehler, Gelb = Auffälligkeit, Grün = erfolgreich geprüft, Grau = unbekannt/nicht erreichbar.
- Nur verifizierte fahrzeugbezogene Positionen anzeigen; generische Illustrationen als solche kennzeichnen.
- Bilder und technische Zeichnungen nur aus rechtmäßig nutzbaren Quellen oder eigenen Grafiken verwenden.

## 8. Live-Daten

Je nach Fahrzeug, Steuergerät und Adapter:
- Motordrehzahl und Fahrzeuggeschwindigkeit
- Kühlmittel- und Ansauglufttemperatur
- berechnete Motorlast und Drosselklappenstellung
- Luftmassen- oder Saugrohrdruckwerte
- Lambdasonden-/Sauerstoffsensorwerte
- Kraftstoffkorrekturen
- Bord-/Steuergerätespannung
- weitere unterstützte herstellerspezifische Messwerte

**Darstellung:** Live-Kacheln mit Wert und Einheit, frei kombinierbare Diagramme, zeitgleicher Vergleich mehrerer Messwerte, Min-/Max-Werte, Aufzeichnung und Wiedergabe von Messfahrten sowie CSV- und PDF-Export.

Jeder Messwert zeigt Bezeichnung, Einheit, Quelle und Aktualisierungsrate. Referenzbereiche werden nur angezeigt, wenn sie für Fahrzeug und Messwert verlässlich sind. Fehlende Werte werden nicht geschätzt.

## 9. Toyota-C-HR-1.8-Hybrid-Modul

Der Toyota C-HR 1.8 Hybrid dient als erstes Spezialmodul. Die genaue Variante wird über die Fahrzeugidentifikation bestätigt.

Mögliche Daten – abhängig von Modelljahr, Steuergerät, Adapter und Toyota-Diagnosezugang:
- Hybrid-Batterie-Ladezustand (SOC)
- Batterieblock-/Zellgruppen-Spannungen
- Batterietemperaturen und Lüfterdaten
- Drehzahlen von MG1 und MG2
- Verbrennungsmotordrehzahl und -last
- Wechselrichter-/Leistungselektronik-Temperaturen
- Energiefluss und Rekuperationsdaten

Nicht jeder Adapter liefert diese herstellerspezifischen Werte. Die App prüft die verfügbaren Parameter und stellt den Umfang transparent dar.

## 10. Codierungen – ausschließlich auslesen

In Version 1 gilt:
- Vorhandene Codierungen und Anpassungswerte nur lesen, sofern Fahrzeug und Adapter dies erlauben.
- Auflisten, welche Codier- oder Anpassungsfunktionen für das konkrete Steuergerät verfügbar sein könnten.
- Jede Möglichkeit mit Funktion, Auswirkung, Voraussetzungen und möglichen Nebenwirkungen erklären.
- Herkunft und Sicherheit der Information kennzeichnen.
- Unbekannte Informationen ausdrücklich als „unbekannt“ anzeigen.
- **Keine Codierwerte schreiben oder verändern.**
- Keine Anpassung aktivieren/deaktivieren und keine Sicherheitsfunktionen umgehen.

Eine spätere Schreibfunktion wäre ein eigenständiges, separat zu planendes Projekt. Sie gehört nicht zur ersten Version.

## 10.1 Beispiele für lesbare Komfort- und Ausstattungs-Codierungen

Der Codier-Explorer soll – sofern das jeweilige Fahrzeug und Steuergerät diese Informationen tatsächlich bereitstellen – auch alltagsnahe Einstellungen verständlich anzeigen. Beispiele:

- **Gurtwarner / Gurt-Erinnerung:** Status und verfügbare Konfigurationsinformationen anzeigen. Die App darf nicht zum Deaktivieren oder Umgehen der Gurtwarnung anleiten.
- **Lautstärke des Gurtwarners:** Vorhandenen Wert bzw. verfügbare Stufen anzeigen, sofern das Steuergerät diese Information lesbar bereitstellt. Keine Änderung durchführen. Sicherheitswarnungen dürfen nicht stummgeschaltet oder manipuliert werden.
- **Sitzbelegungserkennung:** Verfügbare Statusinformationen der Sitzbelegung und zugehörigen Sensorik anzeigen, soweit diagnostisch zugänglich. Keine Veränderung oder Umgehung dieser sicherheitsrelevanten Funktion.
- **Sitz- und Komfortfunktionen:** Vorhandene Einstellungen und verfügbare Optionen anzeigen, zum Beispiel Komforteinstellungen oder elektrische Sitzfunktionen, sofern vom Fahrzeug unterstützt.
- **Akustische und optische Rückmeldungen:** Vorhandene Einstellungen zu Bestätigungstönen, Verriegelungsrückmeldungen oder Beleuchtungsfunktionen anzeigen, sofern verfügbar.
- **Zentralverriegelung und Fensterkomfort:** Vorhandene Konfigurationen und lesbare Optionen dokumentieren.
- **Lichtfunktionen:** Verfügbare Einstellungen etwa zu Coming-Home-/Leaving-Home-Funktionen oder automatischer Beleuchtung anzeigen.
- **Einparkhilfe:** Vorhandene Konfigurationen und Sensorstatus anzeigen, soweit das Steuergerät diese Daten bereitstellt.

Diese Liste ist ein Funktionskatalog möglicher Beispiele, keine Zusage, dass jedes Fahrzeug alle genannten Optionen besitzt. Der Explorer muss je Fahrzeug, Baujahr, Ausstattung, Steuergerät und Adapter ermitteln, welche Werte wirklich auslesbar sind.

**Sicherheitsgrenze:** Bei Gurt-, Airbag-, Sitzbelegungs-, ABS-/ESP- und anderen sicherheitsrelevanten Systemen zeigt AZE OBD ausschließlich lesbare Informationen und erklärt deren Bedeutung. Es bietet keine Anleitung zum Deaktivieren, Überbrücken oder Manipulieren dieser Funktionen und schreibt keine Werte.

## 11. Verbindliche Schreibschutz-Grenzen

Die erste Version erhält eine technische Schreibsperre in der Diagnose-Engine:
- keine Codierungs-Schreibdienste
- keine Anpassungs-Schreibdienste
- keine Routine- oder Stellgliedtests, die Zustände verändern oder Aktoren bewegen
- keine Steuergeräteprogrammierung
- keine Firmware- oder Kalibrierungsupdates
- keine Schreibzugriffe auf Konfigurationen

Die Sperre darf nicht nur aus ausgeblendeten Schaltflächen bestehen. Nicht freigegebene Schreibbefehle müssen in der Kommunikationsschicht blockiert werden. Ausgeführte Leseabfragen werden protokolliert.

Fehlercodes werden standardmäßig nur gelesen. Eine mögliche spätere Löschfunktion muss getrennt geplant und vor jeder Ausführung ausdrücklich bestätigt werden.

## 12. Weitere Funktionen

- Wartungsübersicht zunächst lesend
- Fahrzeughistorie mit Diagnosen und Messprotokollen
- Vergleich früherer Messungen
- Werkstattbericht mit Fahrzeugdaten, Fehlern, Messwerten und Bildern
- PDF-/CSV-Export
- lokale Speicherung und optionaler Online-Datenabgleich
- FIN und persönliche Fahrzeugdaten nur nach Zustimmung übertragen

## 13. Technische Architektur

Vorgeschlagene Module:
- VehicleProfileManager – Fahrzeugprofile und HSN/TSN/FIN
- VehicleDataProvider – Online-Fahrzeugdatenquellen
- AdapterManager und AdapterDetector – Adapterverwaltung und Erkennung
- BluetoothTransport – Bluetooth Classic/BLE
- UsbTransport – USB-C/OTG
- CapabilityScanner – Adapterfähigkeiten prüfen
- ProtocolEngine – OBD-II, CAN, ISO-TP, K-Line und weitere benötigte Protokolle
- ReadOnlyDiagnosticEngine – ausschließlich freigegebene Leseabfragen
- LiveDataEngine – Messwertabruf und Zeitreihen
- ManufacturerModules – marken- und modellspezifische Erweiterungen
- FaultKnowledgeBase – Fehler- und Bauteilwissen
- AIExplanationService – verständliche, quellengebundene Erklärungen
- VehicleVisualization – Fahrzeug- und Systemgrafiken
- ReportManager – Berichte und Exporte
- LocalDatabase – lokale Profile, Historie und Messprotokolle

Android/Kotlin ist die vorgesehene Basis. Herstellerzugänge, proprietäre Protokolle und Datenlizenzen müssen separat geprüft werden.

## 14. Markenstrategie

Die Architektur bleibt markenunabhängig und modular. Geplant sind Toyota/Lexus zuerst, danach Mercedes-Benz, BMW, Volkswagen und Audi sowie später weitere Hersteller.

Die tatsächliche Abdeckung wird pro Modell, Baujahr, Steuergerät und Adapter dokumentiert. Mehrmarkenfähigkeit bedeutet nicht automatisch vollständige Herstellerdiagnose für jedes Fahrzeug.

## 15. Entwicklungsphasen

1. Android-Grundgerüst und Fahrzeugprofile
2. HSN-/TSN-Eingabe und Online-Fahrzeugidentifikation
3. Bluetooth- und USB-C-Transport
4. Adapter-Erkennung und Kompatibilitätsbericht
5. Standard-OBD-II-Lesezugriff und Motor-Live-Daten
6. Gesamtscan und lesende Steuergeräteinformationen
7. Dashboard, Fehlerhistorie und KI-Fehlererklärungen
8. Fahrzeug- und Bauteilgrafiken
9. Toyota-Hybrid-Modul
10. Codierinformationen ausschließlich lesend katalogisieren
11. Berichte, Export und weitere Hersteller

## 16. Abnahmekriterien für Version 1

- Fahrzeugprofil über HSN/TSN anlegen und überprüfen
- Adapter über unterstütztes Bluetooth oder USB-C verbinden
- Adaptererkennung und getestete Fähigkeiten nachvollziehbar anzeigen
- Diagnoseabfragen bleiben lesend
- Live-Daten mit korrekten Einheiten und Herkunft anzeigen
- Fehler verständlich erklären und Fakten von Vermutungen trennen
- Grafische Fehlerpositionen nur bei verlässlicher Zuordnung anzeigen
- Codiermöglichkeiten – soweit unterstützt – auslesen und auflisten
- Keine Codierungen schreiben
- Keine Steuergeräteprogrammierung und keine Firmware-Updates
- Nicht unterstützte Funktionen transparent ausweisen

---

**Leitsatz:** AZE OBD soll Fahrzeugdiagnose mit KI verständlich machen – Adapter erkennen, Fahrzeuge korrekt identifizieren, Fehler und Live-Daten erklären und Codiermöglichkeiten sichtbar machen. In Version 1 bleibt die Kommunikation mit den Steuergeräten strikt lesend.