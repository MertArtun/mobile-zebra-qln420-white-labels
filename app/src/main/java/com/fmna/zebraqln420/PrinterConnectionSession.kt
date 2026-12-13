package com.fmna.zebraqln420

/** Calls are serialized by the printer executor, except shutdown which may interrupt a call. */
internal class PrinterConnectionSession(private val reconnectDelay: (() -> Unit)? = null) {
    interface Connection {
        val isConnected: Boolean
        fun connect()
        fun write(bytes: ByteArray)
        fun readSgdValue(timeoutSeconds: Long = 8): String
        fun close()
    }

    private data class Target(val address: String, val connection: Connection)

    private val lock = Any()
    @Volatile private var active: Target? = null
    private var stopped = false

    val connectedAddress: String?
        get() = active?.takeIf { it.connection.isConnected }?.address

    fun connect(address: String, forceFresh: Boolean = false, create: () -> Connection) {
        try {
            connectionFor(address, forceFresh, create)
        } catch (error: java.io.IOException) {
            reconnectDelay?.invoke() ?: throw error
            connectionFor(address, true, create)
        }
    }

    fun printTo(address: String, bytes: ByteArray, create: () -> Connection) {
        write(connectionFor(address, false, create), bytes)
    }

    /** Called as one executor job. Reconnect to discard stale replies and post-reboot sockets. */
    fun configureTo(address: String, settings: PrinterSettings, create: () -> Connection) {
        configureAndVerifyTo(address, settings.configurationZpl(), PrinterLabelLength.QUERY,
            { PrinterLabelLength.verify(it, settings.labelLengthDots) }, create)
    }

    fun enableTearOffTo(address: String, create: () -> Connection) {
        configureAndVerifyTo(address, PrinterPrintMode.TEAR_OFF, PrinterPrintMode.QUERY,
            PrinterPrintMode::verifyTearOff, create)
    }

    /**
     * Fresh socket: read the stored length, select the sensor and measure with ~JC, then poll until the
     * length changes. Save only a changed length that fits the artwork and the expected stock.
     */
    fun calibrateTo(address: String, settings: PrinterSettings, create: () -> Connection,
        pause: (Long) -> Unit = { Thread.sleep(it) }): PrinterCalibrationResult {
        val commands = settings.calibrationCommands()
        val target = connectionFor(address, true, create)
        try {
            val before = queryLength(target, 8)
            write(target, commands.toByteArray(Charsets.UTF_8))
            var measured = before
            for (poll in 1..PrinterCalibration.POLLS) {
                pause(PrinterCalibration.POLL_MILLIS)
                measured = queryLength(target, PrinterCalibration.READ_SECONDS)
                if (measured != before) break
            }
            if (measured == before) throw PrinterCalibrationUnconfirmed(measured)
            if (!PrinterCalibration.isPlausible(measured, settings.heightDots)) {
                throw PrinterCalibrationRejected(before, measured, settings.heightDots)
            }
            write(target, PrinterLabelLength.SAVE.toByteArray(Charsets.US_ASCII))
            return PrinterCalibrationResult(before, measured)
        } catch (error: Exception) {
            close(target)
            throw error
        }
    }

    /** ROLL reuses a healthy socket. Only a read-only batch may be retried on a new one. */
    fun readSettingsFrom(address: String, names: List<String>, create: () -> Connection): PrinterReadout {
        if (reconnectDelay == null) return readOnce(connectionFor(address, true, create), names)
        val first = try {
            readOnce(connectionFor(address, false, create), names)
        } catch (_: java.io.IOException) {
            null
        }
        if (first != null && first.missing == null) return first
        reconnectDelay.invoke()
        return readOnce(connectionFor(address, true, create), names)
    }

    private fun readOnce(target: Target, names: List<String>): PrinterReadout {
        val values = mutableListOf<Pair<String, String>>()
        for (name in names) {
            val value = try {
                write(target, PrinterReadback.query(name).toByteArray(Charsets.US_ASCII))
                target.connection.readSgdValue().also { ensureActive(target) }
            } catch (error: Exception) {
                close(target)
                return PrinterReadout(values, name)
            }
            values += name to PrinterReadback.display(value)
        }
        return PrinterReadout(values, null)
    }

