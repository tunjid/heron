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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.ui.PaneTransitionScope
import kotlin.time.Instant

@Composable
fun MentionRow(
    modifier: Modifier = Modifier,
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    showEngagementMetrics: Boolean,
    item: NotificationItem.OfPost,
    onLinkTargetClicked: (NotificationItem, LinkTarget) -> Unit,
    onProfileClicked: (NotificationItem.OfPost, Profile) -> Unit,
    onPostClicked: (NotificationItem.OfPost) -> Unit,
    onPostMediaClicked: (NotificationItem.OfPost, Embed.Media, Int, Post?) -> Unit,
    onEmbeddedRecordClicked: (NotificationItem.OfPost, Record, Post?) -> Unit,
    onQuotedProfileClicked: (NotificationItem.OfPost, Post, Profile) -> Unit,
    onPostInteraction: (NotificationItem.OfPost, PostAction.Options) -> Unit,
) {
    NotificationPostScaffold(
        modifier = modifier,
        paneTransitionScope = paneTransitionScope,
        now = now,
        showEngagementMetrics = showEngagementMetrics,
        item = item,
        onLinkTargetClicked = onLinkTargetClicked,
        onProfileClicked = onProfileClicked,
        onPostClicked = onPostClicked,
        onPostMediaClicked = onPostMediaClicked,
        onEmbeddedRecordClicked = onEmbeddedRecordClicked,
        onQuotedProfileClicked = onQuotedProfileClicked,
        onPostInteraction = onPostInteraction,
    )
}
