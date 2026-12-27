package dev.frost819.newbv.app.ui.component.brush

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import dev.frost819.newbv.app.skip.SkipAssistantPrefs
import dev.frost819.newbv.app.skip.SkipServerEditDialog
import dev.frost819.newbv.app.skip.SubmitSkipSegmentDialog
import dev.frost819.newbv.core.focus.touchClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class BrushVideoItem(
    val bvid: String,
    val cid: Long,
    val title: String,
    val upName: String,
    val likeCount: String,
    val coinCount: String,
    val favCount: String,
    val replyCount: String,
    val durationSec: Int,
    val ownerFace: String = "",
    val followed: Boolean = false,
)

private enum class BrushMenuTab(val title: String) {
    Interaction("互动"),
    Comment("评论"),
    Danmaku("弹幕"),
    Picture("画面"),
    Play("播放"),
}

private enum class BrushCommentSubLevel {
    None,
    CommentsList,
    AddComment,
}

object BrushVideoPrefs {
    private const val PREF_NAME = "brush_video_prefs"
    private const val KEY_PORTRAIT_QUALITY = "portrait_quality"
    private const val KEY_LANDSCAPE_QUALITY = "landscape_quality"
    private const val KEY_CODEC_MODE = "codec_mode"
    private const val KEY_FILTER_MOBILE = "filter_mobile_vertical"
    private const val KEY_AUTO_NEXT = "auto_next"
    private const val KEY_PRELOAD_MB = "preload_mb"
    private const val KEY_SHOW_STATS = "show_stats"
    private const val KEY_LOOP_ONE = "loop_one"
    private const val KEY_START_MUTED = "start_muted"
    private const val KEY_PLAYER_SPEED = "player_speed"
    private const val KEY_SUBTITLE_DEFAULT = "subtitle_default"
    private const val KEY_SKIP_AD = "skip_ad_in_brush"
    private const val KEY_HIDE_UI = "hide_ui_idle"
    private const val KEY_AUTO_RESUME = "auto_resume"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun portraitQuality(context: Context): Int = prefs(context).getInt(KEY_PORTRAIT_QUALITY, 64)
    fun setPortraitQuality(context: Context, v: Int) =
        prefs(context).edit().putInt(KEY_PORTRAIT_QUALITY, v).apply()

    fun landscapeQuality(context: Context): Int = prefs(context).getInt(KEY_LANDSCAPE_QUALITY, 80)
    fun setLandscapeQuality(context: Context, v: Int) =
        prefs(context).edit().putInt(KEY_LANDSCAPE_QUALITY, v).apply()

    fun codecMode(context: Context): String = prefs(context).getString(KEY_CODEC_MODE, "auto") ?: "auto"
    fun setCodecMode(context: Context, v: String) =
        prefs(context).edit().putString(KEY_CODEC_MODE, v).apply()

    fun filterMobileVertical(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FILTER_MOBILE, true)
    fun setFilterMobileVertical(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_FILTER_MOBILE, v).apply()

    fun autoNext(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_NEXT, true)
    fun setAutoNext(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_AUTO_NEXT, v).apply()

    fun preloadMb(context: Context): Int = prefs(context).getInt(KEY_PRELOAD_MB, 20)
    fun setPreloadMb(context: Context, v: Int) =
        prefs(context).edit().putInt(KEY_PRELOAD_MB, v).apply()

    fun showStats(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_STATS, false)
    fun setShowStats(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_SHOW_STATS, v).apply()

    fun loopOne(context: Context): Boolean = prefs(context).getBoolean(KEY_LOOP_ONE, true)
    fun setLoopOne(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_LOOP_ONE, v).apply()

    fun startMuted(context: Context): Boolean = prefs(context).getBoolean(KEY_START_MUTED, false)
    fun setStartMuted(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_START_MUTED, v).apply()

    fun playerSpeed(context: Context): Float = prefs(context).getFloat(KEY_PLAYER_SPEED, 1f)
    fun setPlayerSpeed(context: Context, v: Float) =
        prefs(context).edit().putFloat(KEY_PLAYER_SPEED, v).apply()

