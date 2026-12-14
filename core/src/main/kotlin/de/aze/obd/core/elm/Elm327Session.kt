package de.aze.obd.core.elm

import de.aze.obd.core.guard.ClearDtcPermit
import de.aze.obd.core.guard.GuardDecision
import de.aze.obd.core.guard.ReadOnlyGuard
import de.aze.obd.core.guard.WriteBlockedException
import de.aze.obd.core.transport.Transport

data class AdapterInfo(
    val identification: String,
    val protocol: String,
    val protocolNumber: String,
    val batteryVoltage: String?,
) {
    /** CAN-Protokolle 6–9 (ISO 15765-4). */
    val isCan: Boolean
        get() = protocolNumber.trimStart('A').let { it in setOf("6", "7", "8", "9") }
}

enum class ResponseStatus { OK, NO_DATA, ERROR }

data class ObdResponse(val command: String, val raw: String, val status: ResponseStatus, val message: String? = null) {
    val frames: List<IntArray> by lazy { if (status == ResponseStatus.OK) HexFrames.parse(raw) else emptyList() }
}

/**
 * Sitzung mit einem ELM327-kompatiblen Adapter.
 *
 * Jeder Befehl läuft durch den [ReadOnlyGuard] und wird im [CommandLog]
 * protokolliert – auch blockierte Befehle.
 */
class Elm327Session(
    val transport: Transport,
    val log: CommandLog = CommandLog(),
) {
    var adapterInfo: AdapterInfo? = null
        private set

    val isSimulated: Boolean get() = transport.isSimulated

    fun initialize(): AdapterInfo {
        transport.open()
        val ident = cleanText(send("ATZ", 4000).raw)
        send("ATE0")
        send("ATL0")
        send("ATS1")
        send("ATH0")
        send("ATAT1")
        send("ATSP0")
        // Erste Anfrage startet die automatische Protokollsuche.
        val probe = send("0100", 10_000)
        if (probe.status == ResponseStatus.ERROR) {
            throw IllegalStateException(
                "Keine Verbindung zum Fahrzeug: ${probe.message ?: "unbekannter Fehler"}. " +
                    "Zündung eingeschaltet?",
            )
        }
        val protocolNumber = cleanText(send("ATDPN").raw)
        val protocol = cleanText(send("ATDP").raw)
        val voltage = cleanText(send("ATRV").raw).takeIf { it.isNotBlank() && it != "?" }
        val info = AdapterInfo(
            identification = ident.lines().lastOrNull { it.isNotBlank() } ?: ident,
            protocol = protocol,
            protocolNumber = protocolNumber,
            batteryVoltage = voltage,
        )
        adapterInfo = info
        return info
    }

    /** Sendet einen freigegebenen Lesebefehl. */
    fun send(command: String, timeoutMs: Long = 2500): ObdResponse = sendInternal(command, timeoutMs, null)

    /** Nur für den abgesicherten Löschablauf im Kern-Modul. */
    internal fun sendWithPermit(command: String, permit: ClearDtcPermit, timeoutMs: Long = 5000): ObdResponse =
        sendInternal(command, timeoutMs, permit)

    private fun sendInternal(command: String, timeoutMs: Long, permit: ClearDtcPermit?): ObdResponse {
        when (val decision = ReadOnlyGuard.check(command, permit)) {
            is GuardDecision.Blocked -> {
                log.add(command, blocked = true, note = decision.reason)
                throw WriteBlockedException(command, decision.reason)
            }
            GuardDecision.Allowed -> Unit
        }
        val raw = transport.exchange(command, timeoutMs)
        val response = classify(command, raw)
        log.add(command, blocked = false, note = response.message ?: response.status.name)
        return response
    }

    private fun classify(command: String, raw: String): ObdResponse {
        val text = cleanText(raw)
        val upper = text.uppercase()
        val errors = listOf(
            "UNABLE TO CONNECT", "CAN ERROR", "BUS ERROR", "BUS INIT: ...ERROR", "BUFFER FULL",
            "FB ERROR", "DATA ERROR", "STOPPED", "LV RESET", "ACT ALERT", "ERR",
        )
        return when {
            upper.contains("NO DATA") -> ObdResponse(command, text, ResponseStatus.NO_DATA, "Keine Daten")
            upper.trim() == "?" -> ObdResponse(command, text, ResponseStatus.ERROR, "Befehl vom Adapter nicht verstanden")
            errors.any { upper.contains(it) } ->
                ObdResponse(command, text, ResponseStatus.ERROR, errors.first { upper.contains(it) })
            else -> ObdResponse(command, text, ResponseStatus.OK)
        }
    }

    fun close() = transport.close()

    companion object {
        fun cleanText(raw: String): String = raw
            .replace(">", "")
            .replace("SEARCHING...", "")
            .replace("BUS INIT: ...OK", "")
            .replace("\r", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}

/** Protokoll aller gesendeten Befehle (Pflichtenheft: Leseabfragen werden protokolliert). */
class CommandLog(private val capacity: Int = 500) {
    data class Entry(val timeMs: Long, val command: String, val blocked: Boolean, val note: String)

    private val entries = ArrayDeque<Entry>()

    @Synchronized
    fun add(command: String, blocked: Boolean, note: String) {
        if (entries.size >= capacity) entries.removeFirst()
        entries.addLast(Entry(System.currentTimeMillis(), command, blocked, note))
    }

    @Synchronized
    fun snapshot(): List<Entry> = entries.toList()
}
