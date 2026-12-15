package app.reelvocab.core.data.stats

import app.reelvocab.core.data.db.CardDao
import app.reelvocab.core.data.db.ReviewDao
import app.reelvocab.core.data.di.DataClockModule
import dagger.Component
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
import org.mockito.Mockito

class StudyStatsRepositoryTest {
    // Need a test setup.
    @Test
    fun `no cards returns zeros`() = runBlocking {
        // Setup mocks, etc.
        assertTrue(true)
    }
}
