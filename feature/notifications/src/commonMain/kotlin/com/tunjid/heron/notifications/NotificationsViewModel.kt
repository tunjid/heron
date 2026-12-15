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
import androidx.lifecycle.ViewModel
import com.tunjid.heron.data.core.models.CursorQuery
import com.tunjid.heron.data.core.models.Notification
import com.tunjid.heron.data.core.models.NotificationGroup
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.repository.AuthRepository
import com.tunjid.heron.data.repository.GroupedNotificationsQuery
import com.tunjid.heron.data.repository.NotificationsRepository
import com.tunjid.heron.data.repository.UserDataRepository
import com.tunjid.heron.data.utilities.writequeue.Writable
import com.tunjid.heron.data.utilities.writequeue.WriteQueue
import com.tunjid.heron.feature.FeatureWhileSubscribed
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.tiling.launchTilingMutations
import com.tunjid.heron.tiling.mapCursorList
import com.tunjid.heron.tiling.reset
import com.tunjid.heron.tiling.withRefreshedStatus
import com.tunjid.heron.timeline.utilities.launchAndCollectEnqueueMutations
import com.tunjid.heron.ui.scaffold.navigation.NavigationMutation
import com.tunjid.heron.ui.stateproduction.RouteStateHolder
import com.tunjid.mutator.coroutines.ActionSuspendingStateMutator
import com.tunjid.mutator.coroutines.actionSuspendingStateMutator
import com.tunjid.mutator.coroutines.launchMutationsIn
import com.tunjid.mutator.coroutines.launchedCollect
import com.tunjid.tiler.distinctBy
import com.tunjid.treenav.strings.Route
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted

@Stable
internal interface NotificationsStateHolder :
    RouteStateHolder,
    ActionSuspendingStateMutator<Action, State>

@AssistedFactory
fun interface NotificationsViewModelInitializer {
    fun invoke(
        scope: CoroutineScope,
        route: Route,
    ): ActualNotificationsViewModel
}

@Stable
class ActualNotificationsViewModel(
    mutator: ActionSuspendingStateMutator<Action, State>,
    scope: CoroutineScope,
) : ViewModel(viewModelScope = scope),
    NotificationsStateHolder,
    ActionSuspendingStateMutator<Action, State> by mutator {

    @AssistedInject
    constructor(
        navActions: (NavigationMutation) -> Unit,
        writeQueue: WriteQueue,
        authRepository: AuthRepository,
        notificationsRepository: NotificationsRepository,
        userDataRepository: UserDataRepository,
        @Assisted scope: CoroutineScope,
        @Assisted route: Route,
    ) : this(
        mutator = scope.actionSuspendingStateMutator(
            state = State.Immutable(
                // Grouped tabs are the default while they're evaluated. The aggregated
                // holder comes back behind the useGroupedNotifications toggle.
                notificationStateHolders = NotificationGroup.Feed.entries.map { feed ->
                    NotificationsScreenStateHolders.Grouped(
                        feed = feed,
                        mutator = scope.groupedNotificationsStateHolder(
                            feed = feed,
                            notificationsRepository = notificationsRepository,
                        ),
                    )
                },
            ).toSnapshotMutable(),
            started = SharingStarted.WhileSubscribed(FeatureWhileSubscribed),
            producer = { state, actions ->
                launchLoadProfileMutations(
                    state = state,
                    authRepository = authRepository,
                )
                launchCanShowRequestPermissionsButtonMutations(
                    state = state,
                    notificationsRepository = notificationsRepository,
                )
                launchLoadPreferencesMutations(
                    state = state,
                    userDataRepository = userDataRepository,
                )
                actions.launchMutationsIn(
                    productionScope = this,
                    keySelector = Action::key,
                ) {
                    when (val action = type()) {
                        is Action.SetCurrentTab -> action.flow.launchSetCurrentTabMutations(
                            state = state,
                        )
                        is Action.RefreshCurrentTab -> action.flow.launchTabRefreshMutations(
                            state = state,
                        )
                        is Action.SnackbarDismissed -> action.flow.launchSnackbarDismissalMutations(state)
                        is Action.MarkNotificationsRead -> action.flow.launchMarkNotificationsReadMutations(
                            notificationsRepository = notificationsRepository,
                        )
                        is Action.Navigate -> action.flow.collect {
                            navActions(it.navigationMutation)
                        }
                        is Action.ToggleViewerState -> action.flow.launchToggleViewerStateMutations(
                            state = state,
                            writeQueue = writeQueue,
                        )
                        is Action.BlockAccount -> action.flow.launchBlockAccountMutations(
                            state = state,
                            writeQueue = writeQueue,
                        )
                        is Action.MuteAccount -> action.flow.launchMuteAccountMutations(
                            state = state,
                            writeQueue = writeQueue,
                        )
                        is Action.DeleteRecord -> action.flow.launchDeleteRecordMutations(
                            state = state,
                            writeQueue = writeQueue,
                        )
                    }
                }
            },
        ),
        scope = scope,
    )
}

