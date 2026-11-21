package com.example.ui.components

import android.net.Uri
import androidx.compose.runtime.Composable

@Composable
fun QrzWebViewDialog(
    callsign: String,
    onDismiss: () -> Unit
) {
    val cleanCall = callsign.trim().uppercase()
    WebViewPopupDialog(
        url = "https://www.qrz.com/db/${Uri.encode(cleanCall)}",
        title = "QRZ.com Profile",
        subtitle = cleanCall,
        onDismiss = onDismiss
    )
}
