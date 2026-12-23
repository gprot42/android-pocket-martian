package com.pocketmartian.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundStartGateTest {

    private val gate = ForegroundStartGate()

    @Test
    fun `an ordinary answer stops the service directly`() {
        gate.starting()
        assertFalse(gate.started())
        assertTrue(gate.stopping())
    }

    @Test
    fun `a send that fails at once waits for the service to arrive`() {
        gate.starting()
        // Stopping here is what Android kills the app for.
        assertFalse(gate.stopping())
        assertTrue(gate.started())
    }

    @Test
    fun `a new send while the last stop waits keeps the service`() {
        gate.starting()
        assertFalse(gate.stopping())
        gate.starting()
        assertFalse(gate.started())
        assertFalse(gate.started())
        assertTrue(gate.stopping())
    }

    @Test
    fun `a queued prompt restarting a running service is waited for too`() {
        gate.starting()
        gate.started()
        gate.starting()
        assertFalse(gate.stopping())
        assertTrue(gate.started())
    }

    @Test
    fun `stopping with nothing running is harmless`() {
        assertTrue(gate.stopping())
        assertTrue(gate.stopping())
    }
}
