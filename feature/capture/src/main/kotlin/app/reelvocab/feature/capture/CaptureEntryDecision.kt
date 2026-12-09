package app.reelvocab.feature.capture

import app.reelvocab.core.common.DiagLog

/**
 * State machine for capture entry decision.
 * Determines what action to take when user requests a capture.
 * 
 * States: Idle, WaitPermission
 * Events: hasValidSession (true/false), permissionPolicy (OncePerSession/AskEveryTime)
 * 
 * Returns:
 * - Capture: Start capture with existing session
 * - AskPermissionThenCapture: Request permission, then capture with requested mode
 * - WaitForPermission: No capture mode specified yet, wait for permission callback
 * - IgnoreBusy: Already capturing or busy
 */
sealed class CaptureEntryAction {
    data class Capture(val mode: WordCaptureMode) : CaptureEntryAction()
    object AskPermissionThenCapture : CaptureEntryAction()
    object WaitForPermission : CaptureEntryAction()
    object IgnoreBusy : CaptureEntryAction()
}

enum class CaptureSessionState {
    Idle,       // No active session
    Ready,      // Session active with valid projection
    Invalid     // Session exists but projection invalid/broken
}

fun captureEntryDecision(
    state: CaptureSessionState,
    hasValidSession: Boolean,
    gateInFlight: Boolean,
    askInFlight: Boolean,
    policy: PermissionPolicy
): CaptureEntryAction {
    // If permission dialog is already in flight, ignore additional requests
    if (askInFlight) {
        return CaptureEntryAction.IgnoreBusy
    }
    
    return when (state) {
        CaptureSessionState.Idle -> {
            // No session, need to ask permission
            if (policy == PermissionPolicy.OncePerSession) {
                CaptureEntryAction.WaitForPermission
            } else {
                CaptureEntryAction.AskPermissionThenCapture
            }
        }
        CaptureSessionState.Ready -> {
            // Valid session exists
            CaptureEntryAction.Capture(WordCaptureMode.GuidedLines) // Default, will be replaced
        }
        CaptureSessionState.Invalid -> {
            // Need to re-authenticate
            if (policy == PermissionPolicy.OncePerSession) {
                CaptureEntryAction.WaitForPermission
            } else {
                CaptureEntryAction.AskPermissionThenCapture
            }
        }
    }
}

/**
 * Extended version that takes the requested capture mode.
 */
fun captureEntryDecision(
    state: CaptureSessionState,
    hasValidSession: Boolean,
    mode: WordCaptureMode?,
    gateInFlight: Boolean,
    askInFlight: Boolean,
    policy: PermissionPolicy
): CaptureEntryAction {
    if (askInFlight) {
        return CaptureEntryAction.IgnoreBusy
    }
    if (gateInFlight) {
        return CaptureEntryAction.IgnoreBusy
    }
    
    return when (state) {
        CaptureSessionState.Idle -> {
            if (policy == PermissionPolicy.OncePerSession) {
                CaptureEntryAction.WaitForPermission
            } else {
                CaptureEntryAction.AskPermissionThenCapture
            }
        }
        CaptureSessionState.Ready -> {
            val captureMode = mode ?: WordCaptureMode.GuidedLines
            CaptureEntryAction.Capture(captureMode)
        }
        CaptureSessionState.Invalid -> {
            if (policy == PermissionPolicy.OncePerSession) {
                CaptureEntryAction.WaitForPermission
            } else {
                CaptureEntryAction.AskPermissionThenCapture
            }
        }
    }
}