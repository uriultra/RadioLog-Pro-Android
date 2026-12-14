package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

@Composable
internal fun PortableSigSection(
    sig: String,
    sigInfo: String,
    mySig: String,
    mySigInfo: String,
    onSigChange: (sig: String, sigInfo: String) -> Unit,
    onMySigChange: (mySig: String, mySigInfo: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Portable (POTA / SOTA)",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 4.dp)
        )

        SigRefRow(
            label = "Their Park / Summit Ref",
            sig = sig,
            sigInfo = sigInfo,
            onChange = onSigChange
        )

        SigRefRow(
            label = "My Park / Summit Ref",
            sig = mySig,
            sigInfo = mySigInfo,
            onChange = onMySigChange
        )
    }
}

@Composable
private fun SigRefRow(
    label: String,
    sig: String,
    sigInfo: String,
    onChange: (String, String) -> Unit
) {
    val activeProgram = sig.uppercase().takeIf { it == "POTA" || it == "SOTA" }
        ?: if (sigInfo.isNotBlank()) (if (sigInfo.contains("/")) "SOTA" else "POTA") else ""

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = sigInfo,
            onValueChange = { raw ->
                val clean = raw.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == '/' || it == ',' || it == ' ' }.take(40)
                val resolvedSig = when {
                    clean.isBlank() -> ""
                    sig.equals("POTA", ignoreCase = true) || sig.equals("SOTA", ignoreCase = true) -> {
                        if (clean.contains("/")) "SOTA" else sig.uppercase()
                    }
                    clean.contains("/") -> "SOTA"
                    else -> "POTA"
                }
                onChange(resolvedSig, clean)
            },
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.weight(1f)
        )
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = activeProgram == "POTA",
                    onClick = { onChange("POTA", sigInfo) },
                    label = { Text("POTA", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = activeProgram == "SOTA",
                    onClick = { onChange("SOTA", sigInfo) },
                    label = { Text("SOTA", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}
