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

package com.tunjid.heron.data.utilities.multipleEntitysaver

import app.bsky.notification.GetGroupedNotificationsGroupKindUnion
import app.bsky.notification.GetGroupedNotificationsResponse
import app.bsky.notification.GetGroupedNotificationsResponseRelatedViewUnion
import com.tunjid.heron.data.core.models.NotificationGroup
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.GenericUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.database.entities.NotificationGroupEntity
import com.tunjid.heron.data.database.entities.NotificationGroupEntity.Kind
import com.tunjid.heron.data.database.entities.NotificationGroupRecordEntity
import com.tunjid.heron.data.network.models.stubProfileEntity

internal fun MultipleEntitySaver.add(
    viewingProfileId: ProfileId,
    feed: NotificationGroup.Feed,
    response: GetGroupedNotificationsResponse,
) {
    add(stubProfileEntity(viewingProfileId))

    val hydratedRecordUris = mutableSetOf<String>()
    response.relatedViews?.forEach { relatedView ->
        when (relatedView) {
            is GetGroupedNotificationsResponseRelatedViewUnion.ActorProfileViewBasic -> {
                add(
                    viewingProfileId = viewingProfileId,
                    profileView = relatedView.value,
                )
                hydratedRecordUris.add(relatedView.value.did.did)
            }
            is GetGroupedNotificationsResponseRelatedViewUnion.FeedPostView -> {
                add(
                    viewingProfileId = viewingProfileId,
                    postView = relatedView.value,
                )
                hydratedRecordUris.add(relatedView.value.uri.atUri)
            }
            is GetGroupedNotificationsResponseRelatedViewUnion.FeedGeneratorView -> {
                add(feedGeneratorView = relatedView.value)
                hydratedRecordUris.add(relatedView.value.uri.atUri)
            }
            is GetGroupedNotificationsResponseRelatedViewUnion.GraphStarterPackViewBasic -> {
                add(starterPackView = relatedView.value)
                hydratedRecordUris.add(relatedView.value.uri.atUri)
            }
            is GetGroupedNotificationsResponseRelatedViewUnion.FeedBlockedPost,
            is GetGroupedNotificationsResponseRelatedViewUnion.FeedNotFoundPost,
            is GetGroupedNotificationsResponseRelatedViewUnion.Unknown,
            -> Unit
        }
    }

    // Unrecognized kinds are kept, so a stored page holds every group the server returned.
    response.groups
        .forEach { group ->
            val groupId = GenericId(group.id)
            add(
                NotificationGroupEntity(
                    ownerId = viewingProfileId,
                    feed = feed,
                    id = groupId,
                    kind = group.kind.kind(),
                    count = group.count,
                    isRead = group.isRead,
                    indexedAt = group.indexedAt,
                ),
            )
            val postUrisToParentUris = group.kind.postUrisToParentUris()
            group.kind.recordUris()
                .filter(hydratedRecordUris::contains)
                .distinct()
                .forEachIndexed { position, recordUri ->
                    add(
                        NotificationGroupRecordEntity(
                            ownerId = viewingProfileId,
                            feed = feed,
                            groupId = groupId,
                            recordUri = GenericUri(recordUri),
                            parentUri = postUrisToParentUris[recordUri]?.let(::GenericUri),
                            position = position,
                        ),
                    )
                }
        }
}

private fun GetGroupedNotificationsGroupKindUnion.kind(): Kind = when (this) {
    is GetGroupedNotificationsGroupKindUnion.LikeGroup -> Kind.Like
    is GetGroupedNotificationsGroupKindUnion.LikeViaRepostGroup -> Kind.LikeViaRepost
    is GetGroupedNotificationsGroupKindUnion.RepostGroup -> Kind.Repost
    is GetGroupedNotificationsGroupKindUnion.RepostViaRepostGroup -> Kind.RepostViaRepost
    is GetGroupedNotificationsGroupKindUnion.MultiPostLikeGroup -> Kind.MultiPostLike
    is GetGroupedNotificationsGroupKindUnion.MultiPostLikeViaRepostGroup -> Kind.MultiPostLikeViaRepost
    is GetGroupedNotificationsGroupKindUnion.MultiPostRepostGroup -> Kind.MultiPostRepost
    is GetGroupedNotificationsGroupKindUnion.MultiPostRepostViaRepostGroup -> Kind.MultiPostRepostViaRepost
    is GetGroupedNotificationsGroupKindUnion.GeneratorLikeGroup -> Kind.GeneratorLike
    is GetGroupedNotificationsGroupKindUnion.FollowGroup -> Kind.Follow
    is GetGroupedNotificationsGroupKindUnion.SubscribedPostGroup -> Kind.SubscribedPost
    is GetGroupedNotificationsGroupKindUnion.ReplyNotification -> Kind.Reply
    is GetGroupedNotificationsGroupKindUnion.QuoteNotification -> Kind.Quote
    is GetGroupedNotificationsGroupKindUnion.MentionNotification -> Kind.Mention
    is GetGroupedNotificationsGroupKindUnion.FollowBackNotification -> Kind.FollowBack
    is GetGroupedNotificationsGroupKindUnion.StarterPackJoinedNotification -> Kind.StarterPackJoined
    is GetGroupedNotificationsGroupKindUnion.VerifiedNotification -> Kind.Verified
    is GetGroupedNotificationsGroupKindUnion.UnverifiedNotification -> Kind.Unverified
    is GetGroupedNotificationsGroupKindUnion.ContactMatchNotification -> Kind.ContactMatch
    is GetGroupedNotificationsGroupKindUnion.Unknown -> Kind.Unknown
}

