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

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.externalEmbeddedRecord
import com.tunjid.heron.data.core.models.nativeEmbeddedRecord
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.post.PostEmbed
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.modifiers.ifTrue
import kotlin.time.Clock

@Composable
fun NotificationEmbed(
    item: NotificationItem.OfPost,
    paneTransitionScope: PaneTransitionScope,
    onPostAction: (NotificationItem.OfPost, PostAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val post = item.post
    if (post.nativeEmbeddedRecord == null && post.embed == null) return
    PostEmbed(
        modifier = modifier
            .ifTrue(
                predicate = post.nativeEmbeddedRecord !is Post,
                block = Modifier::notificationMediaSizeAndClip,
            ),
        now = remember { Clock.System.now() },
        embed = post.embed,
        nativeEmbeddedRecord = post.nativeEmbeddedRecord,
        embeddedRecordReference = post.record?.embeddedRecordReference,
        externalEmbeddedRecord = post.externalEmbeddedRecord,
        postUri = post.uri,
        isMainPost = false,
        isBlurred = false,
        canUnblur = true,
        blurLabel = "",
        blurIcon = null,
        sharedElementPrefix = item.sharedElementPrefix(),
        appliedLabels = AppliedLabels.Empty,
        paneTransitionScope = paneTransitionScope,
        postActions = remember(item, onPostAction) {
            PostActions { action ->
                onPostAction(item, action)
            }
        },
        onUnblurClick = { },
        presentation = when (post.nativeEmbeddedRecord) {
            is Post -> Timeline.Presentation.Text.WithEmbed
            else -> Timeline.Presentation.Media.Condensed
        },
    )
}

private fun Modifier.notificationMediaSizeAndClip() =
    width(104.dp)
        .clip(RoundedCornerShape(4.dp))
