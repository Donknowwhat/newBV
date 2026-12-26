package dev.frost819.newbv.app.ui.component.player.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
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
import dev.frost819.newbv.app.viewmodel.player.VideoPlayerMenuNavItem
import dev.frost819.newbv.biliapi.entity.video.Subtitle
import dev.frost819.newbv.biliapi.entity.video.SubtitleAiStatus
import dev.frost819.newbv.biliapi.entity.video.SubtitleAiType
import dev.frost819.newbv.biliapi.entity.video.SubtitleType
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.data.datastore.Audio
import dev.frost819.newbv.data.datastore.DanmakuType
import dev.frost819.newbv.data.datastore.VideoCodec
import kotlinx.coroutines.delay

@Composable
@Suppress("LongParameterList")
fun MenuController(
    modifier: Modifier = Modifier,
    show: Boolean,
    uiState: PlayerUiState,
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
    var selectedNavItem by remember { mutableStateOf(VideoPlayerMenuNavItem.entries.first()) }
    var focusState by remember { mutableStateOf(MenuFocusState.MenuNav) }
    val navFocusRequester = remember { FocusRequester() }
    val baseDensity = LocalDensity.current

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { navFocusRequester.requestFocus() }
    }

    Surface(
        modifier =
            Modifier
                .padding(end = 18.dp, top = 16.dp, bottom = 16.dp)
                .heightIn(max = 280.dp)
                .widthIn(max = 360.dp),
        shape = RoundedCornerShape(18.dp),
        colors =
            SurfaceDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            ),
    ) {
        CompositionLocalProvider(
            LocalMenuFocusStateData provides MenuFocusStateData(focusState = focusState),
            LocalDensity provides
                Density(
                    density = baseDensity.density * 0.76f,
                    fontScale = baseDensity.fontScale * 0.76f,
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyColumn(
                    modifier =
                        Modifier
                            .width(108.dp)
                            .heightIn(max = 250.dp)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyUp) {
                                    if (listOf(Key.Enter, Key.DirectionCenter).contains(event.key)) {
                                        return@onPreviewKeyEvent false
                                    }
                                    return@onPreviewKeyEvent true
                                }
                                if (event.key == Key.DirectionRight) {
                                    focusState = MenuFocusState.Menu
                                }
                                false
                            },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    itemsIndexed(
                        items = VideoPlayerMenuNavItem.entries,
                        key = { _, item -> item.name },
                    ) { index, item ->
                        val selected = selectedNavItem == item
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
                                            selectedNavItem = item
                                            focusState = MenuFocusState.MenuNav
                                        }
                                    }
                                    .touchClickable(
                                        onClick = {
                                            selectedNavItem = item
                                            focusState = MenuFocusState.Menu
                                        },
                                    ),
                            onClick = {
                                selectedNavItem = item
                                focusState = MenuFocusState.Menu
                            },
                            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(17.dp)),
                            colors =
                                ClickableSurfaceDefaults.colors(
                                    containerColor =
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                                        },
                                    contentColor =
                                        if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                ),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier =
                        Modifier
                            .widthIn(max = 250.dp)
                            .heightIn(max = 250.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MenuList(
                        uiState = uiState,
                        selectedNavMenu = selectedNavItem,
                        onResolutionChange = onResolutionChange,
                        onCodecChange = onCodecChange,
                        onPlaySpeedChange = onPlaySpeedChange,
                        onAspectRatioChange = onAspectRatioChange,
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
                        onFocusStateChange = { state ->
                            if (state != MenuFocusState.MenuNav) {
                                focusState = state
                            }
                        },
                        onSubtitleChange = onSubtitleChange,
                        onSubtitleSizeChange = onSubtitleSizeChange,
                        onSubtitleBackgroundOpacityChange = onSubtitleBackgroundOpacityChange,
                        onSubtitleBottomPadding = onSubtitleBottomPadding,
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun MenuList(
    uiState: PlayerUiState,
    selectedNavMenu: VideoPlayerMenuNavItem,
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
    onFocusStateChange: (MenuFocusState) -> Unit,
    onSubtitleChange: (Subtitle) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleBackgroundOpacityChange: (Float) -> Unit,
    onSubtitleBottomPadding: (Int) -> Unit,
) {
    Box(contentAlignment = Alignment.Center) {
        when (selectedNavMenu) {
            VideoPlayerMenuNavItem.Picture ->
                PictureMenuList(
                    availableQualityIds = uiState.availableQuality.keys.toList(),
                    availableAudio = uiState.availableAudio,
                    availableVideoCodec = uiState.availableVideoCodec,
                    currentResolution = uiState.mediaProfileState.qualityId,
                    currentVideoCodec = uiState.mediaProfileState.videoCodec,
                    currentVideoAspectRatio = uiState.aspectRatio,
                    currentAudio = uiState.mediaProfileState.audio,
                    onResolutionChange = onResolutionChange,
                    onCodecChange = onCodecChange,
                    onAspectRatioChange = onAspectRatioChange,
                    onAudioChange = onAudioChange,
                    onFocusStateChange = onFocusStateChange,
                )

            VideoPlayerMenuNavItem.PlaySpeed ->
                PlaySpeedMenuList(
                    currentSelectedPlaySpeedItem = PlaySpeedItem.fromSpeed(uiState.playSpeed),
                    onPlaySpeedChange = onPlaySpeedChange,
                    onFocusStateChange = onFocusStateChange,
                )

            VideoPlayerMenuNavItem.Danmaku -> {
                val dataTypes =
                    uiState.danmakuState.enabledTypes.mapNotNull { entity ->
                        runCatching {
                            dev.frost819.newbv.data.datastore.DanmakuType.entries[entity.ordinal]
                        }.getOrNull()
                    }
                DanmakuMenuList(
                    currentEnabledTypes = dataTypes,
                    currentScale = uiState.danmakuState.scale,
                    currentOpacity = uiState.danmakuState.opacity,
                    currentSpeedFactor = uiState.danmakuState.speedFactor,
                    currentArea = uiState.danmakuState.area,
                    currentMaskEnabled = uiState.danmakuState.maskEnabled,
                    onDanmakuSwitchChange = onDanmakuSwitchChange,
                    onDanmakuSizeChange = onDanmakuSizeChange,
                    onDanmakuOpacityChange = onDanmakuOpacityChange,
                    onDanmakuSpeedFactorChange = onDanmakuSpeedFactorChange,
                    onDanmakuAreaChange = onDanmakuAreaChange,
                    onFocusStateChange = onFocusStateChange,
                    onDanmakuMaskChange = onDanmakuMaskChange,
                )
            }

            VideoPlayerMenuNavItem.DanmakuFilter ->
                DanmakuFilterMenuList(
                    currentBlockColorfulEnabled = uiState.danmakuState.blockColorfulEnabled,
                    currentBlockRepeatEnabled = uiState.danmakuState.blockRepeatEnabled,
                    currentBlockByUserFilterEnabled = uiState.danmakuState.blockByUserFilterEnabled,
                    currentAiCloudLevel = uiState.danmakuState.aiCloudLevel,
                    userFilterRuleCount = uiState.danmakuState.userFilterRuleCount,
                    onDanmakuBlockColorfulEnabledChange = onDanmakuBlockColorfulEnabledChange,
                    onDanmakuBlockRepeatEnabledChange = onDanmakuBlockRepeatEnabledChange,
                    onDanmakuBlockByUserFilterEnabledChange = onDanmakuBlockByUserFilterEnabledChange,
                    onDanmakuAiCloudLevelChange = onDanmakuAiCloudLevelChange,
                    onFocusStateChange = onFocusStateChange,
                )

            VideoPlayerMenuNavItem.ClosedCaption -> {
                val subtitleTracks =
                    buildList {
                        add(
                            Subtitle(
                                id = -1,
                                lang = "",
                                langDoc = "关闭",
                                url = "",
                                type = SubtitleType.CC,
                                aiType = SubtitleAiType.Normal,
                                aiStatus = SubtitleAiStatus.None,
                            ),
                        )
                        addAll(uiState.subtitleList)
                        sortBy { it.id }
                    }
                ClosedCaptionMenuList(
                    currentSubtitleId = uiState.subtitleId,
                    availableSubtitleTracks = subtitleTracks,
                    currentFontSize = uiState.subtitleState.fontSize,
                    currentOpacity = uiState.subtitleState.opacity,
                    currentPadding = uiState.subtitleState.bottomPadding,
                    onSubtitleChange = onSubtitleChange,
                    onSubtitleSizeChange = onSubtitleSizeChange,
                    onSubtitleBackgroundOpacityChange = onSubtitleBackgroundOpacityChange,
                    onSubtitleBottomPadding = onSubtitleBottomPadding,
                    onFocusStateChange = onFocusStateChange,
                )
            }
        }
    }
}
