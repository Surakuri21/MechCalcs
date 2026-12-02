package com.scc.engicalc.ui.solver

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scc.engicalc.data.remote.FluidDensityRowDto
import com.scc.engicalc.data.remote.SolveResponseDto
import com.scc.engicalc.ui.components.EngiCalcTopBar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PressureHeadScreen(
    viewModel: PressureHeadViewModel,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showFluidPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            EngiCalcTopBar(
                title = "Pressure & Hydraulic Head",
                isOnline = state.isOnline,
                onBack = onBack,
                onOpenHistory = onOpenHistory,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TabRow(selectedTabIndex = state.subFormula.ordinal) {
                PressureSubFormula.entries.forEach { tab ->
                    Tab(
                        selected = state.subFormula == tab,
                        onClick = { viewModel.onSubFormulaSelected(tab) },
                        text = { Text(tab.label, maxLines = 1) },
                    )
                }
            }

            if (state.subFormula == PressureSubFormula.STATIC_HEAD) {
                SolveTargetSelector(
                    selected = state.targetVariable,
                    onSelect = viewModel::onTargetVariableSelected,
                )
            }

            if (state.subFormula == PressureSubFormula.UNIT_SCALE || state.targetVariable != "P") {
                NumericWithUnitRow(
                    label = if (state.subFormula == PressureSubFormula.UNIT_SCALE) "Input Pressure (P_in)" else "Pressure (P)",
                    value = state.pressureInput,
                    onValueChange = viewModel::onPressureChanged,
                    selectedUnit = state.pressureUnit,
                    units = PressureHeadViewModel.PRESSURE_UNITS,
                    onUnitSelected = viewModel::onPressureUnitChanged,
                )
            }

            if (state.subFormula == PressureSubFormula.STATIC_HEAD && state.targetVariable != "rho") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Fluid Density (ρ)", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { showFluidPicker = true }) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Select from Table")
                        }
                    }

                    val fluid = state.selectedFluid
                    if (fluid != null) {
                        InputChip(
                            selected = true,
                            onClick = { showFluidPicker = true },
                            label = {
                                Text("${fluid.fluidName} (${fluid.densityKgM3} kg/m³)")
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = viewModel::onClearSelectedFluid,
                                    modifier = Modifier.size(20.dp),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear selected fluid")
                                }
                            },
                        )
                    } else {
                        NumericWithUnitRow(
                            label = "Manual Density (ρ)",
                            value = state.densityInput,
                            onValueChange = viewModel::onDensityChanged,
                            selectedUnit = state.densityUnit,
                            units = PressureHeadViewModel.DENSITY_UNITS,
                            onUnitSelected = viewModel::onDensityUnitChanged,
                        )
                    }
                }
            }

            if (state.subFormula == PressureSubFormula.STATIC_HEAD && state.targetVariable != "h") {
                NumericWithUnitRow(
                    label = "Hydraulic Head (h)",
                    value = state.heightInput,
                    onValueChange = viewModel::onHeightChanged,
                    selectedUnit = state.heightUnit,
                    units = PressureHeadViewModel.LENGTH_UNITS,
                    onUnitSelected = viewModel::onHeightUnitChanged,
                )
            }

            UnitDropdownRow(
                label = "Output Unit (${state.targetVariable})",
                selectedUnit = state.outputUnit,
                units = PressureHeadViewModel.unitsForTarget(state.targetVariable),
                onUnitSelected = viewModel::onOutputUnitChanged,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = viewModel::calculate,
                    enabled = state.canCalculate,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Computing on Server...")
                    } else if (!state.isOnline) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Calculate (Offline)")
                    } else {
                        Text("Calculate")
                    }
                }

                if (!state.isOnline) {
                    Text(
                        text = "Internet required for verified server computation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            state.errorMessage?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            state.lastResponse?.let { resp ->
                SolverResultCard(response = resp)
            }
        }
    }

    if (showFluidPicker) {
        FluidDensityPickerSheet(
            fluids = state.fluidCatalog,
            onSelect = {
                viewModel.onFluidSelected(it)
                showFluidPicker = false
            },
            onDismiss = { showFluidPicker = false },
        )
    }
}

@Composable
private fun SolveTargetSelector(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("SOLVE FOR", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf("P" to "Pressure (P)", "rho" to "Density (ρ)", "h" to "Head (h)").forEach { (key, title) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    RadioButton(selected = selected == key, onClick = { onSelect(key) })
                    Text(title, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun NumericWithUnitRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    selectedUnit: String,
    units: List<String>,
    onUnitSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1.7f),
        )
        UnitSelectorBox(
            selectedUnit = selectedUnit,
            units = units,
            onUnitSelected = onUnitSelected,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun UnitDropdownRow(
    label: String,
    selectedUnit: String,
    units: List<String>,
    onUnitSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        UnitSelectorBox(
            selectedUnit = selectedUnit,
            units = units,
            onUnitSelected = onUnitSelected,
            modifier = Modifier.width(130.dp),
        )
    }
}

@Composable
private fun UnitSelectorBox(
    selectedUnit: String,
    units: List<String>,
    onUnitSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(selectedUnit, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            units.forEach { unit ->
                DropdownMenuItem(
                    text = { Text(unit) },
                    onClick = {
                        onUnitSelected(unit)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun SolverResultCard(response: SolveResponseDto) {
    var traceExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${response.result.variable} = ${String.format(Locale.US, "%.4f", response.result.value)} ${response.result.unit}",
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Canonical SI: ${String.format(Locale.US, "%.4f", response.result.canonicalSi.value)} ${response.result.canonicalSi.unit}",
                style = MaterialTheme.typography.bodyMedium,
            )
            response.result.alternateDisplay?.let { alt ->
                Text(
                    text = "Alternate: ${String.format(Locale.US, "%.4f", alt.value)} ${alt.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            HorizontalDivider()

            TextButton(onClick = { traceExpanded = !traceExpanded }) {
                Text("Engineering Audit Trace")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (traceExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                )
            }

            AnimatedVisibility(visible = traceExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Equation: ${response.auditTrace.governingEquation}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    response.auditTrace.normalizedSiInputs.forEach { (k, q) ->
                        Text(
                            text = "  $k = ${String.format(Locale.US, "%.6g", q.value)} ${q.unit}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    response.auditTrace.injectedReference?.let { ref ->
                        Text(
                            text = "Source: ${ref.label} [${ref.sourceStandard}]",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FluidDensityPickerSheet(
    fluids: List<FluidDensityRowDto>,
    onSelect: (FluidDensityRowDto) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(fluids, query) {
        if (query.isBlank()) fluids
        else fluids.filter {
            it.fluidName.contains(query, ignoreCase = true) ||
                it.conditionLabel.contains(query, ignoreCase = true)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Standard Fluid Densities", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search fluid or condition...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (filtered.isEmpty()) {
                Text(
                    text = "No cached fluid rows available yet. Connect online to sync dataset.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { row ->
                        Card(
                            onClick = { onSelect(row) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(row.fluidName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${row.conditionLabel} • ${row.densityKgM3} kg/m³ (SG ${row.specificGravity})",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = row.sourceStandard,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
