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

package com.tunjid.heron.data.network.models

import app.bsky.embed.RecordViewRecordUnion
import app.bsky.embed.RecordWithMediaViewMediaUnion
import app.bsky.feed.GeneratorView
import app.bsky.feed.Post as BskyPost
import app.bsky.feed.PostEmbedUnion
import app.bsky.feed.PostView
import app.bsky.feed.PostViewEmbedUnion
import app.bsky.feed.ReplyRefParentUnion
import app.bsky.feed.ReplyRefRootUnion
import app.bsky.feed.ViewerState
import app.bsky.graph.ListView
import app.bsky.graph.StarterPackView
import app.bsky.graph.StarterPackViewBasic
import app.bsky.graph.Starterpack
import app.bsky.labeler.LabelerView
import app.bsky.labeler.LabelerViewDetailed
import app.bsky.richtext.Facet
import com.atproto.repo.StrongRef
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.FeedList
import com.tunjid.heron.data.core.models.ImageList
import com.tunjid.heron.data.core.models.Label
import com.tunjid.heron.data.core.models.Labeler
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.models.toUrlEncodedBase64
import com.tunjid.heron.data.core.types.FeedGeneratorId
import com.tunjid.heron.data.core.types.FeedGeneratorUri
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.ImageUri
import com.tunjid.heron.data.core.types.LabelerId
import com.tunjid.heron.data.core.types.LabelerUri
import com.tunjid.heron.data.core.types.LikeUri
import com.tunjid.heron.data.core.types.ListId
import com.tunjid.heron.data.core.types.ListUri
import com.tunjid.heron.data.core.types.PostId
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RepostUri
import com.tunjid.heron.data.core.types.StarterPackId
import com.tunjid.heron.data.core.types.StarterPackUri
import com.tunjid.heron.data.core.types.asEmbeddableRecordUriOrNull
import com.tunjid.heron.data.core.types.asRecordUriOrNull
import com.tunjid.heron.data.database.entities.PostEntity
import com.tunjid.heron.data.database.entities.ProfileEntity
import com.tunjid.heron.data.database.entities.asExternalModel
import com.tunjid.heron.data.database.entities.postembeds.ExternalEmbedEntity
import com.tunjid.heron.data.database.entities.postembeds.ImageEntity
import com.tunjid.heron.data.database.entities.postembeds.PostEmbed
import com.tunjid.heron.data.database.entities.postembeds.PostExternalEmbedEntity
import com.tunjid.heron.data.database.entities.postembeds.PostImageEntity
import com.tunjid.heron.data.database.entities.postembeds.PostVideoEntity
import com.tunjid.heron.data.database.entities.postembeds.VideoEntity
import com.tunjid.heron.data.database.entities.postembeds.asExternalModel
import com.tunjid.heron.data.database.entities.profile.PostViewerStatisticsEntity
import com.tunjid.heron.data.database.entities.profile.ProfileViewerStateEntity
import com.tunjid.heron.data.database.entities.profile.asExternalModel
import com.tunjid.heron.data.utilities.safeDecodeAs
import com.tunjid.heron.data.utilities.stringOrNull
import sh.christian.ozone.api.model.JsonContent

internal fun PostEntity.postVideoEntity(
    embedEntity: VideoEntity,
) = PostVideoEntity(
    postUri = uri,
    videoId = embedEntity.cid,
)

internal fun PostEntity.postImageEntity(
    embedEntity: ImageEntity,
) = PostImageEntity(
    postUri = uri,
    imageUri = embedEntity.fullSize,
)

internal fun PostEntity.postExternalEmbedEntity(
    embedEntity: ExternalEmbedEntity,
) = PostExternalEmbedEntity(
    postUri = uri,
    externalEmbedUri = embedEntity.uri,
)

internal fun PostView.post(
    viewingProfileId: ProfileId?,
): Post {
    val postEntity = postEntity()
    return post(
        postEntity = postEntity,
        profileEntity = profileEntity(),
        embeds = embedEntities(),
        viewerStateEntity =
        if (viewingProfileId == null) null
        else author.profileViewerStateEntity(
            viewingProfileId = viewingProfileId,
        ),
        viewerStatisticsEntity = viewer
            ?.postViewerStatisticsEntity(
                postUri = postEntity.uri,
                viewingProfileId = viewingProfileId,
            ),
        labels = labels?.map(com.atproto.label.Label::asExternalModel) ?: emptyList(),
        // It's not worth extracting non bluesky embedded records here as they will be missing
        // metadata from joins. These values will be seen when the db is observed.
        embeddedRecords = blueskyEmbeddedRecords(
            viewingProfileId = viewingProfileId,
        ),
    )
}

