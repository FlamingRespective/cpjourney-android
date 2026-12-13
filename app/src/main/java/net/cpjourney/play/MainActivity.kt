package net.cpjourney.play

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.GestureDetector
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import net.cpjourney.play.databinding.ActivityMainBinding

/**
 * Main activity for Club Penguin Journey Android app.
 * Loads the game in a WebView optimized for mobile gameplay.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var webView: WebView? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var originalOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val webViewHandler = Handler(Looper.getMainLooper())
    private var isFullscreen = true
    private var controlsOverlay: ControlsOverlay? = null

    companion object {
        private const val TAG = "CPJourneyMainActivity"
        private const val FILE_CHOOSER_RESULT_CODE = 1001
        private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable edge-to-edge display
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWindowInsets()
        setupWebView()
        setupControlsOverlay()
        setupSwipeGestures()
        loadGame()
    }

    /**
     * Configure window insets for immersive fullscreen experience.
     */
    private fun setupWindowInsets() {
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.isAppearanceLightNavigationBars = false
        controller.isAppearanceLightStatusBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        // Hide system bars initially
        hideSystemBars()

        binding.root.setOnApplyWindowInsetsListener { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /**
     * Configure and setup the WebView for optimal game performance.
     */
    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun setupWebView() {
        val wv = binding.gameWebview
        webView = wv

        val settings = wv.settings
        // Enable JavaScript (required for Unity WebGL and game)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        settings.mediaPlaybackRequiresUserGesture = false

        // Viewport and zoom settings for mobile
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.textZoom = 100

        // Performance settings (some APIs deprecated but still functional)
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        // settings.geolocationEnabled = true // Deprecated API

        // Hardware acceleration
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        // User agent
        settings.userAgentString = CPJourneyApplication.USER_AGENT

        // Mixed content handling (for HTTP resources on HTTPS page)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        // Touch handling
        wv.setOnTouchListener { _, _ ->
            // Request focus for keyboard input
            wv.requestFocus()
            false
        }

        // WebViewClient for navigation handling
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                return handleUrlLoading(view, url)
            }

            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                return handleUrlLoading(view, url)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                binding.loadingProgress.visibility = View.VISIBLE
                binding.loadingText.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                binding.loadingProgress.visibility = View.GONE
                binding.loadingText.visibility = View.GONE

                // Inject mobile optimizations after page load
                injectMobileOptimizations()

                // Request focus for game input
                view.requestFocus()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                super.onReceivedError(view, request, error)
                Log.e(TAG, "WebView error: ${error.description} (${error.errorCode}) for URL: ${request.url}")

                if (request.url.toString() == CPJourneyApplication.GAME_URL) {
                    showErrorDialog(error.description.toString())
                }
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: android.webkit.WebResourceResponse) {
                super.onReceivedHttpError(view, request, errorResponse)
                Log.w(TAG, "HTTP error: ${errorResponse.statusCode} for URL: ${request.url}")
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                // Inject optimizations on navigation
                webViewHandler.postDelayed(::injectMobileOptimizations, 500)
            }
        }

        // WebChromeClient for fullscreen, permissions, console
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                binding.loadingProgress.progress = newProgress
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                // Handle fullscreen video/canvas
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                originalOrientation = requestedOrientation
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                customView = view
                customViewCallback = callback
                binding.fullscreenContainer.addView(view, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ))
                binding.fullscreenContainer.visibility = View.VISIBLE
                binding.gameWebview.visibility = View.GONE
                hideSystemBars()
                isFullscreen = true
            }

            override fun onHideCustomView() {
                super.onHideCustomView()
                if (customView == null) return
                customViewCallback?.onCustomViewHidden()
                binding.fullscreenContainer.removeView(customView!!)
                binding.fullscreenContainer.visibility = View.GONE
                customView = null
                customViewCallback = null
                binding.gameWebview.visibility = View.VISIBLE
                requestedOrientation = originalOrientation
                isFullscreen = false
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                // Grant permissions for game (camera, microphone, geolocation, etc.)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    request.grant(request.resources)
                }
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
                callback.invoke(origin, true, false)
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                if (true) { // BuildConfig.DEBUG
                    Log.d("CPJourneyJS", "[${consoleMessage.sourceId()}:${consoleMessage.lineNumber()}] ${consoleMessage.message()}")
                }
                return super.onConsoleMessage(consoleMessage)
            }
        }

        // Download listener
        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            if (URLUtil.isValidUrl(url)) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
            }
        }

        // Add JavaScript interface for game communication
        wv.addJavascriptInterface(GameBridge(), "CPJourneyAndroid")

        // Touch handling for game
        wv.setOnTouchListener { _, event ->
            handleTouchEvent(event)
            false
        }
    }

    /**
     * Handle URL loading - keep game domain in WebView, open external in browser.
     */
    private fun handleUrlLoading(view: WebView, url: String): Boolean {
        val uri = Uri.parse(url)
        val host = uri.host ?: ""

        // Allow game domain and subdomains
        if (host == "play.cpjourney.net" || host == "cpjourney.net" || host.endsWith(".cpjourney.net")) {
            return false // Load in WebView
        }

        // Handle special URLs
        if (url.startsWith("mailto:") || url.startsWith("tel:") || url.startsWith("intent:")) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not handle URL: $url", e)
            }
            return true
        }

        // Open external links in browser
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return true
    }

    /**
     * Inject mobile-specific CSS and JavaScript optimizations.
     */
    private fun injectMobileOptimizations() {
        webView?.evaluateJavascript("""
            (function() {
                // Mobile viewport fix
                var meta = document.querySelector('meta[name="viewport"]');
                if (!meta) {
                    meta = document.createElement('meta');
                    meta.name = 'viewport';
                    document.head.appendChild(meta);
                }
                meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover';

                // Prevent zoom on double tap
                document.documentElement.style.touchAction = 'manipulation';

                // Game container optimizations
                var containers = document.querySelectorAll('#game-container, #unity-container, canvas, .game-canvas');
                containers.forEach(function(el) {
                    el.style.touchAction = 'none';
                    el.style.width = '100%';
                    el.style.height = '100%';
                    el.style.maxWidth = '100%';
                    el.style.maxHeight = '100%';
                });

                // Hide scrollbars
                var style = document.getElementById('cpjourney-mobile-styles');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'cpjourney-mobile-styles';
                    document.head.appendChild(style);
                }
                style.textContent = `
                    html, body {
                        overflow: hidden !important;
                        width: 100% !important;
                        height: 100% !important;
                        margin: 0 !important;
                        padding: 0 !important;
                        touch-action: none !important;
                        -webkit-touch-callout: none;
                        -webkit-user-select: none;
                        user-select: none;
                    }
                    * {
                        -webkit-tap-highlight-color: transparent;
                    }
                    canvas {
                        display: block !important;
                    }
                    ::-webkit-scrollbar {
                        display: none;
                    }
                `;

                // Focus game canvas
                var canvas = document.querySelector('canvas');
                if (canvas) {
                    canvas.focus();
                }

                // Notify Android that optimizations are applied
                if (window.CPJourneyAndroid) {
                    CPJourneyAndroid.onOptimizationsApplied();
                }
            })();
        """.trimIndent()) { result ->
            Log.d(TAG, "Mobile optimizations injected: $result")
        }
    }

    /**
     * Setup virtual controls overlay for mobile gameplay.
     */
    private fun setupControlsOverlay() {
        controlsOverlay = ControlsOverlay(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        binding.controlsContainer.addView(controlsOverlay!!)

        // Show/hide controls based on game state
        webView?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            // Controls are always available but can be toggled
        }
    }

    /**
     * Handle swipe gestures for navigation.
     */
    private fun setupSwipeGestures() {
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val swipeThreshold = 100
                val velocityThreshold = 100

                e1?.let { e1 ->
                    if (e1.x - e2.x > swipeThreshold && Math.abs(velocityX) > velocityThreshold) {
                        // Swipe left - could go forward
                        webView?.goForward()
                        return true
                    } else if (e2.x - e1.x > swipeThreshold && Math.abs(velocityX) > velocityThreshold) {
                        // Swipe right - could go back
                        webView?.goBack()
                        return true
                    }
                }
                return false
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                // Double tap to toggle fullscreen
                toggleFullscreen()
                return true
            }
        })

        binding.root.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            false
        }
    }

    /**
     * Handle touch events for game input.
     */
    private fun handleTouchEvent(event: MotionEvent): Boolean {
        // Forward touch to WebView for game handling
        webView?.onTouchEvent(event)
        return false
    }

    /**
     * Load the game URL.
     */
    private fun loadGame() {
        webView?.loadUrl(CPJourneyApplication.GAME_URL)
    }

    /**
     * Show error dialog for loading failures.
     */
    private fun showErrorDialog(message: String) {
        runOnUiThread {
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Connection Error")
                .setMessage("Failed to load Club Penguin Journey: $message\n\nCheck your internet connection and try again.")
                .setPositiveButton("Retry") { _, _ -> loadGame() }
                .setNegativeButton("Open in Browser") { _, _ ->
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(CPJourneyApplication.GAME_URL))
                    startActivity(intent)
                }
                .setCancelable(false)
                .show()
        }
    }

    /**
     * Toggle immersive fullscreen mode.
     */
    private fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        if (isFullscreen) {
            hideSystemBars()
            controlsOverlay?.visibility = View.GONE
        } else {
            showSystemBars()
            controlsOverlay?.visibility = View.VISIBLE
        }
    }

    /**
     * Hide system bars for immersive experience.
     */
    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /**
     * Show system bars.
     */
    private fun showSystemBars() {
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    // ========== Activity Lifecycle ==========

    override fun onResume() {
        super.onResume()
        webView?.onResume()
        hideSystemBars()
    }

    override fun onPause() {
        super.onPause()
        webView?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        webView?.destroy()
        webView = null
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Handle orientation changes
        webViewHandler.postDelayed(::injectMobileOptimizations, 100)
    }

    override fun onBackPressed() {
        if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else if (customView != null) {
            // Exit fullscreen video
            (webView?.webChromeClient as? WebChromeClient)?.onHideCustomView()
        } else {
            // Show exit confirmation
            showExitDialog()
        }
    }

    private fun showExitDialog() {
        AlertDialog.Builder(this)
            .setTitle("Exit Game?")
            .setMessage("Are you sure you want to exit Club Penguin Journey?")
            .setPositiveButton("Exit") { _, _ -> finish() }
            .setNegativeButton("Stay", null)
            .show()
    }

    // ========== Menu ==========

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_reload -> {
                webView?.reload()
                true
            }
            R.id.menu_fullscreen -> {
                toggleFullscreen()
                true
            }
            R.id.menu_copy_url -> {
                copyUrlToClipboard()
                true
            }
            R.id.menu_open_browser -> {
                openInBrowser()
                true
            }
            R.id.menu_settings -> {
                // TODO: Open settings
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun copyUrlToClipboard() {
        webView?.url?.let { url ->
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("CPJourney URL", url)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "URL copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openInBrowser() {
        webView?.url?.let { url ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        }
    }

    // ========== File Chooser Handling ==========

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_CHOOSER_RESULT_CODE) {
            fileChooserCallback?.onReceiveValue(
                if (resultCode == RESULT_OK) {
                    data?.let { Uri.parse(it.dataString) }?.let { arrayOf(it) } ?: emptyArray()
                } else {
                    emptyArray()
                }
            )
            fileChooserCallback = null
        }
    }

    // ========== JavaScript Bridge ==========

    /**
     * Bridge for communication between WebView (game) and Android.
     */
    inner class GameBridge {
        @JavascriptInterface
        fun onOptimizationsApplied() {
            Log.d(TAG, "Mobile optimizations applied successfully")
        }

        @JavascriptInterface
        fun showToast(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show() }
        }

        @JavascriptInterface
        fun vibrate(pattern: String) {
            // Parse vibration pattern from JSON
            try {
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                if (vibrator.hasVibrator()) {
                    vibrator.vibrate(android.os.VibrationEffect.createOneShot(50, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Vibration failed", e)
            }
        }

        @JavascriptInterface
        fun keepScreenOn(enabled: Boolean) {
            runOnUiThread {
                if (enabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        @JavascriptInterface
        fun getDeviceInfo(): String {
            return """{
                "platform": "android",
                "version": "${Build.VERSION.RELEASE}",
                "model": "${Build.MODEL}",
                "manufacturer": "${Build.MANUFACTURER}",
                "screenWidth": ${resources.displayMetrics.widthPixels},
                "screenHeight": ${resources.displayMetrics.heightPixels},
                "density": ${resources.displayMetrics.density}
            }""".trimIndent()
        }
    }
}