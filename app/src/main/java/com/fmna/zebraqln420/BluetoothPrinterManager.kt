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
    private val session = PrinterConnectionSession()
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
        .map { PrinterDevice(it.name ?: "Bluetooth Yazıcı", it.address, it) }
        .sortedBy { if (it.name.contains("zebra", true) || it.name.contains("qln", true)) 0 else 1 }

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
        val settings = settingsFor(connectedAddress)
        executor.execute {
            val result = runCatching {
                session.print(settings.printCommands(zpl).toByteArray(Charsets.UTF_8))
            }
            main.post { callback(result) }
        }
    }

    /** Connect + write is serialized as one job; never replay a failed write. */
    @SuppressLint("MissingPermission")
    internal fun printTo(printer: PrinterDevice, zpl: String,
        settings: PrinterSettings = settingsFor(printer.address), callback: (Result<Unit>) -> Unit) {
        runCatching { settings.printCommands(zpl) }
            .onSuccess { sendTo(printer, it, callback) }
            .onFailure { callback(Result.failure(it)) }
    }

    internal fun settingsFor(address: String? = selectedAddress): PrinterSettings = profiles.get(address)

    internal fun configure(printer: PrinterDevice, settings: PrinterSettings, callback: (Result<Unit>) -> Unit) {
        // New jobs must see the requested profile even during a slow Bluetooth reconnect.
        val attempt = profiles.begin(printer.address, settings)
        val complete: (Result<Unit>) -> Unit = { result ->
            profiles.finish(attempt, result.isSuccess)
            callback(result)
        }
        try {
            executor.execute {
                val result = runCatching {
                    session.configureTo(printer.address, settings) { createConnection(printer) }
                    preferences.edit().putString("last_address", printer.address).apply()
                }
                main.post { complete(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { complete(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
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
    internal fun calibrate(printer: PrinterDevice, media: MediaTracking, callback: (Result<PrinterCalibrationResult>) -> Unit) {
        val settings = settingsFor(printer.address).copy(media = media)
        val attempt = profiles.begin(printer.address, settings)
        val complete: (Result<PrinterCalibrationResult>) -> Unit = { result ->
            profiles.finish(attempt, result.isSuccess)
            callback(result)
        }
        try {
            executor.execute {
                val result = runCatching {
                    session.calibrateTo(printer.address, settings, { createConnection(printer) })
                        .also { preferences.edit().putString("last_address", printer.address).apply() }
                }
                main.post { complete(result) }
            }
        } catch (error: java.util.concurrent.RejectedExecutionException) {
            main.post { complete(Result.failure(IllegalStateException("Yazıcı bağlantısı kapatıldı.", error))) }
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

    private fun sendTo(printer: PrinterDevice, zpl: String, callback: (Result<Unit>) -> Unit) {
        try {
            executor.execute {
                val result = runCatching {
                    session.printTo(printer.address, zpl.toByteArray(Charsets.UTF_8)) { createConnection(printer) }
                    preferences.edit().putString("last_address", printer.address).apply()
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
