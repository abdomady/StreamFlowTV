package com.streamflow.iptv.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.streamflow.iptv.data.local.entity.SeriesEpisodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesEpisodeDao {

    @Query(
        """
        SELECT * FROM series_episodes
        WHERE series_id = :seriesId
        ORDER BY season ASC, episode_num ASC, episode_id ASC
        """,
    )
    fun observeBySeries(seriesId: Int): Flow<List<SeriesEpisodeEntity>>

    @Query("SELECT series_id FROM series_episodes WHERE episode_id = :episodeId LIMIT 1")
    suspend fun getSeriesIdForEpisode(episodeId: Int): Int?

    @Query("SELECT * FROM series_episodes WHERE series_id = :seriesId")
    suspend fun getAllForSeries(seriesId: Int): List<SeriesEpisodeEntity>

    @Query("SELECT COUNT(*) FROM series_episodes WHERE series_id = :seriesId")
    suspend fun countForSeries(seriesId: Int): Int

    @Query("SELECT episode_id FROM series_episodes")
    suspend fun getAllEpisodeIds(): List<Int>

    @Query("SELECT DISTINCT series_id FROM series_episodes")
    suspend fun getSeriesIdsWithEpisodes(): List<Int>

    @Upsert
    suspend fun upsertAll(episodes: List<SeriesEpisodeEntity>)

    @Query(
        """
        DELETE FROM series_episodes
        WHERE series_id = :seriesId AND season = :season AND episode_num = :episodeNum
        """,
    )
    suspend fun deleteEpisode(seriesId: Int, season: Int, episodeNum: Int)

    @Query("DELETE FROM series_episodes WHERE series_id = :seriesId")
    suspend fun deleteBySeriesId(seriesId: Int)

    @Query("DELETE FROM series_episodes")
    suspend fun clearAll()
}
