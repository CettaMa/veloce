package com.example.gpsspeedlogger.ui.veloce.settings

import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.data.AppDatabase
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings root tab: Breadcrumb, SamplingCard, PayloadCard, StorageCard,
 * PipelineCard, and SettingsFooter.
 */
@Composable
fun SettingsRoute(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isLogging by viewModel.isLogging.collectAsStateWithLifecycle()
    val tripStats by viewModel.tripStats.collectAsStateWithLifecycle()
    val lastPoint by viewModel.lastPoint.collectAsStateWithLifecycle(null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dbSizeBytes by remember { mutableStateOf(0L) }
    var freeBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(0L) }
    var storageRefreshToken by remember { mutableStateOf(0) }
    LaunchedEffect(tripStats.sessionCount, storageRefreshToken) {
        withContext(Dispatchers.IO) {
            dbSizeBytes = runCatching { context.getDatabasePath(AppDatabase.NAME).length() }.getOrDefault(0L)
            val stat = runCatching { StatFs(context.filesDir.path) }.getOrNull()
            freeBytes = stat?.let { it.availableBlocksLong * it.blockSizeLong } ?: 0L
            totalBytes = stat?.let { it.blockCountLong * it.blockSizeLong } ?: 0L
        }
    }
    val storage = StorageStats(
        dbSizeBytes = dbSizeBytes,
        freeBytes = freeBytes,
        totalBytes = totalBytes,
        sessionCount = tripStats.sessionCount,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = VeloceSpace.Gutter, vertical = VeloceSpace.Md),
        verticalArrangement = Arrangement.spacedBy(VeloceSpace.Lg)
    ) {
        SettingsBreadcrumb(isLogging = isLogging)

        SamplingCard(
            settings = settings,
            onProfile = viewModel::setRecordingProfile,
            onMaxAccuracy = viewModel::setMaxAccuracyMeters,
            onSegmentBreak = viewModel::setSegmentBreakSeconds,
        )

        PayloadCard(
            settings = settings,
            onAutoPause = viewModel::setAutoPause,
            onAutoPauseSeconds = viewModel::setAutoPauseStationarySeconds,
            onKeepScreenOn = viewModel::setKeepScreenOn,
            onSpeedAlert = viewModel::setSpeedAlert,
            onHudMirror = viewModel::setHudMirror,
            onHudNightDim = viewModel::setHudNightDim,
            onBarometric = viewModel::setUseBarometricElevation,
        )

        StorageCard(stats = storage)

        LandmarkCard(
            landmarks = settings.targetLandmarks,
            currentLat = lastPoint?.latitude,
            currentLon = lastPoint?.longitude,
            onAddLandmark = viewModel::addLandmark,
            onRemoveLandmark = viewModel::removeLandmark
        )

        PipelineCard(
            settings = settings,
            onExportFormat = viewModel::setDefaultExportFormat,
        )
        SettingsFooter(
            dbSizeBytes = dbSizeBytes,
            onPurge = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { context.cacheDir.deleteRecursively() }
                    }
                    storageRefreshToken++
                }
            },
        )
    }
}

@Composable
private fun SettingsBreadcrumb(isLogging: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = VeloceSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
        ) {
            Text(
                text = "SETTINGS",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = OnSurfaceMuted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "STORAGE & DATA RATE",
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryLime,
                fontWeight = FontWeight.Bold
            )
        }

        Surface(
            color = SurfaceCardHigh,
            shape = RoundedCornerShape(VeloceRadius.Pill)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = if (isLogging) CriticalRed else PrimaryLime,
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = if (isLogging) "LOGGING" else "BUFFER ARMED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLogging) CriticalRed else PrimaryLime,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
