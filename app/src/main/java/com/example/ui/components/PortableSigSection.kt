package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ios.IosBorderlessTextField
import com.example.ui.components.ios.IosCardHorizontalDivider
import com.example.ui.components.ios.IosCardTextRow
import com.example.ui.components.ios.IosFormCard
import com.example.ui.components.ios.IosTokens
import com.example.ui.components.liquid.LocalLiquidGlassEnabled
import com.example.util.AdifHelper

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
    if (LocalLiquidGlassEnabled.current) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "PORTABLE (POTA / SOTA)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = IosTokens.placeholder,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp)
            )
            IosFormCard {
                IosSigRefRow(
                    placeholder = "Their Park / Summit Ref",
                    sig = sig,
                    sigInfo = sigInfo,
                    onChange = onSigChange
                )
                IosCardHorizontalDivider()
                IosSigRefRow(
                    placeholder = "My Park / Summit Ref",
                    sig = mySig,
                    sigInfo = mySigInfo,
                    onChange = onMySigChange
                )
            }
        }
        return
    }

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
private fun IosSigRefRow(
    placeholder: String,
    sig: String,
    sigInfo: String,
    onChange: (String, String) -> Unit
) {
    val activeProgram = sig.uppercase().takeIf { it == "POTA" || it == "SOTA" }
        ?: if (sigInfo.isNotBlank()) (if (sigInfo.contains("/")) "SOTA" else "POTA") else ""
    val validationHint = if (sigInfo.isNotBlank()) AdifHelper.validatePortableRefFormat(activeProgram, sigInfo) else null

    Column(modifier = Modifier.fillMaxWidth()) {
        IosCardTextRow(minHeight = 50.dp) {
            IosBorderlessTextField(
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
                placeholder = placeholder,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.weight(1f)
            )
            listOf("POTA", "SOTA").forEach { prog ->
                val selected = activeProgram == prog
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else IosTokens.fieldFill
                        )
                        .clickable { onChange(prog, sigInfo) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = prog,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (validationHint != null) {
            Text(
                text = validationHint,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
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
    val validationHint = if (sigInfo.isNotBlank()) AdifHelper.validatePortableRefFormat(activeProgram, sigInfo) else null

    Column(modifier = Modifier.fillMaxWidth()) {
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
                isError = validationHint != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.weight(1f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = activeProgram == "POTA",
                        onClick = { onChange("POTA", sigInfo) },
                        label = { Text("POTA", style = MaterialTheme.typography.labelSmall) },
                        shape = CircleShape
                    )
                    FilterChip(
                        selected = activeProgram == "SOTA",
                        onClick = { onChange("SOTA", sigInfo) },
                        label = { Text("SOTA", style = MaterialTheme.typography.labelSmall) },
                        shape = CircleShape
                    )
                }
            }
        }
        if (validationHint != null) {
            Text(
                text = validationHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp)
            )
        }
    }
}
