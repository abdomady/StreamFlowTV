package com.streamflow.iptv.domain.model

data class LiveCategory(
    val categoryId: String,
    val categoryName: String,
    val parentId: Int? = null,
)

data class LiveChannel(
    val streamId: Int,
    val categoryId: String,
    val name: String,
    val streamIcon: String? = null,
    val epgChannelId: String? = null,
    val streamType: String? = null,
    val containerExtension: String? = null,
    val tvArchive: Int? = null,
    val directSource: String? = null,
    val addedEpochSeconds: Long? = null,
    val customSid: String? = null,
    val number: Int? = null,
)

data class SyncReport(
    val categoriesUpserted: Int,
    val categoriesDeleted: Int,
    val channelsUpserted: Int,
    val channelsDeleted: Int,
    val invalidChannelsSkipped: Int,
)

sealed class SyncResult {
    data class Success(val report: SyncReport) : SyncResult()

    data class Failure(
        val message: String,
        val cause: Throwable? = null,
    ) : SyncResult()
}
