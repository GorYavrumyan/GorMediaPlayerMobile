package com.goryavrumyan.mediaplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var connectScreen: ScrollView
    private lateinit var libraryScreen: LinearLayout
    private lateinit var playerScreen: LinearLayout
    private lateinit var gameScreen: LinearLayout

    private lateinit var etServerUrl: EditText
    private lateinit var tvConnectStatus: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnScanQr: Button

    private lateinit var etSearch: EditText
    private lateinit var tabVideo: TextView
    private lateinit var tabAudio: TextView
    private lateinit var tabGames: TextView
    private lateinit var groupsContainer: LinearLayout
    private lateinit var tvEmptyHint: TextView
    private lateinit var rvMedia: RecyclerView
    private lateinit var btnRefresh: Button
    private lateinit var btnServerSettings: Button

    private lateinit var playerView: PlayerView
    private lateinit var tvPlayerTitle: TextView
    private lateinit var audioArtworkBox: LinearLayout
    private lateinit var ivAudioThumb: ImageView
    private lateinit var tvAudioSubtitle: TextView
    private lateinit var btnBackFromPlayer: Button
    private lateinit var btnPrevTrack: Button
    private lateinit var btnNextTrack: Button

    private lateinit var gameWebView: WebView
    private lateinit var tvGameTitle: TextView
    private lateinit var btnBackFromGame: Button

    private var player: ExoPlayer? = null
    private lateinit var adapter: MediaAdapter

    private var baseUrl: String = ""
    private var allItems: List<MediaItem> = emptyList()
    private var currentKind: String = "video"
    private var currentGroup: String = "Все"
    private var playlist: List<MediaItem> = emptyList()
    private var currentPlaylistIndex: Int = -1

    private val prefs by lazy {
        getSharedPreferences("gor_media_prefs", Context.MODE_PRIVATE)
    }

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupRecycler()
        setupPlayer()
        setupGameWebView()
        setupListeners()
        setupBackHandler()

        val savedUrl = prefs.getString("server_url", "") ?: ""
        if (savedUrl.isNotEmpty()) {
            etServerUrl.setText(savedUrl)
            connectAndLoadLibrary(savedUrl, silent = true)
        }
    }

    private fun bindViews() {
        connectScreen = findViewById(R.id.connectScreen)
        libraryScreen = findViewById(R.id.libraryScreen)
        playerScreen = findViewById(R.id.playerScreen)
        gameScreen = findViewById(R.id.gameScreen)

        etServerUrl = findViewById(R.id.etServerUrl)
        tvConnectStatus = findViewById(R.id.tvConnectStatus)
        btnConnect = findViewById(R.id.btnConnect)
        btnScanQr = findViewById(R.id.btnScanQr)

        etSearch = findViewById(R.id.etSearch)
        tabVideo = findViewById(R.id.tabVideo)
        tabAudio = findViewById(R.id.tabAudio)
        tabGames = findViewById(R.id.tabGames)
        groupsContainer = findViewById(R.id.groupsContainer)
        tvEmptyHint = findViewById(R.id.tvEmptyHint)
        rvMedia = findViewById(R.id.rvMedia)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnServerSettings = findViewById(R.id.btnServerSettings)

        playerView = findViewById(R.id.playerView)
        tvPlayerTitle = findViewById(R.id.tvPlayerTitle)
        audioArtworkBox = findViewById(R.id.audioArtworkBox)
        ivAudioThumb = findViewById(R.id.ivAudioThumb)
        tvAudioSubtitle = findViewById(R.id.tvAudioSubtitle)
        btnBackFromPlayer = findViewById(R.id.btnBackFromPlayer)
        btnPrevTrack = findViewById(R.id.btnPrevTrack)
        btnNextTrack = findViewById(R.id.btnNextTrack)

        gameWebView = findViewById(R.id.gameWebView)
        tvGameTitle = findViewById(R.id.tvGameTitle)
        btnBackFromGame = findViewById(R.id.btnBackFromGame)
    }

    private fun setupRecycler() {
        adapter = MediaAdapter { item -> openItem(item) }
        rvMedia.layoutManager = GridLayoutManager(this, 2)
        rvMedia.adapter = adapter
    }

    private fun setupPlayer() {
        player = ExoPlayer.Builder(this).build().also { exo ->
            playerView.player = exo
            playerView.useController = true
            playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            exo.addListener(object : Player.Listener {
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    Toast.makeText(
                        this@MainActivity,
                        "Ошибка воспроизведения: ${error.errorCodeName}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupGameWebView() {
        gameWebView.setBackgroundColor(Color.BLACK)
        gameWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
    }

    private fun setupListeners() {
        btnConnect.setOnClickListener {
            val raw = etServerUrl.text.toString().trim()
            if (raw.isEmpty()) {
                setConnectStatus("Введите адрес сервера, например http://192.168.1.10:8080", "#F87171")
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

        tabVideo.setOnClickListener { switchKind("video") }
        tabAudio.setOnClickListener { switchKind("audio") }
        tabGames.setOnClickListener { switchKind("game") }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderFilteredItems()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnRefresh.setOnClickListener {
            if (baseUrl.isNotEmpty()) {
                fetchLibrary(baseUrl)
            }
        }

        btnServerSettings.setOnClickListener {
            stopMediaAndGame()
            showScreen(connectScreen)
        }

        btnBackFromPlayer.setOnClickListener {
            stopPlayer()
            showScreen(libraryScreen)
        }

        btnPrevTrack.setOnClickListener {
            if (playlist.isNotEmpty() && currentPlaylistIndex > 0) {
                playMediaItem(playlist[currentPlaylistIndex - 1], playlist, currentPlaylistIndex - 1)
            }
        }

        btnNextTrack.setOnClickListener {
            if (playlist.isNotEmpty() && currentPlaylistIndex < playlist.size - 1) {
                playMediaItem(playlist[currentPlaylistIndex + 1], playlist, currentPlaylistIndex + 1)
            }
        }

        btnBackFromGame.setOnClickListener {
            stopGame()
            showScreen(libraryScreen)
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    gameScreen.visibility == View.VISIBLE -> {
                        stopGame()
                        showScreen(libraryScreen)
                    }
                    playerScreen.visibility == View.VISIBLE -> {
                        stopPlayer()
                        showScreen(libraryScreen)
                    }
                    libraryScreen.visibility == View.VISIBLE -> {
                        showScreen(connectScreen)
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun connectAndLoadLibrary(url: String, silent: Boolean = false) {
        btnConnect.isEnabled = false
        btnScanQr.isEnabled = false
        if (!silent) {
            setConnectStatus("Подключение к $url ...", "#9CA3AF")
        }

        thread {
            val ok = pingServer(url)
            runOnUiThread {
                btnConnect.isEnabled = true
                btnScanQr.isEnabled = true
                if (ok) {
                    baseUrl = url
                    prefs.edit().putString("server_url", url).apply()
                    setConnectStatus("Подключено: $url", "#10B981")
                    showScreen(libraryScreen)
                    fetchLibrary(url)
                } else {
                    showScreen(connectScreen)
                    setConnectStatus(
                        "Сервер недоступен по адресу $url. Проверьте Wi-Fi и работу Gor Media Center.",
                        "#F87171"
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

    private fun fetchLibrary(url: String) {
        thread {
            try {
                val conn = (URL("$url/api/library").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val parsed = parseLibraryJson(url, text)
                runOnUiThread {
                    allItems = parsed
                    rebuildGroupChips()
                    renderFilteredItems()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Не удалось загрузить библиотеку", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun parseLibraryJson(base: String, rawJson: String): List<MediaItem> {
        val root = JSONObject(rawJson)
        val arr: JSONArray = when {
            root.has("items") -> root.getJSONArray("items")
            root.has("media") -> root.getJSONArray("media")
            else -> JSONArray()
        }
        val result = ArrayList<MediaItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "item_$i")
            val kind = obj.optString("kind", "video").lowercase()
            val title = obj.optString("title", "Без названия")
            val desc = obj.optString("desc", "")
            val group = obj.optString("group", "")
            val duration = obj.optString("duration", "")

            val thumb = resolveUrl(base, obj.optString("thumb", obj.optString("thumb_url", "")))
            val stream = resolveUrl(base, obj.optString("stream", obj.optString("stream_url", "")))
            val game = resolveUrl(
                base,
                obj.optString("game", obj.optString("game_url", if (kind == "game") "/games/$id/" else ""))
            )

            result.add(
                MediaItem(
                    id = id,
                    kind = kind,
                    title = title,
                    desc = desc,
                    group = group,
                    duration = duration,
                    thumbUrl = thumb,
                    streamUrl = stream,
                    gameUrl = game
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

    private fun switchKind(kind: String) {
        currentKind = kind
        currentGroup = "Все"
        updateTabStyles()
        rebuildGroupChips()
        renderFilteredItems()
    }

    private fun updateTabStyles() {
        val tabs = mapOf(
            "video" to tabVideo,
            "audio" to tabAudio,
            "game" to tabGames
        )
        for ((k, view) in tabs) {
            if (k == currentKind) {
                view.setBackgroundResource(R.drawable.bg_chip_active)
                view.setTextColor(Color.WHITE)
            } else {
                view.setBackgroundResource(R.drawable.bg_chip_idle)
                view.setTextColor(Color.parseColor("#9CA3AF"))
            }
        }
    }

    private fun rebuildGroupChips() {
        groupsContainer.removeAllViews()
        val groups = LinkedHashSet<String>()
        groups.add("Все")
        for (item in allItems) {
            if (item.kind == currentKind && item.group.isNotBlank()) {
                groups.add(item.group)
            }
        }

        for (groupName in groups) {
            val chip = TextView(this).apply {
                text = groupName
                textSize = 12f
                setPadding(30, 14, 30, 14)
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.marginEnd = 14
                layoutParams = params

                if (groupName == currentGroup) {
                    setBackgroundResource(R.drawable.bg_chip_active)
                    setTextColor(Color.WHITE)
                } else {
                    setBackgroundResource(R.drawable.bg_chip_idle)
                    setTextColor(Color.parseColor("#9CA3AF"))
                }

                setOnClickListener {
                    currentGroup = groupName
                    rebuildGroupChips()
                    renderFilteredItems()
                }
            }
            groupsContainer.addView(chip)
        }
    }

    private fun renderFilteredItems() {
        val query = etSearch.text.toString().trim().lowercase()
        val filtered = allItems.filter { item ->
            val matchesKind = item.kind == currentKind
            val matchesGroup = currentGroup == "Все" || item.group.equals(currentGroup, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.group.lowercase().contains(query) ||
                item.desc.lowercase().contains(query)
            matchesKind && matchesGroup && matchesQuery
        }

        adapter.submitList(filtered)
        tvEmptyHint.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openItem(item: MediaItem) {
        if (item.kind == "game") {
            val targetGameUrl = item.gameUrl ?: "$baseUrl/games/${item.id}/"
            openGame(item.title, targetGameUrl)
            return
        }

        val stream = item.streamUrl
        if (stream.isNullOrBlank()) {
            Toast.makeText(this, "Нет ссылки потока для ${item.title}", Toast.LENGTH_SHORT).show()
            return
        }

        val currentFiltered = allItems.filter { it.kind == item.kind }
        val index = currentFiltered.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
        playMediaItem(item, currentFiltered, index)
    }

    private fun playMediaItem(item: MediaItem, list: List<MediaItem>, index: Int) {
        val stream = item.streamUrl ?: return
        playlist = list
        currentPlaylistIndex = index

        stopGame()
        showScreen(playerScreen)
        tvPlayerTitle.text = item.title

        val isAudio = item.kind == "audio"
        if (isAudio) {
            playerView.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                140
            )
            audioArtworkBox.visibility = View.VISIBLE
            tvAudioSubtitle.text = if (item.group.isNotBlank()) item.group else "Аудиодорожка"
            loadImageInto(item.thumbUrl, ivAudioThumb)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            playerView.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                620
            )
            audioArtworkBox.visibility = View.GONE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        player?.apply {
            setMediaItem(ExoMediaItem.fromUri(stream))
            prepare()
            playWhenReady = true
        }
    }

    private fun openGame(title: String, url: String) {
        stopPlayer()
        showScreen(gameScreen)
        tvGameTitle.text = title
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        gameWebView.loadUrl(url)
    }

    private fun stopPlayer() {
        player?.stop()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stopGame() {
        gameWebView.loadUrl("about:blank")
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stopMediaAndGame() {
        stopPlayer()
        stopGame()
    }

    private fun showScreen(target: View) {
        connectScreen.visibility = if (target === connectScreen) View.VISIBLE else View.GONE
        libraryScreen.visibility = if (target === libraryScreen) View.VISIBLE else View.GONE
        playerScreen.visibility = if (target === playerScreen) View.VISIBLE else View.GONE
        gameScreen.visibility = if (target === gameScreen) View.VISIBLE else View.GONE
    }

    private fun loadImageInto(urlStr: String?, target: ImageView) {
        target.setImageBitmap(null)
        if (urlStr.isNullOrBlank()) return
        thread {
            try {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                }
                conn.inputStream.use { input ->
                    val bmp: Bitmap? = BitmapFactory.decodeStream(input)
                    if (bmp != null) {
                        runOnUiThread { target.setImageBitmap(bmp) }
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun setConnectStatus(msg: String, colorHex: String) {
        tvConnectStatus.text = msg
        tvConnectStatus.setTextColor(Color.parseColor(colorHex))
    }

    private fun normalizeUrl(raw: String): String {
        var url = raw.trim().trimEnd('/')
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://$url"
        }
        return url
    }

    override fun onDestroy() {
        player?.release()
        player = null
        gameWebView.destroy()
        super.onDestroy()
    }
}
