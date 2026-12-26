package dev.frost819.newbv.app.ui.component.player.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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

private val PanelWidth = 480.dp
private val PanelMaxHeight = 340.dp
private val ContentMaxHeight = 316.dp

private enum class NavCategory(val title: String) {
    Picture("画面"),
    PlaySpeed("倍速"),
    Audio("声音"),
    Danmaku("弹幕"),
    Subtitle("字幕"),
    Other("其他"),
}

private data class SettingSpec(
    val key: String,
    val title: String,
    val subtitle: String? = null,
    val value: String = "",
    val showArrow: Boolean = false,
    val selected: Boolean = false,
    val onClick: () -> Unit = {},
)

private fun VideoAspectRatio.toChineseLabel(): String {
    val n = name.lowercase()
    return when {
        n.contains("default") || n.contains("auto") -> "默认"
        n.contains("16") && n.contains("9") -> "16:9"
        n.contains("4") && n.contains("3") -> "4:3"
        n.contains("21") && n.contains("9") -> "21:9"
        n.contains("fill") || n.contains("stretch") -> "拉伸填充"
        n.contains("fit") || n.contains("crop") -> "裁剪适应"
        n.contains("origin") || n.contains("original") -> "原始比例"
        else -> "默认"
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

private fun <T> List<T>.nextAfter(current: T?): T? {
    if (isEmpty()) return null
    val idx = indexOf(current)
    return this[((idx + 1) % size + size) % size]
}

private fun nextFloat(current: Float, steps: List<Float>): Float {
    val idx = steps.indexOfFirst { abs(it - current) < 0.03f }
    return steps[((idx + 1) % steps.size + steps.size) % steps.size]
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

    val navFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { navFocusRequester.requestFocus() }
    }

    val settings: List<SettingSpec> =
        when (selectedCategory) {
            NavCategory.Picture -> {
                val qualityIds = uiState.availableQuality.keys.toList()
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
                            onClick = {
                                VideoAspectRatio.entries.nextAfter(uiState.aspectRatio)?.let(
                                    onAspectRatioChange,
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "quality",
                            title = "分辨率",
                            value = qualityText,
                            showArrow = true,
                            onClick = {
                                qualityIds.nextAfter(currentQualityId)?.let(onResolutionChange)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "codec",
                            title = "编码",
                            value = codecText,
                            showArrow = true,
                            onClick = {
                                uiState.availableVideoCodec.nextAfter(
                                    uiState.mediaProfileState.videoCodec,
                                )?.let(onCodecChange)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "rotation",
                            title = "旋转",
                            subtitle = "旋转和镜像只用于这次播放",
                            value = "${rotationDegrees}°",
                            onClick = { onRotationChange((rotationDegrees + 90) % 360) },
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
                            subtitle = "每按一下 0.05，长按连续改；确认键回到 1.0x",
                            value = "－  $speedText  ＋",
                            onClick = {
                                val next =
                                    if (speed >= 3.0f) {
                                        0.5f
                                    } else {
                                        (speed + 0.05f).coerceAtMost(3.0f)
                                    }
                                onPlaySpeedChange(next)
                            },
                        ),
                    )

                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f).forEach { item ->
                        val selected = abs(speed - item) < 0.03f
                        add(
                            SettingSpec(
                                key = "speed_$item",
                                title = "${item}x",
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
                            onClick = {
                                uiState.availableAudio.nextAfter(currentAudio)?.let(onAudioChange)
                            },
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
                val areaSteps = listOf(0.25f, 0.5f, 0.75f, 1f)
                val scaleSteps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
                val opacitySteps = listOf(0.2f, 0.4f, 0.6f, 0.8f, 1f)
                val speedSteps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f)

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
                            onClick = {
                                onDanmakuAreaChange(nextFloat(uiState.danmakuState.area, areaSteps))
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_size",
                            title = "字号",
                            value = "${(uiState.danmakuState.scale * 100).toInt()}%",
                            showArrow = true,
                            onClick = {
                                onDanmakuSizeChange(nextFloat(uiState.danmakuState.scale, scaleSteps))
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_opacity",
                            title = "不透明度",
                            value = "${(uiState.danmakuState.opacity * 100).toInt()}%",
                            showArrow = true,
                            onClick = {
                                onDanmakuOpacityChange(
                                    nextFloat(uiState.danmakuState.opacity, opacitySteps),
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "danmaku_speed",
                            title = "弹幕速度",
                            value = "${uiState.danmakuState.speedFactor}x",
                            showArrow = true,
                            onClick = {
                                onDanmakuSpeedFactorChange(
                                    nextFloat(uiState.danmakuState.speedFactor, speedSteps),
                                )
                            },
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
                            onClick = {
                                onDanmakuAiCloudLevelChange(
                                    (uiState.danmakuState.aiCloudLevel + 1) % 4,
                                )
                            },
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
                val tracks = listOf(offSubtitle) + uiState.subtitleList
                val currentTrack =
                    tracks.firstOrNull { it.id.toLong() == uiState.subtitleId } ?: offSubtitle
                val currentName =
                    if (uiState.subtitleId == -1L) {
                        "关闭"
                    } else {
                        currentTrack.langDoc.ifBlank { currentTrack.lang }.ifBlank { "关闭" }
                    }
                val sizeSteps = listOf(24, 32, 40, 48, 56, 64)
                val paddingSteps = listOf(0, 10, 20, 30, 40)

                buildList {
                    add(
                        SettingSpec(
                            key = "subtitle_track",
                            title = "字幕轨道",
                            value = currentName,
                            showArrow = true,
                            onClick = {
                                tracks.nextAfter(currentTrack)?.let(onSubtitleChange)
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_size",
                            title = "样式 / 字号",
                            value = "${uiState.subtitleState.fontSize}",
                            showArrow = true,
                            onClick = {
                                sizeSteps.nextAfter(uiState.subtitleState.fontSize)?.let(
                                    onSubtitleSizeChange,
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_opacity",
                            title = "背景不透明度",
                            value = "${(uiState.subtitleState.opacity * 100).toInt()}%",
                            showArrow = true,
                            onClick = {
                                onSubtitleBackgroundOpacityChange(
                                    nextFloat(
                                        uiState.subtitleState.opacity,
                                        listOf(0.2f, 0.4f, 0.6f, 0.8f, 1f),
                                    ),
                                )
                            },
                        ),
                    )
                    add(
                        SettingSpec(
                            key = "subtitle_padding",
                            title = "底部间距",
                            value = "${uiState.subtitleState.bottomPadding}",
                            showArrow = true,
                            onClick = {
                                paddingSteps.nextAfter(uiState.subtitleState.bottomPadding)?.let(
                                    onSubtitleBottomPadding,
                                )
                            },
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
                            onClick = onToggleLoop,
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
                .padding(end = 26.dp, top = 16.dp, bottom = 16.dp)
                .width(PanelWidth)
                .heightIn(max = PanelMaxHeight),
        shape = RoundedCornerShape(22.dp),
        colors =
            SurfaceDefaults.colors(
                containerColor = PanelColor,
                contentColor = ItemTextColor,
            ),
    ) {
        CompositionLocalProvider(
            LocalMenuFocusStateData provides MenuFocusStateData(focusState = focusState),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .width(108.dp)
                            .heightIn(max = ContentMaxHeight)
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
                                false
                            },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NavCategory.entries.forEachIndexed { index, category ->
                        val selected = selectedCategory == category
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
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
                                        },
                                    ),
                            onClick = {
                                selectedCategory = category
                                focusState = MenuFocusState.Menu
                            },
                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(17.dp)),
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
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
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
                            .heightIn(max = ContentMaxHeight)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    settings.forEach { spec ->
                        SettingRow(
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

@Composable
private fun SettingRow(
    spec: SettingSpec,
    focusedKey: String?,
    onFocused: (String) -> Unit,
) {
    val focused = focusedKey == spec.key

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFocused(spec.key) }
                .touchClickable(onClick = spec.onClick),
        onClick = spec.onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ItemTextColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!spec.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = spec.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ItemSubTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Text(
                text = spec.value,
                style = MaterialTheme.typography.bodyMedium,
                color = ItemValueColor,
                maxLines = 1,
            )

            if (spec.showArrow) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "›",
                    style = MaterialTheme.typography.bodyLarge,
                    color = ItemValueColor,
                )
            }
        }
    }
}