context(productionScope: CoroutineScope)
private fun launchLoadProfileMutations(
    state: State.Mutable,
    authRepository: AuthRepository,
) = authRepository.signedInUser.launchedCollect {
    state.signedInProfile = it
}

context(productionScope: CoroutineScope)
private fun launchLoadPreferencesMutations(
    state: State.Mutable,
    userDataRepository: UserDataRepository,
) = userDataRepository.preferences.launchedCollect {
    state.preferences = it
}

context(productionScope: CoroutineScope)
private fun launchLastRefreshedMutations(
    state: AggregatedNotificationItemState.Mutable,
    notificationsRepository: NotificationsRepository,
) = notificationsRepository.lastRefreshed.launchedCollect { refreshedAt ->
    state.lastRefreshed = refreshedAt
    val currentStatus = state.tilingData.status
    if (currentStatus is TilingState.Status.Refreshing &&
        refreshedAt != null &&
        refreshedAt >= state.tilingData.currentQuery.data.cursorAnchor
    ) {
        state.tilingData.withRefreshedStatus()
    }
}

context(productionScope: CoroutineScope)
private fun launchCanShowRequestPermissionsButtonMutations(
    state: State.Mutable,
    notificationsRepository: NotificationsRepository,
) = notificationsRepository.hasPreviouslyRequestedNotificationPermissions
    .launchedCollect { hasPreviouslyRequestedNotificationPermissions ->
        state.canAnimateRequestPermissionsButton = !hasPreviouslyRequestedNotificationPermissions
    }

context(productionScope: CoroutineScope)
private fun Flow<Action.ToggleViewerState>.launchToggleViewerStateMutations(
    state: State.Mutable,
    writeQueue: WriteQueue,
) = launchAndCollectEnqueueMutations(
    writeQueue = writeQueue,
    toWritable = { action ->
        Writable.Connection(
            when (val following = action.following) {
                null -> Profile.Connection.Follow(
                    signedInProfileId = action.signedInProfileId,
                    profileId = action.viewedProfileId,
                    followedBy = action.followedBy,
                )
                else -> Profile.Connection.Unfollow(
                    signedInProfileId = action.signedInProfileId,
                    profileId = action.viewedProfileId,
                    followUri = following,
                    followedBy = action.followedBy,
                )
            },
        )
    },
    postEnqueue = { _, memo ->
        if (memo != null) state.messages += memo
    },
)

context(productionScope: CoroutineScope)
private fun Flow<Action.BlockAccount>.launchBlockAccountMutations(
    state: State.Mutable,
    writeQueue: WriteQueue,
) = launchAndCollectEnqueueMutations(
    writeQueue = writeQueue,
    toWritable = { action ->
        Writable.Restriction(
            Profile.Restriction.Block.Add(
                signedInProfileId = action.signedInProfileId,
                profileId = action.profileId,
            ),
        )
    },
    postEnqueue = { _, memo ->
        if (memo != null) state.messages += memo
    },
)

