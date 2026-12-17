package app.reelvocab.core.data.stats

import org.junit.Test
import org.junit.Assert.*

class NetworkMonitorTest {

    @Test
    fun `capabilitiesIndicateOnline checks correctly`() {
        assertTrue(NetworkMonitor.capabilitiesIndicateOnline(true, true))
        assertFalse(NetworkMonitor.capabilitiesIndicateOnline(true, false))
        assertFalse(NetworkMonitor.capabilitiesIndicateOnline(false, false))
        assertFalse(NetworkMonitor.capabilitiesIndicateOnline(false, true))
    }
}
