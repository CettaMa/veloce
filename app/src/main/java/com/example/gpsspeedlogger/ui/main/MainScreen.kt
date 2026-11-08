package com.example.gpsspeedlogger.ui.main

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.gpsspeedlogger.R
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.domain.LiveSprint
import com.example.gpsspeedlogger.domain.SprintPhase
import com.example.gpsspeedlogger.domain.RecordingProfile
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.service.LiveCockpitState
import com.example.gpsspeedlogger.theme.*
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.RequestPermissionsScreen
import com.example.gpsspeedlogger.ui.veloce.analytics.AnalyticsRoute
import com.example.gpsspeedlogger.ui.veloce.hud.HudRoute
import com.example.gpsspeedlogger.ui.veloce.sessions.SessionDetailRoute
import com.example.gpsspeedlogger.ui.veloce.sessions.SessionsRoute
import com.example.gpsspeedlogger.ui.veloce.sessions.TrackInspectorRoute
import com.example.gpsspeedlogger.ui.veloce.settings.SettingsRoute
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Top-level cockpit destinations, persistent across the bottom instrument rail. */
enum class RootTab(val title: String) {
    HUD("HUD"),
    SESSIONS("SESSIONS"),
    ANALYTICS("ANALYTICS"),
    SETTINGS("SETTINGS")
}

