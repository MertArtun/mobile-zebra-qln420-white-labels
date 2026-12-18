package com.fmna.zebraqln420

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class PrinterDevice(val name: String, val address: String, internal val device: BluetoothDevice)

class BluetoothPrinterManager(context: Context) {
    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val preferences = context.getSharedPreferences("fmna_printer", Context.MODE_PRIVATE)
    private val settingsStore = PrinterSettingsStore(context)
    private val profiles = PrinterProfiles(settingsStore::load, settingsStore::save)
    private val executor = Executors.newSingleThreadExecutor()
    private val watchdog = Executors.newSingleThreadScheduledExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val rollTest = context.packageName.endsWith(".rolltest")
    private var localNumbers = emptyMap<String, Int>()
    private var importedNumbers = ZebraNumbers.decode(preferences.getString("zebra_numbers", "").orEmpty()).orEmpty()
    private var numbers = importedNumbers

    internal fun updateLocalNumbers(assigned: Map<String, Int>): Boolean {
        localNumbers = assigned
        val previous = numbers
        numbers = ZebraNumbers.combine(localNumbers, importedNumbers)
        return numbers != previous
    }

    internal fun importNumbers(directory: Map<String, Int>) {
        preferences.edit().putString("zebra_numbers", ZebraNumbers.encode(directory)).apply()
        importedNumbers = directory
        numbers = ZebraNumbers.combine(localNumbers, importedNumbers)
    }

    private val session = if (rollTest) PrinterConnectionSession { Thread.sleep(1200) } else PrinterConnectionSession()
    private val gapBackups = context.getSharedPreferences("roll_gap_backups", Context.MODE_PRIVATE)
    val connectedAddress: String?
        get() = session.connectedAddress

    // Keep the selected device separate from the live socket and completed jobs.
    // last_address preserves the user's printer when upgrading an existing install.
    val selectedAddress: String?
        get() = preferences.getString("selected_address", null)
            ?: preferences.getString("last_address", null)

    fun rememberSelection(printer: PrinterDevice) {
        preferences.edit().putString("selected_address", printer.address).apply()
    }

    fun preferredDeviceIndex(devices: List<PrinterDevice>): Int =
        PrinterSelection.preferredIndex(devices.map { it.address }, selectedAddress, connectedAddress)

    fun isAvailable() = adapter != null
    fun isEnabled() = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<PrinterDevice> = adapter?.bondedDevices.orEmpty()
        .map { PrinterDevice(ZebraNumbers.displayName(numbers, it.address, it.name), it.address, it) }
        .sortedBy { numbers[it.address.uppercase()] ?:
            if (it.name.contains("zebra", true) || it.name.contains("qln", true)) 100 else 101 }

    @SuppressLint("MissingPermission")
    fun connect(printer: PrinterDevice, callback: (Result<Unit>) -> Unit) {
        executor.execute {
            val result = runCatching {
                // Explicit Connect remains a way to replace a stale Bluetooth connection.
                session.connect(printer.address, forceFresh = true) { createConnection(printer) }
                preferences.edit().putString("last_address", printer.address).apply()
            }
            main.post { callback(result) }
        }
    }

    fun reconnectLast(callback: (Result<Unit>) -> Unit) {
        val address = selectedAddress
        val printer = pairedDevices().firstOrNull { it.address == address }
        if (printer == null) callback(Result.failure(IllegalStateException("Kayıtlı yazıcı bulunamadı.")))
        else connect(printer, callback)
    }

    fun print(zpl: String, callback: (Result<Unit>) -> Unit) {
        executor.execute {
            val result = runCatching {
                val settings = profiles.forPrint(connectedAddress)
                session.print(settings.printCommands(zpl).toByteArray(Charsets.UTF_8))
            }
            main.post { callback(result) }
        }
    }

