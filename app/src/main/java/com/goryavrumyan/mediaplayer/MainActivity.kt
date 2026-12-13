package com.goryavrumyan.mediaplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.Collator
import java.util.Locale
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    // --- экраны
    private lateinit var connectScreen: View
    private lateinit var libraryScreen: View
    private lateinit var playerScreen: View
    private lateinit var gameScreen: View

    // --- подключение
    private lateinit var etServerUrl: EditText
    private lateinit var etDeviceNickname: EditText
    private lateinit var btnSelectAccountConnect: TextView
    private lateinit var tvConnectStatus: TextView
    private lateinit var btnConnect: TextView
    private lateinit var btnScanQr: TextView

    // --- библиотека
    private lateinit var accountPill: View
    private lateinit var tvAccountPill: TextView
    private lateinit var btnRefresh: ImageView
    private lateinit var statusPill: View
    private lateinit var statusDot: View
    private lateinit var tvStatus: TextView
    private lateinit var tvViewTitle: TextView
    private lateinit var tvViewSub: TextView
    private lateinit var etSearch: EditText
    private lateinit var groupsScroll: View
    private lateinit var groupsContainer: LinearLayout
    private lateinit var emptyState: View
    private lateinit var tvEmptyIcon: TextView
    private lateinit var tvEmptyTitle: TextView
    private lateinit var tvEmptyText: TextView
    private lateinit var rvMedia: RecyclerView

    private lateinit var tabs: Map<String, View>
    private lateinit var tabLabels: Map<String, TextView>
    private lateinit var tabCounts: Map<String, TextView>

    // --- плеер
    private lateinit var playerBar: View
    private lateinit var tvPlayerTitle: TextView
    private lateinit var btnBackFromPlayer: View
    private lateinit var btnFullscreen: View
    private lateinit var playerStageBox: LinearLayout
    private lateinit var audioCard: View
    private lateinit var ivAudioThumb: ImageView
    private lateinit var tvAudioCoverIcon: View
    private lateinit var tvAudioStageTitle: TextView
    private lateinit var playerView: PlayerView
    private lateinit var tvUnavailable: TextView
    private lateinit var playerInfo: View
    private lateinit var tvPlayerKind: TextView
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerDesc: TextView
    private lateinit var btnPrevTrack: TextView
    private lateinit var btnNextTrack: TextView

    // --- игра
    private lateinit var gameWebView: WebView
    private lateinit var tvGameTitle: TextView
    private lateinit var btnBackFromGame: View
    private lateinit var btnOpenGame: View

    private var player: ExoPlayer? = null
    private lateinit var adapter: MediaAdapter
    private val handler = Handler(Looper.getMainLooper())

    // --- состояние (аналог state из веб-клиента)
    private var baseUrl: String = ""
    private var allItems: List<MediaItem> = emptyList()
    private var loaded = false
    private var currentKind: String = KIND_VIDEO
    private var currentGroup: String? = null
    private var searchTerm: String = ""

    private var currentItem: MediaItem? = null
    private var queue: List<MediaItem> = emptyList()
    private var queueIndex: Int = -1
    private var pendingRestoreMs: Long = -1L
    private var isFullscreen = false
    private var currentGameUrl: String? = null
    private var currentGameId: String = ""

    // --- устройство и аккаунты
    private lateinit var deviceId: String
    private var deviceNickname: String = "Gor-Phone"
    private var currentAccountId: String = "default"
    private var currentAccountName: String = "Основной профиль"
    private var knownAccounts: List<AccountProfile> = emptyList()

    private val prefs by lazy { getSharedPreferences("gor_media_prefs", Context.MODE_PRIVATE) }

    private val viewTitles = mapOf(
        KIND_VIDEO to Pair("Кинотеатр", "Видео, музыка и игры — с телефона или телевизора"),
        KIND_AUDIO to Pair("Аудиоплеер", "Музыка из общей медиатеки"),
        KIND_GAME to Pair("Игровая зона", "HTML5-игры прямо в браузере")
    )

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim()
        if (!contents.isNullOrEmpty()) {
            val normalized = normalizeUrl(contents)
            etServerUrl.setText(normalized)
            connectAndLoadLibrary(normalized)
        } else {
            Toast.makeText(this, "Сканирование отменено", Toast.LENGTH_SHORT).show()
        }
    }

    private val progressTicker = object : Runnable {
        override fun run() {
            saveProgress()
            handler.postDelayed(this, 5000)
        }
    }

    private var searchRunnable: Runnable? = null

    inner class GorGameBridge {
        @JavascriptInterface
        fun getContextJson(): String = buildGameContextJson().toString()

        @JavascriptInterface
        fun getServerUrl(): String = baseUrl

        @JavascriptInterface
        fun getAccountId(): String = currentAccountId

        @JavascriptInterface
        fun getGameId(): String = currentGameId

        @JavascriptInterface
        fun getDeviceId(): String = deviceId

        @JavascriptInterface
        fun getDeviceNickname(): String = deviceNickname
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initIdentityAndProfile()
        bindViews()
        currentKind = prefs.getString("tab", KIND_VIDEO)
            ?.takeIf { it == KIND_VIDEO || it == KIND_AUDIO || it == KIND_GAME } ?: KIND_VIDEO

        etDeviceNickname.setText(deviceNickname)
        updateProfileUi()

        setupRecycler()
        setupPlayer()
        setupGameWebView()
        setupListeners()
        setupBackHandler()
        renderLibrary()

        val savedUrl = prefs.getString("server_url", "") ?: ""
        if (savedUrl.isNotEmpty()) {
            etServerUrl.setText(savedUrl)
            connectAndLoadLibrary(savedUrl, silent = true)
        }
    }

    private fun initIdentityAndProfile() {
        deviceId = prefs.getString("device_id", null)?.takeIf { it.isNotBlank() }
            ?: ("phone-" + UUID.randomUUID().toString()).also {
                prefs.edit().putString("device_id", it).apply()
            }
        val defaultNick = Build.MODEL?.trim()?.takeIf { it.isNotEmpty() } ?: "Gor-Phone"
        deviceNickname = prefs.getString("device_nickname", null)?.takeIf { it.isNotBlank() }
            ?: defaultNick.also {
                prefs.edit().putString("device_nickname", it).apply()
            }
        currentAccountId = prefs.getString("account_id", null)?.takeIf { it.isNotBlank() } ?: "default"
        currentAccountName = prefs.getString("account_name", null)?.takeIf { it.isNotBlank() }
            ?: "Основной профиль"
        knownAccounts = listOf(AccountProfile(currentAccountId, currentAccountName, ACCENT_COLOR, true))
    }

    private fun bindViews() {
        connectScreen = findViewById(R.id.connectScreen)
        libraryScreen = findViewById(R.id.libraryScreen)
        playerScreen = findViewById(R.id.playerScreen)
        gameScreen = findViewById(R.id.gameScreen)

        etServerUrl = findViewById(R.id.etServerUrl)
        etDeviceNickname = findViewById(R.id.etDeviceNickname)
        btnSelectAccountConnect = findViewById(R.id.btnSelectAccountConnect)
        tvConnectStatus = findViewById(R.id.tvConnectStatus)
        btnConnect = findViewById(R.id.btnConnect)
        btnScanQr = findViewById(R.id.btnScanQr)

        accountPill = findViewById(R.id.accountPill)
        tvAccountPill = findViewById(R.id.tvAccountPill)
        btnRefresh = findViewById(R.id.btnRefresh)
        statusPill = findViewById(R.id.statusPill)
        statusDot = findViewById(R.id.statusDot)
        tvStatus = findViewById(R.id.tvStatus)
        tvViewTitle = findViewById(R.id.tvViewTitle)
        tvViewSub = findViewById(R.id.tvViewSub)
        etSearch = findViewById(R.id.etSearch)
        groupsScroll = findViewById(R.id.groupsScroll)
        groupsContainer = findViewById(R.id.groupsContainer)
        emptyState = findViewById(R.id.emptyState)
        tvEmptyIcon = findViewById(R.id.tvEmptyIcon)
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle)
        tvEmptyText = findViewById(R.id.tvEmptyText)
        rvMedia = findViewById(R.id.rvMedia)

        tabs = mapOf(
            KIND_VIDEO to findViewById<View>(R.id.tabVideo),
            KIND_AUDIO to findViewById<View>(R.id.tabAudio),
            KIND_GAME to findViewById<View>(R.id.tabGames)
        )
        tabLabels = mapOf(
            KIND_VIDEO to findViewById<TextView>(R.id.tabVideoLabel),
            KIND_AUDIO to findViewById<TextView>(R.id.tabAudioLabel),
            KIND_GAME to findViewById<TextView>(R.id.tabGamesLabel)
        )
        tabCounts = mapOf(
            KIND_VIDEO to findViewById<TextView>(R.id.tabVideoCount),
            KIND_AUDIO to findViewById<TextView>(R.id.tabAudioCount),
            KIND_GAME to findViewById<TextView>(R.id.tabGamesCount)
        )

        playerBar = findViewById(R.id.playerBar)
        tvPlayerTitle = findViewById(R.id.tvPlayerTitle)
        btnBackFromPlayer = findViewById(R.id.btnBackFromPlayer)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        playerStageBox = findViewById(R.id.playerStageBox)
        audioCard = findViewById(R.id.audioCard)
        ivAudioThumb = findViewById(R.id.ivAudioThumb)
        tvAudioCoverIcon = findViewById(R.id.tvAudioCoverIcon)
        tvAudioStageTitle = findViewById(R.id.tvAudioStageTitle)
        playerView = findViewById(R.id.playerView)
        tvUnavailable = findViewById(R.id.tvUnavailable)
        playerInfo = findViewById(R.id.playerInfo)
        tvPlayerKind = findViewById(R.id.tvPlayerKind)
        tvPlayerName = findViewById(R.id.tvPlayerName)
        tvPlayerDesc = findViewById(R.id.tvPlayerDesc)
        btnPrevTrack = findViewById(R.id.btnPrevTrack)
        btnNextTrack = findViewById(R.id.btnNextTrack)

        gameWebView = findViewById(R.id.gameWebView)
        tvGameTitle = findViewById(R.id.tvGameTitle)
        btnBackFromGame = findViewById(R.id.btnBackFromGame)
        btnOpenGame = findViewById(R.id.btnOpenGame)
    }

    private fun setupRecycler() {
        adapter = MediaAdapter { item -> openItem(item) }
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        val span = (widthDp / 170f).toInt().coerceAtLeast(2)
        rvMedia.layoutManager = GridLayoutManager(this, span)
        rvMedia.adapter = adapter
    }

    private fun setupPlayer() {
        player = ExoPlayer.Builder(this).build().also { exo ->
            playerView.player = exo
            playerView.useController = true
            playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            exo.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    val isAudio = currentItem?.kind == KIND_AUDIO
                    showUnavailable(
                        if (isAudio) "Не удалось воспроизвести этот трек. Попробуйте MP3, OGG или WAV."
                        else "Не удалось воспроизвести этот файл. Лучше всего подходят MP4 (H.264/AAC) и MP3."
                    )
                }

                override fun onPlaybackStateChanged(state: Int) {
                    val p = player ?: return
                    if (state == Player.STATE_READY && pendingRestoreMs >= 0) {
                        val saved = pendingRestoreMs
                        pendingRestoreMs = -1L
                        val dur = p.duration
                        if (saved > 5000 && dur > 0 && saved < dur - 3000) p.seekTo(saved)
                    }
                    if (state == Player.STATE_ENDED) {
                        val endedItem = currentItem
                        if (endedItem != null) {
                            prefs.edit().remove("progress.$currentAccountId.${endedItem.id}").apply()
                            val dur = p.duration.coerceAtLeast(0L)
                            if (dur > 0L) {
                                sendProgressToServer(endedItem, dur, dur)
                            }
                        }
                        playRelative(1)
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    handler.removeCallbacks(progressTicker)
                    if (isPlaying) {
                        handler.postDelayed(progressTicker, 5000)
                    } else {
                        saveProgress()
                    }
                }
            })
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupGameWebView() {
        gameWebView.setBackgroundColor(Color.parseColor("#05060A"))
        gameWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        gameWebView.addJavascriptInterface(GorGameBridge(), "GorBridge")
        gameWebView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                injectGameContextJs(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectGameContextJs(view)
            }
        }
    }

    private fun buildGameContextJson(): JSONObject = JSONObject().apply {
        put("server", baseUrl)
        put("account_id", currentAccountId)
        put("account_name", currentAccountName)
        put("game_id", currentGameId)
        put("device_id", deviceId)
        put("device_type", "phone")
        put("nickname", deviceNickname)
    }

    private fun injectGameContextJs(view: WebView?) {
        if (view == null || currentGameId.isBlank()) return
        val json = buildGameContextJson().toString()
        val js = "(function(){var c=$json;window.GOR_CONTEXT=Object.assign(window.GOR_CONTEXT||{},c);})();"
        view.evaluateJavascript(js, null)
    }

    private fun setupListeners() {
        etDeviceNickname.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val nick = s?.toString()?.trim().orEmpty()
                if (nick.isNotEmpty()) {
                    deviceNickname = nick
                    prefs.edit().putString("device_nickname", nick).apply()
                }
            }
        })

        btnSelectAccountConnect.setOnClickListener {
            showProfileAndDeviceDialog()
        }

        accountPill.setOnClickListener {
            showProfileAndDeviceDialog()
        }

        btnConnect.setOnClickListener {
            val nick = etDeviceNickname.text.toString().trim()
            if (nick.isNotEmpty()) {
                deviceNickname = nick
                prefs.edit().putString("device_nickname", nick).apply()
            }
            val raw = etServerUrl.text.toString().trim()
            if (raw.isEmpty()) {
                setConnectStatus("Введите адрес сервера, например http://192.168.1.10:8080", R.color.red)
                return@setOnClickListener
            }
            val normalized = normalizeUrl(raw)
            etServerUrl.setText(normalized)
            connectAndLoadLibrary(normalized)
        }

        etServerUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                btnConnect.performClick()
                true
            } else false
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

        for ((kind, tab) in tabs) {
            tab.setOnClickListener {
                currentKind = kind
                currentGroup = null
                prefs.edit().putString("tab", kind).apply()
                renderLibrary()
            }
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchRunnable?.let { handler.removeCallbacks(it) }
                val r = Runnable {
                    searchTerm = etSearch.text.toString()
                    renderGrid()
                }
                searchRunnable = r
                handler.postDelayed(r, 160)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnRefresh.setOnClickListener {
            if (baseUrl.isNotEmpty()) {
                registerDeviceAndSyncAccounts(baseUrl)
                fetchLibrary(baseUrl)
            }
        }

        // Нажатие на индикатор «онлайн/офлайн» открывает настройки сервера
        statusPill.setOnClickListener {
            stopMediaAndGame()
            etDeviceNickname.setText(deviceNickname)
            updateProfileUi()
            showScreen(connectScreen)
        }

        btnBackFromPlayer.setOnClickListener { closePlayer() }
        btnFullscreen.setOnClickListener { setFullscreen(!isFullscreen) }
        btnPrevTrack.setOnClickListener { playRelative(-1) }
        btnNextTrack.setOnClickListener { playRelative(1) }

        btnBackFromGame.setOnClickListener { closeGame() }
        btnOpenGame.setOnClickListener {
            val url = currentGameUrl ?: return@setOnClickListener
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    isFullscreen -> setFullscreen(false)
                    gameScreen.visibility == View.VISIBLE -> closeGame()
                    playerScreen.visibility == View.VISIBLE -> closePlayer()
                    libraryScreen.visibility == View.VISIBLE -> showScreen(connectScreen)
                    connectScreen.visibility == View.VISIBLE && loaded -> showScreen(libraryScreen)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    // ------------------------------------------------------------ профили и устройства

    private fun updateProfileUi() {
        tvAccountPill.text = "👤 $currentAccountName"
        btnSelectAccountConnect.text = "👤 Профиль: $currentAccountName"
        if (etDeviceNickname.text.toString() != deviceNickname) {
            etDeviceNickname.setText(deviceNickname)
        }
    }

    private fun setActiveAccount(accountId: String, accountName: String) {
        currentAccountId = accountId
        currentAccountName = accountName
        prefs.edit()
            .putString("account_id", accountId)
            .putString("account_name", accountName)
            .apply()
        updateProfileUi()
        if (baseUrl.isNotEmpty()) {
            thread { registerDeviceOnServer(baseUrl) }
        }
    }

    private fun showProfileAndDeviceDialog() {
        val urlForSync = baseUrl.ifEmpty { normalizeUrl(etServerUrl.text.toString().trim()).takeIf { it.length > 7 } ?: "" }
        if (urlForSync.isNotEmpty()) {
            thread {
                fetchAccountsFromServer(urlForSync)
                runOnUiThread { buildAndShowProfileDialog(urlForSync) }
            }
        } else {
            buildAndShowProfileDialog("")
        }
    }

    private fun buildAndShowProfileDialog(serverUrl: String) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
            setBackgroundColor(getColor(R.color.panel))
        }

        val lblNick = TextView(this).apply {
            text = "НИКНЕЙМ УСТРОЙСТВА"
            setTextColor(getColor(R.color.muted2))
            textSize = 11f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        container.addView(lblNick)

        val etNickDialog = EditText(this).apply {
            setText(deviceNickname)
            hint = "Gor-Phone"
            setTextColor(getColor(R.color.text))
            setHintTextColor(getColor(R.color.muted2))
            textSize = 15f
            setSingleLine(true)
            setBackgroundResource(R.drawable.bg_connect_input)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val nickLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
        container.addView(etNickDialog, nickLp)

        val lblAcc = TextView(this).apply {
            text = "ПРОФИЛЬ ПОЛЬЗОВАТЕЛЯ"
            setTextColor(getColor(R.color.muted2))
            textSize = 11f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val accLblLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(16) }
        container.addView(lblAcc, accLblLp)

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scroll = ScrollView(this).apply {
            addView(listContainer)
        }
        val scrollLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
        container.addView(scroll, scrollLp)

        var dialogRef: AlertDialog? = null

        val accountsToShow = if (knownAccounts.isNotEmpty()) knownAccounts else listOf(
            AccountProfile(currentAccountId, currentAccountName, ACCENT_COLOR, true)
        )

        for (acc in accountsToShow) {
            val active = acc.accountId == currentAccountId
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(getColor(if (active) R.color.panel3 else R.color.panel2))
                    setStroke(dp(1), getColor(if (active) R.color.accent else R.color.border))
                }
                isClickable = true
                isFocusable = true
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(acc.avatarColor)
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(12), dp(12)))

            val tvName = TextView(this).apply {
                text = acc.name
                setTextColor(getColor(R.color.text))
                textSize = 14f
                setTypeface(null, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            }
            val nameLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            }
            row.addView(tvName, nameLp)

            if (active) {
                val tvCheck = TextView(this).apply {
                    text = "✓"
                    setTextColor(getColor(R.color.green))
                    textSize = 15f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                row.addView(tvCheck)
            }

            row.setOnClickListener {
                val newNick = etNickDialog.text.toString().trim()
                if (newNick.isNotEmpty()) {
                    deviceNickname = newNick
                    prefs.edit().putString("device_nickname", newNick).apply()
                }
                setActiveAccount(acc.accountId, acc.name)
                Toast.makeText(this, "Активный профиль: ${acc.name}", Toast.LENGTH_SHORT).show()
                dialogRef?.dismiss()
            }

            val rowLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            listContainer.addView(row, rowLp)
        }

        val btnCreate = TextView(this).apply {
            text = "+ Создать новый профиль"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = android.view.Gravity.CENTER
            setBackgroundResource(R.drawable.bg_button_primary)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            isFocusable = true
        }
        val createLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
        container.addView(btnCreate, createLp)

        btnCreate.setOnClickListener {
            val newNick = etNickDialog.text.toString().trim()
            if (newNick.isNotEmpty()) {
                deviceNickname = newNick
                prefs.edit().putString("device_nickname", newNick).apply()
                updateProfileUi()
            }
            dialogRef?.dismiss()
            showCreateAccountDialog(serverUrl)
        }

        dialogRef = AlertDialog.Builder(this)
            .setTitle("Устройство и профиль")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val newNick = etNickDialog.text.toString().trim()
                if (newNick.isNotEmpty()) {
                    deviceNickname = newNick
                    prefs.edit().putString("device_nickname", newNick).apply()
                    updateProfileUi()
                    if (baseUrl.isNotEmpty()) {
                        thread { registerDeviceOnServer(baseUrl) }
                    }
                }
            }
            .setNegativeButton("Закрыть", null)
            .create()
        dialogRef.show()
    }

    private fun showCreateAccountDialog(serverUrl: String) {
        val input = EditText(this).apply {
            hint = "Имя профиля (например, Гость)"
            setSingleLine(true)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle("Новый профиль")
            .setView(input)
            .setPositiveButton("Создать") { _, _ ->
                val profileName = input.text.toString().trim()
                if (profileName.isEmpty()) {
                    Toast.makeText(this, "Введите имя профиля", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val targetUrl = baseUrl.ifEmpty { serverUrl }
                if (targetUrl.isNotEmpty()) {
                    thread {
                        val created = createAccountOnServer(targetUrl, profileName)
                        runOnUiThread {
                            if (created != null) {
                                knownAccounts = knownAccounts + created
                                setActiveAccount(created.accountId, created.name)
                                Toast.makeText(this, "Создан профиль «${created.name}»", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, "Не удалось создать профиль на сервере", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } else {
                    val localId = "acc_" + UUID.randomUUID().toString().take(8)
                    val localAcc = AccountProfile(localId, profileName, ACCENT_COLOR, false)
                    knownAccounts = knownAccounts + localAcc
                    setActiveAccount(localId, profileName)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // ------------------------------------------------------------ сеть

    private fun connectAndLoadLibrary(url: String, silent: Boolean = false) {
        btnConnect.isEnabled = false
        btnScanQr.isEnabled = false
        if (!silent) setConnectStatus("Подключение к $url …", R.color.muted)
        setStatus(false, "подключение…")

        thread {
            val ok = pingServer(url)
            if (ok) {
                fetchAccountsFromServer(url)
                registerDeviceOnServer(url)
            }
            runOnUiThread {
                btnConnect.isEnabled = true
                btnScanQr.isEnabled = true
                if (ok) {
                    baseUrl = url
                    prefs.edit().putString("server_url", url).apply()
                    updateProfileUi()
                    setConnectStatus("Подключено: $url", R.color.green)
                    showScreen(libraryScreen)
                    fetchLibrary(url)
                } else {
                    setStatus(false, "офлайн")
                    showScreen(connectScreen)
                    setConnectStatus(
                        "Сервер недоступен по адресу $url. Проверьте Wi-Fi и работу Gor Media Center.",
                        R.color.red
                    )
                }
            }
        }
    }

    private fun pingServer(url: String): Boolean {
        for (endpoint in listOf("$url/api/health", "$url/api/library", url)) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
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

    private fun registerDeviceAndSyncAccounts(url: String) {
        thread {
            fetchAccountsFromServer(url)
            registerDeviceOnServer(url)
        }
    }

    private fun registerDeviceOnServer(url: String) {
        if (url.isBlank()) return
        val body = JSONObject().apply {
            put("device_id", deviceId)
            put("device_type", "phone")
            put("nickname", deviceNickname)
            put("account_id", currentAccountId)
        }
        httpPostJson("$url/api/devices/register", body)
    }

    private fun fetchAccountsFromServer(url: String) {
        if (url.isBlank()) return
        val raw = httpGet("$url/api/accounts") ?: return
        try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("accounts") ?: return
            val parsed = ArrayList<AccountProfile>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.str("account_id")
                if (id.isEmpty()) continue
                val name = obj.str("name").ifEmpty { id }
                val color = safeColor(obj.str("avatar_color"))
                val isDef = obj.optBoolean("is_default", false)
                parsed.add(AccountProfile(id, name, color, isDef))
            }
            if (parsed.isNotEmpty()) {
                val matched = parsed.firstOrNull { it.accountId == currentAccountId }
                runOnUiThread {
                    knownAccounts = parsed
                    if (matched != null && matched.name != currentAccountName) {
                        currentAccountName = matched.name
                        prefs.edit().putString("account_name", matched.name).apply()
                        updateProfileUi()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun createAccountOnServer(url: String, name: String): AccountProfile? {
        val body = JSONObject().apply {
            put("name", name)
        }
        val raw = httpPostJson("$url/api/accounts", body) ?: return null
        return try {
            val root = JSONObject(raw)
            val acc = root.optJSONObject("account") ?: return null
            val id = acc.str("account_id").ifEmpty { return null }
            AccountProfile(
                accountId = id,
                name = acc.str("name").ifEmpty { name },
                avatarColor = safeColor(acc.str("avatar_color")),
                isDefault = acc.optBoolean("is_default", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(endpoint: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 4000
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpPostJson(endpoint: String, payload: JSONObject): String? {
        var conn: HttpURLConnection? = null
        return try {
            val bytes = payload.toString().toByteArray(Charsets.UTF_8)
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3000
                readTimeout = 4000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { it.write(bytes) }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchLibrary(url: String) {
        btnRefresh.isEnabled = false
        setStatus(false, "подключение…")
        thread {
            try {
                val conn = (URL("$url/api/library").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 6000
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val parsed = parseLibraryJson(url, text)
                runOnUiThread {
                    allItems = parsed
                    loaded = true
                    btnRefresh.isEnabled = true
                    setStatus(true, "онлайн")
                    renderLibrary()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    btnRefresh.isEnabled = true
                    setStatus(false, "офлайн")
                    loaded = false
                    adapter.submitList(emptyList())
                    showEmpty(
                        "⚠", "Сервер недоступен",
                        "Не удалось загрузить библиотеку. Проверьте, что приложение запущено, и нажмите «Обновить»."
                    )
                }
            }
        }
    }

    /** org.json на Android превращает JSON null в строку "null" — обходим это. */
    private fun JSONObject.str(key: String): String =
        if (isNull(key)) "" else optString(key, "")

    private fun parseLibraryJson(base: String, rawJson: String): List<MediaItem> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: root.optJSONArray("media") ?: return emptyList()
        val result = ArrayList<MediaItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.str("id").ifEmpty { "item_$i" }
            val kind = obj.str("kind").lowercase().ifEmpty { KIND_VIDEO }
            val rawDuration = obj.optDouble("duration", 0.0)
            val duration = if (rawDuration.isNaN() || rawDuration < 0) 0L else Math.round(rawDuration)

            result.add(
                MediaItem(
                    id = id,
                    kind = kind,
                    title = obj.str("title").ifEmpty { "Без названия" },
                    desc = obj.str("desc"),
                    group = obj.str("group"),
                    groupColor = safeColor(obj.str("group_color")),
                    durationSec = duration,
                    thumbUrl = resolveUrl(base, obj.str("thumb")),
                    streamUrl = resolveUrl(base, obj.str("stream")),
                    gameUrl = resolveUrl(base, obj.str("game"))
                )
            )
        }
        return result
    }

    private fun resolveUrl(base: String, pathOrUrl: String): String? {
        if (pathOrUrl.isBlank()) return null
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) return pathOrUrl
        return if (pathOrUrl.startsWith("/")) "$base$pathOrUrl" else "$base/$pathOrUrl"
    }

    // ------------------------------------------------------------ библиотека

    private fun renderLibrary() {
        val (title, sub) = viewTitles[currentKind] ?: viewTitles.getValue(KIND_VIDEO)
        tvViewTitle.text = title
        tvViewSub.text = sub
        renderTabs()
        renderGroups()
        renderGrid()
    }

    private fun renderTabs() {
        val counts = mutableMapOf(KIND_VIDEO to 0, KIND_AUDIO to 0, KIND_GAME to 0)
        for (item in allItems) counts[item.kind]?.let { counts[item.kind] = it + 1 }

        for ((kind, tab) in tabs) {
            val active = kind == currentKind
            val label = tabLabels.getValue(kind)
            val count = tabCounts.getValue(kind)
            count.text = (counts[kind] ?: 0).toString()
            tab.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab_idle)
            label.setTextColor(if (active) Color.WHITE else getColor(R.color.muted))
            count.setBackgroundResource(if (active) R.drawable.bg_count_active else R.drawable.bg_count_idle)
            count.setTextColor(if (active) Color.WHITE else getColor(R.color.muted2))
        }
    }

    private fun renderGroups() {
        groupsContainer.removeAllViews()

        val groups = LinkedHashMap<String, Int>()
        for (item in allItems) {
            if (item.kind == currentKind && item.group.isNotBlank() && !groups.containsKey(item.group)) {
                groups[item.group] = item.groupColor
            }
        }
        if (currentGroup != null && !groups.containsKey(currentGroup)) currentGroup = null
        if (groups.isEmpty()) {
            groupsScroll.visibility = View.GONE
            return
        }
        groupsScroll.visibility = View.VISIBLE

        addGroupChip("Все", null, currentGroup == null) {
            currentGroup = null
            renderLibrary()
        }

        val collator = Collator.getInstance(Locale("ru"))
        for ((name, color) in groups.entries.sortedWith { a, b -> collator.compare(a.key, b.key) }) {
            addGroupChip(name, color, currentGroup == name) {
                currentGroup = if (currentGroup == name) null else name
                renderLibrary()
            }
        }
    }

    private fun addGroupChip(text: String, dotColor: Int?, active: Boolean, onClick: () -> Unit) {
        val chip = LayoutInflater.from(this).inflate(R.layout.item_group_chip, groupsContainer, false)
        val dot = chip.findViewById<View>(R.id.chipDot)
        val label = chip.findViewById<TextView>(R.id.chipText)
        label.text = text
        if (dotColor == null) {
            dot.visibility = View.GONE
        } else {
            dot.backgroundTintList = ColorStateList.valueOf(dotColor)
        }
        chip.setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip_idle)
        label.setTextColor(if (active) getColor(R.color.text) else getColor(R.color.muted))
        chip.setOnClickListener { onClick() }
        groupsContainer.addView(chip)
    }

    private fun filteredItems(): List<MediaItem> {
        val term = searchTerm.trim().lowercase()
        return allItems.filter { item ->
            if (item.kind != currentKind) return@filter false
            if (currentGroup != null && item.group != currentGroup) return@filter false
            term.isEmpty() ||
                item.title.lowercase().contains(term) ||
                item.desc.lowercase().contains(term)
        }
    }

    private fun renderGrid() {
        if (!loaded) {
            adapter.submitList(emptyList())
            showEmpty("⏳", "Загрузка библиотеки", "Получаем список материалов с сервера…")
            return
        }
        val items = filteredItems()
        if (items.isEmpty()) {
            adapter.submitList(emptyList())
            val term = searchTerm.trim()
            val group = currentGroup
            when {
                term.isNotEmpty() -> showEmpty("🔍", "Ничего не найдено", "По запросу «$term» нет материалов в этом разделе.")
                group != null -> showEmpty("📁", "В группе пусто", "В группе «$group» нет материалов этого типа.")
                else -> {
                    val names = mapOf(KIND_VIDEO to "видео", KIND_AUDIO to "музыки", KIND_GAME to "игр")
                    showEmpty(kindIcon(currentKind), "Пока ничего нет", "В этом разделе пока нет ${names[currentKind] ?: "материалов"}.")
                }
            }
            return
        }
        emptyState.visibility = View.GONE
        adapter.submitList(items)
    }

    private fun showEmpty(icon: String, title: String, text: String) {
        tvEmptyIcon.text = icon
        tvEmptyTitle.text = title
        tvEmptyText.text = text
        emptyState.visibility = View.VISIBLE
    }

    private fun setStatus(ok: Boolean, text: String) {
        tvStatus.text = text
        val color = getColor(if (ok) R.color.green else R.color.red)
        tvStatus.setTextColor(if (ok) color else getColor(R.color.muted))
        statusDot.backgroundTintList = ColorStateList.valueOf(color)
    }

    // ------------------------------------------------------------ плеер

    private fun openItem(item: MediaItem) {
        if (item.kind == KIND_GAME) {
            val url = item.gameUrl
            if (url.isNullOrBlank()) {
                Toast.makeText(this, "Игра недоступна: файл не найден.", Toast.LENGTH_SHORT).show()
                return
            }
            openGame(item, url)
            return
        }
        if (item.streamUrl.isNullOrBlank()) {
            Toast.makeText(
                this,
                "Файл недоступен. Проверьте, что он существует на компьютере.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val q = allItems.filter { it.kind == item.kind && !it.streamUrl.isNullOrBlank() }
        playItem(item, q)
    }

    private fun playItem(item: MediaItem, newQueue: List<MediaItem>) {
        val stream = item.streamUrl ?: return
        saveProgress()
        stopGame()

        currentItem = item
        queue = newQueue
        queueIndex = newQueue.indexOfFirst { it.id == item.id }

        showScreen(playerScreen)
        tvPlayerTitle.text = item.title
        tvPlayerName.text = item.title
        tvPlayerDesc.text = item.desc.ifBlank { "Нет описания" }
        tvPlayerKind.text = "${kindIcon(item.kind)} ${kindLabel(item.kind)}"
        val canSkip = queue.size > 1
        btnPrevTrack.isEnabled = canSkip
        btnNextTrack.isEnabled = canSkip
        btnPrevTrack.alpha = if (canSkip) 1f else 0.35f
        btnNextTrack.alpha = if (canSkip) 1f else 0.35f

        val isAudio = item.kind == KIND_AUDIO
        btnFullscreen.visibility = if (isAudio) View.GONE else View.VISIBLE
        configureStage(isAudio)

        if (isAudio) {
            tvAudioStageTitle.text = item.title
            tvAudioCoverIcon.visibility = View.VISIBLE
            ImageLoader.load(item.thumbUrl, ivAudioThumb, 640) { ok ->
                tvAudioCoverIcon.visibility = if (ok) View.GONE else View.VISIBLE
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        tvUnavailable.visibility = View.GONE
        playerView.visibility = View.VISIBLE

        pendingRestoreMs = prefs.getLong("progress.$currentAccountId.${item.id}", -1L)
        player?.apply {
            setMediaItem(ExoMediaItem.fromUri(stream))
            prepare()
            playWhenReady = true
        }

        fetchProgressFromServer(item)
    }

    private fun fetchProgressFromServer(item: MediaItem) {
        if (baseUrl.isBlank()) return
        val accountSnapshot = currentAccountId
        val endpoint = "$baseUrl/api/progress/${Uri.encode(accountSnapshot)}/${Uri.encode(item.id)}"
        thread {
            val raw = httpGet(endpoint) ?: return@thread
            try {
                val obj = JSONObject(raw)
                val finished = obj.optBoolean("finished", false)
                val posSec = obj.optDouble("position_sec", 0.0)
                val serverMs = if (!finished && !posSec.isNaN() && posSec > 0.0) {
                    (posSec * 1000.0).toLong()
                } else 0L

                runOnUiThread {
                    if (currentItem?.id != item.id || currentAccountId != accountSnapshot) return@runOnUiThread
                    val p = player ?: return@runOnUiThread
                    if (p.playbackState == Player.STATE_READY) {
                        val dur = p.duration
                        if (serverMs > 5000L && (dur <= 0L || serverMs < dur - 3000L) && p.currentPosition < 4000L) {
                            p.seekTo(serverMs)
                        }
                        pendingRestoreMs = -1L
                    } else if (serverMs > 0L) {
                        pendingRestoreMs = serverMs
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun configureStage(isAudio: Boolean) {
        audioCard.visibility = if (isAudio) View.VISIBLE else View.GONE
        val lp = playerView.layoutParams as LinearLayout.LayoutParams
        if (isAudio) {
            lp.height = dp(120)
            lp.weight = 0f
            lp.topMargin = dp(12)
        } else {
            lp.height = 0
            lp.weight = 1f
            lp.topMargin = 0
        }
        playerView.layoutParams = lp
        playerView.controllerShowTimeoutMs = if (isAudio) 0 else 5000
        if (isAudio) playerView.showController()
    }

    private fun showUnavailable(message: String) {
        player?.stop()
        playerView.visibility = View.GONE
        tvUnavailable.text = message
        tvUnavailable.visibility = View.VISIBLE
    }

    private fun playRelative(delta: Int) {
        if (queue.size <= 1) return
        val next = queue[(queueIndex + delta + queue.size) % queue.size]
        if (next.id == currentItem?.id) return
        playItem(next, queue)
    }

    private fun setFullscreen(on: Boolean) {
        if (on && currentItem?.kind != KIND_VIDEO) return
        isFullscreen = on
        playerBar.visibility = if (on) View.GONE else View.VISIBLE
        playerInfo.visibility = if (on) View.GONE else View.VISIBLE

        val lp = playerStageBox.layoutParams as LinearLayout.LayoutParams
        val m = if (on) 0 else dp(10)
        lp.setMargins(m, m, m, m)
        lp.weight = if (on) 1f else 3f
        playerStageBox.layoutParams = lp
        if (on) playerStageBox.setBackgroundColor(Color.BLACK)
        else playerStageBox.setBackgroundResource(R.drawable.bg_stage)

        requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun closePlayer() {
        stopPlayer()
        showScreen(libraryScreen)
    }

    private fun stopPlayer() {
        saveProgress()
        handler.removeCallbacks(progressTicker)
        player?.stop()
        if (isFullscreen) setFullscreen(false)
        currentItem = null
        queue = emptyList()
        queueIndex = -1
        pendingRestoreMs = -1L
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun saveProgress() {
        val item = currentItem ?: return
        val p = player ?: return
        val pos = p.currentPosition
        val dur = p.duration.coerceAtLeast(0L)
        if (pos > 0 && pendingRestoreMs < 0) {
            prefs.edit().putLong("progress.$currentAccountId.${item.id}", pos).apply()
            sendProgressToServer(item, pos, dur)
        }
    }

    private fun sendProgressToServer(item: MediaItem, positionMs: Long, durationMs: Long) {
        if (baseUrl.isBlank()) return
        val accountSnapshot = currentAccountId
        val payload = JSONObject().apply {
            put("account_id", accountSnapshot)
            put("media_id", item.id)
            put("position_sec", positionMs / 1000.0)
            put("duration_sec", durationMs / 1000.0)
        }
        thread {
            httpPostJson("$baseUrl/api/progress", payload)
        }
    }

    // ------------------------------------------------------------ игры

    private fun openGame(item: MediaItem, rawUrl: String) {
        stopPlayer()
        currentGameId = item.id
        val launchUrl = Uri.parse(rawUrl).buildUpon()
            .appendQueryParameter("server", baseUrl)
            .appendQueryParameter("account_id", currentAccountId)
            .appendQueryParameter("game_id", item.id)
            .appendQueryParameter("device_id", deviceId)
            .build()
            .toString()

        currentGameUrl = launchUrl
        showScreen(gameScreen)
        tvGameTitle.text = item.title
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        gameWebView.loadUrl(launchUrl)
    }

    private fun closeGame() {
        stopGame()
        showScreen(libraryScreen)
    }

    private fun stopGame() {
        gameWebView.loadUrl("about:blank")
        currentGameUrl = null
        currentGameId = ""
        if (!isFullscreen) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stopMediaAndGame() {
        stopPlayer()
        stopGame()
    }

    // ------------------------------------------------------------ утилиты

    private fun showScreen(target: View) {
        connectScreen.visibility = if (target === connectScreen) View.VISIBLE else View.GONE
        libraryScreen.visibility = if (target === libraryScreen) View.VISIBLE else View.GONE
        playerScreen.visibility = if (target === playerScreen) View.VISIBLE else View.GONE
        gameScreen.visibility = if (target === gameScreen) View.VISIBLE else View.GONE
    }

    private fun setConnectStatus(msg: String, colorRes: Int) {
        tvConnectStatus.text = msg
        tvConnectStatus.setTextColor(getColor(colorRes))
    }

    private fun normalizeUrl(raw: String): String {
        var url = raw.trim().trimEnd('/')
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://$url"
        return url
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onPause() {
        saveProgress()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        gameWebView.destroy()
        super.onDestroy()
    }
}
