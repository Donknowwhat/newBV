package dev.frost819.newbv.app.viewmodel.comment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.frost819.newbv.biliapi.entity.ApiType
import dev.frost819.newbv.biliapi.entity.comment.Comment
import dev.frost819.newbv.biliapi.repositories.CommentRepository
import dev.frost819.newbv.core.log.Loggers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.IdentityHashMap
import javax.inject.Inject

private const val COMMENT_LOAD_TIMEOUT_MS = 10_000L

/** 单个 B 站表情。 */
data class CommentEmote(
    val text: String,
    val url: String,
)

/*
 * 评论区数据层级：
 *
 * CommentUiState
 * └── commentLists: Map<CommentSort, CommentListState>     每个排序一份主评论列表
 *     ├── comments: List<Comment>                          主评论（一级评论）
 *     ├── replyPreviews: Map<Long, List<Comment>>      rootRpid -> 收起态楼中楼预览
 *     └── replyLists: Map<Long, ReplyListState>        rootRpid -> 楼中楼（二级评论容器）
 *         └── replies: List<Comment>                       楼中楼内的回复
 */

/** 评论排序方式。 */
enum class CommentSort(
    val apiValue: Int,
    val displayName: String,
) {
    /** 按热度排序。 */
    Hot(1, "热门"),

    /** 按发布时间排序。 */
    Latest(0, "最新"),
}

/**
 * 单个根评论的楼中楼状态。
 */
data class ReplyListState(
    val rootRpid: Long,
    val replies: List<Comment> = emptyList(),
    val page: Int = 0,
    val total: Int = 0,
    val hasMore: Boolean = false,
    val expanded: Boolean = false,
    val loaded: Boolean = false,
    val initialLoading: Boolean = false,
    val initialError: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: Boolean = false,
)

/**
 * 单一排序下的主评论分页状态。
 */
data class CommentListState(
    val comments: List<Comment> = emptyList(),
    val page: Int = 0,
    val total: Int = 0,
    val hasMore: Boolean = true,
    val loaded: Boolean = false,
    val initialLoading: Boolean = false,
    val initialError: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: Boolean = false,
    val replyLists: Map<Long, ReplyListState> = emptyMap(),
    val replyPreviews: Map<Long, List<Comment>> = emptyMap(),
) {
    /** 获取指定根评论的楼中楼状态。 */
    fun replyList(rootRpid: Long): ReplyListState? = replyLists[rootRpid]

    /** 获取指定根评论的楼中楼预览（收起态展示，可能为空）。 */
    fun replyPreview(rootRpid: Long): List<Comment> = replyPreviews[rootRpid].orEmpty()

    /** 当前排序是否具备加载下一页的条件。 */
    internal fun canLoadMore(): Boolean = loaded && !initialLoading && !loadingMore && hasMore
}

/** 评论弹窗 UI 状态。 */
data class CommentUiState(
    val aid: Long = 0L,
    val sort: CommentSort = CommentSort.Hot,
    val commentLists: Map<CommentSort, CommentListState> = emptyMap(),
    val likingIds: Set<Long> = emptySet(),
    val emotes: List<CommentEmote> = emptyList(),
    val loadingEmotes: Boolean = false,
) {
    /** 当前排序对应的评论分页状态。 */
    val commentList: CommentListState get() = commentLists[sort] ?: CommentListState()

    /** 当前排序的评论列表。 */
    val comments: List<Comment> get() = commentList.comments

    /** 当前排序的评论总数。 */
    val total: Int get() = commentList.total

    /** 当前排序是否还有下一页。 */
    val hasMore: Boolean get() = commentList.hasMore

    /** 当前排序第一页是否加载中。 */
    val loading: Boolean get() = commentList.initialLoading

    /** 当前排序第一页是否加载失败。 */
    val error: Boolean get() = commentList.initialError

    /** 当前排序是否正在加载后续页。 */
    val loadingMore: Boolean get() = commentList.loadingMore

    /** 当前排序后续页是否加载失败。 */
    val loadMoreError: Boolean get() = commentList.loadMoreError

    /** 在全部排序缓存中查找指定评论（含楼中楼与收起态预览）。 */
    fun findComment(rpid: Long): Comment? {
        commentLists.values.forEach { commentList ->
            commentList.comments.firstOrNull { it.rpid == rpid }?.let { return it }
            commentList.replyLists.values.forEach { replyList ->
                replyList.replies.firstOrNull { it.rpid == rpid }?.let { return it }
            }
            commentList.replyPreviews.values.forEach { previews ->
                previews.firstOrNull { it.rpid == rpid }?.let { return it }
            }
        }
        return null
    }
}

