package de.aze.obd.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.aze.obd.BuildConfig
import de.aze.obd.app.transport.BluetoothClassicTransport
import de.aze.obd.app.update.ReleaseInfo
import de.aze.obd.app.update.Updater
import de.aze.obd.core.analysis.Finding
import de.aze.obd.core.analysis.LiveAnalyzer
import de.aze.obd.core.analysis.Sample
import de.aze.obd.core.diag.ClearDtcFlow
import de.aze.obd.core.diag.ClearPreconditions
import de.aze.obd.core.diag.ClearResult
import de.aze.obd.core.diag.DiagnosticService
import de.aze.obd.core.diag.DtcScan
import de.aze.obd.core.elm.AdapterInfo
import de.aze.obd.core.elm.CommandLog
import de.aze.obd.core.elm.Elm327Session
import de.aze.obd.core.obd.PidCategory
import de.aze.obd.core.obd.PidDef
import de.aze.obd.core.obd.Pids
import de.aze.obd.core.report.DiagnosisReport
import de.aze.obd.core.report.MeasurementRecorder
import de.aze.obd.core.sim.SimulatedElm327
import de.aze.obd.core.transport.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Screen(val label: String) { OVERVIEW("Übersicht"), LIVE("Live"), FAULTS("Fehler"), ANALYSIS("Analyse"), MORE("Mehr") }

sealed interface Connection {
    data object Disconnected : Connection
    data class Connecting(val message: String) : Connection
    data class Connected(val info: AdapterInfo, val adapterName: String) : Connection
    data class Failed(val message: String) : Connection
}

sealed interface ClearStep {
    data object None : ClearStep
    data object Checking : ClearStep
    data class NotReady(val pre: ClearPreconditions) : ClearStep
    data object Warning : ClearStep
    data object Running : ClearStep
    data class Done(val result: ClearResult, val reportFile: String) : ClearStep
    data class Failed(val message: String) : ClearStep
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

data class PairedDevice(val name: String, val address: String)

/** Wert-Historie für Diagramm und Min/Max. */
data class Series(val points: List<Pair<Long, Double>>, val min: Double, val max: Double)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx get() = getApplication<Application>()
    private val sessionLock = Mutex()
    private var session: Elm327Session? = null
    private var service: DiagnosticService? = null
    private var simulator: SimulatedElm327? = null
    private var pollJob: Job? = null
    private val analyzer = LiveAnalyzer()
    private var recorder: MeasurementRecorder? = null

    val updater = Updater(ctx)

    // ------------------------------------------------------------------ Zustand für die Oberfläche
    var screen by mutableStateOf(Screen.OVERVIEW)
    var connection by mutableStateOf<Connection>(Connection.Disconnected)
        private set
    var isDemo by mutableStateOf(false)
        private set
    var demoEngineRunning by mutableStateOf(true)
        private set

    val supported = mutableStateListOf<PidDef>()
    val liveValues = mutableStateMapOf<String, Double>()
    val history = mutableStateMapOf<String, Series>()
    val hiddenTiles = mutableStateListOf<String>()
    var category by mutableStateOf<PidCategory?>(null)
    var gaugeMode by mutableStateOf(false)
    var updateRateHz by mutableStateOf(0.0)
        private set

    var recording by mutableStateOf(false)
        private set
    var recordedSamples by mutableStateOf(0)
        private set
    val recordings = mutableStateListOf<File>()

    var dtcScan by mutableStateOf<DtcScan?>(null)
        private set
    var faultsBusy by mutableStateOf(false)
        private set
    var faultsError by mutableStateOf<String?>(null)
        private set
    var clearStep by mutableStateOf<ClearStep>(ClearStep.None)
        private set

    var findings by mutableStateOf<List<Finding>>(emptyList())
        private set
    var misfireFinding by mutableStateOf<Finding?>(null)
        private set
    var hybridFinding by mutableStateOf<Finding?>(null)
        private set
    var analysisBusy by mutableStateOf(false)
        private set

    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    val commandLog: List<CommandLog.Entry> get() = session?.log?.snapshot().orEmpty()

