package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace

/**
 * Settings footer: Purge cache button (4dp radius, DeleteSweep icon, CriticalRed)
 * and auto-saved indicator (4dp radius, 8dp dot, OnPrimaryLime bold).
 */
@Composable
internal fun SettingsFooter(
    dbSizeBytes: Long,
    onPurge: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(VeloceRadius.Precision))
                .clickable(onClick = onPurge),
            color = SurfaceCardHigh,
            shape = RoundedCornerShape(VeloceRadius.Precision)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = VeloceSpace.Lg, vertical = VeloceSpace.Md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = CriticalRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Text(
                    text = "PURGE APP CACHE",
                    style = MaterialTheme.typography.labelSmall,
                    color = CriticalRed,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp),
            color = PrimaryLime,
            shape = RoundedCornerShape(VeloceRadius.Precision)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = VeloceSpace.Lg, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(OnPrimaryLime, CircleShape)
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Text(
                    text = "ALL CHANGES SAVED",
                    style = MaterialTheme.typography.titleMedium,
                    color = OnPrimaryLime,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = "SETTINGS PERSIST IMMEDIATELY PER TOGGLE — SESSIONS (${formatMb(dbSizeBytes)}) NEVER TOUCHED.",
            style = MaterialTheme.typography.labelSmall,
            color = OnSurfaceMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
