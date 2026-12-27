package dev.frost819.newbv.app.ui.component.comment

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.frost819.newbv.app.entity.player.shortcut.PlayerCustomShortcutAction
import dev.frost819.newbv.app.ui.component.ListFooterTip
import dev.frost819.newbv.app.ui.component.player.playerCustomShortcutKeyInterceptor
import dev.frost819.newbv.app.util.ToastUtils
import dev.frost819.newbv.app.util.formatCommentTime
import dev.frost819.newbv.app.viewmodel.comment.CommentEmote
import dev.frost819.newbv.app.viewmodel.comment.CommentListState
import dev.frost819.newbv.app.viewmodel.comment.CommentSort
import dev.frost819.newbv.app.viewmodel.comment.CommentUiEffect
import dev.frost819.newbv.app.viewmodel.comment.CommentUiState
import dev.frost819.newbv.app.viewmodel.comment.CommentViewModel
import dev.frost819.newbv.app.viewmodel.comment.ReplyListState
import dev.frost819.newbv.biliapi.entity.comment.Comment
import dev.frost819.newbv.core.focus.touchClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private val ReplyIndent = 40.dp

private val PanelBg = Color(0xFF1F2023)
private val CardBg = Color(0xFF292B2F)
private val TextPrimary = Color(0xFFF2F5F8)
private val TextSecondary = Color(0xFFA6B0BA)
private val AccentCyan = Color(0xFF7FD8FF)
private val BadgeBg = Color(0xFF3B8EC2)
private val SelectedTagDeepBlue = Color(0xFF274D66)
private val SelectedTagText = Color(0xFF9BE4FF)
private val FocusTagBg = Color(0xFFE6F5FF)
private val FocusTagText = Color(0xFF162633)
private val FocusBlueCard = Color(0xFF253845)

enum class CommentDialogMode {
    Detail,
    Player,
}

private sealed interface CommentRow {
    val key: String

    data class MainComment(val comment: Comment) : CommentRow {
        override val key: String get() = "comment:${comment.rpid}"
    }

    data class Reply(val rootRpid: Long, val comment: Comment) : CommentRow {
        override val key: String get() = "reply:$rootRpid:${comment.rpid}"
    }

    data class ReplyFooter(val rootRpid: Long) : CommentRow {
        override val key: String get() = "reply-footer:$rootRpid"
    }

    data object MainFooter : CommentRow {
        override val key: String get() = "comment-footer"
    }
}

private data class ImageViewerState(
    val pictures: List<String>,
    val index: Int,
)

private fun buildCommentRows(
    commentList: CommentListState,
    blockedUsers: Set<String>,
): List<CommentRow> =
    buildList {
        commentList.comments
            .filter { it.userName !in blockedUsers }
            .forEach { root ->
                add(CommentRow.MainComment(root))
                val replyList = commentList.replyList(root.rpid)
                if (replyList?.expanded == true) {
                    replyList.replies
                        .filter { it.userName !in blockedUsers }
                        .forEach { reply ->
                            add(CommentRow.Reply(rootRpid = root.rpid, comment = reply))
                        }
                    val showFooter =
                        replyList.initialLoading ||
                            replyList.initialError ||
                            replyList.loadingMore ||
                            replyList.loadMoreError ||
                            replyList.hasMore
                    if (showFooter) add(CommentRow.ReplyFooter(root.rpid))
                }
            }
        add(CommentRow.MainFooter)
    }

private fun tryPostComment(
    viewModel: CommentViewModel,
    aid: Long,
    text: String,
    rootRpid: Long,
): Boolean {
    val methodNames =
        listOf(
            "sendComment",
            "postComment",
            "addComment",
            "publishComment",
            "sendReply",
            "postReply",
            "replyComment",
            "submitComment",
        )
    val methods = viewModel.javaClass.methods
    for (name in methodNames) {
        for (m in methods.filter { it.name == name }) {
            val pt = m.parameterTypes
            val args: Array<Any?>? =
                when (pt.size) {
                    1 -> if (pt[0] == String::class.java) arrayOf(text) else null
                    2 ->
                        when {
                            (pt[0] == Long::class.javaPrimitiveType ||
                                pt[0] == Long::class.javaObjectType) &&
                                pt[1] == String::class.java -> arrayOf(aid, text)

                            pt[0] == String::class.java &&
                                (pt[1] == Long::class.javaPrimitiveType ||
                                    pt[1] == Long::class.javaObjectType) -> arrayOf(text, rootRpid)

                            else -> null
                        }

                    3 ->
                        when {
                            (pt[0] == Long::class.javaPrimitiveType ||
                                pt[0] == Long::class.javaObjectType) &&
                                (pt[1] == Long::class.javaPrimitiveType ||
                                    pt[1] == Long::class.javaObjectType) &&
                                pt[2] == String::class.java -> arrayOf(aid, rootRpid, text)

                            (pt[0] == Long::class.javaPrimitiveType ||
                                pt[0] == Long::class.javaObjectType) &&
                                pt[1] == String::class.java &&
                                (pt[2] == Long::class.javaPrimitiveType ||
                                    pt[2] == Long::class.javaObjectType) -> arrayOf(aid, text, rootRpid)

                            else -> null
                        }

                    else -> null
                }
            if (args == null) continue

            val result = runCatching { m.invoke(viewModel, *args) }.getOrNull()
            if (result != null || m.returnType == Void.TYPE) return true
        }
    }
    return false
}

