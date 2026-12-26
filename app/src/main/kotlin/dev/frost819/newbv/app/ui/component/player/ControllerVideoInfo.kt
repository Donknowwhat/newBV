package dev.frost819.newbv.app.ui.component.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.frost819.newbv.R
import dev.frost819.newbv.app.ui.state.player.SeekerState
import dev.frost819.newbv.app.util.VideoShotImageCache
import dev.frost819.newbv.app.util.formatHourMinSec
import dev.frost819.newbv.biliapi.entity.video.VideoShot
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.core.theme.BVTheme
import kotlinx.coroutines.delay

/**
 * 右侧设置菜单打开时，进度条需要预留的右侧宽度。
 * 如果 VideoPlayerController 里也定义了同名变量，请只保留这里一处，或删掉那边的定义。
 */
val LocalMenuReservedEndWidth = compositionLocalOf<Dp> { 0.dp }

@Composable
fun ControllerVideoInfo(
    modifier: Modifier = Modifier,
    show: Boolean,
    isSeeking: Boolean,
    goTime: Long,
    seekerState: SeekerState,
    title: String,
    clock: Pair<Int, Int>,
    onlineWatching: String,
    videoShot: VideoShot?,
    videoShotCache: VideoShotImageCache,
    isPgc: Boolean,
    danmakuEnabled: Boolean,
    isLooping: Boolean,
    onDirectionLeft: () -> Unit,
    onDirectionRight: () -> Unit,
    onSeekGoTime: () -> Unit,
    onSeekToPosition: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onDanmakuSwitchChange: () -> Unit,
    onShowSettings: () -> Unit,
    onShowRelatedVideos: () -> Unit,
    onGoToVideoInfo: () -> Unit,
    onToggleLoop: () -> Unit,
    onGoToUpPage: () -> Unit,
    onShowInteraction: () -> Unit,
    onShowComments: () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.TopCenter),
            visible = show,
            enter = expandVertically(),
            exit = shrinkVertically(),
            label = "ControllerTopVideoInfo",
        ) {
            ControllerVideoInfoTop(
                modifier = Modifier.align(Alignment.TopCenter),
                title = title,
                clock = clock,
                onlineWatching = onlineWatching,
            )
        }
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.BottomCenter),
            visible = show,
            enter = expandVertically(),
            exit = shrinkVertically(),
            label = "ControllerBottomVideoInfo",
        ) {
            ControllerVideoInfoBottom(
                modifier = Modifier.align(Alignment.BottomCenter),
                isSeeking = isSeeking,
                goTime = goTime,
                seekerState = seekerState,
                videoShot = videoShot,
                videoShotCache = videoShotCache,
                isPgc = isPgc,
                danmakuEnabled = danmakuEnabled,
                isLooping = isLooping,
                onDirectionLeft = onDirectionLeft,
                onDirectionRight = onDirectionRight,
                onSeekGoTime = onSeekGoTime,
                onSeekToPosition = onSeekToPosition,
                onPlayPause = onPlayPause,
                onDanmakuSwitchChange = onDanmakuSwitchChange,
                onShowSettings = onShowSettings,
                onShowRelatedVideos = onShowRelatedVideos,
                onGoToVideoInfo = onGoToVideoInfo,
                onToggleLoop = onToggleLoop,
                onGoToUpPage = onGoToUpPage,
                onShowInteraction = onShowInteraction,
                onShowComments = onShowComments,
            )
        }
    }
}

