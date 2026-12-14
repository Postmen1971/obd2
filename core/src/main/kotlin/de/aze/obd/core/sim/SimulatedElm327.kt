package de.aze.obd.core.sim

import de.aze.obd.core.transport.Transport
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Demo-Modus: simuliert einen ELM327-Adapter an einem Hybridfahrzeug
 * (CAN 11 bit / 500 kbit). Antwortet wie ein echter Adapter, damit der
 * gesamte Code – Parser, Schreibsperre, Analyse – genauso läuft wie im Auto.
 *
 * Eingebaute Demo-Befunde:
 * - P0171 (zu mager) gespeichert, passend zur erhöhten Langzeitkorrektur
 * - P0136 (Lambdasonde nach Kat) gespeichert – kommt nach dem Löschen wieder (echter Defekt)
 * - P0303 ausstehend, passend zu erhöhten Aussetzern auf Zylinder 3
 * - Hybridbatterie: Block 9 schwächer als die anderen
 *
 * Fahrzustand: Mit [ignitionOnly] = true steht das Auto mit Zündung an
 * (für das Fehlerlöschen); sonst fährt es einen Zyklus.
 */
class SimulatedElm327(
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: Random = Random(42),
) : Transport {

    override val name: String = "Demo-Adapter (ELM327 v1.5, simuliert)"
    override val isSimulated: Boolean = true

    @Volatile
    var ignitionOnly: Boolean = false

    private var start = 0L
    private var open = false
    private var clearedAt: Long? = null

    private val supported = setOf(
        0x01, 0x04, 0x05, 0x06, 0x07, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x11,
        0x1C, 0x1F, 0x20, 0x21, 0x2F, 0x40, 0x42, 0x46, 0x5B,
    )

    override fun open() {
        start = clock()
        open = true
    }

    override fun close() {
        open = false
    }

    private val t: Double get() = (clock() - start) / 1000.0

    // ------------------------------------------------------------------ Fahrzeugmodell

    private fun speed(): Double {
        if (ignitionOnly || t < 30) return 0.0
        return max(0.0, 55 + 45 * sin(2 * PI * (t - 30) / 120.0))
    }

    private fun rpm(): Double {
        if (ignitionOnly) return 0.0
        val v = speed()
        val base = if (v < 3) (if (t < 90) 1150.0 else 950.0) else 1200 + v * 20
        return base + random.nextDouble(-25.0, 25.0)
    }

    private fun coolant(): Double = min(90.0, 18 + t * 0.25) + random.nextDouble(-0.3, 0.3)
    private fun load(): Double = if (rpm() < 1) 0.0 else 18 + speed() * 0.45 + random.nextDouble(-2.0, 2.0)
    private fun ltft(): Double = if (coolant() < 70) 2.0 else 17.2
    private fun stft(): Double = random.nextDouble(-3.0, 3.5)
    private fun voltage(): Double = if (ignitionOnly) 12.45 else 14.05 + random.nextDouble(-0.08, 0.08)

    /** Simulierte Blockspannungen der Hybridbatterie (nur Demo – echte Toyota-Werte folgen im Hybrid-Modul). */
    fun hybridBlockVoltages(): List<Double> = List(14) { i ->
        val base = 15.6 + random.nextDouble(-0.04, 0.04)
        if (i == 8) base - 0.42 else base
    }

    // ------------------------------------------------------------------ Protokoll

    override fun exchange(line: String, timeoutMs: Long): String {
        check(open) { "Demo-Adapter nicht geöffnet" }
        val cmd = line.uppercase().replace(" ", "")
        return when {
            cmd == "ATZ" || cmd == "ATWS" -> "\r\rELM327 v1.5\r\r"
            cmd == "ATI" -> "ELM327 v1.5\r\r"
            cmd == "ATRV" -> "%.1fV\r\r".format(java.util.Locale.US, if (ignitionOnly) 12.4 else 14.1)
            cmd == "ATDPN" -> "A6\r\r"
            cmd == "ATDP" -> "AUTO, ISO 15765-4 (CAN 11/500)\r\r"
            cmd.startsWith("AT") || cmd.startsWith("ST") -> "OK\r\r"
            cmd.startsWith("01") && cmd.length == 4 -> mode01(cmd.substring(2).toInt(16))
            cmd == "03" -> dtcResponse(0x43, storedCodes())
            cmd == "07" -> dtcResponse(0x47, pendingCodes())
            cmd == "0A" -> dtcResponse(0x4A, if (clearedAt == null) listOf(0x0171) else emptyList())
            cmd == "04" -> { clearedAt = clock(); "44\r\r" }
            cmd == "06A0" -> frame(listOf(0x46, 0xA0, 0x78, 0x00, 0x00, 0x00))
            cmd.startsWith("06") && cmd.length == 4 -> mode06(cmd.substring(2).toInt(16))
            else -> "NO DATA\r\r"
        }
    }

    private fun storedCodes(): List<Int> {
        val cleared = clearedAt ?: return listOf(0x0171, 0x0136)
        // P0136 ist ein echter Stromkreisfehler – er ist kurz nach dem Löschen wieder da.
        return if (clock() - cleared >= 1500) listOf(0x0136) else emptyList()
    }

    private fun pendingCodes(): List<Int> = if (clearedAt == null) listOf(0x0303) else emptyList()

    private fun mode01(pid: Int): String {
        if (pid % 0x20 == 0) {
            val bits = IntArray(4)
            for (i in 1..32) if ((pid + i) in supported) bits[(i - 1) / 8] = bits[(i - 1) / 8] or (0x80 shr ((i - 1) % 8))
            return frame(listOf(0x41, pid) + bits.toList())
        }
        if (pid !in supported) return "NO DATA\r\r"
        val data: List<Int> = when (pid) {
            0x01 -> {
                val count = storedCodes().size
                val milOn = count > 0
                // Funkenzündung; Zündaussetzer/Kraftstoff/Bauteile unterstützt.
                // Kat, EVAP, Lambdasonde, Sondenheizung unterstützt; nach dem Löschen unvollständig.
                val incomplete = if (clearedAt != null) 0x65 else 0x04
                listOf((if (milOn) 0x80 else 0) or count, 0x07, 0x65, incomplete)
            }
            0x04 -> listOf(pct(load()))
            0x05 -> listOf((coolant() + 40).roundToInt())
            0x06 -> listOf(trim(stft()))
            0x07 -> listOf(trim(ltft()))
            0x0B -> listOf((32 + load() * 0.6).roundToInt())
            0x0C -> (rpm() * 4).roundToInt().let { listOf(it / 256, it % 256) }
            0x0D -> listOf(speed().roundToInt())
            0x0E -> listOf(((if (rpm() < 1) 0.0 else 12 + speed() * 0.1) + 64).times(2).roundToInt())
            0x0F -> listOf((19 + random.nextDouble(-0.5, 0.5) + 40).roundToInt())
            0x10 -> ((rpm() * load() / 1000.0 * 0.12) * 100).roundToInt().let { listOf(it / 256, it % 256) }
            0x11 -> listOf(pct(if (rpm() < 1) 0.0 else 14 + speed() * 0.3))
            0x1C -> listOf(0x06) // EOBD
            0x1F -> (t.toInt()).let { listOf(it / 256 % 256, it % 256) }
            0x21 -> listOf(0, 0)
            0x2F -> listOf(pct(63.0))
            0x42 -> (voltage() * 1000).roundToInt().let { listOf(it / 256, it % 256) }
            0x46 -> listOf(8 + 40)
            0x5B -> listOf(pct(58 + 6 * sin(t / 25.0)))
            else -> return "NO DATA\r\r"
        }
        return frame(listOf(0x41, pid) + data)
    }

    private fun mode06(mid: Int): String {
        val cyl = mid - 0xA1
        if (cyl !in 1..4) return "NO DATA\r\r"
        val current = if (cyl == 3 && clearedAt == null) 18 else random.nextInt(0, 2)
        val avg = if (cyl == 3) 11 else 0
        fun record(tid: Int, value: Int) = listOf(mid, tid, 0x24, value / 256, value % 256, 0, 0, 0xFF, 0xFF)
        return frame(listOf(0x46) + record(0x0B, avg) + record(0x0C, current))
    }

    private fun dtcResponse(service: Int, codes: List<Int>): String {
        if (codes.isEmpty()) return frame(listOf(service, 0))
        val bytes = mutableListOf(service, codes.size)
        codes.forEach { bytes += it / 256; bytes += it % 256 }
        return frame(bytes)
    }

    private fun pct(v: Double) = (v.coerceIn(0.0, 100.0) * 255 / 100).roundToInt()
    private fun trim(v: Double) = ((v + 100) * 1.28).roundToInt().coerceIn(0, 255)

    /** Formatiert wie ELM327 mit Leerzeichen; über 7 Bytes als ISO-TP-Mehrfachrahmen. */
    private fun frame(bytes: List<Int>): String {
        fun hex(list: List<Int>) = list.joinToString(" ") { "%02X".format(it) }
        if (bytes.size <= 7) return hex(bytes) + " \r\r"
        val sb = StringBuilder("%03X\r".format(bytes.size))
        sb.append("0: ").append(hex(bytes.take(6))).append(" \r")
        var index = 1
        var pos = 6
        while (pos < bytes.size) {
            val chunk = bytes.subList(pos, min(pos + 7, bytes.size)).toMutableList()
            while (chunk.size < 7) chunk += 0x00 // Auffüllbytes wie beim echten CAN-Rahmen
            sb.append("%X: ".format(index % 16)).append(hex(chunk)).append(" \r")
            pos += 7
            index++
        }
        return sb.append("\r").toString()
    }
}
