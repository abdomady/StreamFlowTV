package com.streamflow.iptv.data.local

import org.junit.Assert.assertTrue
import org.junit.Test

class MigrationsTest {
    @Test
    fun migration1To2_containsContentTypeAndNewTables() {
        val sql = MigrationsV1ToV2.SQL.joinToString("\n")
        assertTrue(sql.contains("favorites_new"))
        assertTrue(sql.contains("content_type"))
        assertTrue(sql.contains("vod_categories"))
        assertTrue(sql.contains("vod_items"))
        assertTrue(sql.contains("series_categories"))
        assertTrue(sql.contains("series_episodes"))
        assertTrue(sql.contains("vod_items_fts"))
        assertTrue(sql.contains("series_fts"))
    }
}