internal fun PostView.blueskyEmbeddedRecords(
    viewingProfileId: ProfileId?,
): List<Record.Embeddable> {
    val quotedPostEntity = quotedPostEntity()
    val quotedPostProfileView = quotedPostProfileView()

    val quotedPost =
        if (quotedPostEntity != null && quotedPostProfileView != null) post(
            postEntity = quotedPostEntity,
            profileEntity = quotedPostProfileView.profileEntity(),
            embeds = quotedPostEmbedEntities(),
            viewerStateEntity =
            if (viewingProfileId == null) null
            else quotedPostProfileView.profileViewerStateEntity(
                viewingProfileId = viewingProfileId,
            ),
            viewerStatisticsEntity = null,
            labels = emptyList(),
            embeddedRecords = emptyList(),
        )
        else null

    val embeddedRecords = listOfNotNull(
        quotedPost,
        nonPostEmbeddedRecord(),
    )
    return embeddedRecords
}

internal fun PostView.externalEmbeddedRecordUris() = when (val embed = embed) {
    is PostViewEmbedUnion.ExternalView ->
        embed.value
            .external
            .associatedRefs
            ?.map { it.uri }
            .orEmpty()
    is PostViewEmbedUnion.ImagesView -> emptyList()
    is PostViewEmbedUnion.RecordView -> emptyList()
    is PostViewEmbedUnion.RecordWithMediaView -> when (val media = embed.value.media) {
        is RecordWithMediaViewMediaUnion.ExternalView ->
            media.value
                .external
                .associatedRefs
                ?.map { it.uri }
                .orEmpty()
        is RecordWithMediaViewMediaUnion.ImagesView -> emptyList()
        is RecordWithMediaViewMediaUnion.Unknown -> emptyList()
        is RecordWithMediaViewMediaUnion.VideoView -> emptyList()
        is RecordWithMediaViewMediaUnion.GalleryView -> emptyList()
    }
    is PostViewEmbedUnion.Unknown -> emptyList()
    is PostViewEmbedUnion.VideoView -> emptyList()
    null -> emptyList()
    is PostViewEmbedUnion.GalleryView -> emptyList()
}
    .mapNotNull {
        it.atUri.asEmbeddableRecordUriOrNull()
    }
    .plus(externalRecordUris())

private fun post(
    postEntity: PostEntity,
    profileEntity: ProfileEntity,
    embeds: List<PostEmbed>,
    viewerStateEntity: ProfileViewerStateEntity?,
    viewerStatisticsEntity: PostViewerStatisticsEntity?,
    labels: List<Label>,
    embeddedRecords: List<Record.Embeddable>,
) = Post(
    cid = postEntity.cid,
    uri = postEntity.uri,
    author = profileEntity.asExternalModel(),
    replyCount = postEntity.replyCount.orZero(),
    repostCount = postEntity.repostCount.orZero(),
    likeCount = postEntity.likeCount.orZero(),
    quoteCount = postEntity.quoteCount.orZero(),
    indexedAt = postEntity.indexedAt,
    record = postEntity.record?.asExternalModel(),
    embed = when (val embedEntity = embeds.firstOrNull()) {
        is ExternalEmbedEntity -> embedEntity.asExternalModel()
        is ImageEntity -> ImageList(
            images = embeds.filterIsInstance<ImageEntity>()
                .map(ImageEntity::asExternalModel),
        )

        is VideoEntity -> embedEntity.asExternalModel()
        null -> null
    },
    viewerStats = viewerStatisticsEntity?.asExternalModel(),
    viewerState = viewerStateEntity?.asExternalModel(),
    labels = labels,
    embeddedRecords = embeddedRecords,
    editedAt = postEntity.editedAt,
)

internal fun PostView.postEntity() =
    PostEntity(
        cid = PostId(cid.cid),
        uri = PostUri(uri.atUri),
        authorId = ProfileId(author.did.did),
        replyCount = replyCount,
        repostCount = repostCount,
        likeCount = likeCount,
        quoteCount = quoteCount,
        indexedAt = indexedAt,
        hasThreadGate = threadgate?.uri != null,
        record = record.asPostEntityRecordData(),
        editedAt = editedAt,
    )

internal fun PostView.profileEntity(): ProfileEntity =
    author.profileEntity()

