package app.reelvocab.core.data.di

import app.reelvocab.core.data.stats.DebugMutableClock
import dagger.Module
import dagger.Provides
import dagger.Binds
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataClockModule {
    @Binds
    @Singleton
    abstract fun bindClock(debugMutableClock: DebugMutableClock): Clock
}
