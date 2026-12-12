package dev.nothingscroll.core

import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test fun restartAndRevocation() {
        val session = InspectionSession()
        val now = ZonedDateTime.now()
        val policy = enabled()
        session.apply(policy, now)
        assertTrue(session.targets.isEmpty())
        session.connect()
        session.apply(policy, now)
        assertEquals(setOf(YouTube.pkg),session.targets)
        session.apply(policy.copy(consent = false), now)
        assertTrue(session.targets.isEmpty())
        session.apply(policy, now)
        session.disconnect()
        assertTrue(session.targets.isEmpty())
        session.connect()
        session.apply(policy.paused(now.toInstant().toEpochMilli()), now)
        assertTrue(session.targets.isEmpty())
        session.apply(policy.paused(now.toInstant().toEpochMilli()), now.plusMinutes(5))
        assertEquals(setOf(YouTube.pkg),session.targets)
    }

    @Test fun reportHostDetectionTime() {
        val engine = Engine()
        val policy = enabled()
        val positive = viewer()
        val negative = viewer(selected = false)
        val padding = List(100) { Element(Box(2,300,120,370), text = "Ordinary content") }
        val samples = listOf(positive,negative).map { it.copy(nodes = it.nodes + padding) }
        repeat(1000) { engine.inspect(samples[it % 2], policy) }
        val bean = java.lang.management.ManagementFactory.getThreadMXBean()
        val cpu = bean.currentThreadCpuTime
        val times = LongArray(5000) {
            val start = System.nanoTime()
            val hit = engine.inspect(samples[it % 2],policy)
            val elapsed = System.nanoTime() - start
            assertEquals(it % 2 == 0, hit != null)
            elapsed
        }
        val elapsedCpu = bean.currentThreadCpuTime - cpu
        times.sort()
        println("JVM 5000 mixed 108-node DTOs: p50=${times[2500]} ns p95=${times[4750]} ns threadCPU=$elapsedCpu ns")
    }
}
