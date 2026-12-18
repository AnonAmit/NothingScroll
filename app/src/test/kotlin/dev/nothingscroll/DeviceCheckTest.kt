package dev.nothingscroll

import dev.nothingscroll.core.*
import org.junit.Assert.*
import org.junit.Test

class DeviceCheckTest {
    @Test fun oneMinuteCheckIsOptInPackageScopedAndExpires() {
        try {
            CompatibilityCheck.clear()
            CompatibilityCheck.observe(YouTube.pkg, CompatibilityCheck.Signal.READ, 40)
            assertNull(CompatibilityCheck.result.value)
            CompatibilityCheck.start(YouTube.pkg,100)
            CompatibilityCheck.observe(Instagram.pkg,CompatibilityCheck.Signal.VIEWER,200)
            CompatibilityCheck.observe(YouTube.pkg,CompatibilityCheck.Signal.EVENT,201)
            CompatibilityCheck.observe(YouTube.pkg,CompatibilityCheck.Signal.CARDS,60099)
            CompatibilityCheck.observe(YouTube.pkg,CompatibilityCheck.Signal.BACK,60100)
            assertEquals(setOf(CompatibilityCheck.Signal.EVENT,CompatibilityCheck.Signal.CARDS), CompatibilityCheck.result.value?.signals)
            CompatibilityCheck.start(Instagram.pkg,60200)
            assertTrue(CompatibilityCheck.result.value!!.signals.isEmpty())
        } finally {
            CompatibilityCheck.clear()
        }
    }
}
