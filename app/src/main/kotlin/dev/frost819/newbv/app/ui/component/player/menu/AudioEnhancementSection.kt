package dev.frost819.newbv.app.ui.component.player.menu

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

object AudioEnhancementManager {
    private const val PREF_NAME = "audio_enhancement_prefs"
    private const val KEY_NORMALIZE = "normalize_enabled"
    private const val KEY_GAIN_DB = "gain_db"
    private const val KEY_SLEEP_MINUTES = "sleep_minutes"

    private val sleepPresets = listOf(0, 15, 30, 45, 60) // 0 = 关闭
    private val gainPresets = listOf(0, 2, 4, 6, 8, 10, 12) // dB

    private var enhancer: LoudnessEnhancer? = null
    private var audioSessionId: Int = 0

    private val handler = Handler(Looper.getMainLooper())
    private var sleepEndElapsedMs: Long = 0L
    private var sleepTimerRunnable: Runnable? = null

    var onPauseRequested: (() -> Unit)? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isNormalizeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NORMALIZE, false)

    fun setNormalizeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NORMALIZE, enabled).apply()
        applyAudioEffects(context)
    }

    fun getGainDb(context: Context): Int =
        prefs(context).getInt(KEY_GAIN_DB, 0).coerceIn(0, 12)

    fun cycleGainDb(context: Context): Int {
        val current = getGainDb(context)
        val idx = gainPresets.indexOf(current).let { if (it < 0) 0 else it }
        val next = gainPresets[(idx + 1) % gainPresets.size]
        prefs(context).edit().putInt(KEY_GAIN_DB, next).apply()
        applyAudioEffects(context)
        return next
    }

    fun attachAudioSession(context: Context, sessionId: Int) {
        audioSessionId = sessionId
        applyAudioEffects(context)
    }

    fun applyAudioEffects(context: Context) {
        runCatching {
            val normalize = isNormalizeEnabled(context)
            val gainDb = getGainDb(context)
            // 音量均衡开启时给 +4dB 基础补偿，叠加用户音量增益
            val totalDb = (if (normalize) 4 else 0) + gainDb
            val targetMb = totalDb * 100

            if (totalDb <= 0) {
                enhancer?.enabled = false
                return
            }

            if (enhancer == null) {
                val session = if (audioSessionId != 0) audioSessionId else 0
                enhancer = LoudnessEnhancer(session)
            }
            enhancer?.setTargetGain(targetMb.coerceAtMost(1500))
            enhancer?.enabled = true
        }
    }

    fun releaseEffects() {
        runCatching {
            enhancer?.enabled = false
            enhancer?.release()
        }
        enhancer = null
    }

    fun getSleepMinutes(context: Context): Int =
        prefs(context).getInt(KEY_SLEEP_MINUTES, 0)

    fun setSleepMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_SLEEP_MINUTES, minutes).apply()
        if (minutes <= 0) {
            cancelSleepTimer()
        } else {
            startSleepTimer(minutes)
        }
    }

    fun cycleSleepMinutes(context: Context): Int {
        val current = getSleepMinutes(context)
        val idx = sleepPresets.indexOf(current).let { if (it < 0) 0 else it }
        val next = sleepPresets[(idx + 1) % sleepPresets.size]
        setSleepMinutes(context, next)
        return next
    }

    fun sleepPresetList(): List<Int> = sleepPresets

    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        sleepEndElapsedMs = SystemClock.elapsedRealtime() + minutes * 60_000L
        val runnable =
            object : Runnable {
                override fun run() {
                    val remain = sleepEndElapsedMs - SystemClock.elapsedRealtime()
                    if (remain <= 0L) {
                        sleepEndElapsedMs = 0L
                        sleepTimerRunnable = null
                        onPauseRequested?.invoke()
                    } else {
                        handler.postDelayed(this, 1000L)
                    }
                }
            }
        sleepTimerRunnable = runnable
        handler.postDelayed(runnable, 1000L)
    }

    fun cancelSleepTimer() {
        sleepTimerRunnable?.let { handler.removeCallbacks(it) }
        sleepTimerRunnable = null
        sleepEndElapsedMs = 0L
    }

    fun sleepRemainingMs(): Long {
        if (sleepEndElapsedMs <= 0L) return 0L
        return (sleepEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    }

    fun isSleepActive(): Boolean = sleepEndElapsedMs > 0L

    fun formatRemaining(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return "%02d:%02d".format(m, s)
    }
}

