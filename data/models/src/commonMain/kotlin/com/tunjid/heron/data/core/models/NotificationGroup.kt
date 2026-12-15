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

import com.tunjid.heron.data.core.types.GenericId
import kotlin.time.Instant
import kotlinx.serialization.Serializable

@Serializable
sealed class NotificationGroup {

    abstract val id: GenericId
    abstract val isRead: Boolean
    abstract val indexedAt: Instant
    abstract val count: Long

    data class Liked(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val viaRepost: Boolean,
        val post: Post,
        val actors: List<ProfileWithViewerState>,
    ) : NotificationGroup()

    data class Reposted(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val viaRepost: Boolean,
        val post: Post,
        val actors: List<ProfileWithViewerState>,
    ) : NotificationGroup()

    data class LikedPosts(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val viaRepost: Boolean,
        val actor: ProfileWithViewerState,
        val posts: List<Post>,
    ) : NotificationGroup()

    data class RepostedPosts(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val viaRepost: Boolean,
        val actor: ProfileWithViewerState,
        val posts: List<Post>,
    ) : NotificationGroup()

    data class LikedFeedGenerator(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val feedGenerator: FeedGenerator,
        val actors: List<ProfileWithViewerState>,
    ) : NotificationGroup()

    data class Followed(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val followers: List<ProfileWithViewerState>,
        val starterPacks: List<StarterPack>,
    ) : NotificationGroup()

    data class SubscribedPosts(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val posts: List<SubscribedPost>,
    ) : NotificationGroup() {
        data class SubscribedPost(
            val post: Post,
            val parent: Post?,
        )
    }

    data class RepliedTo(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val post: Post,
        val parent: Post?,
    ) : NotificationGroup()

    data class Quoted(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val post: Post,
        val parent: Post?,
    ) : NotificationGroup()

    data class Mentioned(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val post: Post,
        val parent: Post?,
    ) : NotificationGroup()

    data class FollowedBack(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val actor: ProfileWithViewerState,
        val starterPack: StarterPack?,
    ) : NotificationGroup()

    data class JoinedStarterPack(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val actor: ProfileWithViewerState,
        val starterPack: StarterPack,
    ) : NotificationGroup()

    data class Verified(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val actor: ProfileWithViewerState,
    ) : NotificationGroup()

    data class Unverified(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val actor: ProfileWithViewerState,
    ) : NotificationGroup()

    data class ContactMatch(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
        val actor: ProfileWithViewerState,
    ) : NotificationGroup()

    data class Unknown(
        override val id: GenericId,
        override val isRead: Boolean,
        override val indexedAt: Instant,
        override val count: Long,
    ) : NotificationGroup()

    enum class Feed(
        val id: String,
    ) {
        All("all"),
        PeopleIFollow("people-i-follow"),
        Conversations("conversations"),
        Followers("followers"),
        Activity("activity"),
    }
}
