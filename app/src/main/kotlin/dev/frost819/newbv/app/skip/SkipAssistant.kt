package dev.frost819.newbv.app.skip

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.frost819.newbv.core.focus.touchClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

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

    val allCategories: List<Pair<String, String>> =
        listOf(
            "sponsor" to "赞助广告",
            "selfpromo" to "自我推广",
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
}

private object SkipAssistantRepo {
    private val cache = ConcurrentHashMap<String, List<SkipSegment>>()
    private val bvidByAid = ConcurrentHashMap<Long, String>()

    fun cached(bvid: String): List<SkipSegment>? = cache[bvid]

    suspend fun fetchSegments(
        context: Context,
        uiState: Any?,
    ): Pair<String?, List<SkipSegment>> =
        withContext(Dispatchers.IO) {
            val bvid = resolveBvid(context, uiState) ?: return@withContext null to emptyList()
            cache[bvid]?.let { return@withContext bvid to it }

            val categories = SkipAssistantPrefs.enabledCategories(context)
            if (categories.isEmpty()) {
                cache[bvid] = emptyList()
                return@withContext bvid to emptyList()
            }

            val hash = sha256Hex(bvid)
            val catJson =
                URLEncoder.encode(
                    categories.joinToString(prefix = "[", postfix = "]") { "\"$it\"" },
                    "UTF-8",
                )
            val url =
                "https://sponsor.ajay.app/api/skipSegments/$hash?categories=$catJson"

            val list =
                runCatching {
                    val body = httpGet(url)
                    parseSegments(body, categories)
                }.getOrDefault(emptyList())

            cache[bvid] = list
            bvid to list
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

    private fun resolveBvid(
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

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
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

    // 每次重组时刷新开关状态（从设置页回来可立即生效）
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

    val timeMs =
        if (totalDuration > 0L && totalDuration < 86_400L && currentTime <= totalDuration) {
            currentTime * 1000L
        } else {
            currentTime
        }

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
    val scope = rememberCoroutineScope()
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
                    .touchClickable {
                        skipped.add(prompt.uuid)
                        pendingPrompt = null
                        onSeekTo(prompt.endMs)
                    }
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
fun SkipAssistantSettingContent() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SkipAssistantPrefs.isEnabled(context)) }
    var promptMode by remember { mutableStateOf(SkipAssistantPrefs.isPromptMode(context)) }
    var categories by remember { mutableStateOf(SkipAssistantPrefs.enabledCategories(context)) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "空降助手",
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFF0F5FA),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "基于 SponsorBlock 数据库自动跳过视频中的广告、赞助、片头片尾等片段",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA5B2BF),
        )

        SkipSettingRow(
            title = "启用空降助手",
            subtitle = if (enabled) "已开启，播放时自动查询并跳过片段" else "已关闭",
            value = if (enabled) "开启" else "关闭",
            onClick = {
                enabled = !enabled
                SkipAssistantPrefs.setEnabled(context, enabled)
            },
        )

        SkipSettingRow(
            title = "跳过方式",
            subtitle = if (promptMode) "命中片段时显示跳过按钮，按确认跳过" else "命中片段直接自动跳过",
            value = if (promptMode) "提示确认" else "自动跳过",
            onClick = {
                promptMode = !promptMode
                SkipAssistantPrefs.setPromptMode(context, promptMode)
            },
        )

        Text(
            text = "跳过分类",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFFF0F5FA),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp),
        )

        SkipAssistantPrefs.allCategories.forEach { (key, label) ->
            val isOn = key in categories
            SkipSettingRow(
                title = label,
                subtitle = "分类代码：$key",
                value = if (isOn) "开启" else "关闭",
                onClick = {
                    val next = !isOn
                    SkipAssistantPrefs.setCategoryEnabled(context, key, next)
                    categories = SkipAssistantPrefs.enabledCategories(context)
                },
            )
        }

        Text(
            text = "说明：查询走 sponsor.ajay.app，按 BVID 哈希匿名请求，不上传任何 B 站账号信息；网络失败不影响正常播放。",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFA5B2BF),
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun SkipSettingRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (focused) 12.dp else 0.dp,
                    shape = shape,
                    ambientColor = Color(0xFF6FD8FF),
                    spotColor = Color(0xFF6FD8FF),
                )
                .clip(shape)
                .background(if (focused) Color.White else Color(0xFF22252A))
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color(0xFF6FD8FF) else Color.Transparent,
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (focused) Color(0xFF15222C) else Color(0xFFF0F5FA),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF3A4A57) else Color(0xFFA5B2BF),
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = if (focused) Color(0xFF15222C) else Color(0xFFD6E1EB),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
