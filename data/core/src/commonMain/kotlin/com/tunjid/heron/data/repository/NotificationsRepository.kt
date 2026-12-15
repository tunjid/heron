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

package com.tunjid.heron.data.repository

import app.bsky.feed.GeneratorView
import app.bsky.feed.GetFeedGeneratorsQueryParams
import app.bsky.feed.GetFeedGeneratorsResponse
import app.bsky.feed.GetPostsQueryParams
import app.bsky.feed.GetPostsResponse
import app.bsky.feed.PostView
import app.bsky.notification.FilterablePreference
import app.bsky.notification.FilterablePreferenceInclude
import app.bsky.notification.GetGroupedNotificationsFeed
import app.bsky.notification.GetGroupedNotificationsQueryParams
import app.bsky.notification.GetGroupedNotificationsResponse
import app.bsky.notification.GetUnreadCountQueryParams
import app.bsky.notification.ListNotificationsNotification
import app.bsky.notification.ListNotificationsQueryParams
import app.bsky.notification.ListNotificationsResponse
import app.bsky.notification.Preference
import app.bsky.notification.PutPreferencesV2Request
import app.bsky.notification.UpdateSeenRequest
import com.tunjid.heron.data.core.models.Block
import com.tunjid.heron.data.core.models.Cursor
import com.tunjid.heron.data.core.models.CursorList
import com.tunjid.heron.data.core.models.CursorQuery
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.FeedList
import com.tunjid.heron.data.core.models.Follow
import com.tunjid.heron.data.core.models.Labeler
import com.tunjid.heron.data.core.models.Like
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.ListMember
import com.tunjid.heron.data.core.models.Notification
import com.tunjid.heron.data.core.models.NotificationGroup
import com.tunjid.heron.data.core.models.NotificationPreferences
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Repost
import com.tunjid.heron.data.core.models.RockskyAlbum
import com.tunjid.heron.data.core.models.RockskyArtist
import com.tunjid.heron.data.core.models.RockskyScrobble
import com.tunjid.heron.data.core.models.RockskyTrack
import com.tunjid.heron.data.core.models.Rsvp
import com.tunjid.heron.data.core.models.StandardDocument
import com.tunjid.heron.data.core.models.StandardPublication
import com.tunjid.heron.data.core.models.StandardRecommendation
import com.tunjid.heron.data.core.models.StandardSubscription
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.models.isFollowing
import com.tunjid.heron.data.core.models.isRestricted
import com.tunjid.heron.data.core.models.offset
import com.tunjid.heron.data.core.models.primaryEmbeddedRecord
import com.tunjid.heron.data.core.models.shouldShowNotification
import com.tunjid.heron.data.core.models.value
import com.tunjid.heron.data.core.types.EmbeddableRecordUri
import com.tunjid.heron.data.core.types.FeedGeneratorUri
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.MutedThreadException
import com.tunjid.heron.data.core.types.NotificationFilteredOutException
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.core.types.RestrictedProfileException
import com.tunjid.heron.data.core.types.UnknownNotificationException
import com.tunjid.heron.data.core.types.asRecordUriOrNull
import com.tunjid.heron.data.core.types.profileId
import com.tunjid.heron.data.core.utilities.Outcome
import com.tunjid.heron.data.database.daos.FeedGeneratorDao
import com.tunjid.heron.data.database.daos.NotificationsDao
import com.tunjid.heron.data.database.daos.PostDao
import com.tunjid.heron.data.database.daos.ProfileDao
import com.tunjid.heron.data.database.entities.NotificationGroupRecordEntity
import com.tunjid.heron.data.database.entities.PopulatedNotificationEntity
import com.tunjid.heron.data.database.entities.asExternalModel
import com.tunjid.heron.data.database.entities.asExternalModelWithViewerState
import com.tunjid.heron.data.database.entities.ownedRecords
import com.tunjid.heron.data.database.entities.profile.asExternalModel
import com.tunjid.heron.data.di.AppMainScope
import com.tunjid.heron.data.di.IODispatcher
import com.tunjid.heron.data.lexicons.BlueskyApi
import com.tunjid.heron.data.network.NetworkService
import com.tunjid.heron.data.utilities.Collections
import com.tunjid.heron.data.utilities.asGenericId
import com.tunjid.heron.data.utilities.asGenericUri
import com.tunjid.heron.data.utilities.cursorQueryRefreshTracker.CursorQueryRefreshTracker
import com.tunjid.heron.data.utilities.cursorQueryRefreshTracker.groupedNotificationsIdentity
import com.tunjid.heron.data.utilities.distinctUntilChangedFlatMapLatest
import com.tunjid.heron.data.utilities.distinctUntilChangedMap
import com.tunjid.heron.data.utilities.mapCatchingUnlessCancelled
import com.tunjid.heron.data.utilities.mapToResult
import com.tunjid.heron.data.utilities.multipleEntitysaver.MultipleEntitySaverProvider
import com.tunjid.heron.data.utilities.multipleEntitysaver.add
import com.tunjid.heron.data.utilities.multipleEntitysaver.associatedFeedGeneratorUri
import com.tunjid.heron.data.utilities.multipleEntitysaver.associatedPostUri
import com.tunjid.heron.data.utilities.nextCursorFlow
import com.tunjid.heron.data.utilities.preferenceupdater.NotificationPreferenceUpdater
import com.tunjid.heron.data.utilities.recordResolver.RecordResolver
import com.tunjid.heron.data.utilities.toDistinctUntilChangedFlowOrEmpty
import com.tunjid.heron.data.utilities.toOutcome
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus
import kotlinx.serialization.Serializable
import sh.christian.ozone.api.response.AtpResponse
import social.heron.notification.RegisterPushRequest

