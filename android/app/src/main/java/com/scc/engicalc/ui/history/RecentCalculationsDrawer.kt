package com.scc.engicalc.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scc.engicalc.data.local.LocalCalculationLogEntity
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.ui.solver.SolverResultCard
import kotlinx.serialization.json.Json
import java.text.DateFormat
import java.util.Date

@Composable
fun RecentCalculationsDrawerContent(
    logs: List<LocalCalculationLogEntity>,
) {
    val json = remember { Json { ignoreUnknownKeys = true } }
    var expandedId by remember { mutableStateOf<Long?>(null) }

    ModalDrawerSheet(
        modifier = Modifier.width(340.dp).fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Recent Calculations (${logs.size}/20)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Device-local Room cache (read-only offline access)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()

            if (logs.isEmpty()) {
                Text(
                    text = "No calculations saved yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(logs, key = { it.id }) { log ->
                        val isExpanded = expandedId == log.id
                        Card(
                            onClick = { expandedId = if (isExpanded) null else log.id },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(log.titleLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(log.summaryResult, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                        .format(Date(log.createdAtEpochMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isExpanded) {
                                    val parsed = remember(log.responseJson) {
                                        runCatching {
                                            json.decodeFromString(SolveResponseDto.serializer(), log.responseJson)
                                        }.getOrNull()
                                    }
                                    parsed?.let { SolverResultCard(response = it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
