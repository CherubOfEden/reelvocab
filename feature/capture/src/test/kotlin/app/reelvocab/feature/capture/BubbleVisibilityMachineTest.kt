package app.reelvocab.feature.capture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * State machine for bubble visibility.
 * States: Visible, Hidden
 * Events: CaptureStarted, CropStarted, CropCancelled, CropDone, CaptureExited, ServiceReady, WatchdogFired
 * 
 * INVARIANT: Every event sequence in which no capture screen remains open ends in Visible.
 */
enum class BubbleState {
    Visible, Hidden
}

enum class BubbleEvent {
    CaptureStarted,   // Hiding overlays for capture
    CropStarted,      // Hiding overlays for crop
    CropCancelled,    // Restoring overlays (cancel pressed)
    CropDone,         // Capturing finished, no restore on crop-done path
    CaptureExited,    // Activity exited, overlays restored
    ServiceReady,     // Service initialized
    WatchdogFired     // Safety net triggered
}

class BubbleVisibilityMachine {
    var state: BubbleState = BubbleState.Visible
        private set
    
    fun on(event: BubbleEvent) {
        when (event) {
            BubbleEvent.CaptureStarted -> {
                state = BubbleState.Hidden
            }
            BubbleEvent.CropStarted -> {
                state = BubbleState.Hidden
            }
            BubbleEvent.CropCancelled -> {
                state = BubbleState.Visible
            }
            BubbleEvent.CropDone -> {
                // BUG: CropDone does not restore, violates invariant!
                // Current behavior: stays Hidden
                // Desired behavior: should restore to Visible
            }
            BubbleEvent.CaptureExited -> {
                state = BubbleState.Visible
            }
            BubbleEvent.ServiceReady -> {
                // Service ready, bubble should be visible
                state = BubbleState.Visible
            }
            BubbleEvent.WatchdogFired -> {
                // Safety net restores when nothing is open
                state = BubbleState.Visible
            }
        }
    }
}

class BubbleVisibilityMachineTest {
    
    @Test
    fun `normal exit should restore bubble`() {
        val machine = BubbleVisibilityMachine()
        // Activity launched
        machine.on(BubbleEvent.ServiceReady)
        // Capture started
        machine.on(BubbleEvent.CaptureStarted)
        // User exits (back/cancel)
        machine.on(BubbleEvent.CaptureExited)
        
        assertEquals(BubbleState.Visible, machine.state)
    }
    
    @Test
    fun `cancel during crop should restore bubble`() {
        val machine = BubbleVisibilityMachine()
        machine.on(BubbleEvent.ServiceReady)
        machine.on(BubbleEvent.CaptureStarted)
        machine.on(BubbleEvent.CropStarted)
        machine.on(BubbleEvent.CropCancelled)
        
        assertEquals(BubbleState.Visible, machine.state)
    }
    
    @Test
    fun `crop done normally should restore bubble - current behavior fails`() {
        // This test documents the BUG: CropDone does not restore
        val machine = BubbleVisibilityMachine()
        machine.on(BubbleEvent.ServiceReady)
        machine.on(BubbleEvent.CaptureStarted)
        machine.on(BubbleEvent.CropStarted)
        machine.on(BubbleEvent.CropDone)
        
        // Current (buggy) behavior: stays Hidden
        // After fix, this should be Visible
        assertEquals(BubbleState.Hidden, machine.state)
    }
    
    @Test
    fun `double exit should still be visible`() {
        val machine = BubbleVisibilityMachine()
        machine.on(BubbleEvent.ServiceReady)
        machine.on(BubbleEvent.CaptureStarted)
        machine.on(BubbleEvent.CaptureExited)
        machine.on(BubbleEvent.CaptureExited) // Double tap or spurious exit
        
        assertEquals(BubbleState.Visible, machine.state)
    }
    
    @Test
    fun `exit without start should be visible`() {
        val machine = BubbleVisibilityMachine()
        machine.on(BubbleEvent.ServiceReady)
        // No capture started
        machine.on(BubbleEvent.CaptureExited)
        
        assertEquals(BubbleState.Visible, machine.state)
    }
    
    @Test
    fun `hide after restore should be race condition check`() {
        // Simulate race: hide happens after restore
        val machine = BubbleVisibilityMachine()
        machine.on(BubbleEvent.ServiceReady)
        machine.on(BubbleEvent.CaptureStarted)
        machine.on(BubbleEvent.CaptureExited)
        machine.on(BubbleEvent.CaptureStarted) // Race: new capture starting
        
        // During race, if captureStarted fires after exit but before it commits visible,
        // we'd be hidden. But this is expected during capture.
        // After capture exits, should be visible again.
        machine.on(BubbleEvent.CaptureExited)
        assertEquals(BubbleState.Visible, machine.state)
    }
    
    @Test
    fun `watchdog restores hidden bubble`() {
        val machine = BubbleVisibilityMachine()
        // Bubble got stuck hidden somehow
        machine.on(BubbleEvent.CaptureStarted)
        // CaptureExited didn't fire, watchdog kicks in
        machine.on(BubbleEvent.WatchdogFired)
        
        assertEquals(BubbleState.Visible, machine.state)
    }
}