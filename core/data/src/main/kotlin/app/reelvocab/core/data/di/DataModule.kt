package app.reelvocab.core.data.di

import android.content.Context
import androidx.room.Room
import app.reelvocab.core.common.AppDispatchers
import app.reelvocab.core.common.DefaultAppDispatchers
import app.reelvocab.core.data.cards.CardRepositoryImpl
import app.reelvocab.core.data.db.CardDao
import app.reelvocab.core.data.db.FeedItemDao
import app.reelvocab.core.data.db.FilmDao
import app.reelvocab.core.data.db.MIGRATION_1_2
import app.reelvocab.core.data.db.MIGRATION_2_3
import app.reelvocab.core.data.db.NotificationDao
import app.reelvocab.core.data.db.MIGRATION_3_4
import app.reelvocab.core.data.db.MIGRATION_4_5
import app.reelvocab.core.data.db.MIGRATION_5_6
import app.reelvocab.core.data.db.MIGRATION_6_7
import app.reelvocab.core.data.db.MIGRATION_7_8
import app.reelvocab.core.data.db.MIGRATION_8_9
import app.reelvocab.core.data.db.MIGRATION_9_10
import app.reelvocab.core.data.db.NoteDao
import app.reelvocab.core.data.db.NoteFolderDao
import app.reelvocab.core.data.db.NoteLinkDao
import app.reelvocab.core.data.db.NoteTagDao
import app.reelvocab.core.data.db.ReelDatabase
import app.reelvocab.core.data.db.ReminderHistoryDao
import app.reelvocab.core.data.db.ReviewDao
import app.reelvocab.core.data.db.SeenItemDao
import app.reelvocab.core.data.db.WordDao
import app.reelvocab.core.data.dictionary.DictionaryRepositoryImpl
import app.reelvocab.core.data.enrichment.CloudTranslationService
import app.reelvocab.core.data.enrichment.EnrichmentRouter
import app.reelvocab.core.data.enrichment.FakeEnrichmentService
import app.reelvocab.core.data.enrichment.FakeTranscriptionService
import app.reelvocab.core.data.reviews.ReviewRepositoryImpl
import app.reelvocab.core.data.vault.MediaVaultRepositoryImpl
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.DictionaryRepository
import app.reelvocab.core.domain.model.EnrichmentService
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.ReviewRepository
import app.reelvocab.core.domain.model.TranscriptionService
import app.reelvocab.core.domain.model.TranslationService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDispatchers(): AppDispatchers = DefaultAppDispatchers()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReelDatabase =
        Room.databaseBuilder(context, ReelDatabase::class.java, "reelvocab.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .build()

    @Provides
    fun provideCardDao(database: ReelDatabase): CardDao = database.cardDao()

    @Provides
    fun provideWordDao(database: ReelDatabase): WordDao = database.wordDao()

    @Provides
    fun provideFilmDao(database: ReelDatabase): FilmDao = database.filmDao()

    @Provides
    fun provideReviewDao(database: ReelDatabase): ReviewDao = database.reviewDao()

    @Provides
    fun provideFeedItemDao(database: ReelDatabase): FeedItemDao = database.feedItemDao()

    @Provides
    fun provideSeenItemDao(database: ReelDatabase): SeenItemDao = database.seenItemDao()

    @Provides
    fun provideNotificationDao(database: ReelDatabase): NotificationDao = database.notificationDao()

    @Provides
    fun provideReminderHistoryDao(database: ReelDatabase): ReminderHistoryDao =
        database.reminderHistoryDao()

    @Provides
    fun provideNoteDao(database: ReelDatabase): NoteDao = database.noteDao()

    @Provides
    fun provideNoteFolderDao(database: ReelDatabase): NoteFolderDao = database.noteFolderDao()

    @Provides
    fun provideNoteTagDao(database: ReelDatabase): NoteTagDao = database.noteTagDao()

    @Provides
    fun provideNoteLinkDao(database: ReelDatabase): NoteLinkDao = database.noteLinkDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindingsModule {

    @Binds
    @Singleton
    abstract fun bindDictionaryRepository(impl: DictionaryRepositoryImpl): DictionaryRepository

    @Binds
    @Singleton
    abstract fun bindCardRepository(impl: CardRepositoryImpl): CardRepository

    @Binds
    @Singleton
    abstract fun bindReviewRepository(impl: ReviewRepositoryImpl): ReviewRepository

    @Binds
    @Singleton
    abstract fun bindMediaVaultRepository(impl: MediaVaultRepositoryImpl): MediaVaultRepository

    @Binds
    @Singleton
    abstract fun bindEnrichmentService(impl: EnrichmentRouter): EnrichmentService

    @Binds
    @Singleton
    abstract fun bindTranscriptionService(impl: FakeTranscriptionService): TranscriptionService

    @Binds
    @Singleton
    abstract fun bindTranslationService(impl: CloudTranslationService): TranslationService
}
