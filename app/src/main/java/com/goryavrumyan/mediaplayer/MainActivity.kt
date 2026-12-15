package com.goryavrumyan.mediaplayer

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.provider.OpenableColumns
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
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
    private lateinit var browserScreen: View
    private lateinit var remoteScreen: View
    private lateinit var accountsScreen: View

    // --- подключение
    private lateinit var serversListContainer: LinearLayout
    private lateinit var tvServersEmpty: TextView
    private lateinit var btnScanServers: TextView
    private lateinit var btnManualConnect: TextView
    private lateinit var manualConnectPanel: View
    private lateinit var btnCloseManualConnect: View
    private lateinit var btnModeIp: TextView
    private lateinit var ipInputGroup: View
    private lateinit var etServerUrl: EditText
    private lateinit var tvConnectStatus: TextView
    private lateinit var btnConnect: TextView
    private lateinit var btnScanQr: TextView

    // --- библиотека
    private lateinit var accountPill: View
    private lateinit var tvAccountPill: TextView
    private lateinit var libraryTopBar: View
    private lateinit var libraryHeaderContainer: View
    private lateinit var libraryHeaderBrand: View
    private lateinit var libraryHeaderSpacer: View
    private lateinit var btnBurgerMenu: TextView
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
    private lateinit var tabBrowser: View
    private lateinit var browserWebView: WebView
    private lateinit var btnBrowserClose: View
    private lateinit var btnBrowserBack: View
    private lateinit var btnBrowserForward: View
    private lateinit var btnBrowserReload: View
    private lateinit var btnBrowserHome: View
    private lateinit var etBrowserUrl: EditText
    private lateinit var btnBrowserGo: View
    private lateinit var btnRemote: View
    private lateinit var tvCursorView: View
    private lateinit var tvRemoteStatus: TextView
    private lateinit var btnTargetTv: TextView
    private lateinit var btnTargetPc: TextView
    private lateinit var btnModePad: TextView
    private lateinit var btnModeDpad: TextView
    private lateinit var btnModeJoy: TextView
    private lateinit var remotePadPanel: View
    private lateinit var remoteDpadPanel: View
    private lateinit var remoteJoyPanel: View
    private var remoteTargetRoom = "gor_remote_tv"
    private var wsPortCached = 8081
    private var remoteWsClient: SimpleWsClient? = null
    private var tvReceiverWs: SimpleWsClient? = null
    private var tvCursorX = -1f
    private var tvCursorY = -1f
    private var tvCursorTargetX = -1f
    private var tvCursorTargetY = -1f
    private var tvCursorAnimating = false
    private val tvCursorHideRunnable = Runnable {
        tvCursorAnimating = false
        tvCursorView.visibility = View.GONE
    }
    private val tvCursorFrameRunnable = object : Runnable {
        override fun run() {
            if (!tvCursorAnimating || tvCursorView.visibility != View.VISIBLE) {
                tvCursorAnimating = false
                return
            }
            val dx = tvCursorTargetX - tvCursorX
            val dy = tvCursorTargetY - tvCursorY
            if (kotlin.math.abs(dx) < 0.5f && kotlin.math.abs(dy) < 0.5f) {
                tvCursorX = tvCursorTargetX
                tvCursorY = tvCursorTargetY
                tvCursorView.x = tvCursorX
                tvCursorView.y = tvCursorY
                tvCursorAnimating = false
                return
            }
            tvCursorX += dx * 0.78f
            tvCursorY += dy * 0.78f
            tvCursorView.x = tvCursorX
            tvCursorView.y = tvCursorY
            tvCursorView.postOnAnimation(this)
        }
    }
    private var browserFileCallback: android.webkit.ValueCallback<Array<Uri>>? = null
    private val browserFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val cb = browserFileCallback
        browserFileCallback = null
        if (cb == null) return@registerForActivityResult
        val data = result.data
        val uris = if (result.resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) {
                Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
            } else {
                data.data?.let { arrayOf(it) }
            }
        } else null
        cb.onReceiveValue(uris)
    }
    private lateinit var tvGameTitle: TextView
    private lateinit var btnBackFromGame: View
    private lateinit var btnOpenGame: View

    // --- аккаунты и устройство
    private lateinit var btnBackFromAccounts: View
    private lateinit var btnAddAccountTop: View
    private lateinit var btnAddAccountFab: View
    private lateinit var tvAccountsAuthBanner: View
    private lateinit var btnLogoutAccount: View
    private lateinit var etAccountsDeviceNickname: EditText
    private lateinit var btnSaveDeviceNickname: View
    private lateinit var accountsListContainer: LinearLayout
    private lateinit var btnLoginByCreds: View

    private var player: ExoPlayer? = null
    private lateinit var adapter: MediaAdapter
    private val handler = Handler(Looper.getMainLooper())

    // --- состояние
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
    private var currentGameTitle: String = ""
    private var activeInviteDialog: AlertDialog? = null
    private var shownInviteId: String? = null
    private var heartbeatInFlight: Boolean = false
    private var activeTransferDialog: AlertDialog? = null
    private var shownTransferId: String? = null
    private var pendingPickedFileUri: Uri? = null
    private var pendingPickedFileName: String = ""
    private var pendingPickedFileSize: Long = -1L
    private var onFilePickedCallback: ((Uri, String, Long) -> Unit)? = null

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        var name = "file.bin"
        var size = -1L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        pendingPickedFileUri = uri
        pendingPickedFileName = name
        pendingPickedFileSize = size
        onFilePickedCallback?.invoke(uri, name, size)
    }

    // --- устройство и аккаунты
    private lateinit var deviceId: String
    private var deviceNickname: String = "Gor-Phone"
    private var currentAccountId: String = "default"
    private var currentAccountName: String = "Основной профиль"
    private var currentAccountAvatar: String = "🎬"
    private var currentAccountColor: Int = ACCENT_COLOR
    private var knownAccounts: List<AccountProfile> = emptyList()

    private var returnFromAccountsToLibrary: Boolean = false
    private var isAccountReady: Boolean = false

    private val prefs by lazy { getSharedPreferences("gor_media_prefs", Context.MODE_PRIVATE) }
    private val isTvDevice: Boolean by lazy {
        val uiMode = (getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
        uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            !packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    private val deviceTypeValue: String
        get() = if (isTvDevice) "tv" else "phone"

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

    private val heartbeatTicker = object : Runnable {
        override fun run() {
            sendPresenceHeartbeat()
            handler.postDelayed(this, 3000)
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

        updateProfileUi()
        applyTvCompactLayout()

        setupRecycler()
        setupPlayer()
        setupGameWebView()
        setupBrowserWebView()
        setupRemoteControls()
        setupListeners()
        setupBackHandler()
        renderLibrary()

        val savedUrl = prefs.getString("server_url", "") ?: ""
        if (savedUrl.isNotEmpty()) {
            etServerUrl.setText(savedUrl)
            connectAndLoadLibrary(savedUrl, silent = true)
        }
        discoverLanServers()
    }

    private fun initIdentityAndProfile() {
        deviceId = prefs.getString("device_id", null)?.takeIf { it.isNotBlank() }
            ?: ((if (isTvDevice) "tv-" else "phone-") + UUID.randomUUID().toString()).also {
                prefs.edit().putString("device_id", it).apply()
            }
        val defaultNick = if (isTvDevice) (Build.MODEL?.trim()?.takeIf { it.isNotEmpty() } ?: "Android-TV") else (Build.MODEL?.trim()?.takeIf { it.isNotEmpty() } ?: "Gor-Phone")
        deviceNickname = prefs.getString("device_nickname", null)?.takeIf { it.isNotBlank() }
            ?: defaultNick.also {
                prefs.edit().putString("device_nickname", it).apply()
            }
        isAccountReady = prefs.getBoolean("account_authenticated", false)
        currentAccountId = prefs.getString("account_id", null)?.takeIf { it.isNotBlank() } ?: "default"
        currentAccountName = prefs.getString("account_name", null)?.takeIf { it.isNotBlank() }
            ?: "Основной профиль"
        currentAccountAvatar = prefs.getString("account_avatar", null)?.takeIf { it.isNotBlank() } ?: "🎬"
        currentAccountColor = prefs.getInt("account_color", ACCENT_COLOR)
        knownAccounts = listOf(
            AccountProfile(
                accountId = currentAccountId,
                name = currentAccountName,
                login = currentAccountId,
                avatar = currentAccountAvatar,
                avatarColor = currentAccountColor,
                hasPassword = false,
                isDefault = true
            )
        )
    }

    private fun bindViews() {
        connectScreen = findViewById(R.id.connectScreen)
        libraryScreen = findViewById(R.id.libraryScreen)
        playerScreen = findViewById(R.id.playerScreen)
        gameScreen = findViewById(R.id.gameScreen)
        browserScreen = findViewById(R.id.browserScreen)
        remoteScreen = findViewById(R.id.remoteScreen)
        tvCursorView = findViewById(R.id.tvCursorView)
        accountsScreen = findViewById(R.id.accountsScreen)

        serversListContainer = findViewById(R.id.serversListContainer)
        tvServersEmpty = findViewById(R.id.tvServersEmpty)
        btnScanServers = findViewById(R.id.btnScanServers)
        btnManualConnect = findViewById(R.id.btnManualConnect)
        manualConnectPanel = findViewById(R.id.manualConnectPanel)
        btnCloseManualConnect = findViewById(R.id.btnCloseManualConnect)
        btnModeIp = findViewById(R.id.btnModeIp)
        ipInputGroup = findViewById(R.id.ipInputGroup)
        etServerUrl = findViewById(R.id.etServerUrl)
        tvConnectStatus = findViewById(R.id.tvConnectStatus)
        btnConnect = findViewById(R.id.btnConnect)
        btnScanQr = findViewById(R.id.btnScanQr)

        accountPill = findViewById(R.id.accountPill)
        tvAccountPill = findViewById(R.id.tvAccountPill)
        libraryTopBar = findViewById(R.id.libraryTopBar)
        libraryHeaderContainer = findViewById(R.id.libraryHeaderContainer)
        libraryHeaderBrand = findViewById(R.id.libraryHeaderBrand)
        libraryHeaderSpacer = findViewById(R.id.libraryHeaderSpacer)
        btnBurgerMenu = findViewById(R.id.btnBurgerMenu)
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
        tabBrowser = findViewById(R.id.tabBrowser)
        browserWebView = findViewById(R.id.browserWebView)
        btnBrowserClose = findViewById(R.id.btnBrowserClose)
        btnBrowserBack = findViewById(R.id.btnBrowserBack)
        btnBrowserForward = findViewById(R.id.btnBrowserForward)
        btnBrowserReload = findViewById(R.id.btnBrowserReload)
        btnBrowserHome = findViewById(R.id.btnBrowserHome)
        etBrowserUrl = findViewById(R.id.etBrowserUrl)
        btnBrowserGo = findViewById(R.id.btnBrowserGo)
        btnRemote = findViewById(R.id.btnRemote)
        tvRemoteStatus = findViewById(R.id.tvRemoteStatus)
        btnTargetTv = findViewById(R.id.btnTargetTv)
        btnTargetPc = findViewById(R.id.btnTargetPc)
        btnModePad = findViewById(R.id.btnModePad)
        btnModeDpad = findViewById(R.id.btnModeDpad)
        btnModeJoy = findViewById(R.id.btnModeJoy)
        remotePadPanel = findViewById(R.id.remotePadPanel)
        remoteDpadPanel = findViewById(R.id.remoteDpadPanel)
        remoteJoyPanel = findViewById(R.id.remoteJoyPanel)
        tvGameTitle = findViewById(R.id.tvGameTitle)
        btnBackFromGame = findViewById(R.id.btnBackFromGame)
        btnOpenGame = findViewById(R.id.btnOpenGame)

        btnBackFromAccounts = findViewById(R.id.btnBackFromAccounts)
        btnAddAccountTop = findViewById(R.id.btnAddAccountTop)
        btnAddAccountFab = findViewById(R.id.btnAddAccountFab)
        tvAccountsAuthBanner = findViewById(R.id.tvAccountsAuthBanner)
        btnLogoutAccount = findViewById(R.id.btnLogoutAccount)
        etAccountsDeviceNickname = findViewById(R.id.etAccountsDeviceNickname)
        btnSaveDeviceNickname = findViewById(R.id.btnSaveDeviceNickname)
        accountsListContainer = findViewById(R.id.accountsListContainer)
        btnLoginByCreds = findViewById(R.id.btnLoginByCreds)
    }

    private fun setupRecycler() {
        adapter = MediaAdapter { item -> openItem(item) }
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        val span = (widthDp / 170f).toInt().coerceAtLeast(2)
        rvMedia.layoutManager = GridLayoutManager(this, span)
        rvMedia.adapter = adapter
    }

    private fun setupPlayer() {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(30000)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build().also { exo ->
            playerView.player = exo
            playerView.useController = true
            playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            exo.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    val isAudio = currentItem?.kind == KIND_AUDIO
                    val detail = error.errorCodeName
                    showUnavailable(
                        if (isAudio) "Не удалось воспроизвести этот трек ($detail). Попробуйте MP3, OGG или WAV."
                        else "Не удалось воспроизвести этот файл ($detail). Лучше всего подходят MP4 (H.264/AAC) и MP3."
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

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupBrowserWebView() {
        browserWebView.setBackgroundColor(Color.parseColor("#0F1018"))
        browserWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        browserWebView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank() && url != "about:blank") {
                    etBrowserUrl.setText(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrBlank() && url != "about:blank") {
                    etBrowserUrl.setText(url)
                }
            }
        }
        browserWebView.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                browserFileCallback?.onReceiveValue(null)
                browserFileCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    browserFilePickerLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    browserFileCallback = null
                    false
                }
            }
        }

        tabBrowser.setOnClickListener { openLocalBrowser() }
        btnBrowserClose.setOnClickListener { closeBrowser() }
        btnBrowserBack.setOnClickListener {
            if (browserWebView.canGoBack()) browserWebView.goBack() else closeBrowser()
        }
        btnBrowserForward.setOnClickListener {
            if (browserWebView.canGoForward()) browserWebView.goForward()
        }
        btnBrowserReload.setOnClickListener { browserWebView.reload() }
        btnBrowserHome.setOnClickListener {
            if (baseUrl.isNotBlank()) browserWebView.loadUrl("$baseUrl/net/?embed=1")
        }
        btnBrowserGo.setOnClickListener { navigateBrowser() }
        etBrowserUrl.setOnEditorActionListener { _, actionId, event ->
            val isEnter = actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isEnter) {
                navigateBrowser()
                true
            } else false
        }
    }

    private fun openLocalBrowser(initialQuery: String = "") {
        if (baseUrl.isBlank()) {
            Toast.makeText(this, "Сначала подключитесь к серверу Gor Media Center", Toast.LENGTH_SHORT).show()
            return
        }
        stopMediaAndGame()
        val url = if (initialQuery.isBlank()) {
            "$baseUrl/net/?embed=1"
        } else {
            "$baseUrl/net/?embed=1&q=${Uri.encode(initialQuery)}"
        }
        showScreen(browserScreen)
        browserWebView.loadUrl(url)
        browserWebView.requestFocus()
    }

    private fun closeBrowser() {
        browserWebView.loadUrl("about:blank")
        showScreen(libraryScreen)
    }

    private fun navigateBrowser() {
        if (baseUrl.isBlank()) return
        val raw = etBrowserUrl.text.toString().trim()
        val target = when {
            raw.isEmpty() -> "$baseUrl/net/?embed=1"
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("/") -> "$baseUrl$raw"
            raw.contains(".") && !raw.contains(" ") -> "$baseUrl/sites/${raw.trimStart('/')}"
            else -> "$baseUrl/net/?embed=1&q=${Uri.encode(raw)}"
        }
        browserWebView.loadUrl(target)
        browserWebView.requestFocus()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupRemoteControls() {
        btnRemote.visibility = if (isTvDevice) View.GONE else View.VISIBLE
        btnRemote.setOnClickListener { openRemoteScreen() }
        findViewById<View>(R.id.btnRemoteClose).setOnClickListener { closeRemoteScreen() }

        btnTargetTv.setOnClickListener { switchRemoteTarget("gor_remote_tv") }
        btnTargetPc.setOnClickListener { switchRemoteTarget("gor_remote_pc") }

        btnModePad.setOnClickListener { switchRemoteMode(0) }
        btnModeDpad.setOnClickListener { switchRemoteMode(1) }
        btnModeJoy.setOnClickListener { switchRemoteMode(2) }

        // Touchpad
        val pad = findViewById<View>(R.id.remoteTouchPad)
        val touchSlopPx = dp(8).toFloat()
        var downX = 0f
        var downY = 0f
        var lastX = 0f
        var lastY = 0f
        var downTime = 0L
        var isDragging = false
        var lastSendMs = 0L
        var accDx = 0f
        var accDy = 0f
        pad.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    lastX = ev.x
                    lastY = ev.y
                    downTime = System.currentTimeMillis()
                    isDragging = false
                    accDx = 0f
                    accDy = 0f
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    if (!isDragging) {
                        val dist = kotlin.math.hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()).toFloat()
                        if (dist < touchSlopPx) {
                            return@setOnTouchListener true
                        }
                        isDragging = true
                        lastX = ev.x
                        lastY = ev.y
                        return@setOnTouchListener true
                    }
                    val dx = (ev.x - lastX) * 1.35f
                    val dy = (ev.y - lastY) * 1.35f
                    lastX = ev.x
                    lastY = ev.y
                    accDx += dx
                    accDy += dy
                    val now = System.currentTimeMillis()
                    if (now - lastSendMs >= 14 && (kotlin.math.abs(accDx) >= 0.35f || kotlin.math.abs(accDy) >= 0.35f)) {
                        sendRemoteJson(JSONObject().apply {
                            put("type", "remote_pad")
                            put("action", "move")
                            put("dx", accDx.toDouble())
                            put("dy", accDy.toDouble())
                        })
                        accDx = 0f
                        accDy = 0f
                        lastSendMs = now
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    if (!isDragging && System.currentTimeMillis() - downTime < 300) {
                        sendRemoteJson(JSONObject().apply {
                            put("type", "remote_pad")
                            put("action", "click")
                            put("button", "left")
                        })
                    } else if (isDragging && (kotlin.math.abs(accDx) >= 0.35f || kotlin.math.abs(accDy) >= 0.35f)) {
                        sendRemoteJson(JSONObject().apply {
                            put("type", "remote_pad")
                            put("action", "move")
                            put("dx", accDx.toDouble())
                            put("dy", accDy.toDouble())
                        })
                    }
                    isDragging = false
                    accDx = 0f
                    accDy = 0f
                    true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    accDx = 0f
                    accDy = 0f
                    true
                }
                else -> false
            }
        }

        findViewById<View>(R.id.btnPadLeft).setOnClickListener {
            sendRemoteJson(JSONObject().apply { put("type", "remote_pad"); put("action", "click"); put("button", "left") })
        }
        findViewById<View>(R.id.btnPadRight).setOnClickListener {
            sendRemoteJson(JSONObject().apply { put("type", "remote_pad"); put("action", "click"); put("button", "right") })
        }
        findViewById<View>(R.id.btnPadScrollUp).setOnClickListener {
            sendRemoteJson(JSONObject().apply { put("type", "remote_pad"); put("action", "scroll"); put("dy", 2) })
        }
        findViewById<View>(R.id.btnPadScrollDown).setOnClickListener {
            sendRemoteJson(JSONObject().apply { put("type", "remote_pad"); put("action", "scroll"); put("dy", -2) })
        }

        // Keyboard
        val etRemoteText = findViewById<EditText>(R.id.etRemoteText)
        val sendTypedText = {
            val txt = etRemoteText.text.toString()
            if (txt.isNotEmpty()) {
                sendRemoteJson(JSONObject().apply { put("type", "remote_text"); put("text", txt) })
                etRemoteText.setText("")
            }
        }
        findViewById<View>(R.id.btnRemoteSendText).setOnClickListener { sendTypedText() }
        etRemoteText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendTypedText()
                true
            } else false
        }
        findViewById<View>(R.id.btnRemoteBackspace).setOnClickListener { sendRemoteKey("BACKSPACE") }
        findViewById<View>(R.id.btnRemoteEnter).setOnClickListener { sendRemoteKey("ENTER") }
        findViewById<View>(R.id.btnRemoteEsc).setOnClickListener { sendRemoteKey("ESC") }

        // TV Remote D-Pad
        val dpadMap = mapOf(
            R.id.btnRUp to "UP",
            R.id.btnRDown to "DOWN",
            R.id.btnRLeft to "LEFT",
            R.id.btnRRight to "RIGHT",
            R.id.btnROk to "OK",
            R.id.btnRBack to "BACK",
            R.id.btnRPlay to "PLAY_PAUSE",
            R.id.btnRHome to "HOME",
            R.id.btnRVolDown to "VOL_DOWN",
            R.id.btnRMute to "MUTE",
            R.id.btnRVolUp to "VOL_UP",
            R.id.btnRFull to "FULLSCREEN"
        )
        for ((id, k) in dpadMap) {
            findViewById<View>(id).setOnClickListener { sendRemoteKey(k) }
        }

        // Gamepad / Joystick
        val joyMap = mapOf(
            R.id.btnJoyUp to "UP",
            R.id.btnJoyDown to "DOWN",
            R.id.btnJoyLeft to "LEFT",
            R.id.btnJoyRight to "RIGHT",
            R.id.btnJoyA to "A",
            R.id.btnJoyB to "B",
            R.id.btnJoyX to "X",
            R.id.btnJoyY to "Y",
            R.id.btnJoyStart to "START",
            R.id.btnJoySelect to "SELECT"
        )
        for ((id, k) in joyMap) {
            findViewById<View>(id).setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        v.alpha = 0.7f
                        sendRemoteJson(JSONObject().apply { put("type", "remote_joy"); put("key", k); put("down", true) })
                        true
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        v.alpha = 1.0f
                        sendRemoteJson(JSONObject().apply { put("type", "remote_joy"); put("key", k); put("down", false) })
                        true
                    }
                    else -> false
                }
            }
        }
    }

    private fun switchRemoteTarget(room: String) {
        remoteTargetRoom = room
        val isTv = room == "gor_remote_tv"
        btnTargetTv.setBackgroundResource(if (isTv) R.drawable.bg_tab_active else R.drawable.bg_tab_idle)
        btnTargetTv.setTextColor(getColor(if (isTv) R.color.text else R.color.muted))
        btnTargetPc.setBackgroundResource(if (!isTv) R.drawable.bg_tab_active else R.drawable.bg_tab_idle)
        btnTargetPc.setTextColor(getColor(if (!isTv) R.color.text else R.color.muted))
        connectRemoteWs()
    }

    private fun switchRemoteMode(mode: Int) {
        remotePadPanel.visibility = if (mode == 0) View.VISIBLE else View.GONE
        remoteDpadPanel.visibility = if (mode == 1) View.VISIBLE else View.GONE
        remoteJoyPanel.visibility = if (mode == 2) View.VISIBLE else View.GONE
        val tabs = listOf(btnModePad, btnModeDpad, btnModeJoy)
        tabs.forEachIndexed { idx, tv ->
            val active = idx == mode
            tv.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab_idle)
            tv.setTextColor(getColor(if (active) R.color.text else R.color.muted))
        }
    }

    private fun openRemoteScreen() {
        if (baseUrl.isBlank()) {
            Toast.makeText(this, "Сначала подключитесь к серверу", Toast.LENGTH_SHORT).show()
            return
        }
        showScreen(remoteScreen)
        connectRemoteWs()
    }

    private fun closeRemoteScreen() {
        remoteWsClient?.close()
        remoteWsClient = null
        showScreen(libraryScreen)
    }

    private fun fetchWsPortThen(onReady: (String, Int) -> Unit) {
        if (baseUrl.isBlank()) return
        val host = Uri.parse(baseUrl).host ?: return
        Thread {
            var p = wsPortCached
            try {
                val conn = (java.net.URL("$baseUrl/api/game/ws-info").openConnection() as java.net.HttpURLConnection)
                conn.connectTimeout = 2000
                conn.readTimeout = 2000
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val j = JSONObject(body)
                    val wp = j.optInt("ws_port", 0)
                    if (wp > 0) {
                        p = wp
                        wsPortCached = wp
                    }
                }
            } catch (_: Exception) {}
            handler.post { onReady(host, p) }
        }.start()
    }

    private fun connectRemoteWs() {
        remoteWsClient?.close()
        remoteWsClient = null
        tvRemoteStatus.text = "Подключение..."
        fetchWsPortThen { host, port ->
            if (remoteScreen.visibility != View.VISIBLE) return@fetchWsPortThen
            val client = SimpleWsClient(
                host = host,
                port = port,
                roomCode = remoteTargetRoom,
                accountId = currentAccountId.ifBlank { deviceId },
                nickname = deviceNickname,
                onOpen = {
                    handler.post {
                        val label = if (remoteTargetRoom == "gor_remote_pc") "ПК" else "ТВ"
                        tvRemoteStatus.text = "Подключено ($label)"
                    }
                },
                onClose = {
                    handler.post {
                        if (remoteScreen.visibility == View.VISIBLE) {
                            tvRemoteStatus.text = "Отключено"
                        }
                    }
                }
            )
            remoteWsClient = client
            client.connect()
        }
    }

    private fun sendRemoteKey(key: String) {
        sendRemoteJson(JSONObject().apply {
            put("type", "remote_key")
            put("key", key)
        })
    }

    private fun sendRemoteJson(obj: JSONObject) {
        val c = remoteWsClient ?: return
        if (c.isConnected) c.sendText(obj.toString())
    }

    private fun startTvRemoteReceiver() {
        if (!isTvDevice || baseUrl.isBlank()) return
        if (tvReceiverWs?.isConnected == true) return
        tvReceiverWs?.close()
        fetchWsPortThen { host, port ->
            val client = SimpleWsClient(
                host = host,
                port = port,
                roomCode = "gor_remote_tv",
                accountId = currentAccountId.ifBlank { deviceId },
                nickname = "TV_" + deviceNickname,
                onMessage = { raw ->
                    try {
                        val msg = JSONObject(raw)
                        handler.post { handleTvRemoteCommand(msg) }
                    } catch (_: Exception) {}
                }
            )
            tvReceiverWs = client
            client.connect()
        }
    }

    private fun handleTvRemoteCommand(msg: JSONObject) {
        val type = msg.optString("type")
        when (type) {
            "remote_pad" -> {
                val action = msg.optString("action", "move")
                val w = window.decorView.width.coerceAtLeast(1280).toFloat()
                val h = window.decorView.height.coerceAtLeast(720).toFloat()
                if (tvCursorX < 0f || tvCursorY < 0f) {
                    tvCursorX = w / 2f
                    tvCursorY = h / 2f
                    tvCursorTargetX = tvCursorX
                    tvCursorTargetY = tvCursorY
                }
                if (action == "move") {
                    tvCursorTargetX = (tvCursorTargetX + msg.optDouble("dx", 0.0).toFloat()).coerceIn(0f, w - 18f)
                    tvCursorTargetY = (tvCursorTargetY + msg.optDouble("dy", 0.0).toFloat()).coerceIn(0f, h - 18f)
                    tvCursorView.visibility = View.VISIBLE
                    if (!tvCursorAnimating) {
                        tvCursorAnimating = true
                        tvCursorView.postOnAnimation(tvCursorFrameRunnable)
                    }
                    handler.removeCallbacks(tvCursorHideRunnable)
                    handler.postDelayed(tvCursorHideRunnable, 4500)
                } else if (action == "click") {
                    val cx = if (tvCursorTargetX >= 0f) tvCursorTargetX else w / 2f
                    val cy = if (tvCursorTargetY >= 0f) tvCursorTargetY else h / 2f
                    val downTime = android.os.SystemClock.uptimeMillis()
                    val evDown = android.view.MotionEvent.obtain(downTime, downTime, android.view.MotionEvent.ACTION_DOWN, cx, cy, 0)
                    val evUp = android.view.MotionEvent.obtain(downTime, downTime + 40, android.view.MotionEvent.ACTION_UP, cx, cy, 0)
                    window.decorView.dispatchTouchEvent(evDown)
                    window.decorView.dispatchTouchEvent(evUp)
                    evDown.recycle()
                    evUp.recycle()
                }
            }
            "remote_key" -> {
                when (msg.optString("key").uppercase()) {
                    "UP" -> dispatchTvKey(KeyEvent.KEYCODE_DPAD_UP)
                    "DOWN" -> dispatchTvKey(KeyEvent.KEYCODE_DPAD_DOWN)
                    "LEFT" -> dispatchTvKey(KeyEvent.KEYCODE_DPAD_LEFT)
                    "RIGHT" -> dispatchTvKey(KeyEvent.KEYCODE_DPAD_RIGHT)
                    "OK", "ENTER" -> dispatchTvKey(KeyEvent.KEYCODE_DPAD_CENTER)
                    "BACK", "ESC" -> onBackPressedDispatcher.onBackPressed()
                    "HOME" -> {
                        if (browserScreen.visibility == View.VISIBLE) closeBrowser()
                        if (gameScreen.visibility == View.VISIBLE) closeGame()
                        if (playerScreen.visibility == View.VISIBLE) closePlayer()
                        showScreen(libraryScreen)
                    }
                    "PLAY_PAUSE" -> {
                        val p = player
                        if (p != null && playerScreen.visibility == View.VISIBLE) {
                            if (p.isPlaying) p.pause() else p.play()
                        } else {
                            dispatchTvKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        }
                    }
                    "VOL_UP" -> {
                        val am = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                        am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI)
                    }
                    "VOL_DOWN" -> {
                        val am = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                        am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
                    }
                    "MUTE" -> {
                        val am = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                        am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_TOGGLE_MUTE, android.media.AudioManager.FLAG_SHOW_UI)
                    }
                    "FULLSCREEN" -> setFullscreen(!isFullscreen)
                    "BACKSPACE" -> dispatchTvKey(KeyEvent.KEYCODE_DEL)
                }
            }
            "remote_text" -> {
                val txt = msg.optString("text", "")
                if (txt.isNotEmpty()) {
                    val focused = currentFocus
                    if (focused is EditText) {
                        focused.append(txt)
                    } else if (browserScreen.visibility == View.VISIBLE) {
                        val safe = JSONObject.quote(txt)
                        browserWebView.evaluateJavascript(
                            "(function(){var a=document.activeElement;if(a&&('value' in a)){a.value+=$safe;a.dispatchEvent(new Event('input',{bubbles:true}));}})();",
                            null
                        )
                    }
                }
            }
            "remote_joy" -> {
                val down = msg.optBoolean("down", true)
                val code = when (msg.optString("key").uppercase()) {
                    "UP" -> KeyEvent.KEYCODE_DPAD_UP
                    "DOWN" -> KeyEvent.KEYCODE_DPAD_DOWN
                    "LEFT" -> KeyEvent.KEYCODE_DPAD_LEFT
                    "RIGHT" -> KeyEvent.KEYCODE_DPAD_RIGHT
                    "A" -> KeyEvent.KEYCODE_BUTTON_A
                    "B" -> KeyEvent.KEYCODE_BUTTON_B
                    "X" -> KeyEvent.KEYCODE_BUTTON_X
                    "Y" -> KeyEvent.KEYCODE_BUTTON_Y
                    "START" -> KeyEvent.KEYCODE_ENTER
                    "SELECT" -> KeyEvent.KEYCODE_TAB
                    else -> 0
                }
                if (code != 0) {
                    val act = if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
                    window.decorView.dispatchKeyEvent(KeyEvent(act, code))
                }
            }
        }
    }

    private fun dispatchTvKey(keyCode: Int) {
        if (browserScreen.visibility == View.VISIBLE) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> { browserWebView.scrollBy(0, -dp(150)); return }
                KeyEvent.KEYCODE_DPAD_DOWN -> { browserWebView.scrollBy(0, dp(150)); return }
                KeyEvent.KEYCODE_DPAD_LEFT -> { browserWebView.scrollBy(-dp(120), 0); return }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { browserWebView.scrollBy(dp(120), 0); return }
            }
        }
        if (playerScreen.visibility == View.VISIBLE) {
            val p = player
            if (p != null && !playerBar.hasFocus() && !playerView.isControllerFullyVisible) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                        playerView.showController()
                        return
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        val dur = p.duration
                        val target = (p.currentPosition + 10_000L).let { if (dur > 0) it.coerceAtMost(dur) else it }
                        p.seekTo(target)
                        playerView.showController()
                        return
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        playerView.showController()
                        return
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (p.isPlaying) p.pause() else p.play()
                        playerView.showController()
                        return
                    }
                }
            }
        }

        val beforeFocus = currentFocus
        val now = android.os.SystemClock.uptimeMillis()
        val evDown = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val evUp = KeyEvent(now, now + 30, KeyEvent.ACTION_UP, keyCode, 0)
        val handledDown = this.dispatchKeyEvent(evDown)
        val handledUp = this.dispatchKeyEvent(evUp)

        val dir = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
            else -> 0
        }
        if (dir != 0 && currentFocus == beforeFocus) {
            val root = window.decorView as? android.view.ViewGroup
            if (root != null) {
                val finder = android.view.FocusFinder.getInstance()
                var next = finder.findNextFocus(root, beforeFocus, dir)
                if (next == null) {
                    next = finder.findNextFocus(root, null, dir)
                }
                if (next != null) {
                    next.requestFocusFromTouch()
                    next.requestFocus()
                }
            }
        } else if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) && !handledDown && !handledUp) {
            beforeFocus?.let {
                if (it.isClickable) it.performClick()
            }
        }
    }

    private fun buildGameContextJson(): JSONObject = JSONObject().apply {
        put("server", baseUrl)
        put("account_id", currentAccountId)
        put("account_name", currentAccountName)
        put("avatar", currentAccountAvatar)
        put("game_id", currentGameId)
        put("device_id", deviceId)
        put("device_type", deviceTypeValue)
        put("nickname", deviceNickname)
        put("native_invites", true)
    }

    private fun injectGameContextJs(view: WebView?) {
        if (view == null || currentGameId.isBlank()) return
        val json = buildGameContextJson().toString()
        val js = "(function(){var c=$json;window.GOR_CONTEXT=Object.assign(window.GOR_CONTEXT||{},c);})();"
        view.evaluateJavascript(js, null)
    }

    private fun setupListeners() {
        accountPill.setOnClickListener {
            openAccountsScreen(fromLibrary = true)
        }

        btnBackFromAccounts.setOnClickListener {
            closeAccountsScreen()
        }

        btnAddAccountTop.setOnClickListener {
            showAccountEditorSheet(null)
        }

        btnAddAccountFab.setOnClickListener {
            showAccountEditorSheet(null)
        }

        btnLogoutAccount.setOnClickListener {
            isAccountReady = false
            loaded = false
            allItems = emptyList()
            prefs.edit().putBoolean("account_authenticated", false).apply()
            updateProfileUi()
            renderLibrary()
            tvAccountsAuthBanner.visibility = View.VISIBLE
            btnLogoutAccount.visibility = View.GONE
            renderAccountsList()
            Toast.makeText(this, "Вы вышли из аккаунта", Toast.LENGTH_SHORT).show()
        }

        btnSaveDeviceNickname.setOnClickListener {
            val newNick = etAccountsDeviceNickname.text.toString().trim()
            if (newNick.isEmpty()) {
                Toast.makeText(this, "Введите никнейм устройства", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            deviceNickname = newNick
            prefs.edit().putString("device_nickname", newNick).apply()
            updateProfileUi()
            if (baseUrl.isNotEmpty()) {
                thread { registerDeviceOnServer(baseUrl) }
            }
            Toast.makeText(this, "Никнейм сохранён", Toast.LENGTH_SHORT).show()
        }

        btnLoginByCreds.setOnClickListener {
            showManualLoginDialog()
        }

        btnScanServers.setOnClickListener {
            discoverLanServers()
        }

        btnManualConnect.setOnClickListener {
            manualConnectPanel.visibility = if (manualConnectPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            if (manualConnectPanel.visibility == View.VISIBLE) {
                btnModeIp.requestFocus()
            }
        }

        btnCloseManualConnect.setOnClickListener {
            manualConnectPanel.visibility = View.GONE
            btnManualConnect.requestFocus()
        }

        btnModeIp.setOnClickListener {
            ipInputGroup.visibility = View.VISIBLE
            etServerUrl.requestFocus()
        }

        btnConnect.setOnClickListener {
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

        btnBurgerMenu.setOnClickListener { anchor ->
            showBurgerMenu(anchor)
        }

        btnRefresh.setOnClickListener {
            if (baseUrl.isNotEmpty()) {
                registerDeviceAndSyncAccounts(baseUrl)
                fetchLibrary(baseUrl)
            }
        }

        statusPill.setOnClickListener {
            stopMediaAndGame()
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
                    accountsScreen.visibility == View.VISIBLE -> closeAccountsScreen()
                    remoteScreen.visibility == View.VISIBLE -> closeRemoteScreen()
                    browserScreen.visibility == View.VISIBLE -> {
                        if (browserWebView.canGoBack()) browserWebView.goBack() else closeBrowser()
                    }
                    gameScreen.visibility == View.VISIBLE -> closeGame()
                    playerScreen.visibility == View.VISIBLE -> closePlayer()
                    libraryScreen.visibility == View.VISIBLE -> showScreen(connectScreen)
                    connectScreen.visibility == View.VISIBLE && loaded && isAccountReady -> showScreen(libraryScreen)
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
        if (isAccountReady) {
            tvAccountPill.text = "$currentAccountAvatar $currentAccountName"
        } else {
            tvAccountPill.text = "👤 Войти"
        }
        if (etAccountsDeviceNickname.text.toString() != deviceNickname) {
            etAccountsDeviceNickname.setText(deviceNickname)
        }
    }

    private fun applyActiveAccount(profile: AccountProfile) {
        isAccountReady = true
        currentAccountId = profile.accountId
        currentAccountName = profile.name
        currentAccountAvatar = profile.avatar
        currentAccountColor = profile.avatarColor
        prefs.edit()
            .putBoolean("account_authenticated", true)
            .putString("account_id", profile.accountId)
            .putString("account_name", profile.name)
            .putString("account_avatar", profile.avatar)
            .putInt("account_color", profile.avatarColor)
            .apply()
        updateProfileUi()
        if (baseUrl.isNotEmpty()) {
            thread { registerDeviceOnServer(baseUrl) }
            if (!loaded) {
                fetchLibrary(baseUrl)
            }
        }
    }

    private fun activeServerUrlOrInput(): String {
        if (baseUrl.isNotBlank()) return baseUrl
        val raw = etServerUrl.text.toString().trim()
        return if (raw.isNotEmpty()) normalizeUrl(raw) else ""
    }

    private fun openAccountsScreen(fromLibrary: Boolean) {
        returnFromAccountsToLibrary = fromLibrary
        etAccountsDeviceNickname.setText(deviceNickname)
        tvAccountsAuthBanner.visibility = if (isAccountReady) View.GONE else View.VISIBLE
        btnLogoutAccount.visibility = if (isAccountReady) View.VISIBLE else View.GONE
        renderAccountsList()
        showScreen(accountsScreen)

        val url = activeServerUrlOrInput()
        if (url.isNotEmpty()) {
            thread {
                fetchAccountsFromServer(url)
                runOnUiThread {
                    if (accountsScreen.visibility == View.VISIBLE) {
                        renderAccountsList()
                    }
                }
            }
        }
    }

    private fun closeAccountsScreen() {
        if (isAccountReady && baseUrl.isNotEmpty()) {
            if (!loaded) {
                fetchLibrary(baseUrl)
            }
            showScreen(libraryScreen)
        } else {
            showScreen(connectScreen)
        }
    }

    private fun showAccountEditorSheet(editingAccount: AccountProfile?) {
        val isEdit = editingAccount != null
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_account, null)
        sheet.setContentView(view)

        val tvSheetTitle = view.findViewById<TextView>(R.id.tvSheetTitle)
        val btnSheetClose = view.findViewById<View>(R.id.btnSheetClose)
        val tvAvatarPreview = view.findViewById<TextView>(R.id.tvSheetAvatarPreview)
        val tvPreviewName = view.findViewById<TextView>(R.id.tvSheetPreviewName)
        val tvPreviewLogin = view.findViewById<TextView>(R.id.tvSheetPreviewLogin)
        val avatarPicker = view.findViewById<LinearLayout>(R.id.sheetAvatarPicker)
        val colorPicker = view.findViewById<LinearLayout>(R.id.sheetColorPicker)
        val etName = view.findViewById<EditText>(R.id.etSheetName)
        val etLogin = view.findViewById<EditText>(R.id.etSheetLogin)
        val etPassword = view.findViewById<EditText>(R.id.etSheetPassword)
        val cbClearPassword = view.findViewById<CheckBox>(R.id.cbSheetClearPassword)
        val tvError = view.findViewById<TextView>(R.id.tvSheetError)
        val btnSubmit = view.findViewById<TextView>(R.id.btnSheetSubmit)

        var chosenAvatar = editingAccount?.avatar ?: AVATAR_OPTIONS.first()
        var chosenColorHex = if (editingAccount != null) {
            String.format("#%06X", 0xFFFFFF and editingAccount.avatarColor)
        } else {
            AVATAR_COLORS.first()
        }

        if (isEdit && editingAccount != null) {
            tvSheetTitle.text = "Редактировать аккаунт"
            etName.setText(editingAccount.name)
            etLogin.setText(editingAccount.login)
            etPassword.hint = if (editingAccount.hasPassword) {
                "Новый пароль (оставьте пустым, чтобы не менять)"
            } else {
                "Задать пароль (необязательно)"
            }
            cbClearPassword.visibility = if (editingAccount.hasPassword) View.VISIBLE else View.GONE
            btnSubmit.text = "Сохранить изменения"
        } else {
            tvSheetTitle.text = "Новый аккаунт"
            btnSubmit.text = "Создать и войти"
        }

        fun updatePreview() {
            val n = etName.text.toString().trim()
            val l = etLogin.text.toString().trim().lowercase()
            tvPreviewName.text = n.ifEmpty { "Новый профиль" }
            tvPreviewLogin.text = if (l.isNotEmpty()) "@$l" else "@login"
            tvAvatarPreview.text = chosenAvatar
            tvAvatarPreview.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(safeColor(chosenColorHex))
            }
        }

        fun renderPickers() {
            avatarPicker.removeAllViews()
            for (av in AVATAR_OPTIONS) {
                val active = av == chosenAvatar
                val chip = TextView(this).apply {
                    text = av
                    textSize = 22f
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(getColor(if (active) R.color.panel3 else R.color.panel2))
                        setStroke(dp(if (active) 2 else 1), getColor(if (active) R.color.accent else R.color.border))
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        chosenAvatar = av
                        renderPickers()
                        updatePreview()
                    }
                }
                val lp = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) }
                avatarPicker.addView(chip, lp)
            }

            colorPicker.removeAllViews()
            for (hex in AVATAR_COLORS) {
                val active = hex.equals(chosenColorHex, ignoreCase = true)
                val circle = View(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(safeColor(hex))
                        if (active) setStroke(dp(3), Color.WHITE)
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        chosenColorHex = hex
                        renderPickers()
                        updatePreview()
                    }
                }
                val lp = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
                colorPicker.addView(circle, lp)
            }
        }

        renderPickers()
        updatePreview()

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updatePreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        etName.addTextChangedListener(watcher)
        etLogin.addTextChangedListener(watcher)
        btnSheetClose.setOnClickListener { sheet.dismiss() }

        btnSubmit.setOnClickListener {
            tvError.visibility = View.GONE
            val name = etName.text.toString().trim()
            val login = etLogin.text.toString().trim().lowercase()
            val password = etPassword.text.toString()
            val clearPwd = cbClearPassword.isChecked

            if (name.isEmpty() && login.isEmpty()) {
                tvError.text = "Укажите имя профиля или логин"
                tvError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            val effectiveName = name.ifEmpty { login }
            val targetUrl = activeServerUrlOrInput()

            if (targetUrl.isEmpty()) {
                val id = editingAccount?.accountId ?: login.ifEmpty { "acc_" + UUID.randomUUID().toString().take(8) }
                val localAcc = AccountProfile(
                    accountId = id,
                    name = effectiveName,
                    login = login.ifEmpty { id },
                    avatar = chosenAvatar,
                    avatarColor = safeColor(chosenColorHex),
                    hasPassword = if (clearPwd) false else (password.isNotEmpty() || (editingAccount?.hasPassword == true)),
                    isDefault = editingAccount?.isDefault ?: false
                )
                knownAccounts = knownAccounts.filterNot { it.accountId == id } + localAcc
                if (!isEdit || id == currentAccountId) {
                    applyActiveAccount(localAcc)
                }
                renderAccountsList()
                sheet.dismiss()
                if (!isEdit) closeAccountsScreen()
                return@setOnClickListener
            }

            btnSubmit.isEnabled = false
            thread {
                val res = saveAccountOnServer(
                    url = targetUrl,
                    accountId = editingAccount?.accountId,
                    name = effectiveName,
                    login = login,
                    password = password,
                    clearPassword = clearPwd,
                    avatar = chosenAvatar,
                    avatarColorHex = chosenColorHex
                )
                runOnUiThread {
                    btnSubmit.isEnabled = true
                    if (res.first != null) {
                        val savedAcc = res.first!!
                        knownAccounts = knownAccounts.filterNot { it.accountId == savedAcc.accountId } + savedAcc
                        if (!isEdit || savedAcc.accountId == currentAccountId) {
                            applyActiveAccount(savedAcc)
                        }
                        Toast.makeText(
                            this,
                            if (isEdit) "Профиль «${savedAcc.name}» обновлён" else "Профиль «${savedAcc.name}» создан",
                            Toast.LENGTH_SHORT
                        ).show()
                        renderAccountsList()
                        sheet.dismiss()
                        if (!isEdit) closeAccountsScreen()
                    } else {
                        tvError.text = res.second ?: "Не удалось сохранить профиль"
                        tvError.visibility = View.VISIBLE
                    }
                }
            }
        }

        sheet.show()
    }

    private fun renderAccountsList() {
        accountsListContainer.removeAllViews()
        val list = if (knownAccounts.isNotEmpty()) knownAccounts else listOf(
            AccountProfile(
                accountId = currentAccountId,
                name = currentAccountName,
                login = currentAccountId,
                avatar = currentAccountAvatar,
                avatarColor = currentAccountColor,
                hasPassword = false,
                isDefault = true
            )
        )

        for (acc in list) {
            val active = isAccountReady && acc.accountId == currentAccountId
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(10), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(getColor(if (active) R.color.panel3 else R.color.panel))
                    setStroke(dp(if (active) 2 else 1), getColor(if (active) R.color.accent else R.color.border))
                }
                isClickable = true
                isFocusable = true
            }

            val avatarBadge = TextView(this).apply {
                text = acc.avatar
                textSize = 22f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(acc.avatarColor)
                }
            }
            card.addView(avatarBadge, LinearLayout.LayoutParams(dp(46), dp(46)))

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            val tvName = TextView(this).apply {
                text = acc.name
                setTextColor(getColor(R.color.text))
                textSize = 15f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            val tvSub = TextView(this).apply {
                val lockPart = if (acc.hasPassword) " · 🔒" else ""
                val activePart = if (active) " · ✓ Активен" else ""
                text = "@${acc.login}$lockPart$activePart"
                setTextColor(getColor(if (active) R.color.green else R.color.muted2))
                textSize = 12f
            }
            infoCol.addView(tvName)
            infoCol.addView(tvSub)
            val infoLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
            }
            card.addView(infoCol, infoLp)

            val btnEdit = TextView(this).apply {
                text = "✎"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(getColor(R.color.text))
                setBackgroundResource(R.drawable.bg_button)
                isClickable = true
                isFocusable = true
                setOnClickListener { showAccountEditorSheet(acc) }
            }
            val editLp = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(6) }
            card.addView(btnEdit, editLp)

            val btnDelete = TextView(this).apply {
                text = "🗑"
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(getColor(R.color.red))
                setBackgroundResource(R.drawable.bg_button)
                isClickable = true
                isFocusable = true
                setOnClickListener { confirmDeleteAccount(acc) }
            }
            val delLp = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(6) }
            card.addView(btnDelete, delLp)

            card.setOnClickListener {
                if (active) {
                    closeAccountsScreen()
                } else if (acc.hasPassword) {
                    showPasswordPromptDialog(acc)
                } else {
                    applyActiveAccount(acc)
                    Toast.makeText(this, "Активный профиль: ${acc.name}", Toast.LENGTH_SHORT).show()
                    renderAccountsList()
                    closeAccountsScreen()
                }
            }

            val cardLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            accountsListContainer.addView(card, cardLp)
        }
    }

    private fun confirmDeleteAccount(acc: AccountProfile) {
        if (knownAccounts.size <= 1) {
            Toast.makeText(this, "Нельзя удалить единственный аккаунт", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Удалить аккаунт?")
            .setMessage("Профиль «${acc.name}» (@${acc.login}), его прогресс видео и сохранения игр будут удалены.")
            .setPositiveButton("Удалить") { _, _ ->
                val url = activeServerUrlOrInput()
                if (url.isEmpty()) {
                    knownAccounts = knownAccounts.filterNot { it.accountId == acc.accountId }
                    if (acc.accountId == currentAccountId) {
                        isAccountReady = false
                        loaded = false
                        allItems = emptyList()
                        prefs.edit().putBoolean("account_authenticated", false).apply()
                        updateProfileUi()
                    }
                    renderAccountsList()
                    return@setPositiveButton
                }
                thread {
                    val res = deleteAccountOnServer(url, acc.accountId)
                    runOnUiThread {
                        if (res.first) {
                            knownAccounts = knownAccounts.filterNot { it.accountId == acc.accountId }
                            if (acc.accountId == currentAccountId) {
                                isAccountReady = false
                                loaded = false
                                allItems = emptyList()
                                prefs.edit().putBoolean("account_authenticated", false).apply()
                                updateProfileUi()
                                tvAccountsAuthBanner.visibility = View.VISIBLE
                                btnLogoutAccount.visibility = View.GONE
                            }
                            renderAccountsList()
                            Toast.makeText(this, "Аккаунт «${acc.name}» удалён", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, res.second ?: "Не удалось удалить аккаунт", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showPasswordPromptDialog(acc: AccountProfile) {
        val url = activeServerUrlOrInput()
        val input = EditText(this).apply {
            hint = "Введите пароль для @${acc.login}"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle("${acc.avatar} ${acc.name}")
            .setView(input)
            .setPositiveButton("Войти") { _, _ ->
                val pwd = input.text.toString()
                if (url.isEmpty()) {
                    Toast.makeText(this, "Нет адреса сервера для проверки пароля", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                thread {
                    val res = loginAccountOnServer(url, acc.accountId, pwd)
                    runOnUiThread {
                        if (res.first != null) {
                            applyActiveAccount(res.first!!)
                            Toast.makeText(this, "Вы вошли как ${res.first!!.name}", Toast.LENGTH_SHORT).show()
                            renderAccountsList()
                            closeAccountsScreen()
                        } else {
                            Toast.makeText(this, res.second ?: "Неверный пароль", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showManualLoginDialog() {
        val url = activeServerUrlOrInput()
        if (url.isEmpty()) {
            Toast.makeText(this, "Сначала укажите адрес сервера", Toast.LENGTH_SHORT).show()
            return
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(4))
        }
        val etLogin = EditText(this).apply {
            hint = "Логин"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setSingleLine(true)
        }
        val etPass = EditText(this).apply {
            hint = "Пароль (если установлен)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        box.addView(etLogin)
        val passLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
        box.addView(etPass, passLp)

        AlertDialog.Builder(this)
            .setTitle("Вход по логину и паролю")
            .setView(box)
            .setPositiveButton("Войти") { _, _ ->
                val login = etLogin.text.toString().trim()
                val pwd = etPass.text.toString()
                if (login.isEmpty()) {
                    Toast.makeText(this, "Введите логин", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                thread {
                    val res = loginAccountOnServer(url, login, pwd)
                    runOnUiThread {
                        if (res.first != null) {
                            val acc = res.first!!
                            if (knownAccounts.none { it.accountId == acc.accountId }) {
                                knownAccounts = knownAccounts + acc
                            }
                            applyActiveAccount(acc)
                            Toast.makeText(this, "Вы вошли как ${acc.name}", Toast.LENGTH_SHORT).show()
                            renderAccountsList()
                            closeAccountsScreen()
                        } else {
                            Toast.makeText(this, res.second ?: "Неверный логин или пароль", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // ------------------------------------------------------------ сеть

    private data class DiscoveredServer(
        val name: String,
        val url: String
    )

    private fun discoverLanServers() {
        runOnUiThread {
            tvServersEmpty.visibility = View.VISIBLE
            tvServersEmpty.text = "Ищем серверы в локальной сети…"
        }
        val saved = prefs.getString("server_url", "")?.trim() ?: ""

        thread {
            val found = LinkedHashMap<String, DiscoveredServer>()
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket()
                sock.broadcast = true
                sock.soTimeout = 350
                val probe = "GMC_DISCOVER".toByteArray(Charsets.UTF_8)

                val targets = LinkedHashSet<InetAddress>()
                try {
                    targets.add(InetAddress.getByName("255.255.255.255"))
                } catch (_: Exception) {}
                try {
                    val ifaces = NetworkInterface.getNetworkInterfaces()
                    while (ifaces != null && ifaces.hasMoreElements()) {
                        val iface = ifaces.nextElement()
                        if (!iface.isUp || iface.isLoopback) continue
                        for (ia in iface.interfaceAddresses) {
                            ia.broadcast?.let { targets.add(it) }
                        }
                    }
                } catch (_: Exception) {}

                for (addr in targets) {
                    try {
                        sock.send(DatagramPacket(probe, probe.size, addr, 45888))
                    } catch (_: Exception) {}
                }

                val deadline = System.currentTimeMillis() + 1400L
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        sock.receive(pkt)
                        val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val obj = JSONObject(text)
                        if (obj.optString("service") == "GorMediaCenter") {
                            val port = obj.optInt("port", 8080)
                            val hostIp = pkt.address?.hostAddress ?: ""
                            val srvUrl = if (hostIp.isNotBlank()) "http://$hostIp:$port" else obj.optString("url", "")
                            val srvName = obj.optString("name", "Gor Media Center").ifBlank { "Gor Media Center" }
                            if (srvUrl.isNotBlank()) {
                                found[srvUrl] = DiscoveredServer(srvName, srvUrl)
                            }
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { sock?.close() } catch (_: Exception) {}
            }

            if (saved.isNotBlank() && !found.containsKey(saved)) {
                try {
                    val raw = httpGet("$saved/api/health")
                    if (!raw.isNullOrBlank()) {
                        val obj = JSONObject(raw)
                        if (obj.optBoolean("ok", false)) {
                            val srvName = obj.optString("name", "Сохранённый сервер").ifBlank { "Сохранённый сервер" }
                            found[saved] = DiscoveredServer(srvName, saved)
                        }
                    }
                } catch (_: Exception) {}
            }

            val list = found.values.toList()
            runOnUiThread {
                renderDiscoveredServers(list)
            }
        }
    }

    private fun renderDiscoveredServers(servers: List<DiscoveredServer>) {
        serversListContainer.removeAllViews()
        if (servers.isEmpty()) {
            tvServersEmpty.visibility = View.VISIBLE
            tvServersEmpty.text = "Серверы не найдены. Убедитесь, что ПК запущен в той же Wi-Fi сети, или нажмите «Вручную»."
            return
        }
        tvServersEmpty.visibility = View.GONE
        for (srv in servers) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_tv_focus_row)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val icon = TextView(this).apply {
                text = "🖥️"
                textSize = 22f
                setPadding(0, 0, dp(12), 0)
            }
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(this).apply {
                text = srv.name
                setTextColor(getColor(R.color.text))
                textSize = 15f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            val sub = TextView(this).apply {
                text = srv.url
                setTextColor(getColor(R.color.green))
                textSize = 12f
            }
            val arrow = TextView(this).apply {
                text = "Подключить →"
                setTextColor(getColor(R.color.accent2))
                textSize = 12f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            info.addView(title)
            info.addView(sub)
            row.addView(icon)
            row.addView(info)
            row.addView(arrow)
            row.setOnClickListener {
                etServerUrl.setText(srv.url)
                manualConnectPanel.visibility = View.GONE
                connectAndLoadLibrary(srv.url)
            }
            serversListContainer.addView(row)
        }
        if (connectScreen.visibility == View.VISIBLE && serversListContainer.childCount > 0) {
            serversListContainer.getChildAt(0).requestFocus()
        }
    }

    private fun connectAndLoadLibrary(url: String, silent: Boolean = false) {
        btnConnect.isEnabled = false
        btnScanQr.isEnabled = false
        if (!silent) setConnectStatus("Подключение к $url …", R.color.muted)
        setStatus(false, "подключение…")

        thread {
            val ok = pingServer(url)
            if (ok) {
                fetchAccountsFromServer(url)
                if (isAccountReady) {
                    registerDeviceOnServer(url)
                }
            }
            runOnUiThread {
                btnConnect.isEnabled = true
                btnScanQr.isEnabled = true
                if (ok) {
                    baseUrl = url
                    prefs.edit().putString("server_url", url).apply()
                    updateProfileUi()
                    setConnectStatus("Подключено: $url", R.color.green)
                    if (isAccountReady) {
                        showScreen(libraryScreen)
                        fetchLibrary(url)
                    } else {
                        openAccountsScreen(fromLibrary = false)
                    }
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
            put("device_type", deviceTypeValue)
            put("nickname", deviceNickname)
            put("account_id", currentAccountId)
        }
        httpPostJson("$url/api/devices/register", body)
    }

    private fun parseAccountProfile(obj: JSONObject): AccountProfile? {
        val id = obj.str("account_id")
        if (id.isEmpty()) return null
        return AccountProfile(
            accountId = id,
            name = obj.str("name").ifEmpty { id },
            login = obj.str("login").ifEmpty { id },
            avatar = obj.str("avatar").ifEmpty { "🎬" },
            avatarColor = safeColor(obj.str("avatar_color")),
            hasPassword = obj.optBoolean("has_password", false),
            isDefault = obj.optBoolean("is_default", false)
        )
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
                val acc = parseAccountProfile(obj) ?: continue
                parsed.add(acc)
            }
            if (parsed.isNotEmpty()) {
                val matched = parsed.firstOrNull { it.accountId == currentAccountId }
                runOnUiThread {
                    knownAccounts = parsed
                    if (matched != null) {
                        currentAccountName = matched.name
                        currentAccountAvatar = matched.avatar
                        currentAccountColor = matched.avatarColor
                        prefs.edit()
                            .putString("account_name", matched.name)
                            .putString("account_avatar", matched.avatar)
                            .putInt("account_color", matched.avatarColor)
                            .apply()
                        updateProfileUi()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun saveAccountOnServer(
        url: String,
        accountId: String?,
        name: String,
        login: String,
        password: String,
        clearPassword: Boolean,
        avatar: String,
        avatarColorHex: String
    ): Pair<AccountProfile?, String?> {
        val body = JSONObject().apply {
            if (!accountId.isNullOrBlank()) put("account_id", accountId)
            put("name", name)
            if (login.isNotEmpty()) put("login", login)
            if (password.isNotEmpty()) put("password", password)
            if (clearPassword) put("clear_password", true)
            put("avatar", avatar)
            put("avatar_color", avatarColorHex)
        }
        val resp = httpPostJsonDetailed("$url/api/accounts", body)
        val raw = resp.second ?: return Pair(null, "Нет ответа от сервера")
        return try {
            val root = JSONObject(raw)
            if (!root.optBoolean("ok", false)) {
                return Pair(null, root.str("error").ifEmpty { "Ошибка сохранения профиля" })
            }
            val accObj = root.optJSONObject("account") ?: return Pair(null, "Пустой ответ сервера")
            val parsed = parseAccountProfile(accObj) ?: return Pair(null, "Некорректные данные профиля")
            Pair(parsed, null)
        } catch (_: Exception) {
            Pair(null, "Ошибка разбора ответа сервера")
        }
    }

    private fun deleteAccountOnServer(url: String, accountId: String): Pair<Boolean, String?> {
        val body = JSONObject().apply {
            put("account_id", accountId)
        }
        val resp = httpPostJsonDetailed("$url/api/accounts/delete", body)
        val raw = resp.second ?: return Pair(false, "Нет ответа от сервера")
        return try {
            val root = JSONObject(raw)
            if (root.optBoolean("ok", false)) {
                Pair(true, null)
            } else {
                Pair(false, root.str("error").ifEmpty { "Не удалось удалить аккаунт" })
            }
        } catch (_: Exception) {
            Pair(false, "Ошибка разбора ответа сервера")
        }
    }

    private fun loginAccountOnServer(
        url: String,
        loginOrId: String,
        password: String
    ): Pair<AccountProfile?, String?> {
        val body = JSONObject().apply {
            put("login", loginOrId)
            put("password", password)
        }
        val resp = httpPostJsonDetailed("$url/api/accounts/login", body)
        val raw = resp.second ?: return Pair(null, "Сервер недоступен")
        return try {
            val root = JSONObject(raw)
            if (!root.optBoolean("ok", false)) {
                return Pair(null, root.str("error").ifEmpty { "Неверный логин или пароль" })
            }
            val accObj = root.optJSONObject("account") ?: return Pair(null, "Профиль не найден")
            val parsed = parseAccountProfile(accObj) ?: return Pair(null, "Ошибка профиля")
            Pair(parsed, null)
        } catch (_: Exception) {
            Pair(null, "Ошибка разбора ответа")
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
        val res = httpPostJsonDetailed(endpoint, payload)
        return if (res.first in 200..299) res.second else null
    }

    private fun httpPostJsonDetailed(endpoint: String, payload: JSONObject): Pair<Int, String?> {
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
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            Pair(code, body)
        } catch (_: Exception) {
            Pair(-1, null)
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

    private fun openGame(item: MediaItem, rawUrl: String, joinRoom: String? = null) {
        stopPlayer()
        currentGameId = item.id
        currentGameTitle = item.title
        val builder = Uri.parse(rawUrl).buildUpon()
            .appendQueryParameter("server", baseUrl)
            .appendQueryParameter("account_id", currentAccountId)
            .appendQueryParameter("nickname", currentAccountName)
            .appendQueryParameter("game_id", item.id)
            .appendQueryParameter("device_id", deviceId)
        if (!joinRoom.isNullOrBlank()) {
            builder.appendQueryParameter("join_room", joinRoom)
        }
        val launchUrl = builder.build().toString()

        currentGameUrl = launchUrl
        showScreen(gameScreen)
        tvGameTitle.text = item.title
        if (!isTvDevice) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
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
        currentGameTitle = ""
        if (!isTvDevice && !isFullscreen) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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
        if (target === libraryScreen && isTvDevice) startTvRemoteReceiver()
        playerScreen.visibility = if (target === playerScreen) View.VISIBLE else View.GONE
        gameScreen.visibility = if (target === gameScreen) View.VISIBLE else View.GONE
        browserScreen.visibility = if (target === browserScreen) View.VISIBLE else View.GONE
        remoteScreen.visibility = if (target === remoteScreen) View.VISIBLE else View.GONE
        accountsScreen.visibility = if (target === accountsScreen) View.VISIBLE else View.GONE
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

    private fun sendPresenceHeartbeat() {
        val url = baseUrl
        if (url.isEmpty() || !isAccountReady || heartbeatInFlight) return
        heartbeatInFlight = true
        val accId = currentAccountId
        val accName = currentAccountName
        val devId = deviceId
        val inGame = gameScreen.visibility == View.VISIBLE && currentGameId.isNotBlank()
        val gameIdSnapshot = currentGameId
        val gameTitleSnapshot = currentGameTitle

        thread {
            try {
                val body = JSONObject().apply {
                    put("account_id", accId)
                    put("device_id", devId)
                    put("nickname", accName)
                    put("device_type", deviceTypeValue)
                    if (inGame) {
                        put("activity", JSONObject().apply {
                            put("game_id", gameIdSnapshot)
                            put("title", gameTitleSnapshot.ifBlank { "Игра" })
                            put("room_code", "")
                        })
                    }
                }
                val raw = httpPostJson("$url/api/game/presence/heartbeat", body) ?: return@thread
                val json = JSONObject(raw)

                val invites = json.optJSONArray("invites")
                if (invites == null || invites.length() == 0) {
                    runOnUiThread {
                        if (activeInviteDialog?.isShowing == true) {
                            activeInviteDialog?.dismiss()
                        }
                        shownInviteId = null
                    }
                } else {
                    val inv = invites.optJSONObject(0)
                    val invId = inv?.optString("invite_id", "") ?: ""
                    if (inv != null && invId.isNotBlank()) {
                        val fromObj = inv.optJSONObject("from")
                        val fromName = fromObj?.optString("name", "Игрок")?.ifBlank { "Игрок" } ?: "Игрок"
                        val gameTitle = inv.optString("title", "Шахматы").ifBlank { "Шахматы" }
                        val expiresIn = inv.optInt("expires_in", 30)

                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            if (shownInviteId == invId && activeInviteDialog?.isShowing == true) return@runOnUiThread
                            activeInviteDialog?.dismiss()
                            shownInviteId = invId
                            activeInviteDialog = AlertDialog.Builder(this)
                                .setTitle("Приглашение в игру")
                                .setMessage("$fromName приглашает вас в игру «$gameTitle» (осталось $expiresIn с).\nПринять и подключиться?")
                                .setCancelable(false)
                                .setPositiveButton("Принять") { _, _ ->
                                    respondToGameInvite(invId, true)
                                }
                                .setNegativeButton("Отклонить") { _, _ ->
                                    respondToGameInvite(invId, false)
                                }
                                .show()
                        }
                    }
                }

                val transfers = json.optJSONArray("transfers")
                if (transfers != null && transfers.length() > 0) {
                    val tr = transfers.optJSONObject(0)
                    val trId = tr?.optString("transfer_id", "") ?: ""
                    if (tr != null && trId.isNotBlank()) {
                        val fromName = tr.optJSONObject("from")?.optString("name", "Участник")?.ifBlank { "Участник" } ?: "Участник"
                        val filename = tr.optString("filename", "file").ifBlank { "file" }
                        val sizeBytes = tr.optLong("size", 0L)
                        val relUrl = tr.optString("url", "")
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            if (shownTransferId == trId && activeTransferDialog?.isShowing == true) return@runOnUiThread
                            activeTransferDialog?.dismiss()
                            shownTransferId = trId
                            val sizeLabel = formatBytes(sizeBytes)
                            val lowerName = filename.lowercase(Locale.ROOT)
                            val isAudioTr = lowerName.endsWith(".mp3") || lowerName.endsWith(".m4a") ||
                                lowerName.endsWith(".aac") || lowerName.endsWith(".ogg") ||
                                lowerName.endsWith(".wav") || lowerName.endsWith(".flac")
                            val isVideoTr = lowerName.endsWith(".mp4") || lowerName.endsWith(".m4v") ||
                                lowerName.endsWith(".mkv") || lowerName.endsWith(".webm") ||
                                lowerName.endsWith(".mov") || lowerName.endsWith(".avi")
                            val builder = AlertDialog.Builder(this)
                                .setTitle("Входящий файл")
                                .setMessage("$fromName отправляет вам файл:\n$filename ($sizeLabel)")
                                .setCancelable(false)
                            if (isVideoTr || isAudioTr) {
                                builder.setPositiveButton(if (isAudioTr) "▶ Слушать" else "▶ Смотреть") { _, _ ->
                                    playTransferredMedia(trId, relUrl, filename, isAudioTr)
                                }
                                builder.setNeutralButton("Скачать") { _, _ ->
                                    acceptAndDownloadTransfer(trId, relUrl, filename)
                                }
                            } else {
                                builder.setPositiveButton("Скачать") { _, _ ->
                                    acceptAndDownloadTransfer(trId, relUrl, filename)
                                }
                            }
                            builder.setNegativeButton("Отклонить") { _, _ ->
                                respondTransfer(trId, false)
                            }
                            activeTransferDialog = builder.show()
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                heartbeatInFlight = false
            }
        }
    }

    private fun respondToGameInvite(inviteId: String, accept: Boolean) {
        val url = baseUrl
        if (url.isEmpty()) return
        val accId = currentAccountId
        thread {
            val body = JSONObject().apply {
                put("account_id", accId)
                put("invite_id", inviteId)
                put("accept", accept)
            }
            val resp = httpPostJsonDetailed("$url/api/game/invites/respond", body)
            runOnUiThread {
                shownInviteId = null
                activeInviteDialog = null
                if (!accept) return@runOnUiThread
                val raw = resp.second
                if (resp.first !in 200..299 || raw.isNullOrBlank()) {
                    val msg = try {
                        JSONObject(raw ?: "{}").optString("error", "Не удалось принять приглашение")
                    } catch (_: Exception) {
                        "Не удалось принять приглашение"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                val join = JSONObject(raw).optJSONObject("join")
                val roomCode = join?.optString("room_code", "") ?: ""
                val targetGameId = join?.optString("game_id", "") ?: ""
                val targetKey = join?.optString("game_key", "") ?: ""
                val targetItem = allItems.firstOrNull {
                    it.kind == KIND_GAME && it.id == targetGameId && !it.gameUrl.isNullOrBlank()
                } ?: allItems.firstOrNull {
                    it.kind == KIND_GAME && !it.gameUrl.isNullOrBlank() &&
                        (it.title.contains("шахмат", ignoreCase = true) ||
                            (targetKey.isNotBlank() && it.id.contains(targetKey, ignoreCase = true)))
                } ?: allItems.firstOrNull {
                    it.kind == KIND_GAME && !it.gameUrl.isNullOrBlank()
                }
                val gameUrl = targetItem?.gameUrl
                if (targetItem != null && !gameUrl.isNullOrBlank() && roomCode.isNotBlank()) {
                    openGame(targetItem, gameUrl, joinRoom = roomCode)
                } else {
                    Toast.makeText(this, "Игра не найдена в медиатеке", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showBurgerMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "📤 Отправить файл")
        popup.menu.add(0, 2, 1, "👤 Аккаунты и устройство")
        popup.menu.add(0, 3, 2, "🔄 Обновить библиотеку")
        popup.menu.add(0, 4, 3, "🔌 Сменить сервер")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> showSendFileSheet()
                2 -> openAccountsScreen(fromLibrary = true)
                3 -> if (baseUrl.isNotEmpty()) {
                    registerDeviceAndSyncAccounts(baseUrl)
                    fetchLibrary(baseUrl)
                }
                4 -> {
                    stopMediaAndGame()
                    updateProfileUi()
                    showScreen(connectScreen)
                }
            }
            true
        }
        popup.show()
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 Б"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f КБ", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f МБ", mb)
        return String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
    }

    private fun showSendFileSheet() {
        val url = baseUrl
        if (url.isEmpty()) {
            Toast.makeText(this, "Сначала подключитесь к серверу", Toast.LENGTH_SHORT).show()
            return
        }
        val dialog = BottomSheetDialog(this)
        val sheet = layoutInflater.inflate(R.layout.bottom_sheet_send_file, null)
        dialog.setContentView(sheet)

        val btnPickFile = sheet.findViewById<TextView>(R.id.btnPickFile)
        val tvSelectedFileInfo = sheet.findViewById<TextView>(R.id.tvSelectedFileInfo)
        val rgRecipients = sheet.findViewById<RadioGroup>(R.id.rgTransferRecipients)
        val cbAddToLibrary = sheet.findViewById<CheckBox>(R.id.cbAddToLibrary)
        val tvUploadProgress = sheet.findViewById<TextView>(R.id.tvUploadProgress)
        val btnConfirmSend = sheet.findViewById<TextView>(R.id.btnConfirmSendFile)

        pendingPickedFileUri = null
        pendingPickedFileName = ""
        pendingPickedFileSize = -1L

        onFilePickedCallback = { _, name, size ->
            val sizeText = if (size > 0L) " (${formatBytes(size)})" else ""
            tvSelectedFileInfo.text = "Выбран: $name$sizeText"
            tvSelectedFileInfo.setTextColor(getColor(R.color.text))
        }

        btnPickFile.setOnClickListener {
            pickFileLauncher.launch(arrayOf("*/*"))
        }

        fun addRecipientOption(id: String, label: String, checked: Boolean) {
            val rb = RadioButton(this).apply {
                text = label
                tag = id
                setTextColor(getColor(R.color.text))
                buttonTintList = ColorStateList.valueOf(getColor(R.color.accent))
                textSize = 14f
                setPadding(dp(4), dp(8), dp(4), dp(8))
            }
            rgRecipients.addView(rb)
            if (checked) rb.isChecked = true
        }

        addRecipientOption("library", "📺 В общую медиатеку (для ТВ и всех)", true)

        thread {
            val addedIds = HashSet<String>()
            try {
                val onlineRaw = httpGet("$url/api/game/presence/accounts?account_id=${Uri.encode(currentAccountId)}")
                if (!onlineRaw.isNullOrBlank()) {
                    val arr = JSONObject(onlineRaw).optJSONArray("accounts")
                    if (arr != null) {
                        runOnUiThread {
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val accId = obj.optString("account_id", "")
                                val name = obj.optString("name", accId)
                                val avatar = obj.optString("avatar", "👤")
                                if (accId.isNotBlank() && addedIds.add(accId)) {
                                    addRecipientOption(accId, "$avatar $name (в сети)", false)
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {}

            runOnUiThread {
                for (acc in knownAccounts) {
                    if (acc.accountId != currentAccountId && addedIds.add(acc.accountId)) {
                        addRecipientOption(acc.accountId, "${acc.avatar} ${acc.name}", false)
                    }
                }
            }
        }

        rgRecipients.setOnCheckedChangeListener { group, checkedId ->
            val rb = group.findViewById<RadioButton>(checkedId)
            val targetId = rb?.tag as? String ?: "library"
            if (targetId == "library") {
                cbAddToLibrary.isChecked = true
                cbAddToLibrary.isEnabled = false
            } else {
                cbAddToLibrary.isEnabled = true
            }
        }
        cbAddToLibrary.isChecked = true
        cbAddToLibrary.isEnabled = false

        var uploading = false
        btnConfirmSend.setOnClickListener {
            if (uploading) return@setOnClickListener
            val fileUri = pendingPickedFileUri
            if (fileUri == null) {
                Toast.makeText(this, "Сначала выберите файл", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val checkedRb = rgRecipients.findViewById<RadioButton>(rgRecipients.checkedRadioButtonId)
            val targetId = checkedRb?.tag as? String ?: "library"
            val addLib = if (targetId == "library" || cbAddToLibrary.isChecked) "1" else "0"

            uploading = true
            btnConfirmSend.isEnabled = false
            btnPickFile.isEnabled = false
            tvUploadProgress.visibility = View.VISIBLE
            tvUploadProgress.text = "Подготовка к отправке…"

            val fileNameSnapshot = pendingPickedFileName.ifBlank { "file.bin" }
            val fileSizeSnapshot = pendingPickedFileSize
            val accIdSnapshot = currentAccountId
            val accNameSnapshot = currentAccountName

            thread {
                var ok = false
                var errMsg = "Ошибка отправки"
                try {
                    val endpoint = "$url/api/transfers/upload" +
                        "?from_account_id=${Uri.encode(accIdSnapshot)}" +
                        "&from_name=${Uri.encode(accNameSnapshot)}" +
                        "&to_account_id=${Uri.encode(targetId)}" +
                        "&filename=${Uri.encode(fileNameSnapshot)}" +
                        "&add_to_library=$addLib"
                    var exactSize = fileSizeSnapshot
                    var tempCacheFile: java.io.File? = null
                    if (exactSize <= 0L) {
                        try {
                            contentResolver.openAssetFileDescriptor(fileUri, "r")?.use { afd ->
                                if (afd.length > 0L) exactSize = afd.length
                            }
                        } catch (_: Exception) {}
                    }
                    if (exactSize <= 0L) {
                        val tmp = java.io.File(cacheDir, "upload_tmp_${System.currentTimeMillis()}.bin")
                        contentResolver.openInputStream(fileUri)?.use { inp ->
                            tmp.outputStream().use { out -> inp.copyTo(out, 65536) }
                        } ?: throw IllegalStateException("Не удалось прочитать файл")
                        exactSize = tmp.length()
                        tempCacheFile = tmp
                    }

                    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 10000
                        readTimeout = 120000
                        setRequestProperty("Content-Type", "application/octet-stream")
                        setFixedLengthStreamingMode(exactSize)
                    }

                    try {
                        val openStream = tempCacheFile?.inputStream() ?: contentResolver.openInputStream(fileUri)
                        openStream?.use { input ->
                            conn.outputStream.use { output ->
                                val buf = ByteArray(65536)
                                var sent = 0L
                                var lastPct = -1
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    output.write(buf, 0, read)
                                    sent += read
                                    if (exactSize > 0L) {
                                        val pct = ((sent * 100) / exactSize).toInt().coerceIn(0, 100)
                                        if (pct != lastPct) {
                                            lastPct = pct
                                            runOnUiThread {
                                                tvUploadProgress.text = "Отправка: $pct% (${formatBytes(sent)} / ${formatBytes(exactSize)})"
                                            }
                                        }
                                    }
                                }
                                output.flush()
                            }
                        } ?: throw IllegalStateException("Не удалось прочитать файл")
                    } finally {
                        tempCacheFile?.delete()
                    }

                    val code = conn.responseCode
                    val respText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() } ?: ""
                    conn.disconnect()
                    if (code in 200..299) {
                        ok = true
                    } else {
                        errMsg = try {
                            JSONObject(respText).optString("error", "Ошибка сервера ($code)")
                        } catch (_: Exception) {
                            "Ошибка сервера ($code)"
                        }
                    }
                } catch (e: Exception) {
                    errMsg = e.message ?: "Ошибка соединения"
                }

                runOnUiThread {
                    uploading = false
                    btnConfirmSend.isEnabled = true
                    btnPickFile.isEnabled = true
                    if (ok) {
                        Toast.makeText(this, "Файл «$fileNameSnapshot» отправлен!", Toast.LENGTH_SHORT).show()
                        if (addLib == "1") {
                            fetchLibrary(url)
                        }
                        dialog.dismiss()
                    } else {
                        tvUploadProgress.text = errMsg
                        Toast.makeText(this, errMsg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        dialog.setOnDismissListener {
            onFilePickedCallback = null
        }
        dialog.show()
    }

    private fun respondTransfer(transferId: String, accept: Boolean) {
        val url = baseUrl
        if (url.isEmpty()) return
        val accId = currentAccountId
        thread {
            val body = JSONObject().apply {
                put("account_id", accId)
                put("transfer_id", transferId)
                put("accept", accept)
            }
            httpPostJsonDetailed("$url/api/transfers/respond", body)
            runOnUiThread {
                shownTransferId = null
                activeTransferDialog = null
            }
        }
    }

    private fun playTransferredMedia(transferId: String, relUrl: String, filename: String, isAudio: Boolean) {
        val url = baseUrl
        if (url.isEmpty() || relUrl.isBlank()) return
        val fullUrl = if (relUrl.startsWith("http")) relUrl else "$url$relUrl"
        respondTransfer(transferId, true)
        val title = filename.substringBeforeLast('.').ifBlank { filename }
        val item = MediaItem(
            id = "tr_$transferId",
            kind = if (isAudio) KIND_AUDIO else KIND_VIDEO,
            title = title,
            desc = "Передано с устройства",
            group = "Загрузки",
            groupColor = getColor(R.color.accent),
            durationSec = 0L,
            thumbUrl = null,
            streamUrl = fullUrl,
            gameUrl = null
        )
        playItem(item, listOf(item))
    }

    private fun acceptAndDownloadTransfer(transferId: String, relUrl: String, filename: String) {
        val url = baseUrl
        if (url.isEmpty() || relUrl.isBlank()) return
        try {
            val fullUrl = if (relUrl.startsWith("http")) relUrl else "$url$relUrl"
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(fullUrl))
                .setTitle(filename)
                .setDescription("Gor Media Center")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            try {
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            } catch (_: Exception) {
                req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, filename)
            }
            dm.enqueue(req)
            Toast.makeText(this, "Загрузка «$filename» началась…", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось скачать: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        respondTransfer(transferId, true)
    }

    private fun applyTvCompactLayout() {
        if (!isTvDevice) return
        libraryHeaderBrand.visibility = View.GONE
        tvViewTitle.visibility = View.GONE
        tvViewSub.visibility = View.GONE
        libraryTopBar.setPadding(dp(14), dp(6), dp(14), dp(6))
        libraryHeaderContainer.setPadding(dp(14), dp(4), dp(14), 0)
        etSearch.setPadding(0, dp(8), 0, dp(8))
        libraryHeaderSpacer.layoutParams = libraryHeaderSpacer.layoutParams.apply {
            height = dp(6)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (playerScreen.visibility == View.VISIBLE) {
            val p = player
            if (p != null) {
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (p.isPlaying) p.pause() else p.play()
                        playerView.showController()
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        val dur = p.duration
                        val target = (p.currentPosition + 10_000L).let {
                            if (dur > 0) it.coerceAtMost(dur) else it
                        }
                        p.seekTo(target)
                        playerView.showController()
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                        playerView.showController()
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        playRelative(1)
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        playRelative(-1)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (!playerBar.hasFocus() && !playerView.isControllerFullyVisible) {
                            if (p.isPlaying) p.pause() else p.play()
                            playerView.showController()
                            return true
                        }
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(heartbeatTicker)
        handler.post(heartbeatTicker)
    }

    override fun onPause() {
        handler.removeCallbacks(heartbeatTicker)
        saveProgress()
        super.onPause()
    }

    override fun onDestroy() {
        activeInviteDialog?.dismiss()
        activeInviteDialog = null
        activeTransferDialog?.dismiss()
        activeTransferDialog = null
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        gameWebView.destroy()
        browserWebView.destroy()
        remoteWsClient?.close()
        tvReceiverWs?.close()
        super.onDestroy()
    }
}