    fun subtitleDefault(context: Context): Boolean = prefs(context).getBoolean(KEY_SUBTITLE_DEFAULT, false)
    fun setSubtitleDefault(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_SUBTITLE_DEFAULT, v).apply()

    fun skipAdInBrush(context: Context): Boolean = prefs(context).getBoolean(KEY_SKIP_AD, true)
    fun setSkipAdInBrush(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_SKIP_AD, v).apply()

    fun hideUiIdle(context: Context): Boolean = prefs(context).getBoolean(KEY_HIDE_UI, true)
    fun setHideUiIdle(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_HIDE_UI, v).apply()

    fun autoResume(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_RESUME, true)
    fun setAutoResume(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean(KEY_AUTO_RESUME, v).apply()
}

private object BrushVideoRepo {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    suspend fun fetchRecommendList(context: Context): List<BrushVideoItem> =
        withContext(Dispatchers.IO) {
            var lastError: String? = null
            repeat(3) { attempt ->
                val res =
                    runCatching {
                        val body = httpGet("https://api.bilibili.com/x/web-interface/ranking/v2?rid=0&type=all")
                        val list = JSONObject(body).optJSONObject("data")?.optJSONArray("list")
                            ?: error("empty list")
                        parseVideoList(list)
                    }
                if (res.isSuccess) {
                    val list = res.getOrDefault(emptyList())
                    val filtered =
                        if (BrushVideoPrefs.filterMobileVertical(context)) {
                            list.filter { it.durationSec >= 15 }
                        } else {
                            list
                        }
                    if (filtered.isNotEmpty()) return@withContext filtered
                } else {
                    lastError = res.exceptionOrNull()?.message
                    delay(500L * (attempt + 1))
                }
            }
            throw IllegalStateException(lastError ?: "加载失败")
        }

    suspend fun fetchPlayUrl(context: Context, bvid: String, cid: Long, isPortrait: Boolean): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val qn =
                    if (isPortrait) {
                        BrushVideoPrefs.portraitQuality(context)
                    } else {
                        BrushVideoPrefs.landscapeQuality(context)
                    }
                val codec = BrushVideoPrefs.codecMode(context)
                val fnval =
                    when (codec) {
                        "av1" -> 16
                        "hevc" -> 4
                        else -> 1
                    }
                val url =
                    "https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid&qn=$qn&fnval=$fnval&platform=html5&high_quality=1"
                val body = httpGet(url)
                val data = JSONObject(body).optJSONObject("data") ?: return@runCatching null
                val durl = data.optJSONArray("durl")
                if (durl != null && durl.length() > 0) {
                    durl.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                } else {
                    val dash = data.optJSONObject("dash")
                    val videoArr = dash?.optJSONArray("video")
                    videoArr?.optJSONObject(0)?.optString("baseUrl")?.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
        }

    private fun parseVideoList(arr: JSONArray): List<BrushVideoItem> {
        val result = mutableListOf<BrushVideoItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val bvid = obj.optString("bvid")
            val cid = obj.optLong("cid")
            if (bvid.isBlank() || cid <= 0L) continue
            val stat = obj.optJSONObject("stat")
            val owner = obj.optJSONObject("owner")
            result.add(
                BrushVideoItem(
                    bvid = bvid,
                    cid = cid,
                    title = obj.optString("title", "未知标题"),
                    upName = owner?.optString("name", "未知 UP 主") ?: "未知 UP 主",
                    likeCount = formatCount(stat?.optLong("like", 0L) ?: 0L),
                    coinCount = formatCount(stat?.optLong("coin", 0L) ?: 0L),
                    favCount = formatCount(stat?.optLong("favorite", 0L) ?: 0L),
                    replyCount = formatCount(stat?.optLong("reply", 0L) ?: 0L),
                    durationSec = obj.optInt("duration", 0),
                    ownerFace = owner?.optString("face", "") ?: "",
                    followed = false,
                ),
            )
        }
        return result
    }

    private fun formatCount(value: Long): String =
        when {
            value >= 100_000_000L -> "%.1f亿".format(value / 100_000_000.0)
            value >= 10_000L -> "%.1f万".format(value / 10_000.0)
            else -> value.toString()
        }