@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    RequestPermissionsScreen(
        onPermissionsGranted = { /* Logging can be started */ }
    ) {
        // rememberSaveable: navigation state survives process death.
        var selectedDetailSessionId by rememberSaveable { mutableStateOf<String?>(null) }
        var inspectorSessionId by rememberSaveable { mutableStateOf<String?>(null) }
        var showAllTimeDashboard by rememberSaveable { mutableStateOf(false) }
        var compareSessionIds by rememberSaveable { mutableStateOf<List<String>?>(null) }
        var fullscreenHud by rememberSaveable { mutableStateOf(false) }
        var rootTab by rememberSaveable { mutableStateOf(RootTab.HUD) }

        // Live-fix lifecycle + persisted-state re-sync. Previously owned by the
        // old HudTabContent; the veloce HudRoute is a pure card document.
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val lifecycle = lifecycleOwner.lifecycle
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        viewModel.syncLoggingState()
                        viewModel.startLiveLocation()
                    }
                    Lifecycle.Event.ON_PAUSE -> viewModel.stopLiveLocation()
                    else -> {}
                }
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }

        // One-shot banner when the service ended a session on its own
        // (permission revoked mid-run, or the OS refused the foreground start).
        val stopReason by viewModel.stopReason.collectAsStateWithLifecycle()
        LaunchedEffect(stopReason) {
            val reason = stopReason ?: return@LaunchedEffect
            val message = when (reason) {
                com.example.gpsspeedlogger.service.LocationLoggingService.STOP_REASON_PERMISSION_REVOKED ->
                    "Recording stopped: location permission was revoked"
                com.example.gpsspeedlogger.service.LocationLoggingService.STOP_REASON_FGS_START_BLOCKED ->
                    "Couldn't start GPS logging in the background — reopen the app to start recording"
                else -> "Recording stopped unexpectedly"
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.consumeStopReason()
        }

        // Keep the screen lit while recording (§7.5) — root-owned now.
        val isLoggingRoot by viewModel.isLogging.collectAsStateWithLifecycle()
        val isPausedRoot by viewModel.isPaused.collectAsStateWithLifecycle()
        val settingsRoot by viewModel.settings.collectAsStateWithLifecycle()
        KeepScreenOn(enabled = isLoggingRoot && settingsRoot.keepScreenOn)

        // Full-screen speed-only HUD overlay (map FULLSCREEN pill target —
        // same destination as the old map preview's fullscreen action).
        val lastPointRoot by viewModel.lastPoint.collectAsStateWithLifecycle(null)
        val speedUnitRoot by viewModel.speedUnit.collectAsStateWithLifecycle()
        val telemetryRoot by viewModel.liveTelemetry.collectAsStateWithLifecycle()

        when {
            compareSessionIds != null -> {
                BackHandler { compareSessionIds = null }
                com.example.gpsspeedlogger.ui.compare.SessionCompareScreen(
                    sessionIdA = compareSessionIds!![0],
                    sessionIdB = compareSessionIds!![1],
                    viewModel = viewModel,
                    onBack = { compareSessionIds = null }
                )
            }
            showAllTimeDashboard -> {
                BackHandler { showAllTimeDashboard = false }
                com.example.gpsspeedlogger.ui.dashboard.DashboardScreen(
                    viewModel = viewModel,
                    onBack = { showAllTimeDashboard = false },
                    onOpenSessionDetail = { sessionId ->
                        showAllTimeDashboard = false
                        selectedDetailSessionId = sessionId
                    }
                )
            }
            inspectorSessionId != null -> {
                BackHandler { inspectorSessionId = null }
                TrackInspectorRoute(
                    sessionId = inspectorSessionId!!,
                    viewModel = viewModel,
                    onBack = { inspectorSessionId = null }
                )
            }
            selectedDetailSessionId != null -> {
                BackHandler { selectedDetailSessionId = null }
                SessionDetailRoute(
                    sessionId = selectedDetailSessionId!!,
                    viewModel = viewModel,
                    onBack = { selectedDetailSessionId = null },
                    onOpenInspector = { sessionId -> inspectorSessionId = sessionId },
                    onOpenAnalytics = {
                        selectedDetailSessionId = null
                        rootTab = RootTab.ANALYTICS
                    }
                )
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = ObsidianBase,
                        topBar = {
                            com.example.gpsspeedlogger.ui.veloce.chrome.VeloceTopBar(
                                title = rootTab.title,
                                isLogging = isLoggingRoot,
                                isPaused = isPausedRoot,
                                statusLine = com.example.gpsspeedlogger.ui.veloce.chrome.statusLine(
                                    lastPointRoot,
                                    settingsRoot.recordingProfile
                                )
                            )
                        },
                        bottomBar = {
                            VeloceBottomNav(
                                selected = rootTab,
                                onSelected = { rootTab = it }
                            )
                        }
                    ) { padding ->
                        when (rootTab) {
                            RootTab.HUD -> HudRoute(
                                viewModel = viewModel,
                                contentPadding = padding,
                                onOpenFullscreenHud = { fullscreenHud = true },
                                onOpenSettings = { rootTab = RootTab.SETTINGS }
                            )
                            RootTab.SESSIONS -> SessionsRoute(
                                viewModel = viewModel,
                                contentPadding = padding,
                                onOpenDetail = { sessionId -> selectedDetailSessionId = sessionId },
                                onOpenDashboard = { showAllTimeDashboard = true }
                            )
                            RootTab.ANALYTICS -> AnalyticsRoute(
                                viewModel = viewModel,
                                contentPadding = padding,
                                onOpenDetail = { sessionId -> selectedDetailSessionId = sessionId }
                            )
                            RootTab.SETTINGS -> SettingsRoute(
                                viewModel = viewModel,
                                contentPadding = padding
                            )
                        }
                    }
                    if (fullscreenHud) {
                        SpeedOnlyHud(
                            lastPoint = lastPointRoot,
                            speedUnit = speedUnitRoot,
                            telemetry = telemetryRoot,
                            mirror = settingsRoot.hudMirror,
                            nightDim = settingsRoot.hudNightDim,
                            onExit = { fullscreenHud = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/** Height reserved for [VeloceBottomNav]; other root tabs pad their bottom content by this much. */


@Composable
fun VeloceBottomNav(
    selected: RootTab,
    onSelected: (RootTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceCard.copy(alpha = 0.90f)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(1.dp),
                color = HairlineBorder
            ) {}
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(VeloceSize.BottomNav)
                    .padding(horizontal = VeloceSpace.Gutter),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VeloceBottomNavItem(
                    selected = selected == RootTab.HUD,
                    label = "HUD",
                    icon = Icons.Default.Speed,
                    onClick = { onSelected(RootTab.HUD) },
                    modifier = Modifier.weight(1f)
                )
                VeloceBottomNavItem(
                    selected = selected == RootTab.SESSIONS,
                    label = "SESSIONS",
                    icon = Icons.Default.History,
                    onClick = { onSelected(RootTab.SESSIONS) },
                    modifier = Modifier.weight(1f)
                )
                VeloceBottomNavItem(
                    selected = selected == RootTab.ANALYTICS,
                    label = "ANALYTICS",
                    icon = Icons.AutoMirrored.Filled.ShowChart,
                    onClick = { onSelected(RootTab.ANALYTICS) },
                    modifier = Modifier.weight(1f)
                )
                VeloceBottomNavItem(
                    selected = selected == RootTab.SETTINGS,
                    label = "SETTINGS",
                    icon = Icons.Default.Tune,
                    onClick = { onSelected(RootTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VeloceBottomNavItem(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) PrimaryLime else OnSurfaceMuted
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = androidx.compose.ui.semantics.Role.Tab
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(VeloceSpace.Xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
/** Keeps the screen lit while [enabled] (window flag; no wake-lock needed). */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled, view) {
        val window = (view.context as? Activity)?.window
        if (enabled) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
fun SpeedOnlyHud(
    lastPoint: LocationPoint?,
    speedUnit: SpeedUnit,
    telemetry: LiveCockpitState,
    mirror: Boolean,
    nightDim: Boolean,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedStr = speedUnit.formatSpeed(lastPoint?.gpsSpeedMps)
    val unit = speedUnit.speedUnitLabel
    val mainColor = if (telemetry.speedAlertActive) CriticalRed else PrimaryLime
    val alpha = if (nightDim) 0.5f else 1f

    Box(
        modifier = modifier
            .background(AmoledBlack)
            .clickable(onClick = onExit)
            .graphicsLayer {
                scaleY = if (mirror) -1f else 1f
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = speedStr,
                style = MaterialTheme.typography.displayLarge,
                color = mainColor.copy(alpha = alpha),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.displayMedium,
                color = SecondaryCyan.copy(alpha = alpha),
                fontWeight = FontWeight.Bold
            )
            telemetry.speedLimitMps?.let { limit ->
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(
                        R.string.hud_limit_prefix,
                        speedUnit.formatSpeed(limit),
                        unit
                    ),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (telemetry.speedAlertActive) CriticalRed.copy(alpha = alpha) else OnSurfaceMuted.copy(alpha = alpha)
                )
            }
        }

        Text(
            text = stringResource(R.string.hud_tap_to_exit),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = OnSurfaceMuted.copy(alpha = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}
