package com.streamflow.iptv.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XtreamCatalogServiceParsingTest {

    private val service = XtreamCatalogService(json = Json { ignoreUnknownKeys = true; isLenient = true })

    @Test
    fun buildActionUrl_addsCategoryFilterOnlyWhenProvided() {
        val unfiltered = service.buildActionUrl(
            "panel.example.com:8080",
            "user",
            "pass",
            XtreamCatalogService.ACTION_GET_LIVE_STREAMS,
        )
        assertNull(unfiltered?.queryParameter("category_id"))

        val filtered = service.buildActionUrl(
            "panel.example.com:8080",
            "user",
            "pass",
            XtreamCatalogService.ACTION_GET_VOD_STREAMS,
            categoryId = "42",
        )
        assertEquals("42", filtered?.queryParameter("category_id"))
        assertEquals("get_vod_streams", filtered?.queryParameter("action"))
        assertEquals("user", filtered?.queryParameter("username"))
    }

    @Test
    fun parseCategory_handlesStringIdsAndMissingFields() {
        val element = Json.parseToJsonElement("""{"category_id":"12","category_name":"Sports","parent_id":"0"}""").jsonObject
        val category = service.parseCategory(element)
        requireNotNull(category)
        assertEquals("12", category.categoryId)
        assertEquals("Sports", category.categoryName)
        assertEquals(0, category.parentId)
    }

    @Test
    fun parseChannel_toleratesMixedTypesAndNullLikeValues() {
        val element = Json.parseToJsonElement(
            """{"num":"7","name":"News HD","stream_type":"live","stream_id":"1001","stream_icon":"N/A","epg_channel_id":null,"added":"1700000000","category_id":5,"custom_sid":"","tv_archive":"1","direct_source":"","container_extension":"ts"}"""
        ).jsonObject
        val channel = service.parseChannel(element)
        requireNotNull(channel)
        assertEquals(1001, channel.streamId)
        assertEquals("5", channel.categoryId)
        assertEquals("News HD", channel.name)
        assertEquals(7, channel.number)
        assertEquals(1700000000L, channel.addedEpochSeconds)
        assertEquals(1, channel.tvArchive)
        assertNull(channel.streamIcon)
        assertNull(channel.epgChannelId)
        assertNull(channel.directSource)
    }

    @Test
    fun parseChannel_returnsNullWhenRequiredFieldsMissing() {
        val missingId = Json.parseToJsonElement("""{"name":"No id","category_id":"1"}""").jsonObject
        val missingName = Json.parseToJsonElement("""{"stream_id":10,"category_id":"1"}""").jsonObject
        assertNull(service.parseChannel(missingId))
        assertNull(service.parseChannel(missingName))
    }

    @Test
    fun parseVodAndSeriesItems_tolerateMixedTypes() {
        val vod = Json.parseToJsonElement("""{"stream_id":"77","name":"Movie","category_id":2,"rating":8.5,"added":"1700","container_extension":"mp4"}""").jsonObject
        val vodItem = service.parseVodItem(vod)
        requireNotNull(vodItem)
        assertEquals(77, vodItem.streamId)
        assertEquals("2", vodItem.categoryId)
        assertEquals("8.5", vodItem.rating)

        val series = Json.parseToJsonElement("""{"series_id":"9","name":"Show","category_id":"3","cover":"N/A","last_modified":"1700"}""").jsonObject
        val seriesItem = service.parseSeriesItem(series)
        requireNotNull(seriesItem)
        assertEquals(9, seriesItem.seriesId)
        assertEquals(1700000L, seriesItem.lastModifiedEpochMs)
        assertNull(seriesItem.cover)
    }

    @Test
    fun parseSeriesEpisode_readsNestedInfoFields() {
        val ep = Json.parseToJsonElement("""{"id":"501","episode_num":"2","season":"1","title":"Pilot","container_extension":"mkv","info":{"duration":"45m","plot":"x"}}""").jsonObject
        val parsed = service.parseSeriesEpisode(ep.copyWithSeriesId(9))
        requireNotNull(parsed)
        assertEquals(9, parsed.seriesId)
        assertEquals(501, parsed.episodeId)
        assertEquals(2, parsed.episodeNum)
        assertEquals("45m", parsed.duration)
    }

    @Test
    fun seriesEpisodePayload_distinguishesAuthoritativeEmptyFromMalformed() {
        val empty = Json.parseToJsonElement("""{"episodes":{}}""")
        val malformed = Json.parseToJsonElement("""{"info":{}}""")
        assertEquals(true, service.isAuthoritativeSeriesEpisodePayload(empty))
        assertEquals(false, service.isAuthoritativeSeriesEpisodePayload(malformed))
        val malformedSeason = Json.parseToJsonElement("""{"episodes":{"1":"not-an-array"}}""")
        assertEquals(false, service.isAuthoritativeSeriesEpisodePayload(malformedSeason))
    }

    @Test
    fun seriesEpisodeParserForcesRequestedSeriesIdentity() {
        val ep = Json.parseToJsonElement(
            """{"series_id":99,"id":501,"episode_num":2,"season":1,"title":"Pilot"}""",
        ).jsonObject
        val parsed = service.parseSeriesEpisode(ep, fallbackSeriesId = 9)
        requireNotNull(parsed)
        assertEquals(9, parsed.seriesId)
    }
}

private fun kotlinx.serialization.json.JsonObject.copyWithSeriesId(seriesId: Int): kotlinx.serialization.json.JsonObject =
    kotlinx.serialization.json.JsonObject(this + ("series_id" to kotlinx.serialization.json.JsonPrimitive(seriesId)))