@Serializable
data class NotificationsQuery(
    override val data: CursorQuery.Data,
) : CursorQuery {
    data class Push(
        val senderId: ProfileId,
        val targetDid: ProfileId,
        val recordUri: RecordUri,
        val reason: Notification.Reason,
    )
}

@Serializable
data class GroupedNotificationsQuery(
    val feed: NotificationGroup.Feed,
    override val data: CursorQuery.Data,
) : CursorQuery

interface NotificationsRepository {
    val unreadCount: Flow<Long>

    val lastRefreshed: Flow<Instant?>

    val hasPreviouslyRequestedNotificationPermissions: Flow<Boolean>

    fun unreadNotifications(
        after: Instant,
    ): Flow<List<Notification>>

    fun notifications(
        query: NotificationsQuery,
        cursor: Cursor,
    ): Flow<CursorList<Notification>>

    fun groupedNotifications(
        query: GroupedNotificationsQuery,
        cursor: Cursor,
    ): Flow<CursorList<NotificationGroup>>

    suspend fun resolvePushNotification(
        query: NotificationsQuery.Push,
    ): Result<Notification>

    suspend fun markRead(at: Instant)

    suspend fun registerPushNotificationToken(
        token: String,
    ): Outcome

    suspend fun updateNotificationPreferences(
        updates: List<NotificationPreferences.Update>,
    ): Outcome

    suspend fun markNotificationPermissionsRequested(): Outcome
}