    /** Connect + write is serialized as one job; never replay a failed write. */
    @SuppressLint("MissingPermission")
    internal fun printTo(printer: PrinterDevice, zpl: String,
        settings: PrinterSettings? = null, callback: (Result<Unit>) -> Unit) {
        try {
            executor.execute {
                val result = runCatching {
                    val printSettings = profiles.forPrint(printer.address, settings)
                    val bytes = printSettings.printCommands(zpl).toByteArray(Charsets.UTF_8)
                    session.printTo(printer.address, bytes) { createConnection(printer) }
                    preferences.edit().putString("last_address", printer.address).apply()
                }
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { callback(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
        }
    }

    internal fun hasPendingGap(address: String) = rollTest && gapBackups.contains(address)

    internal fun pendingGap(printer: PrinterDevice): Int? =
        if (hasPendingGap(printer.address)) gapBackups.getInt(printer.address, 0) else null

    internal fun savedGapOriginal(printer: PrinterDevice): Int? =
        if (rollTest) gapBackups.getInt("undo:" + printer.address, 0).takeIf { it != 0 } else null

    private fun storeThreshold(key: String, value: Int?): Boolean {
        val editor = gapBackups.edit()
        if (value == null) editor.remove(key) else editor.putInt(key, value)
        // The backup must be on disk before any printer setting changes.
        return editor.commit()
    }

    private fun gapTrial(printer: PrinterDevice) = GapThresholdTrial(
        session, printer.address, { createConnection(printer) }, { pendingGap(printer) },
        { savedGapOriginal(printer) }, { storeThreshold("undo:" + printer.address, it) },
        { storeThreshold(printer.address, it) }
    )

    internal fun startGapTrial(printer: PrinterDevice, test: RollDiagnostic, guided: Boolean = false,
        callback: (Result<PrinterReadout>) -> Unit) =
        rollJob(callback) { gapTrial(printer).start(test, guided) }

    internal fun saveGap(printer: PrinterDevice, approval: GapThresholdTrial.Approval, callback: (Result<Unit>) -> Unit) =
        rollJob(callback) { gapTrial(printer).save(approval) }

    internal fun undoGap(printer: PrinterDevice, callback: (Result<Int>) -> Unit) =
        rollJob(callback) { gapTrial(printer).undo() }

    internal fun restoreGap(printer: PrinterDevice, callback: (Result<Int>) -> Unit) =
        rollJob(callback) { gapTrial(printer).restore() }

    /** Only predefined ROLL jobs can bypass the normal length and media settings. */
    internal fun runRollDiagnostic(printer: PrinterDevice, test: RollDiagnostic, callback: (Result<Unit>) -> Unit) =
        rollJob(callback) {
            check(!test.gapTrial && pendingGap(printer) == null)
            val bytes = test.commands().toByteArray(Charsets.US_ASCII)
            session.printTo(printer.address, bytes) { createConnection(printer) }
        }

    private fun <T> rollJob(callback: (Result<T>) -> Unit, action: () -> T) {
        check(rollTest)
        try {
            executor.execute {
                val result = runCatching(action)
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { callback(Result.failure(error)) }
        }
    }

    internal fun settingsFor(address: String? = selectedAddress): PrinterSettings = profiles.get(address)

    internal fun configure(printer: PrinterDevice, settings: PrinterSettings, callback: (Result<Unit>) -> Unit) {
        // New jobs must see the requested profile even during a slow Bluetooth reconnect.
        val attempt = profiles.begin(printer.address, settings.preserveCalibrationFrom(settingsFor(printer.address)))
        try {
            executor.execute {
                val result = runCatching {
                    val applied = settings.preserveCalibrationFrom(profiles.getApplied(printer.address))
                    session.configureTo(printer.address, applied) { createConnection(printer) }
                    profiles.finish(attempt, true, applied)
                    preferences.edit().putString("last_address", printer.address).apply()
                }.onFailure { profiles.finish(attempt, false) }
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            profiles.finish(attempt, false)
            main.post { callback(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
        }
    }

    internal fun enableTearOff(printer: PrinterDevice, callback: (Result<Unit>) -> Unit) {
        try {
            executor.execute {
                val result = runCatching {
                    session.enableTearOffTo(printer.address) { createConnection(printer) }
                    preferences.edit().putString("last_address", printer.address).apply()
                }
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { callback(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
        }
    }

    /** Calibrates with the media type the user selected; the profile changes only after a saved measurement. */
    internal fun calibrate(printer: PrinterDevice, settings: PrinterSettings, callback: (Result<PrinterCalibrationResult>) -> Unit) {
        try {
            executor.execute {
                val result = runCatching {
                    session.calibrateTo(printer.address, settings, { createConnection(printer) })
                        .also {
                            profiles.saveCalibration(printer.address, settings, it.measuredDots)
                            preferences.edit().putString("last_address", printer.address).apply()
                        }
                }
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { callback(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
        }
    }

    internal fun readSettings(printer: PrinterDevice, names: List<String> = PrinterReadback.NAMES,
        callback: (Result<PrinterReadout>) -> Unit) {
        try {
            executor.execute {
                val result = runCatching {
                    session.readSettingsFrom(printer.address, names) { createConnection(printer) }
                }
                main.post { callback(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { callback(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
        }
    }

    fun shutdown() {
        session.shutdown()
        executor.shutdownNow()
        watchdog.shutdownNow()
    }

    fun disconnect() = executor.execute { session.disconnect() }

    internal fun releasePrinter(callback: (Result<Unit>) -> Unit) = rollJob(callback) { session.disconnect() }

    internal fun printNumber(printer: PrinterDevice, number: Int, callback: (Result<Unit>) -> Unit) =
        rollJob(callback) {
            check(pendingGap(printer) == null)
            val state = session.readSettingsFrom(printer.address, SetupPolicy.keys) { createConnection(printer) }
            check(SetupPolicy.inspect(state, false, false) == SetupPolicy.Status.RESTART)
            session.print(SetupPolicy.sticker(number).toByteArray(Charsets.US_ASCII))
        }

    @SuppressLint("MissingPermission")
    private fun createConnection(printer: PrinterDevice): PrinterConnectionSession.Connection {
        adapter?.cancelDiscovery()
        return SocketConnection(printer.device.createRfcommSocketToServiceRecord(SPP_UUID))
    }

    private inner class SocketConnection(private val target: BluetoothSocket) : PrinterConnectionSession.Connection {
        @Volatile private var output: OutputStream? = null

        override val isConnected: Boolean
            get() = output != null && target.isConnected

        @SuppressLint("MissingPermission")
        override fun connect() {
            val timeout = watchdog.schedule({ close() }, 15, TimeUnit.SECONDS)
            try {
                target.connect()
                output = target.outputStream
            } finally { timeout.cancel(false) }
        }

        override fun write(bytes: ByteArray) {
            val stream = output ?: throw IllegalStateException("Önce Zebra yazıcıya bağlanın.")
            val timeout = watchdog.schedule({ close() }, 60, TimeUnit.SECONDS)
            try {
                stream.write(bytes)
                stream.flush()
            } finally { timeout.cancel(false) }
        }

        override fun readSgdValue(timeoutSeconds: Long): String {
            val timeout = watchdog.schedule({ close() }, timeoutSeconds, TimeUnit.SECONDS)
            try {
                return PrinterLabelLength.readValue(target.inputStream)
            } finally { timeout.cancel(false) }
        }

        override fun close() {
            val stream = output
            output = null
            runCatching { target.close() }
            runCatching { stream?.close() }
        }
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
