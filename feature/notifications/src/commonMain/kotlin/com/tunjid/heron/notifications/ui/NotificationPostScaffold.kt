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

package com.tunjid.heron.notifications.ui

import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.material3.Badge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.post.PostHeadline
import com.tunjid.heron.timeline.ui.post.PostInteractions
import com.tunjid.heron.timeline.ui.post.PostText
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.ui.AttributionLayout
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.modifiers.rootShapedClickable
import com.tunjid.heron.ui.modifiers.shapedClickable
import com.tunjid.heron.ui.shapes.Circle
import kotlin.time.Instant

@Composable
internal fun NotificationPostScaffold(
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    showEngagementMetrics: Boolean,
    item: NotificationItem.OfPost,
    onProfileClicked: (NotificationItem.OfPost, Profile) -> Unit,
    onPostClicked: (NotificationItem.OfPost) -> Unit,
    onPostMediaClicked: (NotificationItem.OfPost, Embed.Media, Int, Post?) -> Unit,
    onLinkTargetClicked: (NotificationItem, LinkTarget) -> Unit,
    onEmbeddedRecordClicked: (NotificationItem.OfPost, Record, Post?) -> Unit,
    onQuotedProfileClicked: (NotificationItem.OfPost, Post, Profile) -> Unit,
    onPostInteraction: (NotificationItem.OfPost, PostAction.Options) -> Unit,
    modifier: Modifier = Modifier,
) {
    val post = item.post
    Column(
        modifier = modifier
            .rootShapedClickable {
                onPostClicked(item)
            },
    ) {
        PostAttribution(
            paneTransitionScope = paneTransitionScope,
            avatarShape = PolygonShape.Circle,
            onPostClicked = onPostClicked,
            onProfileClicked = onProfileClicked,
            item = item,
            sharedElementPrefix = item.sharedElementPrefix(),
            now = now,
            createdAt = item.indexedAt,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(UiTokens.avatarSize),
            ) {
                if (!item.isRead) Badge(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(vertical = 8.dp)
                        .size(4.dp),
                )
            }
            Column(
                modifier = Modifier.padding(
                    bottom = 8.dp,
                ),
                verticalArrangement = spacedBy(8.dp),
            ) {
                PostText(
                    post = post,
                    sharedElementPrefix = item.sharedElementPrefix(),
                    paneTransitionScope = paneTransitionScope,
                    modifier = Modifier
                        .fillMaxWidth(),
                    onClick = { onPostClicked(item) },
                    onLinkTargetClicked = { _, linkTarget ->
                        onLinkTargetClicked(item, linkTarget)
                    },
                )
                NotificationEmbed(
                    item = item,
                    paneTransitionScope = paneTransitionScope,
                    onLinkTargetClicked = onLinkTargetClicked,
                    onPostMediaClicked = onPostMediaClicked,
                    onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                    onQuotedProfileClicked = onQuotedProfileClicked,
                )

                PostInteractions(
                    post = post,
                    sharedElementPrefix = item.sharedElementPrefix(),
                    presentation = Timeline.Presentation.Text.WithEmbed,
                    showEngagementMetrics = showEngagementMetrics,
                    paneTransitionScope = paneTransitionScope,
                    onInteraction = { action ->
                        onPostInteraction(item, action)
                    },
                )
            }
        }
    }
}

@Composable
private fun PostAttribution(
    paneTransitionScope: PaneTransitionScope,
    avatarShape: PolygonShape,
    onPostClicked: (NotificationItem.OfPost) -> Unit,
    onProfileClicked: (NotificationItem.OfPost, Profile) -> Unit,
    item: NotificationItem.OfPost,
    sharedElementPrefix: String,
    now: Instant,
    createdAt: Instant,
) = with(paneTransitionScope) {
    val post = item.post
    AttributionLayout(
        avatar = {
            PaneStickySharedElement(
                boundsTransform = sharedElementBoundsTransform,
                modifier = Modifier
                    .size(UiTokens.avatarSize)
                    .shapedClickable(avatarShape) { onProfileClicked(item, post.author) },
                sharedContentState = with(paneTransitionScope) {
                    rememberSharedContentState(
                        key = post.avatarSharedElementKey(sharedElementPrefix),
                    )
                },
                content = {
                    AsyncImage(
                        modifier = Modifier
                            .fillParentAxisIfFixedOrWrap(),
                        args = remember(post.author.avatar) {
                            ImageArgs(
                                url = post.author.avatar?.uri,
                                contentScale = ContentScale.Crop,
                                contentDescription = post.author.displayName ?: post.author.handle.id,
                                shape = avatarShape,
                            )
                        },
                    )
                },
            )
        },
        label = {
            PostHeadline(
                now = now,
                createdAt = createdAt,
                editedAt = post.editedAt,
                author = post.author,
                postId = post.cid,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                onPostClicked = {
                    onPostClicked(item)
                },
                onAuthorClicked = {
                    onProfileClicked(item, post.author)
                },
            )
        },
    )
//    if (item is TimelineItem.Reply) {
//                    PostReplyLine(item.parentPost.author, onProfileClicked)
//                }
}