context(productionScope: CoroutineScope)
private fun Flow<Action.MuteAccount>.launchMuteAccountMutations(
    state: State.Mutable,
    writeQueue: WriteQueue,
) = launchAndCollectEnqueueMutations(
    writeQueue = writeQueue,
    toWritable = { action ->
        Writable.Restriction(
            Profile.Restriction.Mute.Add(
                signedInProfileId = action.signedInProfileId,
                profileId = action.profileId,
            ),
        )
    },
    postEnqueue = { _, memo ->
        if (memo != null) state.messages += memo
    },
)

context(productionScope: CoroutineScope)
private fun Flow<Action.DeleteRecord>.launchDeleteRecordMutations(
    state: State.Mutable,
    writeQueue: WriteQueue,
) = launchAndCollectEnqueueMutations(
    writeQueue = writeQueue,
    toWritable = { action ->
        Writable.RecordDeletion(
            recordUri = action.recordUri,
        )
    },
    postEnqueue = { _, memo ->
        if (memo != null) state.messages += memo
    },
)

context(productionScope: CoroutineScope)
private fun Flow<Action.SnackbarDismissed>.launchSnackbarDismissalMutations(
    state: State.Mutable,
) = launchedCollect { event ->
    state.messages -= event.message
}

context(productionScope: CoroutineScope)
private fun Flow<Action.MarkNotificationsRead>.launchMarkNotificationsReadMutations(
    notificationsRepository: NotificationsRepository,
) = launchedCollect { action ->
    notificationsRepository.markRead(action.at)
}

context(productionScope: CoroutineScope)
private fun Flow<Action.SetCurrentTab>.launchSetCurrentTabMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.currentTabKey = action.tabKey
}

private fun CoroutineScope.aggregateNotificationsStateHolder(
    notificationsRepository: NotificationsRepository,
): AggregatedNotificationsStateHolder = actionSuspendingStateMutator(
    state = AggregatedNotificationItemState.Immutable().toSnapshotMutable(),
    started = SharingStarted.WhileSubscribed(FeatureWhileSubscribed),
    producer = { state, actions ->
        launchLastRefreshedMutations(
            state = state,
            notificationsRepository = notificationsRepository,
        )
        actions.launchTilingMutations(
            // This is determined by SingleNotificationsState.lastRefreshed
            isRefreshedOnNewItems = false,
            state = state,
            updateQueryData = { copy(data = it) },
            refreshQuery = { copy(data = data.reset()) },
            cursorListLoader = notificationsRepository::notifications,
            onNewItems = { notifications ->
                notifications.distinctBy(Notification::cid)
            },
        )
    },
)

private fun CoroutineScope.groupedNotificationsStateHolder(
    feed: NotificationGroup.Feed,
    notificationsRepository: NotificationsRepository,
): GroupedNotificationsStateHolder = actionSuspendingStateMutator(
    state = GroupedNotificationsState.Immutable(
        tilingData = TilingState.Data(
            currentQuery = GroupedNotificationsQuery(
                feed = feed,
                data = CursorQuery.Data(
                    page = 0,
                    cursorAnchor = Clock.System.now(),
                    limit = 18,
                ),
            ),
        ),
    ).toSnapshotMutable(),
    started = SharingStarted.WhileSubscribed(FeatureWhileSubscribed),
    producer = { state, actions ->
        actions.launchTilingMutations(
            state = state,
            updateQueryData = { copy(data = it) },
            refreshQuery = { copy(data = data.reset()) },
            cursorListLoader = notificationsRepository::groupedNotifications
                .mapCursorList { group ->
                    group.item(
                        tabKey = feed.id,
                    )
                },
            onNewItems = { items ->
                items.distinctBy(NotificationItem.Grouped::id)
            },
        )
    },
)

context(productionScope: CoroutineScope)
private fun Flow<Action.RefreshCurrentTab>.launchTabRefreshMutations(
    state: State.Mutable,
) = launchedCollect {
    val holders = state.notificationStateHolders
    val current = holders.firstOrNull { it.key == state.currentTabKey } ?: holders.firstOrNull()
    when (current) {
        is NotificationsScreenStateHolders.Aggregated -> current.accept(TilingState.Action.Refresh)
        is NotificationsScreenStateHolders.Grouped -> current.accept(TilingState.Action.Refresh)
        null -> Unit
    }
}
