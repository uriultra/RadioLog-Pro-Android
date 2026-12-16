package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object ExternalBrowserHelper {
    fun openUrl(context: Context, url: String) {
        val parsed = Uri.parse(url.trim())
        val scheme = parsed.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No browser app found to open this link.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openQrzCallsign(context: Context, callsign: String) {
        val cleanCall = callsign.trim().uppercase()
        if (cleanCall.isEmpty()) return
        openUrl(context, "https://www.qrz.com/db/${Uri.encode(cleanCall)}")
    }
}
