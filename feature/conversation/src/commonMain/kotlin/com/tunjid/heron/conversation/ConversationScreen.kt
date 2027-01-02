/*
 *    Copyright 2024 Adetunji Dahunsi
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */

package com.tunjid.heron.conversation

import androidx.compose.animation.animateBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFrom
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunjid.heron.conversation.ui.EmojiPickerBottomSheet
import com.tunjid.heron.conversation.ui.EmojiPickerSheetState.Companion.rememberEmojiPickerState
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Message
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.sheets.postversions.PostVersionsSheetState
import com.tunjid.heron.sheets.rememberPostVersionsSheetState
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.post.PostMetadata
import com.tunjid.heron.timeline.ui.sharedElementPrefix
import com.tunjid.heron.timeline.ui.withEmbeddingPostUriPrefix
import com.tunjid.heron.timeline.utilities.EmbeddedRecord
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.timeline.utilities.summary
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.galleryDestination
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.navigation.recordDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.headerBlur
import com.tunjid.heron.ui.scaffold.scaffold.rememberTopAppBarHeaderState
import com.tunjid.heron.ui.shapes.Circle
import com.tunjid.heron.ui.statusAndToolbarHeight
import com.tunjid.heron.ui.text.MultilineStyledText
import com.tunjid.tiler.compose.PivotedTilingEffect
import com.tunjid.treenav.compose.UpdatedMovableStickySharedElementOf
import kotlin.time.Instant
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
internal fun ConversationScreen(
    paneScaffoldState: PaneScaffoldState,
    state: State,
    actions: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    val emojiPickerSheetState = rememberEmojiPickerState()
    val postVersionsSheetState = paneScaffoldState.rememberPostVersionsSheetState()
    val mergedMessages by remember {
        derivedStateOf(state::mergedMessages)
    }

    LazyColumn(
        state = listState,
        reverseLayout = true,
        contentPadding = UiTokens.bottomNavAndInsetPaddingValues(
            top = UiTokens.statusAndToolbarHeight,
            isCompact = paneScaffoldState.prefersCompactBottomNav,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .headerBlur(
                state = paneScaffoldState.rememberTopAppBarHeaderState(
                    topAppBarHeight = UiTokens.statusAndToolbarHeight,
                ),
            )
            .fillMaxSize(),
    ) {
        items(
            count = mergedMessages.size,
            key = { mergedMessages[it].id },
        ) { index ->
            val content = mergedMessages[index]
            val systemContent = content.systemContent
            if (systemContent != null) {
                SystemMessageRow(
                    modifier = Modifier.animateItem(),
                    systemContent = systemContent,
                )
            } else {
                val newerAuthor = mergedMessages.getOrNull(index - 1)?.sender
                val olderAuthor = mergedMessages.getOrNull(index + 1)?.sender
                val isNewerMessageByAuthor = newerAuthor?.did == content.sender?.did
                val isOlderMessageByAuthor = olderAuthor?.did == content.sender?.did

                Message(
                    modifier = Modifier
                        .animateItem(),
                    item = content,
                    side = when {
                        content.sender?.did == state.signedInProfile?.did -> Side.Sender
                        else -> Side.Receiver
                    },
                    isNewerMessageByAuthor = isNewerMessageByAuthor,
                    isOlderMessageByAuthor = isOlderMessageByAuthor,
                    paneScaffoldState = paneScaffoldState,
                    postVersionsSheetState = postVersionsSheetState,
                    actions = actions,
                    onMessageLongPress = { item ->
                        when (item) {
                            is MessageItem.Pending -> Unit
                            is MessageItem.Sent -> emojiPickerSheetState.showSheet(item.message)
                        }
                    },
                    onLinkTargetClick = { linkTarget ->
                        if (linkTarget is LinkTarget.Navigable) actions(
                            Action.Navigate.To(
                                pathDestination(
                                    path = linkTarget.path,
                                    referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                ),
                            ),
                        )
                    },
                )
            }
        }
    }

    EmojiPickerBottomSheet(
        state = emojiPickerSheetState,
        onEmojiSelect = { message, emoji ->
            actions(
                Action.UpdateMessageReaction(
                    when {
                        message.hasEmojiReaction(emoji) -> Message.UpdateReaction.Remove(
                            value = emoji,
                            messageId = message.id,
                            convoId = message.conversationId,
                        )

                        else -> Message.UpdateReaction.Add(
                            value = emoji,
                            messageId = message.id,
                            convoId = message.conversationId,
                        )
                    },
                ),
            )
        },
    )

    listState.PivotedTilingEffect(
        items = mergedMessages,
        onQueryChanged = { query ->
            actions(
                Action.Tile(
                    tilingAction = TilingState.Action.LoadAround(
                        query = query ?: state.tilingData.currentQuery,
                    ),
                ),
            )
        },
    )

    LaunchedEffect(listState) {
        snapshotFlow { mergedMessages.firstOrNull()?.id }
            .drop(1)
            .collect {
                // User has scrolled to see earlier chats
                if (listState.lastScrolledForward) return@collect
                // Not close enough to the bottom
                if (listState.firstVisibleItemIndex !in 0..4) return@collect
                // Scroll to bottom
                listState.animateScrollToItem(0)
            }
    }

    LaunchedEffect(listState) {
        // Reverse layout: the newest message sits at index 0. Only mark the conversation read
        // when that newest message is actually visible, so a message that arrives while the user
        // is scrolled up in history stays unread until they scroll back down to it.
        snapshotFlow {
            if (listState.firstVisibleItemIndex !in 0..4) return@snapshotFlow null
            (mergedMessages.firstOrNull { it is MessageItem.Sent } as? MessageItem.Sent)
                ?.message
                ?.id
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { messageId ->
                actions(
                    Action.MarkConversationRead(
                        messageId = messageId,
                    ),
                )
            }
    }
}

@Composable
private fun Message(
    item: MessageItem,
    side: Side,
    isNewerMessageByAuthor: Boolean,
    isOlderMessageByAuthor: Boolean,
    paneScaffoldState: PaneScaffoldState,
    postVersionsSheetState: PostVersionsSheetState,
    actions: (Action) -> Unit,
    onMessageLongPress: (MessageItem) -> Unit,
    onLinkTargetClick: (LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    MessageRow(
        modifier = modifier,
        item = item,
        side = side,
        isNewerMessageByAuthor = isNewerMessageByAuthor,
        isOlderMessageByAuthor = isOlderMessageByAuthor,
        reactionModifier = Modifier.animateBounds(
            lookaheadScope = paneScaffoldState,
            boundsTransform = paneScaffoldState.childBoundsTransform,
        ),
        onAvatarClick = {
            item.sender?.let { profile ->
                actions(
                    Action.Navigate.To(
                        profileDestination(
                            referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                            profile = profile,
                            avatarSharedElementKey = item.avatarSharedElementKey(),
                        ),
                    ),
                )
            }
        },
        onMessageLongPress = onMessageLongPress,
        onLinkTargetClick = onLinkTargetClick,
        record = {
            when (item) {
                is MessageItem.Pending -> Unit
                is MessageItem.Sent -> (item.message.embeddedRecord as? Record.Embeddable.Native)?.let { record ->
                    MessageRecord(
                        record = record,
                        item = item,
                        paneScaffoldState = paneScaffoldState,
                        postVersionsSheetState = postVersionsSheetState,
                        actions = actions,
                    )
                }
            }
        },
        avatar = {
            MessageAvatar(
                modifier = Modifier.matchParentSize(),
                item = item,
                paneScaffoldState = paneScaffoldState,
            )
        },
    )
}

/**
 * Stateless message row layout: avatar framing, spacing, the author/text column and
 * an optional embedded [record]. Hoisted out of the stateful [Message] so it can be
 * previewed without a `PaneScaffoldState` — callers supply the [avatar] (a shared
 * element in the app, a static placeholder in previews) and [record] slots.
 */
@Composable
internal fun MessageRow(
    item: MessageItem,
    side: Side,
    isNewerMessageByAuthor: Boolean,
    isOlderMessageByAuthor: Boolean,
    modifier: Modifier = Modifier,
    reactionModifier: Modifier = Modifier,
    onAvatarClick: () -> Unit = {},
    onMessageLongPress: (MessageItem) -> Unit = {},
    onLinkTargetClick: (LinkTarget) -> Unit = {},
    record: @Composable () -> Unit = {},
    avatar: @Composable BoxScope.() -> Unit,
) {
    val borderColor = when (side) {
        Side.Sender -> MaterialTheme.colorScheme.primary
        Side.Receiver -> MaterialTheme.colorScheme.tertiary
    }
    val showAvatar = !isOlderMessageByAuthor && item is MessageItem.Sent

    Row(
        modifier = modifier
            .padding(
                top = if (isOlderMessageByAuthor) 0.dp else 8.dp,
                start = 16.dp,
                end = 16.dp,
            )
            .fillMaxWidth(),
        horizontalArrangement = side,
    ) {
        if (showAvatar) {
            Box(
                modifier = Modifier.size(24.dp)
                    .border(1.5.dp, borderColor, CircleShape)
                    .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .clip(CircleShape)
                    .align(Alignment.Top)
                    .clickable(onClick = onAvatarClick),
                content = avatar,
            )
        }
        Spacer(
            modifier = Modifier
                .width(if (showAvatar) 16.dp else 34.dp),
        )

        Column(
            horizontalAlignment = side,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AuthorAndTextMessage(
                item = item,
                side = side,
                isOlderMessageByAuthor = isOlderMessageByAuthor,
                modifier = Modifier,
                onMessageLongPress = onMessageLongPress,
                reactionModifier = reactionModifier,
                onLinkTargetClick = onLinkTargetClick,
            )

            record()
        }
    }
}

@Composable
private fun MessageAvatar(
    item: MessageItem,
    paneScaffoldState: PaneScaffoldState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
    ) {
        paneScaffoldState.UpdatedMovableStickySharedElementOf(
            boundsTransform = paneScaffoldState.sharedElementBoundsTransform,
            sharedContentState = paneScaffoldState.rememberSharedContentState(
                key = item.avatarSharedElementKey(),
            ),
            state = remember(item.sender?.avatar) {
                ImageArgs(
                    url = item.sender?.avatar?.uri,
                    contentScale = ContentScale.Crop,
                    contentDescription = null,
                    shape = PolygonShape.Circle,
                )
            },
            modifier = Modifier.matchParentSize(),
            sharedElement = { args, innerModifier ->
                AsyncImage(args, innerModifier)
            },
        )
    }
}

@Composable
internal fun AuthorAndTextMessage(
    item: MessageItem,
    side: Side,
    isOlderMessageByAuthor: Boolean,
    onMessageLongPress: (MessageItem) -> Unit,
    onLinkTargetClick: (LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
    reactionModifier: Modifier = Modifier,
) {
    if (item.text.isNotBlank()) Column(
        modifier = modifier,
        horizontalAlignment = side,
    ) {
        if (!isOlderMessageByAuthor && item is MessageItem.Sent) {
            AuthorNameTimestamp(item)
        }
        ChatItemBubble(
            modifier = Modifier
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            onMessageLongPress(item)
                        },
                    )
                },
            message = item,
            side = side,
            reactionModifier = reactionModifier,
            onLinkTargetClick = onLinkTargetClick,
        )
    }
}

