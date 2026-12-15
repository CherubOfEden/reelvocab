package app.reelvocab.core.data.stats

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
class LocalDictionarySourceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `blocklist loads correctly`() = runBlocking {
        // Need to create the assets/blocklist.txt or ensure it's loaded properly.
        // Robolectric can load assets.
        val source = LocalDictionarySource(mockDictionaryAsset(), context)
        val blocklist = source.loadBlocklist()
        // The blocklist.txt in X1 is supposed to have 30 words.
        assertTrue(blocklist.size >= 20)
    }

    private fun mockDictionaryAsset(): app.reelvocab.core.data.dictionary.DictionaryAsset {
        return org.mockito.Mockito.mock(app.reelvocab.core.data.dictionary.DictionaryAsset::class.java)
    }
}
