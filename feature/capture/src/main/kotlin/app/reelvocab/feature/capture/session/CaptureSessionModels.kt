package app.reelvocab.feature.capture.session

enum class CaptureSessionState {
    Idle,
    Ready,
    Invalid
}

enum class PermissionPolicy {
    OncePerSession,
    AskEveryTime
}

class SessionPolicy {
    fun needsPermission(state: CaptureSessionState, policy: PermissionPolicy): Boolean {
        return when (state) {
            CaptureSessionState.Idle -> true
            CaptureSessionState.Invalid -> true
            CaptureSessionState.Ready -> policy == PermissionPolicy.AskEveryTime
        }
    }

    fun nextAfterCapture(state: CaptureSessionState, policy: PermissionPolicy): CaptureSessionState {
        return when (policy) {
            PermissionPolicy.AskEveryTime -> CaptureSessionState.Idle
            PermissionPolicy.OncePerSession -> CaptureSessionState.Ready
        }
    }

    fun onSystemStop(state: CaptureSessionState): CaptureSessionState {
        return CaptureSessionState.Invalid
    }

    fun onPermissionGranted(state: CaptureSessionState): CaptureSessionState {
        return CaptureSessionState.Ready
    }
}
