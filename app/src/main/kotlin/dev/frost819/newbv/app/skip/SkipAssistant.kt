package dev.frost819.newbv.app.skip

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.frost819.newbv.core.focus.touchClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private fun sha256Hex(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

data class SkipSegment(
    val uuid: String,
    val category: String,
    val startMs: Long,
    val endMs: Long,
)

object SkipAssistantPrefs {
    private const val PREF_NAME = "skip_assistant_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PROMPT_MODE = "prompt_mode"
    private const val KEY_CATEGORIES = "categories"
    private const val KEY_SERVER = "api_base_url"
    private const val KEY_USER_ID = "submit_user_id"
    private const val DEFAULT_SERVER = "https://sponsor.ajay.app"

    val allCategories: List<Pair<String, String>> =
        listOf(
            "sponsor" to "赞助广告",
            "selfpromo" to "UP 主推广",
            "interaction" to "三连互动",
            "intro" to "片头",
            "outro" to "片尾",
            "preview" to "预告",
            "filler" to "离题填充",
            "music_offtopic" to "非音乐部分",
        )

    private val defaultCategories =
        setOf("sponsor", "selfpromo", "interaction", "intro", "outro")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun isPromptMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PROMPT_MODE, false)

    fun setPromptMode(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_PROMPT_MODE, value).apply()
    }

    fun enabledCategories(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_CATEGORIES, defaultCategories)?.toSet()
            ?: defaultCategories

    fun setCategoryEnabled(context: Context, category: String, enabled: Boolean) {
        val current = enabledCategories(context).toMutableSet()
        if (enabled) current.add(category) else current.remove(category)
        prefs(context).edit().putStringSet(KEY_CATEGORIES, current).apply()
    }

    fun categoryLabel(category: String): String =
        allCategories.firstOrNull { it.first == category }?.second ?: category

    fun serverUrl(context: Context): String =
        prefs(context).getString(KEY_SERVER, DEFAULT_SERVER)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_SERVER

    fun setServerUrl(context: Context, raw: String): String {
        val trimmed = raw.trim()
        val normalized =
            if (trimmed.isBlank()) {
                DEFAULT_SERVER
            } else {
                val withScheme =
                    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                        trimmed
                    } else {
                        "https://$trimmed"
                    }
                withScheme.trimEnd('/')
            }
        prefs(context).edit().putString(KEY_SERVER, normalized).apply()
        SkipAssistantRepo.clearCache()
        return normalized
    }

    fun submitUserId(context: Context): String {
        val p = prefs(context)
        val existing = p.getString(KEY_USER_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = sha256Hex(UUID.randomUUID().toString())
        p.edit().putString(KEY_USER_ID, generated).apply()
        return generated
    }
}

object SkipAssistantRepo {
    private val cache = ConcurrentHashMap<String, List<SkipSegment>>()
    private val bvidByAid = ConcurrentHashMap<Long, String>()

    fun clearCache() {
        cache.clear()
    }

    fun cached(bvid: String): List<SkipSegment>? = cache[bvid]

    suspend fun fetchSegments(
        context: Context,
        uiState: Any?,
    ): Pair<String?, List<SkipSegment>> =
        withContext(Dispatchers.IO) {
            val bvid = resolveBvid(context, uiState) ?: return@withContext null to emptyList()
            val base = SkipAssistantPrefs.serverUrl(context).trimEnd('/')
            val cacheKey = "$base|$bvid"
            cache[cacheKey]?.let { return@withContext bvid to it }

            val categories = SkipAssistantPrefs.enabledCategories(context)
            if (categories.isEmpty()) {
                cache[cacheKey] = emptyList()
                return@withContext bvid to emptyList()
            }

            val hash = sha256Hex(bvid)
            val catJson =
                URLEncoder.encode(
                    categories.joinToString(prefix = "[", postfix = "]") { "\"$it\"" },
                    "UTF-8",
                )
            val url = "$base/api/skipSegments/$hash?categories=$catJson"

            val list =
                runCatching {
                    val body = httpGet(url)
                    parseSegments(body, categories)
                }.getOrDefault(emptyList())

            cache[cacheKey] = list
            bvid to list
        }

