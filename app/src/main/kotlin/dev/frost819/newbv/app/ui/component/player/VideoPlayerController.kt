package dev.frost819.newbv.app.ui.component.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.frost819.newbv.app.entity.player.VideoAspectRatio
import dev.frost819.newbv.app.entity.player.VideoListItem
import dev.frost819.newbv.app.entity.player.shortcut.PlayerCustomShortcutAction
import dev.frost819.newbv.app.entity.player.shortcut.PlayerCustomShortcutCatalog
import dev.frost819.newbv.app.entity.player.shortcut.PlayerCustomShortcutsStore
import dev.frost819.newbv.app.entity.player.shortcut.findShortcut
import dev.frost819.newbv.app.entity.player.shortcut.pgcUnsupportedShortcutActions
import dev.frost819.newbv.app.ui.action.player.DanmakuSettingAction
import dev.frost819.newbv.app.ui.action.player.MediaProfileSettingAction
import dev.frost819.newbv.app.ui.action.player.SubtitleSettingAction
import dev.frost819.newbv.app.ui.component.player.menu.MenuController
import dev.frost819.newbv.app.ui.state.player.PlayerState
import dev.frost819.newbv.app.ui.state.player.PlayerUiState
import dev.frost819.newbv.app.ui.state.player.SeekerState
import dev.frost819.newbv.app.ui.state.player.errorMessage
import dev.frost819.newbv.app.util.VideoShotImageCache
import dev.frost819.newbv.biliapi.entity.video.Subtitle
import dev.frost819.newbv.core.theme.BVTheme
import dev.frost819.newbv.core.theme.ThemeMode
import dev.frost819.newbv.data.datastore.Prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
@Suppress("LongParameterList", "CyclomaticComplexMethod")
fun VideoPlayerController(
    modifier: Modifier = Modifier,
    isPgc: Boolean,
    isLooping: Boolean,
    videoShotCache: VideoShotImageCache,
    uiState: PlayerUiState,
    seekerState: State<SeekerState>,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onExit: () -> Unit,
    onGoTime: (time: Long) -> Unit,
    onBackToStart: () -> Unit,
    onCancelSkipToNextEp: () -> Unit,
    onPlayNewVideo: (VideoListItem) -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleSubtitle: () -> Unit,
    onGoToUpPage: () -> Unit,
    onGoToVideoDetail: () -> Unit,
    onShowInteraction: () -> Unit,
    onShowComments: () -> Unit,
    onMediaProfileSettingChange: (MediaProfileSettingAction) -> Unit,
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    onPlaySpeedChange: (Float) -> Unit,
    onDanmakuSettingChange: (DanmakuSettingAction) -> Unit,
    onSubtitleChange: (Subtitle) -> Unit,
    onSubtitleSettingChange: (SubtitleSettingAction) -> Unit,
    onRelatedVideoClicked: (dev.frost819.newbv.app.ui.component.videocard.VideoCardData) -> Unit,
    onToggleDanmaku: () -> Unit,
    onShowShortcutTip: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var videoRotation by remember { mutableIntStateOf(0) }
    var videoMirrored by remember { mutableStateOf(false) }
    var showPlayerDebugInfo by remember { mutableStateOf(Prefs.showPlayerDebugInfo) }

    var showListController by remember { mutableStateOf(false) }
    var showMenuController by remember { mutableStateOf(false) }
    var showInfoSeekController by remember { mutableStateOf(false) }
    var showRelatedVideosController by remember { mutableStateOf(false) }

    val showClickableControllers by remember {
        derivedStateOf {
            showListController ||
                showMenuController ||
                showInfoSeekController ||
                showRelatedVideosController
        }
    }

    // 设置面板出现时预留 458dp；评论区由 CommentsDialog 自己通知，无法从该控制器直接感知
    val menuReservedEndWidth = if (showMenuController) 458.dp else 0.dp

    var goTime by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekChangeCount by remember { mutableLongStateOf(0L) }
    var lastSeekChangeTime by remember { mutableLongStateOf(0L) }
    var seekCountdown: Job? by remember { mutableStateOf(null) }

    var showPersistentSeek by remember { mutableStateOf(Prefs.showPersistentSeek) }

    val gestureTipState = rememberGestureTipState()
    var currentBrightness by remember { mutableFloatStateOf(-1f) }

    fun calCoefficient(): Long =
        if (System.currentTimeMillis() - lastSeekChangeTime < 200) {
            seekChangeCount++
            seekChangeCount / 5
        } else {
            seekChangeCount = 0
            0
        }

    fun onTimeForward() {
        isSeeking = true
        val coefficient = calCoefficient()
        val step = 10_000L + coefficient * 5_000L
        goTime = (goTime + step).coerceAtMost(seekerState.value.totalDuration)
        lastSeekChangeTime = System.currentTimeMillis()
    }

    fun onTimeBack() {
        isSeeking = true
        val coefficient = calCoefficient()
        val step = 10_000L + coefficient * 5_000L
        goTime = (goTime - step).coerceAtLeast(0L)
        lastSeekChangeTime = System.currentTimeMillis()
    }

    fun hideController() {
        showInfoSeekController = false
    }

    val onInteraction =
        rememberControllerAutoHide(
            visible = showInfoSeekController,
            onHide = { hideController() },
        )

    fun startSeekCountdown() {
        seekCountdown?.cancel()
        seekCountdown =
            scope.launch {
                delay(1000)
                onGoTime(goTime)
                if (uiState.playerState != PlayerState.Playing) onPlay()
                isSeeking = false
                hideController()
            }
    }

    fun onDirectionLeft() {
        if (!isSeeking) goTime = seekerState.value.currentTime
        onTimeBack()
        startSeekCountdown()
    }

    fun onDirectionRight() {
        if (!isSeeking) goTime = seekerState.value.currentTime
        onTimeForward()
        startSeekCountdown()
    }

    fun onSeekGoTime() {
        seekCountdown?.cancel()
        onGoTime(goTime)
        if (uiState.playerState != PlayerState.Playing) onPlay()
        isSeeking = false
        hideController()
    }

    fun onSeekToPosition(positionMs: Long) {
        isSeeking = true
        goTime = positionMs.coerceIn(0L, seekerState.value.totalDuration)
        lastSeekChangeTime = System.currentTimeMillis()
        startSeekCountdown()
    }

    fun closeAllControllers() {
        hideController()
        showListController = false
        showMenuController = false
        showRelatedVideosController = false
    }

    fun showShortcutTip(
        action: PlayerCustomShortcutAction,
        status: String? = null,
    ) {
        val name = PlayerCustomShortcutCatalog.getActionDisplayName(action)
        val tip = if (status != null) "$name：$status" else name
        onShowShortcutTip(tip)
    }

    fun executeCustomShortcut(action: PlayerCustomShortcutAction) {
        if (isPgc && action in pgcUnsupportedShortcutActions) {
            showShortcutTip(action, "番剧不支持")
            return
        }
        var status: String? = null
        when (action) {
            PlayerCustomShortcutAction.OpenSettings -> showMenuController = true
            PlayerCustomShortcutAction.OpenRelatedVideos -> showRelatedVideosController = true
            PlayerCustomShortcutAction.PlayPrevious -> onPlayPrevious()
            PlayerCustomShortcutAction.PlayNext -> onPlayNext()
            PlayerCustomShortcutAction.OpenVideoDetail -> onGoToVideoDetail()
            PlayerCustomShortcutAction.OpenUpPage -> onGoToUpPage()
            PlayerCustomShortcutAction.OpenComments -> onShowComments()
            PlayerCustomShortcutAction.OpenInteraction -> onShowInteraction()
            PlayerCustomShortcutAction.ToggleLoop -> {
                status = if (!isLooping) "开" else "关"
                onToggleLoop()
            }
            PlayerCustomShortcutAction.ToggleDanmaku -> {
                status = if (uiState.danmakuState.enabledTypes.isEmpty()) "开" else "关"
                onToggleDanmaku()
            }
            PlayerCustomShortcutAction.ToggleSubtitle -> {
                status = if (uiState.subtitleId == -1L) "开" else "关"
                onToggleSubtitle()
            }
            PlayerCustomShortcutAction.TogglePersistentBottomProgress -> {
                showPersistentSeek = !showPersistentSeek
                Prefs.showPersistentSeek = showPersistentSeek
                status = if (showPersistentSeek) "开" else "关"
            }

            is PlayerCustomShortcutAction.TogglePlaybackSpeed -> {
                val targetSpeed = if (uiState.playSpeed == action.speed) 1f else action.speed
                status = "${targetSpeed}x"
                onPlaySpeedChange(targetSpeed)
            }

            is PlayerCustomShortcutAction.ToggleDanmakuMask -> {
                val newMaskEnabled = !uiState.danmakuState.maskEnabled
                status = if (newMaskEnabled) "开" else "关"
                onDanmakuSettingChange(
                    DanmakuSettingAction.SetMaskEnabled(newMaskEnabled),
                )
            }
        }
        showShortcutTip(action, status)
    }

    fun handleCustomShortcut(event: KeyEvent): Boolean {
        if (showClickableControllers) return false
        val shortcut =
            findShortcut(
                keyCode = event.nativeKeyEvent.keyCode,
                bindings = PlayerCustomShortcutsStore.getByKey(),
            ) ?: return false
        if (event.type == KeyEventType.KeyUp) return true
        if (event.type != KeyEventType.KeyDown) return false
        if (event.nativeKeyEvent.repeatCount != 0) return true
        executeCustomShortcut(shortcut.action)
        return true
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        val confirmKeys = listOf(Key.DirectionCenter, Key.Enter, Key.Spacebar)

        if (event.type == KeyEventType.KeyUp && event.key !in confirmKeys) {
            return true
        }

        if (handleCustomShortcut(event)) return true

        when (event.key) {
            Key.Back -> {
                if (showClickableControllers) {
                    closeAllControllers()
                    return true
                }
                onExit()
                return true
            }

            Key.Menu, Key(763) -> {
                hideController()
                showMenuController = !showMenuController
                return true
            }

            Key.MediaPlayPause -> {
                onPlay()
                return true
            }

            Key.MediaPlay -> {
                if (uiState.playerState != PlayerState.Playing) onPlay()
                return true
            }

            Key.MediaPause -> {
                if (uiState.playerState == PlayerState.Playing) onPause()
                return true
            }
        }

        if (!showClickableControllers) {
            when (event.key) {
                in confirmKeys -> {
                    if (event.type == KeyEventType.KeyDown) {
                        if (event.nativeKeyEvent.isLongPress) {
                            showMenuController = true
                        }
                        return true
                    } else {
                        if (uiState.showBackToStart) {
                            onBackToStart()
                        } else {
                            onPlay()
                        }
                        return true
                    }
                }

                Key.DirectionUp -> {
                    showListController = true
                    return true
                }

                Key.DirectionDown -> {
                    showInfoSeekController = true
                    return true
                }

                Key.DirectionLeft, Key.MediaRewind -> {
                    if (uiState.showSkipToNextEp) {
                        onCancelSkipToNextEp()
                        return true
                    }
                    showInfoSeekController = true
                    onDirectionLeft()
                    return true
                }

                Key.DirectionRight, Key.MediaFastForward -> {
                    showInfoSeekController = true
                    onDirectionRight()
                    return true
                }
            }
        }

        return false
    }

    Box(
        modifier =
            modifier
                .background(Color.Black)
                .focusable()
                .onPreviewKeyEvent { event ->
                    onInteraction()
                    handleKeyEvent(event)
                }.playerGestures(
                    totalDuration = { seekerState.value.totalDuration },
                    controllerVisible = { showInfoSeekController },
                    callbacks =
                        PlayerGestureCallbacks(
                            onSingleTap = {
                                if (!showClickableControllers) {
                                    if (showInfoSeekController) {
                                        hideController()
                                    } else {
                                        showInfoSeekController = true
                                    }
                                } else {
                                    closeAllControllers()
                                }
                            },
                            onDoubleTap = { onPlay() },
                            onSeekDelta = { deltaMs ->
                                if (!isSeeking) goTime = seekerState.value.currentTime
                                goTime =
                                    (goTime + deltaMs).coerceIn(0L, seekerState.value.totalDuration)
                                isSeeking = true
                                showInfoSeekController = true
                                startSeekCountdown()
                            },
                            onSeekCommit = { },
                            onBrightnessChange = { deltaY ->
                                val activity = context as? android.app.Activity
                                if (activity != null) {
                                    currentBrightness =
                                        adjustBrightness(activity, deltaY, currentBrightness)
                                    gestureTipState.value =
                                        GestureTipState(
                                            isActive = true,
                                            type = GestureTipType.Brightness,
                                            value = currentBrightness,
                                        )
                                }
                            },
                            onVolumeChange = { deltaY ->
                                val audioManager =
                                    context.getSystemService(android.content.Context.AUDIO_SERVICE)
                                        as? android.media.AudioManager
                                if (audioManager != null) {
                                    val volumePercent = adjustVolume(audioManager, deltaY)
                                    gestureTipState.value =
                                        GestureTipState(
                                            isActive = true,
                                            type = GestureTipType.Volume,
                                            value = volumePercent.toFloat(),
                                        )
                                }
                            },
                            onUserInteraction = onInteraction,
                        ),
                    gestureTipState = gestureTipState,
                ),
    ) {
        CompositionLocalProvider(
            LocalMenuReservedEndWidth provides menuReservedEndWidth,
        ) {
            BVTheme(
                themeMode = ThemeMode.Dark,
                density = LocalDensity.current.density,
                surfaceColor = Color.Black,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = videoRotation.toFloat()
                                scaleX = if (videoMirrored) -1f else 1f
                            },
                ) {
                    content()
                }

                if (showPlayerDebugInfo) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.Black.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            modifier = Modifier.padding(8.dp),
                            text = seekerState.value.debugInfo,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (showPersistentSeek && !showInfoSeekController) {
                    VideoProgressSeek(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(end = menuReservedEndWidth),
                        duration = seekerState.value.totalDuration,
                        position = seekerState.value.currentTime,
                        bufferedPercentage = seekerState.value.bufferedPercentage,
                        isPersistentSeek = true,
                    )
                }

                if (uiState.subtitleId != -1L) {
                    BottomSubtitle(
                        subtitleData = uiState.subtitleData,
                        currentTime = seekerState.value.currentTime,
                        fontSize =
                            androidx.compose.ui.unit.TextUnit(
                                uiState.subtitleState.fontSize.toFloat(),
                                androidx.compose.ui.unit.TextUnitType.Sp,
                            ),
                        opacity = uiState.subtitleState.opacity,
                        padding =
                            androidx.compose.ui.unit
                                .Dp(uiState.subtitleState.bottomPadding.toFloat()),
                    )
                }

                dev.frost819.newbv.app.skip.SkipAssistantOverlay(
                    uiState = uiState,
                    currentTime = seekerState.value.currentTime,
                    totalDuration = seekerState.value.totalDuration,
                    onSeekTo = onGoTime,
                )

                SkipTips(
                    showBackToStart = uiState.showBackToStart,
                    showSkipToNextEp = uiState.showSkipToNextEp,
                    showPreviewTip = uiState.showPreviewTip,
                    shortcutTipText = uiState.shortcutTipText,
                )

                PlayStateTips(
                    isPlaying = uiState.playerState == PlayerState.Playing,
                    isBuffering = uiState.isBuffering,
                    errorMessage = uiState.playerState.errorMessage,
                )

                GestureTip(
                    state = gestureTipState.value,
                    modifier = Modifier.align(Alignment.Center),
                )

                RelatedVideosController(
                    show = showRelatedVideosController,
                    relatedVideos = uiState.relatedVideos,
                    onVideoClicked = { video ->
                        showRelatedVideosController = false
                        onRelatedVideoClicked(video)
                    },
                )

                ControllerVideoInfo(
                    modifier = Modifier.focusable(),
                    show = showInfoSeekController,
                    isSeeking = isSeeking,
                    goTime = goTime,
                    seekerState = seekerState.value,
                    title = uiState.title,
                    clock = uiState.clock,
                    onlineWatching = uiState.onlineWatching,
                    videoShot = uiState.videoShot,
                    videoShotCache = videoShotCache,
                    isPgc = isPgc,
                    danmakuEnabled = uiState.danmakuState.enabledTypes.isNotEmpty(),
                    isLooping = isLooping,
                    onDirectionLeft = ::onDirectionLeft,
                    onDirectionRight = ::onDirectionRight,
                    onSeekGoTime = ::onSeekGoTime,
                    onSeekToPosition = ::onSeekToPosition,
                    onPlayPause = { onPlay() },
                    onDanmakuSwitchChange = { onToggleDanmaku() },
                    onShowSettings = { showMenuController = true },
                    onShowRelatedVideos = { showRelatedVideosController = true },
                    onGoToVideoInfo = onGoToVideoDetail,
                    onToggleLoop = { onToggleLoop() },
                    onGoToUpPage = onGoToUpPage,
                    onShowInteraction = onShowInteraction,
                    onShowComments = {
                        onShowComments()
                        onPlay()
                    },
                )

                VideoListController(
                    show = showListController,
                    currentCid = uiState.cid,
                    videoList = uiState.videoList,
                    onPlayNewVideo = onPlayNewVideo,
                )

                MenuController(
                    show = showMenuController,
                    uiState = uiState,
                    isLooping = isLooping,
                    onToggleLoop = onToggleLoop,
                    showDebugInfo = showPlayerDebugInfo,
                    onToggleDebugInfo = {
                        val next = !showPlayerDebugInfo
                        showPlayerDebugInfo = next
                        Prefs.showPlayerDebugInfo = next
                    },
                    rotationDegrees = videoRotation,
                    onRotationChange = { videoRotation = it },
                    mirrored = videoMirrored,
                    onMirrorChange = { videoMirrored = it },
                    onResolutionChange = {
                        onMediaProfileSettingChange(MediaProfileSettingAction.SetQuality(it))
                    },
                    onCodecChange = {
                        onMediaProfileSettingChange(MediaProfileSettingAction.SetVideoCodec(it))
                    },
                    onAspectRatioChange = onAspectRatioChange,
                    onPlaySpeedChange = onPlaySpeedChange,
                    onAudioChange = {
                        onMediaProfileSettingChange(MediaProfileSettingAction.SetAudio(it))
                    },
                    onDanmakuSwitchChange = { types ->
                        val entityTypes =
                            types.mapNotNull {
                                runCatching {
                                    dev.frost819.newbv.danmaku.entity.DanmakuType.entries[it.ordinal]
                                }.getOrNull()
                            }
                        onDanmakuSettingChange(DanmakuSettingAction.SetEnabledTypes(entityTypes))
                    },
                    onDanmakuSizeChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetScale(it))
                    },
                    onDanmakuOpacityChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetOpacity(it))
                    },
                    onDanmakuSpeedFactorChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetSpeedFactor(it))
                    },
                    onDanmakuAreaChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetArea(it))
                    },
                    onDanmakuMaskChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetMaskEnabled(it))
                    },
                    onDanmakuBlockColorfulEnabledChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetBlockColorfulEnabled(it))
                    },
                    onDanmakuBlockRepeatEnabledChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetBlockRepeatEnabled(it))
                    },
                    onDanmakuBlockByUserFilterEnabledChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetBlockByUserFilterEnabled(it))
                    },
                    onDanmakuAiCloudLevelChange = {
                        onDanmakuSettingChange(DanmakuSettingAction.SetAiCloudLevel(it))
                    },
                    onSubtitleChange = { subtitle -> onSubtitleChange(subtitle) },
                    onSubtitleSizeChange = {
                        onSubtitleSettingChange(SubtitleSettingAction.SetFontSize(it))
                    },
                    onSubtitleBackgroundOpacityChange = {
                        onSubtitleSettingChange(SubtitleSettingAction.SetOpacity(it))
                    },
                    onSubtitleBottomPadding = {
                        onSubtitleSettingChange(SubtitleSettingAction.SetBottomPadding(it))
                    },
                    currentTimeMs = seekerState.value.currentTime,
                    totalDurationMs = seekerState.value.totalDuration,
                )
            }
        }
    }
}
