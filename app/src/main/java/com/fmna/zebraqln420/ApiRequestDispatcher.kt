package com.fmna.zebraqln420

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** Label lookup and downloads must not wait behind unrelated API requests. */
internal class ApiRequestDispatcher(
    private val networkExecutor: ExecutorService = Executors.newFixedThreadPool(3),
    private val labelExecutor: ExecutorService = Executors.newFixedThreadPool(2)
) : AutoCloseable {
    private val lifecycleLock = Any()
    private var closed = false

    fun execute(task: () -> Unit): Boolean = submit(networkExecutor, task)

    fun executeLabel(task: () -> Unit): Boolean = submit(labelExecutor, task)

    private fun submit(executor: ExecutorService, task: () -> Unit): Boolean = synchronized(lifecycleLock) {
        if (closed) return@synchronized false
        try {
            executor.execute(task)
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    /** Drain accepted work without accepting new requests or interrupting an active download. */
    override fun close() = synchronized(lifecycleLock) {
        if (!closed) {
            closed = true
            try {
                networkExecutor.shutdown()
            } finally {
                labelExecutor.shutdown()
            }
        }
    }
}