@Composable
private fun AuthorNameTimestamp(
    item: MessageItem,
) {
    // Combine author and timestamp for a11y.
    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = item.sender?.displayName ?: "",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .alignBy(LastBaseline)
                .paddingFrom(LastBaseline, after = 8.dp), // Space to 1st bubble
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.sentAt.toTimestamp(),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alignBy(LastBaseline),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChatItemBubble(
    message: MessageItem,
    side: Side,
    onLinkTargetClick: (LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
    reactionModifier: Modifier = Modifier,
) {
    val backgroundBubbleColor = when (side) {
        Side.Sender -> MaterialTheme.colorScheme.primary
        Side.Receiver -> MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        modifier = modifier,
        horizontalAlignment = side,
    ) {
        Surface(
            color = backgroundBubbleColor,
            shape = side.bubbleShape,
        ) {
            MultilineStyledText(
                text = message.text,
                links = message.links,
                linkStyles = side.rememberTextLinkStyle(),
                onLinkTargetClick = onLinkTargetClick,
                modifier = Modifier.padding(
                    vertical = 8.dp,
                    horizontal = 16.dp,
                ),
            )
        }

        if (message.reactions.isNotEmpty()) Row(
            modifier = Modifier
                .offset(
                    x = when (side) {
                        Side.Receiver -> 16.dp
                        Side.Sender -> (-16).dp
                    },
                    y = (-8).dp,
                )
                .background(
                    color = MaterialTheme.colorScheme.outline,
                    shape = ReactionsChipShape,
                )
                .padding(
                    horizontal = 4.dp,
                    vertical = 2.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            message.reactions.forEach { reaction ->
                key(reaction.value) {
                    Text(
                        modifier = reactionModifier,
                        text = reaction.value,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun MessageRecord(
    record: Record.Embeddable.Native,
    item: MessageItem,
    paneScaffoldState: PaneScaffoldState,
    postVersionsSheetState: PostVersionsSheetState,
    actions: (Action) -> Unit,
) {
    EmbeddedRecord(
        modifier = Modifier
            .padding(
                bottom = 8.dp,
            )
            .widthIn(max = 200.dp),
        record = record,
        appliedLabels = AppliedLabels.Empty,
        sharedElementPrefix = item.id,
        paneTransitionScope = paneScaffoldState,
        postActions = remember(item.id, actions, postVersionsSheetState) {
            PostActions { action ->
                when (action) {
                    is PostAction.OfLinkTarget -> {
                        val linkTarget = action.linkTarget
                        if (linkTarget is LinkTarget.Navigable) actions(
                            Action.Navigate.To(
                                pathDestination(
                                    path = linkTarget.path,
                                    referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                ),
                            ),
                        )
                    }

                    is PostAction.OfPost -> actions(
                        Action.Navigate.To(
                            recordDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                sharedElementPrefix = item.id,
                                record = action.post,
                                otherModels = listOfNotNull(action.warnedAppliedLabels),
                            ),
                        ),
                    )

                    is PostAction.OfProfile -> actions(
                        Action.Navigate.To(
                            profileDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                profile = action.profile,
                                avatarSharedElementKey = action.post.avatarSharedElementKey(
                                    prefix = item.id.withEmbeddingPostUriPrefix(
                                        embeddingPostUri = action.quotingPostUri,
                                    ),
                                    quotingPostUri = action.quotingPostUri,
                                ),
                            ),
                        ),
                    )

                    is PostAction.OfRecord -> actions(
                        Action.Navigate.To(
                            recordDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                sharedElementPrefix = action.sharedElementPrefix(
                                    prefix = item.id,
                                ),
                                record = action.record,
                            ),
                        ),
                    )

                    is PostAction.OfMedia -> actions(
                        Action.Navigate.To(
                            galleryDestination(
                                postUri = action.postUri,
                                media = action.media,
                                startIndex = action.index,
                                sharedElementPrefix = item.id.withEmbeddingPostUriPrefix(
                                    embeddingPostUri = action.quotingPostUri,
                                ),
                            ),
                        ),
                    )
                    is PostAction.OfInteraction -> actions(
                        Action.SendPostInteraction(action.interaction),
                    )
                    is PostAction.RecordInteraction -> actions(
                        Action.RecordInteraction(action),
                    )
                    is PostAction.OfMetadata -> when (val metadata = action.metadata) {
                        is PostMetadata.EditHistory -> postVersionsSheetState.show(metadata.postUri)
                        else -> Unit
                    }
                    is PostAction.Options -> Unit
                }
            }
        },
    )
}

private fun MessageItem.avatarSharedElementKey(): String {
    return "$id-${conversationId.id}-${sender?.did?.id}"
}

@Composable
private fun SystemMessageRow(
    systemContent: Message.SystemContent,
    modifier: Modifier = Modifier,
) {
    val summary = systemContent.summary()
    if (summary.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = summary,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun Instant.toTimestamp(): String {
    // Convert Instant to LocalDateTime in the system's default time zone
    val localDateTime = this.toLocalDateTime(TimeZone.currentSystemDefault())

    val minute = if (localDateTime.minute < 10) "0${localDateTime.minute}" else localDateTime.minute
    val amOrPm = if (localDateTime.hour > 12) "PM" else "AM"
    return "${localDateTime.hour}.$minute $amOrPm"
}

internal sealed interface Side :
    Arrangement.Horizontal,
    Alignment.Horizontal {
    val bubbleShape: Shape

    data object Sender : Side {

        override val bubbleShape: Shape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 4.dp,
            bottomEnd = 20.dp,
            bottomStart = 20.dp,
        )

        override fun Density.arrange(
            totalSize: Int,
            sizes: IntArray,
            layoutDirection: LayoutDirection,
            outPositions: IntArray,
        ) {
            with(Arrangement.Start) {
                arrange(
                    totalSize = totalSize,
                    sizes = sizes,
                    layoutDirection = when (layoutDirection) {
                        LayoutDirection.Ltr -> LayoutDirection.Rtl
                        LayoutDirection.Rtl -> LayoutDirection.Ltr
                    },
                    outPositions = outPositions,
                )
            }
        }

        override fun align(
            size: Int,
            space: Int,
            layoutDirection: LayoutDirection,
        ): Int = Alignment.Start.align(
            size = size,
            space = space,
            layoutDirection = when (layoutDirection) {
                LayoutDirection.Ltr -> LayoutDirection.Rtl
                LayoutDirection.Rtl -> LayoutDirection.Ltr
            },
        )
    }

    data object Receiver :
        Side,
        Arrangement.Horizontal by Arrangement.Start,
        Alignment.Horizontal by Alignment.Start {
        override val bubbleShape: Shape = RoundedCornerShape(
            topStart = 4.dp,
            topEnd = 20.dp,
            bottomEnd = 20.dp,
            bottomStart = 20.dp,
        )
    }
}

@Composable
private fun Side.rememberTextLinkStyle() = when (this) {
    Side.Receiver -> null
    Side.Sender -> {
        val color = MaterialTheme.colorScheme.onPrimary
        remember(color) {
            TextLinkStyles(
                style = SpanStyle(
                    color = color,
                    textDecoration = TextDecoration.Underline,
                ),
            )
        }
    }
}

private val ReactionsChipShape = RoundedCornerShape(16.dp)
