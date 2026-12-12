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

package com.tunjid.heron.data.database.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Relation
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.NotificationGroup
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.database.entities.NotificationGroupEntity.Kind
import kotlin.time.Instant

@Entity(
    tableName = "notificationGroups",
    primaryKeys = [
        "ownerId",
        "feed",
        "id",
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["did"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["ownerId"]),
        Index(
            value = [
                "ownerId",
                "feed",
                "indexedAt",
            ],
        ),
    ],
)
data class NotificationGroupEntity(
    val ownerId: ProfileId,
    val feed: NotificationGroup.Feed,
    val id: GenericId,
    val kind: Kind,
    val count: Long,
    val isRead: Boolean,
    val indexedAt: Instant,
) {
    enum class Kind {
        Like,
        LikeViaRepost,
        Repost,
        RepostViaRepost,
        MultiPostLike,
        MultiPostLikeViaRepost,
        MultiPostRepost,
        MultiPostRepostViaRepost,
        GeneratorLike,
        Follow,
        SubscribedPost,
        Reply,
        Quote,
        Mention,
        FollowBack,
        StarterPackJoined,
        Verified,
        Unverified,
        ContactMatch,
        Unknown,
    }
}

data class PopulatedNotificationGroupEntity(
    @Embedded
    val entity: NotificationGroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "groupId",
    )
    val relatedRecords: List<NotificationGroupRecordEntity>,
)

val PopulatedNotificationGroupEntity.ownedRecords: List<NotificationGroupRecordEntity>
    get() = relatedRecords
        .filter { it.ownerId == entity.ownerId && it.feed == entity.feed }
        .sortedBy(NotificationGroupRecordEntity::position)

fun NotificationGroupEntity.asExternalModel(
    profiles: List<ProfileWithViewerState>,
    records: List<Record.Embeddable>,
): NotificationGroup? {
    val actors = profiles.map(ProfileWithViewerState::profile)
    val posts = records.filterIsInstance<Post>()
    val feedGenerators = records.filterIsInstance<FeedGenerator>()
    val starterPacks = records.filterIsInstance<StarterPack>()

    return when (kind) {
        Kind.Like,
        Kind.LikeViaRepost,
        -> {
            val post = posts.firstOrNull()
            if (post == null || actors.isEmpty()) null
            else NotificationGroup.Liked(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                viaRepost = kind == Kind.LikeViaRepost,
                post = post,
                actors = actors,
            )
        }

        Kind.Repost,
        Kind.RepostViaRepost,
        -> {
            val post = posts.firstOrNull()
            if (post == null || actors.isEmpty()) null
            else NotificationGroup.Reposted(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                viaRepost = kind == Kind.RepostViaRepost,
                post = post,
                actors = actors,
            )
        }

        Kind.MultiPostLike,
        Kind.MultiPostLikeViaRepost,
        -> {
            val actor = actors.firstOrNull()
            if (actor == null || posts.isEmpty()) null
            else NotificationGroup.LikedPosts(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                viaRepost = kind == Kind.MultiPostLikeViaRepost,
                actor = actor,
                posts = posts,
            )
        }

        Kind.MultiPostRepost,
        Kind.MultiPostRepostViaRepost,
        -> {
            val actor = actors.firstOrNull()
            if (actor == null || posts.isEmpty()) null
            else NotificationGroup.RepostedPosts(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                viaRepost = kind == Kind.MultiPostRepostViaRepost,
                actor = actor,
                posts = posts,
            )
        }

        Kind.GeneratorLike -> {
            val feedGenerator = feedGenerators.firstOrNull()
            if (feedGenerator == null || actors.isEmpty()) null
            else NotificationGroup.LikedFeedGenerator(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                feedGenerator = feedGenerator,
                actors = actors,
            )
        }

        Kind.Follow ->
            if (profiles.isEmpty()) null
            else NotificationGroup.Followed(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                followers = profiles,
                starterPacks = starterPacks,
            )

        Kind.SubscribedPost -> {
            val subscribedPosts = posts.subscribedPosts(
                actorIds = actors.mapTo(
                    destination = mutableSetOf(),
                    transform = { it.did },
                ),
            )
            if (subscribedPosts.isEmpty()) null
            else NotificationGroup.SubscribedPosts(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                posts = subscribedPosts,
            )
        }

        Kind.Reply -> posts.withParent()?.let { [post, parent] ->
            NotificationGroup.RepliedTo(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parent,
            )
        }

        Kind.Quote -> posts.withParent()?.let { [post, parent] ->
            NotificationGroup.Quoted(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parent,
            )
        }

        Kind.Mention -> posts.withParent()?.let { [post, parent] ->
            NotificationGroup.Mentioned(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parent,
            )
        }

        Kind.FollowBack -> profiles.firstOrNull()?.let { actor ->
            NotificationGroup.FollowedBack(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                actor = actor,
                starterPack = starterPacks.firstOrNull(),
            )
        }

        Kind.StarterPackJoined -> {
            val actor = profiles.firstOrNull()
            val starterPack = starterPacks.firstOrNull()
            if (actor == null || starterPack == null) null
            else NotificationGroup.JoinedStarterPack(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                actor = actor,
                starterPack = starterPack,
            )
        }

        Kind.Verified -> actors.firstOrNull()?.let { actor ->
            NotificationGroup.Verified(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                actor = actor,
            )
        }

        Kind.Unverified -> actors.firstOrNull()?.let { actor ->
            NotificationGroup.Unverified(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                actor = actor,
            )
        }

        Kind.ContactMatch -> profiles.firstOrNull()?.let { actor ->
            NotificationGroup.ContactMatch(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                actor = actor,
            )
        }

        Kind.Unknown -> NotificationGroup.Unknown(
            id = id,
            isRead = isRead,
            indexedAt = indexedAt,
            count = count,
        )
    }
}

/**
 * Splits a single-post group's posts into the notifying post and the post it replied to,
 * telling them apart by the notifying post's own reply ref.
 */
private fun List<Post>.withParent(): Pair<Post, Post?>? {
    val parentUris = mapNotNullTo(
        destination = mutableSetOf(),
        transform = { it.record?.replyRef?.parentUri },
    )
    val post = firstOrNull { it.uri !in parentUris } ?: return null
    val parentUri = post.record?.replyRef?.parentUri
    return post to firstOrNull { it.uri == parentUri }
}

/**
 * Splits a subscribed-post group's posts into the subscribed posts and the posts they replied
 * to. A post is only a parent if another post in the group replies to it and none of the
 * group's actors wrote it; a subscribed actor replying to their own post keeps both.
 */
private fun List<Post>.subscribedPosts(
    actorIds: Set<ProfileId>,
): List<NotificationGroup.SubscribedPosts.SubscribedPost> {
    val urisToPosts = associateBy(Post::uri)
    val parentUris = mapNotNullTo(
        destination = mutableSetOf(),
        transform = { it.record?.replyRef?.parentUri },
    )
    return filter { post -> post.uri !in parentUris || post.author.did in actorIds }
        .map { post ->
            NotificationGroup.SubscribedPosts.SubscribedPost(
                post = post,
                parent = post.record?.replyRef?.parentUri?.let(urisToPosts::get),
            )
        }
}
