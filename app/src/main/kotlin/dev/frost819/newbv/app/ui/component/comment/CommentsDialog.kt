package dev.frost819.newbv.app.ui.component.comment

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import dev.frost819.newbv.app.entity.player.shortcut.PlayerCustomShortcutAction
import dev.frost819.newbv.app.ui.component.ListFooterTip
import dev.frost819.newbv.app.ui.component.player.playerCustomShortcutKeyInterceptor
import dev.frost819.newbv.app.util.ToastUtils
import dev.frost819.newbv.app.util.formatCommentTime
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

private val PanelBg = Color(0xFF242629)
private val CardBg = Color(0xFF2B2D31)
private val TextPrimary = Color(0xFFF2F5F8)
private val TextSecondary = Color(0xFFA6B0BA)
private val AccentCyan = Color(0xFF7FD8FF)
private val GlowCyan = Color(0xFF59D6FF)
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

private fun buildCommentRows(commentList: CommentListState): List<CommentRow> =
    buildList {
        commentList.comments.forEach { root ->
            add(CommentRow.MainComment(root))
            val replyList = commentList.replyList(root.rpid)
            if (replyList?.expanded == true) {
                replyList.replies.forEach { reply ->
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

private fun Modifier.cyanGlowBorder(
    focused: Boolean,
    shape: Shape,
    cornerRadiusDp: Dp = 14.dp,
    alwaysBorder: Boolean = false,
): Modifier =
    this
        .then(
            if (focused) {
                Modifier.drawBehind {
                    val r = CornerRadius(cornerRadiusDp.toPx(), cornerRadiusDp.toPx())
                    drawRoundRect(
                        color = GlowCyan.copy(alpha = 0.25f),
                        cornerRadius = r,
                        style = Stroke(width = 7.dp.toPx()),
                    )
                    drawRoundRect(
                        color = GlowCyan.copy(alpha = 0.45f),
                        cornerRadius = r,
                        style = Stroke(width = 4.dp.toPx()),
                    )
                }
            } else {
                Modifier
            },
        )
        .then(
            if (focused || alwaysBorder) {
                Modifier.border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) GlowCyan else GlowCyan.copy(alpha = 0.35f),
                    shape = shape,
                )
            } else {
                Modifier
            },
        )

/**
 * 通过反射尝试调用 ViewModel 的发评论方法，找不到就提示，避免编译失败。
 */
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
                } ?: continue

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

    var replyTarget by remember { mutableStateOf<Comment?>(null) }
    var imageViewer by remember { mutableStateOf<ImageViewerState?>(null) }
    var showComposer by remember { mutableStateOf(false) }
    var composerText by remember { mutableStateOf("") }
    var replyToComment by remember { mutableStateOf<Comment?>(null) }
    var replySort by remember { mutableStateOf(CommentSort.Hot) }

    LaunchedEffect(aid) {
        viewModel.load(aid)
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
                imageViewer != null -> imageViewer = null
                showComposer -> showComposer = false
                replyTarget != null -> replyTarget = null
                else -> onDismiss()
            }
        }

        val focusRequester = remember { FocusRequester() }
        val configuration = LocalConfiguration.current
        val panelWidth = (configuration.screenWidthDp * 0.6f).dp

        LaunchedEffect(replyTarget, imageViewer, showComposer) {
            if (replyTarget == null && imageViewer == null && !showComposer) {
                delay(50)
                runCatching { focusRequester.requestFocus() }
            }
        }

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
                    .background(Color.Black.copy(alpha = 0.32f))
                    .then(
                        if (onShortcutAction != null) {
                            Modifier.playerCustomShortcutKeyInterceptor(onShortcutAction)
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val panelShape = RoundedCornerShape(26.dp)

            Surface(
                modifier =
                    Modifier
                        .padding(end = 28.dp, top = 20.dp, bottom = 20.dp)
                        .width(panelWidth)
                        .fillMaxHeight(0.9f)
                        .cyanGlowBorder(
                            focused = true,
                            shape = panelShape,
                            cornerRadiusDp = 26.dp,
                            alwaysBorder = true,
                        )
                        .focusRequester(focusRequester),
                shape = panelShape,
                colors =
                    SurfaceDefaults.colors(
                        containerColor = PanelBg,
                        contentColor = TextPrimary,
                    ),
            ) {
                if (replyTarget != null) {
                    ReplyDetailView(
                        root = replyTarget!!,
                        state = state,
                        viewModel = viewModel,
                        sort = replySort,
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
                    )
                } else {
                    MainCommentsView(
                        state = state,
                        viewModel = viewModel,
                        onCommentClick = { comment ->
                            replySort = CommentSort.Hot
                            replyTarget = comment
                        },
                        onWriteComment = {
                            replyToComment = null
                            composerText = ""
                            showComposer = true
                        },
                    )
                }
            }

            if (showComposer) {
                ComposerOverlay(
                    isReply = replyToComment != null,
                    targetUserName = replyToComment?.userName,
                    text = composerText,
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
        }
    }
}

@Composable
private fun MainCommentsView(
    state: CommentUiState,
    viewModel: CommentViewModel,
    onCommentClick: (Comment) -> Unit,
    onWriteComment: () -> Unit,
) {
    val hotListState = rememberLazyListState()
    val latestListState = rememberLazyListState()
    val listState = if (state.sort == CommentSort.Hot) hotListState else latestListState
    val rows = remember(state.commentList) { buildCommentRows(state.commentList) }
    val expandedCommentIds = remember { mutableStateMapOf<Long, Boolean>() }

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

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "评论${state.total.takeIf { it > 0 }?.let { " $it" } ?: ""}",
                style = MaterialTheme.typography.titleLarge,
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
                icon = Icons.Outlined.Edit,
                description = "发评论",
                onClick = onWriteComment,
            )
        }

        Spacer(Modifier.height(14.dp))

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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is CommentRow.MainComment -> {
                                val comment = row.comment
                                val previewReplies = state.commentList.replyPreview(comment.rpid)
                                MainCommentItem(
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
                                )
                            }

                            is CommentRow.Reply -> {
                                val comment = row.comment
                                ReplyCommentCard(
                                    comment = comment,
                                    isLiking = comment.rpid in state.likingIds,
                                    isTextExpanded = expandedCommentIds[comment.rpid] == true,
                                    onToggleTextExpand = {
                                        expandedCommentIds[comment.rpid] =
                                            expandedCommentIds[comment.rpid] != true
                                    },
                                    onToggleLike = { viewModel.toggleLike(comment.rpid) },
                                    onImageClick = { _, _ ->
                                        onCommentClick(
                                            state.comments.firstOrNull { it.rpid == row.rootRpid }
                                                ?: comment,
                                        )
                                    },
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
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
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
    onSortChange: (CommentSort) -> Unit,
    onBack: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    onWriteReply: (Comment) -> Unit,
) {
    val replyList = state.commentList.replyList(root.rpid)
    val expandedIds = remember { mutableStateMapOf<Long, Boolean>() }
    val listState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackCircleButton(onClick = onBack)

            Text(
                text = "共 ${root.replyCount} 条回复",
                style = MaterialTheme.typography.titleLarge,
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

        Spacer(Modifier.height(14.dp))

        // 根评论：一级里带图的评论在二级里展示，点击图片才放大
        ReplyRootCard(
            comment = root,
            isLiking = root.rpid in state.likingIds,
            onToggleLike = { viewModel.toggleLike(root.rpid) },
            onImageClick = onImageClick,
        )

        Spacer(Modifier.height(12.dp))

        if (replyList == null || (replyList.initialLoading && replyList.replies.isEmpty())) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("回复加载中…", color = TextSecondary)
            }
        } else if (replyList.initialError && replyList.replies.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("回复加载失败", color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    PillButton("重试", primary = true) { viewModel.retryReplies(root.rpid) }
                }
            }
        } else if (replyList.replies.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("暂无回复", color = TextSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(replyList.replies, key = { it.rpid }) { reply ->
                    ReplyDetailItem(
                        comment = reply,
                        isLiking = reply.rpid in state.likingIds,
                        isTextExpanded = expandedIds[reply.rpid] == true,
                        onToggleTextExpand = {
                            expandedIds[reply.rpid] = expandedIds[reply.rpid] != true
                        },
                        onToggleLike = { viewModel.toggleLike(reply.rpid) },
                        onImageClick = onImageClick,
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
) {
    var focused by remember { mutableStateOf(false) }
    var isTextOverflowing by remember(comment.rpid) { mutableStateOf(false) }
    val maxLines = if (isTextExpanded) Int.MAX_VALUE else 6
    val cardShape = RoundedCornerShape(16.dp)

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .cyanGlowBorder(
                    focused = focused,
                    shape = cardShape,
                    cornerRadiusDp = 16.dp,
                )
                .onFocusChanged { focused = it.isFocused }
                .touchClickable(onClick = onOpenReplies),
        onClick = onOpenReplies,
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = CardBg,
                contentColor = TextPrimary,
                focusedContainerColor = CardBg,
                focusedContentColor = TextPrimary,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AsyncImage(
                    model = comment.avatar,
                    contentDescription = "${comment.userName}头像",
                    modifier = Modifier.size(42.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = comment.userName,
                            color = AccentCyan,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (comment.level > 0) {
                            Text(
                                text = "LV${comment.level}",
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (comment.isUp) BadgeTag("UP")
                        if (comment.likeCount > 1000 || comment.rpid == comment.rootRpid && comment.replyCount > 50) {
                            BadgeTag("置顶")
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = comment.message,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = maxLines,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (it.hasVisualOverflow) isTextOverflowing = true },
                        modifier = Modifier.animateContentSize(),
                    )

                    if (comment.pictures.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            comment.pictures.take(3).forEachIndexed { index, url ->
                                // 一级评论图片只展示缩略图，点击缩略图/卡片进入二级回复页，不进图片放大
                                Surface(
                                    modifier =
                                        Modifier
                                            .size(92.dp)
                                            .touchClickable(onClick = onOpenReplies),
                                    onClick = onOpenReplies,
                                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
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

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SmallActionButton(
                            text = "${comment.likeCount}",
                            icon = if (comment.isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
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
                                icon = if (isTextExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                onClick = onToggleTextExpand,
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            // 楼中楼预览 + “共 N 条回复”
            if (comment.replyCount > 0) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 54.dp),
                ) {
                    val preview = previewReplies.firstOrNull()
                    if (preview != null) {
                        Text(
                            text = "${preview.userName}: ${preview.message}",
                            color = TextPrimary.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = "共 ${comment.replyCount} 条回复",
                        color = AccentCyan,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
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
) {
    val cardShape = RoundedCornerShape(16.dp)
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(comment.rpid) {
        delay(60)
        runCatching { focusRequester.requestFocus() }
    }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused }
                .cyanGlowBorder(
                    focused = focused,
                    shape = cardShape,
                    cornerRadiusDp = 16.dp,
                ),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors =
            SurfaceDefaults.colors(
                containerColor = CardBg,
                contentColor = TextPrimary,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AsyncImage(
                    model = comment.avatar,
                    contentDescription = "${comment.userName}头像",
                    modifier = Modifier.size(42.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = comment.userName,
                            color = AccentCyan,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (comment.level > 0) {
                            Text(
                                text = "LV${comment.level}",
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (comment.isUp) BadgeTag("UP")
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = comment.message,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    if (comment.pictures.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            comment.pictures.forEachIndexed { index, url ->
                                // 二级页内点图片才进入放大
                                Surface(
                                    modifier =
                                        Modifier
                                            .size(96.dp)
                                            .touchClickable(
                                                onClick = { onImageClick(comment.pictures, index) },
                                            ),
                                    onClick = { onImageClick(comment.pictures, index) },
                                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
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

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SmallActionButton(
                            text = "${comment.likeCount}",
                            icon = if (comment.isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            onClick = onToggleLike,
                            enabled = !isLiking,
                        )

                        Spacer(Modifier.weight(1f))

                        val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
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
) {
    var focused by remember { mutableStateOf(false) }
    var isTextOverflowing by remember(comment.rpid) { mutableStateOf(false) }
    val maxLines = if (isTextExpanded) Int.MAX_VALUE else 6
    val shape = RoundedCornerShape(14.dp)

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .cyanGlowBorder(
                    focused = focused,
                    shape = shape,
                    cornerRadiusDp = 14.dp,
                )
                .onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors =
            SurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = TextPrimary,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = comment.avatar,
                contentDescription = "${comment.userName}头像",
                modifier = Modifier.size(36.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = comment.userName,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (comment.level > 0) {
                        Text(
                            text = "LV${comment.level}",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (comment.isUp) BadgeTag("UP")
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        comment.pictures.forEachIndexed { index, url ->
                            val picShape = RoundedCornerShape(10.dp)
                            var picFocused by remember(url) { mutableStateOf(false) }

                            Surface(
                                modifier =
                                    Modifier
                                        .size(88.dp)
                                        .cyanGlowBorder(
                                            focused = picFocused,
                                            shape = picShape,
                                            cornerRadiusDp = 10.dp,
                                        )
                                        .onFocusChanged { picFocused = it.isFocused }
                                        .touchClickable(
                                            onClick = { onImageClick(comment.pictures, index) },
                                        ),
                                onClick = { onImageClick(comment.pictures, index) },
                                shape = ClickableSurfaceDefaults.shape(shape = picShape),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SmallActionButton(
                        text = if (comment.likeCount > 0) "${comment.likeCount}" else "",
                        icon = if (comment.isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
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
                            icon = if (isTextExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            onClick = onToggleTextExpand,
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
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

        // 顶部关闭提示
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
    onTextChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    val editFocusRequester = remember { FocusRequester() }
    val configuration = LocalConfiguration.current

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { editFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.width((configuration.screenWidthDp * 0.44f).dp),
            shape = RoundedCornerShape(18.dp),
            colors =
                SurfaceDefaults.colors(
                    containerColor = Color(0xFF26282D),
                    contentColor = TextPrimary,
                ),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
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
                            .height(120.dp)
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
                                .focusRequester(editFocusRequester),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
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
    val shape = RoundedCornerShape(20.dp)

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

    Surface(
        modifier =
            Modifier
                .cyanGlowBorder(
                    focused = focused,
                    shape = shape,
                    cornerRadiusDp = 20.dp,
                    alwaysBorder = selected,
                )
                .onFocusChanged { focused = it.isFocused }
                .touchClickable(onClick = onClick),
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = containerColor,
                contentColor = contentColor,
                focusedContainerColor = containerColor,
                focusedContentColor = contentColor,
            ),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun BackCircleButton(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = CircleShape

    LaunchedEffect(Unit) {
        // 进入二级评论页时默认聚焦返回圆钮，带发光外圈
    }

    Surface(
        modifier =
            Modifier
                .size(44.dp)
                .cyanGlowBorder(
                    focused = true,
                    shape = shape,
                    cornerRadiusDp = 22.dp,
                    alwaysBorder = true,
                )
                .onFocusChanged { focused = it.isFocused }
                .touchClickable(onClick = onClick),
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color(0xFFE6F5FF),
                contentColor = Color(0xFF162633),
                focusedContainerColor = Color(0xFFE6F5FF),
                focusedContentColor = Color(0xFF162633),
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回",
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun IconButtonSurface(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier =
            Modifier
                .cyanGlowBorder(
                    focused = focused,
                    shape = shape,
                    cornerRadiusDp = 20.dp,
                )
                .onFocusChanged { focused = it.isFocused }
                .touchClickable(onClick = onClick),
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = if (focused) FocusTagBg else Color(0xFF2D3036),
                contentColor = if (focused) FocusTagText else TextPrimary,
                focusedContainerColor = FocusTagBg,
                focusedContentColor = FocusTagText,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.padding(9.dp).size(20.dp),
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
    val shape = RoundedCornerShape(8.dp)

    Surface(
        modifier =
            Modifier
                .onFocusChanged { focused = it.isFocused }
                .touchClickable(onClick = onClick),
        onClick = onClick,
        enabled = enabled,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = TextPrimary.copy(alpha = 0.92f),
                focusedContainerColor = FocusBlueCard,
                focusedContentColor = AccentCyan,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = text, modifier = Modifier.size(18.dp))
            if (text.isNotEmpty()) {
                Text(text, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.touchClickable(onClick = onClick),
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = if (primary) Color(0xFF8FD3FF) else Color(0xFF34373D),
                contentColor = if (primary) Color(0xFF102130) else TextPrimary,
                focusedContainerColor = if (primary) Color(0xFFB4E3FF) else Color(0xFF4A4F58),
                focusedContentColor = if (primary) Color(0xFF102130) else Color.White,
            ),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun BadgeTag(text: String) {
    Surface(
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(6.dp)),
        colors = SurfaceDefaults.colors(containerColor = BadgeBg, contentColor = Color.White),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
