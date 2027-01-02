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

package com.tunjid.heron.timeline.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.AppliedLabels.Companion.withLabels
import com.tunjid.heron.data.core.models.Constants
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.ExternalEmbed
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.FeedList
import com.tunjid.heron.data.core.models.Labeler
import com.tunjid.heron.data.core.models.MediaList
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.UnknownEmbed
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.feed.FeedGenerator
import com.tunjid.heron.timeline.ui.label.Labeler
import com.tunjid.heron.timeline.ui.list.FeedList
import com.tunjid.heron.timeline.ui.list.StarterPack
import com.tunjid.heron.timeline.ui.post.feature.BlockedPostPost
import com.tunjid.heron.timeline.ui.post.feature.FeatureContainer
import com.tunjid.heron.timeline.ui.post.feature.InvisiblePostPost
import com.tunjid.heron.timeline.ui.post.feature.QuotedPost
import com.tunjid.heron.timeline.ui.post.feature.UnknownPostPost
import com.tunjid.heron.timeline.ui.withEmbeddingPostUriPrefix
import com.tunjid.heron.timeline.utilities.SensitiveContentBox
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.HideImage
import heron.ui.timeline.generated.resources.Res
import heron.ui.timeline.generated.resources.no_media
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun PostEmbed(
    now: Instant,
    embed: Embed?,
    nativeEmbeddedRecord: Record.Embeddable.Native?,
    embeddedRecordReference: Record.Reference?,
    externalEmbeddedRecord: Record.Embeddable.External?,
    postUri: PostUri,
    isMainPost: Boolean,
    isBlurred: Boolean,
    canUnblur: Boolean,
    blurLabel: String,
    blurIcon: ImageVector?,
    sharedElementPrefix: String,
    appliedLabels: AppliedLabels,
    paneTransitionScope: PaneTransitionScope,
    postActions: PostActions,
    onUnblurClick: () -> Unit,
    presentation: Timeline.Presentation,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val onMediaClick: (Embed.Media, Int) -> Unit = { media, index ->
        postActions.onPostAction(
            PostAction.OfMedia(
                media = media,
                index = index,
                postUri = postUri,
                isMainPost = isMainPost,
                quotingPostUri = null,
            ),
        )
    }
    val onRecordClick: (Record) -> Unit = { record ->
        postActions.onPostAction(
            PostAction.OfRecord(
                record = record,
                owningPostUri = postUri,
                quotingPostUri = null,
            ),
        )
    }
    SensitiveContentBox(
        modifier = modifier,
        isBlurred = isBlurred,
        canUnblur = canUnblur,
        label = blurLabel,
        icon = blurIcon,
        onUnblurClick = onUnblurClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (embed) {
                is ExternalEmbed -> PostExternalEmbed(
                    feature = embed,
                    externalRecord = externalEmbeddedRecord,
                    postUri = postUri,
                    sharedElementPrefix = sharedElementPrefix,
                    presentation = presentation,
                    isBlurred = isBlurred,
                    paneTransitionScope = paneTransitionScope,
                    onUriClick = { uri ->
                        uriHandler.openUri(uri.uri)
                    },
                    onRecordClick = onRecordClick,
                    onRecordInteraction = postActions::onPostAction,
                )

                is MediaList -> PostMedia(
                    modifier = Modifier
                        .fillMaxWidth(),
                    feature = embed,
                    postUri = postUri,
                    sharedElementPrefix = sharedElementPrefix,
                    paneTransitionScope = paneTransitionScope,
                    presentation = presentation,
                    isBlurred = isBlurred,
                    matchHeightConstraintsFirst = false,
                    onMediaClick = { index ->
                        onMediaClick(embed, index)
                    },
                )
                UnknownEmbed -> UnknownPostPost(onClick = {})
                is Video -> PostVideo(
                    modifier = Modifier
                        .fillMaxWidth(),
                    video = embed,
                    postUri = postUri,
                    paneTransitionScope = paneTransitionScope,
                    sharedElementPrefix = sharedElementPrefix,
                    isBlurred = isBlurred,
                    matchHeightConstraintsFirst = false,
                    presentation = presentation,
                    onClick = {
                        onMediaClick(embed, 0)
                    },
                )

                null -> when (presentation) {
                    // Users may opt to use media only presentations
                    // for content that may not contain media
                    is Timeline.Presentation.Media -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16 / 9f),
                    ) {
                        Icon(
                            modifier = Modifier
                                .align(Alignment.Center),
                            imageVector = HeronIcons.Regular.HideImage,
                            contentDescription = stringResource(Res.string.no_media),
                        )
                    }

                    Timeline.Presentation.Text.WithEmbed -> Unit
                }
            }
            if (presentation == Timeline.Presentation.Text.WithEmbed) {
                val recordSharedElementPrefix = sharedElementPrefix.withEmbeddingPostUriPrefix(
                    embeddingPostUri = postUri,
                )
                when (nativeEmbeddedRecord) {
                    is Post -> when (nativeEmbeddedRecord.cid) {
                        Constants.notFoundPostId -> InvisiblePostPost(onClick = null)
                        Constants.blockedPostId -> BlockedPostPost(onClick = null)
                        Constants.unknownPostId -> UnknownPostPost(onClick = null)
                        else -> QuotedPost(
                            now = now,
                            quotedPost = nativeEmbeddedRecord,
                            editedSinceQuoted = nativeEmbeddedRecord.editedAt != null &&
                                embeddedRecordReference?.id != null &&
                                embeddedRecordReference.id?.id != nativeEmbeddedRecord.cid.id,
                            sharedElementPrefix = recordSharedElementPrefix,
                            appliedLabels = remember(
                                appliedLabels,
                                nativeEmbeddedRecord.labels,
                                nativeEmbeddedRecord.author.labels,
                            ) {
                                appliedLabels.withLabels(
                                    nativeEmbeddedRecord.labels + nativeEmbeddedRecord.author.labels,
                                )
                            },
                            paneTransitionScope = paneTransitionScope,
                            quotingPostUri = postUri,
                            postActions = postActions,
                            onClick = {
                                onRecordClick(nativeEmbeddedRecord)
                            },
                        )
                    }
                    is FeedGenerator -> FeatureContainer(
                        onClick = {
                            onRecordClick(nativeEmbeddedRecord)
                        },
                    ) {
                        FeedGenerator(
                            modifier = EmbeddedRecordPaddingModifier,
                            paneTransitionScope = paneTransitionScope,
                            sharedElementPrefix = recordSharedElementPrefix,
                            feedGenerator = nativeEmbeddedRecord,
                            status = null,
                            onFeedGeneratorStatusUpdate = {},
                        )
                    }
                    is FeedList -> FeatureContainer(
                        onClick = {
                            onRecordClick(nativeEmbeddedRecord)
                        },
                    ) {
                        FeedList(
                            modifier = EmbeddedRecordPaddingModifier,
                            paneTransitionScope = paneTransitionScope,
                            sharedElementPrefix = recordSharedElementPrefix,
                            list = nativeEmbeddedRecord,
                            status = null,
                            onListStatusUpdate = {},
                        )
                    }
                    is StarterPack -> FeatureContainer(
                        onClick = {
                            onRecordClick(nativeEmbeddedRecord)
                        },
                    ) {
                        StarterPack(
                            modifier = EmbeddedRecordPaddingModifier,
                            paneTransitionScope = paneTransitionScope,
                            sharedElementPrefix = recordSharedElementPrefix,
                            starterPack = nativeEmbeddedRecord,
                        )
                    }
                    is Labeler -> Labeler(
                        modifier = EmbeddedRecordPaddingModifier,
                        paneTransitionScope = paneTransitionScope,
                        sharedElementPrefix = recordSharedElementPrefix,
                        labeler = nativeEmbeddedRecord,
                    )
                    null -> Unit
                }
            }
        }
    }
}

private val EmbeddedRecordPaddingModifier =
    Modifier.padding(12.dp)