@Inject
internal class OfflineNotificationsRepository(
    @AppMainScope
    appMainScope: CoroutineScope,
    @param:IODispatcher
    private val ioDispatcher: CoroutineDispatcher,
    private val postDao: PostDao,
    private val profileDao: ProfileDao,
    private val feedGeneratorDao: FeedGeneratorDao,
    private val notificationsDao: NotificationsDao,
    private val multipleEntitySaverProvider: MultipleEntitySaverProvider,
    private val recordResolver: RecordResolver,
    private val networkService: NetworkService,
    private val savedStateDataSource: SavedStateDataSource,
    private val notificationPreferenceUpdater: NotificationPreferenceUpdater,
    private val cursorQueryRefreshTracker: CursorQueryRefreshTracker,
) : NotificationsRepository {

    override val unreadCount: Flow<Long> =
        savedStateDataSource.singleAuthorizedSessionFlow {
            flow {
                while (true) {
                    val unreadCount = networkService.runCatchingWithMonitoredNetworkRetry {
                        getUnreadCount(
                            params = GetUnreadCountQueryParams(),
                        )
                    }
                        .getOrNull()?.count ?: 0
                    emit(unreadCount)
                    delay(30.seconds)
                }
            }
        }
            // Reset to zero when there is no signed in user.
            .map { it ?: 0 }
            .stateIn(
                scope = appMainScope + ioDispatcher,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = 0,
            )

    override val hasPreviouslyRequestedNotificationPermissions: Flow<Boolean> =
        savedStateDataSource.savedState
            .map { it.signedInProfileNotifications()?.hasPreviouslyRequestedPermissions ?: false }
            .distinctUntilChanged()

    override val lastRefreshed: Flow<Instant?> = savedStateDataSource.savedState
        .map { it.signedInProfileNotifications()?.lastRefreshed }
        .distinctUntilChanged()

    override fun unreadNotifications(
        after: Instant,
    ): Flow<List<Notification>> =
        savedStateDataSource.singleAuthorizedSessionFlow { signedInProfileId ->
            notificationsDao.unreadNotifications(
                ownerId = signedInProfileId.id,
                after = after,
            )
                .distinctUntilChanged()
                .flatMapLatest { populatedNotificationEntities ->
                    asExternalModel(
                        signedInProfileId = signedInProfileId,
                        populatedNotificationEntities = populatedNotificationEntities
                            .distinctBy(PopulatedNotificationEntity::dedupeNotificationKey),
                    )
                }
        }
            .filterNotNull()
            .flowOn(ioDispatcher)

    override fun notifications(
        query: NotificationsQuery,
        cursor: Cursor,
    ): Flow<CursorList<Notification>> =
        savedStateDataSource.singleAuthorizedSessionFlow { signedInProfileId ->
            observeAndRefreshNotifications(
                query = query,
                nextCursorFlow = networkService.nextCursorFlow(
                    currentCursor = cursor,
                    currentRequestWithNextCursor = {
                        notificationsWithAssociatedRecords(
                            queryParams = ListNotificationsQueryParams(
                                limit = query.data.limit,
                                cursor = cursor.value,
                            ),
                        )
                    },
                    nextCursor = {
                        response.cursor
                    },
                    onResponse = {
                        multipleEntitySaverProvider.saveInTransaction {
                            if (query.data.page == 0) {
                                notificationsDao.deleteAllNotifications()
                            }
                            add(
                                viewingProfileId = signedInProfileId,
                                listNotificationsNotification = response.notifications,
                                associatedPosts = posts,
                                associatedFeedGenerators = feedGenerators,
                            )
                        }
                        if (query.data.page == 0) {
                            savedStateDataSource.updateSignedInUserNotifications {
                                copy(lastRefreshed = query.data.cursorAnchor)
                            }
                        }
                    },
                ),
            )
                .distinctUntilChanged()
        }
            .filterNotNull()
            .flowOn(ioDispatcher)

    override fun groupedNotifications(
        query: GroupedNotificationsQuery,
        cursor: Cursor,
    ): Flow<CursorList<NotificationGroup>> =
        savedStateDataSource.singleAuthorizedSessionFlow { signedInProfileId ->
            combine(
                observeGroupedNotifications(
                    signedInProfileId = signedInProfileId,
                    query = query,
                ),
                networkService.nextCursorFlow(
                    currentCursor = cursor,
                    currentRequestWithNextCursor = {
                        getGroupedNotifications(
                            params = GetGroupedNotificationsQueryParams(
                                feed = query.feed.networkFeed(),
                                limit = query.data.limit.coerceAtMost(MaxGroupsPerQuery),
                                cursor = cursor.value,
                            ),
                        )
                    },
                    nextCursor = GetGroupedNotificationsResponse::cursor,
                    onResponse = {
                        val shouldRefresh = cursorQueryRefreshTracker
                            .isFirstPageForDifferentAnchor(
                                query = query,
                                identity = {
                                    query.groupedNotificationsIdentity(
                                        ownerId = signedInProfileId,
                                    )
                                },
                            )
                        multipleEntitySaverProvider.saveInTransaction {
                            // Groups aren't stable across fetches; delete ranges when new
                            // data comes in
                            when {
                                shouldRefresh -> notificationsDao.deleteNotificationGroups(
                                    ownerId = signedInProfileId.id,
                                    feed = query.feed.name,
                                )
                                else -> notificationsDao.deleteNotificationGroupsBetween(
                                    ownerId = signedInProfileId.id,
                                    feed = query.feed.name,
                                    onOrAfter = this@nextCursorFlow.cursor
                                        ?.let(Instant::parse)
                                        ?: Instant.DISTANT_PAST,
                                    before = cursor.value
                                        ?.let(Instant::parse)
                                        ?: Instant.DISTANT_FUTURE,
                                )
                            }
                            add(
                                viewingProfileId = signedInProfileId,
                                feed = query.feed,
                                response = this@nextCursorFlow,
                            )
                        }
                    },
                ),
                ::CursorList,
            )
                .distinctUntilChanged()
        }
            .filterNotNull()
            .flowOn(ioDispatcher)

    override suspend fun markRead(at: Instant) {
        val lastReadAt = savedStateDataSource.savedState
            .value
            .signedInProfileNotifications()
            ?.lastRead
        if (lastReadAt != null && lastReadAt > at) return

        val isSuccess = networkService.runCatchingWithMonitoredNetworkRetry {
            updateSeen(
                // Add 1 millisecond to the request to be past the time on the backend
                request = UpdateSeenRequest(at + 1.milliseconds),
            )
        }.isSuccess
        if (isSuccess) savedStateDataSource.updateSignedInUserNotifications {
            // Try to always make this increment
            copy(
                lastRead = maxOf(
                    a = lastRead ?: Instant.DISTANT_PAST,
                    b = at,
                ),
            )
        }
    }

    override suspend fun registerPushNotificationToken(
        token: String,
    ) = savedStateDataSource.inCurrentProfileSession { signedProfileId ->
        if (signedProfileId == null) return@inCurrentProfileSession expiredSessionOutcome()

        networkService.runCatchingWithMonitoredNetworkRetry {
            registerPush(
                RegisterPushRequest(
                    did = signedProfileId.id,
                    token = token,
                ),
            )
        }.toOutcome()
    } ?: expiredSessionOutcome()

    override suspend fun updateNotificationPreferences(
        updates: List<NotificationPreferences.Update>,
    ): Outcome = savedStateDataSource.inCurrentProfileSession { signedInProfileId ->
        if (signedInProfileId == null) return@inCurrentProfileSession expiredSessionOutcome()

        networkService.runCatchingWithMonitoredNetworkRetry {
            getPreferencesForAppBskyNotification()
        }.mapToResult { response ->
            val updateRequest = updates.fold(
                initial = PutPreferencesV2Request(
                    follow = response.preferences.follow,
                    like = response.preferences.like,
                    likeViaRepost = response.preferences.likeViaRepost,
                    mention = response.preferences.mention,
                    quote = response.preferences.quote,
                    reply = response.preferences.reply,
                    repost = response.preferences.repost,
                    repostViaRepost = response.preferences.repostViaRepost,
                    starterpackJoined = response.preferences.starterpackJoined,
                    subscribedPost = response.preferences.subscribedPost,
                    unverified = response.preferences.unverified,
                    verified = response.preferences.verified,
                    chat = response.preferences.chat,
                ),
            ) { currentPrefs, update ->
                when (val includeValue = update.include) {
                    null -> {
                        val simplePref = Preference(
                            list = update.list,
                            push = update.push,
                        )
                        when (update.reason) {
                            Notification.Reason.JoinedStarterPack -> currentPrefs.copy(
                                starterpackJoined = simplePref,
                            )
                            Notification.Reason.SubscribedPost -> currentPrefs.copy(subscribedPost = simplePref)
                            Notification.Reason.Unverified -> currentPrefs.copy(unverified = simplePref)
                            Notification.Reason.Verified -> currentPrefs.copy(verified = simplePref)
                            else -> currentPrefs
                        }
                    }

                    else -> {
                        val filterablePreference = FilterablePreference(
                            include = FilterablePreferenceInclude.safeValueOf(includeValue.value),
                            list = update.list,
                            push = update.push,
                        )
                        when (update.reason) {
                            Notification.Reason.Follow -> currentPrefs.copy(follow = filterablePreference)
                            Notification.Reason.Like -> currentPrefs.copy(like = filterablePreference)
                            Notification.Reason.LikeViaRepost -> currentPrefs.copy(likeViaRepost = filterablePreference)
                            Notification.Reason.Mention -> currentPrefs.copy(mention = filterablePreference)
                            Notification.Reason.Quote -> currentPrefs.copy(quote = filterablePreference)
                            Notification.Reason.Reply -> currentPrefs.copy(reply = filterablePreference)
                            Notification.Reason.Repost -> currentPrefs.copy(repost = filterablePreference)
                            Notification.Reason.RepostViaRepost -> currentPrefs.copy(repostViaRepost = filterablePreference)
                            else -> currentPrefs
                        }
                    }
                }
            }

            networkService.runCatchingWithMonitoredNetworkRetry {
                putPreferencesV2(request = updateRequest)
            }
        }.fold(
            onSuccess = { putResponse ->
                val notifications = savedStateDataSource
                    .savedState.value
                    .signedInProfileData
                    ?.notifications
                    ?: SavedState.Notifications()

                val updatedNotificationPreferences = notificationPreferenceUpdater.update(
                    notificationPreferences = putResponse.preferences,
                    notifications = notifications,
                )
                savedStateDataSource.updateSignedInUserNotifications {
                    copy(preferences = updatedNotificationPreferences.preferences)
                }
                Outcome.Success
            },
            onFailure = Outcome::Failure,
        )
    } ?: expiredSessionOutcome()

    override suspend fun resolvePushNotification(
        query: NotificationsQuery.Push,
    ): Result<Notification> =
        // Push notifications can be received for any profile that has been signed in
        savedStateDataSource.inProfileSession(query.targetDid) { signedInProfileId ->
            recordResolver.resolve(query.recordUri)
                .mapCatchingUnlessCancelled { resolvedRecord ->
                    val authorEntity = profileDao.profiles(
                        signedInProfiledId = signedInProfileId.id,
                        ids = listOf(query.senderId),
                    )
                        .first { it.isNotEmpty() }
                        .first()

                    val now = Clock.System.now()

                    // Check if the author of the notification is restricted
                    val viewerState = authorEntity.relationship?.asExternalModel()
                    if (viewerState?.isRestricted == true) {
                        throw RestrictedProfileException(
                            profileId = authorEntity.entity.did,
                            profileViewerState = viewerState,
                        )
                    }

                    val notification = when (resolvedRecord) {
                        // These don't have notification generation logic yet
                        is FeedGenerator,
                        is FeedList,
                        is Labeler,
                        is ListMember,
                        is StarterPack,
                        is Block,
                        is StandardPublication,
                        is StandardSubscription,
                        is StandardRecommendation,
                        is Event,
                        is Rsvp,
                        is RockskyAlbum,
                        is RockskyArtist,
                        is RockskyScrobble,
                        is RockskyTrack,
                        -> throw UnknownNotificationException(query.recordUri)

                        is StandardDocument -> Notification.DocumentPublished(
                            uri = resolvedRecord.uri.asGenericUri(),
                            cid = resolvedRecord.cid?.asGenericId()
                                ?: Collections.stubbedId(::GenericId),
                            author = authorEntity.asExternalModel(),
                            reasonSubject = null,
                            isRead = false,
                            indexedAt = now,
                            viewerState = viewerState,
                            associatedDocument = resolvedRecord,
                        )
                        // Reply, mention or Quote
                        is Post -> when {
                            resolvedRecord.viewerStats?.threadMuted == true ->
                                throw MutedThreadException(resolvedRecord.uri)

                            resolvedRecord.isReply(signedInProfileId) ->
                                Notification.RepliedTo(
                                    uri = resolvedRecord.uri.asGenericUri(),
                                    cid = resolvedRecord.cid.asGenericId(),
                                    author = authorEntity.asExternalModel(),
                                    reasonSubject = null,
                                    isRead = false,
                                    indexedAt = now,
                                    associatedPost = resolvedRecord,
                                    viewerState = viewerState,
                                )
                            resolvedRecord.isQuote(signedInProfileId) ->
                                Notification.Quoted(
                                    uri = resolvedRecord.uri.asGenericUri(),
                                    cid = resolvedRecord.cid.asGenericId(),
                                    author = authorEntity.asExternalModel(),
                                    reasonSubject = null,
                                    isRead = false,
                                    indexedAt = now,
                                    associatedPost = resolvedRecord,
                                    viewerState = viewerState,
                                )
                            resolvedRecord.isMention(signedInProfileId) ->
                                Notification.Mentioned(
                                    uri = resolvedRecord.uri.asGenericUri(),
                                    cid = resolvedRecord.cid.asGenericId(),
                                    author = authorEntity.asExternalModel(),
                                    reasonSubject = null,
                                    isRead = false,
                                    indexedAt = now,
                                    associatedPost = resolvedRecord,
                                    viewerState = viewerState,
                                )
                            else -> throw UnknownNotificationException(query.recordUri)
                        }
                        // Follow
                        is Follow ->
                            Notification.Followed(
                                uri = resolvedRecord.uri.asGenericUri(),
                                cid = resolvedRecord.cid.asGenericId(),
                                author = authorEntity.asExternalModel(),
                                reasonSubject = null,
                                isRead = false,
                                indexedAt = now,
                                viewerState = viewerState,
                            )
                        // Like or Like via repost
                        is Like -> when (resolvedRecord.post.viewerStats?.threadMuted) {
                            true -> throw MutedThreadException(resolvedRecord.post.uri)
                            else -> when (query.reason) {
                                Notification.Reason.LikeViaRepost ->
                                    Notification.Liked.Repost(
                                        uri = resolvedRecord.uri.asGenericUri(),
                                        cid = resolvedRecord.cid.asGenericId(),
                                        author = authorEntity.asExternalModel(),
                                        reasonSubject = null,
                                        isRead = false,
                                        indexedAt = now,
                                        associatedPost = resolvedRecord.post,
                                        viewerState = viewerState,
                                    )

                                Notification.Reason.Like ->
                                    Notification.Liked.Post(
                                        uri = resolvedRecord.uri.asGenericUri(),
                                        cid = resolvedRecord.cid.asGenericId(),
                                        author = authorEntity.asExternalModel(),
                                        reasonSubject = null,
                                        isRead = false,
                                        indexedAt = now,
                                        associatedPost = resolvedRecord.post,
                                        viewerState = viewerState,
                                    )

                                else -> throw UnknownNotificationException(query.recordUri)
                            }
                        }

                        is Repost -> when (resolvedRecord.post.viewerStats?.threadMuted) {
                            true -> throw MutedThreadException(resolvedRecord.post.uri)
                            else -> when (query.reason) {
                                Notification.Reason.RepostViaRepost ->
                                    Notification.Reposted.Repost(
                                        uri = resolvedRecord.uri.asGenericUri(),
                                        cid = resolvedRecord.cid.asGenericId(),
                                        author = authorEntity.asExternalModel(),
                                        reasonSubject = null,
                                        isRead = false,
                                        indexedAt = now,
                                        associatedPost = resolvedRecord.post,
                                        viewerState = viewerState,
                                    )

                                Notification.Reason.Repost ->
                                    Notification.Reposted.Post(
                                        uri = resolvedRecord.uri.asGenericUri(),
                                        cid = resolvedRecord.cid.asGenericId(),
                                        author = authorEntity.asExternalModel(),
                                        reasonSubject = null,
                                        isRead = false,
                                        indexedAt = now,
                                        associatedPost = resolvedRecord.post,
                                        viewerState = viewerState,
                                    )

                                else -> throw UnknownNotificationException(query.recordUri)
                            }
                        }
                    }

                    val notificationPreferences = profileData.notifications
                        .preferences
                        ?: NotificationPreferences.Default

                    val isAuthorFollowed = viewerState?.isFollowing == true

                    val allowed = notificationPreferences.shouldShowNotification(
                        reason = query.reason,
                        isAuthorFollowed = isAuthorFollowed,
                    )

                    if (!allowed) {
                        throw NotificationFilteredOutException(query.reason)
                    }

                    notification
                }
        } ?: expiredSessionResult()

    override suspend fun markNotificationPermissionsRequested(): Outcome =
        savedStateDataSource.inCurrentProfileSession { signedInProfileId ->
            if (signedInProfileId == null) return@inCurrentProfileSession expiredSessionOutcome()
            savedStateDataSource.updateSignedInUserNotifications {
                copy(hasPreviouslyRequestedPermissions = true)
            }
            Outcome.Success
        } ?: expiredSessionOutcome()

    private fun observeAndRefreshNotifications(
        query: NotificationsQuery,
        nextCursorFlow: Flow<Cursor>,
    ): Flow<CursorList<Notification>> =
        combine(
            observeNotifications(query),
            nextCursorFlow,
            ::CursorList,
        )

    private fun observeNotifications(
        query: NotificationsQuery,
    ): Flow<List<Notification>> =
        savedStateDataSource.singleAuthorizedSessionFlow { signedInProfileId ->
            notificationsDao.notifications(
                ownerId = signedInProfileId.id,
                before = query.data.cursorAnchor,
                offset = query.data.offset,
                limit = query.data.limit,
            )
                .distinctUntilChangedFlatMapLatest { populatedNotificationEntities ->
                    asExternalModel(
                        signedInProfileId = signedInProfileId,
                        populatedNotificationEntities = populatedNotificationEntities,
                    )
                }
        }
            .filterNotNull()

    private fun observeGroupedNotifications(
        signedInProfileId: ProfileId,
        query: GroupedNotificationsQuery,
    ): Flow<List<NotificationGroup>> = notificationsDao.notificationGroups(
        ownerId = signedInProfileId.id,
        feed = query.feed.name,
        limit = query.data.limit,
        offset = query.data.offset,
    )
        .distinctUntilChangedFlatMapLatest { populatedGroupEntities ->
            val profileIds = mutableSetOf<ProfileId>()
            val recordUris = mutableSetOf<EmbeddableRecordUri>()
            populatedGroupEntities.forEach { populatedGroupEntity ->
                populatedGroupEntity.ownedRecords.forEach { recordEntity ->
                    recordEntity.profileIdOrNull()
                        ?.let(profileIds::add)
                        ?: recordEntity.embeddableRecordUriOrNull()
                            ?.let(recordUris::add)

                    recordEntity.parentPostUriOrNull()
                        ?.let(recordUris::add)
                }
            }
            combine(
                profileIds.toDistinctUntilChangedFlowOrEmpty { ids ->
                    profileDao.profiles(
                        signedInProfiledId = signedInProfileId.id,
                        ids = ids,
                    )
                },
                recordResolver.embeddableRecords(
                    uris = recordUris,
                    viewingProfileId = signedInProfileId,
                ),
                ::Pair,
            ).distinctUntilChangedMap { (populatedProfileEntities, records) ->
                val profiles = populatedProfileEntities.map {
                    it.asExternalModelWithViewerState()
                }
                populatedGroupEntities.mapNotNull { populatedGroupEntity ->
                    populatedGroupEntity.asExternalModel(
                        profiles = profiles,
                        records = records,
                    )
                }
            }
        }

    private fun asExternalModel(
        signedInProfileId: ProfileId,
        populatedNotificationEntities: List<PopulatedNotificationEntity>,
    ) = combine(
        postDao.posts(
            viewingProfileId = signedInProfileId.id,
            postUris = populatedNotificationEntities
                .flatMapTo(mutableSetOf()) {
                    listOfNotNull(
                        it.entity.associatedPostUri,
                        it.postPostEntity?.embeddedPostUri,
                    )
                },
        ),
        feedGeneratorDao.feedGenerators(
            feedUris = populatedNotificationEntities
                .mapNotNullTo(
                    destination = mutableSetOf(),
                    transform = PopulatedNotificationEntity::associatedFeedGeneratorUri,
                ),
        ),
        ::Pair,
    ).distinctUntilChangedMap { (posts, feedGenerators) ->
        val urisToPosts = posts.associateBy { it.entity.uri }
        val urisToFeedGenerators = feedGenerators.associateBy { it.entity.uri }
        populatedNotificationEntities.map {
            it.asExternalModel(
                associatedPost = it.entity.associatedPostUri
                    ?.let(urisToPosts::get)
                    ?.asExternalModel(
                        embeddedRecords = listOfNotNull(
                            it.postPostEntity
                                ?.embeddedPostUri
                                ?.let(urisToPosts::get)
                                ?.asExternalModel(emptyList()),
                        ),
                    ),
                associatedFeedGenerator = it.associatedFeedGeneratorUri()
                    ?.let(urisToFeedGenerators::get)
                    ?.asExternalModel(),
            )
        }
    }
}

