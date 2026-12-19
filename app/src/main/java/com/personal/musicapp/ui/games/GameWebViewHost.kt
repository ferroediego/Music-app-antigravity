package com.personal.musicapp.ui.games

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.personal.musicapp.data.model.GameExperience
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val LOCAL_ASSET_HOST = "appassets.androidplatform.net"
private const val JS_BRIDGE_NAME = "AndroidBridge"

/**
 * Full-screen offline WebView host tailored for Samsung Galaxy A23 4G (4 GB RAM):
 * - Instantiated strictly on-demand when an experience is launched (never preloaded on hub).
 * - Serves local assets exclusively via WebViewAssetLoader with blockNetworkLoads = true.
 * - Blocks external http/https requests with 403 while allowing about:blank teardown.
 * - Marshals every @JavascriptInterface action cleanly onto the Main Thread.
 * - Keeps screen awake (FLAG_KEEP_SCREEN_ON) ONLY for 3D ambient experiences.
 * - Waits for window.__disposeScene?.() callback (with safe timeout fallback) before destroying WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GameWebViewHost(
    experience: GameExperience,
    bridgeState: GameBridgeState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSaveHighScore: (String, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val latestTogglePlayPause by rememberUpdatedState(onTogglePlayPause)
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestSaveHighScore by rememberUpdatedState(onSaveHighScore)
    val latestClose by rememberUpdatedState(onClose)

    val initialJson = remember(experience.id) { bridgeState.toJson() }
    val latestJsonRef = remember(experience.id) { AtomicReference(initialJson) }
    val pageLoaded = remember(experience.id) { AtomicBoolean(false) }
    var webViewRef by remember(experience.id) { mutableStateOf<WebView?>(null) }

    val targetUrl = remember(experience.id) {
        "https://$LOCAL_ASSET_HOST/assets/${experience.assetPath}"
    }

    // Keep screen on ONLY for 3D ambient experiences (Flower Field & Endless Road)
    DisposableEffect(experience.id, experience.keepScreenOn) {
        val window = context.findActivity()?.window
        if (experience.keepScreenOn && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (experience.keepScreenOn && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Intercept system back button to close cleanly and trigger full WebView teardown
    BackHandler(enabled = true) {
        latestClose()
    }

    // Push live state updates into JS whenever playback, mood, theme, accent, fps, or quality changes
    val currentJson = bridgeState.toJson()
    LaunchedEffect(currentJson, webViewRef) {
        latestJsonRef.set(currentJson)
        val wv = webViewRef
        if (wv != null && pageLoaded.get()) {
            runCatching {
                wv.evaluateJavascript("window.__onAndroidState && window.__onAndroidState($currentJson);", null)
            }
        }
    }

    // Pause requestAnimationFrame & WebView timers when app goes to background
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    runCatching {
                        wv.evaluateJavascript("window.__setPaused && window.__setPaused(true);", null)
                        wv.onPause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    runCatching {
                        wv.onResume()
                        wv.evaluateJavascript("window.__setPaused && window.__setPaused(false);", null)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Strict memory & WebGL teardown when closing the experience or leaving Games tab
    DisposableEffect(experience.id) {
        onDispose {
            val wv = webViewRef ?: return@onDispose
            webViewRef = null
            pageLoaded.set(false)

            val finalized = AtomicBoolean(false)
            val finalizeDestroy: () -> Unit = {
                if (finalized.compareAndSet(false, true)) {
                    runCatching {
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.clearHistory()
                        wv.onPause()
                        wv.removeJavascriptInterface(JS_BRIDGE_NAME)
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        wv.removeAllViews()
                        wv.destroy()
                    }
                }
            }

            // Wait for JS scene & WebGL context disposal callback, with 150ms safety fallback
            mainHandler.postDelayed(finalizeDestroy, 150L)
            val evaluated = runCatching {
                wv.evaluateJavascript("window.__disposeScene && window.__disposeScene();") {
                    mainHandler.post(finalizeDestroy)
                }
            }
            if (evaluated.isFailure) {
                mainHandler.post(finalizeDestroy)
            }
        }
    }

    val bridgeObject = remember(experience.id) {
        object {
            @JavascriptInterface
            fun getBridgeState(): String = latestJsonRef.get()

            @JavascriptInterface
            fun togglePlayPause() {
                mainHandler.post { latestTogglePlayPause() }
            }

            @JavascriptInterface
            fun nextTrack() {
                mainHandler.post { latestSkipNext() }
            }

            @JavascriptInterface
            fun prevTrack() {
                mainHandler.post { latestSkipPrevious() }
            }

            @JavascriptInterface
            fun closeGame() {
                mainHandler.post { latestClose() }
            }

            @JavascriptInterface
            fun saveHighScore(gameId: String?, score: Int) {
                val safeId = gameId?.takeIf { it.isNotBlank() } ?: experience.id
                if (score >= 0) {
                    mainHandler.post { latestSaveHighScore(safeId, score) }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val assetLoader = WebViewAssetLoader.Builder()
                    .setDomain(LOCAL_ASSET_HOST)
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                    .build()

                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.BLACK)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = WebView.OVER_SCROLL_NEVER

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        blockNetworkLoads = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        allowFileAccess = false
                        allowContentAccess = false
                        mediaPlaybackRequiresUserGesture = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }

                    addJavascriptInterface(bridgeObject, JS_BRIDGE_NAME)
                    webChromeClient = WebChromeClient()

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            val scheme = uri.scheme?.lowercase()
                            if (uri.host.equals(LOCAL_ASSET_HOST, ignoreCase = true)) {
                                return assetLoader.shouldInterceptRequest(uri)
                            }
                            // Block external http/https strictly while leaving about:blank untouched
                            if (scheme == "http" || scheme == "https") {
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    403,
                                    "Offline Only",
                                    emptyMap(),
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            return null
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val uri = request?.url ?: return true
                            val scheme = uri.scheme?.lowercase()
                            if (uri.toString() == "about:blank") return false
                            if ((scheme == "http" || scheme == "https") &&
                                uri.host.equals(LOCAL_ASSET_HOST, ignoreCase = true)
                            ) {
                                return false
                            }
                            return true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (url != null && url != "about:blank") {
                                pageLoaded.set(true)
                                val json = latestJsonRef.get()
                                runCatching {
                                    view?.evaluateJavascript(
                                        "window.__onAndroidState && window.__onAndroidState($json);",
                                        null
                                    )
                                }
                            }
                        }
                    }

                    webViewRef = this
                    loadUrl(targetUrl)
                }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
