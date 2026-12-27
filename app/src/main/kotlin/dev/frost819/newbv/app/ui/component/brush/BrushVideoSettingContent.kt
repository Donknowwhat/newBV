package dev.frost819.newbv.app.ui.component.brush

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import dev.frost819.newbv.core.focus.touchClickable

@Composable
fun BrushVideoSettingContent() {
    val context = LocalContext.current

    var brushEnabled by remember { mutableStateOf(BrushVideoPrefs.isEnabled(context)) }
    var portraitQ by remember { mutableIntStateOf(BrushVideoPrefs.portraitQuality(context)) }
    var landscapeQ by remember { mutableIntStateOf(BrushVideoPrefs.landscapeQuality(context)) }
    var codec by remember { mutableStateOf(BrushVideoPrefs.codecMode(context)) }
    var filterMobile by remember { mutableStateOf(BrushVideoPrefs.filterMobileVertical(context)) }
    var autoNext by remember { mutableStateOf(BrushVideoPrefs.autoNext(context)) }
    var preloadMb by remember { mutableIntStateOf(BrushVideoPrefs.preloadMb(context)) }
    var showStats by remember { mutableStateOf(BrushVideoPrefs.showStats(context)) }
    var loopOne by remember { mutableStateOf(BrushVideoPrefs.loopOne(context)) }
    var startMuted by remember { mutableStateOf(BrushVideoPrefs.startMuted(context)) }
    var speed by remember { mutableFloatStateOf(BrushVideoPrefs.playerSpeed(context)) }
    var subtitleDefault by remember { mutableStateOf(BrushVideoPrefs.subtitleDefault(context)) }
    var skipAd by remember { mutableStateOf(BrushVideoPrefs.skipAdInBrush(context)) }
    var hideUi by remember { mutableStateOf(BrushVideoPrefs.hideUiIdle(context)) }
    var autoResume by remember { mutableStateOf(BrushVideoPrefs.autoResume(context)) }

    val qualitySteps = listOf(32, 64, 80, 112)
    val qualityNames = mapOf(32 to "480P", 64 to "720P", 80 to "1080P", 112 to "4K")
    val codecModes = listOf("auto", "avc", "hevc", "av1")
    val codecNames = mapOf("auto" to "自动", "avc" to "AVC/H.264", "hevc" to "H.265/HEVC", "av1" to "AV1")
    val preloadSteps = listOf(10, 20, 30, 50)
    val speedSteps = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "刷一刷",
            style = androidx.tv.material3.MaterialTheme.typography.titleLarge,
            color = Color(0xFFF5F7FA),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "短视频刷一刷的播放、画质、编码、预加载与过滤设置",
            color = Color(0xFFB8C4D4),
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 6.dp),
        )

        BrushSettingToggleRow(
            title = "开启刷一刷",
            subtitle = if (brushEnabled) "首页显示刷一刷入口" else "隐藏刷一刷入口",
            checked = brushEnabled,
            onChange = {
                brushEnabled = it
                BrushVideoPrefs.setEnabled(context, it)
            },
        )

        BrushSettingCycleRow(
            title = "竖屏画质",
            subtitle = "竖屏/短视频播放画质（与横屏分开）",
            value = qualityNames[portraitQ] ?: "$portraitQ",
            onClick = {
                val idx = qualitySteps.indexOf(portraitQ).let { if (it < 0) 0 else it }
                portraitQ = qualitySteps[(idx + 1) % qualitySteps.size]
                BrushVideoPrefs.setPortraitQuality(context, portraitQ)
            },
        )

        BrushSettingCycleRow(
            title = "横屏画质",
            subtitle = "横屏视频播放画质（与竖屏分开）",
            value = qualityNames[landscapeQ] ?: "$landscapeQ",
            onClick = {
                val idx = qualitySteps.indexOf(landscapeQ).let { if (it < 0) 0 else it }
                landscapeQ = qualitySteps[(idx + 1) % qualitySteps.size]
                BrushVideoPrefs.setLandscapeQuality(context, landscapeQ)
            },
        )

        BrushSettingCycleRow(
            title = "视频编码",
            subtitle = "自动 / AVC / HEVC / AV1",
            value = codecNames[codec] ?: codec,
            onClick = {
                val idx = codecModes.indexOf(codec).let { if (it < 0) 0 else it }
                codec = codecModes[(idx + 1) % codecModes.size]
                BrushVideoPrefs.setCodecMode(context, codec)
            },
        )

        BrushSettingToggleRow(
            title = "过滤手机竖屏/短视频",
            subtitle = "过滤过短视频或手机竖屏拍摄内容",
            checked = filterMobile,
            onChange = {
                filterMobile = it
                BrushVideoPrefs.setFilterMobileVertical(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "自动连播下一个",
            subtitle = "当前视频播放完自动切下一个",
            checked = autoNext,
            onChange = {
                autoNext = it
                BrushVideoPrefs.setAutoNext(context, it)
            },
        )

        BrushSettingCycleRow(
            title = "预加载缓存",
            subtitle = "切换到下一个视频前的预缓存时间",
            value = "$preloadMb 秒",
            onClick = {
                val idx = preloadSteps.indexOf(preloadMb).let { if (it < 0) 0 else it }
                preloadMb = preloadSteps[(idx + 1) % preloadSteps.size]
                BrushVideoPrefs.setPreloadMb(context, preloadMb)
            },
        )

        BrushSettingToggleRow(
            title = "显示播放统计",
            subtitle = "显示分辨率/编码/码率/帧率",
            checked = showStats,
            onChange = {
                showStats = it
                BrushVideoPrefs.setShowStats(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "单集循环",
            subtitle = "单个视频循环播放",
            checked = loopOne,
            onChange = {
                loopOne = it
                BrushVideoPrefs.setLoopOne(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "启动默认静音",
            subtitle = "进入刷一刷先静音，避免外放打扰",
            checked = startMuted,
            onChange = {
                startMuted = it
                BrushVideoPrefs.setStartMuted(context, it)
            },
        )

        BrushSettingCycleRow(
            title = "默认倍速",
            subtitle = "刷一刷默认播放速度（长按 OK 仍可临时 2x）",
            value = "${speed}x",
            onClick = {
                val idx = speedSteps.indexOf(speed).let { if (it < 0) 1 else it }
                speed = speedSteps[(idx + 1) % speedSteps.size]
                BrushVideoPrefs.setPlayerSpeed(context, speed)
            },
        )

        BrushSettingToggleRow(
            title = "默认开启字幕",
            subtitle = "有字幕时默认自动加载",
            checked = subtitleDefault,
            onChange = {
                subtitleDefault = it
                BrushVideoPrefs.setSubtitleDefault(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "刷一刷内跳过广告",
            subtitle = "调用空降助手在刷一刷内跳过赞助片段",
            checked = skipAd,
            onChange = {
                skipAd = it
                BrushVideoPrefs.setSkipAdInBrush(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "空闲自动隐藏底部信息",
            subtitle = "几秒无操作自动隐藏标题和进度",
            checked = hideUi,
            onChange = {
                hideUi = it
                BrushVideoPrefs.setHideUiIdle(context, it)
            },
        )

        BrushSettingToggleRow(
            title = "切回前台自动续播",
            subtitle = "退到后台再回来时自动继续播放",
            checked = autoResume,
            onChange = {
                autoResume = it
                BrushVideoPrefs.setAutoResume(context, it)
            },
        )

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BrushSettingCycleRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) Color(0xFF635B80) else Color.Transparent,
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
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (focused) Color(0xFF15222C) else Color(0xFFF5F7FA),
                    fontSize = 15.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF475569) else Color(0xFFB8C4D4),
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = if (focused) Color(0xFF635B80) else Color(0xFFE2E8F0),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun BrushSettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) Color(0xFF635B80) else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        onChange(!checked)
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = { onChange(!checked) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (focused) Color(0xFF15222C) else Color(0xFFF5F7FA),
                    fontSize = 15.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF475569) else Color(0xFFB8C4D4),
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (checked) "开启" else "关闭",
                color = if (focused) Color(0xFF635B80) else Color(0xFFE2E8F0),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
