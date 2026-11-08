package com.example.gpsspeedlogger.ui.veloce.analytics

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.DriftAnalytics
import com.example.gpsspeedlogger.domain.PerformanceRuns
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * Benchmarks table: Timer header icon, GPS DOPPLER badge, displaySmall (28sp)
 * benchmark values, and inner tiles with VeloceRadius.Precision (4dp).
 */
@Composable
internal fun BenchmarksCard(
    points: List<LocationPoint>,
    unit: SpeedUnit,
    modifier: Modifier = Modifier
) {
    val accelRuns = remember(points) {
        runCatching { PerformanceRuns.detectAccelerations(points) }.getOrDefault(emptyList())
    }
    val brakeRuns = remember(points) {
        runCatching { PerformanceRuns.detectBraking(points) }.getOrDefault(emptyList())
    }
    val drift = remember(points) {
        runCatching { DriftAnalytics.analyze(points) }.getOrNull()?.takeIf { it.pairedCount > 0 }
    }

    val run0100 = accelRuns.firstOrNull { it.label == "0–100 km/h" }
    val run60130 = accelRuns.firstOrNull { it.label == "60–130 mph" }
    val brake100 = brakeRuns.firstOrNull { it.label == "100–0 km/h" }

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = PrimaryLime,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "BENCHMARKS & SENSORS",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "GPS DOPPLER",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryCyan
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            BenchmarkRow(
                title = "0–100 KM/H",
                subtitle = run0100?.let {
                    "CONF ${(it.confidence * 100).toInt()}% · " +
                        String.format(Locale.US, "%.2f G PEAK", it.peak)
                } ?: "NO RUN DETECTED",
                value = run0100?.let {
                    String.format(Locale.US, "%.2f", it.durationSeconds)
                } ?: "—",
                valueUnit = if (run0100 != null) "SEC" else "",
                highlight = true
            )
            BenchmarkRow(
                title = "60–130 MPH",
                subtitle = run60130?.let {
                    "ROLLING · CONF ${(it.confidence * 100).toInt()}%"
                } ?: "NO RUN DETECTED",
                value = run60130?.let {
                    String.format(Locale.US, "%.2f", it.durationSeconds)
                } ?: "—",
                valueUnit = if (run60130 != null) "SEC" else ""
            )
            BenchmarkRow(
                title = "100–0 KM/H BRAKING",
                subtitle = brake100?.let {
                    String.format(Locale.US, "PEAK DECEL %.2f G", it.peak)
                } ?: "NO RUN DETECTED",
                value = brake100?.let {
                    val (d, u) = unit.formatDistance(it.distanceMeters)
                    "$d $u"
                } ?: "—",
                valueUnit = "",
                valueColorIsCyan = true
            )
            BenchmarkRow(
                title = "SENSOR DRIFT (RMSE)",
                subtitle = drift?.let {
                    "DOPPLER − HAVERSINE · N=${it.pairedCount}"
                } ?: "INSUFFICIENT PAIRED FIXES",
                value = drift?.let {
                    String.format(Locale.US, "%.2f m/s", it.rmseMps)
                } ?: "—",
                valueUnit = drift?.let { String.format(Locale.US, "| r %.2f", it.pearsonCorrelation) } ?: ""
            )
        }
    }
}

@Composable
private fun BenchmarkRow(
    title: String,
    subtitle: String,
    value: String,
    valueUnit: String,
    highlight: Boolean = false,
    valueColorIsCyan: Boolean = false
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HairlineBorder, RoundedCornerShape(VeloceRadius.Precision)),
        color = SurfaceCardHigh,
        shape = RoundedCornerShape(VeloceRadius.Precision)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displaySmall,
                    color = when {
                        value == "—" -> OnSurfaceMuted
                        highlight -> PrimaryLime
                        valueColorIsCyan -> SecondaryCyan
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (valueUnit.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = valueUnit,
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}
