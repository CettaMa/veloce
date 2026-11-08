package com.example.gpsspeedlogger.utils

import com.example.gpsspeedlogger.BuildConfig

/**
 * Map source configuration. Uses CARTO's MapLibre GL vector basemap (Dark
 * Matter) rendered on-device as vector tiles (no PNG raster watermark).
 *
 * The api_key authorizes the basemap and removes CARTO's logo/watermark. It
 * is injected at build time from `local.properties` (`CARTO_API_KEY=...`),
 * falling back to a public default so a fresh checkout builds with zero
 * setup — see [BuildConfig.CARTO_API_KEY] / app/build.gradle.kts.
 */
object MapTileSources {
    val CARTO_API_KEY: String = BuildConfig.CARTO_API_KEY

    /** MapLibre GL style (v8) describing the Dark Matter vector basemap. */
    val DARK_MATTER_GL_STYLE_URL: String =
        "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json?api_key=$CARTO_API_KEY"
}