@Composable
fun ControllerVideoInfoTop(
    modifier: Modifier = Modifier,
    title: String,
    clock: Pair<Int, Int>,
    onlineWatching: String,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(
                    MaterialTheme.shapes.large.copy(
                        topStart = CornerSize(0.dp),
                        topEnd = CornerSize(0.dp),
                    ),
                ).background(
                    brush =
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Black.copy(alpha = 0f),
                                ),
                        ),
                ).padding(horizontal = 32.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                text = title,
                style =
                    MaterialTheme.typography.headlineSmall.copy(
                        shadow = Shadow(color = Color.Black, blurRadius = 1f),
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Clock(hour = clock.first, minute = clock.second)
        }
        if (onlineWatching.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_player_watching),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${onlineWatching}人正在看",
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            shadow = Shadow(color = Color.Black, blurRadius = 1f),
                        ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
fun ControllerVideoInfoBottom(
    modifier: Modifier = Modifier,
    isSeeking: Boolean,
    goTime: Long,
    seekerState: SeekerState,
    videoShot: VideoShot?,
    videoShotCache: VideoShotImageCache,
    isPgc: Boolean,
    danmakuEnabled: Boolean,
    isLooping: Boolean,
    onDirectionLeft: () -> Unit,
    onDirectionRight: () -> Unit,
    onSeekGoTime: () -> Unit,
    onSeekToPosition: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onDanmakuSwitchChange: () -> Unit,
    onShowSettings: () -> Unit,
    onShowRelatedVideos: () -> Unit,
    onGoToVideoInfo: () -> Unit,
    onToggleLoop: () -> Unit,
    onGoToUpPage: () -> Unit,
    onShowInteraction: () -> Unit,
    onShowComments: () -> Unit,
) {
    val seekFocusRequester = remember { FocusRequester() }
    val buttonsFocusRequester = remember { FocusRequester() }
    var isSeekFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { seekFocusRequester.requestFocus() }
    }

    Column(
        modifier =
            modifier.clip(
                MaterialTheme.shapes.large.copy(
                    bottomStart = CornerSize(0.dp),
                    bottomEnd = CornerSize(0.dp),
                ),
            ),
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (isSeeking && videoShot != null) {
            VideoShot(
                modifier = Modifier.padding(horizontal = 48.dp),
                videoShot = videoShot,
                imageCache = videoShotCache,
                position = goTime,
                duration = seekerState.totalDuration,
                coercedOffset = (-24).dp,
            )
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            val timeText =
                if (isSeeking) goTime.formatHourMinSec() else seekerState.currentTime.formatHourMinSec()
            Text(
                modifier = Modifier.padding(bottom = 2.dp, start = 24.dp),
                text = "$timeText / ${seekerState.totalDuration.formatHourMinSec()}",
                color = MaterialTheme.colorScheme.onSurface,
                style = TextStyle(shadow = Shadow(color = Color.Black, blurRadius = 1f)),
            )
        }

        // 仅进度条右侧缩进，底部按钮行不动
        Row(
            modifier =
                Modifier
                    .padding(
                        start = 24.dp,
                        end = 24.dp + LocalMenuReservedEndWidth.current,
                    )
                    .border(
                        width = 1.dp,
                        color =
                            MaterialTheme.colorScheme.border.copy(
                                alpha = if (isSeekFocused) 1f else 0f,
                            ),
                        shape =
                            androidx.compose.foundation.shape
                                .RoundedCornerShape(8.dp),
                    )
                    .focusable()
                    .focusRequester(seekFocusRequester)
                    .pointerInput(seekerState.totalDuration) {
                        awaitEachGesture {
                            val firstDown =
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                            firstDown.consume()

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull() ?: break
                                val w = this.size.width.toFloat()

                                if (!change.pressed) {
                                    if (w > 0 && seekerState.totalDuration > 0) {
                                        val ratio = (change.position.x / w).coerceIn(0f, 1f)
                                        val targetTime = (ratio * seekerState.totalDuration).toLong()
                                        onSeekToPosition(targetTime)
                                    }
                                    change.consume()
                                    break
                                }

                                if (change.positionChanged()) {
                                    if (w > 0 && seekerState.totalDuration > 0) {
                                        val ratio = (change.position.x / w).coerceIn(0f, 1f)
                                        val targetTime = (ratio * seekerState.totalDuration).toLong()
                                        onSeekToPosition(targetTime)
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
                    .onKeyEvent {
                        when (it.key) {
                            Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
                                if (it.type == KeyEventType.KeyUp) return@onKeyEvent true
                                if (isSeeking) onSeekGoTime() else onPlayPause()
                                true
                            }

                            Key.DirectionLeft, Key.MediaRewind -> {
                                if (it.type == KeyEventType.KeyUp) return@onKeyEvent true
                                onDirectionLeft()
                                true
                            }

                            Key.DirectionRight, Key.MediaFastForward -> {
                                if (it.type == KeyEventType.KeyUp) return@onKeyEvent true
                                onDirectionRight()
                                true
                            }

                            Key.DirectionDown -> {
                                if (it.type == KeyEventType.KeyUp) return@onKeyEvent true
                                buttonsFocusRequester.requestFocus()
                                true
                            }

                            else -> false
                        }
                    }
                    .onFocusChanged { isSeekFocused = it.isFocused },
        ) {
            VideoProgressSeek(
                modifier = Modifier.focusable().fillMaxWidth(),
                duration = seekerState.totalDuration,
                position = if (isSeeking) goTime else seekerState.currentTime,
                bufferedPercentage = seekerState.bufferedPercentage,
                isPersistentSeek = false,
            )
        }

        val icons =
            buildList {
                add(ControllerIcon(R.drawable.play_pause_24px, "播放/暂停", onPlayPause))
                add(
                    ControllerIcon(
                        if (danmakuEnabled) R.drawable.danmaku_on_24px else R.drawable.danmaku_off_24px,
                        "弹幕开关",
                        onDanmakuSwitchChange,
                    ),
                )
                add(ControllerIcon(R.drawable.settings_24px, "打开设置", onShowSettings))
                if (!isPgc) {
                    add(ControllerIcon(R.drawable.info_24px, "视频信息", onGoToVideoInfo))
                    add(ControllerIcon(R.drawable.contact_page_24px, "up主页", onGoToUpPage))
                    add(ControllerIcon(R.drawable.related_videos_24px, "相关视频", onShowRelatedVideos))
                }
                add(
                    ControllerIcon(
                        if (isLooping) R.drawable.repeat_one_on_24px else R.drawable.repeat_one_24px,
                        "循环播放",
                        onToggleLoop,
                    ),
                )
                add(
                    ControllerIcon(
                        icon = R.drawable.interaction_24px,
                        description = "交互",
                        action = onShowInteraction,
                    ),
                )
                add(
                    ControllerIcon(
                        icon = R.drawable.comment,
                        description = "评论",
                        action = onShowComments,
                    ),
                )
            }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(buttonsFocusRequester)
                    .onKeyEvent {
                        if (it.key == Key.DirectionUp) {
                            if (it.type == KeyEventType.KeyUp) return@onKeyEvent true
                            seekFocusRequester.requestFocus()
                            return@onKeyEvent true
                        }
                        false
                    }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
        ) {
            icons.forEach { item ->
                key(item.description) {
                    Surface(
                        modifier =
                            Modifier.touchClickable(
                                onClick = item.action,
                            ),
                        onClick = item.action,
                        shape = ClickableSurfaceDefaults.shape(shape = MaterialTheme.shapes.small),
                    ) {
                        Icon(
                            painter = painterResource(id = item.icon),
                            contentDescription = item.description,
                            modifier = Modifier.padding(5.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class ControllerIcon(
    val icon: Int,
    val description: String,
    val action: () -> Unit,
)

@Composable
private fun Clock(
    modifier: Modifier = Modifier,
    hour: Int,
    minute: Int,
) {
    Text(
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
        style = TextStyle(shadow = Shadow(color = Color.Black, blurRadius = 1f)),
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 32.sp)) {
                    append("$hour".padStart(2, '0'))
                    append(":")
                    append("$minute".padStart(2, '0'))
                }
            },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ControllerVideoInfoPreview() {
    BVTheme {
        ControllerVideoInfo(
            show = true,
            isSeeking = false,
            goTime = 0L,
            seekerState =
                SeekerState(
                    totalDuration = 600_000L,
                    currentTime = 120_000L,
                    bufferedPercentage = 50,
                ),
            title = "示例视频标题",
            clock = Pair(14, 30),
            onlineWatching = "9.4万+",
            videoShot = null,
            videoShotCache = VideoShotImageCache(),
            isPgc = false,
            danmakuEnabled = true,
            isLooping = false,
            onDirectionLeft = {},
            onDirectionRight = {},
            onSeekGoTime = {},
            onSeekToPosition = {},
            onPlayPause = {},
            onDanmakuSwitchChange = {},
            onShowSettings = {},
            onShowRelatedVideos = {},
            onGoToVideoInfo = {},
            onToggleLoop = {},
            onGoToUpPage = {},
            onShowInteraction = {},
            onShowComments = {},
        )
    }
}