    suspend fun submitSegment(
        context: Context,
        uiState: Any?,
        startMs: Long,
        endMs: Long,
        category: String,
        videoDurationMs: Long,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bvid = resolveBvid(context, uiState) ?: error("未找到当前视频 BVID")
                if (endMs <= startMs) error("结束时间必须大于开始时间")
                val base = SkipAssistantPrefs.serverUrl(context).trimEnd('/')
                val payload =
                    JSONObject()
                        .put("videoID", bvid)
                        .put("userID", SkipAssistantPrefs.submitUserId(context))
                        .put("userAgent", "newBV")
                        .put("startTime", startMs / 1000.0)
                        .put("endTime", endMs / 1000.0)
                        .put("category", category)
                        .put("actionType", "skip")
                        .put("videoDuration", (videoDurationMs.coerceAtLeast(endMs)) / 1000.0)

                val conn =
                    (URL("$base/api/skipSegments").openConnection() as HttpURLConnection)
                try {
                    conn.requestMethod = "POST"
                    conn.doOutput = true
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 10_000
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    conn.setRequestProperty("Accept", "application/json")
                    conn.setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                    )
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                        it.write(payload.toString())
                    }
                    val code = conn.responseCode
                    val body =
                        (if (code in 200..299) conn.inputStream else conn.errorStream)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                    if (code !in 200..299) {
                        val msg =
                            runCatching {
                                JSONObject(body).optString("message").takeIf { m -> m.isNotBlank() }
                            }.getOrNull()
                        error(msg ?: "提交失败 HTTP $code")
                    }
                    cache.clear()
                } finally {
                    conn.disconnect()
                }
            }
        }

    private fun parseSegments(
        body: String,
        allowed: Set<String>,
    ): List<SkipSegment> {
        if (body.isBlank()) return emptyList()
        val result = mutableListOf<SkipSegment>()
        val root = JSONArray(body)
        for (i in 0 until root.length()) {
            val videoObj = root.optJSONObject(i) ?: continue
            val segments = videoObj.optJSONArray("segments") ?: continue
            for (j in 0 until segments.length()) {
                val s = segments.optJSONObject(j) ?: continue
                val actionType = s.optString("actionType", "skip")
                if (actionType != "skip") continue
                val category = s.optString("category", "")
                if (category !in allowed) continue
                val segArray = s.optJSONArray("segment") ?: continue
                if (segArray.length() < 2) continue
                val startSec = segArray.optDouble(0, 0.0)
                val endSec = segArray.optDouble(1, 0.0)
                if (endSec <= startSec) continue
                result.add(
                    SkipSegment(
                        uuid = s.optString("UUID", "$category-$startSec-$endSec"),
                        category = category,
                        startMs = (startSec * 1000.0).toLong(),
                        endMs = (endSec * 1000.0).toLong(),
                    ),
                )
            }
        }
        return result.sortedBy { it.startMs }
    }

    fun resolveBvid(
        context: Context,
        uiState: Any?,
    ): String? {
        if (uiState == null) return null

        val visited = java.util.IdentityHashMap<Any, Boolean>()
        val queue = ArrayDeque<Any?>()
        queue.add(uiState)
        var aid: Long? = null
        var steps = 0

        while (queue.isNotEmpty() && steps < 80) {
            steps++
            val obj = queue.removeFirst() ?: continue
            if (visited.put(obj, true) != null) continue

            if (obj is String) {
                Regex("BV[0-9A-Za-z]{10}").find(obj)?.let { return it.value }
                continue
            }
            if (obj is Number) continue
            if (obj.javaClass.isPrimitive) continue

            val cls = obj.javaClass
            runCatching {
                for (field in cls.declaredFields) {
                    if (field.isSynthetic || java.lang.reflect.Modifier.isStatic(field.modifiers)) continue
                    field.isAccessible = true
                    val v = field.get(obj) ?: continue
                    val name = field.name.lowercase()
                    if (v is String && v.isNotBlank()) {
                        if (name.contains("bvid") || Regex("BV[0-9A-Za-z]{10}").matches(v)) {
                            return v
                        }
                    }
                    if ((v is Long || v is Int) && (name == "aid" || name == "avid")) {
                        val num = (v as Number).toLong()
                        if (num > 0L) aid = num
                    } else if (v !is String && v !is Number && v !is Boolean) {
                        queue.add(v)
                    }
                }
                for (m in cls.methods) {
                    if (m.parameterTypes.isEmpty() && m.name.startsWith("get")) {
                        val name = m.name.lowercase()
                        if (name.contains("bvid") || name.contains("aid") || name.contains("video")) {
                            val v = runCatching { m.invoke(obj) }.getOrNull() ?: continue
                            if (v is String && v.isNotBlank() &&
                                (name.contains("bvid") || Regex("BV[0-9A-Za-z]{10}").containsMatchIn(v))
                            ) {
                                return v
                            }
                            if ((v is Long || v is Int) && name.contains("aid")) {
                                aid = (v as Number).toLong()
                            } else if (v !is String && v !is Number && v !is Boolean) {
                                queue.add(v)
                            }
                        }
                    }
                }
            }
        }

        aid?.let { id ->
            bvidByAid[id]?.let { return it }
            val fetched =
                runCatching {
                    val body = httpGet("https://api.bilibili.com/x/web-interface/view?aid=$id")
                    JSONObject(body).optJSONObject("data")?.optString("bvid").orEmpty()
                }.getOrNull().orEmpty()
            if (fetched.startsWith("BV")) {
                bvidByAid[id] = fetched
                return fetched
            }
        }

        return Regex("BV[0-9A-Za-z]{10}").find(uiState.toString())?.value
    }

    private fun httpGet(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            )
            val code = conn.responseCode
            if (code !in 200..299) return ""
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

