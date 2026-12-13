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

package com.tunjid.heron.notifications

import androidx.compose.runtime.Stable
import com.tunjid.heron.data.core.models.CursorQuery
import com.tunjid.heron.data.core.models.Notification
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Preferences
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.associatedPostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.repository.NotificationsQuery
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.tiling.tiledItems
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.text.Memo
import com.tunjid.mutator.coroutines.ActionSuspendingStateMutator
import com.tunjid.snapshottable.SnapshotSpec
import com.tunjid.snapshottable.Snapshottable
import com.tunjid.tiler.buildTiledList
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Stable
@Snapshottable
interface State {

    @Serializable
    @SnapshotSpec
    data class Immutable(
        val currentTabKey: String? = null,
        @Transient
        val preferences: Preferences = Preferences.EmptyPreferences,
        @Transient
        val signedInProfile: Profile? = null,
        @Transient
        val canAnimateRequestPermissionsButton: Boolean = false,
        @Transient
        val notificationStateHolders: List<NotificationsScreenStateHolders> = emptyList(),
        @Transient
        val messages: List<Memo> = emptyList(),
    ) : State

    companion object {
        operator fun invoke(): Immutable = Immutable()
    }
}

@Stable
@Snapshottable
interface AggregatedNotificationItemState : TilingState<NotificationsQuery, Notification> {

    @SnapshotSpec
    data class Immutable(
        val lastRefreshed: Instant? = null,
        @Transient
        override val tilingData: TilingState.Data<NotificationsQuery, Notification> = TilingState.Data(
            currentQuery = NotificationsQuery(
                data = CursorQuery.Data(
                    page = 0,
                    cursorAnchor = Clock.System.now(),
                    limit = 18,
                ),
            ),
        ),
    ) : AggregatedNotificationItemState
}

internal typealias AggregatedNotificationsStateHolder =
    ActionSuspendingStateMutator<TilingState.Action, AggregatedNotificationItemState>

@Stable
sealed interface NotificationsScreenStateHolders {
    val key: String

    @Stable
    class Aggregated(
        val mutator: AggregatedNotificationsStateHolder,
    ) : NotificationsScreenStateHolders,
        AggregatedNotificationsStateHolder by mutator {
        override val key: String
            get() = "aggregated"
    }
}

fun AggregatedNotificationItemState.aggregateNotifications() = buildTiledList<NotificationsQuery, NotificationItem.Aggregated> {
    tiledItems.forEachIndexed { index, notification ->
        when {
            isNotEmpty() && last().canAggregate(notification) -> {
                val last = remove(lastIndex)
                add(
                    query = tiledItems.queryAt(index),
                    item = last.aggregate(notification),
                )
            }

            else -> add(
                query = tiledItems.queryAt(index),
                item = notification.singleItem(),
            )
        }
    }
}

sealed class Action(val key: String) {

    data class SetCurrentTab(
        val tabKey: String,
    ) : Action(key = "SetCurrentTab")

    data object RefreshCurrentTab : Action(key = "RefreshCurrentTab")

    data class BlockAccount(
        val signedInProfileId: ProfileId,
        val profileId: ProfileId,
    ) : Action(key = "BlockAccount")

    data class MuteAccount(
        val signedInProfileId: ProfileId,
        val profileId: ProfileId,
    ) : Action(key = "MuteAccount")

    data class DeleteRecord(
        val recordUri: RecordUri,
    ) : Action(key = "DeleteRecord")

    data class SnackbarDismissed(
        val message: Memo,
    ) : Action(key = "SnackbarDismissed")

    data class MarkNotificationsRead(
        val at: Instant,
    ) : Action(key = "markNotificationsRead")
    sealed class Navigate :
        Action(key = "Navigate"),
        NavigationAction {

        data object Home : Navigate(), NavigationAction by NavigationAction.Home

        data class To(
            val delegate: NavigationAction.Destination,
        ) : Navigate(),
            NavigationAction by delegate
    }
}

private fun NotificationItem.Aggregated.canAggregate(
    other: Notification,
): Boolean {
    val notification = notification
    return when {
        notification::class != other::class -> false
        // Unknown notifications may have different reasons, show each one
        notification is Notification.Unknown -> false
        notification is Notification.LikedFeedGenerator && other is Notification.LikedFeedGenerator ->
            notification.associatedFeedGenerator.uri == other.associatedFeedGenerator.uri
        notification.associatedPostUri == null && other.associatedPostUri == null -> true
        else -> notification.associatedPostUri == other.associatedPostUri
    }
}

private fun Notification.singleItem(): NotificationItem.Aggregated = when (this) {
    is Notification.PostAssociated -> NotificationItem.Aggregated.OfPost(
        notification = this,
        isRead = isRead,
        actors = listOf(author),
    )
    else -> NotificationItem.Aggregated.Other(
        notification = this,
        isRead = isRead,
        actors = listOf(author),
    )
}

private fun NotificationItem.Aggregated.aggregate(
    other: Notification,
): NotificationItem.Aggregated = when (this) {
    is NotificationItem.Aggregated.OfPost -> copy(
        isRead = isRead && other.isRead,
        actors = actors + other.author,
    )
    is NotificationItem.Aggregated.Other -> copy(
        isRead = isRead && other.isRead,
        actors = actors + other.author,
    )
}

sealed interface NotificationItem {
    val id: String
    val isRead: Boolean
    val indexedAt: Instant

    val actors: List<Profile>
    val count: Long

    sealed interface OfPost : NotificationItem {
        val post: Post
    }

    sealed class Aggregated : NotificationItem {
        abstract val notification: Notification

        override val id: String
            get() = notification.cid.id

        override val indexedAt: Instant
            get() = notification.indexedAt

        override val count: Long
            get() = actors.size.toLong()

        data class Other(
            override val notification: Notification,
            override val isRead: Boolean,
            override val actors: List<Profile>,
        ) : Aggregated()

        data class OfPost(
            override val notification: Notification.PostAssociated,
            override val isRead: Boolean,
            override val actors: List<Profile>,
        ) : Aggregated(),
            NotificationItem.OfPost {
            override val post: Post
                get() = notification.associatedPost
        }
    }
}
