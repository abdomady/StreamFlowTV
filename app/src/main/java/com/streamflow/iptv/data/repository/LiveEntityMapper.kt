package com.streamflow.iptv.data.repository

import com.streamflow.iptv.data.local.entity.LiveCategoryEntity
import com.streamflow.iptv.data.local.entity.LiveChannelEntity
import com.streamflow.iptv.domain.model.LiveCategory
import com.streamflow.iptv.domain.model.LiveChannel

internal fun LiveCategoryEntity.toDomain(): LiveCategory = LiveCategory(
    categoryId = categoryId,
    categoryName = categoryName,
    parentId = parentId,
)

internal fun LiveChannelEntity.toDomain(): LiveChannel = LiveChannel(
    streamId = streamId,
    categoryId = categoryId,
    name = channelName,
    streamIcon = streamIcon,
    epgChannelId = epgChannelId,
    streamType = streamType,
    containerExtension = containerExtension,
    tvArchive = tvArchive,
    directSource = directSource,
    addedEpochSeconds = addedEpochSeconds,
    customSid = customSid,
    number = number,
)
