package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.domain.Landmark
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceIconButton
import java.util.Locale
import java.util.UUID

/**
 * Landmark manager card in Settings: Displays checkpoints that auto-tag
 * timestamps when crossed during a recording session, plus dialog to add new ones.
 */
@Composable
internal fun LandmarkCard(
    landmarks: List<Landmark>,
    currentLat: Double?,
    currentLon: Double?,
    onAddLandmark: (Landmark) -> Unit,
    onRemoveLandmark: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    SettingsCard(
        title = "TARGET LANDMARKS",
        icon = Icons.Default.Place,
        iconTint = PrimaryLime,
        trailing = "${landmarks.size} ARMED",
        trailingColor = if (landmarks.isNotEmpty()) PrimaryLime else OnSurfaceMuted
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            Text(
                text = "WHEN RECORDING, PASSING WITHIN RANGE OF A LANDMARK MARKS THE TIMESTAMP AUTOMATICALLY.",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )

            landmarks.forEach { landmark ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(VeloceRadius.Precision))
                        .background(SurfaceCardHigh)
                        .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(PrimaryLime, CircleShape)
                        )
                        Column {
                            Text(
                                text = landmark.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = OnSurfaceText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f · ±%.0fm", landmark.latitude, landmark.longitude, landmark.radiusMeters),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted
                            )
                        }
                    }
                    VeloceIconButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Delete landmark",
                        onClick = { onRemoveLandmark(landmark.id) },
                        container = Color.Transparent,
                        tint = CriticalRed,
                        iconSize = 18.dp
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { showAddDialog = true },
                color = SurfaceCardHigh,
                shape = RoundedCornerShape(VeloceRadius.Precision)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddLocation,
                        contentDescription = null,
                        tint = PrimaryLime,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                    Text(
                        text = "ADD NEW CHECKPOINT",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryLime,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var latStr by remember { mutableStateOf(currentLat?.let { String.format(Locale.US, "%.5f", it) } ?: "") }
        var lonStr by remember { mutableStateOf(currentLon?.let { String.format(Locale.US, "%.5f", it) } ?: "") }
        var radiusStr by remember { mutableStateOf("25") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Target Landmark", color = OnSurfaceText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter landmark name and coordinates. Coordinates default to current GPS fix if available.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceMuted
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Landmark Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryLime,
                            unfocusedBorderColor = OnSurfaceMuted,
                            focusedTextColor = OnSurfaceText,
                            unfocusedTextColor = OnSurfaceText
                        )
                    )
                    OutlinedTextField(
                        value = latStr,
                        onValueChange = { latStr = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryLime,
                            unfocusedBorderColor = OnSurfaceMuted,
                            focusedTextColor = OnSurfaceText,
                            unfocusedTextColor = OnSurfaceText
                        )
                    )
                    OutlinedTextField(
                        value = lonStr,
                        onValueChange = { lonStr = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryLime,
                            unfocusedBorderColor = OnSurfaceMuted,
                            focusedTextColor = OnSurfaceText,
                            unfocusedTextColor = OnSurfaceText
                        )
                    )
                    OutlinedTextField(
                        value = radiusStr,
                        onValueChange = { radiusStr = it },
                        label = { Text("Detection Radius (Meters)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryLime,
                            unfocusedBorderColor = OnSurfaceMuted,
                            focusedTextColor = OnSurfaceText,
                            unfocusedTextColor = OnSurfaceText
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val lat = latStr.toDoubleOrNull()
                        val lon = lonStr.toDoubleOrNull()
                        val rad = radiusStr.toFloatOrNull() ?: 25f
                        if (!name.isBlank() && lat != null && lon != null) {
                            onAddLandmark(
                                Landmark(
                                    id = UUID.randomUUID().toString(),
                                    name = name.trim(),
                                    latitude = lat,
                                    longitude = lon,
                                    radiusMeters = rad
                                )
                            )
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("SAVE LANDMARK", color = PrimaryLime, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("CANCEL", color = OnSurfaceText)
                }
            },
            containerColor = SurfaceCard
        )
    }
}
