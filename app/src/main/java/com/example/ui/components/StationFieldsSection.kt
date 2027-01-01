package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LiquidGlassAssistChip
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.GridDistanceHelper
import com.example.util.PathInfo

@Composable
internal fun DistanceBearingChip(
    pathInfo: PathInfo,
    modifier: Modifier = Modifier
) {
    LiquidGlassAssistChip(
        onClick = {},
        modifier = modifier,
        label = {
            Text(
                text = GridDistanceHelper.formatFull(pathInfo),
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = "Distance and bearing",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    )
}

@Composable
internal fun StationEquipmentSection(
    txPower: String,
    myRig: String,
    myAntenna: String,
    onTxPowerChange: (String) -> Unit,
    onMyRigChange: (String) -> Unit,
    onMyAntennaChange: (String) -> Unit,
    txPowerLocked: Boolean = false,
    rigLocked: Boolean = false,
    antennaLocked: Boolean = false,
    onToggleTxPowerLock: (() -> Unit)? = null,
    onToggleRigLock: (() -> Unit)? = null,
    onToggleAntennaLock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isIosDesign = LocalLiquidGlassEnabled.current
    if (isIosDesign) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "STATION & POWER",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = IosTokens.placeholder,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
            IosFormCard {
                IosCardTextRow(minHeight = 50.dp) {
                    IosBorderlessTextField(
                        value = txPower,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1 && clean.length <= 8) {
                                onTxPowerChange(clean)
                            }
                        },
                        placeholder = "TX Power (W)",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    if (onToggleTxPowerLock != null) {
                        androidx.compose.material3.IconButton(
                            onClick = onToggleTxPowerLock,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (txPowerLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (txPowerLocked) "Unlock TX Power" else "Lock TX Power",
                                tint = if (txPowerLocked) MaterialTheme.colorScheme.primary else IosTokens.placeholder,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IosCardHorizontalDivider()
                IosCardTextRow(minHeight = 50.dp) {
                    IosBorderlessTextField(
                        value = myRig,
                        onValueChange = { onMyRigChange(it.take(60)) },
                        placeholder = "Rig / Transceiver",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f)
                    )
                    if (onToggleRigLock != null) {
                        androidx.compose.material3.IconButton(
                            onClick = onToggleRigLock,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (rigLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (rigLocked) "Unlock Rig" else "Lock Rig",
                                tint = if (rigLocked) MaterialTheme.colorScheme.primary else IosTokens.placeholder,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IosCardHorizontalDivider()
                IosCardTextRow(minHeight = 50.dp) {
                    IosBorderlessTextField(
                        value = myAntenna,
                        onValueChange = { onMyAntennaChange(it.take(60)) },
                        placeholder = "Antenna",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f)
                    )
                    if (onToggleAntennaLock != null) {
                        androidx.compose.material3.IconButton(
                            onClick = onToggleAntennaLock,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (antennaLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (antennaLocked) "Unlock Antenna" else "Lock Antenna",
                                tint = if (antennaLocked) MaterialTheme.colorScheme.primary else IosTokens.placeholder,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Station & Power",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 4.dp)
        )
        OutlinedTextField(
            value = txPower,
            onValueChange = { raw ->
                val clean = raw.filter { it.isDigit() || it == '.' }
                if (clean.count { it == '.' } <= 1 && clean.length <= 8) {
                    onTxPowerChange(clean)
                }
            },
            label = { Text("TX Power (W)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            trailingIcon = if (onToggleTxPowerLock != null) {
                {
                    androidx.compose.material3.IconButton(onClick = onToggleTxPowerLock) {
                        Icon(
                            imageVector = if (txPowerLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (txPowerLocked) "Unlock TX Power" else "Lock TX Power",
                            tint = if (txPowerLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = myRig,
                onValueChange = { onMyRigChange(it.take(60)) },
                label = { Text("Rig") },
                singleLine = true,
                trailingIcon = if (onToggleRigLock != null) {
                    {
                        androidx.compose.material3.IconButton(onClick = onToggleRigLock) {
                            Icon(
                                imageVector = if (rigLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (rigLocked) "Unlock Rig" else "Lock Rig",
                                tint = if (rigLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else null,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = myAntenna,
                onValueChange = { onMyAntennaChange(it.take(60)) },
                label = { Text("Antenna") },
                singleLine = true,
                trailingIcon = if (onToggleAntennaLock != null) {
                    {
                        androidx.compose.material3.IconButton(onClick = onToggleAntennaLock) {
                            Icon(
                                imageVector = if (antennaLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (antennaLocked) "Unlock Antenna" else "Lock Antenna",
                                tint = if (antennaLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
