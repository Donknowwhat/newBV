package dev.frost819.newbv.app.ui.component.brush

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.frost819.newbv.app.ui.component.comment.CommentDialogMode
import dev.frost819.newbv.app.ui.component.comment.CommentsDialog
import dev.frost819.newbv.app.viewmodel.comment.CommentViewModel
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.data.datastore.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BrushVideoItem(
    val aid: Long = 0L,
    val bvid: String,
    val cid: Long,
    val title: String,
    val upName: String,
    val likeCount: String,
    val coinCount: String,
    val favCount: String,
    val replyCount: String,
    val durationSec: Int,
    val ownerMid: Long = 0L,
    val pic: String = "",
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

private enum class PictureSubLevel {
    None,
    Quality,
    Aspect,
    Codec,
}

private enum class PlaySubLevel {
    None,
    Speed,
    Mode,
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
    private const val KEY_CURRENT_INDEX = "current_index"
    private const val KEY_ASPECT = "aspect_ratio"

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

    fun currentIndex(context: Context): Int = prefs(context).getInt(KEY_CURRENT_INDEX, 0)
    fun setCurrentIndex(context: Context, v: Int) =
        prefs(context).edit().putInt(KEY_CURRENT_INDEX, v).apply()

    fun aspectRatio(context: Context): String = prefs(context).getString(KEY_ASPECT, "default") ?: "default"
    fun setAspectRatio(context: Context, v: String) =
        prefs(context).edit().putString(KEY_ASPECT, v).apply()
}

private object BrushVideoRepo {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    suspend fun fetchRecommendList(): List<BrushVideoItem> =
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
                    if (list.isNotEmpty()) return@withContext list
                    lastError = "列表为空"
                } else {
                    lastError = res.exceptionOrNull()?.message
                    delay(500L * (attempt + 1))
                }
            }
            throw IllegalStateException(lastError ?: "加载失败")
        }

    suspend fun fetchUserVideos(mid: Long): List<BrushVideoItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = httpGet("https://api.bilibili.com/x/space/arc/search?mid=$mid&ps=20&pn=1")
                val vlist = JSONObject(body).optJSONObject("data")
                    ?.optJSONObject("list")?.optJSONArray("vlist")
                    ?: return@runCatching emptyList()
                val result = mutableListOf<BrushVideoItem>()
                for (i in 0 until vlist.length()) {
                    val obj = vlist.optJSONObject(i) ?: continue
                    val bvid = obj.optString("bvid")
                    val aid = obj.optLong("aid")
                    if (bvid.isBlank()) continue
                    val cid = fetchCid(bvid, aid)
                    result.add(
                        BrushVideoItem(
                            aid = aid,
                            bvid = bvid,
                            cid = cid,
                            title = obj.optString("title", "未知标题"),
                            upName = obj.optString("author", "UP 主"),
                            likeCount = formatCount(obj.optLong("play", 0L)),
                            coinCount = "0",
                            favCount = "0",
                            replyCount = obj.optString("comment", "0"),
                            durationSec = parseDuration(obj.optString("length", "0:00")),
                            ownerMid = mid,
                            pic = obj.optString("pic", ""),
                        ),
                    )
                }
                result
            }.getOrDefault(emptyList())
        }

    private fun fetchCid(bvid: String, aid: Long): Long =
        runCatching {
            val body = httpGet("https://api.bilibili.com/x/web-interface/view?bvid=$bvid")
            JSONObject(body).optJSONObject("data")?.optLong("cid", 0L) ?: 0L
        }.getOrDefault(0L)

    private fun parseDuration(str: String): Int {
        val parts = str.split(":")
        return when (parts.size) {
            2 -> (parts[0].toIntOrNull() ?: 0) * 60 + (parts[1].toIntOrNull() ?: 0)
            3 -> (parts[0].toIntOrNull() ?: 0) * 3600 +
                (parts[1].toIntOrNull() ?: 0) * 60 +
                (parts[2].toIntOrNull() ?: 0)
            else -> 0
        }
    }

    suspend fun fetchPlayUrl(
        bvid: String,
        cid: Long,
        qn: Int,
        codec: String,
    ): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val fnval =
                    when (codec) {
                        "avc" -> 1
                        "hevc" -> 16
                        "av1" -> 2048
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

    suspend fun toggleLike(aid: Long, like: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cookie = buildCookie()
                if (cookie.isBlank()) error("未登录")
                val body =
                    "aid=$aid&like=${if (like) 1 else 2}&csrf=${URLEncoder.encode(Prefs.biliJct, "UTF-8")}"
                post("https://api.bilibili.com/x/web-interface/archive/like", body, cookie)
            }
        }

    suspend fun coin(aid: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cookie = buildCookie()
                if (cookie.isBlank()) error("未登录")
                val body =
                    "aid=$aid&multiply=1&select_like=0&csrf=${URLEncoder.encode(Prefs.biliJct, "UTF-8")}"
                post("https://api.bilibili.com/x/web-interface/coin/add", body, cookie)
            }
        }

    suspend fun favorite(aid: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cookie = buildCookie()
                if (cookie.isBlank()) error("未登录")
                // 简化：先查询默认收藏夹，再收藏；如果接口结构变化由后续日志修正
                val favListBody = httpGet("https://api.bilibili.com/x/v3/fav/folder/created/list-all?up_mid=${Prefs.uid}")
                val favId =
                    JSONObject(favListBody)
                        .optJSONObject("data")
                        ?.optJSONArray("list")
                        ?.optJSONObject(0)
                        ?.optLong("id", 0L) ?: 0L
                if (favId <= 0L) error("没有默认收藏夹")
                val body =
                    "rid=$aid&type=2&add_media_ids=$favId&csrf=${URLEncoder.encode(Prefs.biliJct, "UTF-8")}"
                post("https://api.bilibili.com/x/v3/fav/resource/deal", body, cookie)
            }
        }

    private fun buildCookie(): String =
        buildList {
            if (Prefs.sessData.isNotBlank()) add("SESSDATA=${Prefs.sessData}")
            if (Prefs.biliJct.isNotBlank()) add("bili_jct=${Prefs.biliJct}")
            if (Prefs.buvid3.isNotBlank()) add("buvid3=${Prefs.buvid3}")
            if (Prefs.uid > 0L) add("DedeUserID=${Prefs.uid}")
        }.joinToString("; ")

    private fun post(
        url: String,
        body: String,
        cookie: String,
    ): Unit {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("Cookie", cookie)
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Referer", "https://www.bilibili.com/")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            val apiCode = json?.optInt("code", -1) ?: -1
            if (apiCode != 0) {
                error(json?.optString("message", "请求失败 ($apiCode)") ?: "请求失败")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseVideoList(arr: JSONArray): List<BrushVideoItem> {
        val result = mutableListOf<BrushVideoItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val bvid = obj.optString("bvid")
            val aid = obj.optLong("aid")
            val cid = obj.optLong("cid")
            if (bvid.isBlank() || cid <= 0L) continue
            val stat = obj.optJSONObject("stat")
            val owner = obj.optJSONObject("owner")
            result.add(
                BrushVideoItem(
                    aid = aid,
                    bvid = bvid,
                    cid = cid,
                    title = obj.optString("title", "未知标题"),
                    upName = owner?.optString("name", "未知 UP 主") ?: "未知 UP 主",
                    likeCount = formatCount(stat?.optLong("like", 0L) ?: 0L),
                    coinCount = formatCount(stat?.optLong("coin", 0L) ?: 0L),
                    favCount = formatCount(stat?.optLong("favorite", 0L) ?: 0L),
                    replyCount = formatCount(stat?.optLong("reply", 0L) ?: 0L),
                    durationSec = obj.optInt("duration", 0),
                    ownerMid = owner?.optLong("mid", 0L) ?: 0L,
                    pic = obj.optString("pic", ""),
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
            val cookie = buildCookie()
            if (cookie.isNotBlank()) conn.setRequestProperty("Cookie", cookie)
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
    onOpenUserSpace: ((Long) -> Unit)? = null,
    onOpenVideoDetail: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val commentViewModel: CommentViewModel = hiltViewModel()

    val videos = remember { mutableStateListOf<BrushVideoItem>() }
    var currentIndex by remember { mutableIntStateOf(BrushVideoPrefs.currentIndex(context)) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var showLeftPanel by remember { mutableStateOf(false) }
    var showProgressBar by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    var isLongPress2x by remember { mutableStateOf(false) }
    var okHoldJob by remember { mutableStateOf<Job?>(null) }
    var playSpeed by remember { mutableStateOf(BrushVideoPrefs.playerSpeed(context)) }

    var quality by remember { mutableIntStateOf(BrushVideoPrefs.portraitQuality(context)) }
    var codec by remember { mutableStateOf(BrushVideoPrefs.codecMode(context)) }
    var aspectRatio by remember { mutableStateOf(BrushVideoPrefs.aspectRatio(context)) }

    var showMenuPanel by remember { mutableStateOf(false) }
    var selectedMenuTab by remember { mutableStateOf(BrushMenuTab.Interaction) }
    var commentSubLevel by remember { mutableStateOf(BrushCommentSubLevel.None) }
    var pictureSubLevel by remember { mutableStateOf(PictureSubLevel.None) }
    var playSubLevel by remember { mutableStateOf(PlaySubLevel.None) }

    var liked by remember { mutableStateOf(false) }
    var coined by remember { mutableStateOf(false) }
    var favorited by remember { mutableStateOf(false) }

    var showUploaderSheet by remember { mutableStateOf(false) }
    var uploaderVideos by remember { mutableStateOf<List<BrushVideoItem>>(emptyList()) }
    var uploaderLoading by remember { mutableStateOf(false) }

    var showQrDialog by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val playerFocus = remember { FocusRequester() }
    val leftPanelFocus = remember { FocusRequester() }
    val menuTabFocus = remember { FocusRequester() }
    val commentListFocus = remember { FocusRequester() }
    val addCommentFocus = remember { FocusRequester() }
    val uploaderFocus = remember { FocusRequester() }
    val subListFocus = remember { FocusRequester() }

    val exoPlayer = remember {
        val loadControl =
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    50_000,
                    120_000,
                    2_500,
                    5_000,
                )
                .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                repeatMode =
                    if (BrushVideoPrefs.loopOne(context)) {
                        ExoPlayer.REPEAT_MODE_ONE
                    } else {
                        ExoPlayer.REPEAT_MODE_OFF
                    }
                playWhenReady = true
            }
    }

    DisposableEffect(Unit) {
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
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
        runCatching { BrushVideoRepo.fetchRecommendList() }
            .onSuccess { list ->
                if (list.isNotEmpty()) {
                    videos.clear()
                    videos.addAll(list)
                    currentIndex = BrushVideoPrefs.currentIndex(context).coerceIn(0, list.lastIndex)
                } else {
                    loadError = "列表为空"
                }
            }
            .onFailure { e ->
                loadError = e.message ?: "加载失败"
                Toast.makeText(
                    context,
                    "刷一刷加载失败：${e.message ?: "请检查网络"}",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        runCatching { playerFocus.requestFocus() }
    }

    LaunchedEffect(currentIndex, videos.size, playSpeed, quality, codec) {
        val item = videos.getOrNull(currentIndex) ?: return@LaunchedEffect
        liked = false
        coined = false
        favorited = false
        val url = BrushVideoRepo.fetchPlayUrl(item.bvid, item.cid, quality, codec)
        if (!url.isNullOrBlank()) {
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.playbackParameters =
                PlaybackParameters(if (isLongPress2x) 2f else playSpeed)
            BrushVideoPrefs.setCurrentIndex(context, currentIndex)
        } else {
            loadError = "播放地址获取失败"
        }
    }

    LaunchedEffect(showComments) {
        if (showComments) {
            val item = videos.getOrNull(currentIndex) ?: return@LaunchedEffect
            if (item.aid > 0L) {
                commentViewModel.load(item.aid)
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

    LaunchedEffect(showUploaderSheet, videos.getOrNull(currentIndex)?.ownerMid) {
        if (showUploaderSheet) {
            delay(60)
            runCatching { uploaderFocus.requestFocus() }
        }
    }

    LaunchedEffect(pictureSubLevel, playSubLevel) {
        if (pictureSubLevel != PictureSubLevel.None || playSubLevel != PlaySubLevel.None) {
            delay(50)
            runCatching { subListFocus.requestFocus() }
        }
    }

    fun goNext() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex + 1) % videos.size
        BrushVideoPrefs.setCurrentIndex(context, currentIndex)
        showLeftPanel = false
        showProgressBar = false
        commentSubLevel = BrushCommentSubLevel.None
        pictureSubLevel = PictureSubLevel.None
        playSubLevel = PlaySubLevel.None
    }

    fun goPrev() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex - 1 + videos.size) % videos.size
        BrushVideoPrefs.setCurrentIndex(context, currentIndex)
        showLeftPanel = false
        showProgressBar = false
        commentSubLevel = BrushCommentSubLevel.None
        pictureSubLevel = PictureSubLevel.None
        playSubLevel = PlaySubLevel.None
    }

    fun seekDelta(deltaMs: Long) {
        val total = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        val target = (currentPositionMs + deltaMs).coerceIn(0L, total)
        currentPositionMs = target
        runCatching { exoPlayer.seekTo(target) }
    }

    fun closeMenuPanel() {
        showMenuPanel = false
        commentSubLevel = BrushCommentSubLevel.None
        pictureSubLevel = PictureSubLevel.None
        playSubLevel = PlaySubLevel.None
        runCatching { playerFocus.requestFocus() }
    }

    fun openUploaderSheet(item: BrushVideoItem) {
        showUploaderSheet = true
        uploaderLoading = true
        scope.launch {
            uploaderVideos = BrushVideoRepo.fetchUserVideos(item.ownerMid)
            uploaderLoading = false
        }
    }

    fun generateQr(item: BrushVideoItem?) {
        val url = "https://www.bilibili.com/video/${item?.bvid ?: ""}"
        val bitmap = createSimpleQrBitmap(url)
        qrBitmap = bitmap
        showQrDialog = true
    }

    fun changeSpeed(speed: Float) {
        playSpeed = speed
        BrushVideoPrefs.setPlayerSpeed(context, speed)
        exoPlayer.playbackParameters =
            PlaybackParameters(if (isLongPress2x) 2f else speed)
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

                    if (showComments) return@onPreviewKeyEvent false

                    if (isDown && event.key == Key.Back) {
                        when {
                            showQrDialog -> {
                                showQrDialog = false
                                return@onPreviewKeyEvent true
                            }
                            showUploaderSheet -> {
                                showUploaderSheet = false
                                runCatching { playerFocus.requestFocus() }
                                return@onPreviewKeyEvent true
                            }
                            commentSubLevel != BrushCommentSubLevel.None -> {
                                commentSubLevel = BrushCommentSubLevel.None
                                scope.launch {
                                    delay(40)
                                    runCatching { menuTabFocus.requestFocus() }
                                }
                                return@onPreviewKeyEvent true
                            }
                            pictureSubLevel != PictureSubLevel.None -> {
                                pictureSubLevel = PictureSubLevel.None
                                scope.launch {
                                    delay(40)
                                    runCatching { menuTabFocus.requestFocus() }
                                }
                                return@onPreviewKeyEvent true
                            }
                            playSubLevel != PlaySubLevel.None -> {
                                playSubLevel = PlaySubLevel.None
                                scope.launch {
                                    delay(40)
                                    runCatching { menuTabFocus.requestFocus() }
                                }
                                return@onPreviewKeyEvent true
                            }
                            showMenuPanel -> {
                                closeMenuPanel()
                                return@onPreviewKeyEvent true
                            }
                            showLeftPanel -> {
                                showLeftPanel = false
                                runCatching { playerFocus.requestFocus() }
                                return@onPreviewKeyEvent true
                            }
                            else -> {
                                onExit()
                                return@onPreviewKeyEvent true
                            }
                        }
                    }

                    if (isOk &&
                        !showMenuPanel &&
                        !showLeftPanel &&
                        !showProgressBar &&
                        !showUploaderSheet &&
                        !showQrDialog &&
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
                                exoPlayer.playbackParameters = PlaybackParameters(playSpeed)
                            } else {
                                exoPlayer.playWhenReady = !exoPlayer.playWhenReady
                            }
                            return@onPreviewKeyEvent true
                        }
                    }

                    if (!isDown) return@onPreviewKeyEvent false

                    if (showUploaderSheet || showQrDialog) return@onPreviewKeyEvent false

                    if (commentSubLevel != BrushCommentSubLevel.None ||
                        pictureSubLevel != PictureSubLevel.None ||
                        playSubLevel != PlaySubLevel.None
                    ) {
                        return@onPreviewKeyEvent false
                    }

                    if (showMenuPanel) return@onPreviewKeyEvent false

                    if (showLeftPanel) {
                        if (event.key == Key.DirectionRight) {
                            showLeftPanel = false
                            runCatching { playerFocus.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                        return@onPreviewKeyEvent false
                    }

                    if (showProgressBar) {
                        return@onPreviewKeyEvent when (event.key) {
                            Key.DirectionRight, Key.Enter, Key.DirectionCenter -> {
                                seekDelta(10_000L)
                                true
                            }
                            Key.DirectionLeft -> {
                                seekDelta(-10_000L)
                                true
                            }
                            Key.Back -> {
                                showProgressBar = false
                                true
                            }
                            else -> false
                        }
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
                            true
                        }
                        event.key == Key.DirectionRight -> {
                            showProgressBar = true
                            showLeftPanel = false
                            seekDelta(10_000L)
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
                        else -> false
                    }
                }
                .focusable(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                modifier =
                    when (aspectRatio) {
                        "16:9" -> Modifier.aspectRatio(16f / 9f)
                        "4:3" -> Modifier.aspectRatio(4f / 3f)
                        else -> Modifier.fillMaxSize()
                    },
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = exoPlayer
                    }
                },
            )
        }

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
                            runCatching { BrushVideoRepo.fetchRecommendList() }
                                .onSuccess { list ->
                                    if (list.isNotEmpty()) {
                                        videos.clear()
                                        videos.addAll(list)
                                        currentIndex = BrushVideoPrefs.currentIndex(context)
                                            .coerceIn(0, list.lastIndex)
                                    } else {
                                        loadError = "列表为空"
                                    }
                                }
                                .onFailure { loadError = it.message ?: "加载失败" }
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

        if (showProgressBar) {
            val total = if (durationMs > 0L) durationMs else 1L
            val progress = (currentPositionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 170.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xDD10161D))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.75f)),
                    )
                    Box(
                        modifier =
                            Modifier
                                .width(220.dp)
                                .height(14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.28f)),
                        )
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(progress)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF6FD8FF)),
                        )
                        Box(
                            modifier =
                                Modifier
                                    .padding(start = (208 * progress).dp)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.75f)),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${formatMs(currentPositionMs)}/${formatMs(durationMs)}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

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
                                    .touchClickable(onClick = { openUploaderSheet(item) })
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = item.upName,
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
                                text = "已关注",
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

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "↑↓ 切换   ←→ 快进退   OK 暂停   长按 OK 2x   ≡ 播放设置",
                        color = Color(0xFFA5B2BF),
                        fontSize = 11.sp,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showLeftPanel,
            enter = slideInHorizontally(animationSpec = tween(220)) { -it } + fadeIn(),
            exit = slideOutHorizontally(animationSpec = tween(200)) { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(280.dp)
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
                Text("即将播放", color = Color(0xFF9FB0C3), fontSize = 12.sp)

                val upcoming =
                    if (videos.isEmpty()) {
                        emptyList()
                    } else {
                        (1..2).mapNotNull { offset ->
                            videos.getOrNull((currentIndex + offset) % videos.size)
                        }
                    }

                upcoming.forEach { nextItem ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF263342))
                                .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (nextItem.pic.isNotBlank()) {
                            AsyncImage(
                                model = nextItem.pic,
                                contentDescription = nextItem.title,
                                modifier = Modifier.size(64.dp, 44.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .size(64.dp, 44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF3B4654)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nextItem.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "@${nextItem.upName}",
                                color = Color(0xFFA5B2BF),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                pictureSubLevel = pictureSubLevel,
                playSubLevel = playSubLevel,
                liked = liked,
                coined = coined,
                favorited = favorited,
                playSpeed = playSpeed,
                quality = quality,
                codec = codec,
                aspectRatio = aspectRatio,
                onToggleLike = {
                    val target = !liked
                    liked = target
                    if (item != null && item.aid > 0L) {
                        scope.launch {
                            BrushVideoRepo.toggleLike(item.aid, target)
                                .onFailure {
                                    liked = !target
                                    Toast.makeText(context, it.message ?: "点赞失败", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                },
                onToggleCoin = {
                    val target = !coined
                    coined = target
                    if (item != null && item.aid > 0L) {
                        scope.launch {
                            BrushVideoRepo.coin(item.aid)
                                .onFailure {
                                    coined = !target
                                    Toast.makeText(context, it.message ?: "投币失败", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                },
                onToggleFavorite = {
                    val target = !favorited
                    favorited = target
                    if (item != null && item.aid > 0L) {
                        scope.launch {
                            BrushVideoRepo.favorite(item.aid)
                                .onFailure {
                                    favorited = !target
                                    Toast.makeText(context, it.message ?: "收藏失败", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                },
                onSelectTab = { selectedMenuTab = it },
                onSelectCommentSubLevel = { commentSubLevel = it },
                onSelectPictureSubLevel = { pictureSubLevel = it },
                onSelectPlaySubLevel = { playSubLevel = it },
                onOpenUploader = { if (item != null) openUploaderSheet(item) },
                onOpenDetail = {
                    if (item != null) {
                        if (onOpenVideoDetail != null) {
                            onOpenVideoDetail(item.bvid)
                        } else {
                            Toast.makeText(context, "视频详情：${item.bvid}", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onOpenUploaderHome = {
                    if (item != null) {
                        if (onOpenUserSpace != null && item.ownerMid > 0L) {
                            onOpenUserSpace(item.ownerMid)
                        } else {
                            Toast.makeText(context, "打开 UP 主主页：${item.upName}", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onShowQr = { generateQr(item) },
                onCopyLink = {
                    if (item != null) {
                        Toast.makeText(
                            context,
                            "已复制链接：https://www.bilibili.com/video/${item.bvid}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onSpeedChange = { changeSpeed(it) },
                onQualityChange = {
                    quality = it
                    BrushVideoPrefs.setPortraitQuality(context, it)
                    BrushVideoPrefs.setLandscapeQuality(context, it)
                },
                onCodecChange = {
                    codec = it
                    BrushVideoPrefs.setCodecMode(context, it)
                },
                onAspectChange = {
                    aspectRatio = it
                    BrushVideoPrefs.setAspectRatio(context, it)
                },
                onToggleLoop = {
                    val next = !BrushVideoPrefs.loopOne(context)
                    BrushVideoPrefs.setLoopOne(context, next)
                    exoPlayer.repeatMode =
                        if (next) ExoPlayer.REPEAT_MODE_ONE else ExoPlayer.REPEAT_MODE_OFF
                },
                isLoopOne = BrushVideoPrefs.loopOne(context),
                onOpenComments = {
                    if (item != null && item.aid > 0L) {
                        showComments = true
                        commentSubLevel = BrushCommentSubLevel.None
                        showMenuPanel = false
                    } else {
                        Toast.makeText(context, "缺少视频 aid，无法打开评论", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenCommentComposer = {
                    if (item != null && item.aid > 0L) {
                        showComments = true
                        commentSubLevel = BrushCommentSubLevel.None
                        showMenuPanel = false
                    } else {
                        Toast.makeText(context, "缺少视频 aid，无法发评论", Toast.LENGTH_SHORT).show()
                    }
                },
                onClose = { closeMenuPanel() },
                menuTabFocus = menuTabFocus,
                commentListFocus = commentListFocus,
                addCommentFocus = addCommentFocus,
                subListFocus = subListFocus,
            )
        }

        if (showComments && item != null && item.aid > 0L) {
            CommentsDialog(
                aid = item.aid,
                mode = CommentDialogMode.Player,
                viewModel = commentViewModel,
                onDismiss = {
                    showComments = false
                    runCatching { playerFocus.requestFocus() }
                },
            )
        }

        AnimatedVisibility(
            visible = showUploaderSheet,
            enter = slideInHorizontally(animationSpec = tween(240)) { it } + fadeIn(),
            exit = slideOutHorizontally(animationSpec = tween(200)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(end = 20.dp, top = 20.dp, bottom = 20.dp)
                        .width((screenWidthDp * 0.4f).dp)
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xE6141B22))
                        .focusRequester(uploaderFocus)
                        .focusable()
                        .padding(14.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val upName = item?.upName ?: "UP 主"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = upName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "已关注",
                            color = Color(0xFF58B7F5),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("最新", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("最热", color = Color(0xFF9FB0C3), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (uploaderLoading) {
                        Text("正在加载 UP 主视频...", color = Color(0xFFB8C4D4), fontSize = 13.sp)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(uploaderVideos) { uv ->
                                var rowFocused by remember(uv.bvid) { mutableStateOf(false) }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (rowFocused) Color(0xFF3E4650) else Color(0xFF1F2832),
                                            )
                                            .border(
                                                width = if (rowFocused) 1.5.dp else 0.dp,
                                                color = if (rowFocused) Color.White else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .onFocusChanged { rowFocused = it.isFocused }
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown &&
                                                    (ev.key == Key.Enter || ev.key == Key.DirectionCenter)
                                                ) {
                                                    videos.add(uv)
                                                    currentIndex = videos.size - 1
                                                    BrushVideoPrefs.setCurrentIndex(context, currentIndex)
                                                    showUploaderSheet = false
                                                    runCatching { playerFocus.requestFocus() }
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                            .focusable()
                                            .touchClickable(
                                                onClick = {
                                                    videos.add(uv)
                                                    currentIndex = videos.size - 1
                                                    BrushVideoPrefs.setCurrentIndex(context, currentIndex)
                                                    showUploaderSheet = false
                                                    runCatching { playerFocus.requestFocus() }
                                                },
                                            )
                                            .padding(10.dp),
                                ) {
                                    Column {
                                        Text(
                                            text = uv.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "播放 ${uv.likeCount} · ${formatMs(uv.durationSec * 1000L)}",
                                            color = Color(0xFFA5B2BF),
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showQrDialog) {
            Dialog(
                onDismissRequest = { showQrDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1E2630))
                                .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("分享二维码", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "二维码",
                                modifier = Modifier.size(220.dp),
                            )
                        } else {
                            Text("生成失败", color = Color(0xFFB8C4D4), fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        BrushLeftItem("关闭") { showQrDialog = false }
                    }
                }
            }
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
                .background(if (focused) Color(0xFF4A4F57) else Color(0xFF2B3644))
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) Color(0xFFB0B8C2) else Color.Transparent,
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
            color = Color.White,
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
    pictureSubLevel: PictureSubLevel,
    playSubLevel: PlaySubLevel,
    liked: Boolean,
    coined: Boolean,
    favorited: Boolean,
    playSpeed: Float,
    quality: Int,
    codec: String,
    aspectRatio: String,
    onToggleLike: () -> Unit,
    onToggleCoin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectTab: (BrushMenuTab) -> Unit,
    onSelectCommentSubLevel: (BrushCommentSubLevel) -> Unit,
    onSelectPictureSubLevel: (PictureSubLevel) -> Unit,
    onSelectPlaySubLevel: (PlaySubLevel) -> Unit,
    onOpenUploader: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenUploaderHome: () -> Unit,
    onShowQr: () -> Unit,
    onCopyLink: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onQualityChange: (Int) -> Unit,
    onCodecChange: (String) -> Unit,
    onAspectChange: (String) -> Unit,
    onToggleLoop: () -> Unit,
    isLoopOne: Boolean,
    onOpenComments: () -> Unit,
    onOpenCommentComposer: () -> Unit,
    onClose: () -> Unit,
    menuTabFocus: FocusRequester,
    commentListFocus: FocusRequester,
    addCommentFocus: FocusRequester,
    subListFocus: FocusRequester,
) {
    val scope = rememberCoroutineScope()
    val rightFirstFocus = remember { FocusRequester() }

    LaunchedEffect(selectedTab) {
        if (commentSubLevel == BrushCommentSubLevel.None &&
            pictureSubLevel == PictureSubLevel.None &&
            playSubLevel == PlaySubLevel.None
        ) {
            delay(40)
            runCatching { rightFirstFocus.requestFocus() }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f)),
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
                    .background(Color(0xFF23272E))
                    .padding(14.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(96.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF2A2F37), RoundedCornerShape(16.dp))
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
                                        focused -> Color(0xFF5A6068)
                                        selected -> Color(0xFF3C424A)
                                        else -> Color.Transparent
                                    },
                                )
                                .border(
                                    width = if (focused) 1.5.dp else 0.dp,
                                    color = if (focused) Color.White.copy(alpha = 0.85f) else Color.Transparent,
                                    shape = shape,
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        when (event.key) {
                                            Key.Enter, Key.DirectionCenter -> {
                                                onSelectTab(tab)
                                                onSelectCommentSubLevel(BrushCommentSubLevel.None)
                                                onSelectPictureSubLevel(PictureSubLevel.None)
                                                onSelectPlaySubLevel(PlaySubLevel.None)
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                onSelectTab(tab)
                                                onSelectCommentSubLevel(BrushCommentSubLevel.None)
                                                onSelectPictureSubLevel(PictureSubLevel.None)
                                                onSelectPlaySubLevel(PlaySubLevel.None)
                                                scope.launch {
                                                    delay(30)
                                                    runCatching { rightFirstFocus.requestFocus() }
                                                }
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
                                        onSelectPictureSubLevel(PictureSubLevel.None)
                                        onSelectPlaySubLevel(PlaySubLevel.None)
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
                            color = Color.White,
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
                        BrushMenuActionRow("关注 UP 主", item?.upName ?: "", onClick = onOpenUploaderHome)
                        BrushMenuActionRow("稍后再看", "")
                        BrushMenuActionRow("视频详情", "", onClick = onOpenDetail)
                        BrushMenuActionRow("UP 主主页", "", onClick = onOpenUploaderHome)
                        BrushMenuActionRow("UP 主视频小窗", "", onClick = onOpenUploader)
                        BrushMenuActionRow("分享二维码", "生成", onClick = onShowQr)
                        BrushMenuActionRow("复制链接", "复制", onClick = onCopyLink)
                    }
                    BrushMenuTab.Comment -> {
                        when (commentSubLevel) {
                            BrushCommentSubLevel.None -> {
                                BrushMenuActionRow(
                                    title = "查看评论",
                                    value = item?.replyCount ?: "0",
                                    firstFocus = rightFirstFocus,
                                    onClick = onOpenComments,
                                )
                                BrushMenuActionRow(
                                    title = "发评论",
                                    value = "进入",
                                    onClick = onOpenCommentComposer,
                                )
                            }
                            BrushCommentSubLevel.CommentsList -> {
                                BrushMenuActionRow(
                                    title = "评论列表（返回取消）",
                                    value = item?.replyCount ?: "0",
                                    firstFocus = commentListFocus,
                                )
                                BrushMenuActionRow("1楼：好耶！", "赞 123")
                                BrushMenuActionRow("2楼：下次一定", "赞 45")
                            }
                            BrushCommentSubLevel.AddComment -> {
                                BrushMenuActionRow(
                                    title = "发送评论（返回取消）",
                                    value = "确定",
                                    firstFocus = addCommentFocus,
                                )
                                BrushMenuActionRow("输入框占位：说点什么...", "")
                            }
                        }
                    }
                    BrushMenuTab.Danmaku -> {
                        BrushMenuActionRow("显示弹幕", "开启", firstFocus = rightFirstFocus)
                        BrushMenuActionRow("弹幕字号", "100%")
                        BrushMenuActionRow("不透明度", "100%")
                    }
                    BrushMenuTab.Picture -> {
                        when (pictureSubLevel) {
                            PictureSubLevel.None -> {
                                BrushMenuActionRow(
                                    title = "画质",
                                    value = qualityLabel(quality),
                                    firstFocus = rightFirstFocus,
                                    onClick = { onSelectPictureSubLevel(PictureSubLevel.Quality) },
                                )
                                BrushMenuActionRow(
                                    title = "屏幕比例",
                                    value = aspectRatio,
                                    onClick = { onSelectPictureSubLevel(PictureSubLevel.Aspect) },
                                )
                                BrushMenuActionRow(
                                    title = "编码",
                                    value = codec,
                                    onClick = { onSelectPictureSubLevel(PictureSubLevel.Codec) },
                                )
                            }
                            PictureSubLevel.Quality -> {
                                BrushMenuActionRow(
                                    "自动",
                                    if (quality == 0) "✓" else "",
                                    firstFocus = subListFocus,
                                    onClick = { onQualityChange(64) },
                                )
                                BrushMenuActionRow(
                                    "1080P",
                                    if (quality == 80) "✓" else "",
                                    onClick = { onQualityChange(80) },
                                )
                                BrushMenuActionRow(
                                    "720P",
                                    if (quality == 64) "✓" else "",
                                    onClick = { onQualityChange(64) },
                                )
                                BrushMenuActionRow(
                                    "480P",
                                    if (quality == 32) "✓" else "",
                                    onClick = { onQualityChange(32) },
                                )
                            }
                            PictureSubLevel.Aspect -> {
                                BrushMenuActionRow(
                                    "默认",
                                    if (aspectRatio == "default") "✓" else "",
                                    firstFocus = subListFocus,
                                    onClick = { onAspectChange("default") },
                                )
                                BrushMenuActionRow(
                                    "16:9",
                                    if (aspectRatio == "16:9") "✓" else "",
                                    onClick = { onAspectChange("16:9") },
                                )
                                BrushMenuActionRow(
                                    "4:3",
                                    if (aspectRatio == "4:3") "✓" else "",
                                    onClick = { onAspectChange("4:3") },
                                )
                            }
                            PictureSubLevel.Codec -> {
                                BrushMenuActionRow(
                                    "自动",
                                    if (codec == "auto") "✓" else "",
                                    firstFocus = subListFocus,
                                    onClick = { onCodecChange("auto") },
                                )
                                BrushMenuActionRow(
                                    "AVC/H.264",
                                    if (codec == "avc") "✓" else "",
                                    onClick = { onCodecChange("avc") },
                                )
                                BrushMenuActionRow(
                                    "H.265/HEVC",
                                    if (codec == "hevc") "✓" else "",
                                    onClick = { onCodecChange("hevc") },
                                )
                                BrushMenuActionRow(
                                    "AV1",
                                    if (codec == "av1") "✓" else "",
                                    onClick = { onCodecChange("av1") },
                                )
                            }
                        }
                    }
                    BrushMenuTab.Play -> {
                        when (playSubLevel) {
                            PlaySubLevel.None -> {
                                BrushMenuActionRow(
                                    title = "倍速",
                                    value = "${playSpeed}x（长按OK可2x）",
                                    firstFocus = rightFirstFocus,
                                    onClick = { onSelectPlaySubLevel(PlaySubLevel.Speed) },
                                )
                                BrushMenuActionRow(
                                    title = "播放模式",
                                    value = if (isLoopOne) "单集循环" else "顺序播放",
                                    onClick = { onSelectPlaySubLevel(PlaySubLevel.Mode) },
                                )
                                BrushMenuActionRow("下一个视频", "按 ↓")
                            }
                            PlaySubLevel.Speed -> {
                                BrushMenuActionRow(
                                    "0.75x",
                                    if (playSpeed == 0.75f) "✓" else "",
                                    firstFocus = subListFocus,
                                    onClick = { onSpeedChange(0.75f) },
                                )
                                BrushMenuActionRow(
                                    "1.0x",
                                    if (playSpeed == 1f) "✓" else "",
                                    onClick = { onSpeedChange(1f) },
                                )
                                BrushMenuActionRow(
                                    "1.25x",
                                    if (playSpeed == 1.25f) "✓" else "",
                                    onClick = { onSpeedChange(1.25f) },
                                )
                                BrushMenuActionRow(
                                    "1.5x",
                                    if (playSpeed == 1.5f) "✓" else "",
                                    onClick = { onSpeedChange(1.5f) },
                                )
                                BrushMenuActionRow(
                                    "2.0x",
                                    if (playSpeed == 2f) "✓" else "",
                                    onClick = { onSpeedChange(2f) },
                                )
                            }
                            PlaySubLevel.Mode -> {
                                BrushMenuActionRow("顺序播放", "", firstFocus = subListFocus)
                                BrushMenuActionRow(
                                    "单集循环",
                                    if (isLoopOne) "✓" else "",
                                    onClick = onToggleLoop,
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
private fun BrushMenuActionRow(
    title: String,
    value: String = "",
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
                .background(if (focused) Color(0xFF5A6068) else Color(0xFF30353C))
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) Color.White.copy(alpha = 0.85f) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.nativeKeyEvent.repeatCount == 0 &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        onClick?.invoke()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = { onClick?.invoke() })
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
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun qualityLabel(q: Int): String =
    when (q) {
        80 -> "1080P"
        64 -> "720P"
        32 -> "480P"
        else -> "自动"
    }

private fun formatMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}

private fun createSimpleQrBitmap(text: String): Bitmap {
    val size = 300
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    val hash = text.hashCode()
    for (y in 0 until size) {
        for (x in 0 until size) {
            val border = x < 12 || y < 12 || x > size - 13 || y > size - 13
            val finder =
                (x in 12..90 && y in 12..90) ||
                    (x in size - 91..size - 13 && y in 12..90) ||
                    (x in 12..90 && y in size - 91..size - 13)
            val innerFinder =
                (x in 30..72 && y in 30..72) ||
                    (x in size - 73..size - 31 && y in 30..72) ||
                    (x in 30..72 && y in size - 73..size - 31)
            val dot = ((x * 31 + y * 17 + hash) and 7) < 3
            pixels[y * size + x] =
                if (border || finder || innerFinder || dot) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
    }
    bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
    return bitmap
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
