package app.reelvocab.feature.capture.session

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionPolicyTest {

    private val policy = SessionPolicy()

    @Test
    fun needsPermission_returnsTrue_fromIdle() {
        assertEquals(true, policy.needsPermission(CaptureSessionState.Idle, PermissionPolicy.OncePerSession))
        assertEquals(true, policy.needsPermission(CaptureSessionState.Idle, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun needsPermission_returnsTrue_fromInvalid() {
        assertEquals(true, policy.needsPermission(CaptureSessionState.Invalid, PermissionPolicy.OncePerSession))
        assertEquals(true, policy.needsPermission(CaptureSessionState.Invalid, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun needsPermission_returnsFalse_fromReady_withOncePerSession() {
        assertEquals(false, policy.needsPermission(CaptureSessionState.Ready, PermissionPolicy.OncePerSession))
    }

    @Test
    fun needsPermission_returnsTrue_fromReady_withAskEveryTime() {
        assertEquals(true, policy.needsPermission(CaptureSessionState.Ready, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun nextAfterCapture_returnsIdle_withAskEveryTime() {
        assertEquals(CaptureSessionState.Idle, policy.nextAfterCapture(CaptureSessionState.Ready, PermissionPolicy.AskEveryTime))
    }

    @Test
    fun nextAfterCapture_returnsReady_withOncePerSession() {
        assertEquals(CaptureSessionState.Ready, policy.nextAfterCapture(CaptureSessionState.Ready, PermissionPolicy.OncePerSession))
    }

    @Test
    fun onSystemStop_returnsInvalid_fromIdle() {
        assertEquals(CaptureSessionState.Invalid, policy.onSystemStop(CaptureSessionState.Idle))
    }

    @Test
    fun onSystemStop_returnsInvalid_fromReady() {
        assertEquals(CaptureSessionState.Invalid, policy.onSystemStop(CaptureSessionState.Ready))
    }

    @Test
    fun onSystemStop_returnsInvalid_fromInvalid() {
        assertEquals(CaptureSessionState.Invalid, policy.onSystemStop(CaptureSessionState.Invalid))
    }

    @Test
    fun onPermissionGranted_returnsReady_fromIdle() {
        assertEquals(CaptureSessionState.Ready, policy.onPermissionGranted(CaptureSessionState.Idle))
    }

    @Test
    fun onPermissionGranted_returnsReady_fromInvalid() {
        assertEquals(CaptureSessionState.Ready, policy.onPermissionGranted(CaptureSessionState.Invalid))
    }
}