package com.streamflow.iptv.domain.model

data class VodCategory(
    val categoryId: String,
    val categoryName: String,
    val parentId: Int? = null,
)

data class VodItem(
    val streamId: Int,
    val categoryId: String,
    val name: String,
    val streamIcon: String? = null,
    val rating: String? = null,
    val containerExtension: String? = null,
    val addedEpochSeconds: Long? = null,
    val youtubeTrailer: String? = null,
)

data class VodDetails(
    val streamId: Int,
    val title: String,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val rating: String? = null,
    val streamIcon: String? = null,
    val containerExtension: String? = null,
    val youtubeTrailer: String? = null,
)

data class SeriesCategory(
    val categoryId: String,
    val categoryName: String,
    val parentId: Int? = null,
)

data class SeriesItem(
    val seriesId: Int,
    val categoryId: String,
    val name: String,
    val cover: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val rating: String? = null,
    val youtubeTrailer: String? = null,
    val lastModifiedEpochMs: Long? = null,
)

data class SeriesEpisode(
    val seriesId: Int,
    val episodeId: Int,
    val season: Int,
    val episodeNum: Int,
    val title: String,
    val containerExtension: String? = null,
    val plot: String? = null,
    val duration: String? = null,
    val rating: String? = null,
)

data class SeriesInfo(
    val seriesId: Int,
    val episodes: List<SeriesEpisode> = emptyList(),
)

data class VodSyncReport(
    val categoriesUpserted: Int,
    val categoriesDeleted: Int,
    val itemsUpserted: Int,
    val itemsDeleted: Int,
    val invalidItemsSkipped: Int,
)

sealed class VodSyncResult {
    data class Success(val report: VodSyncReport) : VodSyncResult()

    data class Failure(
        val message: String,
        val cause: Throwable? = null,
    ) : VodSyncResult()
}

data class SeriesSyncReport(
    val categoriesUpserted: Int,
    val categoriesDeleted: Int,
    val seriesUpserted: Int,
    val seriesDeleted: Int,
    val episodesUpserted: Int,
    val episodesDeleted: Int,
    val invalidItemsSkipped: Int,
    val episodeSeriesFailures: Int = 0,
)

sealed class SeriesSyncResult {
    data class Success(val report: SeriesSyncReport) : SeriesSyncResult()

    data class Failure(
        val message: String,
        val cause: Throwable? = null,
    ) : SeriesSyncResult()
}
