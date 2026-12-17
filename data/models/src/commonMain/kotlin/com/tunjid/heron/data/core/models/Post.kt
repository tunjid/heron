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

package com.tunjid.heron.data.core.models

import com.tunjid.heron.data.core.types.DraftId
import com.tunjid.heron.data.core.types.EmbeddableRecordUri
import com.tunjid.heron.data.core.types.LikeUri
import com.tunjid.heron.data.core.types.ListUri
import com.tunjid.heron.data.core.types.PostId
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RepostUri
import com.tunjid.heron.data.core.types.ThreadGateUri
import com.tunjid.heron.data.core.utilities.File
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

@Serializable
data class Post(
    val cid: PostId,
    val uri: PostUri,
    val author: Profile,
    val replyCount: Long,
    val repostCount: Long,
    val likeCount: Long,
    val quoteCount: Long,
    // Default value needed in serialization
    val bookmarkCount: Long = 0,
    val indexedAt: Instant,
    val embed: Embed?,
    val record: Record?,
    val viewerStats: ViewerStats?,
    val labels: List<Label>,
    @Deprecated(
        message = "Use embeddedRecords / Post.primaryEmbeddedRecord",
        replaceWith = ReplaceWith("primaryEmbeddedRecord"),
    )
    val embeddedRecord: com.tunjid.heron.data.core.models.Record.Embeddable? = null,
    val viewerState: ProfileViewerState? = null,
    val embeddedRecords: List<com.tunjid.heron.data.core.models.Record.Embeddable> = emptyList(),
    val threadDetails: ThreadDetails? = null,
) : UrlEncodableModel,
    Record,
    Record.Embeddable.Native {

    override val reference: com.tunjid.heron.data.core.models.Record.Reference =
        com.tunjid.heron.data.core.models.Record.Reference(
            id = cid,
            uri = uri,
        )

    override val embeddableRecordUri: EmbeddableRecordUri
        get() = uri

    @Serializable
    data class Record(
        val text: String,
        val createdAt: Instant,
        val links: List<Link> = emptyList(),
        val replyRef: ReplyRef? = null,
        val via: String? = null,
    ) : UrlEncodableModel

    @Serializable
    data class ThreadDetails(
        val postIndex: Long,
        val postCount: Long,
    )

    @Serializable
    data class ViewerStats(
        val likeUri: LikeUri?,
        val repostUri: RepostUri?,
        val threadMuted: Boolean,
        val replyDisabled: Boolean,
        val embeddingDisabled: Boolean,
        val pinned: Boolean,
        // Default value needed for migration
        val bookmarked: Boolean = false,
    )

    @Serializable
    data class ReplyRef(
        val rootCid: PostId,
        val rootUri: PostUri,
        val parentCid: PostId,
        val parentUri: PostUri,
    )

    @Serializable
    sealed class Create : UrlEncodableModel {

        @Serializable
        data class Metadata(
            // @ProtoNumber(1) is for a deprecated field
            @ProtoNumber(2)
            val reply: Reply? = null,
            // @ProtoNumber(3) is for a deprecated field
            @ProtoNumber(4)
            val embeddedMedia: List<File.Media> = emptyList(),
            @ProtoNumber(5)
            val embeddedRecordReference: com.tunjid.heron.data.core.models.Record.Reference? = null,
            @ProtoNumber(6)
            val allowed: ThreadGate.Allowed? = null,
            @ProtoNumber(7)
            val linkPreview: LinkPreview? = null,
            @ProtoNumber(8)
            val langs: List<String> = emptyList(),
            @ProtoNumber(9)
            val event: Event.Put? = null,
            // Null for a new post that wasn't published from a draft.
            @ProtoNumber(10)
            val origin: Origin? = null,
        )

        /**
         * What a [Request] was composed from: a draft to delete once the post is created, or a
         * post to edit in place.
         */
        @Serializable
        sealed interface Origin {
            @Serializable
            data class Draft(
                val id: DraftId,
            ) : Origin
        }

        /**
         * Edits [post] in place. Only the text, links, languages and alt text of a post can change,
         * and only once, within [Window] of it being indexed.
         */
        @Serializable
        data class Edit(
            val post: Post,
            // The alt text of each media item in the post, in order. Items past its end keep theirs.
            val altTexts: List<String> = emptyList(),
        ) : Create(),
            Origin,
            UrlEncodableModel {

            val closesAt: Instant
                get() = post.indexedAt + Window

            companion object {
                val Window = 5.minutes
            }
        }

        @Serializable
        data class Reply(
            val parent: Post,
        ) : Create(),
            UrlEncodableModel

        @Serializable
        data class Mention(
            val profile: Profile,
        ) : Create(),
            UrlEncodableModel

        @Serializable
        data class Quote(
            val interaction: Interaction.Create.Repost,
        ) : Create(),
            UrlEncodableModel

        @Serializable
        data object Timeline : Create(), UrlEncodableModel

        @Serializable
        data class Request(
            val authorId: ProfileId,
            val text: String,
            val links: List<Link>,
            val metadata: Metadata,
        )
    }

    @Serializable
    sealed class Interaction {

        abstract val postUri: PostUri

        @Serializable
        sealed class Create : Interaction() {
            @Serializable
            data class Like(
                val postId: PostId,
                override val postUri: PostUri,
            ) : Create()

            @Serializable
            data class Repost(
                val postId: PostId,
                override val postUri: PostUri,
            ) : Create()

            @Serializable
            data class Bookmark(
                val postId: PostId,
                override val postUri: PostUri,
            ) : Create()
        }

        @Serializable
        sealed class Delete : Interaction() {

            @Serializable
            data class Unlike(
                override val postUri: PostUri,
                val likeUri: LikeUri,
            ) : Delete()

            @Serializable
            data class RemoveRepost(
                override val postUri: PostUri,
                val repostUri: RepostUri,
            ) : Delete()

            @Serializable
            data class RemoveBookmark(
                override val postUri: PostUri,
            ) : Delete()
        }

        @Serializable
        sealed class Upsert : Interaction() {
            @Serializable
            data class Gate(
                override val postUri: PostUri,
                val threadGateUri: ThreadGateUri?,
                val allowsFollowing: Boolean,
                val allowsFollowers: Boolean,
                val allowsMentioned: Boolean,
                val allowedListUris: List<ListUri>,
            ) : Upsert()
        }
    }

    @Serializable
    data class Draft(
        val id: DraftId?,
        val authorId: ProfileId,
        val posts: List<Create.Request>,
        val langs: List<String> = emptyList(),
        val createdAt: Instant? = null,
        val updatedAt: Instant? = null,
    ) : UrlEncodableModel
}

