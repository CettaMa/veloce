package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.utils.LocationUtils
import kotlin.math.abs
import kotlin.math.max

/**
 * Douglas–Peucker polyline simplification for track rendering.
 *
 * Epsilon is derived from the current zoom so the simplified line never
 * deviates more than ~1 px from the true path. Endpoints, the max-speed point,
 * and every segment boundary are pinned (never dropped), so the visual result
 * preserves route structure and the speed heatmap's watermark point.
 */
object TrackSimplifier {

    /**
     * @param zoom current map zoom
     * @param metersPerPixelGeographic approximate meters per screen pixel at lat
     * @param maxDeviationPx target visual deviation in screen pixels
     */
    fun simplify(
        points: List<LocationPoint>,
        zoom: Double,
        metersPerPixelGeographic: Double = metersPerPixelAt(zoom, 45.0, 256),
        maxDeviationPx: Double = 1.2
    ): List<LocationPoint> {
        if (points.size < 3) return points

        // Epsilon in degrees ~ meters-per-pixel * allowed px, converted to a
        // latitude-degree-equivalent epsilon. We simplify in a flat local
        // projection to keep metros meaningful.
        val epsPxMeters = metersPerPixelGeographic * maxDeviationPx
        val keep = BooleanArray(points.size) { false }

        // Pin every segment boundary and the global max-speed point.
        val pinned = HashSet<Int>()
        for (i in points.indices) {
            val boundary = i == 0 || i == points.size - 1 ||
                    points[i].segmentIndex != points[i - 1].segmentIndex
            if (boundary) pinned.add(i)
        }
        var maxSpeedIdx = 0
        var maxSpeed = -1f
        for (i in points.indices) {
            val s = points[i].gpsSpeedMps ?: 0f
            if (s > maxSpeed) { maxSpeed = s; maxSpeedIdx = i }
        }
        pinned.add(maxSpeedIdx)

        // Douglas–Peucker per segment, seeded with pinned points.
        fun dSimplify(start: Int, end: Int) {
            keep[start] = true
            keep[end] = true
            if (end - start < 2) return

            var maxDev = -1.0
            var worstIdx = -1
            for (i in start + 1 until end) {
                val dev = perpendicularDeviationMeters(points[start], points[end], points[i])
                if (dev > maxDev) { maxDev = dev; worstIdx = i }
            }
            if (maxDev > epsPxMeters) {
                dSimplify(start, worstIdx)
                dSimplify(worstIdx, end)
            } else {
                // Ensure pinned points between start..end survive.
                for (p in pinned) if (p in (start + 1) until end) keep[p] = true
            }
        }

        // Simplify within each contiguous segment.
        var segStart = 0
        for (i in 1..points.size) {
            if (i == points.size || points[i].segmentIndex != points[segStart].segmentIndex) {
                dSimplify(segStart, i - 1)
                segStart = i
            }
        }

        return points.filterIndexed { idx, _ -> keep[idx] || pinned.contains(idx) }
    }

    /** Perpendicular distance in meters from [p] to the great-circle chord [a]–[b]. */
    fun perpendicularDeviationMeters(a: LocationPoint, b: LocationPoint, p: LocationPoint): Double {
        return perpendicularDeviationMeters(px(a), py(a), px(b), py(b), px(p), py(p))
    }

    private fun px(p: LocationPoint): Double = p.longitude
    private fun py(p: LocationPoint): Double = p.latitude

    /** Equirectangular-style flat deviation in meters around the centroid. */
    private fun perpendicularDeviationMeters(
        ax: Double, ay: Double, bx: Double, by: Double, px: Double, py: Double
    ): Double {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0.0) {
            // Same endpoints: distance to the point is the distance from endpoint.
            return haversineMeters(ax, ay, px, py)
        }
        // Project p onto segment, clamp to [0,1].
        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0.0, 1.0)
        val cx = ax + t * dx
        val cy = ay + t * dy
        return haversineMeters(cx, cy, px, py)
    }

    private fun haversineMeters(lon1: Double, lat1: Double, lon2: Double, lat2: Double): Double =
        LocationUtils.calculateHaversineDistance(lat1, lon1, lat2, lon2)

    /** Approximate ground meters per screen pixel at a lat/lon for a 256 px tile. */
    fun metersPerPixelAt(zoom: Double, latitudeDeg: Double = 45.0, tileSize: Int = 256): Double {
        val latRad = Math.toRadians(latitudeDeg)
        val circumference = 40075016.686
        return (circumference * kotlin.math.cos(latRad)) / (tileSize * (1L shl zoom.toInt()) * 1.0)
    }

    /** Max perpendicular deviation (meters) of the simplified result from the original. */
    fun maxDeviationMeters(original: List<LocationPoint>, simplified: List<LocationPoint>): Double {
        if (simplified.isEmpty()) return 0.0
        var worst = 0.0
        for (p in original) {
            // Find dev to nearest simplified segment.
            var bestDev = Double.MAX_VALUE
            for (i in 0 until max(0, simplified.size - 1)) {
                val d = perpendicularDeviationMeters(simplified[i], simplified[i + 1], p)
                if (d < bestDev) bestDev = d
            }
            if (bestDev < Double.MAX_VALUE && bestDev > worst) worst = bestDev
        }
        return worst
    }
}