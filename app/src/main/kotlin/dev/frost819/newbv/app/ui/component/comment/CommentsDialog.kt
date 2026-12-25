package dev.frost819.newbv.app.ui.component.comment

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import dev.frost819.newbv.core.focus.isDpadDown
import dev.frost819.newbv.core.focus.isDpadLeft
import dev.frost819.newbv.core.focus.isDpadRight
import dev.frost819.newbv.core.focus.isDpadUp
import dev.frost819.newbv.core.focus.touchClickable
import dev.frost819.newbv.core.theme.BVTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** 楼中楼回复相对根评论的左侧缩进。 */
private val REPLY_INDENT = 40.dp

/** 评论弹窗展示模式。 */
enum class CommentDialogMode {
    /** 详情页展示，使用更宽的弹窗。 */
    Detail,

    /** 播放器展示，使用右侧窄弹窗。 */
    Player,
}

/**
 * 评论弹窗 LazyColumn 的扁平化行模型。
 */
private sealed interface CommentRow {
    val key: String

    data class MainComment(
        val comment: Comment,
    ) : CommentRow {
        override val key: String get() = "comment:${comment.rpid}"
    }

    data class Reply(
        val rootRpid: Long,
        val comment: Comment,
    ) : CommentRow {
        override val key: String get() = "reply:$rootRpid:${comment.rpid}"
    }

    data class ReplyFooter(
        val rootRpid: Long,
    ) : CommentRow {
        override val key: String get() = "reply-footer:$rootRpid"
    }

    data object MainFooter : CommentRow {
        override val key: String get() = "comment-footer"
    }
}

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
            } else if (root.replyCount > 0) {
                commentList.replyPreview(root.rpid).forEach { preview ->
                    add(CommentRow.Reply(rootRpid = root.rpid, comment = preview))
                }
            }
        }
        add(CommentRow.MainFooter)
    }

/**
 * 视频评论弹窗（BT 风格半透明侧栏版）。
 *
 * 新增参数带默认值，不破坏现有调用：
 * @param widthFraction 评论区宽度占屏幕宽度的比例，建议 0.32f~0.92f
 * @param backgroundAlpha 评论面板背景不透明度，建议 0.35f~1f
 */
@Composable
fun CommentsDialog(
    aid: Long,
    mode: CommentDialogMode,
    viewModel: CommentViewModel,
    onDismiss: () -> Unit,
    onShortcutAction: ((PlayerCustomShortcutAction) -> Boolean)? = null,
    widthFraction: Float = if (mode == CommentDialogMode.Player) 0.54f else 0.72f,
    backgroundAlpha: Float = 0.86f,
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var imageViewerPictures by remember { mutableStateOf<List<String>?>(null) }
    var imageViewerIndex by remember { mutableIntStateOf(0) }

    val configuration = LocalConfiguration.current
    val safeWidthFraction = widthFraction.coerceIn(0.32f, 0.92f)
    val panelWidth = (configuration.screenWidthDp * safeWidthFraction).dp
    val safeBackgroundAlpha = backgroundAlpha.coerceIn(0.35f, 1f)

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
        BackHandler(onBack = onDismiss)

        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(50)
            runCatching { focusRequester.requestFocus() }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .then(
                        if (onShortcutAction != null) {
                            Modifier.playerCustomShortcutKeyInterceptor(onShortcutAction)
                        } else {
                            Modifier
                        },
                    ),
        ) {
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(panelWidth)
                        .focusRequester(focusRequester),
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                colors =
                    SurfaceDefaults.colors(
                        containerColor =
                            MaterialTheme.colorScheme.surface.copy(
                                alpha = safeBackgroundAlpha,
                            ),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) {
                CommentsContent(
                    state = state,
                    mode = mode,
                    onRefresh = viewModel::refresh,
                    onSortChange = viewModel::changeSort,
                    onLoadMoreComments = viewModel::loadMoreComments,
                    onToggleReplies = viewModel::toggleReplies,
                    onRetryReplies = viewModel::retryReplies,
                    onLoadMoreReplies = viewModel::loadMoreReplies,
                    onToggleLike = viewModel::toggleLike,
                    onImageClick = { pictures, index ->
                        imageViewerPictures = pictures
                        imageViewerIndex = index
                    },
                    backgroundAlpha = safeBackgroundAlpha,
                )
            }

            imageViewerPictures?.let { pictures ->
                CommentImageOverlay(
                    pictures = pictures,
                    currentIndex = imageViewerIndex,
                    onDismiss = { imageViewerPictures = null },
                    onIndexChange = { imageViewerIndex = it },
                )
            }
        }
    }
}

