package com.goryavrumyan.mediaplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var connectLayout: ScrollView
    private lateinit var webView: WebView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var btnFloatingServer: ImageButton
    private lateinit var etServerUrl: EditText
    private lateinit var tvStatus: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnScanQr: Button

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val prefs by lazy {
        getSharedPreferences("gor_media_prefs", Context.MODE_PRIVATE)
    }

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim()
        if (!contents.isNullOrEmpty()) {
            val normalized = normalizeUrl(contents)
            etServerUrl.setText(normalized)
            setStatus("QR считан: $normalized", "#10B981")
            connectToServer(normalized)
        } else {
            Toast.makeText(this, "Сканирование отменено", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        connectLayout = findViewById(R.id.connectLayout)
        webView = findViewById(R.id.webView)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        btnFloatingServer = findViewById(R.id.btnFloatingServer)
        etServerUrl = findViewById(R.id.etServerUrl)
        tvStatus = findViewById(R.id.tvStatus)
        btnConnect = findViewById(R.id.btnConnect)
        btnScanQr = findViewById(R.id.btnScanQr)

        setupWebView()
        setupBackNavigation()

        val savedUrl = prefs.getString("server_url", "") ?: ""
        if (savedUrl.isNotEmpty()) {
            etServerUrl.setText(savedUrl)
            connectToServer(savedUrl, silent = true)
        }

        btnConnect.setOnClickListener {
            val raw = etServerUrl.text.toString().trim()
            if (raw.isEmpty()) {
                setStatus("Введите адрес сервера, например http://192.168.1.10:8080", "#F87171")
                return@setOnClickListener
            }
            val normalized = normalizeUrl(raw)
            etServerUrl.setText(normalized)
            connectToServer(normalized)
        }

        etServerUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                btnConnect.performClick()
                true
            } else {
                false
            }
        }

        btnScanQr.setOnClickListener {
            val options = ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("Наведите камеру на QR-код в Gor Media Center")
                setBeepEnabled(false)
                setOrientationLocked(true)
            }
            qrLauncher.launch(options)
        }

        btnFloatingServer.setOnClickListener {
            exitFullscreenIfNeeded()
            showConnectScreen()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.setBackgroundColor(Color.parseColor("#0F1117"))
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                return false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    runOnUiThread {
                        showConnectScreen()
                        setStatus(
                            "Потеряно соединение с сервером. Проверьте Wi-Fi и адрес.",
                            "#F87171"
                        )
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                fullscreenContainer.addView(view)
                fullscreenContainer.visibility = View.VISIBLE
                webView.visibility = View.GONE
                btnFloatingServer.visibility = View.GONE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            override fun onHideCustomView() {
                exitFullscreenIfNeeded()
            }
        }
    }

    private fun exitFullscreenIfNeeded(): Boolean {
        val view = customView ?: return false
        fullscreenContainer.removeView(view)
        fullscreenContainer.visibility = View.GONE
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        if (connectLayout.visibility != View.VISIBLE) {
            webView.visibility = View.VISIBLE
            btnFloatingServer.visibility = View.VISIBLE
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        return true
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (exitFullscreenIfNeeded()) {
                    return
                }
                if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                    webView.goBack()
                    return
                }
                if (webView.visibility == View.VISIBLE) {
                    showConnectScreen()
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    private fun connectToServer(baseUrl: String, silent: Boolean = false) {
        setLoading(true)
        if (!silent) {
            setStatus("Проверка сервера $baseUrl ...", "#9CA3AF")
        }

        thread {
            val reachable = checkServerHealth(baseUrl)
            runOnUiThread {
                setLoading(false)
                if (reachable) {
                    prefs.edit().putString("server_url", baseUrl).apply()
                    setStatus("Подключено: $baseUrl", "#10B981")
                    showWebScreen(baseUrl)
                } else {
                    showConnectScreen()
                    setStatus(
                        "Не удалось подключиться к $baseUrl. Убедитесь, что ПК и телефон в одной Wi-Fi сети.",
                        "#F87171"
                    )
                }
            }
        }
    }

    private fun checkServerHealth(baseUrl: String): Boolean {
        val endpoints = listOf("$baseUrl/api/health", baseUrl)
        for (target in endpoints) {
            try {
                val conn = (URL(target).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 2500
                    readTimeout = 2500
                }
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..399) return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun showWebScreen(url: String) {
        connectLayout.visibility = View.GONE
        webView.visibility = View.VISIBLE
        btnFloatingServer.visibility = View.VISIBLE
        webView.loadUrl(url)
    }

    private fun showConnectScreen() {
        webView.stopLoading()
        webView.visibility = View.GONE
        btnFloatingServer.visibility = View.GONE
        connectLayout.visibility = View.VISIBLE
    }

    private fun setLoading(loading: Boolean) {
        btnConnect.isEnabled = !loading
        btnScanQr.isEnabled = !loading
        btnConnect.text = if (loading) "Подключение..." else "Подключиться"
    }

    private fun setStatus(message: String, colorHex: String) {
        tvStatus.text = message
        tvStatus.setTextColor(Color.parseColor(colorHex))
    }

    private fun normalizeUrl(raw: String): String {
        var url = raw.trim().trimEnd('/')
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://$url"
        }
        return url
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