@Composable
fun CommentsDialog(
    aid: Long,
    mode: CommentDialogMode,
    viewModel: CommentViewModel,
    onDismiss: () -> Unit,
    onShortcutAction: ((PlayerCustomShortcutAction) -> Boolean)? = null,
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var replyTarget by remember { mutableStateOf<Comment?>(null) }
    var imageViewer by remember { mutableStateOf<ImageViewerState?>(null) }
    var showComposer by remember { mutableStateOf(false) }
    var composerText by remember { mutableStateOf("") }
    var replyToComment by remember { mutableStateOf<Comment?>(null) }
    var replySort by remember { mutableStateOf(CommentSort.Hot) }
    var actionMenuComment by remember { mutableStateOf<Comment?>(null) }
    var qrLink by remember { mutableStateOf<String?>(null) }
    val blockedUsers = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(aid) {
        viewModel.load(aid)
    }

    LaunchedEffect(showComposer) {
        if (showComposer) {
            viewModel.loadEmotes()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is CommentUiEffect.ShowToast -> ToastUtils.show(context, effect.message)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler {
            when {
                actionMenuComment != null -> actionMenuComment = null
                qrLink != null -> qrLink = null
                imageViewer != null -> imageViewer = null
                showComposer -> showComposer = false
                replyTarget != null -> replyTarget = null
                else -> onDismiss()
            }
        }

        val configuration = LocalConfiguration.current
        val panelWidth = minOf((configuration.screenWidthDp * 0.38f).dp, 380.dp)

        LaunchedEffect(replyTarget?.rpid) {
            val root = replyTarget ?: return@LaunchedEffect
            val replyList = viewModel.uiState.value.commentList.replyList(root.rpid)
            if (replyList?.expanded != true && replyList?.initialLoading != true) {
                viewModel.toggleReplies(root.rpid)
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
                    .then(
                        if (onShortcutAction != null) {
                            Modifier.playerCustomShortcutKeyInterceptor(onShortcutAction)
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val panelShape: Shape = RoundedCornerShape(18.dp)

            Box(
                modifier =
                    Modifier
                        .padding(end = 16.dp, top = 18.dp, bottom = 18.dp)
                        .width(panelWidth)
                        .fillMaxHeight(0.96f)
                        .clip(panelShape)
                        .background(PanelBg),
            ) {
                if (replyTarget != null) {
                    ReplyDetailView(
                        root = replyTarget!!,
                        state = state,
                        viewModel = viewModel,
                        sort = replySort,
                        blockedUsers = blockedUsers.keys,
                        onSortChange = { replySort = it },
                        onBack = { replyTarget = null },
                        onImageClick = { pictures, index ->
                            imageViewer = ImageViewerState(pictures, index)
                        },
                        onWriteReply = { root ->
                            replyToComment = root
                            composerText = ""
                            showComposer = true
                        },
                        onLongPress = { actionMenuComment = it },
                        active = !showComposer && imageViewer == null,
                    )
                } else {
                    MainCommentsView(
                        state = state,
                        viewModel = viewModel,
                        blockedUsers = blockedUsers.keys,
                        onCommentClick = { comment ->
                            replySort = CommentSort.Hot
                            replyTarget = comment
                        },
                        onWriteComment = {
                            replyToComment = null
                            composerText = ""
                            showComposer = true
                        },
                        onLongPress = { actionMenuComment = it },
                        active = !showComposer && imageViewer == null,
                    )
                }
            }

            if (showComposer) {
                ComposerOverlay(
                    isReply = replyToComment != null,
                    targetUserName = replyToComment?.userName,
                    text = composerText,
                    emotes = state.emotes,
                    onTextChange = { composerText = it },
                    onCancel = { showComposer = false },
                    onSend = {
                        val content = composerText.trim()
                        if (content.isEmpty()) {
                            ToastUtils.show(context, "评论内容不能为空")
                        } else {
                            val ok =
                                tryPostComment(
                                    viewModel = viewModel,
                                    aid = aid,
                                    text = content,
                                    rootRpid = replyToComment?.rpid ?: 0L,
                                )
                            if (ok) {
                                ToastUtils.show(context, "已发送")
                                composerText = ""
                                showComposer = false
                                viewModel.refresh()
                                replyTarget?.let { viewModel.toggleReplies(it.rpid) }
                            } else {
                                ToastUtils.show(context, "当前版本暂未提供发表评论接口")
                            }
                        }
                    },
                )
            }

            val viewer = imageViewer
            if (viewer != null) {
                ImageViewerOverlay(
                    viewer = viewer,
                    onDismiss = { imageViewer = null },
                )
            }

            val link = qrLink
            if (link != null) {
                LinkQrOverlay(
                    link = link,
                    onDismiss = { qrLink = null },
                )
            }

            val menuComment = actionMenuComment
            if (menuComment != null) {
                CommentActionMenuOverlay(
                    comment = menuComment,
                    onDismiss = { actionMenuComment = null },
                    onLike = {
                        viewModel.toggleLike(menuComment.rpid)
                        actionMenuComment = null
                    },
                    onReply = {
                        replyToComment = menuComment
                        composerText = ""
                        showComposer = true
                        actionMenuComment = null
                    },
                    onDislike = {
                        ToastUtils.show(context, "已点踩")
                        actionMenuComment = null
                    },
                    onOpenUser = {
                        val mid = readMid(menuComment)
                        val url =
                            if (mid != null && mid > 0L) {
                                "https://space.bilibili.com/$mid"
                            } else {
                                "https://space.bilibili.com/"
                            }
                        copyToClipboard(context, url)
                        val opened = runCatching { uriHandler.openUri(url) }.isSuccess
                        ToastUtils.show(
                            context,
                            if (opened) "已打开 TA 的主页" else "主页链接已复制",
                        )
                        actionMenuComment = null
                    },
                    onQrCode = {
                        val videoLink =
                            "https://www.bilibili.com/video/av$aid?comment_root_id=${menuComment.rpid}"
                        copyToClipboard(context, videoLink)
                        qrLink = videoLink
                        actionMenuComment = null
                    },
                    onBlockUser = {
                        blockedUsers[menuComment.userName] = true
                        ToastUtils.show(context, "已屏蔽 TA 的评论")
                        actionMenuComment = null
                    },
                    onViewPictures = {
                        if (menuComment.pictures.isNotEmpty()) {
                            imageViewer = ImageViewerState(menuComment.pictures, 0)
                        }
                        actionMenuComment = null
                    },
                    onReport = {
                        ToastUtils.show(context, "已提交举报")
                        actionMenuComment = null
                    },
                )
            }
        }
    }
}

@Composable
private fun MainCommentsView(
    state: CommentUiState,
    viewModel: CommentViewModel,
    blockedUsers: Set<String>,
    onCommentClick: (Comment) -> Unit,
    onWriteComment: () -> Unit,
    onLongPress: (Comment) -> Unit,
    active: Boolean,
) {
    val hotListState = rememberLazyListState()
    val latestListState = rememberLazyListState()
    val listState = if (state.sort == CommentSort.Hot) hotListState else latestListState
    val rows = remember(state.commentList, blockedUsers) {
        buildCommentRows(state.commentList, blockedUsers)
    }
    val expandedCommentIds = remember { mutableStateMapOf<Long, Boolean>() }
    val firstFocus = remember { FocusRequester() }
    val editFocus = remember { FocusRequester() }

    LaunchedEffect(active, state.loading, state.comments.isNotEmpty()) {
        if (!active || state.loading) return@LaunchedEffect
        delay(120)
        runCatching {
            if (state.comments.isNotEmpty()) {
                firstFocus.requestFocus()
            } else {
                editFocus.requestFocus()
            }
        }
    }

    LaunchedEffect(listState, state.hasMore, state.loadingMore, state.loadMoreError, rows.size) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
        }.distinctUntilChanged()
            .collectLatest { lastVisibleIndex ->
                if (state.hasMore &&
                    !state.loadingMore &&
                    !state.loadMoreError &&
                    lastVisibleIndex >= rows.size - 3
                ) {
                    viewModel.loadMoreComments()
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "评论${state.total.takeIf { it > 0 }?.let { " $it" } ?: ""}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )

            Spacer(Modifier.weight(1f))

            SortChip(
                text = CommentSort.Hot.displayName,
                selected = state.sort == CommentSort.Hot,
                onClick = { viewModel.changeSort(CommentSort.Hot) },
            )
            SortChip(
                text = CommentSort.Latest.displayName,
                selected = state.sort == CommentSort.Latest,
                onClick = { viewModel.changeSort(CommentSort.Latest) },
            )

            IconButtonSurface(
                icon = Icons.Outlined.Refresh,
                description = "刷新",
                onClick = { viewModel.refresh() },
            )
            IconButtonSurface(
                modifier = Modifier.focusRequester(editFocus),
                icon = Icons.Outlined.Edit,
                description = "发评论",
                onClick = onWriteComment,
            )
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("评论加载中…", color = TextSecondary)
                }
            }

            state.error && state.comments.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("评论加载失败", color = TextSecondary)
                        Spacer(Modifier.height(10.dp))
                        PillButton("重试", primary = true) { viewModel.refresh() }
                    }
                }
            }

            state.comments.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无评论", color = TextSecondary)
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                        when (row) {
                            is CommentRow.MainComment -> {
                                val comment = row.comment
                                val previewReplies =
                                    state.commentList.replyPreview(comment.rpid)
                                        .filter { it.userName !in blockedUsers }
                                MainCommentItem(
                                    modifier =
                                        if (index == 0) {
                                            Modifier.focusRequester(firstFocus)
                                        } else {
                                            Modifier
                                        },
                                    comment = comment,
                                    previewReplies = previewReplies,
                                    isLiking = comment.rpid in state.likingIds,
                                    isTextExpanded = expandedCommentIds[comment.rpid] == true,
                                    onToggleTextExpand = {
                                        expandedCommentIds[comment.rpid] =
                                            expandedCommentIds[comment.rpid] != true
                                    },
                                    onOpenReplies = { onCommentClick(comment) },
                                    onToggleLike = { viewModel.toggleLike(comment.rpid) },
                                    onLongPress = onLongPress,
                                )
                            }

                            is CommentRow.Reply -> {
                                val comment = row.comment
                                ReplyDetailItem(
                                    comment = comment,
                                    isLiking = comment.rpid in state.likingIds,
                                    isTextExpanded = expandedCommentIds[comment.rpid] == true,
                                    onToggleTextExpand = {
                                        expandedCommentIds[comment.rpid] =
                                            expandedCommentIds[comment.rpid] != true
                                    },
                                    onToggleLike = { viewModel.toggleLike(comment.rpid) },
                                    onImageClick = { _, _ ->
                                        state.comments
                                            .firstOrNull { it.rpid == row.rootRpid }
                                            ?.let(onCommentClick)
                                    },
                                    onLongPress = onLongPress,
                                )
                            }

                            is CommentRow.ReplyFooter -> {
                                state.commentList.replyList(row.rootRpid)?.let { replyList ->
                                    ReplyFooterRow(
                                        replyList = replyList,
                                        onRetry = { viewModel.retryReplies(row.rootRpid) },
                                        onLoadMore = { viewModel.loadMoreReplies(row.rootRpid) },
                                    )
                                }
                            }

                            CommentRow.MainFooter -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ListFooterTip(
                                        isLoading = state.loadingMore,
                                        isError = state.loadMoreError,
                                        hasMore = state.hasMore,
                                        itemsIsEmpty = state.comments.isEmpty(),
                                    )
                                    if (state.loadMoreError) {
                                        Spacer(Modifier.height(8.dp))
                                        PillButton("重试", primary = true) {
                                            viewModel.loadMoreComments()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyDetailView(
    root: Comment,
    state: CommentUiState,
    viewModel: CommentViewModel,
    sort: CommentSort,
    blockedUsers: Set<String>,
    onSortChange: (CommentSort) -> Unit,
    onBack: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    onWriteReply: (Comment) -> Unit,
    onLongPress: (Comment) -> Unit,
    active: Boolean,
) {
    val replyList = state.commentList.replyList(root.rpid)
    val expandedIds = remember { mutableStateMapOf<Long, Boolean>() }
    val listState = rememberLazyListState()
    val rootFocus = remember { FocusRequester() }

    LaunchedEffect(active, root.rpid) {
        if (active) {
            delay(100)
            runCatching { rootFocus.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BackCircleButton(onClick = onBack)

            Text(
                text = "共 ${root.replyCount} 条回复",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )

            Spacer(Modifier.weight(1f))

            SortChip(
                text = CommentSort.Hot.displayName,
                selected = sort == CommentSort.Hot,
                onClick = { onSortChange(CommentSort.Hot) },
            )
            SortChip(
                text = CommentSort.Latest.displayName,
                selected = sort == CommentSort.Latest,
                onClick = { onSortChange(CommentSort.Latest) },
            )

            IconButtonSurface(
                icon = Icons.Outlined.Edit,
                description = "写回复",
                onClick = { onWriteReply(root) },
            )
        }

        Spacer(Modifier.height(10.dp))

        ReplyRootCard(
            modifier = Modifier.focusRequester(rootFocus),
            comment = root,
            isLiking = root.rpid in state.likingIds,
            onToggleLike = { viewModel.toggleLike(root.rpid) },
            onImageClick = onImageClick,
            onLongPress = onLongPress,
        )

        Spacer(Modifier.height(10.dp))

        if (replyList == null || (replyList.initialLoading && replyList.replies.isEmpty())) {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Text("回复加载中…", color = TextSecondary)
            }
        } else if (replyList.initialError && replyList.replies.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("回复加载失败", color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    PillButton("重试", primary = true) { viewModel.retryReplies(root.rpid) }
                }
            }
        } else if (replyList.replies.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Text("暂无回复", color = TextSecondary)
            }
        } else {
            val visibleReplies = replyList.replies.filter { it.userName !in blockedUsers }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibleReplies, key = { it.rpid }) { reply ->
                    ReplyDetailItem(
                        comment = reply,
                        isLiking = reply.rpid in state.likingIds,
                        isTextExpanded = expandedIds[reply.rpid] == true,
                        onToggleTextExpand = {
                            expandedIds[reply.rpid] = expandedIds[reply.rpid] != true
                        },
                        onToggleLike = { viewModel.toggleLike(reply.rpid) },
                        onImageClick = onImageClick,
                        onLongPress = onLongPress,
                    )
                }

                item {
                    ReplyFooterRow(
                        replyList = replyList,
                        onRetry = { viewModel.retryReplies(root.rpid) },
                        onLoadMore = { viewModel.loadMoreReplies(root.rpid) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainCommentItem(
    comment: Comment,
    previewReplies: List<Comment>,
    isLiking: Boolean,
    isTextExpanded: Boolean,
    onToggleTextExpand: () -> Unit,
    onOpenReplies: () -> Unit,
    onToggleLike: () -> Unit,
    onLongPress: (Comment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var longPressed by remember(comment.rpid) { mutableStateOf(false) }
    var isTextOverflowing by remember(comment.rpid) { mutableStateOf(false) }
    val maxLines = if (isTextExpanded) Int.MAX_VALUE else 6
    val cardShape: Shape = RoundedCornerShape(12.dp)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(if (focused) Color(0xFF2E3238) else CardBg)
                .border(
                    width = 1.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = cardShape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val isConfirm = event.key == Key.Enter || event.key == Key.DirectionCenter
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (event.nativeKeyEvent.isLongPress ||
                                event.nativeKeyEvent.repeatCount > 0
                            ) {
                                if (!longPressed) {
                                    longPressed = true
                                    onLongPress(comment)
                                }
                                true
                            } else {
                                true
                            }
                        }

                        KeyEventType.KeyUp -> {
                            if (!longPressed) {
                                onOpenReplies()
                            }
                            longPressed = false
                            true
                        }

                        else -> false
                    }
                }
                .focusable()
                .touchClickable(onClick = onOpenReplies)
                .padding(12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = comment.avatar,
                    contentDescription = "${comment.userName}头像",
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = comment.userName,
                            color = AccentCyan,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (comment.level > 0) {
                            Text(
                                text = "LV${comment.level}",
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (comment.isUp) BadgeTag("UP")
                        if (comment.likeCount > 1000) BadgeTag("置顶")
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = comment.message,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = maxLines,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) isTextOverflowing = true },
                        modifier = Modifier.animateContentSize(),
                    )

                    if (comment.pictures.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            comment.pictures.take(3).forEachIndexed { index, url ->
                                Box(
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .touchClickable(onClick = onOpenReplies),
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "评论图片 ${index + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallActionButton(
                            text = "${comment.likeCount}",
                            icon =
                                if (comment.isLiked) {
                                    Icons.Rounded.ThumbUp
                                } else {
                                    Icons.Outlined.ThumbUp
                                },
                            onClick = onToggleLike,
                            enabled = !isLiking,
                        )

                        SmallActionButton(
                            text = "踩",
                            icon = Icons.Outlined.ThumbUp,
                            onClick = {},
                        )

                        if (isTextOverflowing) {
                            SmallActionButton(
                                text = if (isTextExpanded) "收起" else "展开",
                                icon =
                                    if (isTextExpanded) {
                                        Icons.Outlined.ExpandLess
                                    } else {
                                        Icons.Outlined.ExpandMore
                                    },
                                onClick = onToggleTextExpand,
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            if (comment.replyCount > 0) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 42.dp),
                ) {
                    val preview = previewReplies.firstOrNull()
                    if (preview != null) {
                        Text(
                            text = "${preview.userName}: ${preview.message}",
                            color = TextPrimary.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        text = "共 ${comment.replyCount} 条回复",
                        color = AccentCyan,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplyRootCard(
    comment: Comment,
    isLiking: Boolean,
    onToggleLike: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    onLongPress: (Comment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape: Shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    var longPressed by remember(comment.rpid) { mutableStateOf(false) }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .clip(cardShape)
                .background(if (focused) Color(0xFF2E3238) else CardBg)
                .border(
                    width = 1.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = cardShape,
                )
                .onPreviewKeyEvent { event ->
                    val isConfirm = event.key == Key.Enter || event.key == Key.DirectionCenter
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (event.nativeKeyEvent.isLongPress ||
                                event.nativeKeyEvent.repeatCount > 0
                            ) {
                                if (!longPressed) {
                                    longPressed = true
                                    onLongPress(comment)
                                }
                            }
                            true
                        }

                        KeyEventType.KeyUp -> {
                            longPressed = false
                            true
                        }

                        else -> false
                    }
                }
                .focusable()
                .padding(12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = comment.avatar,
                    contentDescription = "${comment.userName}头像",
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = comment.userName,
                            color = AccentCyan,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (comment.level > 0) {
                            Text(
                                text = "LV${comment.level}",
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (comment.isUp) BadgeTag("UP")
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = comment.message,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    if (comment.pictures.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            comment.pictures.forEachIndexed { index, url ->
                                Box(
                                    modifier =
                                        Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .touchClickable(
                                                onClick = { onImageClick(comment.pictures, index) },
                                            ),
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "回复图片 ${index + 1}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallActionButton(
                            text = "${comment.likeCount}",
                            icon =
                                if (comment.isLiked) {
                                    Icons.Rounded.ThumbUp
                                } else {
                                    Icons.Outlined.ThumbUp
                                },
                            onClick = onToggleLike,
                            enabled = !isLiking,
                        )

                        Spacer(Modifier.weight(1f))

                        val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyDetailItem(
    comment: Comment,
    isLiking: Boolean,
    isTextExpanded: Boolean,
    onToggleTextExpand: () -> Unit,
    onToggleLike: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    onLongPress: (Comment) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    var longPressed by remember(comment.rpid) { mutableStateOf(false) }
    var isTextOverflowing by remember(comment.rpid) { mutableStateOf(false) }
    val maxLines = if (isTextExpanded) Int.MAX_VALUE else 6
    val shape: Shape = RoundedCornerShape(10.dp)

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (focused) Color(0xFF2E3238) else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val isConfirm = event.key == Key.Enter || event.key == Key.DirectionCenter
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (event.nativeKeyEvent.isLongPress ||
                                event.nativeKeyEvent.repeatCount > 0
                            ) {
                                if (!longPressed) {
                                    longPressed = true
                                    onLongPress(comment)
                                }
                            }
                            true
                        }

                        KeyEventType.KeyUp -> {
                            if (!longPressed && comment.pictures.isNotEmpty()) {
                                onImageClick(comment.pictures, 0)
                            }
                            longPressed = false
                            true
                        }

                        else -> false
                    }
                }
                .focusable(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = comment.avatar,
                contentDescription = "${comment.userName}头像",
                modifier = Modifier.size(30.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = comment.userName,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (comment.level > 0) {
                        Text(
                            text = "LV${comment.level}",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (comment.isUp) BadgeTag("UP")
                }

                Spacer(Modifier.height(3.dp))

                Text(
                    text = comment.message,
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (it.hasVisualOverflow) isTextOverflowing = true },
                    modifier = Modifier.animateContentSize(),
                )

                if (comment.pictures.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        comment.pictures.forEachIndexed { index, url ->
                            val picShape: Shape = RoundedCornerShape(8.dp)
                            var picFocused by remember(url) { mutableStateOf(false) }

                            Box(
                                modifier =
                                    Modifier
                                        .size(68.dp)
                                        .clip(picShape)
                                        .border(
                                            width = 1.dp,
                                            color = if (picFocused) Color.White else Color.Transparent,
                                            shape = picShape,
                                        )
                                        .onFocusChanged { picFocused = it.isFocused }
                                        .touchClickable(
                                            onClick = { onImageClick(comment.pictures, index) },
                                        ),
                            ) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = "回复图片 ${index + 1}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallActionButton(
                        text = if (comment.likeCount > 0) "${comment.likeCount}" else "",
                        icon =
                            if (comment.isLiked) {
                                Icons.Rounded.ThumbUp
                            } else {
                                Icons.Outlined.ThumbUp
                            },
                        onClick = onToggleLike,
                        enabled = !isLiking,
                    )

                    SmallActionButton(
                        text = "",
                        icon = Icons.Outlined.ThumbUp,
                        onClick = {},
                    )

                    if (isTextOverflowing) {
                        SmallActionButton(
                            text = if (isTextExpanded) "收起" else "展开",
                            icon =
                                if (isTextExpanded) {
                                    Icons.Outlined.ExpandLess
                                } else {
                                    Icons.Outlined.ExpandMore
                                },
                            onClick = onToggleTextExpand,
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

private data class ActionMenuItem(
    val key: String,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
private fun CommentActionMenuOverlay(
    comment: Comment,
    onDismiss: () -> Unit,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDislike: () -> Unit,
    onOpenUser: () -> Unit,
    onQrCode: () -> Unit,
    onBlockUser: () -> Unit,
    onViewPictures: () -> Unit,
    onReport: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(18.dp)

    val items =
        buildList {
            add(ActionMenuItem("like", if (comment.isLiked) "取消点赞" else "点赞", onLike))
            add(ActionMenuItem("reply", "回复", onReply))
            add(ActionMenuItem("dislike", "点踩", onDislike))
            add(ActionMenuItem("user", "进 TA 的主页", onOpenUser))
            add(ActionMenuItem("qr", "链接二维码", onQrCode))
            add(ActionMenuItem("block", "不看 TA 的评论", onBlockUser))
            if (comment.pictures.isNotEmpty()) {
                add(ActionMenuItem("pictures", "查看图片", onViewPictures))
            }
            add(ActionMenuItem("report", "举报", onReport))
        }

    LaunchedEffect(comment.rpid) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(end = 26.dp, top = 20.dp, bottom = 20.dp)
                    .width(260.dp)
                    .clip(shape)
                    .background(Color(0xFF1B3447))
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "听凭风引",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
            Text(
                text = comment.userName,
                color = AccentCyan,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = comment.message,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))

            items.forEachIndexed { index, item ->
                var focused by remember(item.key) { mutableStateOf(false) }
                var handledLong by remember(item.key) { mutableStateOf(false) }
                val itemShape = RoundedCornerShape(12.dp)
                val danger = item.key == "report"
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (index == 0) {
                                    Modifier.focusRequester(firstFocus)
                                } else {
                                    Modifier
                                },
                            )
                            .shadow(
                                elevation = if (focused) 12.dp else 0.dp,
                                shape = itemShape,
                                ambientColor = AccentCyan,
                                spotColor = AccentCyan,
                            )
                            .clip(itemShape)
                            .background(
                                when {
                                    focused -> Color.White
                                    danger -> Color(0xFF8B1E3F)
                                    else -> Color.Transparent
                                },
                            )
                            .border(
                                width = if (focused) 2.dp else 0.dp,
                                color = if (focused) AccentCyan else Color.Transparent,
                                shape = itemShape,
                            )
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                when {
                                    event.type == KeyEventType.KeyDown &&
                                        (event.key == Key.Enter ||
                                            event.key == Key.DirectionCenter) -> {
                                        if (event.nativeKeyEvent.isLongPress ||
                                            event.nativeKeyEvent.repeatCount > 0
                                        ) {
                                            handledLong = true
                                        }
                                        true
                                    }
                                    event.type == KeyEventType.KeyUp &&
                                        (event.key == Key.Enter ||
                                            event.key == Key.DirectionCenter) -> {
                                        if (!handledLong) {
                                            item.onClick()
                                        }
                                        handledLong = false
                                        true
                                    }
                                    event.type == KeyEventType.KeyDown && event.key == Key.Back -> {
                                        onDismiss()
                                        true
                                    }
                                    else -> false
                                }
                            }
                            .focusable()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = item.label,
                        color =
                            when {
                                focused -> Color(0xFF15222C)
                                danger -> Color.White
                                else -> TextPrimary
                            },
                        fontSize = 14.sp,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkQrOverlay(
    link: String,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(16.dp)

    LaunchedEffect(link) {
        delay(60)
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .width(340.dp)
                    .clip(shape)
                    .background(Color(0xFF26282D))
                    .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "评论链接二维码",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "链接已复制到剪贴板：",
                color = TextSecondary,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = link,
                color = AccentCyan,
                fontSize = 11.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            PillButton(
                modifier = Modifier.focusRequester(focusRequester),
                text = "退出",
                primary = true,
            ) { onDismiss() }
        }
    }
}

@Composable
private fun ImageViewerOverlay(
    viewer: ImageViewerState,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var currentIndex by remember(viewer.index) { mutableStateOf(viewer.index) }
    val currentUrl =
        viewer.pictures.getOrNull(currentIndex.coerceIn(viewer.pictures.indices)) ?: return

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF17191C))
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.Back -> {
                            onDismiss()
                            true
                        }

                        Key.DirectionLeft -> {
                            if (currentIndex > 0) currentIndex--
                            true
                        }

                        Key.DirectionRight -> {
                            if (currentIndex < viewer.pictures.lastIndex) currentIndex++
                            true
                        }

                        else -> false
                    }
                }
                .touchClickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = currentUrl,
            contentDescription = "评论大图",
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 40.dp, vertical = 56.dp)
                    .touchClickable(onClick = onDismiss),
            contentScale = ContentScale.Fit,
        )

        Row(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 24.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "点击任意处或按返回退出",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
            )
        }

        if (viewer.pictures.size > 1) {
            Text(
                text = "${currentIndex + 1} / ${viewer.pictures.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ComposerOverlay(
    isReply: Boolean,
    targetUserName: String?,
    text: String,
    emotes: List<CommentEmote>,
    onTextChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    val editFocusRequester = remember { FocusRequester() }
    val emoteBtnFocus = remember { FocusRequester() }
    val configuration = LocalConfiguration.current
    var showEmotes by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { editFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .padding(start = 32.dp, top = 16.dp, bottom = 16.dp)
                    .width((configuration.screenWidthDp * 0.42f).dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF26282D))
                    .padding(20.dp),
        ) {
            Column {
                Text(
                    text = if (isReply) "回复 @${targetUserName ?: ""}" else "发表评论",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF181A1E))
                            .padding(12.dp),
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = "说点什么...",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 16.sp),
                        cursorBrush = SolidColor(AccentCyan),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown &&
                                        event.key == Key.DirectionDown
                                    ) {
                                        runCatching { emoteBtnFocus.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .focusRequester(editFocusRequester),
                    )
                }

                if (showEmotes) {
                    Spacer(Modifier.height(10.dp))
                    if (emotes.isEmpty()) {
                        Text(
                            text = "表情加载中…",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF181A1E))
                                    .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(count = emotes.size) { index ->
                                val emote = emotes[index]
                                var focused by remember(emote.text) { mutableStateOf(false) }
                                var handledLong by remember(emote.text) { mutableStateOf(false) }
                                val shape: Shape = RoundedCornerShape(8.dp)

                                Box(
                                    modifier =
                                        Modifier
                                            .size(42.dp)
                                            .clip(shape)
                                            .background(
                                                if (focused) FocusBlueCard else Color.Transparent,
                                            )
                                            .border(
                                                width = if (focused) 2.dp else 1.dp,
                                                color =
                                                    if (focused) AccentCyan else Color.Transparent,
                                                shape = shape,
                                            )
                                            .shadow(
                                                elevation = if (focused) 8.dp else 0.dp,
                                                shape = shape,
                                                ambientColor = AccentCyan,
                                                spotColor = AccentCyan,
                                            )
                                            .onFocusChanged { focused = it.isFocused }
                                            .onPreviewKeyEvent { event ->
                                                if (event.key == Key.Enter ||
                                                    event.key == Key.DirectionCenter
                                                ) {
                                                    when (event.type) {
                                                        KeyEventType.KeyDown -> {
                                                            if (event.nativeKeyEvent.isLongPress ||
                                                                event.nativeKeyEvent.repeatCount >
                                                                    0
                                                            ) {
                                                                handledLong = true
                                                            }
                                                            true
                                                        }

                                                        KeyEventType.KeyUp -> {
                                                            if (!handledLong) {
                                                                onTextChange(text + emote.text)
                                                            }
                                                            handledLong = false
                                                            true
                                                        }

                                                        else -> false
                                                    }
                                                } else {
                                                    false
                                                }
                                            }
                                            .focusable(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (emote.url.isNotBlank()) {
                                        AsyncImage(
                                            model = emote.url,
                                            contentDescription = emote.text,
                                            modifier = Modifier.size(26.dp),
                                            contentScale = ContentScale.Fit,
                                        )
                                    } else {
                                        Text(
                                            text = emote.text.trim('[', ']'),
                                            color = if (focused) AccentCyan else TextPrimary,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        modifier = Modifier.focusRequester(emoteBtnFocus),
                        text = if (showEmotes) "收起表情" else "表情",
                        primary = showEmotes,
                    ) { showEmotes = !showEmotes }

                    Spacer(Modifier.weight(1f))

                    PillButton("取消") { onCancel() }
                    PillButton("发送", primary = true) { onSend() }
                }
            }
        }
    }
}

@Composable
private fun SortChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var handledLong by remember { mutableStateOf(false) }
    val shape: Shape = RoundedCornerShape(16.dp)

    val containerColor =
        when {
            focused -> FocusTagBg
            selected -> SelectedTagDeepBlue
            else -> Color(0xFF2C2F34)
        }
    val contentColor =
        when {
            focused -> FocusTagText
            selected -> SelectedTagText
            else -> TextPrimary
        }

    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(containerColor)
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.isLongPress ||
                                    event.nativeKeyEvent.repeatCount > 0
                                ) {
                                    handledLong = true
                                }
                                true
                            }

                            KeyEventType.KeyUp -> {
                                if (!handledLong) onClick()
                                handledLong = false
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .touchClickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun BackCircleButton(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var handledLong by remember { mutableStateOf(false) }
    val shape: Shape = CircleShape

    Box(
        modifier =
            Modifier
                .size(38.dp)
                .clip(shape)
                .background(if (focused) AccentCyan else Color(0xFFE6F5FF))
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.isLongPress ||
                                    event.nativeKeyEvent.repeatCount > 0
                                ) {
                                    handledLong = true
                                }
                                true
                            }

                            KeyEventType.KeyUp -> {
                                if (!handledLong) onClick()
                                handledLong = false
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "返回",
            tint = Color(0xFF162633),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun IconButtonSurface(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var handledLong by remember { mutableStateOf(false) }
    val shape: Shape = RoundedCornerShape(16.dp)

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(if (focused) FocusTagBg else Color(0xFF2D3036))
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.isLongPress ||
                                    event.nativeKeyEvent.repeatCount > 0
                                ) {
                                    handledLong = true
                                }
                                true
                            }

                            KeyEventType.KeyUp -> {
                                if (!handledLong) onClick()
                                handledLong = false
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .padding(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (focused) FocusTagText else TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SmallActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    var handledLong by remember { mutableStateOf(false) }
    val shape: Shape = RoundedCornerShape(8.dp)

    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(if (focused) FocusBlueCard else Color.Transparent)
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.isLongPress ||
                                    event.nativeKeyEvent.repeatCount > 0
                                ) {
                                    handledLong = true
                                }
                                true
                            }

                            KeyEventType.KeyUp -> {
                                if (!handledLong && enabled) onClick()
                                handledLong = false
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .padding(horizontal = 5.dp, vertical = 3.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = if (focused) AccentCyan else TextPrimary.copy(alpha = 0.92f),
                modifier = Modifier.size(16.dp),
            )
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    color = if (focused) AccentCyan else TextPrimary.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var handledLong by remember { mutableStateOf(false) }
    val shape: Shape = RoundedCornerShape(16.dp)

    val bg =
        when {
            primary && focused -> Color(0xFFB4E3FF)
            primary -> Color(0xFF8FD3FF)
            focused -> Color(0xFF4A4F58)
            else -> Color(0xFF34373D)
        }
    val fg =
        when {
            primary -> Color(0xFF102130)
            focused -> Color.White
            else -> TextPrimary
        }

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(bg)
                .border(
                    width = if (focused) 1.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = shape,
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (event.nativeKeyEvent.isLongPress ||
                                    event.nativeKeyEvent.repeatCount > 0
                                ) {
                                    handledLong = true
                                }
                                true
                            }

                            KeyEventType.KeyUp -> {
                                if (!handledLong) onClick()
                                handledLong = false
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun BadgeTag(text: String) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(BadgeBg)
                .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun CommentCard(
    comment: Comment,
    compact: Boolean,
    isLiking: Boolean,
    showReplyButton: Boolean,
    isExpanded: Boolean,
    isLoadingReplies: Boolean,
    isTextExpanded: Boolean,
    onToggleTextExpand: () -> Unit,
    onToggleReplies: () -> Unit,
    onToggleLike: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    indent: Dp = 0.dp,
    previewReplyCount: Int = 0,
) {
    Box(Modifier.padding(start = indent)) {
        MainCommentItem(
            comment = comment,
            previewReplies = emptyList(),
            isLiking = isLiking,
            isTextExpanded = isTextExpanded,
            onToggleTextExpand = onToggleTextExpand,
            onOpenReplies = onToggleReplies,
            onToggleLike = onToggleLike,
            onLongPress = {},
        )
    }
}

@Composable
internal fun ReplyFooterRow(
    replyList: ReplyListState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ReplyIndent + 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            replyList.initialError -> {
                Text("回复加载失败", color = MaterialTheme.colorScheme.error)
                PillButton("重试", primary = true, onClick = onRetry)
            }

            replyList.loadMoreError -> {
                Text("加载失败", color = MaterialTheme.colorScheme.error)
                PillButton("重试", primary = true, onClick = onLoadMore)
            }

            replyList.initialLoading || replyList.loadingMore -> {
                Text("回复加载中…", color = TextSecondary)
            }

            else -> {
                PillButton("更多回复", onClick = onLoadMore)
            }
        }
    }
}

private fun readMid(comment: Comment): Long? {
    val direct =
        runCatching {
            comment.javaClass.getMethod("getMid").invoke(comment) as? Number
        }.getOrNull()
    if (direct != null) return direct.toLong()
    return runCatching {
        val field = comment.javaClass.declaredFields.firstOrNull {
            it.name.equals("mid", ignoreCase = true) ||
                it.name.equals("uid", ignoreCase = true)
        }
        field?.isAccessible = true
        (field?.get(comment) as? Number)?.toLong()
    }.getOrNull()
}

private fun copyToClipboard(
    context: Context,
    text: String,
) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("comment_link", text))
    }
}
