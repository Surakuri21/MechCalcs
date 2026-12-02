package com.scc.engicalc.ui.reference

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scc.engicalc.data.local.CachedReferenceTableEntity
import com.scc.engicalc.domain.EngiCalcRepository
import com.scc.engicalc.ui.components.EngiCalcTopBar
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private data class KnownDatasetStub(val slug: String, val title: String, val standard: String)

private val KNOWN_DATASETS = listOf(
    KnownDatasetStub("fluid_densities", "Standard Fluid Densities", "ASHRAE Fundamentals"),
    KnownDatasetStub("asme_pipe_schedules", "ASME Pipe Schedules", "ASME B36.10M"),
    KnownDatasetStub("saturated_steam_pt", "1D Saturated Steam P-T", "ASME Steam Tables"),
    KnownDatasetStub("refrigerant_pt", "1D Refrigerant P-T", "ASHRAE Fundamentals"),
    KnownDatasetStub("belt_bearing_tolerances", "Belt & Bearing Fit Tolerances", "ISO 286 / RMA IP-20"),
    KnownDatasetStub("material_yield_strengths", "Material Yield Strengths", "ASM / ASTM Standards"),
    KnownDatasetStub("fastener_torques", "Fastener Torque Specifications", "ISO 898-1 / SAE J429"),
    KnownDatasetStub("duct_friction", "Duct Friction Reference Data", "ASHRAE Duct Fitting & Friction"),
)

@Composable
fun ReferenceLibraryScreen(
    repository: EngiCalcRepository,
    isOnline: Boolean,
    onSelectTable: (String) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val cached by repository.observeCachedTables().collectAsStateWithLifecycle(initialValue = emptyList())
    val bySlug = remember(cached) { cached.associateBy { it.slug } }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            repository.syncManifestIfOnline()
        }
    }

    Scaffold(
        topBar = {
            EngiCalcTopBar(
                title = "Reference Standards Library",
                isOnline = isOnline,
                onBack = onBack,
                onOpenHistory = onOpenHistory,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(KNOWN_DATASETS, key = { it.slug }) { stub ->
                val entity: CachedReferenceTableEntity? = bySlug[stub.slug]
                Card(
                    onClick = { onSelectTable(stub.slug) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(entity?.displayName ?: stub.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = entity?.sourceStandard ?: stub.standard,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (entity != null) {
                                "Cached offline (v${entity.version})"
                            } else {
                                "Not cached yet — tap while online to sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entity != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReferenceTableDetailScreen(
    slug: String,
    repository: EngiCalcRepository,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val cached by repository.observeCachedTable(slug).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var unitSystem by remember { mutableStateOf("si") }
    var onlineRows by remember { mutableStateOf<List<JsonObject>?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val json = remember { Json { ignoreUnknownKeys = true } }

    LaunchedEffect(slug, isOnline, unitSystem) {
        if (!isOnline) {
            unitSystem = "si"
            onlineRows = null
        } else if (unitSystem == "imperial" || cached == null) {
            repository.fetchOnlineTableWithUnitSystem(slug, unitSystem)
                .onSuccess {
                    onlineRows = it.rows
                    errorMsg = null
                }
                .onFailure { errorMsg = it.message }
        }
    }

    val rows: List<JsonObject> = remember(cached, onlineRows, unitSystem) {
        if (unitSystem == "imperial" && onlineRows != null) {
            onlineRows!!
        } else if (cached != null) {
            runCatching {
                json.decodeFromString(ListSerializer(JsonObject.serializer()), cached!!.rowsJson)
            }.getOrDefault(emptyList())
        } else {
            onlineRows ?: emptyList()
        }
    }

    val filteredRows = remember(rows, searchQuery) {
        if (searchQuery.isBlank()) rows
        else rows.filter { obj ->
            obj.values.any { v ->
                (v.jsonPrimitive.contentOrNull ?: v.toString()).contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            EngiCalcTopBar(
                title = cached?.displayName ?: slug,
                isOnline = isOnline,
                onBack = onBack,
                onOpenHistory = onOpenHistory,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = unitSystem == "si",
                    onClick = { unitSystem = "si" },
                    label = { Text("SI (Cached)") },
                )
                FilterChip(
                    selected = unitSystem == "imperial",
                    enabled = isOnline,
                    onClick = {
                        if (isOnline) {
                            unitSystem = "imperial"
                            scope.launch {
                                repository.fetchOnlineTableWithUnitSystem(slug, "imperial")
                                    .onSuccess { onlineRows = it.rows }
                                    .onFailure { errorMsg = it.message }
                            }
                        }
                    },
                    label = { Text(if (isOnline) "Imperial (Server)" else "Imperial (Online Only)") },
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter rows...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            errorMsg?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (filteredRows.isEmpty()) {
                Text(
                    text = "No rows available in cache.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredRows) { row ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                row.entries
                                    .filter { it.key != "id" }
                                    .forEach { (k, v) ->
                                        Text(
                                            text = "$k: ${v.jsonPrimitive.contentOrNull ?: v.toString()}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                            }
                        }
                    }
                }
            }
        }
    }
}
