package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class WebPopupData(
    val url: String,
    val title: String? = null,
    val subtitle: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewPopupDialog(
    url: String,
    title: String? = null,
    subtitle: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentUrl by remember(url) { mutableStateOf(url) }
    var webPageTitle by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val displayTitle = title ?: webPageTitle ?: try {
        Uri.parse(currentUrl).host?.removePrefix("www.") ?: "Web Page"
    } catch (_: Exception) {
        "Web Page"
    }

    val displaySubtitle = subtitle ?: try {
        Uri.parse(currentUrl).host ?: currentUrl
    } catch (_: Exception) {
        currentUrl
    }

    // Intercept back button if webview can navigate back
    BackHandler(enabled = webViewRef?.canGoBack() == true) {
        webViewRef?.goBack()
    }

    Dialog(
        onDismissRequest = {
            if (webViewRef?.canGoBack() == true) {
                webViewRef?.goBack()
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            val isTablet = maxWidth >= 600.dp
            val isLandscape = maxWidth > maxHeight

            Surface(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth(if (isTablet) 0.88f else 1f)
                    .fillMaxHeight(if (isTablet && isLandscape) 0.85f else if (isTablet) 0.85f else 0.82f),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopAppBar(
                        title = {
                            Column(modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = displaySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    try {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Web Link", currentUrl)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Link copied to clipboard", Toast.LENGTH_SHORT).show()
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Could not copy link", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Link")
                            }
                            IconButton(
                                onClick = {
                                    try {
                                        val parsed = Uri.parse(currentUrl)
                                        if (parsed.scheme.equals("https", ignoreCase = true)) {
                                            val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                            }
                                            context.startActivity(intent)
                                        } else {
                                            Toast.makeText(context, "Blocked unsupported link scheme", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Could not open browser", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Browser")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    )

                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
                                    webViewRef = this
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    settings.javaScriptCanOpenWindowsAutomatically = false
                                    settings.setGeolocationEnabled(false)
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                                    isVerticalScrollBarEnabled = true
                                    isHorizontalScrollBarEnabled = true
                                    overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                            val nextUri = request?.url ?: return true
                                            val scheme = nextUri.scheme?.lowercase() ?: return true
                                            return when (scheme) {
                                                "https" -> {
                                                    currentUrl = nextUri.toString()
                                                    false // Allow WebView to load HTTPS URL
                                                }
                                                "mailto" -> {
                                                    try {
                                                        val intent = Intent(Intent.ACTION_VIEW, nextUri).apply {
                                                            addCategory(Intent.CATEGORY_BROWSABLE)
                                                        }
                                                        view?.context?.startActivity(intent)
                                                    } catch (_: Exception) {}
                                                    true
                                                }
                                                else -> {
                                                    // Block cleartext http://, intent://, file://, content://, javascript:, and unknown schemes
                                                    true
                                                }
                                            }
                                        }

                                        override fun onPageStarted(view: WebView?, startingUrl: String?, favicon: Bitmap?) {
                                            super.onPageStarted(view, startingUrl, favicon)
                                            isLoading = true
                                            if (!startingUrl.isNullOrBlank()) {
                                                currentUrl = startingUrl
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                            super.onPageFinished(view, finishedUrl)
                                            isLoading = false
                                            if (!finishedUrl.isNullOrBlank()) {
                                                currentUrl = finishedUrl
                                            }
                                            val titleCandidate = view?.title
                                            if (!titleCandidate.isNullOrBlank() && !titleCandidate.startsWith("http")) {
                                                webPageTitle = titleCandidate
                                            }
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            super.onReceivedError(view, request, error)
                                            isLoading = false
                                        }
                                    }
                                    loadUrl(url)
                                }
                            },
                            update = { webView ->
                                webViewRef = webView
                            },
                            onRelease = { webView ->
                                webView.stopLoading()
                                webView.destroy()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )

                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
