package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Build
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.PreviewViewport
import com.example.data.model.ConsoleEntry
import com.example.data.model.ProjectNodeEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexaAmber
import com.example.ui.theme.NexaRose
import java.io.ByteArrayInputStream

private const val PREVIEW_ORIGIN = "https://preview.nexaomni.local/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LivePreviewPane(
    nodes: List<ProjectNodeEntity>,
    activeFileName: String?,
    trigger: Int,
    jsEnabled: Boolean,
    initialViewport: PreviewViewport,
    isFullscreen: Boolean,
    consoleLogs: List<ConsoleEntry>,
    onToggleFullscreen: () -> Unit,
    onRun: () -> Unit,
    onConsoleMessage: (level: String, message: String, source: String, line: Int) -> Unit,
    onClearConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var viewport by remember { mutableStateOf(initialViewport) }
    var isStopped by remember { mutableStateOf(false) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var rendererGeneration by remember { mutableIntStateOf(0) }
    var showConsole by remember { mutableStateOf(true) }

    val fileMap = remember(nodes) {
        nodes.filter { !it.isDirectory }.associateBy { it.relativePath.trimStart('/') }
    }
    val currentFileMap by rememberUpdatedState(fileMap)
    val currentOnConsole by rememberUpdatedState(onConsoleMessage)

    val entryHtmlNode = remember(fileMap, activeFileName) {
        fileMap.values.firstOrNull {
            activeFileName != null &&
                it.name.equals(activeFileName, ignoreCase = true) &&
                it.name.endsWith(".html", true)
        }
            ?: fileMap["index.html"]
            ?: fileMap.values.firstOrNull { it.name.endsWith(".html", true) || it.name.endsWith(".htm", true) }
    }
    val currentEntryHtml by rememberUpdatedState(entryHtmlNode)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(jsEnabled, webViewRef) {
        webViewRef?.settings?.javaScriptEnabled = jsEnabled
    }

    LaunchedEffect(trigger, entryHtmlNode?.id, isStopped, rendererGeneration, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (rendererCrashed) return@LaunchedEffect
        if (isStopped) {
            runCatching {
                wv.stopLoading()
                wv.loadUrl("about:blank")
            }
            return@LaunchedEffect
        }
        val htmlNode = currentEntryHtml
        runCatching {
            if (htmlNode != null) {
                val html = injectErrorTrap(htmlNode.content)
                val base = PREVIEW_ORIGIN + htmlNode.parentPath.let { if (it.isBlank()) "" else "$it/" }
                wv.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
            } else {
                val emptyInfo = """
                    <html><body style="font-family:system-ui;padding:24px;background:#0f172a;color:#94a3b8;">
                    <h3 style="color:#22d3ee;margin-top:0;">No HTML Entry File</h3>
                    <p>Create an HTML file (for example <code>index.html</code>) in your project explorer to run a live preview.</p>
                    </body></html>
                """.trimIndent()
                wv.loadDataWithBaseURL(PREVIEW_ORIGIN, emptyInfo, "text/html", "UTF-8", null)
            }
        }.onFailure { err ->
            currentOnConsole("ERROR", "Preview load failed: ${err.localizedMessage ?: "Unknown error"}", "preview", 0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Preview toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        isStopped = false
                        onRun()
                    },
                    modifier = Modifier.testTag("preview_run_button")
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Run preview", tint = MaterialTheme.colorScheme.tertiary)
                }
                IconButton(
                    onClick = { isStopped = true },
                    modifier = Modifier.testTag("preview_stop_button")
                ) {
                    Icon(Icons.Outlined.Stop, contentDescription = "Stop preview", tint = NexaRose)
                }
                IconButton(
                    onClick = {
                        isStopped = false
                        onRun()
                    },
                    modifier = Modifier.testTag("preview_refresh_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh preview")
                }

                // Viewport toggles
                ViewportIconBtn(
                    selected = viewport == PreviewViewport.MOBILE,
                    onClick = { viewport = PreviewViewport.MOBILE },
                    contentDescription = "Mobile viewport",
                    icon = Icons.Outlined.PhoneAndroid
                )
                ViewportIconBtn(
                    selected = viewport == PreviewViewport.TABLET,
                    onClick = { viewport = PreviewViewport.TABLET },
                    contentDescription = "Tablet viewport",
                    icon = Icons.Outlined.TabletAndroid
                )
                ViewportIconBtn(
                    selected = viewport == PreviewViewport.DESKTOP,
                    onClick = { viewport = PreviewViewport.DESKTOP },
                    contentDescription = "Desktop viewport",
                    icon = Icons.Outlined.DesktopWindows
                )

                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Outlined.CloseFullscreen else Icons.Outlined.OpenInFull,
                        contentDescription = if (isFullscreen) "Exit fullscreen preview" else "Fullscreen preview"
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Sandboxed WebView canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.TopCenter
        ) {
            val targetWidth = viewport.widthDp?.dp
            val frameModifier = if (targetWidth != null && viewport != PreviewViewport.MOBILE) {
                Modifier
                    .width(targetWidth)
                    .fillMaxSize()
                    .padding(vertical = 8.dp)
            } else {
                Modifier.fillMaxSize()
            }

            Surface(
                modifier = frameModifier,
                shape = if (viewport != PreviewViewport.DESKTOP) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (rendererCrashed) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Preview renderer restarted",
                            style = MaterialTheme.typography.titleMedium,
                            color = NexaRose
                        )
                        Text(
                            text = "The sandboxed WebView process terminated unexpectedly. Your project files are safe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                rendererCrashed = false
                                isStopped = false
                                rendererGeneration++
                                onRun()
                            }
                        ) {
                            Text("Reload Preview")
                        }
                    }
                } else {
                    key(rendererGeneration) {
                        AndroidView(
                            factory = { viewContext ->
                                WebView(viewContext).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = jsEnabled
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    setBackgroundColor(android.graphics.Color.WHITE)

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                            val lvl = when (msg.messageLevel()) {
                                                ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                                                ConsoleMessage.MessageLevel.WARNING -> "WARN"
                                                ConsoleMessage.MessageLevel.LOG, ConsoleMessage.MessageLevel.TIP -> "LOG"
                                                else -> "INFO"
                                            }
                                            val src = msg.sourceId()?.substringAfterLast('/').orEmpty()
                                            currentOnConsole(lvl, msg.message().orEmpty(), src, msg.lineNumber())
                                            return true
                                        }
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(
                                            view: WebView,
                                            request: WebResourceRequest
                                        ): WebResourceResponse? {
                                            val url = request.url.toString()
                                            if (!url.startsWith(PREVIEW_ORIGIN)) return null
                                            val relPath = url
                                                .removePrefix(PREVIEW_ORIGIN)
                                                .substringBefore('?')
                                                .substringBefore('#')
                                                .trimStart('/')
                                            val node = currentFileMap[relPath] ?: return WebResourceResponse(
                                                "text/plain",
                                                "UTF-8",
                                                404,
                                                "Not Found",
                                                emptyMap(),
                                                ByteArrayInputStream("Asset not found: $relPath".toByteArray())
                                            )
                                            return WebResourceResponse(
                                                guessMimeType(node.name),
                                                "UTF-8",
                                                ByteArrayInputStream(node.content.toByteArray(Charsets.UTF_8))
                                            )
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView,
                                            detail: RenderProcessGoneDetail
                                        ): Boolean {
                                            val reason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail.didCrash()) {
                                                "Renderer crashed"
                                            } else {
                                                "Renderer reclaimed by system"
                                            }
                                            currentOnConsole("ERROR", "Preview WebView: $reason. Tap Reload Preview to recover.", "webview", 0)
                                            (view.parent as? ViewGroup)?.removeView(view)
                                            runCatching { view.destroy() }
                                            if (webViewRef === view) webViewRef = null
                                            rendererCrashed = true
                                            return true
                                        }
                                    }

                                    webViewRef = this
                                }
                            },
                            onRelease = { view ->
                                if (webViewRef === view) webViewRef = null
                                runCatching {
                                    view.stopLoading()
                                    view.webChromeClient = null
                                    view.webViewClient = WebViewClient()
                                    view.loadUrl("about:blank")
                                    (view.parent as? ViewGroup)?.removeView(view)
                                    view.removeAllViews()
                                    view.destroy()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Runtime Console & Errors Drawer
        if (showConsole) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp, max = 148.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Console (${consoleLogs.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            IconButton(onClick = onClearConsole) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Clear console",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (consoleLogs.isEmpty()) {
                        Text(
                            text = "No runtime output or errors yet.",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(consoleLogs, key = { it.id }) { entry ->
                                val tint = when (entry.level) {
                                    "ERROR" -> NexaRose
                                    "WARN" -> NexaAmber
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Text(
                                    text = "[${entry.level}] ${entry.message}" +
                                        if (entry.lineNumber > 0) " (L${entry.lineNumber})" else "",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = if (entry.level == "ERROR") FontWeight.SemiBold else FontWeight.Normal,
                                        color = tint
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewportIconBtn(
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun guessMimeType(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
    "html", "htm" -> "text/html"
    "css" -> "text/css"
    "js", "mjs", "cjs" -> "application/javascript"
    "json" -> "application/json"
    "svg" -> "image/svg+xml"
    "xml" -> "application/xml"
    else -> "text/plain"
}

private fun injectErrorTrap(html: String): String {
    val trap = """
        <script>
        window.addEventListener('error', function(e) {
          console.error(e.message + ' @ ' + (e.filename || 'inline') + ':' + (e.lineno || 0));
        });
        window.addEventListener('unhandledrejection', function(e) {
          console.error('Unhandled Promise rejection: ' + (e.reason && e.reason.message ? e.reason.message : e.reason));
        });
        </script>
    """.trimIndent()
    val headMatch = Regex("<head[^>]*>", RegexOption.IGNORE_CASE).find(html)
    return if (headMatch != null) {
        val insertAt = headMatch.range.last + 1
        html.substring(0, insertAt) + "\n" + trap + html.substring(insertAt)
    } else {
        "$trap\n$html"
    }
}
