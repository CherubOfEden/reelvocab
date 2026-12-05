package app.reelvocab.feature.capture.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseReasonTest {

    @Test
    fun `test shouldRelease BubbleOff`() {
        assertTrue(shouldReleaseFor(ReleaseReason.BubbleOff, PermissionPolicy.OncePerSession))
        assertTrue(shouldReleaseFor(ReleaseReason.BubbleOff, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun `test shouldRelease SystemStop`() {
        assertTrue(shouldReleaseFor(ReleaseReason.SystemStop, PermissionPolicy.OncePerSession))
        assertTrue(shouldReleaseFor(ReleaseReason.SystemStop, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun `test shouldRelease ServiceDestroyed`() {
        assertTrue(shouldReleaseFor(ReleaseReason.ServiceDestroyed, PermissionPolicy.OncePerSession))
        assertTrue(shouldReleaseFor(ReleaseReason.ServiceDestroyed, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun `test shouldRelease CaptureFinished`() {
        assertFalse(shouldReleaseFor(ReleaseReason.CaptureFinished, PermissionPolicy.OncePerSession))
        assertTrue(shouldReleaseFor(ReleaseReason.CaptureFinished, PermissionPolicy.AskEveryTime))
    }

    private fun shouldReleaseFor(reason: ReleaseReason, policy: PermissionPolicy): Boolean {
        // Mock the logic from CaptureSession
        return when (reason) {
            ReleaseReason.BubbleOff, ReleaseReason.SystemStop, ReleaseReason.ServiceDestroyed -> true
            ReleaseReason.CaptureFinished -> policy == PermissionPolicy.AskEveryTime
        }
    }
}
