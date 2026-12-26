package app.reelvocab.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reviews` (
                `card_id` INTEGER NOT NULL,
                `repetitions` INTEGER NOT NULL,
                `ease_factor` REAL NOT NULL,
                `interval_days` INTEGER NOT NULL,
                `due_at` INTEGER NOT NULL,
                `last_reviewed_at` INTEGER,
                `lapses` INTEGER NOT NULL,
                PRIMARY KEY(`card_id`),
                FOREIGN KEY(`card_id`) REFERENCES `cards`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reviews_due_at` ON `reviews` (`due_at`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `review_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `card_id` INTEGER NOT NULL,
                `grade` TEXT NOT NULL,
                `reviewed_at` INTEGER NOT NULL,
                `repetitions` INTEGER NOT NULL,
                `ease_factor` REAL NOT NULL,
                `interval_days` INTEGER NOT NULL,
                FOREIGN KEY(`card_id`) REFERENCES `cards`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_card_id` ON `review_logs` (`card_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_reviewed_at` ON `review_logs` (`reviewed_at`)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `cards` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `cards` ADD COLUMN `is_favorite` INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `cards` ADD COLUMN `example` TEXT")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS feed_item (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "item_type TEXT NOT NULL, " +
                "item_id TEXT NOT NULL, " +
                "payload_json TEXT NOT NULL, " +
                "fetched_at_ms INTEGER NOT NULL, " +
                "valid_from_ms INTEGER NOT NULL, " +
                "valid_to_ms INTEGER)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_feed_item_type ON feed_item(item_type)")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `seen_item` (" +
                "`id` TEXT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`shownAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`, `type`))",
        )
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notification_item` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`body` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "`is_read` INTEGER NOT NULL, " +
                "`deep_link` TEXT)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notification_item_created_at` " +
                "ON `notification_item` (`created_at`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notification_item_is_read` " +
                "ON `notification_item` (`is_read`)",
        )
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminder_history` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`planned_at` INTEGER NOT NULL, " +
                "`posted_at` INTEGER NOT NULL, " +
                "`opened_at` INTEGER, " +
                "`dismissed_at` INTEGER, " +
                "`was_suggestion` INTEGER NOT NULL, " +
                "`count` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_reminder_history_posted_at` " +
                "ON `reminder_history` (`posted_at`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_reminder_history_type` " +
                "ON `reminder_history` (`type`)",
        )
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `note_folders` (" +
                "`id` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notes` (" +
                "`id` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`body_md` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, " +
                "`pinned` INTEGER NOT NULL, " +
                "`color` INTEGER NOT NULL, " +
                "`folder_id` TEXT, " +
                "`locked` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`folder_id`) REFERENCES `note_folders`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE SET NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notes_updated_at` ON `notes` (`updated_at`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notes_folder_id` ON `notes` (`folder_id`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `note_tags` (" +
                "`note_id` TEXT NOT NULL, " +
                "`tag` TEXT NOT NULL, " +
                "PRIMARY KEY(`note_id`, `tag`), " +
                "FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_tags_tag` ON `note_tags` (`tag`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_tags_note_id` ON `note_tags` (`note_id`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `note_links` (" +
                "`id` TEXT NOT NULL, " +
                "`note_id` TEXT NOT NULL, " +
                "`target_type` TEXT NOT NULL, " +
                "`target_id` TEXT NOT NULL, " +
                "`label` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_note_links_note_id` ON `note_links` (`note_id`)",
        )
    }
}