@Composable
fun AudioEnhancementMenuSection(
    onPauseRequested: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    DisposableEffect(Unit) {
        AudioEnhancementManager.onPauseRequested = onPauseRequested
        onDispose {
            // 离开菜单不销毁效果，保持播放生效
        }
    }

    var normalize by remember { mutableStateOf(AudioEnhancementManager.isNormalizeEnabled(context)) }
    var gainDb by remember { mutableIntStateOf(AudioEnhancementManager.getGainDb(context)) }
    var sleepMinutes by remember { mutableIntStateOf(AudioEnhancementManager.getSleepMinutes(context)) }
    var remainMs by remember { mutableLongStateOf(AudioEnhancementManager.sleepRemainingMs()) }

    // 每秒刷新睡眠定时倒计时显示
    DisposableEffect(sleepMinutes) {
        val runnable =
            object : Runnable {
                override fun run() {
                    remainMs = AudioEnhancementManager.sleepRemainingMs()
                    if (AudioEnhancementManager.isSleepActive()) {
                        Handler(Looper.getMainLooper()).postDelayed(this, 1000L)
                    }
                }
            }
        val h = Handler(Looper.getMainLooper())
        h.post(runnable)
        onDispose { h.removeCallbacks(runnable) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AudioEnhancementRow(
            title = "音量均衡",
            subtitle = if (normalize) "已开启：自动补偿过小音量" else "已关闭",
            value = if (normalize) "开启" else "关闭",
            onClick = {
                normalize = !normalize
                AudioEnhancementManager.setNormalizeEnabled(context, normalize)
            },
        )

        AudioEnhancementRow(
            title = "音量增益",
            subtitle = "提升当前播放音量（点击递增，最大 +12dB）",
            value = if (gainDb == 0) "0 dB" else "+$gainDb dB",
            onClick = {
                gainDb = AudioEnhancementManager.cycleGainDb(context)
            },
        )

        AudioEnhancementRow(
            title = "睡眠定时",
            subtitle = "倒计时结束后自动暂停播放",
            value =
                when {
                    sleepMinutes <= 0 -> "关闭"
                    remainMs > 0L -> "$sleepMinutes 分钟 (${AudioEnhancementManager.formatRemaining(remainMs)})"
                    else -> "$sleepMinutes 分钟"
                },
            onClick = {
                sleepMinutes = AudioEnhancementManager.cycleSleepMinutes(context)
                remainMs = AudioEnhancementManager.sleepRemainingMs()
            },
        )
    }
}

@Composable
private fun AudioEnhancementRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(
        targetValue = if (focused) Color.White else Color(0xFF22252A),
        label = "audioRowBg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (focused) Color(0xFF111827) else Color.White,
        label = "audioTitleColor",
    )
    val subColor by animateColorAsState(
        targetValue = if (focused) Color(0xFF475569) else Color(0xFF9CA3AF),
        label = "audioSubColor",
    )
    val valueColor by animateColorAsState(
        targetValue = if (focused) Color(0xFF0369A1) else Color(0xFFE2E8F0),
        label = "audioValueColor",
    )

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (focused) 10.dp else 0.dp,
                    shape = shape,
                    ambientColor = Color(0xFF38BDF8),
                    spotColor = Color(0xFF38BDF8),
                )
                .clip(shape)
                .background(bg)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF38BDF8) else Color.Transparent,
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
                    color = titleColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = subColor,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