private fun GetGroupedNotificationsGroupKindUnion.recordUris(): List<String> = when (this) {
    is GetGroupedNotificationsGroupKindUnion.LikeGroup -> buildList {
        add(value.post.atUri)
        value.items.forEach { add(it.actor.did) }
    }
    is GetGroupedNotificationsGroupKindUnion.LikeViaRepostGroup -> buildList {
        add(value.post.atUri)
        value.items.forEach { add(it.actor.did) }
    }
    is GetGroupedNotificationsGroupKindUnion.RepostGroup -> buildList {
        add(value.post.atUri)
        value.items.forEach { add(it.actor.did) }
    }
    is GetGroupedNotificationsGroupKindUnion.RepostViaRepostGroup -> buildList {
        add(value.post.atUri)
        value.items.forEach { add(it.actor.did) }
    }
    is GetGroupedNotificationsGroupKindUnion.MultiPostLikeGroup -> buildList {
        add(value.actor.did)
        value.items.forEach { add(it.post.atUri) }
    }
    is GetGroupedNotificationsGroupKindUnion.MultiPostLikeViaRepostGroup -> buildList {
        add(value.actor.did)
        value.items.forEach { add(it.post.atUri) }
    }
    is GetGroupedNotificationsGroupKindUnion.MultiPostRepostGroup -> buildList {
        add(value.actor.did)
        value.items.forEach { add(it.post.atUri) }
    }
    is GetGroupedNotificationsGroupKindUnion.MultiPostRepostViaRepostGroup -> buildList {
        add(value.actor.did)
        value.items.forEach { add(it.post.atUri) }
    }
    is GetGroupedNotificationsGroupKindUnion.GeneratorLikeGroup -> buildList {
        add(value.generator.atUri)
        value.items.forEach { add(it.actor.did) }
    }
    is GetGroupedNotificationsGroupKindUnion.FollowGroup -> buildList {
        value.items.forEach { item ->
            add(item.actor.did)
            item.starterPack?.let { add(it.atUri) }
        }
    }
    is GetGroupedNotificationsGroupKindUnion.SubscribedPostGroup -> buildList {
        value.items.forEach { item ->
            add(item.actor.did)
            add(item.post.atUri)
        }
    }
    is GetGroupedNotificationsGroupKindUnion.ReplyNotification -> listOf(value.post.atUri)
    is GetGroupedNotificationsGroupKindUnion.QuoteNotification -> listOf(value.post.atUri)
    is GetGroupedNotificationsGroupKindUnion.MentionNotification -> listOf(value.post.atUri)
    is GetGroupedNotificationsGroupKindUnion.FollowBackNotification -> listOfNotNull(
        value.actor.did,
        value.starterPack?.atUri,
    )
    is GetGroupedNotificationsGroupKindUnion.StarterPackJoinedNotification -> listOf(
        value.actor.did,
        value.starterPack.atUri,
    )
    is GetGroupedNotificationsGroupKindUnion.VerifiedNotification -> listOf(value.actor.did)
    is GetGroupedNotificationsGroupKindUnion.UnverifiedNotification -> listOf(value.actor.did)
    is GetGroupedNotificationsGroupKindUnion.ContactMatchNotification -> listOf(value.actor.did)
    is GetGroupedNotificationsGroupKindUnion.Unknown -> emptyList()
}

private fun GetGroupedNotificationsGroupKindUnion.postUrisToParentUris(): Map<String, String> =
    when (this) {
        is GetGroupedNotificationsGroupKindUnion.SubscribedPostGroup ->
            value.items
                .mapNotNull { item -> item.parent?.let { item.post.atUri to it.atUri } }
                .toMap()
        is GetGroupedNotificationsGroupKindUnion.ReplyNotification ->
            mapOf(value.post.atUri to value.parent.atUri)
        is GetGroupedNotificationsGroupKindUnion.QuoteNotification ->
            value.parent?.let { mapOf(value.post.atUri to it.atUri) }.orEmpty()
        is GetGroupedNotificationsGroupKindUnion.MentionNotification ->
            value.parent?.let { mapOf(value.post.atUri to it.atUri) }.orEmpty()
        else -> emptyMap()
    }
