package app.reelvocab.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        WordEntity::class,
        WordSenseEntity::class,
        FilmEntity::class,
        CardEntity::class,
        ReviewEntity::class,
        ReviewLogEntity::class,
        FeedItemEntity::class,
        SeenItemEntity::class,
        NotificationItemEntity::class,
        ReminderHistoryEntity::class,
        NoteEntity::class,
        NoteFolderEntity::class,
        NoteTagEntity::class,
        NoteLinkEntity::class,
    ],
    version = 10,
    exportSchema = false,
)
abstract class ReelDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun wordDao(): WordDao
    abstract fun filmDao(): FilmDao
    abstract fun reviewDao(): ReviewDao
    abstract fun feedItemDao(): FeedItemDao
    abstract fun seenItemDao(): SeenItemDao
    abstract fun notificationDao(): NotificationDao
    abstract fun reminderHistoryDao(): ReminderHistoryDao
    abstract fun noteDao(): NoteDao
    abstract fun noteFolderDao(): NoteFolderDao
    abstract fun noteTagDao(): NoteTagDao
    abstract fun noteLinkDao(): NoteLinkDao
}
