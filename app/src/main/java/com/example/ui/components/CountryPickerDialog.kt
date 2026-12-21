package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardInlineValueCell
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosModalSheet
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.ios.iosInsetGroupedListShape
import com.example.ui.components.liquid.LiquidGlassIconButton as IconButton
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import com.example.ui.components.liquid.LiquidGlassTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.network.DxccData
import com.example.network.getAllDxccEntities
import com.example.ui.screens.getFlagEmojiForCountry

@Composable
internal fun CountryPickerField(
    country: String,
    isLocked: Boolean,
    onSelectEntity: (DxccData) -> Unit,
    onClearCountry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(isLocked) {
        if (isLocked) {
            showPicker = false
        }
    }

    if (LocalLiquidGlassEnabled.current) {
        if (isLocked) {
            IosCardInlineValueCell(
                title = "Country",
                value = country,
                modifier = modifier
            )
        } else {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .clickable {
                        focusManager.clearFocus()
                        showPicker = true
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Country",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = country.ifBlank { "--" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (country.isBlank()) IosTokens.placeholder else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Box(modifier = modifier) {
            OutlinedTextField(
                value = country,
                onValueChange = {},
                label = {
                    Text(
                        "Country",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                readOnly = true,
                singleLine = true,
                trailingIcon = if (!isLocked) {
                    {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select country or region"
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (!isLocked) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(OutlinedTextFieldDefaults.shape)
                        .clickable {
                            focusManager.clearFocus()
                            showPicker = true
                        }
                )
            }
        }
    }

    if (showPicker) {
        CountryPickerDialog(
            selectedCountry = country,
            onSelect = { entity ->
                onSelectEntity(entity)
                showPicker = false
            },
            onClear = {
                onClearCountry()
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
internal fun CountryPickerDialog(
    selectedCountry: String,
    onSelect: (DxccData) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val allEntities = remember { getAllDxccEntities() }
    var searchQuery by remember { mutableStateOf("") }

    val filteredEntities = remember(searchQuery, allEntities) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allEntities
        } else {
            val startsWith = allEntities.filter {
                it.country.startsWith(q, ignoreCase = true) || it.dxcc == q
            }
            val contains = allEntities.filter { entity ->
                entity !in startsWith && (
                    entity.country.contains(q, ignoreCase = true) ||
                        entity.dxcc.contains(q, ignoreCase = true)
                    )
            }
            startsWith + contains
        }
    }

    if (LocalLiquidGlassEnabled.current) {
        IosModalSheet(
            onDismissRequest = onDismiss,
            title = "Select Country / Region",
            leadingActionLabel = "Cancel",
            trailingActionLabel = if (selectedCountry.isNotBlank()) "Clear" else null,
            onTrailingAction = if (selectedCountry.isNotBlank()) onClear else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IosFormCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = IosTokens.placeholder
                        )
                        IosBorderlessTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "Search country, region, or DXCC...",
                            modifier = Modifier.weight(1f)
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = "Clear search",
                                tint = IosTokens.placeholder,
                                modifier = Modifier.clickable { searchQuery = "" }
                            )
                        }
                    }
                }

                if (filteredEntities.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching countries or regions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IosTokens.placeholder
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 460.dp)
                            .padding(bottom = 12.dp)
                    ) {
                        items(filteredEntities.size, key = { filteredEntities[it].dxcc }) { idx ->
                            val entity = filteredEntities[idx]
                            val isSelected = entity.country.equals(selectedCountry, ignoreCase = true)
                            val flag = remember(entity.country) { getFlagEmojiForCountry(entity.country) }
                            val rowShape = iosInsetGroupedListShape(idx, filteredEntities.size, 20.dp)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(IosTokens.listRowBackground, rowShape)
                                    .clickable { onSelect(entity) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (flag.isNotBlank()) {
                                        Text(text = flag, style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entity.country,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "DXCC ${entity.dxcc}  •  ITU ${entity.itu}  •  CQ ${entity.cq}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IosTokens.placeholder
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (idx < filteredEntities.lastIndex) {
                                    IosCardHorizontalDivider(startIndent = 16.dp, endIndent = 0.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp)
            .imePadding(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        title = {
            Text(
                text = "Select Country / Region",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search country, region, or DXCC...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            androidx.compose.material3.IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filteredEntities.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching countries or regions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 420.dp)
                    ) {
                        items(filteredEntities, key = { it.dxcc }) { entity ->
                            val isSelected = entity.country.equals(selectedCountry, ignoreCase = true)
                            val flag = remember(entity.country) { getFlagEmojiForCountry(entity.country) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    )
                                    .clickable { onSelect(entity) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (flag.isNotBlank()) {
                                    Text(
                                        text = flag,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entity.country,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "DXCC ${entity.dxcc}  •  ITU ${entity.itu}  •  CQ ${entity.cq}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (selectedCountry.isNotBlank()) {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