private fun normalizeMs(
    value: Long,
    totalDuration: Long,
): Long {
    if (value <= 0L) return 0L
    return if (totalDuration > 0L && totalDuration < 86_400L && value <= totalDuration) {
        value * 1000L
    } else {
        value
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}

@Composable
fun SkipAssistantOverlay(
    uiState: Any?,
    currentTime: Long,
    totalDuration: Long,
    onSeekTo: (Long) -> Unit,
) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SkipAssistantPrefs.isEnabled(context)) }
    var promptMode by remember { mutableStateOf(SkipAssistantPrefs.isPromptMode(context)) }
    var segments by remember { mutableStateOf<List<SkipSegment>>(emptyList()) }
    var videoKey by remember { mutableStateOf<String?>(null) }
    var pendingPrompt by remember { mutableStateOf<SkipSegment?>(null) }
    val skipped = remember { mutableSetOf<String>() }
    var lastSkipAt by remember { mutableStateOf(0L) }

    enabled = SkipAssistantPrefs.isEnabled(context)
    promptMode = SkipAssistantPrefs.isPromptMode(context)

    LaunchedEffect(uiState, enabled) {
        if (!enabled) {
            segments = emptyList()
            pendingPrompt = null
            return@LaunchedEffect
        }
        val (bvid, list) = SkipAssistantRepo.fetchSegments(context, uiState)
        videoKey = bvid
        segments = list
        pendingPrompt = null
        skipped.clear()
    }

    if (!enabled || segments.isEmpty()) return

    val totalMs = normalizeMs(totalDuration, 0L)
    val timeMs = normalizeMs(currentTime, totalDuration)

    LaunchedEffect(timeMs, segments, promptMode) {
        val now = SystemClock.uptimeMillis()
        val active = segments.firstOrNull { seg ->
            timeMs in seg.startMs..seg.endMs &&
                seg.uuid !in skipped &&
                abs(timeMs - seg.endMs) > 800L
        }

        if (active == null) {
            pendingPrompt = null
            return@LaunchedEffect
        }

        val label = SkipAssistantPrefs.categoryLabel(active.category)
        if (!promptMode) {
            if (now - lastSkipAt > 1500L) {
                skipped.add(active.uuid)
                lastSkipAt = now
                onSeekTo(active.endMs)
                Toast.makeText(context, "已自动跳过：$label", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingPrompt = active
        }
    }

    val prompt = pendingPrompt ?: return
    val label = SkipAssistantPrefs.categoryLabel(prompt.category)
    val remainSec = ((prompt.endMs - timeMs).coerceAtLeast(0L) / 1000L).coerceAtLeast(1L)
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    LaunchedEffect(prompt.uuid) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(bottom = 120.dp, end = 40.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Box(
            modifier =
                Modifier
                    .shadow(
                        elevation = if (focused) 12.dp else 0.dp,
                        shape = shape,
                        ambientColor = Color(0xFF6FD8FF),
                        spotColor = Color(0xFF6FD8FF),
                    )
                    .clip(shape)
                    .background(if (focused) Color.White else Color(0xDD1E1F22))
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
                                skipped.add(prompt.uuid)
                                pendingPrompt = null
                                onSeekTo(prompt.endMs)
                                true
                            }
                            event.type == KeyEventType.KeyDown && event.key == Key.Back -> {
                                skipped.add(prompt.uuid)
                                pendingPrompt = null
                                true
                            }
                            else -> false
                        }
                    }
                    .focusRequester(focusRequester)
                    .focusable()
                    .touchClickable(
                        onClick = {
                            skipped.add(prompt.uuid)
                            pendingPrompt = null
                            onSeekTo(prompt.endMs)
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Text(
                text = "跳过 $label (${remainSec}秒)  按确定",
                color = if (focused) Color(0xFF15222C) else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun SubmitSkipSegmentDialog(
    uiState: Any?,
    currentTime: Long,
    totalDuration: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val totalMs = normalizeMs(totalDuration, 0L)
    val nowMs = normalizeMs(currentTime, totalDuration)

    var startMs by remember { mutableLongStateOf(nowMs.coerceAtLeast(0L)) }
    var endMs by remember {
        mutableLongStateOf(
            (nowMs + 30_000L).let { candidate ->
                if (totalMs > nowMs) candidate.coerceAtMost(totalMs) else candidate
            },
        )
    }
    var selectedCategory by remember { mutableStateOf("sponsor") }
    var submitting by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .width(600.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF20303F))
                        .padding(horizontal = 26.dp, vertical = 22.dp),
            ) {
                Text(
                    text = "提交空降片段",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "可让视频继续播放，分别点开始/结束的「当前」记录时间；错误标注会被社区投票隐藏。",
                    color = Color(0xFFB8C7D6),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )

                Spacer(Modifier.height(16.dp))

                TimeRow(
                    label = "开始时间",
                    timeMs = startMs,
                    onMinus5 = {
                        startMs = (startMs - 5_000L).coerceAtLeast(0L)
                    },
                    onPlus5 = {
                        startMs = (startMs + 5_000L).coerceAtMost(
                            (if (totalMs > 0L) totalMs else Long.MAX_VALUE),
                        )
                    },
                    onNow = {
                        startMs = nowMs.coerceAtLeast(0L)
                    },
                    firstButtonFocus = firstFocus,
                )

                Spacer(Modifier.height(12.dp))

                TimeRow(
                    label = "结束时间",
                    timeMs = endMs,
                    onMinus5 = {
                        endMs = (endMs - 5_000L).coerceAtLeast(0L)
                    },
                    onPlus5 = {
                        endMs = (endMs + 5_000L).coerceAtMost(
                            (if (totalMs > 0L) totalMs else Long.MAX_VALUE),
                        )
                    },
                    onNow = {
                        endMs = nowMs.coerceAtLeast(0L)
                    },
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "片段类型",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))

                CategoryFlow(
                    selected = selectedCategory,
                    onSelect = { selectedCategory = it },
                )

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    SubmitDialogButton(
                        text = "取消",
                        primary = false,
                        enabled = !submitting,
                    ) { onDismiss() }
                    SubmitDialogButton(
                        text = if (submitting) "提交中…" else "提交",
                        primary = true,
                        enabled = !submitting,
                    ) {
                        if (submitting) return@SubmitDialogButton
                        val start = startMs.coerceAtLeast(0L)
                        val end = endMs.coerceAtLeast(0L)
                        if (end <= start) {
                            Toast.makeText(context, "结束时间必须大于开始时间", Toast.LENGTH_SHORT).show()
                            return@SubmitDialogButton
                        }
                        submitting = true
                        scope.launch {
                            val result =
                                SkipAssistantRepo.submitSegment(
                                    context = context,
                                    uiState = uiState,
                                    startMs = start,
                                    endMs = end,
                                    category = selectedCategory,
                                    videoDurationMs = totalMs.coerceAtLeast(end),
                                )
                            submitting = false
                            result.onSuccess {
                                Toast.makeText(context, "提交成功", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "提交失败: ${it.message ?: "未知错误"}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeRow(
    label: String,
    timeMs: Long,
    onMinus5: () -> Unit,
    onPlus5: () -> Unit,
    onNow: () -> Unit,
    firstButtonFocus: FocusRequester? = null,
) {
    Column {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SubmitTimeChip(
                text = "-5 秒",
                modifier = if (firstButtonFocus != null) Modifier.focusRequester(firstButtonFocus) else Modifier,
                onClick = onMinus5,
            )
            Text(
                text = formatDurationMs(timeMs),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(56.dp),
            )
            SubmitTimeChip(text = "+5 秒", onClick = onPlus5)
            SubmitTimeChip(text = "当前", onClick = onNow)
        }
    }
}

@Composable
private fun SubmitTimeChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier =
            modifier
                .shadow(
                    elevation = if (focused) 12.dp else 0.dp,
                    shape = shape,
                    ambientColor = Color(0xFF6FD8FF),
                    spotColor = Color(0xFF6FD8FF),
                )
                .clip(shape)
                .background(if (focused) Color.White else Color.Transparent)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color(0xFF5F7588),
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (focused) Color(0xFF15222C) else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryFlow(
    selected: String,
    onSelect: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SkipAssistantPrefs.allCategories.forEach { (key, label) ->
            val isSelected = selected == key
            var focused by remember(key) { mutableStateOf(false) }
            val shape = RoundedCornerShape(16.dp)
            val bg =
                when {
                    focused -> Color.White
                    isSelected -> Color(0xFF17A6DF)
                    else -> Color.Transparent
                }
            val fg =
                when {
                    focused -> Color(0xFF15222C)
                    else -> Color.White
                }
            val borderColor =
                when {
                    focused -> Color(0xFF6FD8FF)
                    isSelected -> Color(0xFF17A6DF)
                    else -> Color(0xFF5F7588)
                }

            Box(
                modifier =
                    Modifier
                        .shadow(
                            elevation = if (focused) 10.dp else 0.dp,
                            shape = shape,
                            ambientColor = Color(0xFF6FD8FF),
                            spotColor = Color(0xFF6FD8FF),
                        )
                        .clip(shape)
                        .background(bg)
                        .border(
                            width = if (focused) 2.dp else 1.dp,
                            color = borderColor,
                            shape = shape,
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                (event.key == Key.Enter || event.key == Key.DirectionCenter)
                            ) {
                                onSelect(key)
                                true
                            } else {
                                false
                            }
                        }
                        .focusable()
                        .touchClickable(onClick = { onSelect(key) })
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected || focused) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun SubmitDialogButton(
    text: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val bg =
        when {
            !enabled -> Color(0xFF334454)
            focused && primary -> Color(0xFFFFFFFF)
            focused -> Color(0xFF3A5066)
            primary -> Color(0xFFE8F3FA)
            else -> Color.Transparent
        }
    val fg =
        when {
            !enabled -> Color(0xFF8BA0B4)
            focused -> Color(0xFF15222C)
            primary -> Color(0xFF15222C)
            else -> Color.White
        }
    val borderColor =
        when {
            focused -> Color(0xFF6FD8FF)
            primary -> Color.Transparent
            else -> Color(0xFF6F8497)
        }

    Box(
        modifier =
            Modifier
                .shadow(
                    elevation = if (focused) 10.dp else 0.dp,
                    shape = shape,
                    ambientColor = Color(0xFF6FD8FF),
                    spotColor = Color(0xFF6FD8FF),
                )
                .clip(shape)
                .background(bg)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = borderColor,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                    ) {
                        if (enabled) onClick()
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = { if (enabled) onClick() })
                .padding(horizontal = 22.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SkipServerEditDialog(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(current) { mutableStateOf(current) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { focusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .width(520.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF22252A))
                        .padding(20.dp),
            ) {
                Text(
                    text = "自定义空降助手服务器",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "默认 https://sponsor.ajay.app，可填自建/镜像地址",
                    color = Color(0xFFA5B2BF),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(12.dp))

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF111316))
                            .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Color(0xFF6FD8FF)),
                        singleLine = true,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.Enter || event.key == Key.DirectionCenter)
                                    ) {
                                        onSave(text)
                                        true
                                    } else if (event.type == KeyEventType.KeyDown &&
                                        event.key == Key.Back
                                    ) {
                                        onDismiss()
                                        true
                                    } else {
                                        false
                                    }
                                },
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    SkipDialogButton("取消", primary = false) { onDismiss() }
                    SkipDialogButton("保存", primary = true) { onSave(text) }
                }
            }
        }
    }
}

