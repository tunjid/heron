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

package com.tunjid.heron.timeline.utilities

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.material3.OutlinedCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.FeedList
import com.tunjid.heron.data.core.models.Labeler
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.types.EmbeddableRecordUri
import com.tunjid.heron.data.core.types.EventUri
import com.tunjid.heron.data.core.types.FeedGeneratorUri
import com.tunjid.heron.data.core.types.GenericUri
import com.tunjid.heron.data.core.types.ImageUri
import com.tunjid.heron.data.core.types.LabelerUri
import com.tunjid.heron.data.core.types.ListUri
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.core.types.StandardDocumentUri
import com.tunjid.heron.data.core.types.StandardPublicationUri
import com.tunjid.heron.data.core.types.StarterPackUri
import com.tunjid.heron.data.core.types.profileId
import com.tunjid.heron.data.core.types.recordKey
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.feed.FeedGenerator
import com.tunjid.heron.timeline.ui.label.Labeler
import com.tunjid.heron.timeline.ui.list.FeedList
import com.tunjid.heron.timeline.ui.list.StarterPack
import com.tunjid.heron.timeline.ui.post.feature.QuotedPost
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.shapes.Circle
import com.tunjid.heron.ui.shapes.PebbleVertex
import com.tunjid.heron.ui.shapes.pebble
import com.tunjid.heron.ui.shapes.roundedPolygon
import com.tunjid.heron.ui.shapes.roundedRectangle
import kotlin.time.Clock

@Composable
fun EmbeddedRecord(
    modifier: Modifier = Modifier,
    record: Record.Embeddable.Native,
    appliedLabels: AppliedLabels,
    sharedElementPrefix: String,
    paneTransitionScope: PaneTransitionScope,
    postActions: PostActions,
) {
    val now = remember { Clock.System.now() }
    OutlinedCard(
        modifier = modifier,
    ) {
        when (record) {
            is Labeler -> Labeler(
                modifier = NonPostRecordModifier,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                labeler = record,
            )
            is Post -> QuotedPost(
                paneTransitionScope = paneTransitionScope,
                now = now,
                quotedPost = record,
                editedSinceQuoted = false,
                appliedLabels = appliedLabels,
                sharedElementPrefix = sharedElementPrefix,
                onClick = {
                    postActions.onPostAction(
                        PostAction.OfPost(
                            post = record,
                            isMainPost = false,
                            warnedAppliedLabels = null,
                        ),
                    )
                },
                onEmbeddedRecordClicked = { embeddedRecord ->
                    postActions.onPostAction(
                        PostAction.OfRecord(
                            record = embeddedRecord,
                            owningPostUri = record.uri,
                            quotingPostUri = null,
                        ),
                    )
                },
                onLinkTargetClicked = { post, linkTarget ->
                    postActions.onPostAction(
                        PostAction.OfLinkTarget(
                            post = post,
                            linkTarget = linkTarget,
                        ),
                    )
                },
                onProfileClicked = { post, profile ->
                    postActions.onPostAction(
                        PostAction.OfProfile(
                            profile = profile,
                            post = post,
                            quotingPostUri = null,
                            clickedElement = PostAction.OfProfile.ClickedElement.Name,
                        ),
                    )
                },
                onPostMediaClicked = { mediaEmbed, index, post ->
                    postActions.onPostAction(
                        PostAction.OfMedia(
                            isMainPost = false,
                            media = mediaEmbed,
                            index = index,
                            post = post,
                            quotingPostUri = null,
                        ),
                    )
                },
                onRecordInteraction = postActions::onPostAction,
            )
            is FeedGenerator -> FeedGenerator(
                modifier = NonPostRecordModifier,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                feedGenerator = record,
                status = null,
                onFeedGeneratorStatusUpdated = {},
            )
            is FeedList -> FeedList(
                modifier = NonPostRecordModifier,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                list = record,
                status = null,
                onListStatusUpdated = {},
            )
            is StarterPack -> StarterPack(
                modifier = NonPostRecordModifier,
                sharedElementPrefix = sharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                starterPack = record,
            )
        }
    }
}

fun Record.avatarSharedElementKey(
    prefix: String?,
    quotingPostUri: PostUri? = null,
): String {
    val finalPrefix = quotingPostUri
        ?.let { "$prefix-$it" }
        ?: prefix
    return reference.uri
        .profileId()
        .avatarSharedElementKey("$finalPrefix-${reference.uri.uri}")
}