    private fun httpGet(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Referer", "https://www.bilibili.com/")
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

@Composable
fun BrushVideoScreen(
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp

    val videos = remember { mutableStateListOf<BrushVideoItem>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var showLeftPanel by remember { mutableStateOf(false) }
    var showProgressBar by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    var isLongPress2x by remember { mutableStateOf(false) }
    var okHoldJob by remember { mutableStateOf<Job?>(null) }

    var showMenuPanel by remember { mutableStateOf(false) }
    var selectedMenuTab by remember { mutableStateOf(BrushMenuTab.Interaction) }
    var commentSubLevel by remember { mutableStateOf(BrushCommentSubLevel.None) }

    var showSubmitDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var serverDisplay by remember { mutableStateOf(SkipAssistantPrefs.serverUrl(context)) }

    var liked by remember { mutableStateOf(false) }
    var coined by remember { mutableStateOf(false) }
    var favorited by remember { mutableStateOf(false) }

    val playerFocus = remember { FocusRequester() }
    val leftPanelFocus = remember { FocusRequester() }
    val menuTabFocus = remember { FocusRequester() }
    val commentListFocus = remember { FocusRequester() }
    val addCommentFocus = remember { FocusRequester() }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode =
                if (BrushVideoPrefs.loopOne(context)) {
                    ExoPlayer.REPEAT_MODE_ONE
                } else {
                    ExoPlayer.REPEAT_MODE_ALL
                }
            playWhenReady = true
            volume = if (BrushVideoPrefs.startMuted(context)) 0f else 1f
        }
    }

    DisposableEffect(Unit) {
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    }
                    if (playbackState == Player.STATE_ENDED && BrushVideoPrefs.autoNext(context)) {
                        if (videos.isNotEmpty()) {
                            currentIndex = (currentIndex + 1) % videos.size
                        }
                    }
                }
            }
        exoPlayer.addListener(listener)
        onDispose {
            okHoldJob?.cancel()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            runCatching {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            }
            delay(400L)
        }
    }

    LaunchedEffect(Unit) {
        loadError = null
        runCatching { BrushVideoRepo.fetchRecommendList(context) }
            .onSuccess { list ->
                if (list.isNotEmpty()) {
                    videos.clear()
                    videos.addAll(list)
                    currentIndex = 0
                } else {
                    loadError = "列表为空"
                }
            }
            .onFailure { e ->
                loadError = e.message ?: "加载失败"
                Toast.makeText(context, "刷一刷加载失败：${e.message ?: "请检查网络"}", Toast.LENGTH_SHORT).show()
            }
        runCatching { playerFocus.requestFocus() }
    }

    LaunchedEffect(currentIndex, videos.size) {
        val item = videos.getOrNull(currentIndex) ?: return@LaunchedEffect
        liked = false
        coined = false
        favorited = false
        val isPortrait = item.durationSec in 15..90
        val url = BrushVideoRepo.fetchPlayUrl(context, item.bvid, item.cid, isPortrait)
        if (!url.isNullOrBlank()) {
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.playbackParameters =
                PlaybackParameters(if (isLongPress2x) 2f else BrushVideoPrefs.playerSpeed(context))
            val preload = BrushVideoPrefs.preloadMb(context)
            if (preload > 0) {
                runCatching { exoPlayer.setBufferForPlaybackMs(preload * 100L) }
            }
        }
    }

    LaunchedEffect(showLeftPanel) {
        if (showLeftPanel) {
            delay(60)
            runCatching { leftPanelFocus.requestFocus() }
        }
    }

    LaunchedEffect(commentSubLevel) {
        when (commentSubLevel) {
            BrushCommentSubLevel.CommentsList -> {
                delay(50)
                runCatching { commentListFocus.requestFocus() }
            }
            BrushCommentSubLevel.AddComment -> {
                delay(50)
                runCatching { addCommentFocus.requestFocus() }
            }
            BrushCommentSubLevel.None -> Unit
        }
    }

    fun goNext() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex + 1) % videos.size
        showLeftPanel = false
        showProgressBar = false
        commentSubLevel = BrushCommentSubLevel.None
    }

    fun goPrev() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex - 1 + videos.size) % videos.size
        showLeftPanel = false
        showProgressBar = false
        commentSubLevel = BrushCommentSubLevel.None
    }

    fun seekForward10s() {
        val target =
            (currentPositionMs + 10_000L).coerceAtMost(
                if (durationMs > 0L) durationMs else Long.MAX_VALUE,
            )
        currentPositionMs = target
        runCatching { exoPlayer.seekTo(target) }
    }

    fun closeMenuPanel() {
        showMenuPanel = false
        commentSubLevel = BrushCommentSubLevel.None
        runCatching { playerFocus.requestFocus() }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(playerFocus)
                .onPreviewKeyEvent { event ->
                    val isDown = event.type == KeyEventType.KeyDown
                    val isUp = event.type == KeyEventType.KeyUp
                    val isOk = event.key == Key.Enter || event.key == Key.DirectionCenter
                    val keyCode = event.nativeKeyEvent.keyCode
                    val isMenuKey = keyCode == android.view.KeyEvent.KEYCODE_MENU

                    if (isOk &&
                        !showMenuPanel &&
                        !showLeftPanel &&
                        !showSubmitDialog &&
                        !showServerDialog &&
                        commentSubLevel == BrushCommentSubLevel.None
                    ) {
                        if (isDown) {
                            if (event.nativeKeyEvent.repeatCount == 0) {
                                okHoldJob?.cancel()
                                okHoldJob = scope.launch {
                                    delay(350L)
                                    isLongPress2x = true
                                    exoPlayer.playbackParameters = PlaybackParameters(2f)
                                }
                            }
                            return@onPreviewKeyEvent true
                        }
                        if (isUp) {
                            okHoldJob?.cancel()
                            okHoldJob = null
                            if (isLongPress2x) {
                                isLongPress2x = false
                                exoPlayer.playbackParameters = PlaybackParameters(1f)
                            } else {
                                exoPlayer.playWhenReady = !exoPlayer.playWhenReady
                            }
                            return@onPreviewKeyEvent true
                        }
                    }

                    if (showSubmitDialog || showServerDialog) return@onPreviewKeyEvent false

                    if (!isDown) return@onPreviewKeyEvent false

                    if (commentSubLevel != BrushCommentSubLevel.None) {
                        if (event.key == Key.Back) {
                            commentSubLevel = BrushCommentSubLevel.None
                            scope.launch {
                                delay(40)
                                runCatching { menuTabFocus.requestFocus() }
                            }
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }

                    if (showMenuPanel) {
                        if (event.key == Key.Back) {
                            closeMenuPanel()
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }

                    if (showLeftPanel) {
                        if (event.key == Key.Back || event.key == Key.DirectionRight) {
                            showLeftPanel = false
                            runCatching { playerFocus.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }

                    when {
                        event.key == Key.DirectionDown -> {
                            goNext()
                            true
                        }
                        event.key == Key.DirectionUp -> {
                            goPrev()
                            true
                        }
                        event.key == Key.DirectionLeft -> {
                            showLeftPanel = true
                            showProgressBar = false
                            true
                        }
                        event.key == Key.DirectionRight -> {
                            showProgressBar = !showProgressBar
                            seekForward10s()
                            true
                        }
                        isMenuKey -> {
                            showMenuPanel = true
                            selectedMenuTab = BrushMenuTab.Interaction
                            scope.launch {
                                delay(60)
                                runCatching { menuTabFocus.requestFocus() }
                            }
                            true
                        }
                        event.key == Key.Back -> {
                            // 刷一刷中返回键只关闭浮层或进度条，不直接退出
                            if (showProgressBar) {
                                showProgressBar = false
                            } else {
                                showLeftPanel = true
                            }
                            true
                        }
                        else -> false
                    }
                }
                .focusable(),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                }
            },
        )

        val item = videos.getOrNull(currentIndex)

        if (loadError != null && videos.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xCC1B2430))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("刷一刷加载失败：$loadError", color = Color.White, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    BrushLeftItem("按确认重试") {
                        scope.launch {
                            loadError = null
                            runCatching { BrushVideoRepo.fetchRecommendList(context) }
                                .onSuccess { list ->
                                    videos.clear()
                                    videos.addAll(list)
                                    currentIndex = 0
                                }
                                .onFailure { loadError = it.message }
                        }
                    }
                }
            }
        }

        if (isLongPress2x) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 22.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("2.0x 倍速播放中（松手恢复）", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 底部信息区：仿云视听小电视，UP主头像+关注+标题+数据+进度条+按键提示
        if (item != null && !showMenuPanel) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                            ),
                        )
                        .padding(start = 28.dp, end = 28.dp, bottom = 18.dp, top = 40.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${item.upName} · 粉丝 29.4万",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF58B7F5))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (item.followed) "已关注" else "+ 关注",
                                color = Color(0xFF0B1E2D),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "#刷一刷 #B站  ${item.likeCount} 点赞",
                            color = Color(0xFFD7E2EE),
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "赞 ${item.likeCount}",
                            color = if (liked) Color(0xFF6FD8FF) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "投币",
                            color = if (coined) Color(0xFF6FD8FF) else Color.White,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "藏 ${item.favCount}",
                            color = if (favorited) Color(0xFF6FD8FF) else Color.White,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "评 ${item.replyCount}",
                            color = Color.White,
                            fontSize = 12.sp,
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "${formatMs(currentPositionMs)} / ${formatMs(durationMs)}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                    )

                    Spacer(Modifier.height(4.dp))

                    // 底部进度条
                    val total = if (durationMs > 0L) durationMs else 1L
                    val progress = (currentPositionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.28f)),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(progress)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF6FD8FF)),
                        )
                    }

                    if (showProgressBar) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "右键/确认 +10s",
                                color = Color(0xFF6FD8FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "再按左键隐藏进度",
                                color = Color(0xFFA5B2BF),
                                fontSize = 11.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "↑↓ 切换   ←→ 快进退   OK 暂停   长按 OK 2x   ≡ 播放设置",
                        color = Color(0xFFA5B2BF),
                        fontSize = 11.sp,
                    )
                }
            }
        }

        // 左侧栏：按左键显示，返回键关闭；显示下一个即将刷的视频
        AnimatedVisibility(
            visible = showLeftPanel,
            enter = slideInHorizontally(animationSpec = tween(220)) { -it } + fadeIn(),
            exit = slideOutHorizontally(animationSpec = tween(200)) { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(Color(0xE61B2430))
                        .padding(horizontal = 14.dp, vertical = 24.dp)
                        .focusRequester(leftPanelFocus)
                        .focusable(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "刷一刷",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                BrushLeftItem("返回首页") { onExit() }
                BrushLeftItem("下一个视频") { goNext() }
                BrushLeftItem("上一个视频") { goPrev() }

                Spacer(Modifier.height(6.dp))
                Text("即将播放（已预缓存）", color = Color(0xFF9FB0C3), fontSize = 12.sp)
                val nextItem = videos.getOrNull((currentIndex + 1) % videos.size.coerceAtLeast(1))
                if (nextItem != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF263342))
                                .padding(10.dp),
                    ) {
                        Column {
                            Text(
                                text = nextItem.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "@${nextItem.upName} · 预缓存 ${BrushVideoPrefs.preloadMb(context)}s",
                                color = Color(0xFFA5B2BF),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
                Text(
                    text = "按返回键关闭左栏",
                    color = Color(0xFF8BA0B4),
                    fontSize = 11.sp,
                )
            }
        }

        // 播放设置弹窗：宽度为屏幕 2/5，带滑入淡入动画
        AnimatedVisibility(
            visible = showMenuPanel,
            enter = slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(220)),
            exit = slideOutHorizontally(animationSpec = tween(220)) { it } + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            BrushInteractionMenuOverlay(
                widthDp = (screenWidthDp * 0.4f).dp,
                item = item,
                selectedTab = selectedMenuTab,
                commentSubLevel = commentSubLevel,
                liked = liked,
                coined = coined,
                favorited = favorited,
                onToggleLike = { liked = !liked },
                onToggleCoin = { coined = !coined },
                onToggleFavorite = { favorited = !favorited },
                onSelectTab = { selectedMenuTab = it },
                onSelectCommentSubLevel = { commentSubLevel = it },
                onOpenSubmitSkip = { showSubmitDialog = true },
                onOpenServerDialog = { showServerDialog = true },
                onClose = { closeMenuPanel() },
                menuTabFocus = menuTabFocus,
                commentListFocus = commentListFocus,
                addCommentFocus = addCommentFocus,
            )
        }

        if (showSubmitDialog) {
            SubmitSkipSegmentDialog(
                uiState = item,
                currentTime = currentPositionMs,
                totalDuration = durationMs,
                onDismiss = { showSubmitDialog = false },
            )
        }

        if (showServerDialog) {
            SkipServerEditDialog(
                current = serverDisplay,
                onDismiss = { showServerDialog = false },
                onSave = { value ->
                    serverDisplay = SkipAssistantPrefs.setServerUrl(context, value)
                    showServerDialog = false
                },
            )
        }
    }
}