private class NotificationsWithAssociatedRecords(
    val response: ListNotificationsResponse,
    val posts: List<PostView>,
    val feedGenerators: List<GeneratorView>,
)

private suspend fun BlueskyApi.notificationsWithAssociatedRecords(
    queryParams: ListNotificationsQueryParams,
): AtpResponse<NotificationsWithAssociatedRecords> =
    listNotifications(queryParams)
        .map { response ->
            coroutineScope {
                val chunkedPostViews = response.notifications
                    .mapNotNullTo(
                        destination = mutableSetOf(),
                        transform = ListNotificationsNotification::associatedPostUri,
                    )
                    .chunked(MaxPostsFetchedPerQuery)
                    .map { postUris ->
                        // For every notification with an associated post, the associated post
                        // must be fetched.
                        async {
                            getPosts(GetPostsQueryParams(uris = postUris))
                                .map(GetPostsResponse::posts)
                                // Successful response are required.
                                .requireResponse()
                        }
                    }
                val chunkedFeedGeneratorViews = response.notifications
                    .mapNotNullTo(
                        destination = mutableSetOf(),
                        transform = ListNotificationsNotification::associatedFeedGeneratorUri,
                    )
                    .chunked(MaxFeedGeneratorsFetchedPerQuery)
                    .map { feedUris ->
                        async {
                            getFeedGenerators(GetFeedGeneratorsQueryParams(feeds = feedUris))
                                .map(GetFeedGeneratorsResponse::feeds)
                                // Successful response are required.
                                .requireResponse()
                        }
                    }

                NotificationsWithAssociatedRecords(
                    response = response,
                    posts = chunkedPostViews.awaitAll().flatten(),
                    feedGenerators = chunkedFeedGeneratorViews.awaitAll().flatten(),
                )
            }
        }