fun Profile.avatarSharedElementKey(
    prefix: String?,
): String = did.avatarSharedElementKey(
    prefix = prefix,
)

fun ProfileId.avatarSharedElementKey(
    prefix: String?,
): String = "$prefix-$id-avatar"

fun RecordUri.avatarSharedElementKey(
    prefix: String?,
): String = "$prefix-$uri-avatar"

fun EmbeddableRecordUri.shareUri(): GenericUri =
    GenericUri(
        when (this) {
            is FeedGeneratorUri -> "https://bsky.app/profile/${profileId().id}/feed/${recordKey.value}"
            is ListUri -> "https://bsky.app/profile/${profileId().id}/lists/${recordKey.value}"
            is StarterPackUri -> "https://bsky.app/starter-pack/${profileId().id}/${recordKey.value}"
            is LabelerUri -> "https://bsky.app/profile/${profileId().id}"
            is PostUri -> "https://bsky.app/profile/${profileId().id}/post/${recordKey.value}"
            // Standard site records are shared via their canonical AT URI for now.
            is StandardDocumentUri -> uri
            is StandardPublicationUri -> uri
            // atmo.rsvp links open anywhere, and Heron resolves them back to the event.
            is EventUri -> Event.atmoRsvpLink(
                authorId = profileId(),
                recordKey = recordKey,
            ).uri
        },
    )

fun Profile.shareUri(): GenericUri =
    GenericUri("https://bsky.app/profile/${handle.id}")

fun Record.collectionShape() = when (this) {
    is Record.Embeddable -> embeddableRecordUri.collectionShape()
    else -> DocumentCollectionShape
}

fun EmbeddableRecordUri.collectionShape() = when (this) {
    is FeedGeneratorUri -> FeedGeneratorCollectionShape
    is LabelerUri -> LabelerCollectionShape
    is ListUri -> ListCollectionShape
    is PostUri -> PolygonShape.Circle
    is StarterPackUri -> StarterPackCollectionShape
    is StandardDocumentUri -> DocumentCollectionShape
    is StandardPublicationUri -> DocumentCollectionShape
    is EventUri -> DocumentCollectionShape
}

// A stone that swells to one side, like one left in a cove by the tide.
internal val FeedGeneratorCollectionShape by lazy {
    PolygonShape.pebble(
        vertices = listOf(
            PebbleVertex(
                angle = 175f,
                radius = 1.013f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = -98f,
                radius = 1.043f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = -15f,
                radius = 1.027f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 36f,
                radius = 1.022f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 102f,
                radius = 0.99f,
                cornerRadius = 1f,
            ),
        ),
    )
}

// A rounded stone with two soft, chiseled facets.
internal val ListCollectionShape by lazy {
    PolygonShape.pebble(
        vertices = listOf(
            PebbleVertex(
                angle = -165f,
                radius = 0.966f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = -74f,
                radius = 1.01f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 25f,
                radius = 0.995f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 100f,
                radius = 0.969f,
                cornerRadius = 1f,
            ),
        ),
    )
}

// A nearly round stone, worn smooth by the tide.
internal val StarterPackCollectionShape by lazy {
    PolygonShape.pebble(
        vertices = listOf(
            PebbleVertex(
                angle = -14f,
                radius = 1f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 62f,
                radius = 0.97f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 140f,
                radius = 1.02f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 212f,
                radius = 0.98f,
                cornerRadius = 1f,
            ),
            PebbleVertex(
                angle = 290f,
                radius = 1f,
                cornerRadius = 1f,
            ),
        ),
    )
}

internal val DocumentCollectionShape by lazy {
    PolygonShape.roundedRectangle(percent = 0.4f)
}

internal val RockSkyCollectionShape
    get() = DocumentCollectionShape

internal val LabelerCollectionShape by lazy {
    PolygonShape.roundedPolygon(
        cornerSizePercentAtIndex = listOf(1f, 1f, 0.2f, 0.2f),
        rotation = 45f,
    )
}

val ImageUri?.orDefault
    get() = this ?: BlueskyClouds

private val NonPostRecordModifier = Modifier
    .padding(12.dp)

internal val BlueskyClouds =
    ImageUri("https://cdn.bsky.app/img/banner/plain/did:plc:z72i7hdynmk6r22z27h6tvur/bafkreichzyovokfzmymz36p5jibbjrhsur6n7hjnzxrpbt5jaydp2szvna@jpeg")
