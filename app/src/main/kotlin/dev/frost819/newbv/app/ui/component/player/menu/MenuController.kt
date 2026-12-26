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

            SubPage.SubtitleTrack -> {
                val tracks = listOf(offSubtitle) + uiState.subtitleList
                tracks.map { track ->
                    val label =
                        if (track.id == -1) {
                            "关闭"
                        } else {
                            track.langDoc.ifBlank { track.lang }.ifBlank { "字幕 ${track.id}" }
                        }
                    val isClosed = track.id == -1
                    val selected =
                        if (uiState.subtitleId == -1L) {
                            isClosed
                        } else {
                            !isClosed && track.id.toLong() == uiState.subtitleId
                        }

                    SubOption(
                        key = track.id.toString(),
                        label = label,
                        selected = selected,
                        onClick = {
                            onSubtitleChange(track)
                            subPage = null
                        },
                    )
                }
            }

            SubPage.SubtitleSize ->
                listOf(24, 32, 40, 48, 56, 64).map { size ->
                    SubOption(
                        key = size.toString(),
                        label = size.toString(),
                        selected = uiState.subtitleState.fontSize == size,
                        onClick = {
                            onSubtitleSizeChange(size)
                            subPage = null
                        },
                    )
                }

            SubPage.SubtitleOpacity ->
                listOf(0.2f, 0.4f, 0.6f, 0.8f, 1f).map { value ->
                    SubOption(
                        key = value.toString(),
                        label = "${(value * 100).toInt()}%",
                        selected = abs(uiState.subtitleState.opacity - value) < 0.03f,
                        onClick = {
                            onSubtitleBackgroundOpacityChange(value)
                            subPage = null
                        },
                    )
                }

            SubPage.SubtitlePadding ->
                listOf(0, 10, 20, 30, 40).map { padding ->
                    SubOption(
                        key = padding.toString(),
                        label = padding.toString(),
                        selected = uiState.subtitleState.bottomPadding == padding,
                        onClick = {
                            onSubtitleBottomPadding(padding)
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
                            key = "aspect",
                            title = "画面比例",
                            value = aspectText,
                            showArrow = true,
                            onClick = { subPage = SubPage.Aspect },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "quality",
                            title = "分辨率",
                            value = qualityText,
                            showArrow = true,
                            onClick = { subPage = SubPage.Quality },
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
                            key = "audio_tip",
                            title = "音量均衡 / 音量增益 / 睡眠定时",
                            subtitle = "当前 newBV 播放器状态暂未提供这些底层字段",
                            value = "暂未启用",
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

            NavCategory.Subtitle -> {
                val tracks = listOf(offSubtitle) + uiState.subtitleList
                val currentTrack =
                    tracks.firstOrNull { it.id.toLong() == uiState.subtitleId } ?: offSubtitle
                val currentName =
                    if (uiState.subtitleId == -1L) {
                        "关闭"
                    } else {
                        currentTrack.langDoc.ifBlank { currentTrack.lang }.ifBlank { "关闭" }
                    }

                buildList {
                    add(
                        SettingSpec(
                            key = "subtitle_track",
                            title = "字幕轨道",
                            value = currentName,
                            showArrow = true,
                            onClick = { subPage = SubPage.SubtitleTrack },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_size",
                            title = "样式 / 字号",
                            value = "${uiState.subtitleState.fontSize}",
                            showArrow = true,
                            onClick = { subPage = SubPage.SubtitleSize },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_opacity",
                            title = "背景不透明度",
                            value = "${(uiState.subtitleState.opacity * 100).toInt()}%",
                            showArrow = true,
                            onClick = { subPage = SubPage.SubtitleOpacity },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_padding",
                            title = "底部间距",
                            value = "${uiState.subtitleState.bottomPadding}",
                            showArrow = true,
                            onClick = { subPage = SubPage.SubtitlePadding },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_tip",
                            title = "时间偏移 / 本地字幕",
                            subtitle = "当前 newBV 字幕模块暂未提供这些功能",
                            value = "暂未启用",
                        ),
                    )
                }
            }

            NavCategory.Other -> {
                buildList {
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

    Surface(
        modifier =
            Modifier
                .padding(end = 28.dp, top = 28.dp, bottom = 28.dp)
                .width(PanelWidth)
                .fillMaxHeight()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp &&
                        event.key == Key.Back &&
                        subPage != null
                    ) {
                        subPage = null
                        true
                    } else {
                        false
                    }
                },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(24.dp)),
        colors =
            SurfaceDefaults.colors(
                containerColor = PanelColor,
                contentColor = ItemTextColor,
            ),
    ) {
        CompositionLocalProvider(
            LocalMenuFocusStateData provides MenuFocusStateData(focusState = focusState),
        ) {
            val currentPage = subPage
            if (currentPage != null) {
                val options = optionsFor(currentPage)
                val selectedIndex = options.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: 0

                LaunchedEffect(currentPage) {
                    delay(60)
                    runCatching { subFocusRequester.requestFocus() }
                }

                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = currentPage.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ItemTextColor,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(Modifier.height(14.dp))

                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (options.isEmpty()) {
                            Text(
                                text = "暂无可选项",
                                color = ItemSubTextColor,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        } else {
                            options.forEachIndexed { index, option ->
                                SubOptionRow(
                                    option = option,
                                    modifier =
                                        Modifier.then(
                                            if (index == selectedIndex) {
                                                Modifier.focusRequester(subFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .width(118.dp)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyUp) {
                                        if (event.key == Key.Enter ||
                                            event.key == Key.DirectionCenter
                                        ) {
                                            return@onPreviewKeyEvent false
                                        }
                                        return@onPreviewKeyEvent true
                                    }
                                    if (event.key == Key.DirectionRight) {
                                        focusState = MenuFocusState.Menu
                                        runCatching { rightFirstFocusRequester.requestFocus() }
                                        return@onPreviewKeyEvent true
                                    }
                                    false
                                },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NavCategory.entries.forEachIndexed { index, category ->
                            val selected = selectedCategory == category
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .then(
                                            if (index == 0) {
                                                Modifier.focusRequester(navFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .onFocusChanged {
                                            if (it.hasFocus) {
                                                selectedCategory = category
                                                focusState = MenuFocusState.MenuNav
                                            }
                                        }
                                        .touchClickable(
                                            onClick = {
                                                selectedCategory = category
                                                focusState = MenuFocusState.Menu
                                                runCatching {
                                                    rightFirstFocusRequester.requestFocus()
                                                }
                                            },
                                        ),
                                onClick = {
                                    selectedCategory = category
                                    focusState = MenuFocusState.Menu
                                    runCatching { rightFirstFocusRequester.requestFocus() }
                                },
                                shape =
                                    ClickableSurfaceDefaults.shape(
                                        shape = RoundedCornerShape(22.dp),
                                    ),
                                colors =
                                    ClickableSurfaceDefaults.colors(
                                        containerColor =
                                            if (selected) NavSelectedColor else Color.Transparent,
                                        contentColor =
                                            if (selected) NavSelectedTextColor else NavTextColor,
                                        focusedContainerColor =
                                            if (selected) NavSelectedColor else NavFocusBg,
                                        focusedContentColor =
                                            if (selected) NavSelectedTextColor else ItemTextColor,
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight =
                                            if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        settings.forEachIndexed { index, spec ->
                            SettingRow(
                                modifier =
                                    Modifier.then(
                                        if (index == 0) {
                                            Modifier.focusRequester(rightFirstFocusRequester)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                spec = spec,
                                focusedKey = focusedKey,
                                onFocused = { focusedKey = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubOptionRow(
    option: SubOption,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = option.onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor =
                    if (option.selected) {
                        ItemFocusColor.copy(alpha = 0.55f)
                    } else {
                        Color.Transparent
                    },
                contentColor = ItemTextColor,
                focusedContainerColor = ItemFocusColor,
                focusedContentColor = ItemTextColor,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (option.selected) "✓" else "  ",
                style = MaterialTheme.typography.titleMedium,
                color = ItemTextColor,
                modifier = Modifier.width(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleMedium,
                color = ItemTextColor,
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
    modifier: Modifier = Modifier,
) {
    val focused = focusedKey == spec.key

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFocused(spec.key) }
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.DirectionLeft -> {
                            val action = spec.onLeft
                            if (action != null) {
                                if (event.type == KeyEventType.KeyDown) action()
                                true
                            } else {
                                false
                            }
                        }

                        Key.DirectionRight -> {
                            val action = spec.onRight
                            if (action != null) {
                                if (event.type == KeyEventType.KeyDown) action()
                                true
                            } else {
                                false
                            }
                        }

                        else -> false
                    }
                }
                .touchClickable(onClick = spec.onClick),
        onClick = spec.onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor =
                    when {
                        focused -> ItemFocusColor
                        spec.selected -> ItemFocusColor.copy(alpha = 0.55f)
                        else -> Color.Transparent
                    },
                contentColor = ItemTextColor,
                focusedContainerColor = ItemFocusColor,
                focusedContentColor = ItemTextColor,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ItemTextColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!spec.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = spec.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ItemSubTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Text(
                text = spec.value,
                style = MaterialTheme.typography.titleMedium,
                color = ItemValueColor,
                maxLines = 1,
            )

            if (spec.showArrow) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = ItemValueColor,
                )
            }
        }
    }
}