    init {
        refreshRecordings()
        if (updater.isSupported) checkForUpdate(silent = true)
    }

    // ------------------------------------------------------------------ Verbinden

    fun hasBluetoothPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<PairedDevice> {
        if (!hasBluetoothPermission()) return emptyList()
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return adapter.bondedDevices.orEmpty()
            .map { PairedDevice(it.name ?: it.address, it.address) }
            .sortedByDescending { d -> listOf("OBD", "ELM", "VLINK", "VGATE", "OBDLINK", "KONNWEI").any { d.name.uppercase().contains(it) } }
    }

    fun bluetoothEnabled(): Boolean =
        ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    fun connectDemo() {
        val sim = SimulatedElm327()
        simulator = sim
        demoEngineRunning = true
        connect(sim, demo = true)
    }

    @SuppressLint("MissingPermission")
    fun connectBluetooth(address: String) {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: run {
            connection = Connection.Failed("Dieses Gerät hat kein Bluetooth.")
            return
        }
        val device: BluetoothDevice = adapter.getRemoteDevice(address)
        simulator = null
        connect(BluetoothClassicTransport(adapter, device), demo = false)
    }

    private fun connect(transport: Transport, demo: Boolean) {
        disconnect()
        isDemo = demo
        connection = Connection.Connecting("Verbinde mit ${transport.name} …")
        viewModelScope.launch {
            try {
                val (s, info, pids) = withContext(Dispatchers.IO) {
                    sessionLock.withLock {
                        val s = Elm327Session(transport)
                        val info = s.initialize()
                        val svc = DiagnosticService(s)
                        val pids = svc.readSupportedPids()
                        Triple(s, info, pids)
                    }
                }
                session = s
                service = DiagnosticService(s)
                supported.clear()
                supported += Pids.all.filter { it.pid in pids }
                analyzer.reset()
                liveValues.clear()
                history.clear()
                dtcScan = null
                findings = emptyList()
                misfireFinding = null
                hybridFinding = if (demo) LiveAnalyzer.evaluateHybridBlocks(simulator!!.hybridBlockVoltages()) else null
                connection = Connection.Connected(info, transport.name)
                screen = Screen.OVERVIEW
                startPolling()
            } catch (e: Exception) {
                runCatching { transport.close() }
                connection = Connection.Failed(e.message ?: "Verbindung fehlgeschlagen")
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        if (recording) stopRecording()
        val s = session
        session = null
        service = null
        if (s != null) viewModelScope.launch(Dispatchers.IO) { runCatching { s.close() } }
        connection = Connection.Disconnected
        supported.clear()
        liveValues.clear()
    }

    /** Nur im Demo-Modus: Fahrzeug fahren lassen oder mit „Zündung an, Motor aus“ abstellen. */
    fun switchDemoEngine(running: Boolean) {
        simulator?.ignitionOnly = !running
        demoEngineRunning = running
    }

    // ------------------------------------------------------------------ Live-Daten

    private val analysisKeys = setOf("rpm", "speed", "coolant", "stft1", "ltft1", "voltage", "ambient")

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch(Dispatchers.IO) {
            var lastEval = 0L
            var lastCycleStart = 0L
            while (isActive) {
                val svc = service ?: break
                val shown = supported.filter { it.key !in hiddenTiles }.map { it.key }.toSet()
                val keys = shown + analysisKeys.filter { k -> supported.any { it.key == k } }
                val started = System.currentTimeMillis()
                val values = mutableMapOf<String, Double>()
                try {
                    sessionLock.withLock {
                        for (key in keys) {
                            val def = Pids.byKey(key) ?: continue
                            svc.readPid(def)?.let { values[key] = it }
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        connection = Connection.Failed("Verbindung verloren: ${e.message}")
                    }
                    break
                }
                val now = System.currentTimeMillis()
                analyzer.add(Sample(now, values))
                recorder?.add(now, values)
                val evaluate = now - lastEval > 2000
                val newFindings = if (evaluate) analyzer.evaluate() else null
                if (evaluate) lastEval = now
                val cycleMs = if (lastCycleStart == 0L) 0L else (started - lastCycleStart).coerceAtLeast(1)
                lastCycleStart = started
                withContext(Dispatchers.Main) {
                    liveValues.putAll(values)
                    for ((k, v) in values) {
                        val old = history[k]
                        val points = ((old?.points ?: emptyList()) + (now to v)).takeLast(MAX_POINTS)
                        history[k] = Series(points, minOf(old?.min ?: v, v), maxOf(old?.max ?: v, v))
                    }
                    newFindings?.let { findings = it }
                    recordedSamples = recorder?.size() ?: 0
                    updateRateHz = if (keys.isEmpty() || cycleMs == 0L) 0.0 else 1000.0 / cycleMs
                }
                // Simulator antwortet sofort – im Demo-Modus etwa wie ein echter Adapter takten.
                val minCycle = if (isDemo) 500L else 100L
                val wait = minCycle - (System.currentTimeMillis() - started)
                if (wait > 0) delay(wait)
            }
        }
    }

    fun resetMinMax(key: String) {
        history[key]?.let { s ->
            val last = s.points.lastOrNull()?.second ?: return
            history[key] = s.copy(min = last, max = last)
        }
    }

    fun toggleTile(key: String) {
        if (key in hiddenTiles) hiddenTiles.remove(key) else hiddenTiles.add(key)
    }

    fun startRecording() {
        recorder = MeasurementRecorder()
        recording = true
        recordedSamples = 0
    }

    fun stopRecording(): File? {
        val r = recorder ?: return null
        recorder = null
        recording = false
        if (r.size() == 0) return null
        val dir = File(ctx.filesDir, "recordings").apply { mkdirs() }
        val name = "Messfahrt_" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.GERMANY).format(Date()) +
            (if (isDemo) "_DEMO" else "") + ".csv"
        val file = File(dir, name)
        file.writeText(r.toCsv { key -> Pids.byKey(key)?.let { "${it.name} [${it.unit}]" } ?: key })
        refreshRecordings()
        return file
    }

    private fun refreshRecordings() {
        recordings.clear()
        File(ctx.filesDir, "recordings").listFiles()?.sortedByDescending { it.lastModified() }?.let { recordings += it }
    }

    fun deleteRecording(file: File) {
        file.delete()
        refreshRecordings()
    }

    fun shareIntent(file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Teilen",
        )
    }

