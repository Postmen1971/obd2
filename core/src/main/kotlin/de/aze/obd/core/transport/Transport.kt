package de.aze.obd.core.transport

/**
 * Byte-Kanal zu einem OBD-Adapter (Bluetooth, USB oder Simulator).
 *
 * Bewusst blockierend: Die App ruft das auf einem Hintergrund-Thread auf.
 * Ein Transport kennt keine Diagnose-Logik und keine Schreibsperre – er darf
 * nur von [de.aze.obd.core.elm.Elm327Session] benutzt werden, die jede Zeile
 * vorher durch den [de.aze.obd.core.guard.ReadOnlyGuard] schickt.
 */
interface Transport : AutoCloseable {
    /** Anzeigename, z. B. "OBDLink LX" oder "Demo-Adapter". */
    val name: String

    /** true nur beim Demo-Simulator. Die App zeigt dann ein DEMO-Banner. */
    val isSimulated: Boolean

    fun open()

    /**
     * Sendet eine Befehlszeile (ohne CR) und liefert die Antwort bis zum
     * ELM-Prompt '>' – ohne den Prompt selbst.
     * @throws TransportException bei Verbindungsfehler oder Zeitüberschreitung
     */
    fun exchange(line: String, timeoutMs: Long): String

    override fun close()
}

class TransportException(message: String, cause: Throwable? = null) : Exception(message, cause)