@Composable
private fun CommentsContent(
    state: CommentUiState,
    mode: CommentDialogMode,
    onRefresh: () -> Unit,
    onSortChange: (CommentSort) -> Unit,
    onLoadMoreComments: () -> Unit,
    onToggleReplies: (Long) -> Unit,
    onRetryReplies: (Long) -> Unit,
    onLoadMoreReplies: (Long) -> Unit,
    onToggleLike: (Long) -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    backgroundAlpha: Float = 0.86f,
) {
    val hotListState = rememberLazyListState()
    val latestListState = rememberLazyListState()
    val listState = if (state.sort == CommentSort.Hot) hotListState else latestListState
    val rows = remember(state.commentList) { buildCommentRows(state.commentList) }
    val expandedCommentIds = remember { mutableStateMapOf<Long, Boolean>() }
    val cardAlpha = (backgroundAlpha * 0.92f).coerceIn(0.35f, 0.98f)

    fun toggleCommentText(rpid: Long) {
        expandedCommentIds[rpid] = expandedCommentIds[rpid] != true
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
                    onLoadMoreComments()
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = "评论${state.total.takeIf { it > 0 }?.let { " ($it)" } ?: ""}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            DialogActionButton(
                text = "刷新",
                icon = Icons.Outlined.Refresh,
                onClick = onRefresh,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SortButton(CommentSort.Hot, state.sort, onSortChange)
            SortButton(CommentSort.Latest, state.sort, onSortChange)
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("评论加载中…")
                }
            }

            state.error && state.comments.isEmpty() -> {
                val retryFocusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    runCatching { retryFocusRequester.requestFocus() }
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("评论加载失败")
                        Spacer(Modifier.height(12.dp))
                        DialogActionButton(
                            text = "重试",
                            icon = Icons.Outlined.Refresh,
                            onClick = onRefresh,
                            focusRequester = retryFocusRequester,
                        )
                    }
                }
            }

            state.comments.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无评论")
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is CommentRow.MainComment -> {
                                val comment = row.comment
                                val rpid = comment.rpid
                                val replyList = state.commentList.replyList(rpid)
                                CommentCard(
                                    comment = comment,
                                    compact = mode == CommentDialogMode.Player,
                                    isLiking = rpid in state.likingIds,
                                    showReplyButton = comment.replyCount > 0,
                                    isExpanded = replyList?.expanded == true,
                                    isLoadingReplies = replyList?.initialLoading == true,
                                    previewReplyCount = state.commentList.replyPreview(rpid).size,
                                    isTextExpanded = expandedCommentIds[rpid] == true,
                                    onToggleTextExpand = { toggleCommentText(rpid) },
                                    onToggleReplies = { onToggleReplies(rpid) },
                                    onToggleLike = { onToggleLike(rpid) },
                                    onImageClick = onImageClick,
                                    cardBackgroundAlpha = cardAlpha,
                                )
                            }

                            is CommentRow.Reply -> {
                                val comment = row.comment
                                val rpid = comment.rpid
                                ReplyCommentCard(
                                    comment = comment,
                                    isLiking = rpid in state.likingIds,
                                    isTextExpanded = expandedCommentIds[rpid] == true,
                                    onToggleTextExpand = { toggleCommentText(rpid) },
                                    onToggleLike = { onToggleLike(rpid) },
                                    onImageClick = onImageClick,
                                    cardBackgroundAlpha = cardAlpha,
                                )
                            }

                            is CommentRow.ReplyFooter -> {
                                state.commentList.replyList(row.rootRpid)?.let { replyList ->
                                    ReplyFooterRow(
                                        replyList = replyList,
                                        onRetry = { onRetryReplies(row.rootRpid) },
                                        onLoadMore = { onLoadMoreReplies(row.rootRpid) },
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
                                        DialogActionButton(
                                            text = "重试",
                                            icon = Icons.Outlined.Refresh,
                                            onClick = onLoadMoreComments,
                                        )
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
private fun ReplyCommentCard(
    comment: Comment,
    isLiking: Boolean,
    isTextExpanded: Boolean,
    onToggleTextExpand: () -> Unit,
    onToggleLike: () -> Unit,
    onImageClick: (List<String>, Int) -> Unit,
    cardBackgroundAlpha: Float = 0.92f,
) {
    CommentCard(
        comment = comment,
        compact = true,
        isLiking = isLiking,
        showReplyButton = false,
        isExpanded = false,
        isLoadingReplies = false,
        isTextExpanded = isTextExpanded,
        onToggleTextExpand = onToggleTextExpand,
        onToggleReplies = {},
        onToggleLike = onToggleLike,
        onImageClick = onImageClick,
        indent = REPLY_INDENT,
        cardBackgroundAlpha = cardBackgroundAlpha,
    )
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
    cardBackgroundAlpha: Float = 0.92f,
) {
    var isTextOverflowing by remember(comment.rpid) { mutableStateOf(false) }
    val textMaxLines =
        when {
            isTextExpanded -> Int.MAX_VALUE
            compact -> 4
            else -> 8
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = indent)
                .clip(MaterialTheme.shapes.medium)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(
                        alpha = cardBackgroundAlpha.coerceIn(0.25f, 0.98f),
                    ),
                )
                .padding(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AsyncImage(
                model = comment.avatar,
                contentDescription = "${comment.userName}头像",
                modifier = Modifier.size(if (compact) 32.dp else 40.dp).clip(MaterialTheme.shapes.small),
                contentScale = ContentScale.Crop,
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text =
                            buildString {
                                append(comment.userName)
                                if (comment.level > 0) append("  Lv.${comment.level}")
                                if (comment.isUp) append("  UP主")
                            },
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    val timeText = remember(comment.ctime) { comment.ctime.formatCommentTime() }
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = comment.message,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = textMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (result.hasVisualOverflow) isTextOverflowing = true
                    },
                    modifier = Modifier.padding(top = 4.dp).animateContentSize(),
                )

                if (comment.pictures.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        comment.pictures.forEachIndexed { index, url ->
                            val picFocusRequester = remember { FocusRequester() }
                            Surface(
                                modifier =
                                    Modifier
                                        .size(if (compact) 60.dp else 80.dp)
                                        .focusRequester(picFocusRequester)
                                        .touchClickable(onClick = { onImageClick(comment.pictures, index) }),
                                onClick = { onImageClick(comment.pictures, index) },
                                shape = ClickableSurfaceDefaults.shape(shape = MaterialTheme.shapes.small),
                                border =
                                    ClickableSurfaceDefaults.border(
                                        focusedBorder =
                                            Border(
                                                border =
                                                    androidx.compose.foundation.BorderStroke(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.border,
                                                    ),
                                                shape = MaterialTheme.shapes.small,
                                            ),
                                    ),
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

                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DialogActionButton(
                        text = "赞 ${comment.likeCount}",
                        icon = if (comment.isLiked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                        onClick = onToggleLike,
                        enabled = !isLiking,
                    )

                    if (showReplyButton) {
                        val replyActionText =
                            when {
                                isLoadingReplies -> "加载中"
                                isExpanded -> "收起"
                                previewReplyCount > 0 -> "共 ${comment.replyCount} 条回复"
                                else -> "回复 ${comment.replyCount}"
                            }
                        DialogActionButton(
                            text = replyActionText,
                            icon = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            onClick = onToggleReplies,
                            enabled = !isLoadingReplies,
                        )
                    }

                    if (isTextOverflowing) {
                        DialogActionButton(
                            text = if (isTextExpanded) "收起" else "展开",
                            icon = if (isTextExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            onClick = onToggleTextExpand,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReplyFooterRow(
    replyList: ReplyListState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = REPLY_INDENT + 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            replyList.initialError -> {
                Text(
                    text = "回复加载失败",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                )
                DialogActionButton(text = "重试", icon = Icons.Outlined.Refresh, onClick = onRetry)
            }

            replyList.loadMoreError -> {
                Text(
                    text = "加载失败",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                )
                DialogActionButton(text = "重试", icon = Icons.Outlined.Refresh, onClick = onLoadMore)
            }

            replyList.initialLoading || replyList.loadingMore -> {
                Text(text = "回复加载中…", style = MaterialTheme.typography.labelMedium)
            }

            else -> {
                DialogActionButton(text = "更多回复", icon = Icons.Outlined.ExpandMore, onClick = onLoadMore)
            }
        }
    }
}

@Composable
private fun SortButton(
    sort: CommentSort,
    selected: CommentSort,
    onClick: (CommentSort) -> Unit,
) {
    Surface(
        modifier = Modifier.touchClickable(onClick = { onClick(sort) }),
        onClick = { onClick(sort) },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor =
                    if (sort == selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    },
                contentColor =
                    if (sort == selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            ),
        border =
            ClickableSurfaceDefaults.border(
                focusedBorder =
                    Border(
                        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.border),
                        shape = RoundedCornerShape(18.dp),
                    ),
            ),
    ) {
        Text(sort.displayName, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
private fun DialogActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    Surface(
        modifier =
            Modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .touchClickable(onClick = onClick),
        onClick = onClick,
        enabled = enabled,
        shape = ClickableSurfaceDefaults.shape(shape = MaterialTheme.shapes.small),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = text, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun CommentImageOverlay(
    pictures: List<String>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onIndexChange: (Int) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)

        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                        when {
                            event.isDpadLeft() && currentIndex > 0 -> {
                                onIndexChange(currentIndex - 1)
                                true
                            }

                            event.isDpadRight() && currentIndex < pictures.lastIndex -> {
                                onIndexChange(currentIndex + 1)
                                true
                            }

                            event.isDpadUp() || event.isDpadDown() -> true
                            else -> false
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = pictures[currentIndex],
                contentDescription = "评论图片 ${currentIndex + 1}/${pictures.size}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            if (pictures.size > 1) {
                Text(
                    text = "${currentIndex + 1} / ${pictures.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

// region Previews

private fun fakeComment(
    rpid: Long = 1L,
    userName: String = "用户名",
    message: String = "这是一条评论内容",
    likeCount: Long = 42,
    replyCount: Int = 3,
    isLiked: Boolean = false,
    isUp: Boolean = false,
    level: Int = 5,
): Comment =
    Comment(
        rpid = rpid,
        oid = 1L,
        type = 1,
        mid = 100L,
        rootRpid = 0L,
        parentRpid = 0L,
        userName = userName,
        avatar = "",
        level = level,
        message = message,
        pictures = emptyList(),
        ctime = System.currentTimeMillis() / 1000,
        likeCount = likeCount,
        replyCount = replyCount,
        isLiked = isLiked,
        isUp = isUp,
    )

@Preview(device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun CommentsContentPreview() {
    BVTheme {
        val comments =
            listOf(
                fakeComment(
                    rpid = 1,
                    userName = "测试用户A",
                    message = "这个视频做得太好了，学到了很多！",
                    likeCount = 128,
                    replyCount = 5,
                    level = 6,
                ),
                fakeComment(
                    rpid = 2,
                    userName = "UP主本人",
                    message = "感谢大家的支持！下期视频已经在做了。",
                    likeCount = 56,
                    replyCount = 12,
                    isUp = true,
                    level = 6,
                ),
                fakeComment(
                    rpid = 3,
                    userName = "路人乙",
                    message = "沙发沙发，第一次这么靠前",
                    likeCount = 3,
                    replyCount = 0,
                    level = 2,
                ),
            )
        CommentsContent(
            state =
                CommentUiState(
                    aid = 1L,
                    commentLists =
                        mapOf(
                            CommentSort.Hot to
                                CommentListState(
                                    comments = comments,
                                    page = 1,
                                    total = 328,
                                    hasMore = false,
                                    loaded = true,
                                ),
                        ),
                    sort = CommentSort.Hot,
                ),
            mode = CommentDialogMode.Player,
            onRefresh = {},
            onSortChange = {},
            onLoadMoreComments = {},
            onToggleReplies = {},
            onRetryReplies = {},
            onLoadMoreReplies = {},
            onToggleLike = {},
            onImageClick = { _, _ -> },
            backgroundAlpha = 0.86f,
        )
    }
}

// endregion
