package dev.frost819.newbv.app.ui.component.player.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import dev.frost819.newbv.app.entity.player.VideoAspectRatio
import dev.frost819.newbv.app.ui.state.player.PlayerUiState
import dev.frost819.newbv.app.viewmodel.player.LocalMenuFocusStateData
import dev.frost819.newbv.app.viewmodel.player.MenuFocusState
import dev.frost819.newbv.app.viewmodel.player.MenuFocusStateData
import dev.frost819.newbv.biliapi.entity.video.Subtitle
import dev.frost819.newbv.biliapi.entity.video.SubtitleAiStatus
import dev.frost819.newbv.biliapi.entity.video.SubtitleAiType
import dev.frost819.newbv.biliapi.entity.video.SubtitleType
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.data.datastore.Audio
import dev.frost819.newbv.data.datastore.DanmakuType
import dev.frost819.newbv.data.datastore.VideoCodec
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.round

private val PanelColor = Color(0xFF1B2633).copy(alpha = 0.94f)
private val NavSelectedColor = Color(0xFFC8ECFA)
private val NavSelectedTextColor = Color(0xFF172431)
private val NavTextColor = Color(0xFFD7E1EA)
private val ItemTextColor = Color(0xFFF0F5FA)
private val ItemSubTextColor = Color(0xFFA5B2BF)
private val ItemValueColor = Color(0xFFD6E1EB)
private val ItemFocusColor = Color(0xFF1C6E99)
private val NavFocusBg = Color(0xFF2A3B4D)

private val PanelWidth = 430.dp

private enum class NavCategory(val title: String) {
    Picture("画面"),
    PlaySpeed("倍速"),
    Audio("声音"),
    Danmaku("弹幕"),
    Subtitle("字幕"),
    Other("其他"),
}

private enum class SubPage(val title: String) {
    Aspect("画面比例"),
    Quality("分辨率"),
    Codec("编码"),
    Rotation("旋转"),
    Audio("音轨"),
    DanmakuArea("显示区域"),
    DanmakuSize("字号"),
    DanmakuOpacity("不透明度"),
    DanmakuSpeed("弹幕速度"),
    DanmakuAiLevel("AI 云屏蔽等级"),
    SubtitleTrack("字幕轨道"),
    SubtitleSize("字幕字号"),
    SubtitleOpacity("字幕背景不透明度"),
    SubtitlePadding("字幕底部间距"),
    PlayMode("播放模式"),
}

private data class SettingSpec(
    val key: String,
    val title: String,
    val subtitle: String? = null,
    val value: String = "",
    val showArrow: Boolean = false,
    val selected: Boolean = false,
    val onLeft: (() -> Unit)? = null,
    val onRight: (() -> Unit)? = null,
    val onClick: () -> Unit = {},
)