/** 评论弹窗一次性 UI 事件。 */
sealed interface CommentUiEffect {
    /** 显示 Toast 消息。 */
    data class ShowToast(
        val message: String,
    ) : CommentUiEffect
}

/** [ReplyListState] 是否具备加载下一页的条件。 */
internal fun ReplyListState.canLoadMore(): Boolean = loaded && !initialLoading && !loadingMore && hasMore

/**
 * 评论弹窗 ViewModel。
 */
@HiltViewModel
class CommentViewModel
    @Inject
    constructor(
        private val commentRepository: CommentRepository,
    ) : ViewModel() {
        private val logger = Loggers.get("CommentViewModel")

        private val _uiState = MutableStateFlow(CommentUiState())

        /** 当前评论弹窗状态。 */
        val uiState: StateFlow<CommentUiState> = _uiState.asStateFlow()

        private val _uiEffect = MutableSharedFlow<CommentUiEffect>(extraBufferCapacity = 1)

        /** 评论弹窗一次性事件（如 toast）。 */
        val uiEffect: SharedFlow<CommentUiEffect> = _uiEffect.asSharedFlow()

        private val commentJobs = mutableMapOf<CommentSort, Job>()
        private val commentGenerations = mutableMapOf<CommentSort, Long>()
        private val replyJobs = mutableMapOf<String, Job>()
        private val replyGenerations = mutableMapOf<String, Long>()

        /** 加载 B 站评论表情列表（只加载一次）。 */
        fun loadEmotes() {
            val state = _uiState.value
            if (state.loadingEmotes || state.emotes.isNotEmpty()) return
            viewModelScope.launch {
                _uiState.update { it.copy(loadingEmotes = true) }
                val list =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val (sessData, biliJct) = extractBiliCookies(commentRepository)
                            val cookieParts =
                                buildList {
                                    if (!sessData.isNullOrBlank()) add("SESSDATA=$sessData")
                                    if (!biliJct.isNullOrBlank()) add("bili_jct=$biliJct")
                                }.joinToString("; ")

                            val conn =
                                (URL("https://api.bilibili.com/x/emote/user/panel/web?business=reply")
                                    .openConnection() as HttpURLConnection)
                            try {
                                conn.requestMethod = "GET"
                                conn.connectTimeout = 10_000
                                conn.readTimeout = 10_000
                                if (cookieParts.isNotEmpty()) {
                                    conn.setRequestProperty("Cookie", cookieParts)
                                }
                                conn.setRequestProperty(
                                    "User-Agent",
                                    "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                                )
                                conn.setRequestProperty("Referer", "https://www.bilibili.com/")
                                val body =
                                    conn.inputStream
                                        .bufferedReader(Charsets.UTF_8)
                                        .use { it.readText() }
                                val root = JSONObject(body)
                                if (root.optInt("code", -1) != 0) {
                                    return@runCatching emptyList<CommentEmote>()
                                }
                                val packages =
                                    root.optJSONObject("data")?.optJSONArray("packages")
                                        ?: return@runCatching emptyList<CommentEmote>()
                                val result = mutableListOf<CommentEmote>()
                                for (i in 0 until packages.length()) {
                                    val pkg = packages.optJSONObject(i) ?: continue
                                    val emoteArr = pkg.optJSONArray("emote") ?: continue
                                    for (j in 0 until emoteArr.length()) {
                                        val e = emoteArr.optJSONObject(j) ?: continue
                                        val text = e.optString("text", "")
                                        val url =
                                            e.optString("url", "")
                                                .ifBlank { e.optString("gif_url", "") }
                                        if (text.isNotBlank()) {
                                            result.add(CommentEmote(text = text, url = url))
                                        }
                                    }
                                }
                                result.distinctBy { it.text }
                            } finally {
                                conn.disconnect()
                            }
                        }.getOrElse {
                            listOf(
                                "[doge]", "[微笑]", "[喜极而泣]", "[笑哭]", "[捂脸]", "[妙啊]",
                                "[打call]", "[吃瓜]", "[星星眼]", "[脱单doge]", "[害羞]", "[点赞]",
                            ).map { CommentEmote(text = it, url = "") }
                        }
                    }
                _uiState.update { it.copy(loadingEmotes = false, emotes = list) }
            }
        }

        /** 加载指定视频的第一页评论。 */
        fun load(aid: Long) {
            if (aid <= 0L) return
            val state = _uiState.value
            if (state.aid == aid && state.commentLists.isNotEmpty()) return
            cancelAll()
            _uiState.value = CommentUiState(aid = aid)
            startCommentsLoad(sort = _uiState.value.sort, aid = aid)
        }

        /** 刷新当前排序的评论列表，另一个排序的缓存保留。 */
        fun refresh() {
            val state = _uiState.value
            val aid = state.aid
            if (aid <= 0L) return
            val sort = state.sort
            cancelComments(sort)
            updateCommentList(sort) { CommentListState() }
            startCommentsLoad(sort = sort, aid = aid)
        }

        /** 切换热门/最新排序。 */
        fun changeSort(sort: CommentSort) {
            val state = _uiState.value
            if (state.sort == sort) return
            _uiState.update { it.copy(sort = sort) }
            val commentList = _uiState.value.commentLists[sort]
            if (commentList == null || (!commentList.loaded && !commentList.initialLoading)) {
                startCommentsLoad(sort = sort, aid = state.aid)
            }
        }

        /** 加载当前排序的下一页主评论。 */
        fun loadMoreComments() {
            val state = _uiState.value
            val sort = state.sort
            val commentList = state.commentLists[sort] ?: return
            val aid = state.aid
            if (aid <= 0L || !commentList.canLoadMore()) return

            val nextPage = commentList.page + 1
            val generation = nextCommentGeneration(sort)
            commentJobs[sort]?.cancel()
            commentJobs[sort] =
                viewModelScope.launch {
                    updateCommentList(sort) { it.copy(loadingMore = true, loadMoreError = false) }
                    try {
                        val page =
                            withTimeout(COMMENT_LOAD_TIMEOUT_MS) {
                                commentRepository.getComments(
                                    aid = aid,
                                    sort = sort.apiValue,
                                    page = nextPage,
                                    preferApiType = ApiType.Web,
                                )
                            }
                        if (!isCommentListCurrent(sort, aid, generation)) return@launch
                        val current = _uiState.value.commentLists[sort] ?: return@launch
                        val existing = current.comments.mapTo(HashSet()) { it.rpid }
                        val appended = page.comments.filter { it.rpid !in existing }
                        updateCommentList(sort) {
                            it.copy(
                                comments = it.comments + appended,
                                page = page.page,
                                total = page.total,
                                hasMore = page.hasMore && appended.isNotEmpty(),
                                loadingMore = false,
                                loadMoreError = false,
                                replyPreviews = it.replyPreviews + page.replyPreviews,
                            )
                        }
                    } catch (error: Throwable) {
                        rethrowCancellation(error)
                        logger.error(error) { "Failed to load more comments: aid=$aid, sort=${sort.name}" }
                        if (isCommentListCurrent(sort, aid, generation)) {
                            updateCommentList(sort) { it.copy(loadingMore = false, loadMoreError = true) }
                        }
                    }
                }
        }

        /** 展开或收起根评论的楼中楼。 */
        fun toggleReplies(rpid: Long) {
            if (rpid <= 0L) return
            val state = _uiState.value
            val sort = state.sort
            val commentList = state.commentLists[sort] ?: return
            val replyList = commentList.replyList(rpid) ?: ReplyListState(rootRpid = rpid)
            if (replyList.expanded) {
                updateReplyList(rpid, sort) { it.copy(expanded = false) }
                return
            }
            updateReplyList(rpid, sort) { it.copy(expanded = true) }
            if (!replyList.loaded && !replyList.initialLoading && !replyList.initialError) {
                startRepliesLoad(sort = sort, aid = state.aid, rootRpid = rpid, page = 1)
            }
        }

        /** 重新加载楼中楼第一页。 */
        fun retryReplies(rpid: Long) {
            if (rpid <= 0L) return
            val state = _uiState.value
            val sort = state.sort
            updateReplyList(rpid, sort) { it.copy(expanded = true, initialError = false) }
            startRepliesLoad(sort = sort, aid = state.aid, rootRpid = rpid, page = 1)
        }

        /** 加载指定根评论楼中楼的下一页。 */
        fun loadMoreReplies(rpid: Long) {
            if (rpid <= 0L) return
            val state = _uiState.value
            val sort = state.sort
            val replyList = state.commentLists[sort]?.replyList(rpid) ?: return
            if (!replyList.canLoadMore()) return
            startRepliesLoad(sort = sort, aid = state.aid, rootRpid = rpid, page = replyList.page + 1)
        }

        /** 点赞或取消点赞评论。 */
        fun toggleLike(rpid: Long) {
            val state = _uiState.value
            if (rpid <= 0L || rpid in state.likingIds) return
            val comment = state.findComment(rpid) ?: return
            val aid = state.aid
            val target = !comment.isLiked
            _uiState.update { it.copy(likingIds = it.likingIds + rpid) }
            viewModelScope.launch {
                try {
                    commentRepository.toggleCommentLike(
                        aid = aid,
                        rpid = rpid,
                        like = target,
                        preferApiType = ApiType.Web,
                    )
                    _uiState.update { current ->
                        current.copy(
                            commentLists =
                                current.commentLists.mapValues { (_, commentList) ->
                                    commentList.withCommentLike(rpid, target)
                                },
                        )
                    }
                } catch (error: Throwable) {
                    rethrowCancellation(error)
                    logger.error(error) { "Failed to toggle comment like: rpid=$rpid" }
                    _uiEffect.emit(CommentUiEffect.ShowToast("评论点赞失败: ${error.message ?: "未知错误"}"))
                } finally {
                    _uiState.update { it.copy(likingIds = it.likingIds - rpid) }
                }
            }
        }

        /** 发表评论或回复评论。 */
        fun sendComment(
            aid: Long,
            rootRpid: Long,
            text: String,
        ) {
            val content = text.trim()
            if (aid <= 0L || content.isEmpty()) return
            viewModelScope.launch {
                try {
                    postCommentDirect(
                        aid = aid,
                        rootRpid = rootRpid,
                        message = content,
                    ).getOrThrow()
                    refresh()
                    if (rootRpid > 0L) {
                        retryReplies(rootRpid)
                    }
                } catch (error: Throwable) {
                    rethrowCancellation(error)
                    logger.error(error) { "Failed to send comment: aid=$aid, rootRpid=$rootRpid" }
                    _uiEffect.emit(CommentUiEffect.ShowToast("发送失败: ${error.message ?: "未知错误"}"))
                }
            }
        }

        private suspend fun postCommentDirect(
            aid: Long,
            rootRpid: Long,
            message: String,
        ): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val (sessData, biliJct) = extractBiliCookies(commentRepository)
                    if (biliJct.isNullOrBlank()) {
                        error("未找到 bili_jct，请确认已登录 B 站账号")
                    }
                    val cookieParts =
                        buildList {
                            if (!sessData.isNullOrBlank()) add("SESSDATA=$sessData")
                            add("bili_jct=$biliJct")
                        }.joinToString("; ")

                    val form =
                        buildString {
                            append("type=1")
                            append("&oid=").append(aid)
                            append("&message=").append(URLEncoder.encode(message, "UTF-8"))
                            append("&root=").append(rootRpid)
                            append("&parent=").append(rootRpid)
                            append("&csrf=").append(URLEncoder.encode(biliJct, "UTF-8"))
                        }.toByteArray(Charsets.UTF_8)

                    val conn =
                        (URL("https://api.bilibili.com/x/v2/reply/add").openConnection() as HttpURLConnection)
                    try {
                        conn.requestMethod = "POST"
                        conn.doOutput = true
                        conn.connectTimeout = 10_000
                        conn.readTimeout = 10_000
                        conn.setRequestProperty("Cookie", cookieParts)
                        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                        conn.setRequestProperty(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                        )
                        conn.setRequestProperty("Referer", "https://www.bilibili.com/")
                        conn.setRequestProperty("Origin", "https://www.bilibili.com")
                        conn.outputStream.use { it.write(form) }

                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        val json = runCatching { JSONObject(body) }.getOrNull()
                        val apiCode = json?.optInt("code", -1) ?: -1
                        val apiMessage =
                            json?.optString("message", "").takeIf { it.isNotBlank() }
                                ?: json?.optString("msg", "").takeIf { it.isNotBlank() }
                                ?: body.take(120)
                        if (apiCode != 0) {
                            val friendly =
                                when (apiCode) {
                                    12015 -> "评论需要验证码（风控 12015）"
                                    12016 -> "评论内容含敏感信息（12016）"
                                    12051 -> "评论重复或频率过快（12051）"
                                    -101 -> "账号未登录（-101）"
                                    -111 -> "csrf 校验失败（-111）"
                                    else -> "$apiMessage ($apiCode)"
                                }
                            error(friendly)
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
            }

        private fun extractBiliCookies(root: Any): Pair<String?, String?> {
            var sessData: String? = null
            var biliJct: String? = null
            val visited = IdentityHashMap<Any, Boolean>()
            val queue = ArrayDeque<Pair<Any?, String?>>()
            queue.add(root to "commentRepository")
            var steps = 0
            while (queue.isNotEmpty() && steps < 200) {
                steps++
                val pair = queue.removeFirst()
                val obj = pair.first
                val pathStr = pair.second.orEmpty()
                if (obj == null) continue
                if (visited.put(obj, true) != null) continue

                val lowerPath = pathStr.lowercase()
                if (obj is String) {
                    if (obj.isNotBlank()) {
                        if (sessData == null && (lowerPath.contains("sessdata") || lowerPath.contains("sess_data"))) {
                            sessData = obj
                        }
                        if (biliJct == null &&
                            (lowerPath.contains("bili_jct") ||
                                lowerPath.contains("bilijct") ||
                                lowerPath.contains("csrf"))
                        ) {
                            biliJct = obj
                        }
                        parseCookieString(obj, lowerPath)?.let { (s, j) ->
                            if (sessData == null) sessData = s
                            if (biliJct == null) biliJct = j
                        }
                    }
                    continue
                }

                if (obj is StateFlow<*>) {
                    runCatching { obj.value }.getOrNull()?.let { queue.add(it to "$pathStr.value") }
                    continue
                }

                if (obj is Collection<*>) {
                    obj.forEachIndexed { index, item ->
                        if (item != null) queue.add(item to "$pathStr[$index]")
                    }
                    continue
                }

                if (obj is Map<*, *>) {
                    obj.forEach { (k, v) ->
                        val keyStr = k?.toString().orEmpty()
                        val lowerKey = keyStr.lowercase()
                        if (v is String && v.isNotBlank()) {
                            if (sessData == null && lowerKey.contains("sess")) sessData = v
                            if (biliJct == null && (lowerKey.contains("jct") || lowerKey.contains("csrf"))) {
                                biliJct = v
                            }
                        }
                        if (v != null) queue.add(v to "$pathStr.$keyStr")
                    }
                    continue
                }

                val clsName = obj.javaClass.name
                if (clsName == "okhttp3.Cookie" || (clsName.contains("okhttp") && clsName.endsWith(".Cookie"))) {
                    val name = runCatching { obj.javaClass.getMethod("name").invoke(obj) as? String }.getOrNull()
                    val value = runCatching { obj.javaClass.getMethod("value").invoke(obj) as? String }.getOrNull()
                    if (!value.isNullOrBlank()) {
                        when (name?.uppercase()) {
                            "SESSDATA" -> if (sessData == null) sessData = value
                            "BILI_JCT" -> if (biliJct == null) biliJct = value
                        }
                    }
                    continue
                }

                if (clsName.contains("OkHttpClient")) {
                    runCatching {
                        val cookieJar = obj.javaClass.getMethod("cookieJar").invoke(obj)
                        val httpUrlCls = Class.forName("okhttp3.HttpUrl")
                        val url =
                            httpUrlCls
                                .getMethod("get", String::class.java)
                                .invoke(null, "https://api.bilibili.com")
                        val cookies =
                            cookieJar?.javaClass
                                ?.getMethod("loadForRequest", httpUrlCls)
                                ?.invoke(cookieJar, url) as? Collection<*>
                        cookies?.forEach { queue.add(it to "$pathStr.cookieJar") }
                    }
                    continue
                }

                if (lowerPath.contains("cookie") ||
                    clsName.contains("Cookie") ||
                    clsName.contains("Account") ||
                    clsName.contains("User") ||
                    clsName.contains("Login")
                ) {
                    runCatching {
                        for (m in obj.javaClass.methods) {
                            if (m.parameterTypes.isEmpty() && m.name.startsWith("get") && m.name != "getClass") {
                                val res = runCatching { m.invoke(obj) }.getOrNull()
                                if (res is String && res.isNotBlank()) {
                                    val n = m.name.lowercase()
                                    if (sessData == null && n.contains("sess")) sessData = res
                                    if (biliJct == null && (n.contains("jct") || n.contains("csrf"))) {
                                        biliJct = res
                                    }
                                    parseCookieString(res, n)?.let { (s, j) ->
                                        if (sessData == null) sessData = s
                                        if (biliJct == null) biliJct = j
                                    }
                                } else if (res != null &&
                                    res !is String &&
                                    res !is Number &&
                                    res !is Boolean &&
                                    !res.javaClass.isPrimitive
                                ) {
                                    queue.add(res to "$pathStr.${m.name}()")
                                }
                            }
                        }
                    }
                }

                val depth = pathStr.count { it == '.' }
                if (depth < 5) {
                    runCatching {
                        var current: Class<*>? = obj.javaClass
                        while (current != null && current != Any::class.java) {
                            for (field in current.declaredFields) {
                                if (field.isSynthetic || java.lang.reflect.Modifier.isStatic(field.modifiers)) continue
                                val fName = field.name
                                val lowerF = fName.lowercase()
                                field.isAccessible = true
                                val value = runCatching { field.get(obj) }.getOrNull() ?: continue
                                if (value is String) {
                                    if (value.isNotBlank()) {
                                        if (sessData == null &&
                                            (lowerF.contains("sessdata") ||
                                                lowerF.contains("sess_data") ||
                                                lowerF == "sess")
                                        ) {
                                            sessData = value
                                        }
                                        if (biliJct == null &&
                                            (lowerF.contains("bili_jct") ||
                                                lowerF.contains("bilijct") ||
                                                lowerF.contains("csrf") ||
                                                lowerF == "jct")
                                        ) {
                                            biliJct = value
                                        }
                                        parseCookieString(value, "$pathStr.$fName")?.let { (s, j) ->
                                            if (sessData == null) sessData = s
                                            if (biliJct == null) biliJct = j
                                        }
                                    }
                                } else if (!value.javaClass.isPrimitive && value !is Number && value !is Boolean) {
                                    queue.add(value to "$pathStr.$fName")
                                }
                            }
                            current = current.superclass
                        }
                    }
                }
            }

            if (sessData == null || biliJct == null) {
                runCatching {
                    val cookieHandler = java.net.CookieHandler.getDefault() ?: return@runCatching
                    val uri = java.net.URI("https://api.bilibili.com")
                    val map = cookieHandler.get(uri, emptyMap<String, List<String>>())
                    map.values.flatten().forEach { cookieStr ->
                        parseCookieString(cookieStr, "cookieHandler")?.let { (s, j) ->
                            if (sessData == null) sessData = s
                            if (biliJct == null) biliJct = j
                        }
                    }
                }
            }
            return sessData to biliJct
        }

        private fun parseCookieString(
            raw: String,
            hint: String,
        ): Pair<String?, String?>? {
            if (!raw.contains("=")) return null
            var s: String? = null
            var j: String? = null
            raw.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val k = part.substring(0, idx).trim()
                    val v = part.substring(idx + 1).trim()
                    if (k.equals("SESSDATA", ignoreCase = true) || k.contains("sess", ignoreCase = true)) {
                        s = v
                    }
                    if (k.equals("bili_jct", ignoreCase = true) ||
                        k.contains("jct", ignoreCase = true) ||
                        k.contains("csrf", ignoreCase = true)
                    ) {
                        j = v
                    }
                }
            }
            if (s == null && j == null) {
                val lower = hint.lowercase()
                if (lower.contains("sess")) s = raw
                else if (lower.contains("jct") || lower.contains("csrf")) j = raw
            }
            return if (s != null || j != null) s to j else null
        }

        private fun startCommentsLoad(
            sort: CommentSort,
            aid: Long,
        ) {
            if (aid <= 0L) return
            val generation = nextCommentGeneration(sort)
            commentJobs[sort]?.cancel()
            commentJobs[sort] =
                viewModelScope.launch {
                    updateCommentList(sort) { it.copy(initialLoading = true, initialError = false) }
                    try {
                        val page =
                            withTimeout(COMMENT_LOAD_TIMEOUT_MS) {
                                commentRepository.getComments(
                                    aid = aid,
                                    sort = sort.apiValue,
                                    page = 1,
                                    preferApiType = ApiType.Web,
                                )
                            }
                        if (!isCommentListCurrent(sort, aid, generation)) return@launch
                        updateCommentList(sort) {
                            it.copy(
                                comments = page.comments.distinctBy { comment -> comment.rpid },
                                page = page.page,
                                total = page.total,
                                hasMore = page.hasMore,
                                loaded = true,
                                initialLoading = false,
                                initialError = false,
                                loadingMore = false,
                                loadMoreError = false,
                                replyPreviews = it.replyPreviews + page.replyPreviews,
                            )
                        }
                    } catch (error: Throwable) {
                        rethrowCancellation(error)
                        logger.error(error) { "Failed to load comments: aid=$aid, sort=${sort.name}" }
                        if (isCommentListCurrent(sort, aid, generation)) {
                            updateCommentList(sort) { it.copy(initialLoading = false, initialError = true) }
                        }
                    }
                }
        }

        private fun startRepliesLoad(
            sort: CommentSort,
            aid: Long,
            rootRpid: Long,
            page: Int,
        ) {
            if (aid <= 0L || rootRpid <= 0L) return
            val key = replyKey(sort, rootRpid)
            val generation = (replyGenerations[key] ?: 0L) + 1
            replyGenerations[key] = generation
            replyJobs.remove(key)?.cancel()
            replyJobs[key] =
                viewModelScope.launch {
                    val isFirst = page <= 1
                    updateReplyList(rootRpid, sort) {
                        if (isFirst) {
                            it.copy(expanded = true, initialLoading = true, initialError = false)
                        } else {
                            it.copy(loadingMore = true, loadMoreError = false)
                        }
                    }
                    try {
                        val result =
                            withTimeout(COMMENT_LOAD_TIMEOUT_MS) {
                                commentRepository.getReplies(
                                    aid = aid,
                                    rootRpid = rootRpid,
                                    page = page,
                                    preferApiType = ApiType.Web,
                                )
                            }
                        if (!isReplyListCurrent(key, sort, aid, generation)) return@launch
                        val current =
                            _uiState.value.commentLists[sort]?.replyList(rootRpid)
                                ?: ReplyListState(rootRpid = rootRpid)
                        val existing = current.replies.mapTo(HashSet()) { it.rpid }
                        val appended = result.comments.filter { it.rpid != rootRpid && it.rpid !in existing }
                        updateReplyList(rootRpid, sort) {
                            it.copy(
                                replies = if (isFirst) appended else it.replies + appended,
                                page = result.page,
                                total = result.total,
                                hasMore = result.hasMore && (isFirst || appended.isNotEmpty()),
                                loaded = true,
                                expanded = true,
                                initialLoading = false,
                                initialError = false,
                                loadingMore = false,
                                loadMoreError = false,
                            )
                        }
                    } catch (error: Throwable) {
                        rethrowCancellation(error)
                        logger.error(error) { "Failed to load replies: aid=$aid, rootRpid=$rootRpid, page=$page" }
                        if (isReplyListCurrent(key, sort, aid, generation)) {
                            updateReplyList(rootRpid, sort) {
                                if (isFirst) {
                                    it.copy(initialLoading = false, initialError = true, loaded = false)
                                } else {
                                    it.copy(loadingMore = false, loadMoreError = true)
                                }
                            }
                        }
                    } finally {
                        if (replyGenerations[key] == generation) replyJobs.remove(key)
                    }
                }
        }

        private fun nextCommentGeneration(sort: CommentSort): Long {
            val generation = (commentGenerations[sort] ?: 0L) + 1
            commentGenerations[sort] = generation
            return generation
        }

        private fun isCommentListCurrent(
            sort: CommentSort,
            aid: Long,
            generation: Long,
        ): Boolean = _uiState.value.aid == aid && commentGenerations[sort] == generation

        private fun isReplyListCurrent(
            key: String,
            sort: CommentSort,
            aid: Long,
            generation: Long,
        ): Boolean =
            _uiState.value.aid == aid &&
                replyGenerations[key] == generation &&
                _uiState.value.commentLists.containsKey(sort)

        private fun replyKey(
            sort: CommentSort,
            rootRpid: Long,
        ): String = "${sort.name}:$rootRpid"

        private fun updateCommentList(
            sort: CommentSort,
            transform: (CommentListState) -> CommentListState,
        ) {
            _uiState.update { state ->
                val commentList = state.commentLists[sort] ?: CommentListState()
                state.copy(commentLists = state.commentLists + (sort to transform(commentList)))
            }
        }

        private fun updateReplyList(
            rootRpid: Long,
            sort: CommentSort,
            transform: (ReplyListState) -> ReplyListState,
        ) {
            updateCommentList(sort) { commentList ->
                val replyList = commentList.replyLists[rootRpid] ?: ReplyListState(rootRpid = rootRpid)
                commentList.copy(replyLists = commentList.replyLists + (rootRpid to transform(replyList)))
            }
        }

        private fun cancelComments(sort: CommentSort) {
            commentJobs.remove(sort)?.cancel()
            commentGenerations.remove(sort)
            val prefix = "${sort.name}:"
            replyJobs.keys.filter { it.startsWith(prefix) }.forEach { key ->
                replyJobs.remove(key)?.cancel()
                replyGenerations.remove(key)
            }
        }

        private fun cancelAll() {
            commentJobs.values.forEach { it.cancel() }
            commentJobs.clear()
            commentGenerations.clear()
            replyJobs.values.forEach { it.cancel() }
            replyJobs.clear()
            replyGenerations.clear()
        }

        private fun rethrowCancellation(error: Throwable) {
            if (error is CancellationException && error !is TimeoutCancellationException) throw error
        }
    }

private fun CommentListState.withCommentLike(
    rpid: Long,
    liked: Boolean,
): CommentListState {
    fun transform(comment: Comment): Comment =
        if (comment.rpid == rpid) {
            comment.copy(
                isLiked = liked,
                likeCount = (comment.likeCount + if (liked) 1 else -1).coerceAtLeast(0L),
            )
        } else {
            comment
        }
    return copy(
        comments = comments.map { transform(it) },
        replyLists =
            replyLists.mapValues { (_, replyList) ->
                replyList.copy(replies = replyList.replies.map { transform(it) })
            },
        replyPreviews =
            replyPreviews.mapValues { (_, previews) ->
                previews.map { transform(it) }
            },
    )
}