private fun Post.isReply(
    signedInProfileId: ProfileId?,
) = record
    ?.replyRef
    ?.parentUri
    ?.profileId() == signedInProfileId

private fun Post.isQuote(
    signedInProfileId: ProfileId?,
): Boolean {
    val records = embeddedRecords.ifEmpty { listOfNotNull(primaryEmbeddedRecord) }
    return records.any { it is Post && it.author.did == signedInProfileId }
}

private fun Post.isMention(
    signedInProfileId: ProfileId?,
): Boolean {
    val links = record?.links ?: return false
    return links.any { link ->
        val target = link.target
        target is LinkTarget.UserDidMention && target.did == signedInProfileId
    }
}

private fun PopulatedNotificationEntity.associatedFeedGeneratorUri(): FeedGeneratorUri? =
    when (entity.reason) {
        Notification.Reason.Like -> entity.reasonSubject?.uri?.asRecordUriOrNull() as? FeedGeneratorUri
        else -> null
    }

private fun PopulatedNotificationEntity.dedupeNotificationKey() =
    "${entity.authorId}-${entity.reason.name}-${entity.associatedPostUri?.uri}"

private fun SavedState.signedInProfileNotifications() =
    signedInProfileData
        ?.notifications

private fun NotificationGroupRecordEntity.profileIdOrNull(): ProfileId? =
    recordUri.uri
        .takeIf { it.startsWith(DidPrefix) }
        ?.let(::ProfileId)

private fun NotificationGroupRecordEntity.embeddableRecordUriOrNull(): EmbeddableRecordUri? =
    recordUri.asRecordUriOrNull() as? EmbeddableRecordUri

private fun NotificationGroupRecordEntity.parentPostUriOrNull(): PostUri? =
    parentUri?.asRecordUriOrNull() as? PostUri

private fun NotificationGroup.Feed.networkFeed(): GetGroupedNotificationsFeed = when (this) {
    NotificationGroup.Feed.All -> GetGroupedNotificationsFeed.All
    NotificationGroup.Feed.PeopleIFollow -> GetGroupedNotificationsFeed.PeopleIFollow
    NotificationGroup.Feed.Conversations -> GetGroupedNotificationsFeed.Conversations
    NotificationGroup.Feed.Followers -> GetGroupedNotificationsFeed.Followers
    NotificationGroup.Feed.Activity -> GetGroupedNotificationsFeed.Activity
}

private const val DidPrefix = "did:"

private const val MaxGroupsPerQuery = 50L
private const val MaxPostsFetchedPerQuery = 25
private const val MaxFeedGeneratorsFetchedPerQuery = 25
