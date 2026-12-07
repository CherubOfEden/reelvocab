package app.reelvocab.feature.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureEntryDecisionTest {
    
    @Test
    fun `Idle state with OncePerSession waits for permission callback`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Idle,
            hasValidSession = false,
            mode = WordCaptureMode.GuidedLines,
            gateInFlight = false,
            askInFlight = false,
            policy = PermissionPolicy.OncePerSession
        )
        
        assertEquals(CaptureEntryAction.WaitForPermission, result)
    }
    
    @Test
    fun `Idle state with AskEveryTime asks for permission then captures`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Idle,
            hasValidSession = false,
            mode = WordCaptureMode.GuidedLines,
            gateInFlight = false,
            askInFlight = false,
            policy = PermissionPolicy.AskEveryTime
        )
        
        assertEquals(CaptureEntryAction.AskPermissionThenCapture, result)
    }
    
    @Test
    fun `Ready state returns capture action`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Ready,
            hasValidSession = true,
            mode = WordCaptureMode.SmartCopy,
            gateInFlight = false,
            askInFlight = false,
            policy = PermissionPolicy.OncePerSession
        )
        
        assertEquals(CaptureEntryAction.Capture(WordCaptureMode.SmartCopy), result)
    }
    
    @Test
    fun `Invalid state with OncePerSession waits for permission`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Invalid,
            hasValidSession = false,
            mode = WordCaptureMode.QuickWords,
            gateInFlight = false,
            askInFlight = false,
            policy = PermissionPolicy.OncePerSession
        )
        
        assertEquals(CaptureEntryAction.WaitForPermission, result)
    }
    
    @Test
    fun `Invalid state with AskEveryTime asks then captures`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Invalid,
            hasValidSession = false,
            mode = WordCaptureMode.GuidedLines,
            gateInFlight = false,
            askInFlight = false,
            policy = PermissionPolicy.AskEveryTime
        )
        
        assertEquals(CaptureEntryAction.AskPermissionThenCapture, result)
    }
    
    @Test
    fun `Ask in flight ignores request`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Idle,
            hasValidSession = false,
            mode = WordCaptureMode.SmartOk,
            gateInFlight = false,
            askInFlight = true,  // Dialog already showing
            policy = PermissionPolicy.OncePerSession
        )
        
        assertEquals(CaptureEntryAction.IgnoreBusy, result)
    }
    
    @Test
    fun `Gate in flight ignores request`() {
        val result = captureEntryDecision(
            state = CaptureSessionState.Ready,
            hasValidSession = true,
            mode = WordCaptureMode.QuickWords,
            gateInFlight = true,  // Another request is being processed
            askInFlight = false,
            policy = PermissionPolicy.OncePerSession
        )
        
        assertEquals(CaptureEntryAction.IgnoreBusy, result)
    }
    
    @Test
    fun `All modes work with Ready state`() {
        val modes = listOf(
            WordCaptureMode.SmartCopy,
            WordCaptureMode.SmartOk,
            WordCaptureMode.GuidedLines,
            WordCaptureMode.QuickWords
        )
        
        modes.forEach { mode ->
            val result = captureEntryDecision(
                state = CaptureSessionState.Ready,
                hasValidSession = true,
                mode = mode,
                gateInFlight = false,
                askInFlight = false,
                policy = PermissionPolicy.OncePerSession
            )
            
            assertEquals(CaptureEntryAction.Capture(mode), result, "Failed for mode: $mode")
        }
    }
}