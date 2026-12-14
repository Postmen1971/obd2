package de.aze.obd.app.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import de.aze.obd.core.transport.Transport
import de.aze.obd.core.transport.TransportException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Bluetooth Classic (Serial Port Profile) – das nutzen die meisten ELM327-,
 * OBDLink- und vLinker-Adapter. Der Adapter muss vorher in den
 * Android-Bluetooth-Einstellungen gekoppelt sein.
 */
@SuppressLint("MissingPermission") // Berechtigung wird vor dem Verbinden in der Oberfläche geprüft
class BluetoothClassicTransport(
    private val adapter: BluetoothAdapter,
    private val device: BluetoothDevice,
) : Transport {

    override val name: String = device.name ?: device.address
    override val isSimulated: Boolean = false

    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override fun open() {
        adapter.cancelDiscovery()
        val s = try {
            device.createRfcommSocketToServiceRecord(SPP_UUID).also { it.connect() }
        } catch (first: IOException) {
            // Manche günstigen Adapter funktionieren nur ohne Verschlüsselung.
            try {
                device.createInsecureRfcommSocketToServiceRecord(SPP_UUID).also { it.connect() }
            } catch (second: IOException) {
                throw TransportException("Verbindung zu $name fehlgeschlagen. Adapter eingesteckt und Zündung an?", second)
            }
        }
        socket = s
        input = s.inputStream
        output = s.outputStream
    }

    override fun exchange(line: String, timeoutMs: Long): String {
        val inp = input ?: throw TransportException("Nicht verbunden")
        val out = output ?: throw TransportException("Nicht verbunden")
        try {
            while (inp.available() > 0) inp.read() // alte Reste verwerfen
            out.write((line + "\r").toByteArray(Charsets.US_ASCII))
            out.flush()
            val sb = StringBuilder()
            val deadline = System.currentTimeMillis() + timeoutMs
            while (true) {
                if (inp.available() > 0) {
                    val b = inp.read()
                    if (b < 0) throw TransportException("Verbindung getrennt")
                    if (b == '>'.code) break
                    if (b != 0) sb.append(b.toChar())
                } else {
                    if (System.currentTimeMillis() > deadline) {
                        throw TransportException("Zeitüberschreitung bei \"$line\"")
                    }
                    Thread.sleep(5)
                }
            }
            return sb.toString()
        } catch (e: IOException) {
            throw TransportException("Verbindung zu $name unterbrochen", e)
        }
    }

    override fun close() {
        try {
            socket?.close()
        } catch (_: IOException) {
        }
        socket = null
        input = null
        output = null
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