@Composable
private fun SkipDialogButton(
    text: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(
                    when {
                        primary && focused -> Color(0xFFB4E3FF)
                        primary -> Color(0xFF8FD3FF)
                        focused -> Color(0xFF4A4F58)
                        else -> Color(0xFF34373D)
                    },
                )
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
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
                .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            color = if (primary) Color(0xFF102130) else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SkipAssistantSettingContent() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SkipAssistantPrefs.isEnabled(context)) }
    var promptMode by remember { mutableStateOf(SkipAssistantPrefs.isPromptMode(context)) }
    var categories by remember { mutableStateOf(SkipAssistantPrefs.enabledCategories(context)) }
    var serverDisplay by remember { mutableStateOf(SkipAssistantPrefs.serverUrl(context)) }
    var showServerDialog by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "空降助手",
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFF1F1F1F),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "基于 SponsorBlock 数据库自动跳过视频中的广告、赞助、片头片尾等片段",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF757575),
            modifier = Modifier.padding(bottom = 8.dp),
        )

        SkipToggleSettingRow(
            title = "启用空降助手",
            subtitle = if (enabled) "已开启，播放时自动查询并跳过片段" else "已关闭",
            checked = enabled,
            onCheckedChange = {
                enabled = it
                SkipAssistantPrefs.setEnabled(context, it)
            },
        )

        SkipToggleSettingRow(
            title = "跳过方式",
            subtitle = if (promptMode) "命中片段时显示跳过按钮，按确认跳过" else "命中片段直接自动跳过",
            checked = promptMode,
            onCheckedChange = {
                promptMode = it
                SkipAssistantPrefs.setPromptMode(context, it)
            },
        )

        SkipActionSettingRow(
            title = "自定义服务器",
            subtitle = serverDisplay,
            actionText = "修改",
            onClick = { showServerDialog = true },
        )

        Text(
            text = "跳过分类",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF1F1F1F),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
        )

        SkipAssistantPrefs.allCategories.forEach { (key, label) ->
            val isOn = key in categories
            SkipToggleSettingRow(
                title = label,
                subtitle = "分类代码：$key",
                checked = isOn,
                onCheckedChange = { next ->
                    SkipAssistantPrefs.setCategoryEnabled(context, key, next)
                    categories = SkipAssistantPrefs.enabledCategories(context)
                },
            )
        }

        Text(
            text = "说明：查询按 BVID 哈希匿名请求，不上传任何 B 站账号信息；网络失败不影响正常播放。",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF888888),
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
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
}

