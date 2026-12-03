package com.scc.engicalc.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scc.engicalc.ui.components.EngiCalcTopBar

private data class ModuleMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val badge: String? = null,
)

@Composable
fun HomeDashboardScreen(
    userEmail: String?,
    isOnline: Boolean,
    onOpenPressureHead: () -> Unit,
    onOpenReferenceLibrary: () -> Unit,
    onOpenRecentHistory: () -> Unit,
    onSignOut: () -> Unit,
) {
    val modules = listOf(
        ModuleMenuItem(
            title = "1. Pressure & Hydraulic Head",
            subtitle = "Unit scaling & P = ρgh with Fluid Densities",
            icon = Icons.Default.WaterDrop,
            enabled = true,
        ),
        ModuleMenuItem(
            title = "2. Flow Rate & Velocity",
            subtitle = "Continuity Q = A·v with ASME Pipe Schedules",
            icon = Icons.Default.Speed,
            enabled = false,
            badge = "Phase 3",
        ),
        ModuleMenuItem(
            title = "3. Power, Torque & RPM",
            subtitle = "Shaft power & belt/sheave transmission",
            icon = Icons.Default.Bolt,
            enabled = false,
            badge = "Phase 3",
        ),
        ModuleMenuItem(
            title = "4. Temperature & Heat Transfer",
            subtitle = "Scale, sensible heat, conduction, convection + P-T",
            icon = Icons.Default.Thermostat,
            enabled = false,
            badge = "Phase 3",
        ),
        ModuleMenuItem(
            title = "5. Axial Stress & Factor of Safety",
            subtitle = "σ = F/A & FoS with Material Yield Strengths",
            icon = Icons.Default.Compress,
            enabled = false,
            badge = "Phase 3",
        ),
    )

    Scaffold(
        topBar = {
            EngiCalcTopBar(
                title = "EngiCalc Field Suite",
                isOnline = isOnline,
                onOpenHistory = onOpenRecentHistory,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            userEmail?.let { email ->
                Text(
                    text = "Signed in as $email",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "Calculation Modules",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            modules.forEachIndexed { index, item ->
                Card(
                    onClick = { if (item.enabled && index == 0) onOpenPressureHead() },
                    enabled = item.enabled,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.enabled) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (item.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item.badge?.let { badgeText ->
                            AssistChip(onClick = {}, enabled = false, label = { Text(badgeText) })
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Field Reference & Logs",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Card(onClick = onOpenReferenceLibrary, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reference Standards Library", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Browse cached ASME, ASHRAE, ASTM & ISO datasets offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Card(onClick = onOpenRecentHistory, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recent Calculations (Last 20)", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Device-local Room DB ring buffer with audit traces",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Text("  Sign Out")
            }
        }
    }
}