/**
 * The primary embedded record of a [Post], if any.
 *
 * Reads from [Post.embeddedRecords], falling back to the deprecated
 * [Post.embeddedRecord] so that navigation routes serialized by older app
 * versions (which only populated the single field) continue to resolve.
 */
@Suppress("DEPRECATION")
val Post.primaryEmbeddedRecord: Record.Embeddable?
    get() = embeddedRecords.firstOrNull() ?: embeddedRecord

@Suppress("DEPRECATION")
val Post.nativeEmbeddedRecord: Record.Embeddable.Native?
    get() = (
        embeddedRecords.firstOrNull {
            it is Record.Embeddable.Native
        } ?: embeddedRecord
        ) as? Record.Embeddable.Native

val Post.externalEmbeddedRecord: Record.Embeddable.External?
    get() = embeddedRecords.firstOrNull {
        it is Record.Embeddable.External
    } as? Record.Embeddable.External

val Post.ViewerStats?.canReply
    get() = this?.replyDisabled?.not() ?: true

val Post.ViewerStats?.canQuote
    get() = this?.embeddingDisabled?.not() ?: true

val Post.ViewerStats?.isBookmarked
    get() = this?.bookmarked ?: false

val Post?.flattenedText: String?
    get() = this?.record
        ?.text
        ?.replace("\n", " ")
        ?.trim()

fun Post.appliedLabels(
    adultContentEnabled: Boolean,
    labelers: List<Labeler>,
    labelPreferences: ContentLabelPreferences,
) = AppliedLabels(
    adultContentEnabled = adultContentEnabled,
    labels = labels + author.labels,
    labelers = labelers,
    contentLabelPreferences = labelPreferences,
)
