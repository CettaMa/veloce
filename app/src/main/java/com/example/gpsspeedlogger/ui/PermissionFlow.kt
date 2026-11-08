package com.example.gpsspeedlogger.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun PermissionDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    title: String,
    text: String
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
            ) {
                Text("GRANT ACCESS", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text("SKIP", style = MaterialTheme.typography.labelLarge)
            }
        },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        tonalElevation = 6.dp
    )
}

@Composable
fun RequestPermissionsScreen(
    onPermissionsGranted: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var hasFineLocation by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasBackgroundLocation by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    var hasNotifications by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    
    var showFineLocationRationale by remember { mutableStateOf(false) }
    var showBackgroundLocationRationale by remember { mutableStateOf(false) }
    var showNotificationsRationale by remember { mutableStateOf(false) }

    val fineLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasFineLocation = isGranted
        if (isGranted && !hasBackgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            showBackgroundLocationRationale = true
        }
    }

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasBackgroundLocation = isGranted
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotifications = isGranted
    }
    
    LaunchedEffect(hasFineLocation, hasBackgroundLocation, hasNotifications) {
        if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            showNotificationsRationale = true
        } else if (!hasFineLocation) {
            showFineLocationRationale = true
        } else if (hasFineLocation && !hasBackgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            showBackgroundLocationRationale = true
        } else if (hasFineLocation) {
            onPermissionsGranted()
        }
    }

    if (showNotificationsRationale) {
        PermissionDialog(
            onDismiss = { 
                showNotificationsRationale = false 
                if (!hasFineLocation) showFineLocationRationale = true
            },
            onConfirm = {
                showNotificationsRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            title = "Notifications Permission",
            text = "We need notification permission to show the background tracking status."
        )
    } else if (showFineLocationRationale) {
        PermissionDialog(
            onDismiss = { 
                showFineLocationRationale = false
                // Denied fine location - app still shows but can't do much
            },
            onConfirm = {
                showFineLocationRationale = false
                fineLocationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            },
            title = "Location Permission",
            text = "GPS Speed Logger needs accurate location to calculate your speed."
        )
    } else if (showBackgroundLocationRationale) {
        PermissionDialog(
            onDismiss = { 
                showBackgroundLocationRationale = false
                // Still allow using app, just warn about background
            },
            onConfirm = {
                showBackgroundLocationRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            },
            title = "Background Location",
            text = "To continue logging your speed when you switch apps or lock the screen, please select 'Allow all the time' in the next screen."
        )
    }

    content()
}
