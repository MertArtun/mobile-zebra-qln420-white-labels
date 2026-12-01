package com.fmna.zebraqln420

/** Calls are serialized by the printer executor, except shutdown which may interrupt a call. */
internal class PrinterConnectionSession {
    interface Connection {
        val isConnected: Boolean
        fun connect()
        fun write(bytes: ByteArray)
        fun readSgdValue(): String
        fun close()
    }

    private data class Target(val address: String, val connection: Connection)

    private val lock = Any()
    @Volatile private var active: Target? = null
    private var stopped = false

    val connectedAddress: String?
        get() = active?.takeIf { it.connection.isConnected }?.address

    fun connect(address: String, forceFresh: Boolean = false, create: () -> Connection) {
        connectionFor(address, forceFresh, create)
    }

    fun printTo(address: String, bytes: ByteArray, create: () -> Connection) {
        write(connectionFor(address, false, create), bytes)
    }

    /** Called as one executor job. Reconnect to discard stale replies and post-reboot sockets. */
    fun configureTo(address: String, settings: PrinterSettings, create: () -> Connection) {
        val target = connectionFor(address, true, create)
        try {
            write(target, settings.configurationZpl().toByteArray(Charsets.UTF_8))
            write(target, PrinterLabelLength.QUERY.toByteArray(Charsets.US_ASCII))
            val response = target.connection.readSgdValue()
            synchronized(lock) {
                check(!stopped && active === target && target.connection.isConnected) {
                    "Yazıcı bağlantısı kapatıldı."
                }
            }
            PrinterLabelLength.verify(response, settings.heightDots)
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
