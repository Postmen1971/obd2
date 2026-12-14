package de.aze.obd.core.obd

import de.aze.obd.core.elm.ObdResponse
import de.aze.obd.core.elm.ResponseStatus

enum class PidCategory(val label: String) {
    ENGINE("Motor"),
    TEMPERATURE("Temperaturen"),
    ELECTRICAL("Elektrik"),
    MIXTURE("Gemisch"),
    HYBRID("Hybrid"),
}

/**
 * Genormter OBD-II-Messwert (SAE J1979, Modus 01).
 * Formeln gelten für alle Fahrzeuge, die den PID melden.
 */
data class PidDef(
    val pid: Int,
    val key: String,
    val name: String,
    val unit: String,
    val bytes: Int,
    val category: PidCategory,
    val decimals: Int,
    val min: Double,
    val max: Double,
    val decode: (IntArray) -> Double,
) {
    val command: String get() = "01%02X".format(pid)
    val source: String get() = "OBD-II Modus 01, PID 0x%02X (SAE J1979)".format(pid)
}

object Pids {
    val all: List<PidDef> = listOf(
        PidDef(0x0C, "rpm", "Motordrehzahl", "U/min", 2, PidCategory.ENGINE, 0, 0.0, 8000.0) { (it[0] * 256 + it[1]) / 4.0 },
        PidDef(0x0D, "speed", "Geschwindigkeit", "km/h", 1, PidCategory.ENGINE, 0, 0.0, 220.0) { it[0].toDouble() },
        PidDef(0x04, "load", "Motorlast (berechnet)", "%", 1, PidCategory.ENGINE, 0, 0.0, 100.0) { it[0] * 100.0 / 255.0 },
        PidDef(0x11, "throttle", "Drosselklappe", "%", 1, PidCategory.ENGINE, 0, 0.0, 100.0) { it[0] * 100.0 / 255.0 },
        PidDef(0x0E, "timing", "Zündzeitpunkt", "° v. OT", 1, PidCategory.ENGINE, 1, -64.0, 64.0) { it[0] / 2.0 - 64.0 },
        PidDef(0x10, "maf", "Luftmasse", "g/s", 2, PidCategory.MIXTURE, 1, 0.0, 200.0) { (it[0] * 256 + it[1]) / 100.0 },
        PidDef(0x0B, "map", "Saugrohrdruck", "kPa", 1, PidCategory.MIXTURE, 0, 0.0, 255.0) { it[0].toDouble() },
        PidDef(0x06, "stft1", "Kurzzeit-Korrektur Bank 1", "%", 1, PidCategory.MIXTURE, 1, -100.0, 100.0) { it[0] / 1.28 - 100.0 },
        PidDef(0x07, "ltft1", "Langzeit-Korrektur Bank 1", "%", 1, PidCategory.MIXTURE, 1, -100.0, 100.0) { it[0] / 1.28 - 100.0 },
        PidDef(0x05, "coolant", "Kühlmitteltemperatur", "°C", 1, PidCategory.TEMPERATURE, 0, -40.0, 130.0) { it[0] - 40.0 },
        PidDef(0x0F, "iat", "Ansauglufttemperatur", "°C", 1, PidCategory.TEMPERATURE, 0, -40.0, 80.0) { it[0] - 40.0 },
        PidDef(0x46, "ambient", "Außentemperatur", "°C", 1, PidCategory.TEMPERATURE, 0, -40.0, 60.0) { it[0] - 40.0 },
        PidDef(0x42, "voltage", "Steuergerätespannung", "V", 2, PidCategory.ELECTRICAL, 2, 0.0, 18.0) { (it[0] * 256 + it[1]) / 1000.0 },
        PidDef(0x2F, "fuel", "Tankfüllstand", "%", 1, PidCategory.ENGINE, 0, 0.0, 100.0) { it[0] * 100.0 / 255.0 },
        PidDef(0x5B, "hvsoc", "Hybridbatterie Restkapazität", "%", 1, PidCategory.HYBRID, 0, 0.0, 100.0) { it[0] * 100.0 / 255.0 },
    )

    private val byKey = all.associateBy { it.key }
    private val byPid = all.associateBy { it.pid }

    fun byKey(key: String): PidDef? = byKey[key]
    fun byPid(pid: Int): PidDef? = byPid[pid]

    /** Wert aus einer Modus-01-Antwort lesen. Bei mehreren Steuergeräten zählt die erste gültige Antwort. */
    fun decode(def: PidDef, response: ObdResponse): Double? {
        if (response.status != ResponseStatus.OK) return null
        for (frame in response.frames) {
            if (frame.size >= 2 + def.bytes && frame[0] == 0x41 && frame[1] == def.pid) {
                return def.decode(frame.copyOfRange(2, 2 + def.bytes))
            }
        }
        return null
    }

    /**
     * Auswertung der Bitmasken-PIDs 0x00, 0x20, 0x40 … – liefert die vom
     * Fahrzeug gemeldeten PIDs.
     */
    fun decodeSupported(base: Int, response: ObdResponse): Set<Int> {
        val result = mutableSetOf<Int>()
        for (frame in response.frames) {
            if (frame.size >= 6 && frame[0] == 0x41 && frame[1] == base) {
                for (i in 0 until 32) {
                    val byte = frame[2 + i / 8]
                    if ((byte and (0x80 shr (i % 8))) != 0) result += base + i + 1
                }
            }
        }
        return result
    }
}
