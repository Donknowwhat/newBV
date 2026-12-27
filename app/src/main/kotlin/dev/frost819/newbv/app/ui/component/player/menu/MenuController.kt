package dev.frost819.newbv.app.ui.component.player.menu

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.frost819.newbv.app.entity.player.VideoAspectRatio
import dev.frost819.newbv.app.skip.SkipAssistantPrefs
import dev.frost819.newbv.app.skip.SkipServerEditDialog
import dev.frost819.newbv.app.skip.SubmitSkipSegmentDialog
import dev.frost819.newbv.app.ui.state.player.PlayerUiState
import dev.frost819.newbv.app.viewmodel.player.LocalMenuFocusStateData
import dev.frost819.newbv.app.viewmodel.player.MenuFocusState
import dev.frost819.newbv.app.viewmodel.player.MenuFocusStateData
import dev.frost819.newbv.biliapi.entity.video.Subtitle
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.data.datastore.Audio
import dev.frost819.newbv.data.datastore.DanmakuType
import dev.frost819.newbv.data.datastore.VideoCodec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

private val NavPaneBg = Color(0xFF1E1F22)
private val RightPaneBg = Color.Black
private val FocusBg = Color.White
private val FocusBlue = Color(0xFF6FD8FF)
private val FocusTextDark = Color(0xFF15222C)

private val NavSelectedBg = Color(0xFF2B2D31)
private val NavTextColor = Color(0xFFD7E1EA)
private val ItemTextColor = Color(0xFFF0F5FA)
private val ItemSubTextColor = Color(0xFFA5B2BF)
private val ItemValueColor = Color(0xFFD6E1EB)

private val PanelWidth = 400.dp

private enum class NavCategory(val title: String) {
    Picture("画质"),
    PlaySpeed("倍速"),
    Audio("声音"),
    Danmaku("弹幕"),
    Other("其它"),
}

