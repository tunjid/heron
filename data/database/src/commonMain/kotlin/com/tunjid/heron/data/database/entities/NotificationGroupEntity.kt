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
import com.tunjid.heron.data.core.types.PostUri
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

fun PopulatedNotificationGroupEntity.asExternalModel(
    profiles: List<ProfileWithViewerState>,
    records: List<Record.Embeddable>,
): NotificationGroup? {
    val didsToProfiles = profiles.associateBy { it.profile.did.id }
    val urisToRecords = records.associateBy { it.reference.uri.uri }
    val recordEntities = ownedRecords
    return entity.asExternalModel(
        profiles = recordEntities.mapNotNull { recordEntity ->
            didsToProfiles[recordEntity.recordUri.uri]
        },
        records = recordEntities.mapNotNull { recordEntity ->
            urisToRecords[recordEntity.recordUri.uri]
        },
        parents = buildMap {
            recordEntities.forEach { recordEntity ->
                val post = urisToRecords[recordEntity.recordUri.uri] as? Post
                val parent = recordEntity.parentUri?.let { urisToRecords[it.uri] } as? Post
                if (post != null && parent != null) put(post.uri, parent)
            }
        },
    )
}

private fun NotificationGroupEntity.asExternalModel(
    profiles: List<ProfileWithViewerState>,
    records: List<Record.Embeddable>,
    // Parents keyed by the URI of the post that replied to them.
    parents: Map<PostUri, Post>,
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
            val subscribedPosts = posts.map { post ->
                NotificationGroup.SubscribedPosts.SubscribedPost(
                    post = post,
                    parent = parents[post.uri],
                )
            }
            if (subscribedPosts.isEmpty()) null
            else NotificationGroup.SubscribedPosts(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                posts = subscribedPosts,
            )
        }

        Kind.Reply -> posts.firstOrNull()?.let { post ->
            NotificationGroup.RepliedTo(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parents[post.uri],
            )
        }

        Kind.Quote -> posts.firstOrNull()?.let { post ->
            NotificationGroup.Quoted(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parents[post.uri],
            )
        }

        Kind.Mention -> posts.firstOrNull()?.let { post ->
            NotificationGroup.Mentioned(
                id = id,
                isRead = isRead,
                indexedAt = indexedAt,
                count = count,
                post = post,
                parent = parents[post.uri],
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
