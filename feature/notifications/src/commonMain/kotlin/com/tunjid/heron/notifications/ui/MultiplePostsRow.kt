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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.TimeDelta
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.UiTokens.LikeRed
import com.tunjid.heron.ui.UiTokens.RepostGreen
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Favorite
import com.tunjid.heron.ui.icons.regular.Repeat
import com.tunjid.heron.ui.modifiers.rootShapedClickable
import com.tunjid.heron.ui.text.CommonStrings
import heron.ui.core.generated.resources.notifications_liked_your_post
import heron.ui.core.generated.resources.notifications_liked_your_post_description
import heron.ui.core.generated.resources.notifications_liked_your_posts
import heron.ui.core.generated.resources.notifications_liked_your_repost
import heron.ui.core.generated.resources.notifications_liked_your_repost_description
import heron.ui.core.generated.resources.notifications_liked_your_reposts
import heron.ui.core.generated.resources.notifications_reposted_your_post
import heron.ui.core.generated.resources.notifications_reposted_your_post_description
import heron.ui.core.generated.resources.notifications_reposted_your_posts
import heron.ui.core.generated.resources.notifications_reposted_your_repost
import heron.ui.core.generated.resources.notifications_reposted_your_repost_description
import heron.ui.core.generated.resources.notifications_reposted_your_reposts
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun MultiplePostsRow(
    modifier: Modifier = Modifier,
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    item: NotificationItem,
    posts: List<Post>,
    isRepost: Boolean,
    viaRepost: Boolean,
    signedInProfileId: ProfileId?,
    onProfileClicked: (NotificationItem, Profile) -> Unit,
    onViewerStateClicked: (ProfileWithViewerState) -> Unit,
) {
    NotificationAggregateScaffold(
        paneTransitionScope = paneTransitionScope,
        modifier = modifier
            .rootShapedClickable {
                item.actors.firstOrNull()?.let { actor -> onProfileClicked(item, actor.profile) }
            },
        item = item,
        profiles = item.actors,
        signedInProfileId = signedInProfileId,
        onProfileClicked = onProfileClicked,
        onViewerStateClicked = onViewerStateClicked,
        icon = {
            Icon(
                painter = rememberVectorPainter(
                    when {
                        isRepost -> HeronIcons.Regular.Repeat
                        else -> HeronIcons.Regular.Favorite
                    },
                ),
                tint = when {
                    isRepost -> RepostGreen
                    else -> LikeRed
                },
                contentDescription = stringResource(
                    when {
                        isRepost && viaRepost -> CommonStrings.notifications_reposted_your_repost_description
                        isRepost -> CommonStrings.notifications_reposted_your_post_description
                        viaRepost -> CommonStrings.notifications_liked_your_repost_description
                        else -> CommonStrings.notifications_liked_your_post_description
                    },
                ),
            )
        },
        content = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        modifier = Modifier.alignByBaseline(),
                        // Counts every post, unlike notificationText which counts other actors.
                        text = when {
                            item.count <= 1 -> stringResource(
                                when {
                                    isRepost && viaRepost -> CommonStrings.notifications_reposted_your_repost
                                    isRepost -> CommonStrings.notifications_reposted_your_post
                                    viaRepost -> CommonStrings.notifications_liked_your_repost
                                    else -> CommonStrings.notifications_liked_your_post
                                },
                                item.firstActorText(),
                            )
                            else -> stringResource(
                                when {
                                    isRepost && viaRepost -> CommonStrings.notifications_reposted_your_reposts
                                    isRepost -> CommonStrings.notifications_reposted_your_posts
                                    viaRepost -> CommonStrings.notifications_liked_your_reposts
                                    else -> CommonStrings.notifications_liked_your_posts
                                },
                                item.firstActorText(),
                                item.count,
                            )
                        },
                    )

                    TimeDelta(
                        modifier = Modifier.alignByBaseline(),
                        delta = now - item.indexedAt,
                    )
                }
                posts.take(MaxPreviewedPosts).forEach { post ->
                    Text(
                        text = post.record?.text ?: "",
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        style = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.outline),
                    )
                }
            }
        },
    )
}

private const val MaxPreviewedPosts = 3
