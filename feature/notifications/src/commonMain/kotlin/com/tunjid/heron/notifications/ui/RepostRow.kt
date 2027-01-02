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
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.TimeDelta
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.UiTokens.RepostGreen
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Repeat
import com.tunjid.heron.ui.modifiers.rootShapedClickable
import com.tunjid.heron.ui.text.CommonPlurals
import com.tunjid.heron.ui.text.CommonStrings
import heron.ui.core.generated.resources.notifications_multiple_reposted_your_post
import heron.ui.core.generated.resources.notifications_multiple_reposted_your_repost
import heron.ui.core.generated.resources.notifications_reposted_your_post
import heron.ui.core.generated.resources.notifications_reposted_your_post_description
import heron.ui.core.generated.resources.notifications_reposted_your_repost
import heron.ui.core.generated.resources.notifications_reposted_your_repost_description
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun RepostRow(
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    item: NotificationItem.OfPost,
    viaRepost: Boolean,
    signedInProfileId: ProfileId?,
    onProfileClick: (NotificationItem, Profile) -> Unit,
    onViewerStateClick: (ProfileWithViewerState) -> Unit,
    onPostClick: (NotificationItem.OfPost) -> Unit,
    onPostMediaClick: (NotificationItem.OfPost, Embed.Media, Int, Post?) -> Unit,
    onEmbeddedRecordClick: (NotificationItem.OfPost, Record, Post?) -> Unit,
    onQuotedProfileClick: (NotificationItem.OfPost, Post, Profile) -> Unit,
    onLinkTargetClick: (NotificationItem, LinkTarget) -> Unit,
    onPostInteraction: (NotificationItem.OfPost, PostAction.Options) -> Unit,
    modifier: Modifier = Modifier,
) {
    NotificationAggregateScaffold(
        paneTransitionScope = paneTransitionScope,
        modifier = modifier
            .rootShapedClickable {
                onPostClick(item)
            },
        item = item,
        profiles = item.actors,
        signedInProfileId = signedInProfileId,
        onProfileClick = onProfileClick,
        onViewerStateClick = onViewerStateClick,
        onPostMediaClick = onPostMediaClick,
        onEmbeddedRecordClick = onEmbeddedRecordClick,
        onQuotedProfileClick = onQuotedProfileClick,
        onLinkTargetClick = onLinkTargetClick,
        onPostInteraction = onPostInteraction,
        icon = {
            Icon(
                painter = rememberVectorPainter(HeronIcons.Regular.Repeat),
                tint = RepostGreen,
                contentDescription = stringResource(
                    when {
                        viaRepost -> CommonStrings.notifications_reposted_your_repost_description
                        else -> CommonStrings.notifications_reposted_your_post_description
                    },
                ),
            )
        },
        content = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        modifier = Modifier.alignByBaseline(),
                        text = notificationText(
                            item = item,
                            singularResource = when {
                                viaRepost -> CommonStrings.notifications_reposted_your_repost
                                else -> CommonStrings.notifications_reposted_your_post
                            },
                            pluralResource = when {
                                viaRepost -> CommonPlurals.notifications_multiple_reposted_your_repost
                                else -> CommonPlurals.notifications_multiple_reposted_your_post
                            },
                        ),
                    )

                    TimeDelta(
                        modifier = Modifier.alignByBaseline(),
                        delta = now - item.indexedAt,
                    )
                }
                Text(
                    text = item.post.record?.text ?: "",
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.outline),
                )
            }
        },
    )
}
