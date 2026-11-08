package com.example.gpsspeedlogger.ui.map

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.TrackSimplifier
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.utils.MapTileSources
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

private const val TRACK_SOURCE = "track_source"
private const val TRACK_GLOW = "track_glow"
private const val TRACK_CORE = "track_core"
private const val POS_SOURCE = "pos_source"
private const val POS_GLOW = "pos_glow"
private const val POS_CORE = "pos_core"
private const val SCRUB_SOURCE = "scrub_source"
private const val SCRUB_GLOW = "scrub_glow"
private const val SCRUB_CORE = "scrub_core"

// Speed-heatmap gradient stops (low -> mid -> high) mirror theme/Color.kt's
// SecondaryCyan / PrimaryLime / CriticalRed exactly, so the track, the live
// position dot, and the scrubber pin agree with HeatmapLegend's gradient.
private val COLOR_TEAL = Color.parseColor("#00E5FF")
private val COLOR_AMBER = Color.parseColor("#D8FF3E")
private val COLOR_CORAL = Color.parseColor("#FF3B30")
private val COLOR_WHITE = Color.parseColor("#E7ECF2")

private const val STYLE_LOAD_TIMEOUT_MS = 8000L

/**
 * Renders the CARTO Dark Matter vector basemap (MapLibre GL) inside Compose and
 * draws the speed-heatmap track, live position dot, and scrubber pin as native
 * MapLibre GL layers. Strengthened offline: if the style JSON fails to load
 * (e.g. airplane mode), a Critical Red banner with RETRY appears and the track,
 * position dot and scrubber still render over a plain Obsidian canvas.
 */