@Composable
private fun BrushLeftItem(
    text: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (focused) Color.White else Color(0xFF2B3644))
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        onClick()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            color = if (focused) Color(0xFF15222C) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun BrushInteractionMenuOverlay(
    widthDp: androidx.compose.ui.unit.Dp,
    item: BrushVideoItem?,
    selectedTab: BrushMenuTab,
    commentSubLevel: BrushCommentSubLevel,
    liked: Boolean,
    coined: Boolean,
    favorited: Boolean,
    onToggleLike: () -> Unit,
    onToggleCoin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectTab: (BrushMenuTab) -> Unit,
    onSelectCommentSubLevel: (BrushCommentSubLevel) -> Unit,
    onOpenSubmitSkip: () -> Unit,
    onOpenServerDialog: () -> Unit,
    onClose: () -> Unit,
    menuTabFocus: FocusRequester,
    commentListFocus: FocusRequester,
    addCommentFocus: FocusRequester,
) {
    val scope = rememberCoroutineScope()
    val rightFirstFocus = remember { FocusRequester() }

    LaunchedEffect(selectedTab) {
        if (commentSubLevel == BrushCommentSubLevel.None) {
            delay(40)
            runCatching { rightFirstFocus.requestFocus() }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Back) {
                        if (commentSubLevel != BrushCommentSubLevel.None) {
                            onSelectCommentSubLevel(BrushCommentSubLevel.None)
                        } else {
                            onClose()
                        }
                        true
                    } else {
                        false
                    }
                },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Row(
            modifier =
                Modifier
                    .padding(end = 24.dp, top = 24.dp, bottom = 24.dp)
                    .width(widthDp)
                    .widthIn(max = 640.dp)
                    .fillMaxHeight(0.84f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF1D2A35))
                    .padding(14.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(96.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF232F3B), RoundedCornerShape(16.dp))
                        .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrushMenuTab.entries.forEachIndexed { index, tab ->
                    val selected = tab == selectedTab
                    var focused by remember(tab) { mutableStateOf(false) }
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        modifier =
                            Modifier
                                .width(78.dp)
                                .height(54.dp)
                                .then(
                                    if (index == 0) Modifier.focusRequester(menuTabFocus) else Modifier,
                                )
                                .clip(shape)
                                .background(
                                    when {
                                        focused -> Color.White
                                        selected -> Color(0xFF2C3E50)
                                        else -> Color.Transparent
                                    },
                                )
                                .border(
                                    width = if (focused) 2.dp else 0.dp,
                                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                                    shape = shape,
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.key) {
                                            Key.Enter, Key.DirectionCenter -> {
                                                onSelectTab(tab)
                                                onSelectCommentSubLevel(BrushCommentSubLevel.None)
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                onSelectTab(tab)
                                                onSelectCommentSubLevel(BrushCommentSubLevel.None)
                                                scope.launch {
                                                    delay(30)
                                                    runCatching { rightFirstFocus.requestFocus() }
                                                }
                                                true
                                            }
                                            Key.Back -> {
                                                onClose()
                                                true
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                                .focusable()
                                .touchClickable(
                                    onClick = {
                                        onSelectTab(tab)
                                        onSelectCommentSubLevel(BrushCommentSubLevel.None)
                                        scope.launch {
                                            delay(30)
                                            runCatching { rightFirstFocus.requestFocus() }
                                        }
                                    },
                                )
                                .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.title,
                            color =
                                when {
                                    focused -> Color(0xFF15222C)
                                    selected -> Color.White
                                    else -> Color(0xFFB8C7D6)
                                },
                            fontSize = 13.sp,
                            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (selectedTab) {
                    BrushMenuTab.Interaction -> {
                        BrushMenuActionRow(
                            title = if (liked) "已点赞" else "点赞",
                            value = item?.likeCount ?: "0",
                            firstFocus = rightFirstFocus,
                            onClick = onToggleLike,
                        )
                        BrushMenuActionRow(
                            title = if (coined) "已投币" else "投币",
                            value = item?.coinCount ?: "0",
                            onClick = onToggleCoin,
                        )
                        BrushMenuActionRow(
                            title = if (favorited) "已收藏" else "收藏",
                            value = item?.favCount ?: "0",
                            onClick = onToggleFavorite,
                        )
                        BrushMenuActionRow("关注 UP 主", item?.upName ?: "")
                        BrushMenuActionRow("稍后再看", "")
                        BrushMenuActionRow("视频详情", "")
                        BrushMenuActionRow("UP 主主页", "")
                    }
                    BrushMenuTab.Comment -> {
                        if (commentSubLevel == BrushCommentSubLevel.None) {
                            BrushMenuActionRow(
                                title = "查看评论",
                                value = item?.replyCount ?: "0",
                                firstFocus = rightFirstFocus,
                                onClick = { onSelectCommentSubLevel(BrushCommentSubLevel.CommentsList) },
                            )
                            BrushMenuActionRow(
                                title = "发评论",
                                value = "进入",
                                onClick = { onSelectCommentSubLevel(BrushCommentSubLevel.AddComment) },
                            )
                        } else if (commentSubLevel == BrushCommentSubLevel.CommentsList) {
                            BrushMenuActionRow(
                                title = "评论列表（返回取消）",
                                value = item?.replyCount ?: "0",
                                firstFocus = commentListFocus,
                            )
                            BrushMenuActionRow("1楼：好耶！", "赞 123")
                            BrushMenuActionRow("2楼：下次一定", "赞 45")
                        } else {
                            BrushMenuActionRow(
                                title = "发送评论（返回取消）",
                                value = "确定",
                                firstFocus = addCommentFocus,
                            )
                            BrushMenuActionRow("输入框占位：说点什么...", "")
                        }
                    }
                    BrushMenuTab.Danmaku -> {
                        BrushMenuActionRow("显示弹幕", "开启", firstFocus = rightFirstFocus)
                        BrushMenuActionRow("弹幕字号", "100%")
                        BrushMenuActionRow("不透明度", "100%")
                    }
                    BrushMenuTab.Picture -> {
                        BrushMenuActionRow("画质", "自动", firstFocus = rightFirstFocus)
                        BrushMenuActionRow("屏幕比例", "默认")
                        BrushMenuActionRow("编码", "AVC/H.264")
                        BrushMenuActionRow("提交空降片段", "打开", onClick = onOpenSubmitSkip)
                        BrushMenuActionRow("自定义服务器", "修改", onClick = onOpenServerDialog)
                    }
                    BrushMenuTab.Play -> {
                        BrushMenuActionRow("倍速", "1.0x（长按OK可2x）", firstFocus = rightFirstFocus)
                        BrushMenuActionRow("播放模式", "单集循环")
                        BrushMenuActionRow("下一个视频", "按 ↓")
                    }
                }
            }
        }
    }
}

@Composable
private fun BrushMenuActionRow(
    title: String,
    value: String,
    firstFocus: FocusRequester? = null,
    onClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .then(if (firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (onClick != null &&
                        event.type == KeyEventType.KeyDown &&
                        event.nativeKeyEvent.repeatCount == 0 &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        onClick()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable { onClick?.invoke() }
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = if (focused) Color(0xFF15222C) else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    color = if (focused) Color(0xFF1E3A5F) else Color(0xFFD6E1EB),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}

@Composable
fun BrushEntryItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        onClick()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "刷刷",
            color = if (focused) Color(0xFF15222C) else Color(0xFFD7E1EA),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