    // ------------------------------------------------------------------ Fehler

    fun readFaults() {
        val svc = service ?: return
        faultsBusy = true
        faultsError = null
        viewModelScope.launch {
            try {
                dtcScan = withContext(Dispatchers.IO) { sessionLock.withLock { svc.readDtcs() } }
            } catch (e: Exception) {
                faultsError = e.message ?: "Fehler beim Auslesen"
            } finally {
                faultsBusy = false
            }
        }
    }

    /** Schritt 1: Vorbedingungen prüfen. */
    fun beginClear() {
        val svc = service ?: return
        if (dtcScan == null) {
            faultsError = "Bitte zuerst die Fehler auslesen."
            return
        }
        clearStep = ClearStep.Checking
        viewModelScope.launch {
            clearStep = try {
                val pre = withContext(Dispatchers.IO) { sessionLock.withLock { ClearDtcFlow(svc).checkPreconditions() } }
                if (pre.ok) ClearStep.Warning else ClearStep.NotReady(pre)
            } catch (e: Exception) {
                ClearStep.Failed(e.message ?: "Prüfung fehlgeschlagen")
            }
        }
    }

    /** Schritt 2: Bericht speichern, löschen, neu auslesen. */
    fun confirmClear() {
        val svc = service ?: return
        val before = dtcScan ?: return
        clearStep = ClearStep.Running
        val info = (connection as? Connection.Connected)?.info
        val live = liveValues.mapNotNull { (k, v) -> Pids.byKey(k)?.let { "${it.name}" to formatValue(it, v) } }.toMap()
        viewModelScope.launch {
            clearStep = try {
                val report = withContext(Dispatchers.IO) {
                    saveReport(DiagnosisReport.text(before, info, live, isDemo, BuildConfig.VERSION_NAME), "vor_Loeschen")
                }
                val result = withContext(Dispatchers.IO) {
                    sessionLock.withLock {
                        ClearDtcFlow(svc).execute(before, reportSaved = report.exists(), userConfirmed = true)
                    }
                }
                dtcScan = withContext(Dispatchers.IO) { sessionLock.withLock { svc.readDtcs() } }
                ClearStep.Done(result, report.name)
            } catch (e: Exception) {
                ClearStep.Failed(e.message ?: "Löschen fehlgeschlagen")
            }
        }
    }