    /** Stay on the socket used for preflight. Never save a trial to flash. */
    fun tryGapThreshold(address: String, value: Int): Int? {
        require(value in 30..225)
        val target = checkNotNull(active?.takeIf { it.address == address })
        ensureActive(target)
        try {
            write(target, "! U1 GAP-SENSE $value\r\n".toByteArray(Charsets.US_ASCII))
            write(target, PrinterReadback.query("sensor.gap.thold").toByteArray(Charsets.US_ASCII))
            val reply = target.connection.readSgdValue()
            ensureActive(target)
            return PrinterReadback.display(reply).toIntOrNull()
        } catch (error: Exception) {
            close(target)
            throw error
        }
    }

    private fun queryLength(target: Target, timeoutSeconds: Long): Int {
        write(target, PrinterLabelLength.QUERY.toByteArray(Charsets.US_ASCII))
        val response = target.connection.readSgdValue(timeoutSeconds)
        ensureActive(target)
        return PrinterLabelLength.parse(response)
    }

    private fun ensureActive(target: Target) {
        synchronized(lock) {
            check(!stopped && active === target && target.connection.isConnected) { "Yazıcı bağlantısı kapatıldı." }
        }
    }

    private fun configureAndVerifyTo(address: String, commands: String, query: String,
        verify: (String) -> Unit, create: () -> Connection) {
        val target = connectionFor(address, true, create)
        try {
            write(target, commands.toByteArray(Charsets.UTF_8))
            write(target, query.toByteArray(Charsets.US_ASCII))
            val response = target.connection.readSgdValue()
            synchronized(lock) {
                check(!stopped && active === target && target.connection.isConnected) {
                    "Yazıcı bağlantısı kapatıldı."
                }
            }
            verify(response)
            // Save only a verified explicit Apply, never on each print or on a failed query.
            write(target, PrinterLabelLength.SAVE.toByteArray(Charsets.US_ASCII))
        } catch (error: Exception) {
            close(target)
            throw error
        }
    }

    fun print(bytes: ByteArray) {
        val target = synchronized(lock) {
            check(!stopped) { "Yazıcı bağlantısı kapatıldı." }
            active?.takeIf { it.connection.isConnected }
                ?: throw IllegalStateException("Önce Zebra yazıcıya bağlanın.")
        }
        write(target, bytes)
    }

    private fun connectionFor(address: String, forceFresh: Boolean, create: () -> Connection): Target {
        synchronized(lock) {
            check(!stopped) { "Yazıcı bağlantısı kapatıldı." }
            active?.let { target ->
                if (!forceFresh && target.address.equals(address, ignoreCase = true) && target.connection.isConnected) {
                    return target
                }
            }
        }
        disconnect()
        val target = Target(address, create())
        try {
            synchronized(lock) {
                check(!stopped) { "Yazıcı bağlantısı kapatıldı." }
                // Publish before the blocking connect so shutdown can close this exact socket.
                active = target
            }
            target.connection.connect()
            synchronized(lock) {
                check(!stopped && active === target && target.connection.isConnected) {
                    "Yazıcı bağlantısı kapatıldı."
                }
            }
            return target
        } catch (error: Exception) {
            close(target)
            throw error
        }
    }

    private fun write(target: Target, bytes: ByteArray) {
        try {
            target.connection.write(bytes)
        } catch (error: Exception) {
            close(target)
            // A partial write may already have printed a label. Never reconnect and replay it.
            throw IllegalStateException(
                "Gönderim kesildi; etiket basılmış olabilir. Otomatik tekrar yapılmadı. Yazıcıyı kontrol edin.",
                error
            )
        }
    }

    fun disconnect() {
        val previous = synchronized(lock) { active.also { active = null } }
        previous?.let { runCatching { it.connection.close() } }
    }

    fun shutdown() {
        val previous = synchronized(lock) {
            stopped = true
            active.also { active = null }
        }
        previous?.let { runCatching { it.connection.close() } }
    }

    private fun close(target: Target) {
        synchronized(lock) { if (active === target) active = null }
        runCatching { target.connection.close() }
    }
}
