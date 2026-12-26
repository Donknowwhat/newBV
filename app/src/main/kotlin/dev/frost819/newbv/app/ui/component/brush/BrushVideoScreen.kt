package dev.frost819.newbv.app.ui.component.brush

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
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
)

private enum class BrushFocusArea {
    Player,
    RightBar,
    LeftPanel,
    MenuPanel,
}

private enum class BrushMenuTab(val title: String) {
    Interaction("互动"),
    Comment("评论"),
    Danmaku("弹幕"),
    Picture("画面"),
    Play("播放"),
}

private object BrushVideoRepo {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    suspend fun fetchRecommendList(): List<BrushVideoItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = httpGet("https://api.bilibili.com/x/web-interface/ranking/v2?rid=0&type=all")
                val list = JSONObject(body).optJSONObject("data")?.optJSONArray("list")
                    ?: return@runCatching emptyList()
                parseVideoList(list)
            }.getOrDefault(emptyList())
        }

    suspend fun fetchPlayUrl(bvid: String, cid: Long): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url =
                    "https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid&qn=64&fnval=1&platform=html5&high_quality=1"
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
            if (code !in 200..299) return ""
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

    val videos = remember { mutableStateListOf<BrushVideoItem>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var focusArea by remember { mutableStateOf(BrushFocusArea.Player) }

    // 左侧面板默认隐藏，按左键显示
    var showLeftPanel by remember { mutableStateOf(false) }
    // 右键进度条（只加）
    var showProgressBar by remember { mutableStateOf(false) }
    var pendingSeekMs by remember { mutableLongStateOf(0L) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    // 长按 OK 2倍速
    var isLongPress2x by remember { mutableStateOf(false) }
    var okHoldJob by remember { mutableStateOf<Job?>(null) }

    // 菜单键弹出的播放器/互动面板
    var showMenuPanel by remember { mutableStateOf(false) }
    var selectedMenuTab by remember { mutableStateOf(BrushMenuTab.Interaction) }
    var rightIndex by remember { mutableIntStateOf(0) }

    val playerFocus = remember { FocusRequester() }
    val rightBarFocus = remember { FocusRequester() }
    val leftPanelFocus = remember { FocusRequester() }
    val menuTabFocus = remember { FocusRequester() }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        val listener =
            object : androidx.media3.common.Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == androidx.media3.common.Player.STATE_READY) {
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    }
                }
            }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // 定时刷新播放进度
    LaunchedEffect(Unit) {
        while (true) {
            runCatching {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            }
            delay(500L)
        }
    }

    LaunchedEffect(Unit) {
        val list = BrushVideoRepo.fetchRecommendList()
        if (list.isNotEmpty()) {
            videos.clear()
            videos.addAll(list)
            currentIndex = 0
        } else {
            Toast.makeText(context, "刷一刷列表加载失败", Toast.LENGTH_SHORT).show()
        }
        runCatching { playerFocus.requestFocus() }
    }

    LaunchedEffect(currentIndex, videos.size) {
        val item = videos.getOrNull(currentIndex) ?: return@LaunchedEffect
        pendingSeekMs = 0L
        val url = BrushVideoRepo.fetchPlayUrl(item.bvid, item.cid)
        if (!url.isNullOrBlank()) {
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.playbackParameters = PlaybackParameters(if (isLongPress2x) 2f else 1f)
        }
    }

    fun goNext() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex + 1) % videos.size
        showLeftPanel = false
        showProgressBar = false
    }

    fun goPrev() {
        if (videos.isEmpty()) return
        currentIndex = (currentIndex - 1 + videos.size) % videos.size
        showLeftPanel = false
        showProgressBar = false
    }

    fun closeOverlays() {
        showLeftPanel = false
        showProgressBar = false
        showMenuPanel = false
        focusArea = BrushFocusArea.Player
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

                    // 长按 OK 2倍速
                    if (isOk && !showMenuPanel && !showLeftPanel) {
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
                                // 短按 OK：暂停/继续
                                exoPlayer.playWhenReady = !exoPlayer.playWhenReady
                            }
                            return@onPreviewKeyEvent true
                        }
                    }

                    if (!isDown) return@onPreviewKeyEvent false

                    // 菜单面板打开时
                    if (showMenuPanel) {
                        when (event.key) {
                            Key.Back -> {
                                closeOverlays()
                                true
                            }
                            else -> false
                        }
                    } else if (showLeftPanel) {
                        when (event.key) {
                            Key.DirectionRight, Key.Back -> {
                                showLeftPanel = false
                                focusArea = BrushFocusArea.Player
                                runCatching { playerFocus.requestFocus() }
                                true
                            }
                            else -> false
                        }
                    } else if (showProgressBar) {
                        when (event.key) {
                            // 进度条只加：右键 +10s
                            Key.DirectionRight, Key.DirectionCenter, Key.Enter -> {
                                val target =
                                    (currentPositionMs + 10_000L).coerceAtMost(
                                        if (durationMs > 0L) durationMs else Long.MAX_VALUE,
                                    )
                                pendingSeekMs = target
                                runCatching { exoPlayer.seekTo(target) }
                                true
                            }
                            Key.Back, Key.DirectionLeft -> {
                                showProgressBar = false
                                true
                            }
                            else -> false
                        }
                    } else {
                        // 普通刷一刷状态
                        when (event.key) {
                            Key.DirectionDown -> {
                                goNext()
                                true
                            }
                            Key.DirectionUp -> {
                                goPrev()
                                true
                            }
                            Key.DirectionLeft -> {
                                // 左侧栏默认隐藏，按左键出现
                                showLeftPanel = true
                                showProgressBar = false
                                focusArea = BrushFocusArea.LeftPanel
                                runCatching { leftPanelFocus.requestFocus() }
                                true
                            }
                            Key.DirectionRight -> {
                                // 右键调出进度条（只加）
                                showProgressBar = true
                                showLeftPanel = false
                                true
                            }
                            Key.Menu -> {
                                // 菜单键弹出互动/播放器设置面板
                                showMenuPanel = true
                                showLeftPanel = false
                                showProgressBar = false
                                selectedMenuTab = BrushMenuTab.Interaction
                                focusArea = BrushFocusArea.MenuPanel
                                runCatching { menuTabFocus.requestFocus() }
                                true
                            }
                            Key.Back -> {
                                onExit()
                                true
                            }
                            else -> false
                        }
                    }
                }
                .focusable(),
    ) {
        // 视频画面
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                }
            },
        )

        // 长按 2x 提示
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
                Text(
                    text = "2.0x 倍速播放中（松手恢复）",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 右侧调出的进度条（只加）
        if (showProgressBar) {
            val total = if (durationMs > 0L) durationMs else 1L
            val progress = (currentPositionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                        .width(120.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.5.dp, Color(0xFF6FD8FF), RoundedCornerShape(16.dp))
                        .padding(14.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "进度 +10s",
                        color = Color(0xFF6FD8FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier =
                            Modifier
                                .width(12.dp)
                                .height(180.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height((180 * progress).dp.coerceAtLeast(4.dp))
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF6FD8FF)),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = formatMs(currentPositionMs),
                        color = Color.White,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = formatMs(durationMs),
                        color = Color(0xFFA5B2BF),
                        fontSize = 10.sp,
                    )
                }
            }
        }

        // 左侧栏：默认隐藏，按左键出现
        AnimatedVisibility(
            visible = showLeftPanel,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(180.dp)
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
                BrushLeftItem("关闭左栏") {
                    showLeftPanel = false
                    focusArea = BrushFocusArea.Player
                    runCatching { playerFocus.requestFocus() }
                }
            }
        }

        // 底部标题/UP主
        val item = videos.getOrNull(currentIndex)
        if (item != null && !showMenuPanel) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 28.dp, bottom = 28.dp, end = 140.dp)
                        .fillMaxWidth(0.72f),
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "@${item.upName}   ·   ↓ 下一个 / ↑ 上一个 / 长按OK 2x / 左键左栏 / 右键进度 / 菜单键设置",
                    color = Color(0xFFD0D8E0),
                    fontSize = 12.sp,
                )
            }
        }

        // 右侧普通互动图标栏
        if (!showMenuPanel) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 24.dp)
                        .width(86.dp)
                        .focusRequester(rightBarFocus)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionUp -> {
                                    if (rightIndex > 0) rightIndex -= 1
                                    true
                                }
                                Key.DirectionDown -> {
                                    if (rightIndex < 4) rightIndex += 1
                                    true
                                }
                                Key.DirectionLeft -> {
                                    focusArea = BrushFocusArea.Player
                                    runCatching { playerFocus.requestFocus() }
                                    true
                                }
                                Key.DirectionCenter, Key.Enter -> {
                                    when (rightIndex) {
                                        0 -> Toast.makeText(context, "已点赞", Toast.LENGTH_SHORT).show()
                                        1 -> Toast.makeText(context, "已投币", Toast.LENGTH_SHORT).show()
                                        2 -> Toast.makeText(context, "已收藏", Toast.LENGTH_SHORT).show()
                                        3 -> Toast.makeText(context, "打开评论", Toast.LENGTH_SHORT).show()
                                        4 -> goNext()
                                    }
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusable(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val buttons =
                    listOf(
                        "赞" to (item?.likeCount ?: "0"),
                        "币" to (item?.coinCount ?: "0"),
                        "藏" to (item?.favCount ?: "0"),
                        "评" to (item?.replyCount ?: "0"),
                        "下一个" to "↓",
                    )
                buttons.forEachIndexed { index, pair ->
                    var focused by remember(index) { mutableStateOf(false) }
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        modifier =
                            Modifier
                                .width(76.dp)
                                .clip(shape)
                                .background(
                                    if (focused) Color.White else Color.Black.copy(alpha = 0.45f),
                                )
                                .border(
                                    width = if (focused) 2.dp else 0.dp,
                                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                                    shape = shape,
                                )
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) rightIndex = index
                                }
                                .touchClickable(
                                    onClick = {
                                        when (index) {
                                            0 -> Toast.makeText(context, "已点赞", Toast.LENGTH_SHORT).show()
                                            1 -> Toast.makeText(context, "已投币", Toast.LENGTH_SHORT).show()
                                            2 -> Toast.makeText(context, "已收藏", Toast.LENGTH_SHORT).show()
                                            3 -> Toast.makeText(context, "打开评论", Toast.LENGTH_SHORT).show()
                                            4 -> goNext()
                                        }
                                    },
                                )
                                .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = pair.first,
                                color = if (focused) Color(0xFF15222C) else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = pair.second,
                                color = if (focused) Color(0xFF334155) else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }

        // 菜单键弹出的面板（样式对齐截图：互动/评论/弹幕/画面/播放）
        if (showMenuPanel) {
            BrushInteractionMenuOverlay(
                item = item,
                selectedTab = selectedMenuTab,
                onSelectTab = { selectedMenuTab = it },
                onClose = { closeOverlays() },
                menuTabFocus = menuTabFocus,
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
    item: BrushVideoItem?,
    selectedTab: BrushMenuTab,
    onSelectTab: (BrushMenuTab) -> Unit,
    onClose: () -> Unit,
    menuTabFocus: FocusRequester,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Row(
            modifier =
                Modifier
                    .padding(end = 36.dp, top = 36.dp, bottom = 36.dp)
                    .width(720.dp)
                    .fillMaxHeight(0.86f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF1D2A35))
                    .padding(18.dp),
        ) {
            // 左侧导航：互动 / 评论 / 弹幕 / 画面 / 播放
            Column(
                modifier =
                    Modifier
                        .width(120.dp)
                        .fillMaxHeight()
                        .background(Color(0xFF232F3B), RoundedCornerShape(20.dp))
                        .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrushMenuTab.entries.forEachIndexed { index, tab ->
                    val selected = tab == selectedTab
                    var focused by remember(tab) { mutableStateOf(false) }
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        modifier =
                            Modifier
                                .width(92.dp)
                                .height(64.dp)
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
                                    when {
                                        event.type == KeyEventType.KeyDown &&
                                            (event.key == Key.Enter || event.key == Key.DirectionCenter) -> {
                                            onSelectTab(tab)
                                            true
                                        }
                                        event.type == KeyEventType.KeyDown && event.key == Key.Back -> {
                                            onClose()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .focusable()
                                .touchClickable(onClick = { onSelectTab(tab) })
                                .padding(vertical = 8.dp),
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
                            fontSize = 14.sp,
                            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            Spacer(Modifier.width(18.dp))

            // 右侧内容区
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (selectedTab) {
                    BrushMenuTab.Interaction -> {
                        BrushMenuActionRow("点赞", item?.likeCount ?: "0")
                        BrushMenuActionRow("投币", item?.coinCount ?: "0")
                        BrushMenuActionRow("收藏", item?.favCount ?: "0")
                        BrushMenuActionRow("关注 UP 主", item?.upName ?: "")
                        BrushMenuActionRow("稍后再看", "")
                        BrushMenuActionRow("视频详情", "")
                        BrushMenuActionRow("UP 主主页", "")
                    }
                    BrushMenuTab.Comment -> {
                        BrushMenuActionRow("评论数", item?.replyCount ?: "0")
                        BrushMenuActionRow("打开评论区", "查看")
                    }
                    BrushMenuTab.Danmaku -> {
                        BrushMenuActionRow("显示弹幕", "开启")
                        BrushMenuActionRow("弹幕字号", "100%")
                        BrushMenuActionRow("不透明度", "100%")
                    }
                    BrushMenuTab.Picture -> {
                        BrushMenuActionRow("画质", "自动")
                        BrushMenuActionRow("屏幕比例", "默认")
                        BrushMenuActionRow("编码", "AVC/H.264")
                    }
                    BrushMenuTab.Play -> {
                        BrushMenuActionRow("倍速", "1.0x（长按OK可2x）")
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
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .padding(horizontal = 16.dp),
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
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    color = if (focused) Color(0xFF1E3A5F) else Color(0xFFD6E1EB),
                    fontSize = 15.sp,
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

/**
 * 左侧栏“主页”和“分类”中间用的“刷刷”入口卡片。
 */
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
