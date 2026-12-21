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
    ],
    version = 8,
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
}
