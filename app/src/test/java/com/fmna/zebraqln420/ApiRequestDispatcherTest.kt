package com.fmna.zebraqln420

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ApiRequestDispatcherTest {
    @Test
    fun labelRequestRunsWhileAllThreeNormalWorkersAndTheirQueueAreBlocked() {
        val fixture = Fixture(3, 2)
        val normalWorkersStarted = CountDownLatch(3)
        val releaseNormalWorkers = CountDownLatch(1)
        val queuedNormalRan = CountDownLatch(1)
        val labelRan = CountDownLatch(1)
        try {
            repeat(3) {
                assertTrue(fixture.dispatcher.execute {
                    normalWorkersStarted.countDown()
                    releaseNormalWorkers.await()
                })
            }
            assertTrue("All normal workers should be occupied", normalWorkersStarted.await(2, TimeUnit.SECONDS))
            assertTrue(fixture.dispatcher.execute { queuedNormalRan.countDown() })

            assertTrue(fixture.dispatcher.executeLabel { labelRan.countDown() })

            assertTrue("Label request must bypass the blocked normal queue", labelRan.await(2, TimeUnit.SECONDS))
            assertEquals(1L, queuedNormalRan.count)
            releaseNormalWorkers.countDown()
            assertTrue(queuedNormalRan.await(2, TimeUnit.SECONDS))
        } finally {
            releaseNormalWorkers.countDown()
            fixture.close()
        }
    }

    @Test
    fun gracefulCloseDrainsBothAcceptedQueuesAndRejectsNewRequests() {
        val fixture = Fixture(1, 1)
        val workersStarted = CountDownLatch(2)
        val releaseWorkers = CountDownLatch(1)
        val acceptedJobsFinished = CountDownLatch(4)
        val queuedJobsStarted = CountDownLatch(2)
        val rejectedJobsRan = AtomicInteger()
        val blockingJob = {
            workersStarted.countDown()
            releaseWorkers.await()
            acceptedJobsFinished.countDown()
        }
        val queuedJob = {
            queuedJobsStarted.countDown()
            acceptedJobsFinished.countDown()
        }
        try {
            assertTrue(fixture.dispatcher.execute(blockingJob))
            assertTrue(fixture.dispatcher.executeLabel(blockingJob))
            assertTrue(workersStarted.await(2, TimeUnit.SECONDS))
            assertTrue(fixture.dispatcher.execute(queuedJob))
            assertTrue(fixture.dispatcher.executeLabel(queuedJob))

            fixture.dispatcher.close()
            fixture.dispatcher.close()

            assertTrue(fixture.network.isShutdown)
            assertTrue(fixture.labels.isShutdown)
            assertFalse(fixture.dispatcher.execute { rejectedJobsRan.incrementAndGet() })
            assertFalse(fixture.dispatcher.executeLabel { rejectedJobsRan.incrementAndGet() })
            assertEquals(2L, queuedJobsStarted.count)
            releaseWorkers.countDown()
            assertTrue("Accepted work must finish after close", acceptedJobsFinished.await(2, TimeUnit.SECONDS))
            assertEquals(0L, queuedJobsStarted.count)
            assertEquals(0, rejectedJobsRan.get())
        } finally {
            releaseWorkers.countDown()
            fixture.close()
        }
    }

    @Test
    fun concurrentCloseAndSubmissionNeverLoseAcceptedWorkOrThrowARejection() {
        val fixture = Fixture(3, 2)
        val start = CountDownLatch(1)
        val accepted = AtomicInteger()
        val completed = AtomicInteger()
        val failures = ConcurrentLinkedQueue<Throwable>()
        val callers = (0 until 4).map { worker ->
            Thread {
                try {
                    start.await()
                    repeat(100) {
                        val submitted = if (worker % 2 == 0) {
                            fixture.dispatcher.execute { completed.incrementAndGet() }
                        } else {
                            fixture.dispatcher.executeLabel { completed.incrementAndGet() }
                        }
                        if (submitted) accepted.incrementAndGet()
                    }
                } catch (error: Throwable) {
                    failures.add(error)
                }
            }
        } + Thread {
            try {
                start.await()
                fixture.dispatcher.close()
            } catch (error: Throwable) {
                failures.add(error)
            }
        }
        try {
            assertTrue(fixture.dispatcher.execute { completed.incrementAndGet() })
            accepted.incrementAndGet()
            callers.forEach(Thread::start)
            start.countDown()
            callers.forEach { caller ->
                caller.join(2000)
                assertFalse("Dispatcher caller must finish", caller.isAlive)
            }
            fixture.close()
            assertTrue("Unexpected dispatcher exception: $failures", failures.isEmpty())
            assertEquals(accepted.get(), completed.get())
            assertFalse(fixture.dispatcher.execute {})
            assertFalse(fixture.dispatcher.executeLabel {})
        } finally {
            start.countDown()
            callers.forEach { caller ->
                if (caller.isAlive) caller.interrupt()
                caller.join(2000)
            }
            fixture.close()
        }
    }

    @Test
    fun anUnavailableInjectedPoolReturnsFalseWithoutBlockingTheOtherPool() {
        val fixture = Fixture(3, 2)
        val labelRan = CountDownLatch(1)
        try {
            fixture.network.shutdown()
            assertFalse(fixture.dispatcher.execute { fail("Rejected normal work must not run") })
            assertTrue(fixture.dispatcher.executeLabel { labelRan.countDown() })
            assertTrue(labelRan.await(2, TimeUnit.SECONDS))
        } finally {
            fixture.close()
        }
    }

    private class Fixture(normalThreads: Int, labelThreads: Int) : AutoCloseable {
        val network = Executors.newFixedThreadPool(normalThreads)
        val labels = Executors.newFixedThreadPool(labelThreads)
        val dispatcher = ApiRequestDispatcher(network, labels)

        override fun close() {
            dispatcher.close()
            var networkStopped = false
            var labelsStopped = false
            try {
                networkStopped = network.awaitTermination(2, TimeUnit.SECONDS)
                labelsStopped = labels.awaitTermination(2, TimeUnit.SECONDS)
            } finally {
                if (!networkStopped) network.shutdownNow()
                if (!labelsStopped) labels.shutdownNow()
            }
            assertTrue("Normal executor must terminate without leaked work", networkStopped)
            assertTrue("Label executor must terminate without leaked work", labelsStopped)
        }
    }
}