private data class SubOption(
    val key: String,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

private fun VideoAspectRatio.toChineseLabel(): String {
    val n = name.lowercase()
    return when {
        n.contains("default") || n.contains("auto") -> "默认"
        n.contains("16") && n.contains("9") -> "16:9"
        n.contains("4") && n.contains("3") -> "4:3"
        n.contains("21") && n.contains("9") -> "21:9"
        n.contains("fill") || n.contains("stretch") -> "拉伸"
        n.contains("fit") || n.contains("crop") -> "裁剪铺满"
        n.contains("origin") || n.contains("original") -> "原始大小"
        else -> name
    }
}

private fun VideoCodec.toChineseLabel(): String {
    val n = name.lowercase()
    return when {
        n.contains("hevc") || n.contains("h265") || n.contains("h_265") -> "H.265/HEVC"
        n.contains("avc") || n.contains("h264") || n.contains("h_264") -> "H.264/AVC"
        n.contains("av1") -> "AV1"
        else -> name
    }
}

@Composable
@Suppress("LongParameterList")
fun MenuController(
    modifier: Modifier = Modifier,
    show: Boolean,
    uiState: PlayerUiState,
    isLooping: Boolean = uiState.isLooping,
    onToggleLoop: () -> Unit = {},
    showDebugInfo: Boolean = false,
    onToggleDebugInfo: () -> Unit = {},
    rotationDegrees: Int = 0,
    onRotationChange: (Int) -> Unit = {},
    mirrored: Boolean = false,
    onMirrorChange: (Boolean) -> Unit = {},
    onResolutionChange: (Int) -> Unit = {},
    onCodecChange: (VideoCodec) -> Unit = {},
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    onPlaySpeedChange: (Float) -> Unit = {},
    onAudioChange: (Audio) -> Unit,
    onDanmakuSwitchChange: (List<DanmakuType>) -> Unit,
    onDanmakuSizeChange: (Float) -> Unit,
    onDanmakuOpacityChange: (Float) -> Unit,
    onDanmakuSpeedFactorChange: (Float) -> Unit,
    onDanmakuAreaChange: (Float) -> Unit,
    onDanmakuMaskChange: (Boolean) -> Unit = {},
    onDanmakuBlockColorfulEnabledChange: (Boolean) -> Unit = {},
    onDanmakuBlockRepeatEnabledChange: (Boolean) -> Unit = {},
    onDanmakuBlockByUserFilterEnabledChange: (Boolean) -> Unit = {},
    onDanmakuAiCloudLevelChange: (Int) -> Unit = {},
    onSubtitleChange: (Subtitle) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleBackgroundOpacityChange: (Float) -> Unit,
    onSubtitleBottomPadding: (Int) -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        AnimatedVisibility(
            visible = show,
            enter = expandHorizontally(),
            exit = shrinkHorizontally(),
        ) {
            MenuControllerContent(
                uiState = uiState,
                isLooping = isLooping,
                onToggleLoop = onToggleLoop,
                showDebugInfo = showDebugInfo,
                onToggleDebugInfo = onToggleDebugInfo,
                rotationDegrees = rotationDegrees,
                onRotationChange = onRotationChange,
                mirrored = mirrored,
                onMirrorChange = onMirrorChange,
                onResolutionChange = onResolutionChange,
                onCodecChange = onCodecChange,
                onAspectRatioChange = onAspectRatioChange,
                onPlaySpeedChange = onPlaySpeedChange,
                onAudioChange = onAudioChange,
                onDanmakuSwitchChange = onDanmakuSwitchChange,
                onDanmakuSizeChange = onDanmakuSizeChange,
                onDanmakuOpacityChange = onDanmakuOpacityChange,
                onDanmakuSpeedFactorChange = onDanmakuSpeedFactorChange,
                onDanmakuAreaChange = onDanmakuAreaChange,
                onDanmakuMaskChange = onDanmakuMaskChange,
                onDanmakuBlockColorfulEnabledChange = onDanmakuBlockColorfulEnabledChange,
                onDanmakuBlockRepeatEnabledChange = onDanmakuBlockRepeatEnabledChange,
                onDanmakuBlockByUserFilterEnabledChange = onDanmakuBlockByUserFilterEnabledChange,
                onDanmakuAiCloudLevelChange = onDanmakuAiCloudLevelChange,
                onSubtitleChange = onSubtitleChange,
                onSubtitleSizeChange = onSubtitleSizeChange,
                onSubtitleBackgroundOpacityChange = onSubtitleBackgroundOpacityChange,
                onSubtitleBottomPadding = onSubtitleBottomPadding,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun MenuControllerContent(
    uiState: PlayerUiState,
    isLooping: Boolean,
    onToggleLoop: () -> Unit,
    showDebugInfo: Boolean,
    onToggleDebugInfo: () -> Unit,
    rotationDegrees: Int,
    onRotationChange: (Int) -> Unit,
    mirrored: Boolean,
    onMirrorChange: (Boolean) -> Unit,
    onResolutionChange: (Int) -> Unit,
    onCodecChange: (VideoCodec) -> Unit,
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    onPlaySpeedChange: (Float) -> Unit,
    onAudioChange: (Audio) -> Unit,
    onDanmakuSwitchChange: (List<DanmakuType>) -> Unit,
    onDanmakuSizeChange: (Float) -> Unit,
    onDanmakuOpacityChange: (Float) -> Unit,
    onDanmakuSpeedFactorChange: (Float) -> Unit,
    onDanmakuAreaChange: (Float) -> Unit,
    onDanmakuMaskChange: (Boolean) -> Unit,
    onDanmakuBlockColorfulEnabledChange: (Boolean) -> Unit,
    onDanmakuBlockRepeatEnabledChange: (Boolean) -> Unit,
    onDanmakuBlockByUserFilterEnabledChange: (Boolean) -> Unit,
    onDanmakuAiCloudLevelChange: (Int) -> Unit,
    onSubtitleChange: (Subtitle) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleBackgroundOpacityChange: (Float) -> Unit,
    onSubtitleBottomPadding: (Int) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(NavCategory.Picture) }
    var focusState by remember { mutableStateOf(MenuFocusState.MenuNav) }
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var subPage by remember { mutableStateOf<SubPage?>(null) }

    val navFocusRequester = remember { FocusRequester() }
    val subFocusRequester = remember { FocusRequester() }
    val rightFirstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { navFocusRequester.requestFocus() }
    }

    val offSubtitle =
        Subtitle(
            id = -1,
            lang = "",
            langDoc = "关闭",
            url = "",
            type = SubtitleType.CC,
            aiType = SubtitleAiType.Normal,
            aiStatus = SubtitleAiStatus.None,
        )

    fun optionsFor(page: SubPage): List<SubOption> =
        when (page) {
            SubPage.Aspect ->
                VideoAspectRatio.entries.map { ratio ->
                    SubOption(
                        key = ratio.name,
                        label = ratio.toChineseLabel(),
                        selected = ratio == uiState.aspectRatio,
                        onClick = {
                            onAspectRatioChange(ratio)
                            subPage = null
                        },
                    )
                }

            SubPage.Quality -> {
                val current = uiState.mediaProfileState.qualityId
                uiState.availableQuality.keys.map { id ->
                    SubOption(
                        key = id.toString(),
                        label = uiState.availableQuality[id] ?: id.toString(),
                        selected = id == current,
                        onClick = {
                            onResolutionChange(id)
                            subPage = null
                        },
                    )
                }
            }

            SubPage.Codec -> {
                val current = uiState.mediaProfileState.videoCodec
                uiState.availableVideoCodec.map { codec ->
                    SubOption(
                        key = codec.name,
                        label = codec.toChineseLabel(),
                        selected = codec == current,
                        onClick = {
                            onCodecChange(codec)
                            subPage = null
                        },
                    )
                }
            }

            SubPage.Rotation ->
                listOf(0, 90, 180, 270).map { deg ->
                    SubOption(
                        key = deg.toString(),
                        label = "${deg}°",
                        selected = rotationDegrees == deg,
                        onClick = {
                            onRotationChange(deg)
                            subPage = null
                        },
                    )
                }

            SubPage.Audio -> {
                val current = uiState.mediaProfileState.audio
                uiState.availableAudio.map { audio ->
                    SubOption(
                        key = audio.toString(),
                        label = audio.toString(),
                        selected = audio == current,
                        onClick = {
                            onAudioChange(audio)
                            subPage = null
                        },
                    )
                }
            }

            SubPage.DanmakuArea ->
                listOf(0.25f, 0.5f, 0.75f, 1f).map { value ->
                    SubOption(
                        key = value.toString(),
                        label = "${(value * 100).toInt()}%",
                        selected = abs(uiState.danmakuState.area - value) < 0.03f,
                        onClick = {
                            onDanmakuAreaChange(value)
                            subPage = null
                        },
                    )
                }

            SubPage.DanmakuSize ->
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).map { value ->
                    SubOption(
                        key = value.toString(),
                        label = "${(value * 100).toInt()}%",
                        selected = abs(uiState.danmakuState.scale - value) < 0.03f,
                        onClick = {
                            onDanmakuSizeChange(value)
                            subPage = null
                        },
                    )
                }

            SubPage.DanmakuOpacity ->
                listOf(0.2f, 0.4f, 0.6f, 0.8f, 1f).map { value ->
                    SubOption(
                        key = value.toString(),
                        label = "${(value * 100).toInt()}%",
                        selected = abs(uiState.danmakuState.opacity - value) < 0.03f,
                        onClick = {
                            onDanmakuOpacityChange(value)
                            subPage = null
                        },
                    )
                }

            SubPage.DanmakuSpeed ->
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).map { value ->
                    SubOption(
                        key = value.toString(),
                        label = "${value}x",
                        selected = abs(uiState.danmakuState.speedFactor - value) < 0.03f,
                        onClick = {
                            onDanmakuSpeedFactorChange(value)
                            subPage = null
                        },
                    )
                }