    fun cancelClear() {
        clearStep = ClearStep.None
    }

    fun saveCurrentReport(): File? {
        val scan = dtcScan ?: return null
        val info = (connection as? Connection.Connected)?.info
        val live = liveValues.mapNotNull { (k, v) -> Pids.byKey(k)?.let { it.name to formatValue(it, v) } }.toMap()
        return saveReport(DiagnosisReport.text(scan, info, live, isDemo, BuildConfig.VERSION_NAME), "Diagnose")
    }

    private fun saveReport(text: String, label: String): File {
        val dir = File(ctx.filesDir, "reports").apply { mkdirs() }
        val name = "Bericht_${label}_" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.GERMANY).format(Date()) +
            (if (isDemo) "_DEMO" else "") + ".txt"
        return File(dir, name).apply { writeText(text) }
    }

    // ------------------------------------------------------------------ Analyse

    fun runMisfireCheck() {
        val svc = service ?: return
        analysisBusy = true
        viewModelScope.launch {
            try {
                val counts = withContext(Dispatchers.IO) { sessionLock.withLock { svc.readMisfireCounts() } }
                misfireFinding = LiveAnalyzer.evaluateMisfire(counts)
            } catch (e: Exception) {
                faultsError = e.message
            } finally {
                analysisBusy = false
            }
        }
    }

    fun refreshHybridBlocks() {
        simulator?.let { hybridFinding = LiveAnalyzer.evaluateHybridBlocks(it.hybridBlockVoltages()) }
    }

    // ------------------------------------------------------------------ Updates

    fun checkForUpdate(silent: Boolean = false) {
        if (!updater.isSupported) {
            if (!silent) updateState = UpdateState.Failed("Updates gibt es nur für die Release-Version, nicht für Test-Builds.")
            return
        }
        if (!silent) updateState = UpdateState.Checking
        viewModelScope.launch {
            updateState = try {
                updater.check()?.let { UpdateState.Available(it) } ?: if (silent) UpdateState.Idle else UpdateState.UpToDate
            } catch (e: Exception) {
                if (silent) UpdateState.Idle else UpdateState.Failed("Update-Prüfung fehlgeschlagen: ${e.message}")
            }
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        // Nie während einer Diagnose oder beim Fehlerlöschen.
        if (connection !is Connection.Disconnected && connection !is Connection.Failed) {
            updateState = UpdateState.Failed("Bitte zuerst die Verbindung zum Fahrzeug trennen.")
            return
        }
        updateState = UpdateState.Downloading(release, 0f)
        viewModelScope.launch {
            updateState = try {
                var lastPercent = -1
                val file = updater.download(release) { p ->
                    val percent = (p * 100).toInt()
                    if (percent != lastPercent) {
                        lastPercent = percent
                        viewModelScope.launch(Dispatchers.Main) {
                            if (updateState is UpdateState.Downloading) updateState = UpdateState.Downloading(release, p)
                        }
                    }
                }
                UpdateState.ReadyToInstall(file)
            } catch (e: Exception) {
                UpdateState.Failed("Download fehlgeschlagen: ${e.message}")
            }
        }
    }

    fun installUpdate(file: File) {
        if (!updater.canInstall()) {
            updater.openInstallPermissionSettings()
            return
        }
        updater.install(file)
    }

    fun dismissUpdate() {
        updateState = UpdateState.Idle
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }

    companion object {
        const val MAX_POINTS = 240

        fun formatValue(def: PidDef, value: Double): String =
            String.format(Locale.GERMANY, "%.${def.decimals}f", value) + " " + def.unit
    }
}
