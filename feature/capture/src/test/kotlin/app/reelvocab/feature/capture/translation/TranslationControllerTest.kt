package app.reelvocab.feature.capture.translation

import app.reelvocab.core.data.translation.NotUnderstoodException
import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.data.translation.TranslationClient
import app.reelvocab.core.data.translation.TranslationResult
import app.reelvocab.core.data.translation.buildTranslateJson
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranslationControllerTest {

    private class FakeClient : TranslationClient {
        var callCount = 0
        var delayMs = 0L
        var shouldFail = false
        var failWithNotUnderstood = false

        override suspend fun translate(query: String, target: TargetLang): Result<TranslationResult> {
            callCount++
            delay(delayMs)
            if (shouldFail) {
                return if (failWithNotUnderstood) Result.failure(NotUnderstoodException())
                else Result.failure(Exception("Error"))
            }
            return Result.success(TranslationResult("trans for $query", "English", "Spanish"))
        }
    }

    @Test
    fun testRapidTyping() = runTest {
        val client = FakeClient()
        val controller = TranslationController(backgroundScope, client, textDebounceMs = 100)
        controller.setInitialTarget(TargetLang.Listed("Spanish"))
        controller.onTextChanged("hello")
        controller.translateNow() // Turn live on
        runCurrent()
        
        controller.onTextChanged("a")
        advanceTimeBy(50)
        controller.onTextChanged("ab")
        advanceTimeBy(150)
        runCurrent()
        
        assertEquals(2, client.callCount) // 1 from translateNow, 1 from debounce
    }

    @Test
    fun testTranslateNowTwice() = runTest {
        val client = FakeClient()
        val controller = TranslationController(backgroundScope, client)
        controller.onTextChanged("hello")
        controller.translateNow()
        runCurrent()
        controller.translateNow()
        runCurrent()
        assertEquals(2, client.callCount)
    }

    @Test
    fun testOutdatedReply() = runTest {
        val client = FakeClient()
        client.delayMs = 100
        val controller = TranslationController(backgroundScope, client, textDebounceMs = 100)
        controller.onTextChanged("init")
        controller.translateNow()
        advanceTimeBy(150)
        runCurrent()
        client.callCount = 0
        
        controller.onTextChanged("fast")
        advanceTimeBy(50)
        controller.onTextChanged("fastest")
        runCurrent()
        
        assertEquals(0, client.callCount)
        advanceTimeBy(250)
        runCurrent()
        assertEquals(1, client.callCount)
    }

    @Test
    fun testBuildTranslateJson() {
        val listed = TargetLang.Listed("Türkçe")
        val custom = TargetLang.Custom("Some Custom")
        
        val jsonListed = buildTranslateJson("hi", listed)
        val jsonCustom = buildTranslateJson("hi", custom)
        
        assertTrue(jsonListed.contains("\"targetLang\":\"Türkçe\""))
        assertFalse(jsonListed.contains("targetLangFreeText"))
        
        assertTrue(jsonCustom.contains("\"targetLang\":\"Some Custom\""))
        assertTrue(jsonCustom.contains("\"targetLangFreeText\":true"))
        
        // Ensure no sourceLang
        assertFalse(jsonListed.contains("sourceLang"))
    }
}
