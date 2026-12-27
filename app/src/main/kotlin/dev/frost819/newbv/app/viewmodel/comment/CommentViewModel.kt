package dev.frost819.newbv.app.viewmodel.comment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.frost819.newbv.biliapi.entity.ApiType
import dev.frost819.newbv.biliapi.entity.comment.Comment
import dev.frost819.newbv.biliapi.repositories.CommentRepository
import dev.frost819.newbv.core.log.Loggers
import dev.frost819.newbv.data.datastore.Prefs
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
 * └── commentLists: Map<CommentSort, CommentListState>
 *     ├── comments: List<Comment>
 *     ├── replyPreviews: Map<Long, List<Comment>>
 *     └── replyLists: Map<Long, ReplyListState>
 *         └── replies: List<Comment>
 */

/** 评论排序方式。 */
enum class CommentSort(
    val apiValue: Int,
    val displayName: String,
) {
    Hot(1, "热门"),
    Latest(0, "最新"),
}

/** 单个根评论的楼中楼状态。 */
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

/** 单一排序下的主评论分页状态。 */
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
    fun replyList(rootRpid: Long): ReplyListState? = replyLists[rootRpid]

    fun replyPreview(rootRpid: Long): List<Comment> = replyPreviews[rootRpid].orEmpty()

    internal fun canLoadMore(): Boolean =
        loaded && !initialLoading && !loadingMore && hasMore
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
    val commentList: CommentListState get() = commentLists[sort] ?: CommentListState()

    val comments: List<Comment> get() = commentList.comments

    val total: Int get() = commentList.total

    val hasMore: Boolean get() = commentList.hasMore

    val loading: Boolean get() = commentList.initialLoading

    val error: Boolean get() = commentList.initialError

    val loadingMore: Boolean get() = commentList.loadingMore

    val loadMoreError: Boolean get() = commentList.loadMoreError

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
    data class ShowToast(
        val message: String,
    ) : CommentUiEffect
}

internal fun ReplyListState.canLoadMore(): Boolean =
    loaded && !initialLoading && !loadingMore && hasMore

@HiltViewModel
class CommentViewModel
    @Inject
    constructor(
        private val commentRepository: CommentRepository,
    ) : ViewModel() {
        private val logger = Loggers.get("CommentViewModel")

        private val _uiState = MutableStateFlow(CommentUiState())
        val uiState: StateFlow<CommentUiState> = _uiState.asStateFlow()

        private val _uiEffect = MutableSharedFlow<CommentUiEffect>(extraBufferCapacity = 1)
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
                        val sessData = Prefs.sessData
                        val biliJct = Prefs.biliJct
                        val cookieParts =
                            buildList {
                                if (sessData.isNotBlank()) add("SESSDATA=$sessData")
                                if (biliJct.isNotBlank()) add("bili_jct=$biliJct")
                                if (Prefs.buvid3.isNotBlank()) add("buvid3=${Prefs.buvid3}")
                            }.joinToString("; ")

                        runCatching {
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

        fun refresh() {
            val state = _uiState.value
            val aid = state.aid
            if (aid <= 0L) return
            val sort = state.sort
            cancelComments(sort)
            updateCommentList(sort) { CommentListState() }
            startCommentsLoad(sort = sort, aid = aid)
        }

        fun changeSort(sort: CommentSort) {
            val state = _uiState.value
            if (state.sort == sort) return
            _uiState.update { it.copy(sort = sort) }
            val commentList = _uiState.value.commentLists[sort]
            if (commentList == null || (!commentList.loaded && !commentList.initialLoading)) {
                startCommentsLoad(sort = sort, aid = state.aid)
            }
        }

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

        fun retryReplies(rpid: Long) {
            if (rpid <= 0L) return
            val state = _uiState.value
            val sort = state.sort
            updateReplyList(rpid, sort) { it.copy(expanded = true, initialError = false) }
            startRepliesLoad(sort = sort, aid = state.aid, rootRpid = rpid, page = 1)
        }

        fun loadMoreReplies(rpid: Long) {
            if (rpid <= 0L) return
            val state = _uiState.value
            val sort = state.sort
            val replyList = state.commentLists[sort]?.replyList(rpid) ?: return
            if (!replyList.canLoadMore()) return
            startRepliesLoad(sort = sort, aid = state.aid, rootRpid = rpid, page = replyList.page + 1)
        }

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
                    if (!Prefs.isLogin) {
                        error("账号未登录，请先在设置中登录 B 站账号")
                    }
                    val sessData = Prefs.sessData
                    val biliJct = Prefs.biliJct
                    if (biliJct.isBlank()) {
                        error("未找到 bili_jct，请确认已登录 B 站账号")
                    }
                    val cookieParts =
                        buildList {
                            if (sessData.isNotBlank()) add("SESSDATA=$sessData")
                            add("bili_jct=$biliJct")
                            if (Prefs.buvid3.isNotBlank()) add("buvid3=${Prefs.buvid3}")
                            if (Prefs.uid > 0L) add("DedeUserID=${Prefs.uid}")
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
                            json?.optString("message")?.takeIf { it.isNotBlank() }
                                ?: json?.optString("msg")?.takeIf { it.isNotBlank() }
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