@Composable
fun SpeedMapView(
    controller: SpeedMapController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var styleState by remember { mutableIntStateOf(0) } // 0 loading, 1 loaded, -1 error
    var attempt by remember { mutableIntStateOf(0) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    LaunchedEffect(lifecycleOwner, attempt) {
        mapView.getMapAsync { map ->
            var loaded = false
            val timeoutJob = scope.launch {
                delay(STYLE_LOAD_TIMEOUT_MS)
                if (!loaded) {
                    styleState = -1
                    // Fall back to an empty style so the track still renders
                    // over a plain Obsidian canvas while offline.
                    map.setStyle(Style.Builder()) { emptyStyle ->
                        controller.attach(map, emptyStyle)
                    }
                }
            }
            map.setStyle(MapTileSources.DARK_MATTER_GL_STYLE_URL) { style ->
                loaded = true
                timeoutJob.cancel()
                styleState = 1
                controller.attach(map, style)
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onStart(); mapView.onResume()
        } else if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy() // single onDestroy (removed from the observer)
        }
    }

    Box(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // Style-error banner with RETRY + a button to fall back to an empty canvas.
        if (styleState == -1) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                color = CriticalRed,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BASEMAP UNAVAILABLE",
                        color = OnSurfaceText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        color = SurfaceCardHigh,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { attempt++ }
                    ) {
                        Text(
                            text = "RETRY",
                            color = PrimaryLime,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Imperative controller for a [SpeedMapView]. Calling the setters whenever the
 * track / position / scrubber data changes updates the vector layers live.
 */
class SpeedMapController(context: Context) {
    private val density: Float = context.resources.displayMetrics.density

    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var currentZoom: Double = 15.0

    var points: List<LocationPoint> = emptyList()
        private set
    var maxSpeedKmh: Float = 0f
        private set

    fun attach(map: MapLibreMap, style: Style) {
        this.map = map
        this.style = style
        map.setMinZoomPreference(2.0)
        currentZoom = map.cameraPosition.zoom
        // Re-render track when camera moves or finishes idle so simplification adjusts accurately to current view
        map.addOnCameraIdleListener {
            if (kotlin.math.abs(map.cameraPosition.zoom - currentZoom) >= 0.5) {
                currentZoom = map.cameraPosition.zoom
                renderTrack()
            }
        }
        map.addOnCameraMoveListener {
            currentZoom = map.cameraPosition.zoom
        }
        createLayers(style)
        renderTrack()
    }

    // ---- Track (speed heatmap) ---------------------------------------------

    fun setTrack(points: List<LocationPoint>, maxSpeedKmh: Float) {
        this.points = points
        this.maxSpeedKmh = maxSpeedKmh
        renderTrack()
    }

    private fun renderTrack() {
        val s = style ?: return
        val src = s.getSourceAs<GeoJsonSource>(TRACK_SOURCE) ?: return
        if (points.size < 2) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            return
        }

        val effectiveMax = if (maxSpeedKmh > 10f) maxSpeedKmh else {
            val calc = points.maxOfOrNull { (it.gpsSpeedMps ?: it.calculatedSpeedMps ?: 0f) * 3.6f } ?: 25f
            max(calc, 25f)
        }
        // Preserve points accurately: for tracks under 3000 points, keep full precision without aggressive dropping.
        // For larger tracks, simplify with a very tight tolerance (0.5 px) so the actual path is accurately represented.
        val renderPoints = if (points.size <= 2500) {
            points
        } else {
            val centerLat = points.map { it.latitude }.average()
            TrackSimplifier.simplify(
                points,
                zoom = currentZoom,
                metersPerPixelGeographic = TrackSimplifier.metersPerPixelAt(currentZoom, centerLat),
                maxDeviationPx = 0.5
            )
        }
        if (renderPoints.size < 2) {
            src.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            return
        }

        // One LineString per run of consecutive equal segmentIndex; no geometry
        // is ever drawn across a segment boundary.
        val features = ArrayList<Feature>(renderPoints.size)
        var runStart = 0
        for (i in 1..renderPoints.size) {
            val boundary = i == renderPoints.size ||
                    renderPoints[i].segmentIndex != renderPoints[runStart].segmentIndex
            if (!boundary) continue

            val seg = renderPoints.subList(runStart, i)
            runStart = i
            if (seg.size < 2) continue

            for (j in 0 until seg.size - 1) {
                val a = seg[j]
                val b = seg[j + 1]
                val speed = ((a.gpsSpeedMps ?: a.calculatedSpeedMps ?: 0f) * 3.6f +
                        (b.gpsSpeedMps ?: b.calculatedSpeedMps ?: 0f) * 3.6f) / 2f
                val ratio = (speed / effectiveMax).coerceIn(0f, 1f)
                val feature = Feature.fromGeometry(
                    LineString.fromLngLats(listOf(
                        Point.fromLngLat(a.longitude, a.latitude),
                        Point.fromLngLat(b.longitude, b.latitude)
                    ))
                )
                feature.addNumberProperty("ratio", ratio)
                features.add(feature)
            }
        }
        src.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    // ---- Live position dot ---------------------------------------------------

    fun setPosition(lat: Double, lon: Double) {
        style?.getSourceAs<GeoJsonSource>(POS_SOURCE)?.setGeoJson(
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(lon, lat)))
        )
    }

    fun clearPosition() {
        style?.getSourceAs<GeoJsonSource>(POS_SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    // ---- Scrubber pin ---------------------------------------------------------

    fun setScrubber(lat: Double, lon: Double) {
        style?.getSourceAs<GeoJsonSource>(SCRUB_SOURCE)?.setGeoJson(
            FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(lon, lat)))
        )
        map?.animateCamera(CameraUpdateFactory.newLatLng(LatLng(lat, lon)))
    }

    fun clearScrubber() {
        style?.getSourceAs<GeoJsonSource>(SCRUB_SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    // ---- Camera -------------------------------------------------------------

    fun animateTo(lat: Double, lon: Double, zoom: Double? = null) {
        val m = map ?: return
        val target = LatLng(lat, lon)
        if (zoom != null) m.animateCamera(CameraUpdateFactory.newLatLngZoom(target, zoom))
        else m.animateCamera(CameraUpdateFactory.newLatLng(target))
    }

    fun fitBounds(points: List<LocationPoint>, paddingPx: Int = 48) {
        val m = map ?: return
        if (points.isEmpty()) return
        val builder = org.maplibre.android.geometry.LatLngBounds.Builder()
        points.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        m.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), paddingPx))
    }

    /** Zooms the camera in by one discrete step from its current position. */
    fun zoomIn() {
        map?.animateCamera(CameraUpdateFactory.zoomIn())
    }

    /** Zooms the camera out by one discrete step from its current position. */
    fun zoomOut() {
        map?.animateCamera(CameraUpdateFactory.zoomOut())
    }

    // ---- Layer wiring ----------------------------------------------------------

    private fun createLayers(style: Style) {
        if (style.getSource(TRACK_SOURCE) == null) style.addSource(GeoJsonSource(TRACK_SOURCE))
        if (style.getSource(POS_SOURCE) == null) style.addSource(GeoJsonSource(POS_SOURCE))
        if (style.getSource(SCRUB_SOURCE) == null) style.addSource(GeoJsonSource(SCRUB_SOURCE))

        val speedColor = Expression.interpolate(
            Expression.linear(),
            Expression.get("ratio"),
            Expression.stop(0f, Expression.color(COLOR_TEAL)),
            Expression.stop(0.5f, Expression.color(COLOR_AMBER)),
            Expression.stop(1f, Expression.color(COLOR_CORAL))
        )

        val trackGlowWidth = Expression.interpolate(
            Expression.linear(),
            Expression.zoom(),
            Expression.stop(2.0, 4f * density),
            Expression.stop(13.0, 5f * density),
            Expression.stop(17.0, 9f * density),
            Expression.stop(20.0, 12f * density)
        )
        val trackCoreWidth = Expression.interpolate(
            Expression.linear(),
            Expression.zoom(),
            Expression.stop(2.0, 1.2f * density),
            Expression.stop(13.0, 1.6f * density),
            Expression.stop(16.0, 2.6f * density),
            Expression.stop(20.0, 3.6f * density)
        )

        if (style.getLayer(TRACK_GLOW) == null) {
            style.addLayer(
                LineLayer(TRACK_GLOW, TRACK_SOURCE).withProperties(
                    PropertyFactory.lineWidth(trackGlowWidth),
                    PropertyFactory.lineColor(speedColor),
                    PropertyFactory.lineOpacity(0.18f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                )
            )
        }
        if (style.getLayer(TRACK_CORE) == null) {
            style.addLayer(
                LineLayer(TRACK_CORE, TRACK_SOURCE).withProperties(
                    PropertyFactory.lineWidth(trackCoreWidth),
                    PropertyFactory.lineColor(speedColor),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                )
            )
        }

        if (style.getLayer(POS_GLOW) == null) {
            style.addLayer(
                CircleLayer(POS_GLOW, POS_SOURCE).withProperties(
                    PropertyFactory.circleRadius(14f * density),
                    PropertyFactory.circleColor(COLOR_TEAL.toArgbString()),
                    PropertyFactory.circleOpacity(0.20f)
                )
            )
        }
        if (style.getLayer(POS_CORE) == null) {
            style.addLayer(
                CircleLayer(POS_CORE, POS_SOURCE).withProperties(
                    PropertyFactory.circleRadius(4.5f * density),
                    PropertyFactory.circleColor(COLOR_TEAL.toArgbString()),
                    PropertyFactory.circleStrokeWidth(1.5f * density),
                    PropertyFactory.circleStrokeColor(COLOR_WHITE.toArgbString())
                )
            )
        }

        if (style.getLayer(SCRUB_GLOW) == null) {
            style.addLayer(
                CircleLayer(SCRUB_GLOW, SCRUB_SOURCE).withProperties(
                    PropertyFactory.circleRadius(12f * density),
                    PropertyFactory.circleColor(COLOR_AMBER.toArgbString()),
                    PropertyFactory.circleOpacity(0.20f)
                )
            )
        }
        if (style.getLayer(SCRUB_CORE) == null) {
            style.addLayer(
                CircleLayer(SCRUB_CORE, SCRUB_SOURCE).withProperties(
                    PropertyFactory.circleRadius(3.5f * density),
                    PropertyFactory.circleColor(COLOR_AMBER.toArgbString()),
                    PropertyFactory.circleStrokeWidth(1.5f * density),
                    PropertyFactory.circleStrokeColor(COLOR_WHITE.toArgbString())
                )
            )
        }
    }

    private fun Int.toArgbString(): String = String.format("#%06X", 0xFFFFFF and this)
}