internal fun PostView.embedEntities(): List<PostEmbed> =
    when (val embed = embed) {
        is PostViewEmbedUnion.ExternalView -> listOf(
            embed.value.external.asExternalEmbedEntity(),
        )

        is PostViewEmbedUnion.ImagesView ->
            embed.value
                .images
                .mapIndexed(::imageEntity)

        is PostViewEmbedUnion.RecordView -> emptyList()
        is PostViewEmbedUnion.RecordWithMediaView -> when (val mediaEmbed = embed.value.media) {
            is RecordWithMediaViewMediaUnion.ExternalView -> listOf(
                mediaEmbed.value.external.asExternalEmbedEntity(),
            )

            is RecordWithMediaViewMediaUnion.ImagesView ->
                mediaEmbed.value
                    .images
                    .mapIndexed(::imageEntity)

            is RecordWithMediaViewMediaUnion.Unknown -> emptyList()
            is RecordWithMediaViewMediaUnion.VideoView -> listOf(
                videoEntity(
                    index = 0,
                    videoView = mediaEmbed.value,
                ),
            )
            is RecordWithMediaViewMediaUnion.GalleryView ->
                mediaEmbed.value
                    .items
                    .mapIndexedNotNull(::postEmbed)
        }

        is PostViewEmbedUnion.Unknown -> emptyList()
        is PostViewEmbedUnion.VideoView -> listOf(
            videoEntity(
                index = 0,
                videoView = embed.value,
            ),
        )
        is PostViewEmbedUnion.GalleryView ->
            embed.value
                .items
                .mapIndexedNotNull(::postEmbed)

        null -> emptyList()
    }

internal fun ViewerState.postViewerStatisticsEntity(
    postUri: PostUri,
    viewingProfileId: ProfileId?,
) =
    if (viewingProfileId == null) null
    else PostViewerStatisticsEntity(
        postUri = postUri,
        viewingProfileId = viewingProfileId,
        likeUri = like?.atUri?.let(::LikeUri),
        repostUri = repost?.atUri?.let(::RepostUri),
        threadMuted = threadMuted ?: false,
        replyDisabled = replyDisabled ?: false,
        embeddingDisabled = embeddingDisabled ?: false,
        pinned = pinned ?: false,
        bookmarked = bookmarked ?: false,
    )

internal fun ReplyRefRootUnion.postViewerStatisticsEntity(
    viewingProfileId: ProfileId?,
) = when (this) {
    is ReplyRefRootUnion.PostView -> value.viewer?.postViewerStatisticsEntity(
        postUri = PostUri(value.uri.atUri),
        viewingProfileId = viewingProfileId,
    )

    is ReplyRefRootUnion.BlockedPost,
    is ReplyRefRootUnion.NotFoundPost,
    is ReplyRefRootUnion.Unknown,
    -> null
}

internal fun ReplyRefParentUnion.postViewerStatisticsEntity(
    viewingProfileId: ProfileId?,
) = when (this) {
    is ReplyRefParentUnion.PostView -> value.viewer?.postViewerStatisticsEntity(
        postUri = PostUri(value.uri.atUri),
        viewingProfileId = viewingProfileId,
    )

    is ReplyRefParentUnion.BlockedPost,
    is ReplyRefParentUnion.NotFoundPost,
    is ReplyRefParentUnion.Unknown,
    -> null
}

internal fun PostView.replyParentPostUri(): PostUri? =
    record.safeDecodeAs<BskyPost>()
        ?.reply
        ?.parent
        ?.uri
        ?.atUri
        ?.let(::PostUri)

internal fun JsonContent.asPostEntityRecordData(): PostEntity.RecordData? =
    try {
        val bskyPost = decodeAs<BskyPost>()
        // `via` is a Heron-custom field not present on the bundled `app.bsky.feed.Post`
        // lexicon, so read it directly from the underlying JSON.
        val via = stringOrNull("via")

        val embeddedRecord: StrongRef? = when (val embed = bskyPost.embed) {
            is PostEmbedUnion.Record -> embed.value.record
            is PostEmbedUnion.RecordWithMedia -> embed.value.record.record
            else -> null
        }

        PostEntity.RecordData(
            text = bskyPost.text,
            base64EncodedRecord = bskyPost.toPostRecord(
                via = via,
                embeddedRecord = embeddedRecord,
            ).toUrlEncodedBase64(),
            createdAt = bskyPost.createdAt,
            embeddedRecordUri = embeddedRecord?.uri?.atUri?.asEmbeddableRecordUriOrNull(),
            via = via,
        )
    } catch (_: Exception) {
        null
    }

private fun BskyPost.toPostRecord(
    via: String?,
    embeddedRecord: StrongRef?,
) = Post.Record(
    text = text,
    createdAt = createdAt,
    links = facets?.mapNotNull(Facet::toLinkOrNull) ?: emptyList(),
    replyRef = reply?.let {
        Post.ReplyRef(
            rootCid = it.root.cid.cid.let(::PostId),
            rootUri = it.root.uri.atUri.let(::PostUri),
            parentCid = it.parent.cid.cid.let(::PostId),
            parentUri = it.parent.uri.atUri.let(::PostUri),
        )
    },
    via = via,
    embeddedRecordReference = embeddedRecord?.let { strongRef ->
        strongRef.uri.atUri.asRecordUriOrNull()?.let { recordUri ->
            Record.Reference(
                id = strongRef.cid.cid.let(::GenericId),
                uri = recordUri,
            )
        }
    },
)

