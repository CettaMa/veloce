package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.Session
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GeoJsonSerializer {

    private val json = Json { prettyPrint = true }

    private fun getIsoFormatter(): SimpleDateFormat {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    /**
     * Serializes session tracks and markers into RFC 7946 GeoJSON FeatureCollection.
     */
    fun exportToStream(
        outputStream: OutputStream,
        session: Session?,
        points: List<LocationPoint>,
        markers: List<Marker> = emptyList()
    ) {
        val isoFormat = getIsoFormatter()

        val features = buildJsonArray {
            // 1. LineString features per segment
            val segments = points.groupBy { it.segmentIndex }.toSortedMap()
            for ((segIndex, segPoints) in segments) {
                if (segPoints.isEmpty()) continue

                val coordinates = buildJsonArray {
                    for (p in segPoints) {
                        add(buildJsonArray {
                            add(JsonPrimitive(p.longitude))
                            add(JsonPrimitive(p.latitude))
                            add(JsonPrimitive(p.altitudeMeters))
                        })
                    }
                }

                val timestamps = buildJsonArray {
                    for (p in segPoints) {
                        add(JsonPrimitive(p.timestampUtc))
                    }
                }

                var speedSum = 0.0
                var speedCount = 0
                var maxSpeed = 0f

                val speedsMps = buildJsonArray {
                    for (p in segPoints) {
                        val speed = p.gpsSpeedMps ?: p.calculatedSpeedMps
                        if (speed != null) {
                            add(JsonPrimitive(speed))
                            speedSum += speed
                            speedCount++
                            if (speed > maxSpeed) maxSpeed = speed
                        } else {
                            add(JsonNull)
                        }
                    }
                }

                val lineFeature = buildJsonObject {
                    put("type", "Feature")
                    put("geometry", buildJsonObject {
                        put("type", "LineString")
                        put("coordinates", coordinates)
                    })
                    put("properties", buildJsonObject {
                        put("sessionId", session?.id ?: "")
                        put("segmentIndex", segIndex)
                        put("pointCount", segPoints.size)
                        put("startTime", isoFormat.format(Date(segPoints.first().timestampUtc)))
                        put("endTime", isoFormat.format(Date(segPoints.last().timestampUtc)))
                        put("avgSpeedMps", if (speedCount > 0) speedSum / speedCount else 0.0)
                        put("maxSpeedMps", maxSpeed.toDouble())
                        put("timestamps", timestamps)
                        put("speedsMps", speedsMps)
                    })
                }

                add(lineFeature)
            }

            // 2. Point features for markers
            for (marker in markers) {
                val pointFeature = buildJsonObject {
                    put("type", "Feature")
                    put("geometry", buildJsonObject {
                        put("type", "Point")
                        put("coordinates", buildJsonArray {
                            add(JsonPrimitive(marker.longitude))
                            add(JsonPrimitive(marker.latitude))
                        })
                    })
                    put("properties", buildJsonObject {
                        put("sessionId", marker.sessionId)
                        put("type", marker.type.name)
                        put("label", marker.label ?: "")
                        put("timestampUtc", marker.timestampUtc)
                        put("time", isoFormat.format(Date(marker.timestampUtc)))
                    })
                }
                add(pointFeature)
            }
        }

        val root = buildJsonObject {
            put("type", "FeatureCollection")
            put("features", features)
        }

        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.write(json.encodeToString(JsonObject.serializer(), root))
            writer.flush()
        }
    }
}
