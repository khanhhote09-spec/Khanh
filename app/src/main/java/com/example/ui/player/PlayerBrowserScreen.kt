package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.model.AppSettings
import com.example.data.security.UrlSecurity
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerBrowserScreen(
    initialUrl: String,
    initialTitle: String,
    settings: AppSettings,
    bookmarks: List<BookmarkEntity>,
    onToggleBookmark: (url: String, title: String, imageUrl: String) -> Unit,
    onRecordHistory: (url: String, title: String, imageUrl: String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val safeInitialUrl = remember(initialUrl, settings.baseDomain) {
        if (UrlSecurity.isSafeHttpUrl(initialUrl)) {
            initialUrl
        } else {
            UrlSecurity.buildBaseUrl(settings.baseDomain)
        }
    }

    var currentUrl by remember { mutableStateOf(safeInitialUrl) }
    var currentTitle by remember { mutableStateOf(initialTitle.ifBlank { settings.baseDomain }) }
    var currentOgImage by remember { mutableStateOf("") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Fullscreen video state
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val isBookmarked = bookmarks.any { it.url == currentUrl }
    val blockedToastText = stringResource(R.string.player_blocked_toast)
    val bookmarkedToastText = stringResource(R.string.player_bookmarked_toast)
    val unbookmarkedToastText = stringResource(R.string.player_unbookmarked_toast)

    fun setSystemFullscreen(enabled: Boolean) {
        val window = activity?.window ?: return
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun exitFullscreenIfNeeded(): Boolean {
        if (customVideoView != null) {
            customViewCallback?.onCustomViewHidden()
            customVideoView = null
            customViewCallback = null
            setSystemFullscreen(false)
            return true
        }
        return false
    }

    BackHandler {
        when {
            exitFullscreenIfNeeded() -> Unit
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            setSystemFullscreen(false)
            webViewRef?.apply {
                stopLoading()
                webChromeClient = null
                loadUrl("about:blank")
                destroy()
            }
            webViewRef = null
        }
    }

    val openExternal = { url: String ->
        if (UrlSecurity.isSafeHttpUrl(url)) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    val shareUrl = { url: String, title: String ->
        if (UrlSecurity.isSafeHttpUrl(url)) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n$url")
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    if (!exitFullscreenIfNeeded()) onClose()
                                },
                                modifier = Modifier.testTag("player_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (settings.blockPopups) Icons.Filled.Shield else Icons.Outlined.Shield,
                                        contentDescription = stringResource(
                                            if (settings.blockPopups) R.string.player_ad_shield_on
                                            else R.string.player_ad_shield_off
                                        ),
                                        modifier = Modifier.size(12.dp),
                                        tint = if (settings.blockPopups) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = UrlSecurity.extractHost(currentUrl).ifBlank { settings.baseDomain },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    val targetWasBookmarked = isBookmarked
                                    onToggleBookmark(currentUrl, currentTitle, currentOgImage)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (targetWasBookmarked) unbookmarkedToastText else bookmarkedToastText
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("player_bookmark_button"),
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = stringResource(
                                        if (isBookmarked) R.string.action_saved else R.string.action_save
                                    ),
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier.testTag("player_more_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.cd_more_options),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_reload)) },
                                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            hasError = false
                                            webViewRef?.reload()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_share)) },
                                        leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            shareUrl(currentUrl, currentTitle)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_open_external)) },
                                        leadingIcon = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            openExternal(currentUrl)
                                        },
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isLoading && loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { webViewRef?.goBack() },
                                enabled = canGoBack,
                                modifier = Modifier.testTag("player_nav_back"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = if (canGoBack) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.outline,
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.goForward() },
                                enabled = canGoForward,
                                modifier = Modifier.testTag("player_nav_forward"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = stringResource(R.string.action_forward),
                                    tint = if (canGoForward) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.outline,
                                )
                            }
                            IconButton(
                                onClick = {
                                    hasError = false
                                    webViewRef?.reload()
                                },
                                modifier = Modifier.testTag("player_nav_reload"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.action_reload),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = {
                                    hasError = false
                                    webViewRef?.loadUrl(UrlSecurity.buildBaseUrl(settings.baseDomain))
                                },
                                modifier = Modifier.testTag("player_nav_home"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = stringResource(R.string.nav_home),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(android.graphics.Color.parseColor("#090C14"))

                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            this.settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                loadsImagesAutomatically = true
                                mediaPlaybackRequiresUserGesture = false
                                allowFileAccess = false
                                allowContentAccess = false
                                javaScriptCanOpenWindowsAutomatically = false
                                setSupportMultipleWindows(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                cacheMode = WebSettings.LOAD_DEFAULT
                                userAgentString = if (settings.desktopUserAgent) {
                                    DESKTOP_USER_AGENT
                                } else {
                                    MOBILE_USER_AGENT
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val target = request?.url?.toString() ?: return true
                                    if (!UrlSecurity.isSafeHttpUrl(target)) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(blockedToastText)
                                        }
                                        return true
                                    }
                                    if (
                                        settings.blockPopups &&
                                        request.isForMainFrame &&
                                        !UrlSecurity.isSameOrRelatedDomain(target, settings.baseDomain)
                                    ) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(blockedToastText)
                                        }
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    isLoading = true
                                    hasError = false
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    loadProgress = 100
                                    val finishedUrl = url ?: return
                                    if (!UrlSecurity.isSafeHttpUrl(finishedUrl)) return
                                    currentUrl = finishedUrl
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true

                                    // Extract read-only page metadata safely without exposing any JS interface
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                          var t = document.title || '';
                                          var og = document.querySelector('meta[property="og:image"]');
                                          var img = og ? (og.getAttribute('content') || '') : '';
                                          return JSON.stringify({title: t, image: img});
                                        })();
                                        """.trimIndent()
                                    ) { raw ->
                                        runCatching {
                                            val jsonStr = raw?.let {
                                                org.json.JSONTokener(it).nextValue() as? String
                                            } ?: return@runCatching
                                            val obj = JSONObject(jsonStr)
                                            val pageTitle = obj.optString("title").trim()
                                            val pageImg = obj.optString("image").trim()
                                            if (pageTitle.isNotBlank()) {
                                                currentTitle = pageTitle
                                            }
                                            val safeImg = if (UrlSecurity.isSafeHttpUrl(pageImg)) pageImg else ""
                                            if (safeImg.isNotBlank()) {
                                                currentOgImage = safeImg
                                            }
                                            if (UrlSecurity.isSameOrRelatedDomain(finishedUrl, settings.baseDomain)) {
                                                onRecordHistory(
                                                    finishedUrl,
                                                    pageTitle.ifBlank { currentTitle },
                                                    safeImg,
                                                )
                                            }
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        hasError = true
                                        isLoading = false
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    if (newProgress >= 100) isLoading = false
                                }

                                override fun onShowCustomView(
                                    view: View?,
                                    callback: CustomViewCallback?,
                                ) {
                                    if (view == null) return
                                    if (customVideoView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customVideoView = view
                                    customViewCallback = callback
                                    setSystemFullscreen(true)
                                }

                                override fun onHideCustomView() {
                                    exitFullscreenIfNeeded()
                                }
                            }

                            webViewRef = this
                            loadUrl(safeInitialUrl)
                        }
                    },
                    update = { view ->
                        val desiredUa = if (settings.desktopUserAgent) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                        if (view.settings.userAgentString != desiredUa) {
                            view.settings.userAgentString = desiredUa
                        }
                    },
                )

                if (hasError) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(72.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.WifiOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = stringResource(R.string.player_error_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.player_error_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = {
                                        hasError = false
                                        webViewRef?.reload()
                                    },
                                    modifier = Modifier.testTag("player_retry_button"),
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                                OutlinedButton(
                                    onClick = { openExternal(currentUrl) },
                                    modifier = Modifier.testTag("player_open_external_button"),
                                ) {
                                    Text(stringResource(R.string.action_open_browser))
                                }
                            }
                        }
                    }
                }
            }
        }

        // True fullscreen landscape video container overlay
        val videoView = customVideoView
        if (videoView != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        keepScreenOn = true
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { container ->
                    if (videoView.parent !== container) {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        container.removeAllViews()
                        container.addView(
                            videoView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
            )
        }
    }
}