private enum class SubPage(val title: String) {
    Quality("画质"),
    Aspect("屏幕比例"),
    Codec("编码"),
    Rotation("旋转"),
    Audio("音轨"),
    DanmakuArea("显示区域"),
    DanmakuSize("字号"),
    DanmakuOpacity("不透明度"),
    DanmakuSpeed("弹幕速度"),
    DanmakuAiLevel("AI 云屏蔽等级"),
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
        n.contains("stretch") || n.contains("fill") -> "拉伸"
        n.contains("16") && n.contains("9") -> "16:9"
        n.contains("4") && n.contains("3") -> "4:3"
        n.contains("21") && n.contains("9") -> "21:9"
        n.contains("fit") -> "适应屏幕"
        n.contains("crop") -> "裁剪铺满"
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

private fun aspectLabelOrder(label: String): Int =
    when (label) {
        "默认" -> 0
        "拉伸" -> 1
        "16:9" -> 2
        "4:3" -> 3
        "21:9" -> 4
        "适应屏幕" -> 5
        "裁剪铺满" -> 6
        "原始大小" -> 7
        else -> 8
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
    currentTimeMs: Long = 0L,
    totalDurationMs: Long = 0L,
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
                show = show,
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
                currentTimeMs = currentTimeMs,
                totalDurationMs = totalDurationMs,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun MenuControllerContent(
    show: Boolean,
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
    currentTimeMs: Long,
    totalDurationMs: Long,
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(NavCategory.Picture) }
    var focusState by remember { mutableStateOf(MenuFocusState.Menu) }
    var focusedKey by remember { mutableStateOf<String?>(null) }
    var subPage by remember { mutableStateOf<SubPage?>(null) }
    var openedAt by remember { mutableStateOf(0L) }

    var skipEnabled by remember { mutableStateOf(SkipAssistantPrefs.isEnabled(context)) }
    var skipPrompt by remember { mutableStateOf(SkipAssistantPrefs.isPromptMode(context)) }
    var serverDisplay by remember { mutableStateOf(SkipAssistantPrefs.serverUrl(context)) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }

    var audioNormalize by remember { mutableStateOf(AudioEnhancementManager.isNormalizeEnabled(context)) }
    var audioGainDb by remember { mutableIntStateOf(AudioEnhancementManager.getGainDb(context)) }
    var sleepMinutes by remember { mutableIntStateOf(AudioEnhancementManager.getSleepMinutes(context)) }
    var sleepRemainSec by remember { mutableIntStateOf(AudioEnhancementManager.getRemainingSeconds()) }

    val scope = rememberCoroutineScope()
    val navFocusRequester = remember { FocusRequester() }
    val subFocusRequester = remember { FocusRequester() }
    val rightFirstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(show) {
        if (show) {
            openedAt = SystemClock.uptimeMillis()
            selectedCategory = NavCategory.Picture
            subPage = null
            focusedKey = null
            focusState = MenuFocusState.Menu
            skipEnabled = SkipAssistantPrefs.isEnabled(context)
            skipPrompt = SkipAssistantPrefs.isPromptMode(context)
            serverDisplay = SkipAssistantPrefs.serverUrl(context)
            audioNormalize = AudioEnhancementManager.isNormalizeEnabled(context)
            audioGainDb = AudioEnhancementManager.getGainDb(context)
            sleepMinutes = AudioEnhancementManager.getSleepMinutes(context)
            sleepRemainSec = AudioEnhancementManager.getRemainingSeconds()
            delay(140)
            focusedKey = "quality"
            runCatching { rightFirstFocusRequester.requestFocus() }
        } else {
            focusedKey = null
            subPage = null
        }
    }

    LaunchedEffect(show) {
        while (show) {
            sleepRemainSec = AudioEnhancementManager.getRemainingSeconds()
            if (sleepRemainSec <= 0 && sleepMinutes > 0 && !AudioEnhancementManager.isTimerActive()) {
                sleepMinutes = 0
            }
            delay(1000L)
        }
    }

    LaunchedEffect(selectedCategory) {
        if (subPage == null && show) {
            focusedKey = "quality"
        }
    }

    LaunchedEffect(subPage) {
        if (show && subPage != null) {
            delay(60)
            runCatching { subFocusRequester.requestFocus() }
        }
    }

    fun optionsFor(page: SubPage): List<SubOption> =
        when (page) {
            SubPage.Aspect -> {
                VideoAspectRatio.entries
                    .sortedBy { aspectLabelOrder(it.toChineseLabel()) }
                    .map { ratio ->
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

            SubPage.DanmakuAiLevel ->
                (0..3).map { level ->
                    SubOption(
                        key = level.toString(),
                        label = level.toString(),
                        selected = uiState.danmakuState.aiCloudLevel == level,
                        onClick = {
                            onDanmakuAiCloudLevelChange(level)
                            subPage = null
                        },
                    )
                }

            SubPage.PlayMode ->
                listOf(
                    SubOption(
                        key = "order",
                        label = "顺序播放",
                        selected = !isLooping,
                        onClick = {
                            if (isLooping) onToggleLoop()
                            subPage = null
                        },
                    ),
                    SubOption(
                        key = "loop",
                        label = "单集循环",
                        selected = isLooping,
                        onClick = {
                            if (!isLooping) onToggleLoop()
                            subPage = null
                        },
                    ),
                )
        }

    val settings: List<SettingSpec> =
        when (selectedCategory) {
            NavCategory.Picture -> {
                val currentQualityId = uiState.mediaProfileState.qualityId
                val qualityText =
                    uiState.availableQuality[currentQualityId] ?: currentQualityId.toString()
                val codecText = uiState.mediaProfileState.videoCodec.toChineseLabel()
                val aspectText = uiState.aspectRatio.toChineseLabel()

                buildList {
                    add(
                        SettingSpec(
                            key = "quality",
                            title = "画质",
                            value = qualityText,
                            showArrow = true,
                            onClick = { subPage = SubPage.Quality },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "aspect",
                            title = "屏幕比例",
                            value = aspectText,
                            showArrow = true,
                            onClick = { subPage = SubPage.Aspect },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "codec",
                            title = "编码",
                            value = codecText,
                            showArrow = true,
                            onClick = { subPage = SubPage.Codec },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "rotation",
                            title = "旋转",
                            subtitle = "旋转和镜像只用于这次播放",
                            value = "${rotationDegrees}°",
                            showArrow = true,
                            onClick = { subPage = SubPage.Rotation },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "mirror",
                            title = "镜像翻转",
                            value = if (mirrored) "开启" else "关闭",
                            onClick = { onMirrorChange(!mirrored) },
                        ),
                    )
                }
            }

            NavCategory.PlaySpeed -> {
                val speed = uiState.playSpeed
                val speedText = "${round(speed * 100f) / 100f}x"

                buildList {
                    add(
                        SettingSpec(
                            key = "speed_fine",
                            title = "微调",
                            subtitle = "左右键按一下 0.05，确认键回到 1.0x",
                            value = "－  $speedText  ＋",
                            onLeft = {
                                onPlaySpeedChange((speed - 0.05f).coerceAtLeast(0.5f))
                            },
                            onRight = {
                                onPlaySpeedChange((speed + 0.05f).coerceAtMost(3.0f))
                            },
                            onClick = { onPlaySpeedChange(1f) },
                        ),
                    )

                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f).forEach { item ->
                        val selected = abs(speed - item) < 0.03f
                        add(
                            SettingSpec(
                                key = "speed_$item",
                                title = if (selected) "✓  ${item}x" else "${item}x",
                                subtitle = if (selected) "只用于这次播放" else null,
                                selected = selected,
                                onClick = { onPlaySpeedChange(item) },
                            ),
                        )
                    }

                    add(
                        SettingSpec(
                            key = "speed_reset",
                            title = "恢复默认常用",
                            onClick = { onPlaySpeedChange(1f) },
                        ),
                    )
                }
            }

            NavCategory.Audio -> {
                val currentAudio = uiState.mediaProfileState.audio
                buildList {
                    add(
                        SettingSpec(
                            key = "audio_track",
                            title = "音轨",
                            subtitle = "切换当前视频音轨",
                            value = currentAudio.toString(),
                            showArrow = true,
                            onClick = { subPage = SubPage.Audio },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "audio_normalize",
                            title = "音量均衡",
                            subtitle = if (audioNormalize) "已开启，自动补偿过低音量" else "已关闭，点击切换开启/关闭",
                            value = if (audioNormalize) "开启" else "关闭",
                            onClick = {
                                audioNormalize = !audioNormalize
                                AudioEnhancementManager.setNormalizeEnabled(context, audioNormalize)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "audio_gain",
                            title = "音量增益",
                            subtitle = "点击循环切换：0 / +2 / +4 / +6 / +8 / +10 / +12 dB",
                            value = if (audioGainDb <= 0) "0 dB" else "+$audioGainDb dB",
                            onClick = {
                                audioGainDb = AudioEnhancementManager.nextGainDb(context)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "audio_sleep_timer",
                            title = "睡眠定时",
                            subtitle =
                                if (sleepMinutes > 0 && sleepRemainSec > 0) {
                                    "倒计时结束后自动暂停播放（剩余 ${AudioEnhancementManager.formatSeconds(sleepRemainSec)}）"
                                } else {
                                    "点击循环切换：关闭 / 15 / 30 / 45 / 60 分钟"
                                },
                            value = if (sleepMinutes <= 0) "关闭" else "$sleepMinutes 分钟",
                            onClick = {
                                sleepMinutes = AudioEnhancementManager.nextSleepMinutes(context)
                                sleepRemainSec = AudioEnhancementManager.getRemainingSeconds()
                            },
                        ),
                    )
                }
            }

            NavCategory.Danmaku -> {
                val danmakuOn = uiState.danmakuState.enabledTypes.isNotEmpty()

                buildList {
                    add(
                        SettingSpec(
                            key = "danmaku_switch",
                            title = "显示弹幕",
                            value = if (danmakuOn) "开启" else "关闭",
                            onClick = {
                                if (danmakuOn) {
                                    onDanmakuSwitchChange(emptyList())
                                } else {
                                    onDanmakuSwitchChange(DanmakuType.entries.toList())
                                }
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_area",
                            title = "显示区域",
                            value = "${(uiState.danmakuState.area * 100).toInt()}%",
                            showArrow = true,
                            onClick = { subPage = SubPage.DanmakuArea },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_size",
                            title = "字号",
                            value = "${(uiState.danmakuState.scale * 100).toInt()}%",
                            showArrow = true,
                            onClick = { subPage = SubPage.DanmakuSize },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_opacity",
                            title = "不透明度",
                            value = "${(uiState.danmakuState.opacity * 100).toInt()}%",
                            showArrow = true,
                            onClick = { subPage = SubPage.DanmakuOpacity },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_speed",
                            title = "弹幕速度",
                            value = "${uiState.danmakuState.speedFactor}x",
                            showArrow = true,
                            onClick = { subPage = SubPage.DanmakuSpeed },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_mask",
                            title = "弹幕蒙版",
                            value = if (uiState.danmakuState.maskEnabled) "开启" else "关闭",
                            onClick = { onDanmakuMaskChange(!uiState.danmakuState.maskEnabled) },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_block_colorful",
                            title = "屏蔽彩色弹幕",
                            value =
                                if (uiState.danmakuState.blockColorfulEnabled) "开启" else "关闭",
                            onClick = {
                                onDanmakuBlockColorfulEnabledChange(
                                    !uiState.danmakuState.blockColorfulEnabled,
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_block_repeat",
                            title = "合并重复弹幕",
                            subtitle = "同样的弹幕只显示一次",
                            value =
                                if (uiState.danmakuState.blockRepeatEnabled) "开启" else "关闭",
                            onClick = {
                                onDanmakuBlockRepeatEnabledChange(
                                    !uiState.danmakuState.blockRepeatEnabled,
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_user_filter",
                            title = "用户规则屏蔽",
                            subtitle = "已配置 ${uiState.danmakuState.userFilterRuleCount} 条规则",
                            value =
                                if (uiState.danmakuState.blockByUserFilterEnabled) "开启" else "关闭",
                            onClick = {
                                onDanmakuBlockByUserFilterEnabledChange(
                                    !uiState.danmakuState.blockByUserFilterEnabled,
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_ai_level",
                            title = "AI 云屏蔽等级",
                            value = uiState.danmakuState.aiCloudLevel.toString(),
                            showArrow = true,
                            onClick = { subPage = SubPage.DanmakuAiLevel },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_tip",
                            title = "粗体 / 行高 / 密度",
                            subtitle = "当前 newBV 弹幕状态暂未提供这些字段",
                            value = "暂未启用",
                        ),
                    )
                }
            }

            NavCategory.Other -> {
                buildList {
                    add(
                        SettingSpec(
                            key = "skip_assistant",
                            title = "空降助手",
                            subtitle = "自动跳过广告/赞助/片头片尾",
                            value = if (skipEnabled) "开启" else "关闭",
                            onClick = {
                                skipEnabled = !skipEnabled
                                SkipAssistantPrefs.setEnabled(context, skipEnabled)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "skip_assistant_mode",
                            title = "跳过方式",
                            subtitle = "自动跳过或提示确认",
                            value = if (skipPrompt) "提示确认" else "自动跳过",
                            onClick = {
                                skipPrompt = !skipPrompt
                                SkipAssistantPrefs.setPromptMode(context, skipPrompt)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "submit_skip_segment",
                            title = "提交空降片段",
                            subtitle = "标注并上传当前视频的空降时间段",
                            value = "打开",
                            showArrow = true,
                            onClick = { showSubmitDialog = true },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "skip_assistant_server",
                            title = "自定义服务器",
                            subtitle = serverDisplay,
                            value = "编辑",
                            showArrow = true,
                            onClick = { showServerDialog = true },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "play_mode",
                            title = "播放模式",
                            value = if (isLooping) "单集循环" else "顺序播放",
                            showArrow = true,
                            onClick = { subPage = SubPage.PlayMode },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "debug_info",
                            title = "调试信息",
                            value = if (showDebugInfo) "开启" else "关闭",
                            onClick = onToggleDebugInfo,
                        ),
                    )
                }
            }
        }

    Box(
        modifier =
            Modifier
                .padding(end = 28.dp, top = 28.dp, bottom = 28.dp)
                .width(PanelWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(22.dp))
                .background(if (subPage != null) RightPaneBg else NavPaneBg)
                .onPreviewKeyEvent { event ->
                    val isConfirm =
                        event.key == Key.Enter || event.key == Key.DirectionCenter
                    if (isConfirm && event.type == KeyEventType.KeyDown) {
                        val elapsed = SystemClock.uptimeMillis() - openedAt
                        if (elapsed < 350L || event.nativeKeyEvent.repeatCount > 0) {
                            return@onPreviewKeyEvent true
                        }
                    }
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.Back &&
                        subPage != null
                    ) {
                        subPage = null
                        focusState = MenuFocusState.Menu
                        focusedKey = "quality"
                        scope.launch {
                            delay(50)
                            runCatching { rightFirstFocusRequester.requestFocus() }
                        }
                        true
                    } else {
                        false
                    }
                },
    ) {
        CompositionLocalProvider(
            LocalMenuFocusStateData provides MenuFocusStateData(focusState = focusState),
        ) {
            val currentPage = subPage
            if (currentPage != null) {
                val options = optionsFor(currentPage)
                val selectedIndex = options.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: 0

                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(RightPaneBg)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = currentPage.title,
                        color = ItemTextColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(options, key = { _, option -> option.key }) { index, option ->
                            SubOptionRow(
                                option = option,
                                modifier =
                                    if (index == selectedIndex) {
                                        Modifier.focusRequester(subFocusRequester)
                                    } else {
                                        Modifier
                                    },
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(NavPaneBg),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier =
                            Modifier
                                .width(96.dp)
                                .fillMaxHeight()
                                .background(NavPaneBg)
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NavCategory.entries.forEachIndexed { index, category ->
                            val selected = selectedCategory == category
                            var navFocused by remember(category) { mutableStateOf(false) }
                            val shape = RoundedCornerShape(18.dp)

                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .shadow(
                                            elevation = if (navFocused) 12.dp else 0.dp,
                                            shape = shape,
                                            ambientColor = FocusBlue,
                                            spotColor = FocusBlue,
                                        )
                                        .clip(shape)
                                        .background(
                                            when {
                                                navFocused -> FocusBg
                                                selected -> NavSelectedBg
                                                else -> Color.Transparent
                                            },
                                        )
                                        .border(
                                            width = if (navFocused) 2.dp else 0.dp,
                                            color =
                                                if (navFocused) FocusBlue else Color.Transparent,
                                            shape = shape,
                                        )
                                        .then(
                                            if (index == 0) {
                                                Modifier.focusRequester(navFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .onFocusChanged {
                                            navFocused = it.isFocused
                                            if (it.isFocused) {
                                                selectedCategory = category
                                                focusState = MenuFocusState.MenuNav
                                            }
                                        }
                                        .onPreviewKeyEvent { event ->
                                            if (event.type == KeyEventType.KeyDown) {
                                                when (event.key) {
                                                    Key.DirectionRight,
                                                    Key.DirectionCenter,
                                                    Key.Enter,
                                                    -> {
                                                        selectedCategory = category
                                                        focusState = MenuFocusState.Menu
                                                        focusedKey = "quality"
                                                        scope.launch {
                                                            delay(50)
                                                            runCatching {
                                                                rightFirstFocusRequester.requestFocus()
                                                            }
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
                                                selectedCategory = category
                                                focusState = MenuFocusState.Menu
                                                focusedKey = "quality"
                                                scope.launch {
                                                    delay(50)
                                                    runCatching {
                                                        rightFirstFocusRequester.requestFocus()
                                                    }
                                                }
                                            },
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = category.title,
                                    color =
                                        if (navFocused) FocusTextDark else NavTextColor,
                                    fontSize = 13.sp,
                                    fontWeight =
                                        if (selected || navFocused) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(RightPaneBg)
                                .padding(horizontal = 10.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(settings, key = { _, spec -> spec.key }) { index, spec ->
                            SettingRow(
                                modifier =
                                    if (index == 0) {
                                        Modifier.focusRequester(rightFirstFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                spec = spec,
                                focusedKey = focusedKey,
                                onFocused = {
                                    focusedKey = it
                                    focusState = MenuFocusState.Menu
                                },
                                onFocusToNav = {
                                    focusState = MenuFocusState.MenuNav
                                    runCatching { navFocusRequester.requestFocus() }
                                },
                            )
                        }
                    }
                }
            }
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

        if (showSubmitDialog) {
            SubmitSkipSegmentDialog(
                uiState = uiState,
                currentTime = currentTimeMs,
                totalDuration = totalDurationMs,
                onDismiss = { showSubmitDialog = false },
            )
        }
    }
}

@Composable
private fun SubOptionRow(
    option: SubOption,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (focused) 12.dp else 0.dp,
                    shape = shape,
                    ambientColor = FocusBlue,
                    spotColor = FocusBlue,
                )
                .clip(shape)
                .background(if (focused) FocusBg else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) FocusBlue else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.nativeKeyEvent.repeatCount == 0 &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        option.onClick()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = option.onClick)
                .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (option.selected) "✓" else "  ",
                color = if (focused) FocusTextDark else ItemTextColor,
                fontSize = 13.sp,
                modifier = Modifier.width(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = option.label,
                color = if (focused) FocusTextDark else ItemTextColor,
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingRow(
    spec: SettingSpec,
    focusedKey: String?,
    onFocused: (String) -> Unit,
    onFocusToNav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focused = focusedKey == spec.key
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (focused) 12.dp else 0.dp,
                    shape = shape,
                    ambientColor = FocusBlue,
                    spotColor = FocusBlue,
                )
                .clip(shape)
                .background(if (focused) FocusBg else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) FocusBlue else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { if (it.isFocused) onFocused(spec.key) }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> {
                            val action = spec.onLeft
                            if (action != null) {
                                action()
                            } else {
                                onFocusToNav()
                            }
                            true
                        }

                        Key.DirectionRight -> {
                            val action = spec.onRight
                            if (action != null) {
                                action()
                                true
                            } else if (spec.showArrow) {
                                spec.onClick()
                                true
                            } else {
                                false
                            }
                        }

                        Key.DirectionCenter, Key.Enter -> {
                            if (event.nativeKeyEvent.repeatCount == 0) {
                                spec.onClick()
                            }
                            true
                        }

                        else -> false
                    }
                }
                .focusable()
                .touchClickable(onClick = spec.onClick)
                .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    color = if (focused) FocusTextDark else ItemTextColor,
                    fontSize = 13.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!spec.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.subtitle,
                        color = if (focused) Color(0xFF3A4A57) else ItemSubTextColor,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = spec.value,
                color = if (focused) FocusTextDark else ItemValueColor,
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )

            if (spec.showArrow) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "›",
                    color = if (focused) FocusTextDark else ItemValueColor,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

private object AudioEnhancementManager {
    private const val PREF_NAME = "audio_enhancement_prefs"
    private const val KEY_NORMALIZE = "normalize_enabled"
    private const val KEY_GAIN_DB = "gain_db"
    private const val KEY_SLEEP_MINUTES = "sleep_minutes"

    private val gainPresets = listOf(0, 2, 4, 6, 8, 10, 12)
    private val sleepPresets = listOf(0, 15, 30, 45, 60)

    private var enhancer: LoudnessEnhancer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var sleepEndElapsedMs: Long = 0L
    private var sleepRunnable: Runnable? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isNormalizeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NORMALIZE, false)

    fun setNormalizeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NORMALIZE, enabled).apply()
        applyEnhancer(context)
    }

    fun getGainDb(context: Context): Int =
        prefs(context).getInt(KEY_GAIN_DB, 0).coerceIn(0, 12)

    fun nextGainDb(context: Context): Int {
        val current = getGainDb(context)
        val idx = gainPresets.indexOf(current).let { if (it < 0) 0 else it }
        val next = gainPresets[(idx + 1) % gainPresets.size]
        prefs(context).edit().putInt(KEY_GAIN_DB, next).apply()
        applyEnhancer(context)
        return next
    }

    private fun applyEnhancer(context: Context) {
        runCatching {
            val normalize = isNormalizeEnabled(context)
            val gainDb = getGainDb(context)
            val totalDb = (if (normalize) 4 else 0) + gainDb
            if (totalDb <= 0) {
                enhancer?.enabled = false
                return
            }
            if (enhancer == null) {
                enhancer = LoudnessEnhancer(0)
            }
            enhancer?.setTargetGain((totalDb * 100).coerceAtMost(1500))
            enhancer?.enabled = true
        }
    }

    fun getSleepMinutes(context: Context): Int =
        prefs(context).getInt(KEY_SLEEP_MINUTES, 0)

    fun nextSleepMinutes(context: Context): Int {
        val current = getSleepMinutes(context)
        val idx = sleepPresets.indexOf(current).let { if (it < 0) 0 else it }
        val next = sleepPresets[(idx + 1) % sleepPresets.size]
        prefs(context).edit().putInt(KEY_SLEEP_MINUTES, next).apply()
        if (next <= 0) {
            cancelTimer()
        } else {
            startTimer(context, next)
        }
        return next
    }

    private fun startTimer(context: Context, minutes: Int) {
        cancelTimer()
        val appContext = context.applicationContext
        sleepEndElapsedMs = SystemClock.elapsedRealtime() + minutes * 60_000L
        val runnable =
            object : Runnable {
                override fun run() {
                    val remain = sleepEndElapsedMs - SystemClock.elapsedRealtime()
                    if (remain <= 0L) {
                        sleepEndElapsedMs = 0L
                        sleepRunnable = null
                        prefs(appContext).edit().putInt(KEY_SLEEP_MINUTES, 0).apply()
                        pausePlayback(appContext)
                    } else {
                        handler.postDelayed(this, 1000L)
                    }
                }
            }
        sleepRunnable = runnable
        handler.postDelayed(runnable, 1000L)
    }

    private fun cancelTimer() {
        sleepRunnable?.let { handler.removeCallbacks(it) }
        sleepRunnable = null
        sleepEndElapsedMs = 0L
    }

    fun isTimerActive(): Boolean = sleepEndElapsedMs > 0L

    fun getRemainingSeconds(): Int {
        if (sleepEndElapsedMs <= 0L) return 0
        return ((sleepEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L) / 1000L).toInt()
    }

    fun formatSeconds(totalSec: Int): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(m, s)
    }

    private fun pausePlayback(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
            val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
            am.dispatchMediaKeyEvent(down)
            am.dispatchMediaKeyEvent(up)
        }
        Toast.makeText(context, "睡眠定时已到，已暂停播放", Toast.LENGTH_SHORT).show()
    }
}