private fun PostView.nonPostEmbeddedRecord(): Record.Embeddable? {
    val recordUnion = when (val embed = embed) {
        is PostViewEmbedUnion.RecordView -> embed.value.record
        is PostViewEmbedUnion.RecordWithMediaView -> embed.value.record.record
        else -> return null
    }
    return when (recordUnion) {
        is RecordViewRecordUnion.FeedGeneratorView ->
            recordUnion.value.asExternalModel()
        is RecordViewRecordUnion.GraphListView ->
            recordUnion.value.asExternalModel()
        is RecordViewRecordUnion.GraphStarterPackViewBasic ->
            recordUnion.value.asExternalModel()
        is RecordViewRecordUnion.LabelerLabelerView ->
            recordUnion.value.asExternalModel()
        // This is a regular post, but we already handled the quotedPostEntity case above
        is RecordViewRecordUnion.ViewNotFound,
        is RecordViewRecordUnion.ViewRecord,
        is RecordViewRecordUnion.Unknown,
        is RecordViewRecordUnion.ViewBlocked,
        is RecordViewRecordUnion.ViewDetached,
        -> null
    }
}

internal fun StarterPackViewBasic.asExternalModel(): StarterPack {
    val bskyStarterPack = record.safeDecodeAs<Starterpack>()

    return StarterPack(
        cid = StarterPackId(cid.cid),
        uri = StarterPackUri(uri.atUri),
        name = bskyStarterPack?.name ?: "",
        description = bskyStarterPack?.description ?: "",
        creator = creator.profileEntity().asExternalModel(),
        list = null, // You might need to handle this if available
        joinedWeekCount = joinedWeekCount,
        joinedAllTimeCount = joinedAllTimeCount,
        indexedAt = indexedAt,
        labels = labels?.map(com.atproto.label.Label::asExternalModel) ?: emptyList(),
    )
}

internal fun StarterPackView.asExternalModel(): StarterPack {
    val bskyStarterPack = record.safeDecodeAs<Starterpack>()

    return StarterPack(
        cid = StarterPackId(cid.cid),
        uri = StarterPackUri(uri.atUri),
        name = bskyStarterPack?.name ?: "",
        description = bskyStarterPack?.description ?: "",
        creator = creator.profileEntity().asExternalModel(),
        list = null, // You might need to handle this if available
        joinedWeekCount = joinedWeekCount,
        joinedAllTimeCount = joinedAllTimeCount,
        indexedAt = indexedAt,
        labels = labels?.map(com.atproto.label.Label::asExternalModel) ?: emptyList(),
    )
}

internal fun ListView.asExternalModel() = FeedList(
    cid = ListId(cid.cid),
    uri = ListUri(uri.atUri),
    creator = creator.profileEntity().asExternalModel(),
    name = name,
    description = description,
    avatar = avatar?.uri?.let(::ImageUri),
    listItemCount = listItemCount,
    purpose = purpose.toString(),
    indexedAt = indexedAt,
    labels = labels?.map(com.atproto.label.Label::asExternalModel) ?: emptyList(),
)

internal fun GeneratorView.asExternalModel() = FeedGenerator(
    cid = FeedGeneratorId(cid.cid),
    uri = FeedGeneratorUri(uri.atUri),
    did = ProfileId(did.did),
    avatar = avatar?.uri?.let(::ImageUri),
    likeCount = likeCount,
    creator = creator.profileEntity().asExternalModel(),
    displayName = displayName,
    description = description,
    contentMode = contentMode,
    acceptsInteractions = acceptsInteractions,
    indexedAt = indexedAt,
    labels = labels?.map(com.atproto.label.Label::asExternalModel) ?: emptyList(),
)

internal fun LabelerView.asExternalModel() = Labeler(
    cid = LabelerId(cid.cid),
    uri = LabelerUri(uri.atUri),
    creator = creator.profileEntity().asExternalModel(),
    likeCount = likeCount,
    definitions = emptyList(),
    values = labels?.map { it.asExternalModel().value } ?: emptyList(),
)

internal fun LabelerViewDetailed.asExternalModel() = Labeler(
    cid = LabelerId(cid.cid),
    uri = LabelerUri(uri.atUri),
    creator = creator.profileEntity().asExternalModel(),
    likeCount = likeCount,
    definitions = emptyList(),
    values = labels?.map { it.asExternalModel().value } ?: emptyList(),
)

private fun Long?.orZero() = this ?: 0L
