package com.cal.solve.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.ui.state.CalSolveUiState
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.units.CurrencySnapshot
import com.cal.solve.units.UnitCategory
import com.cal.solve.units.UnitRegistry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterSheet(
    state: CalSolveUiState,
    showSteps: Boolean,
    onSelectCategory: (UnitCategory) -> Unit,
    onInputChange: (String) -> Unit,
    onSelectUnits: (String, String) -> Unit,
    onSwap: () -> Unit,
    onRefreshRates: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val unitCodes = remember(state.converterCategory) {
        if (state.converterCategory == UnitCategory.CURRENCY) {
            CurrencySnapshot.displayNames.keys.toList()
        } else {
            UnitRegistry.unitsIn(state.converterCategory).map { it.code }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.elevatedSheet,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Units & Currency", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                if (state.converterCategory == UnitCategory.CURRENCY) {
                    IconButton(onClick = onRefreshRates, enabled = !state.currencyRefreshing) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh exchange rates", tint = palette.accent)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UnitCategory.entries.forEach { cat ->
                    val active = cat == state.converterCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) palette.accent else palette.cardSurface)
                            .border(0.75.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(999.dp))
                            .clickable { onSelectCategory(cat) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = cat.displayName,
                            color = if (active) palette.operatorText else palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // From value + unit picker
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.converterInput,
                    onValueChange = onInputChange,
                    label = { Text("Value", color = palette.textSecondary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.cardSurface,
                        unfocusedContainerColor = palette.cardSurface,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                UnitDropdown(
                    selected = state.converterFrom,
                    options = unitCodes,
                    onSelected = { onSelectUnits(it, state.converterTo) },
                )
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IconButton(onClick = onSwap) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = "Swap units", tint = palette.accent, modifier = Modifier.size(26.dp))
                }
            }

            // To output + unit picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.cardSurface)
                    .border(0.8.dp, palette.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.converterOutput?.formattedOutput ?: "—",
                    color = palette.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                UnitDropdown(
                    selected = state.converterTo,
                    options = unitCodes,
                    onSelected = { onSelectUnits(state.converterFrom, it) },
                )
            }

            if (state.converterCategory == UnitCategory.CURRENCY) {
                val dateNote = state.converterOutput?.rateAsOfDate?.let { "Rates as of $it (${state.converterOutput.rateSource})" }
                Text(
                    text = state.currencyStatus ?: dateNote ?: "Offline baseline rates",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (showSteps) {
                state.converterOutput?.steps?.let { steps ->
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.cardSurface)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        steps.forEach { s ->
                            Text("${s.index}. ${s.expressionPlain}", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(s.explanation, color = palette.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitDropdown(
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(palette.digitTop.copy(alpha = 0.7f))
                .border(0.8.dp, palette.specularTop, RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(selected, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = palette.elevatedSheet,
        ) {
            options.forEach { code ->
                DropdownMenuItem(
                    text = { Text(code, color = palette.textPrimary) },
                    onClick = {
                        onSelected(code)
                        expanded = false
                    },
                )
            }
        }
    }
}
