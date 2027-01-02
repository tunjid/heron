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

package com.tunjid.heron.timeline.ui

import androidx.compose.runtime.Stable
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.Rsvp
import com.tunjid.heron.data.core.models.StandardDocument
import com.tunjid.heron.data.core.models.StandardPublication
import com.tunjid.heron.data.core.types.FeedReqId
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.utilities.writequeue.Writable
import com.tunjid.heron.data.utilities.writequeue.recommendationWritable
import com.tunjid.heron.data.utilities.writequeue.rsvpWritable
import com.tunjid.heron.data.utilities.writequeue.toSubscriptionWritable
import com.tunjid.heron.timeline.ui.post.PostMetadata

sealed interface PostAction {
    data class OfLinkTarget(
        val post: Post,
        val linkTarget: LinkTarget,
    ) : PostAction

    data class OfProfile(
        val profile: Profile,
        val post: Post,
        val quotingPostUri: PostUri?,
        val clickedElement: ClickedElement,
    ) : PostAction {
        enum class ClickedElement {
            Name,
            Avatar,
        }
    }

    data class OfPost(
        val post: Post,
        val warnedAppliedLabels: AppliedLabels.Filtered?,
        val isMainPost: Boolean,
    ) : PostAction

    data class OfRecord(
        val record: Record,
        // The post that embeds the record, the quoted post when the record is inside a quote.
        val owningPostUri: PostUri,
        // The post quoting the owning post, when the record is inside a quote.
        val quotingPostUri: PostUri?,
    ) : PostAction

    data class OfMedia(
        val media: Embed.Media,
        val index: Int,
        val postUri: PostUri,
        val isMainPost: Boolean,
        val quotingPostUri: PostUri?,
    ) : PostAction

    sealed interface Options : PostAction

    data class OfReply(
        val post: Post,
    ) : Options

    data class OfInteraction(
        val interaction: Post.Interaction,
        val viewerStats: Post.ViewerStats?,
    ) : Options

    data class OfMetadata(
        val metadata: PostMetadata,
    ) : Options

    data class OfMore(
        val post: Post,
        // Present when the post was served by a feed; lets the options sheet echo them back to
        // the feed generator with a "show more/less like this" interaction.
        val feedContext: String?,
        val reqId: FeedReqId?,
    ) : Options

    sealed interface RecordInteraction : PostAction

    data class OfPublicationSubscription(
        val publication: StandardPublication,
    ) : RecordInteraction

    data class OfRsvp(
        val event: Event,
        val status: Rsvp.Status?,
    ) : RecordInteraction

    data class OfDocumentRecommendation(
        val document: StandardDocument,
    ) : RecordInteraction
}

fun PostAction.OfRecord.sharedElementPrefix(
    prefix: String,
): String = prefix
    .withEmbeddingPostUriPrefix(embeddingPostUri = quotingPostUri)
    .withEmbeddingPostUriPrefix(embeddingPostUri = owningPostUri)

fun PostAction.RecordInteraction.toWritable(): Writable? = when (this) {
    is PostAction.OfPublicationSubscription -> publication.toSubscriptionWritable()
    is PostAction.OfRsvp -> event.rsvpWritable(status)
    is PostAction.OfDocumentRecommendation -> document.recommendationWritable()
}

@Stable
fun interface PostActions {
    fun onPostAction(action: PostAction)

    companion object {
        val NoOp: PostActions = PostActions {}
    }
}
