package com.streamflow.iptv.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Forward-only v1 -> v2 migration:
 * - adds content_type to favorites/watch_history with composite (content_type, stream_id) keys
 * - adds VOD and Series catalog tables, indices, FTS4 tables and sync triggers
 * - preserves existing live rows and user library data
 */
internal object MigrationsV1ToV2 {
    val SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `favorites_new` (`content_type` TEXT NOT NULL, `stream_id` INTEGER NOT NULL, `created_at_epoch_ms` INTEGER NOT NULL, `updated_at_epoch_ms` INTEGER NOT NULL, PRIMARY KEY(`content_type`, `stream_id`))",
        "INSERT OR IGNORE INTO `favorites_new` (`content_type`, `stream_id`, `created_at_epoch_ms`, `updated_at_epoch_ms`) SELECT 'LIVE', `stream_id`, `created_at_epoch_ms`, `updated_at_epoch_ms` FROM `favorites`",
        "DROP TABLE `favorites`",
        "ALTER TABLE `favorites_new` RENAME TO `favorites`",
        "CREATE INDEX IF NOT EXISTS `index_favorites_updated_at_epoch_ms` ON `favorites` (`updated_at_epoch_ms`)",
        "CREATE TABLE IF NOT EXISTS `watch_history_new` (`content_type` TEXT NOT NULL, `stream_id` INTEGER NOT NULL, `last_watched_epoch_ms` INTEGER NOT NULL, `last_position_ms` INTEGER NOT NULL, `duration_ms` INTEGER NOT NULL, PRIMARY KEY(`content_type`, `stream_id`))",
        "INSERT OR IGNORE INTO `watch_history_new` (`content_type`, `stream_id`, `last_watched_epoch_ms`, `last_position_ms`, `duration_ms`) SELECT 'LIVE', `stream_id`, `last_watched_epoch_ms`, `last_position_ms`, `duration_ms` FROM `watch_history`",
        "DROP TABLE `watch_history`",
        "ALTER TABLE `watch_history_new` RENAME TO `watch_history`",
        "CREATE INDEX IF NOT EXISTS `index_watch_history_last_watched_epoch_ms` ON `watch_history` (`last_watched_epoch_ms`)",
        "CREATE TABLE IF NOT EXISTS `vod_categories` (`category_id` TEXT NOT NULL, `category_name` TEXT NOT NULL, `parent_id` INTEGER, `sort_order` INTEGER NOT NULL, PRIMARY KEY(`category_id`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_vod_categories_category_id` ON `vod_categories` (`category_id`)",
        "CREATE INDEX IF NOT EXISTS `index_vod_categories_sort_order` ON `vod_categories` (`sort_order`)",
        "CREATE TABLE IF NOT EXISTS `vod_items` (`stream_id` INTEGER NOT NULL, `category_id` TEXT NOT NULL, `name` TEXT NOT NULL, `stream_icon` TEXT, `rating` TEXT, `container_extension` TEXT, `added_epoch_seconds` INTEGER, `youtube_trailer` TEXT, PRIMARY KEY(`stream_id`))",
        "CREATE INDEX IF NOT EXISTS `index_vod_items_category_id_name` ON `vod_items` (`category_id`, `name`)",
        "CREATE INDEX IF NOT EXISTS `index_vod_items_category_id_stream_id` ON `vod_items` (`category_id`, `stream_id`)",
        "CREATE INDEX IF NOT EXISTS `index_vod_items_added_epoch_seconds` ON `vod_items` (`added_epoch_seconds`)",
        "CREATE VIRTUAL TABLE IF NOT EXISTS `vod_items_fts` USING FTS4(`name` TEXT NOT NULL, `category_id` TEXT NOT NULL, content=`vod_items`)",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_vod_items_fts_BEFORE_UPDATE BEFORE UPDATE ON `vod_items` BEGIN DELETE FROM `vod_items_fts` WHERE `docid`=OLD.`rowid`; END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_vod_items_fts_BEFORE_DELETE BEFORE DELETE ON `vod_items` BEGIN DELETE FROM `vod_items_fts` WHERE `docid`=OLD.`rowid`; END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_vod_items_fts_AFTER_UPDATE AFTER UPDATE ON `vod_items` BEGIN INSERT INTO `vod_items_fts`(`docid`, `name`, `category_id`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category_id`); END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_vod_items_fts_AFTER_INSERT AFTER INSERT ON `vod_items` BEGIN INSERT INTO `vod_items_fts`(`docid`, `name`, `category_id`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category_id`); END",
        "CREATE TABLE IF NOT EXISTS `series_categories` (`category_id` TEXT NOT NULL, `category_name` TEXT NOT NULL, `parent_id` INTEGER, `sort_order` INTEGER NOT NULL, PRIMARY KEY(`category_id`))",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_series_categories_category_id` ON `series_categories` (`category_id`)",
        "CREATE INDEX IF NOT EXISTS `index_series_categories_sort_order` ON `series_categories` (`sort_order`)",
        "CREATE TABLE IF NOT EXISTS `series` (`series_id` INTEGER NOT NULL, `category_id` TEXT NOT NULL, `name` TEXT NOT NULL, `cover` TEXT, `plot` TEXT, `cast` TEXT, `director` TEXT, `genre` TEXT, `release_date` TEXT, `rating` TEXT, `youtube_trailer` TEXT, `last_modified_epoch_ms` INTEGER, PRIMARY KEY(`series_id`))",
        "CREATE INDEX IF NOT EXISTS `index_series_category_id_name` ON `series` (`category_id`, `name`)",
        "CREATE INDEX IF NOT EXISTS `index_series_category_id_series_id` ON `series` (`category_id`, `series_id`)",
        "CREATE VIRTUAL TABLE IF NOT EXISTS `series_fts` USING FTS4(`name` TEXT NOT NULL, `category_id` TEXT NOT NULL, content=`series`)",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_series_fts_BEFORE_UPDATE BEFORE UPDATE ON `series` BEGIN DELETE FROM `series_fts` WHERE `docid`=OLD.`rowid`; END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_series_fts_BEFORE_DELETE BEFORE DELETE ON `series` BEGIN DELETE FROM `series_fts` WHERE `docid`=OLD.`rowid`; END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_series_fts_AFTER_UPDATE AFTER UPDATE ON `series` BEGIN INSERT INTO `series_fts`(`docid`, `name`, `category_id`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category_id`); END",
        "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_series_fts_AFTER_INSERT AFTER INSERT ON `series` BEGIN INSERT INTO `series_fts`(`docid`, `name`, `category_id`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`category_id`); END",
        "CREATE TABLE IF NOT EXISTS `series_episodes` (`series_id` INTEGER NOT NULL, `season` INTEGER NOT NULL, `episode_num` INTEGER NOT NULL, `episode_id` INTEGER NOT NULL, `title` TEXT NOT NULL, `container_extension` TEXT, `plot` TEXT, `duration` TEXT, `rating` TEXT, PRIMARY KEY(`series_id`, `season`, `episode_num`))",
        "CREATE INDEX IF NOT EXISTS `index_series_episodes_series_id_season_episode_num` ON `series_episodes` (`series_id`, `season`, `episode_num`)",
        "CREATE INDEX IF NOT EXISTS `index_series_episodes_episode_id` ON `series_episodes` (`episode_id`)",
    )
}

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MigrationsV1ToV2.SQL.forEach { sql -> db.execSQL(sql) }
    }
}

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS favorites_new (" +
                "content_type TEXT NOT NULL, item_kind TEXT NOT NULL, stream_id INTEGER NOT NULL, " +
                "title TEXT NOT NULL DEFAULT '', image_url TEXT, category_id TEXT, container_extension TEXT, " +
                "series_id INTEGER, season INTEGER, episode_num INTEGER, created_at_epoch_ms INTEGER NOT NULL, " +
                "updated_at_epoch_ms INTEGER NOT NULL, PRIMARY KEY(content_type, item_kind, stream_id))",
        )
        db.execSQL(
            "INSERT INTO favorites_new(content_type, item_kind, stream_id, title, created_at_epoch_ms, updated_at_epoch_ms) " +
                "SELECT content_type, content_type, stream_id, '', created_at_epoch_ms, updated_at_epoch_ms FROM favorites",
        )
        db.execSQL("DROP TABLE favorites")
        db.execSQL("ALTER TABLE favorites_new RENAME TO favorites")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_favorites_updated_at_epoch_ms ON favorites(updated_at_epoch_ms)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS watch_history_new (" +
                "content_type TEXT NOT NULL, item_kind TEXT NOT NULL, stream_id INTEGER NOT NULL, " +
                "title TEXT NOT NULL DEFAULT '', image_url TEXT, category_id TEXT, container_extension TEXT, " +
                "series_id INTEGER, season INTEGER, episode_num INTEGER, last_watched_epoch_ms INTEGER NOT NULL, " +
                "last_position_ms INTEGER NOT NULL, duration_ms INTEGER NOT NULL, PRIMARY KEY(content_type, item_kind, stream_id))",
        )
        db.execSQL(
            "INSERT INTO watch_history_new(content_type, item_kind, stream_id, title, last_watched_epoch_ms, last_position_ms, duration_ms) " +
                "SELECT content_type, content_type, stream_id, '', last_watched_epoch_ms, last_position_ms, duration_ms FROM watch_history",
        )
        db.execSQL("DROP TABLE watch_history")
        db.execSQL("ALTER TABLE watch_history_new RENAME TO watch_history")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_watch_history_last_watched_epoch_ms ON watch_history(last_watched_epoch_ms)")
    }
}
