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

import androidx.compose.animation.animateBounds
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Notification
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.data.utilities.asGenericUri
import com.tunjid.heron.notifications.ui.ContactMatchRow
import com.tunjid.heron.notifications.ui.DocumentPublishedRow
import com.tunjid.heron.notifications.ui.FeedGeneratorLikeRow
import com.tunjid.heron.notifications.ui.FollowRow
import com.tunjid.heron.notifications.ui.JoinedStarterPackRow
import com.tunjid.heron.notifications.ui.LikeRow
import com.tunjid.heron.notifications.ui.MentionRow
import com.tunjid.heron.notifications.ui.ProfileVerificationRow
import com.tunjid.heron.notifications.ui.QuoteRow
import com.tunjid.heron.notifications.ui.ReplyRow
import com.tunjid.heron.notifications.ui.RepostRow
import com.tunjid.heron.notifications.ui.SubscribedRow
import com.tunjid.heron.notifications.ui.UnknownRow
import com.tunjid.heron.notifications.ui.avatarSharedElementKey
import com.tunjid.heron.notifications.ui.sharedElementPrefix
import com.tunjid.heron.sheets.postoptions.PostOption
import com.tunjid.heron.sheets.profile.ProfileRestrictionDialogState.Companion.rememberProfileRestrictionDialogState
import com.tunjid.heron.sheets.rememberMutedWordsSheetState
import com.tunjid.heron.sheets.rememberPostInteractionsSheetState
import com.tunjid.heron.sheets.rememberPostOptionsSheetState
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.tiling.isRefreshing
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.withEmbeddingPostUriPrefix
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.ui.PagerTopGapCloseEffect
import com.tunjid.heron.ui.QuickReturnTabbedLayout
import com.tunjid.heron.ui.Tab
import com.tunjid.heron.ui.Tabs
import com.tunjid.heron.ui.TabsCollapseHintEffect
import com.tunjid.heron.ui.TabsState.Companion.rememberTabsState
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.UiTokens.bottomNavAndInsetPaddingValues
import com.tunjid.heron.ui.modifiers.chipBackground
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.composePostDestination
import com.tunjid.heron.ui.scaffold.navigation.conversationDestination
import com.tunjid.heron.ui.scaffold.navigation.galleryDestination
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.navigation.recordDestination
import com.tunjid.heron.ui.scaffold.navigation.signInDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.headerBlur
import com.tunjid.heron.ui.scaffold.scaffold.paneClip
import com.tunjid.heron.ui.scaffold.scaffold.rememberTopAppBarHeaderState
import com.tunjid.heron.ui.scaffold.scaffold.renderHeaderInTransitionOverlay
import com.tunjid.heron.ui.statusAndToolbarHeight
import com.tunjid.heron.ui.tabBackground
import com.tunjid.heron.ui.tabIndex
import com.tunjid.mutator.compose.produceStateWithLifecycle
import com.tunjid.tiler.compose.PivotedTilingEffect
import heron.feature.notifications.generated.resources.Res
import heron.feature.notifications.generated.resources.all
import kotlin.time.Clock
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NotificationsScreen(
    paneScaffoldState: PaneScaffoldState,
    modifier: Modifier = Modifier,
    state: State,
    actions: (Action) -> Unit,
) {
    val postInteractionSheetState = paneScaffoldState.rememberPostInteractionsSheetState(
        sharedElementPrefix = null,
    )
    val mutedWordsSheetState = paneScaffoldState.rememberMutedWordsSheetState()

    val profileRestrictionDialogState = rememberProfileRestrictionDialogState(
        onProfileRestricted = { profileRestriction ->
            when (profileRestriction) {
                is PostOption.Moderation.BlockAccount ->
                    actions(
                        Action.BlockAccount(
                            signedInProfileId = profileRestriction.signedInProfileId,
                            profileId = profileRestriction.post.author.did,
                        ),
                    )

                is PostOption.Moderation.MuteAccount ->
                    actions(
                        Action.MuteAccount(
                            signedInProfileId = profileRestriction.signedInProfileId,
                            profileId = profileRestriction.post.author.did,
                        ),
                    )
            }
        },
    )
    val postOptionsSheetState = paneScaffoldState.rememberPostOptionsSheetState(
        onOptionClicked = { option ->
            when (option) {
                is PostOption.ShareInConversation ->
                    actions(
                        Action.Navigate.To(
                            conversationDestination(
                                id = option.conversation.id,
                                members = option.conversation.members,
                                sharedElementPrefix = option.conversation.id.id,
                                sharedUri = option.post.uri.asGenericUri(),
                                referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                            ),
                        ),
                    )

                // Notifications UI does not present thread gate options
                is PostOption.ThreadGate -> Unit

                is PostOption.Moderation.BlockAccount ->
                    profileRestrictionDialogState.show(option)

                is PostOption.Moderation.MuteAccount ->
                    profileRestrictionDialogState.show(option)

                is PostOption.Moderation.MuteWords -> mutedWordsSheetState.show()
                is PostOption.Delete -> actions(Action.DeleteRecord(option.postUri))
            }
        },
    )

    val now = remember { Clock.System.now() }
    val onAggregatedProfileClicked: (NotificationItem, Profile) -> Unit = remember {
        { item, profile ->
            actions(
                Action.Navigate.To(
                    profileDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        profile = profile,
                        avatarSharedElementKey = item.avatarSharedElementKey(profile),
                    ),
                ),
            )
        }
    }
    val signedInProfileId = state.signedInProfile?.did
    val onViewerStateClicked: (ProfileWithViewerState) -> Unit = remember(signedInProfileId) {
        { profileWithViewerState ->
            if (signedInProfileId != null) actions(
                Action.ToggleViewerState(
                    signedInProfileId = signedInProfileId,
                    viewedProfileId = profileWithViewerState.profile.did,
                    following = profileWithViewerState.viewerState?.following,
                    followedBy = profileWithViewerState.viewerState?.followedBy,
                ),
            )
        }
    }
    val onLinkTargetClicked: (NotificationItem, LinkTarget) -> Unit = remember {
        { _, linkTarget ->
            if (linkTarget is LinkTarget.Navigable) actions(
                Action.Navigate.To(
                    pathDestination(
                        path = linkTarget.path,
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                    ),
                ),
            )
        }
    }
    val onProfileClicked: (NotificationItem.OfPost, Profile) -> Unit = remember {
        { item, profile ->
            actions(
                Action.Navigate.To(
                    profileDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        profile = profile,
                        avatarSharedElementKey = item.post.avatarSharedElementKey(
                            item.sharedElementPrefix(),
                        ),
                    ),
                ),
            )
        }
    }
    val onPostClicked: (NotificationItem.OfPost) -> Unit = remember {
        { item ->
            actions(
                Action.Navigate.To(
                    recordDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        sharedElementPrefix = item.sharedElementPrefix(),
                        record = item.post,
                    ),
                ),
            )
        }
    }
    val onFeedGeneratorClicked: (FeedGenerator) -> Unit = remember {
        { feedGenerator ->
            actions(
                Action.Navigate.To(
                    recordDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        sharedElementPrefix = NotificationFeedGeneratorSharedElementPrefix,
                        record = feedGenerator,
                    ),
                ),
            )
        }
    }
    val onPostMediaClicked: (NotificationItem.OfPost, Embed.Media, Int, Post?) -> Unit = remember {
        { item, media, index, quote ->
            actions(
                Action.Navigate.To(
                    galleryDestination(
                        post = quote ?: item.post,
                        media = media,
                        startIndex = index,
                        sharedElementPrefix = item.sharedElementPrefix().withEmbeddingPostUriPrefix(
                            embeddingPostUri = item.post.uri.takeIf { quote != null },
                        ),
                    ),
                ),
            )
        }
    }
    val onEmbeddedRecordClicked: (NotificationItem.OfPost, Record, Post?) -> Unit = remember {
        { item, record, quote ->
            actions(
                Action.Navigate.To(
                    recordDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        // Records in quotes are scoped by the quoting post, then the quoted post.
                        sharedElementPrefix = item.sharedElementPrefix()
                            .withEmbeddingPostUriPrefix(
                                embeddingPostUri = item.post.uri.takeIf { quote != null },
                            )
                            .withEmbeddingPostUriPrefix(
                                embeddingPostUri = quote?.uri ?: item.post.uri,
                            ),
                        record = record,
                    ),
                ),
            )
        }
    }
    val onQuotedProfileClicked: (NotificationItem.OfPost, Post, Profile) -> Unit = remember {
        { item, quotedPost, profile ->
            actions(
                Action.Navigate.To(
                    profileDestination(
                        referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                        profile = profile,
                        avatarSharedElementKey = quotedPost.avatarSharedElementKey(
                            prefix = item.sharedElementPrefix().withEmbeddingPostUriPrefix(
                                embeddingPostUri = item.post.uri,
                            ),
                        ),
                    ),
                ),
            )
        }
    }
    val onPostInteraction: (NotificationItem.OfPost, PostAction.Options) -> Unit = remember {
        { item, options ->
            when (options) {
                is PostAction.OfInteraction -> postInteractionSheetState.onInteraction(options)
                is PostAction.OfMetadata -> Unit
                is PostAction.OfMore -> postOptionsSheetState.showOptions(options.post)
                is PostAction.OfReply -> actions(
                    Action.Navigate.To(
                        if (paneScaffoldState.isSignedOut) signInDestination()
                        else composePostDestination(
                            type = Post.Create.Reply(
                                parent = item.post,
                            ),
                            sharedElementPrefix = item.sharedElementPrefix(),
                        ),
                    ),
                )
            }
        }
    }

    val showEngagementMetrics = state.preferences.local.showPostEngagementMetrics
    val pagerState = rememberPagerState(
        initialPage = state.notificationStateHolders
            .indexOfFirst { it.key == state.currentTabKey }
            .coerceAtLeast(0),
        pageCount = state.notificationStateHolders::size,
    )

    var tabsCollapsed by rememberSaveable {
        mutableStateOf(false)
    }
    val scope = rememberCoroutineScope()

    QuickReturnTabbedLayout(
        modifier = modifier
            .fillMaxSize(),
        header = {
            val tabsBackgroundColor = MaterialTheme.colorScheme.surface
            val tabsBackgroundProgress = animateFloatAsState(if (tabsCollapsed) 0f else 1f)
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth()
                    .renderHeaderInTransitionOverlay(
                        paneScaffoldState = paneScaffoldState,
                        zIndexInOverlay = UiTokens.lowerThanAppBarSharedElementZIndex(),
                    )
                    .tabBackground(
                        color = tabsBackgroundColor,
                        progress = tabsBackgroundProgress::value,
                    ),
            ) {
                Tabs(
                    modifier = Modifier
                        .chipBackground {
                            tabsBackgroundColor
                        }
                        .animateContentSize(),
                    tabsState = rememberTabsState(
                        tabs = notificationTabs(
                            stateHolders = state.notificationStateHolders,
                        ),
                        isCollapsed = tabsCollapsed,
                        selectedTabIndex = pagerState::tabIndex,
                        onTabSelected = {
                            scope.launch {
                                pagerState.animateScrollToPage(it)
                            }
                        },
                        onTabReselected = { index ->
                            when (val stateHolder = state.notificationStateHolders.getOrNull(index)) {
                                is NotificationsScreenStateHolders.Aggregated ->
                                    stateHolder.accept(TilingState.Action.Refresh)
                                null -> Unit
                            }
                        },
                    ),
                )
            }
        },
        body = {
            HorizontalPager(
                modifier = Modifier
                    .headerBlur(
                        state = paneScaffoldState.rememberTopAppBarHeaderState(
                            topAppBarHeight = topClearance + UiTokens.tabsHeight,
                            isOffsetByScroll = true,
                        ),
                    )
                    .paneClip(),
                state = pagerState,
                key = { page -> state.notificationStateHolders[page].key },
                pageContent = { page ->
                    val isActivePage = { pagerState.currentPage == page }
                    when (val stateHolder = state.notificationStateHolders[page]) {
                        is NotificationsScreenStateHolders.Aggregated -> {
                            val tabState = stateHolder.produceStateWithLifecycle()
                            val items by rememberUpdatedState(tabState.aggregateNotifications())
                            val listState = rememberLazyListState()
                            val pullToRefreshState = rememberPullToRefreshState()

                            PullToRefreshBox(
                                modifier = Modifier
                                    .fillMaxSize(),
                                state = pullToRefreshState,
                                isRefreshing = tabState.isRefreshing,
                                onRefresh = {
                                    stateHolder.accept(TilingState.Action.Refresh)
                                },
                                indicator = {
                                    PullToRefreshDefaults.LoadingIndicator(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset {
                                                IntOffset(x = 0, y = listState.layoutInfo.beforeContentPadding)
                                            },
                                        state = pullToRefreshState,
                                        isRefreshing = tabState.isRefreshing,
                                    )
                                },
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize(),
                                    state = listState,
                                    contentPadding = bottomNavAndInsetPaddingValues(
                                        top = UiTokens.statusAndToolbarHeight + UiTokens.tabsHeight,
                                        isCompact = paneScaffoldState.prefersCompactBottomNav,
                                    ),
                                    userScrollEnabled = !paneScaffoldState.isTransitionActive,
                                ) {
                                    items(
                                        items = items,
                                        key = NotificationItem::id,
                                        itemContent = { item ->
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        MaterialTheme.colorScheme.surfaceColorAtElevation(
                                                            if (item.isRead) 0.dp else 2.dp,
                                                        ),
                                                    )
                                                    .fillMaxWidth(),
                                            ) {
                                                val itemModifier = Modifier
                                                    .padding(
                                                        horizontal = 8.dp,
                                                        vertical = 8.dp,
                                                    )
                                                    .animateBounds(
                                                        lookaheadScope = paneScaffoldState,
                                                        boundsTransform = paneScaffoldState.childBoundsTransform,
                                                    )
                                                    .animateItem()

                                                when (item) {
                                                    is NotificationItem.Aggregated.OfPost -> when (val notification = item.notification) {
                                                        is Notification.Liked -> LikeRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            viaRepost = notification is Notification.Liked.Repost,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                        )

                                                        is Notification.Mentioned -> MentionRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            showEngagementMetrics = showEngagementMetrics,
                                                            item = item,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                            onProfileClicked = onProfileClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onPostInteraction = onPostInteraction,
                                                        )

                                                        is Notification.Quoted -> QuoteRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            showEngagementMetrics = showEngagementMetrics,
                                                            item = item,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                            onProfileClicked = onProfileClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onPostInteraction = onPostInteraction,
                                                        )

                                                        is Notification.RepliedTo -> ReplyRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            showEngagementMetrics = showEngagementMetrics,
                                                            item = item,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                            onProfileClicked = onProfileClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onPostInteraction = onPostInteraction,
                                                        )

                                                        is Notification.Reposted -> RepostRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            viaRepost = notification is Notification.Reposted.Repost,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                        )

                                                        is Notification.SubscribedPost -> SubscribedRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                            onPostClicked = onPostClicked,
                                                            onPostMediaClicked = onPostMediaClicked,
                                                            onEmbeddedRecordClicked = onEmbeddedRecordClicked,
                                                            onQuotedProfileClicked = onQuotedProfileClicked,
                                                            onLinkTargetClicked = onLinkTargetClicked,
                                                        )
                                                    }
                                                    is NotificationItem.Aggregated.Other -> when (val notification = item.notification) {
                                                        is Notification.Followed -> FollowRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )

                                                        is Notification.JoinedStarterPack -> JoinedStarterPackRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )

                                                        is Notification.LikedFeedGenerator -> FeedGeneratorLikeRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            feedGenerator = notification.associatedFeedGenerator,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                            onFeedGeneratorClicked = onFeedGeneratorClicked,
                                                        )

                                                        is Notification.ContactMatch -> ContactMatchRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )

                                                        is Notification.Unknown -> UnknownRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )
                                                        is Notification.Unverified -> ProfileVerificationRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            isVerified = false,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )

                                                        is Notification.Verified -> ProfileVerificationRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            isVerified = true,
                                                            item = item,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )
                                                        is Notification.DocumentPublished -> DocumentPublishedRow(
                                                            modifier = itemModifier,
                                                            paneTransitionScope = paneScaffoldState,
                                                            now = now,
                                                            item = item,
                                                            document = notification.associatedDocument,
                                                            signedInProfileId = signedInProfileId,
                                                            onProfileClicked = onAggregatedProfileClicked,
                                                            onViewerStateClicked = onViewerStateClicked,
                                                        )
                                                        // Post associated notifications are held by NotificationItem.Single.OfPost.
                                                        is Notification.PostAssociated -> Unit
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }
                            }

                            listState.PivotedTilingEffect(
                                items = items,
                                onQueryChanged = { query ->
                                    stateHolder.accept(
                                        TilingState.Action.LoadAround(
                                            query ?: tabState.tilingData.currentQuery,
                                        ),
                                    )
                                },
                            )

                            PagerTopGapCloseEffect(
                                pagerState = pagerState,
                                firstVisibleItemIndex = listState::firstVisibleItemIndex,
                                firstVisibleItemScrollOffset = listState::firstVisibleItemScrollOffset,
                                scrollBy = listState::animateScrollBy,
                            )
                            LaunchedEffect(listState) {
                                snapshotFlow {
                                    if (!isActivePage()) return@snapshotFlow null
                                    if (listState.lastScrolledForward) return@snapshotFlow null

                                    val firstVisibleNotification = items.getOrNull(
                                        listState.firstVisibleItemIndex,
                                    ) ?: return@snapshotFlow null
                                    firstVisibleNotification.notification.indexedAt
                                }
                                    .filterNotNull()
                                    .collect {
                                        actions(Action.MarkNotificationsRead(it))
                                    }
                            }
                        }
                    }
                },
            )

            TabsCollapseHintEffect { shouldCollapse ->
                tabsCollapsed = shouldCollapse
            }
        },
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                val holder = state.notificationStateHolders.getOrNull(page) ?: return@collect
                actions(Action.SetCurrentTab(tabKey = holder.key))
            }
    }
}

@Composable
private fun notificationTabs(
    stateHolders: List<NotificationsScreenStateHolders>,
): List<Tab> {
    val all = stringResource(Res.string.all)
    return remember(
        stateHolders,
        all,
    ) {
        stateHolders.map { stateHolder ->
            Tab(
                title = when (stateHolder) {
                    is NotificationsScreenStateHolders.Aggregated -> all
                },
                id = stateHolder.key,
                hasUpdate = false,
            )
        }
    }
}

private const val NotificationFeedGeneratorSharedElementPrefix = "notification-feed-generator"