@Composable
private fun SkipToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor by animateColorAsState(
        targetValue = if (focused) Color(0xFFF1EFF7) else Color.Transparent,
        label = "toggleRowBg",
    )

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgColor)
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
                        onCheckedChange(!checked)
                        true
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = { onCheckedChange(!checked) })
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color(0xFF1F1F1F),
                    fontSize = 16.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF6E6E6E),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(16.dp))
            SkipToggleSwitch(checked = checked)
        }
    }
}

@Composable
private fun SkipActionSettingRow(
    title: String,
    subtitle: String,
    actionText: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bgColor by animateColorAsState(
        targetValue = if (focused) Color(0xFFF1EFF7) else Color.Transparent,
        label = "actionRowBg",
    )

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgColor)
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
                    color = Color(0xFF1F1F1F),
                    fontSize = 16.sp,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF6E6E6E),
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = actionText,
                color = Color(0xFF635B80),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SkipToggleSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 26.dp else 3.dp,
        label = "skipSwitchThumb",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF635B80) else Color.White,
        label = "skipSwitchTrack",
    )

    Box(
        modifier =
            modifier
                .width(52.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .border(2.dp, Color(0xFF635B80), RoundedCornerShape(50)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (checked) Color.White else Color(0xFF5F5C68)),
        )
    }
}
