package com.streamflow.iptv.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.streamflow.iptv.data.local.dao.FavoriteChannelDao
import com.streamflow.iptv.data.local.dao.LiveCategoryDao
import com.streamflow.iptv.data.local.dao.LiveChannelDao
import com.streamflow.iptv.data.local.dao.SeriesCategoryDao
import com.streamflow.iptv.data.local.dao.SeriesDao
import com.streamflow.iptv.data.local.dao.SeriesEpisodeDao
import com.streamflow.iptv.data.local.dao.VodCategoryDao
import com.streamflow.iptv.data.local.dao.VodItemDao
import com.streamflow.iptv.data.local.dao.WatchHistoryDao
import com.streamflow.iptv.data.local.entity.FavoriteChannelEntity
import com.streamflow.iptv.data.local.entity.LiveCategoryEntity
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import com.streamflow.iptv.data.local.entity.LiveChannelFtsEntity
import com.streamflow.iptv.data.local.entity.SeriesCategoryEntity
import com.streamflow.iptv.data.local.entity.SeriesEntity
import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import com.streamflow.iptv.data.local.entity.SeriesFtsEntity
import com.streamflow.iptv.data.local.entity.VodCategoryEntity
import com.streamflow.iptv.data.local.entity.VodItemEntity
import com.streamflow.iptv.data.local.entity.VodItemFtsEntity
import com.streamflow.iptv.data.local.entity.WatchHistoryEntity

@Database(
    entities = [
        LiveCategoryEntity::class,
        LiveChannelEntity::class,
        LiveChannelFtsEntity::class,
        FavoriteChannelEntity::class,
        WatchHistoryEntity::class,
        VodCategoryEntity::class,
        VodItemEntity::class,
        VodItemFtsEntity::class,
        SeriesCategoryEntity::class,
        SeriesEntity::class,
        SeriesFtsEntity::class,
        SeriesEpisodeEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun liveCategoryDao(): LiveCategoryDao

    abstract fun liveChannelDao(): LiveChannelDao

    abstract fun favoriteChannelDao(): FavoriteChannelDao

    abstract fun watchHistoryDao(): WatchHistoryDao

    abstract fun vodCategoryDao(): VodCategoryDao

    abstract fun vodItemDao(): VodItemDao

    abstract fun seriesCategoryDao(): SeriesCategoryDao

    abstract fun seriesDao(): SeriesDao

    abstract fun seriesEpisodeDao(): SeriesEpisodeDao

    companion object {
        const val DATABASE_NAME: String = "streamflowtv.db"

        // Forward-only migrations. Add Migration(N, N+1) entries here; never downgrade-destructively.
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
                .addMigrations(*MIGRATIONS)
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
        }
    }
}
