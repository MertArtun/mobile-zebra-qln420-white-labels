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

data class PrinterDevice(val name: String, val address: String, internal val device: BluetoothDevice)

class BluetoothPrinterManager(context: Context) {
    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val preferences = context.getSharedPreferences("fmna_printer", Context.MODE_PRIVATE)
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var socket: BluetoothSocket? = null
    private var output: OutputStream? = null
    var connectedAddress: String? = null
        private set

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
                closeInternal()
                adapter?.cancelDiscovery()
                val newSocket = printer.device.createRfcommSocketToServiceRecord(SPP_UUID)
                newSocket.connect()
                socket = newSocket
                output = newSocket.outputStream
                connectedAddress = printer.address
                preferences.edit().putString("last_address", printer.address).apply()
            }
            main.post { callback(result) }
        }
    }

    fun reconnectLast(callback: (Result<Unit>) -> Unit) {
        val address = preferences.getString("last_address", null)
        val printer = pairedDevices().firstOrNull { it.address == address }
        if (printer == null) callback(Result.failure(IllegalStateException("Kayıtlı yazıcı bulunamadı.")))
        else connect(printer, callback)
    }

    fun print(zpl: String, callback: (Result<Unit>) -> Unit) {
        executor.execute {
            val result = runCatching {
                val stream = output ?: throw IllegalStateException("Önce Zebra yazıcıya bağlanın.")
                stream.write(zpl.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            main.post { callback(result) }
        }
    }

    fun disconnect() = executor.execute { closeInternal() }

    private fun closeInternal() {
        runCatching { output?.close() }
        runCatching { socket?.close() }
        output = null
        socket = null
        connectedAddress = null
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
