package com.example.ui.components

import androidx.compose.runtime.Composable

@Composable
fun QrzWebViewDialog(
    callsign: String,
    onDismiss: () -> Unit
) {
    val cleanCall = callsign.trim().uppercase()
    WebViewPopupDialog(
        url = "https://www.qrz.com/db/$cleanCall",
        title = "QRZ.com Profile",
        subtitle = cleanCall,
        onDismiss = onDismiss
    )
}
