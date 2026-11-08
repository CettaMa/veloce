package com.example.gpsspeedlogger.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTileSourcesTest {

    @Test
    fun darkMatterStyleUrl_pointsToCartoGlVectorBasemap() {
        val url = MapTileSources.DARK_MATTER_GL_STYLE_URL
        assertTrue(
            "Style URL should point to the CARTO GL vector basemap",
            url.contains("basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json")
        )
    }

    @Test
    fun darkMatterStyleUrl_carriesTheConfiguredApiKey() {
        // The key itself is build-time config (local.properties -> BuildConfig),
        // not a literal pinned here — just assert the URL actually embeds it.
        assertTrue(MapTileSources.CARTO_API_KEY.isNotBlank())
        assertEquals(
            "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json?api_key=${MapTileSources.CARTO_API_KEY}",
            MapTileSources.DARK_MATTER_GL_STYLE_URL
        )
    }

    @Test
    fun apiKey_isNotAPlaceholderValue() {
        assertFalse(MapTileSources.CARTO_API_KEY.equals("null", ignoreCase = true))
    }
}
