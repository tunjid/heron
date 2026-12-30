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

package com.tunjid.heron.timeline.ui.post.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.ExternalEmbed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.MediaList
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.UnknownEmbed
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.models.externalEmbeddedRecord
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.post.PostExternalEmbed
import com.tunjid.heron.timeline.ui.post.PostHeadline
import com.tunjid.heron.timeline.ui.post.PostMedia
import com.tunjid.heron.timeline.ui.post.PostText
import com.tunjid.heron.timeline.ui.post.PostVideo
import com.tunjid.heron.timeline.utilities.SensitiveContentBox
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.timeline.utilities.icon
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.shapes.Circle
import heron.ui.timeline.generated.resources.Res
import heron.ui.timeline.generated.resources.edited_after_quoted
import heron.ui.timeline.generated.resources.sensitive_media
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QuotedPost(
    modifier: Modifier = Modifier,
    now: Instant,
    quotedPost: Post,
    editedSinceQuoted: Boolean,
    sharedElementPrefix: String,
    appliedLabels: AppliedLabels,
    paneTransitionScope: PaneTransitionScope,
    onClick: () -> Unit,
    onEmbeddedRecordClicked: (Record) -> Unit,
    onLinkTargetClicked: (Post, LinkTarget) -> Unit,
    onProfileClicked: (Post, Profile) -> Unit,
    onPostMediaClicked: (Embed.Media, Int, Post) -> Unit,
    onRecordInteraction: (PostAction.RecordInteraction) -> Unit,
) = with(paneTransitionScope) {
    val author = quotedPost.author
    var hasClickedThroughSensitiveMedia by rememberSaveable { mutableStateOf(false) }
    val mediaBlurred = appliedLabels.shouldBlurMedia && !hasClickedThroughSensitiveMedia
    val canUnblurMedia = appliedLabels.shouldBlurMedia
    Box(
        modifier = modifier,
    ) {
        FeatureContainer(
            modifier = Modifier.padding(8.dp),
            onClick = onClick,
        ) {
            Row(
                horizontalArrangement = spacedBy(8.dp),
            ) {
                PaneStickySharedElement(
                    boundsTransform = sharedElementBoundsTransform,
                    clipInOverlayDuringTransition = paneOverlayClip,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.CenterVertically),
                    sharedContentState = rememberSharedContentState(
                        key = quotedPost.avatarSharedElementKey(sharedElementPrefix),
                    ),
                ) {
                    AsyncImage(
                        modifier = Modifier
                            .fillParentAxisIfFixedOrWrap()
                            .clickable {
                                onProfileClicked(quotedPost, author)
                            },
                        args = ImageArgs(
                            url = author.avatar?.uri,
                            contentDescription = author.displayName ?: author.handle.id,
                            contentScale = ContentScale.Crop,
                            shape = PolygonShape.Circle,
                        ),
                    )
                }
                PostHeadline(
                    now = now,
                    createdAt = quotedPost.record?.createdAt ?: remember { Clock.System.now() },
                    editedAt = quotedPost.editedAt,
                    author = author,
                    postId = quotedPost.cid,
                    sharedElementPrefix = sharedElementPrefix,
                    paneTransitionScope = paneTransitionScope,
                    onPostClicked = onClick,
                    onAuthorClicked = {
                        onProfileClicked(quotedPost, author)
                    },
                )
            }
            Spacer(Modifier.height(2.dp))
            PostText(
                post = quotedPost,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                maxLines = 3,
                modifier = Modifier,
                onClick = onClick,
                onLinkTargetClicked = onLinkTargetClicked,
            )

            Spacer(Modifier.height(8.dp))

            val uriHandler = LocalUriHandler.current
            SensitiveContentBox(
                modifier = Modifier,
                isBlurred = mediaBlurred,
                canUnblur = canUnblurMedia,
                label = stringResource(Res.string.sensitive_media),
                icon = appliedLabels.blurredMediaSeverity.icon(),
                onUnblurClicked = {
                    hasClickedThroughSensitiveMedia = true
                },
            ) {
                when (val embed = quotedPost.embed) {
                    is ExternalEmbed -> PostExternalEmbed(
                        feature = embed,
                        externalRecord = quotedPost.externalEmbeddedRecord,
                        postUri = quotedPost.uri,
                        sharedElementPrefix = sharedElementPrefix,
                        isBlurred = mediaBlurred,
                        paneTransitionScope = paneTransitionScope,
                        // Quotes are exclusively in blog view types
                        presentation = Timeline.Presentation.Text.WithEmbed,
                        onUriClicked = { uri ->
                            uriHandler.openUri(uri.uri)
                        },
                        onRecordClicked = onEmbeddedRecordClicked,
                        onRecordInteraction = onRecordInteraction,
                    )

                    is MediaList -> PostMedia(
                        modifier = Modifier
                            .wrapContentWidth()
                            .heightIn(max = 140.dp),
                        feature = embed,
                        postUri = quotedPost.uri,
                        sharedElementPrefix = sharedElementPrefix,
                        isBlurred = mediaBlurred,
                        matchHeightConstraintsFirst = true,
                        paneTransitionScope = paneTransitionScope,
                        onMediaClicked = { index ->
                            onPostMediaClicked(embed, index, quotedPost)
                        },
                        // Quotes are exclusively in blog view types
                        presentation = Timeline.Presentation.Text.WithEmbed,
                    )

                    UnknownEmbed -> UnknownPostPost(onClick = {})
                    is Video -> PostVideo(
                        modifier = Modifier
                            .wrapContentWidth()
                            .heightIn(max = 140.dp),
                        video = embed,
                        postUri = quotedPost.uri,
                        paneTransitionScope = paneTransitionScope,
                        sharedElementPrefix = sharedElementPrefix,
                        isBlurred = mediaBlurred,
                        matchHeightConstraintsFirst = true,
                        // Quote videos only show in text and embeds
                        presentation = Timeline.Presentation.Text.WithEmbed,
                        onClicked = {
                            onPostMediaClicked(embed, 0, quotedPost)
                        },
                    )

                    null -> Unit
                }
            }
            if (editedSinceQuoted) Text(
                modifier = Modifier
                    .padding(top = 8.dp),
                text = stringResource(Res.string.edited_after_quoted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
