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

package com.tunjid.heron.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.tunjid.composables.accumulatedoffsetnestedscrollconnection.AccumulatedOffsetNestedScrollConnection
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.TimelineItem
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.data.core.models.sourceId
import com.tunjid.heron.data.core.models.uri
import com.tunjid.heron.data.utilities.asGenericUri
import com.tunjid.heron.data.utilities.path
import com.tunjid.heron.home.ui.ExpandableTabsState
import com.tunjid.heron.home.ui.ExpandableTabsState.Companion.rememberExpandableTabsState
import com.tunjid.heron.home.ui.RestoreLastViewedTabEffect
import com.tunjid.heron.home.ui.TabsExpansionEffect
import com.tunjid.heron.media.video.LocalVideoPlayerController
import com.tunjid.heron.sheets.postoptions.PostOption
import com.tunjid.heron.sheets.profile.ProfileRestrictionDialogState.Companion.rememberProfileRestrictionDialogState
import com.tunjid.heron.sheets.rememberMutedWordsSheetState
import com.tunjid.heron.sheets.rememberPostInteractionsSheetState
import com.tunjid.heron.sheets.rememberPostOptionsSheetState
import com.tunjid.heron.sheets.rememberPostVersionsSheetState
import com.tunjid.heron.sheets.rememberTimelineThreadGateSheetState
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.tiling.isRefreshing
import com.tunjid.heron.tiling.tiledItems
import com.tunjid.heron.tiling.toCursors
import com.tunjid.heron.timeline.state.TimelineState
import com.tunjid.heron.timeline.state.TimelineStateHolder
import com.tunjid.heron.timeline.ui.DismissableRefreshIndicator
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.TimelineItem
import com.tunjid.heron.timeline.ui.effects.TimelineRefreshEffect
import com.tunjid.heron.timeline.ui.post.PostMetadata
import com.tunjid.heron.timeline.ui.sharedElementPrefix
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.timeline.utilities.contentType
import com.tunjid.heron.timeline.utilities.feedInteractionContext
import com.tunjid.heron.timeline.utilities.onDominantVideoChange
import com.tunjid.heron.timeline.utilities.rememberTimelineDisplayState
import com.tunjid.heron.timeline.utilities.sharedElementPrefix
import com.tunjid.heron.ui.PagerTopGapCloseEffect
import com.tunjid.heron.ui.QuickReturnTabbedLayout
import com.tunjid.heron.ui.TabsCollapseHintEffect
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.displaceVerticallyBy
import com.tunjid.heron.ui.horizontalSpace
import com.tunjid.heron.ui.modifiers.blur
import com.tunjid.heron.ui.modifiers.gridColumnCount
import com.tunjid.heron.ui.roundedMaxDelta
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.bookmarksDestination
import com.tunjid.heron.ui.scaffold.navigation.composePostDestination
import com.tunjid.heron.ui.scaffold.navigation.conversationDestination
import com.tunjid.heron.ui.scaffold.navigation.editPostDestination
import com.tunjid.heron.ui.scaffold.navigation.galleryDestination
import com.tunjid.heron.ui.scaffold.navigation.grazeEditorDestination
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.navigation.recordDestination
import com.tunjid.heron.ui.scaffold.navigation.settingsDestination
import com.tunjid.heron.ui.scaffold.navigation.signInDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.bottomNavVisibleInset
import com.tunjid.heron.ui.scaffold.scaffold.headerBlur
import com.tunjid.heron.ui.scaffold.scaffold.paneClip
import com.tunjid.heron.ui.scaffold.scaffold.rememberTopAppBarHeaderState
import com.tunjid.heron.ui.scaffold.scaffold.renderHeaderInTransitionOverlay
import com.tunjid.heron.ui.statusAndToolbarHeight
import com.tunjid.heron.ui.tabIndex
import com.tunjid.mutator.compose.produceStateWithLifecycle
import com.tunjid.tiler.compose.PivotedTilingEffect
import com.tunjid.treenav.compose.threepane.ThreePane
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.coroutines.launch

@Composable
internal fun HomeScreen(
    paneScaffoldState: PaneScaffoldState,
    state: State,
    actions: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState {
        state.timelineStateHolders.count { it is HomeScreenStateHolders.Pinned }
    }
    val scope = rememberCoroutineScope()

    pagerState.RestoreLastViewedTabEffect(
        lastViewedTabUri = state.currentTabUri,
        timelines = state.timelines,
    )

    val onLayoutChange = { layout: TabLayout ->
        actions(Action.SetTabLayout(layout = layout))
    }
    val expandableTabsState = rememberExpandableTabsState(
        tabLayout = state.tabLayout,
        onTabLayoutChange = onLayoutChange,
    )

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = expandableTabsState.isPartiallyOrFullyExpanded,
        onBackCompleted = expandableTabsState::collapse,
    )

    QuickReturnTabbedLayout(
        modifier = modifier,
        body = {
            HorizontalPager(
                modifier = Modifier
                    .headerBlur(
                        state = paneScaffoldState.rememberTopAppBarHeaderState(
                            topAppBarHeight = topClearance + UiTokens.tabsHeight,
                            isOffsetByScroll = true,
                        ),
                    )
                    .blur(
                        shape = ExpandableTabsState.Shape,
                        clip = { true },
                        radius = ExpandableTabsState::BackgroundBlurRadius,
                        progress = expandableTabsState::expansionProgress,
                    )
                    .paneClip(),
                state = pagerState,
                key = { page ->
                    state.timelineStateHolders[page]
                        .state
                        .timeline
                        .sourceId
                },
                pageContent = { page ->
                    val gridState = rememberLazyStaggeredGridState()
                    val timelineStateHolder = state.timelineStateHolders[page]
                    HomeTimeline(
                        gridState = gridState,
                        paneScaffoldState = paneScaffoldState,
                        autoPlayTimelineVideos = state.preferences.local.autoPlayTimelineVideos,
                        showEngagementMetrics = state.preferences.local.showPostEngagementMetrics,
                        timelineStateHolder = timelineStateHolder,
                        tabsNestedScrollConnection = tabNestedScrollConnection,
                        isActivePage = { pagerState.currentPage == page },
                        actions = actions,
                    )
                    PagerTopGapCloseEffect(
                        pagerState = pagerState,
                        firstVisibleItemIndex = gridState::firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = gridState::firstVisibleItemScrollOffset,
                        scrollBy = gridState::animateScrollBy,
                    )
                },
            )

            if (state.tabLayout is TabLayout.Standard) {
                TabsCollapseHintEffect { shouldCollapse ->
                    actions(
                        Action.SetTabLayout(
                            if (shouldCollapse) TabLayout.Standard.Collapsed
                            else TabLayout.Standard.Expanded,
                        ),
                    )
                }
            }
        },
        header = {
            HomeTabs(
                modifier = Modifier
                    .renderHeaderInTransitionOverlay(
                        paneScaffoldState = paneScaffoldState,
                        zIndexInOverlay = UiTokens.lowerThanAppBarSharedElementZIndex(),
                    ),
                paneTransitionScope = paneScaffoldState,
                expandableTabsState = expandableTabsState,
                selectedTabIndex = pagerState::tabIndex,
                saveRequestId = state.timelinePreferenceSaveRequestId,
                currentTabUri = state.currentTabUri,
                isSignedIn = state.signedInProfile != null,
                tabLayout = state.tabLayout,
                timelines = state.timelines,
                sourceIdsToHasUpdates = state.sourceIdsToHasUpdates,
                onCollapsedTabSelect = { page ->
                    scope.launch {
                        pagerState.animateScrollToPage(page)
                    }
                },
                onCollapsedTabReselect = { page ->
                    state.timelineStateHolders
                        .getOrNull(page)
                        ?.accept
                        ?.invoke(
                            TimelineState.Action.Tile(
                                tilingAction = TilingState.Action.Refresh,
                            ),
                        )
                },
                onExpandedTabSelect = { page ->
                    when (val holder = state.timelineStateHolders.getOrNull(page)) {
                        is HomeScreenStateHolders.Pinned -> holder.state.timeline.uri?.path?.let {
                            actions(Action.Navigate.To(pathDestination(it)))
                        }

                        is HomeScreenStateHolders.Saved -> holder.state.timeline.uri?.path?.let {
                            actions(Action.Navigate.To(pathDestination(it)))
                        }

                        null -> Unit
                    }
                },
                onLayoutChange = onLayoutChange,
                onTimelinePresentationUpdate = click@{ index, presentation ->
                    val timelineStateHolder = state.timelineStateHolders.getOrNull(index)
                        ?: return@click
                    timelineStateHolder.accept(
                        TimelineState.Action.UpdatePreferredPresentation(
                            timeline = timelineStateHolder.state.timeline,
                            presentation = presentation,
                        ),
                    )
                },
                onTimelinePreferencesSave = { timelines ->
                    actions(
                        Action.UpdateTimeline.Update(timelines),
                    )
                },
                onSettingsIconClick = {
                    actions(
                        Action.Navigate.To(settingsDestination()),
                    )
                },
                onBookmarkIconClick = {
                    actions(Action.Navigate.To(bookmarksDestination()))
                },
                onCreateFeedClick = {
                    actions(Action.Navigate.To(grazeEditorDestination()))
                },
            )
            TabsExpansionEffect(
                isExpanded = state.tabLayout is TabLayout.Overlaid,
                onDisplace = tabNestedScrollConnection::displaceVerticallyBy,
            )
        },
    )

    LaunchedEffect(Unit) {
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                val holder = state.timelineStateHolders
                    .getOrNull(page) ?: return@collect
                val currentTabUri = holder
                    .state
                    .timeline
                    .uri
                    ?: return@collect
                actions(Action.SetCurrentTab(currentTabUri = currentTabUri))
            }
    }
}

@Composable
private fun HomeTimeline(
    gridState: LazyStaggeredGridState,
    paneScaffoldState: PaneScaffoldState,
    autoPlayTimelineVideos: Boolean,
    showEngagementMetrics: Boolean,
    timelineStateHolder: TimelineStateHolder,
    tabsNestedScrollConnection: AccumulatedOffsetNestedScrollConnection,
    isActivePage: () -> Boolean,
    actions: (Action) -> Unit,
) {
    val timelineState = timelineStateHolder.produceStateWithLifecycle()

    val now = remember(timelineState.timeline.lastRefreshed) { Clock.System.now() }
    val density = LocalDensity.current
    val videoPlayerController = LocalVideoPlayerController.current
    val presentation = timelineState.timeline.presentation
    val displayState = rememberTimelineDisplayState(
        extraSpacing = paneScaffoldState.navigationRailInsets::horizontalSpace,
    )
    val pullToRefreshState = rememberPullToRefreshState()
    val postInteractionSheetState = paneScaffoldState.rememberPostInteractionsSheetState(
        sharedElementPrefix = timelineState.timeline.sharedElementPrefix,
    )
    val threadGateSheetState = paneScaffoldState.rememberTimelineThreadGateSheetState()
    val postVersionsSheetState = paneScaffoldState.rememberPostVersionsSheetState()
    val mutedWordsSheetState = paneScaffoldState.rememberMutedWordsSheetState()

    val profileRestrictionDialogState = rememberProfileRestrictionDialogState(
        onProfileRestrict = { profileRestriction ->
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
        onOptionClick = { option ->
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

                is PostOption.ThreadGate ->
                    timelineState.tiledItems.firstOrNull { it.post.uri == option.postUri }
                        ?.let(threadGateSheetState::show)

                is PostOption.Moderation.BlockAccount ->
                    profileRestrictionDialogState.show(option)

                is PostOption.Moderation.MuteAccount ->
                    profileRestrictionDialogState.show(option)

                is PostOption.Moderation.MuteWords -> mutedWordsSheetState.show()
                is PostOption.Edit ->
                    actions(
                        Action.Navigate.To(
                            editPostDestination(
                                post = option.post,
                            ),
                        ),
                    )
                is PostOption.Delete -> actions(Action.DeleteRecord(option.postUri))
            }
        },
    )
    val postActions = remember(timelineState.timeline.sourceId) {
        PostActions { action ->
            when (action) {
                is PostAction.OfLinkTarget -> {
                    val linkTarget = action.linkTarget
                    if (linkTarget is LinkTarget.Navigable) actions(
                        Action.Navigate.To(
                            pathDestination(
                                path = linkTarget.path,
                                referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                            ),
                        ),
                    )
                }

                is PostAction.OfPost -> {
                    actions(
                        Action.Navigate.To(
                            recordDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                                sharedElementPrefix = timelineState.timeline.sharedElementPrefix,
                                otherModels = buildList {
                                    action.warnedAppliedLabels?.let(::add)
                                    if (action.isMainPost) {
                                        add(timelineState.timeline.source)
                                        timelineState.toCursors()?.let(::add)
                                    }
                                },
                                record = action.post,
                            ),
                        ),
                    )
                }

                is PostAction.OfProfile -> {
                    actions(
                        Action.Navigate.To(
                            profileDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                                profile = action.profile,
                                avatarSharedElementKey = action.post
                                    .avatarSharedElementKey(
                                        prefix = timelineState.timeline.sharedElementPrefix,
                                        quotingPostUri = action.quotingPostUri,
                                    )
                                    .takeIf { action.post.author.did == action.profile.did },
                            ),
                        ),
                    )
                }

                is PostAction.OfRecord -> {
                    actions(
                        Action.Navigate.To(
                            recordDestination(
                                referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                                sharedElementPrefix = action.sharedElementPrefix(
                                    prefix = timelineState.timeline.sharedElementPrefix,
                                ),
                                record = action.record,
                            ),
                        ),
                    )
                }

                is PostAction.OfMedia -> {
                    actions(
                        Action.Navigate.To(
                            galleryDestination(
                                postUri = action.postUri,
                                media = action.media,
                                startIndex = action.index,
                                sharedElementPrefix = timelineState.timeline.sharedElementPrefix(
                                    quotingPostUri = action.quotingPostUri,
                                ),
                                otherModels = when {
                                    action.isMainPost -> listOfNotNull(
                                        timelineState.timeline.source,
                                        timelineState.toCursors(),
                                    )
                                    else -> emptyList()
                                },
                            ),
                        ),
                    )
                }

                is PostAction.OfReply -> {
                    actions(
                        Action.Navigate.To(
                            if (paneScaffoldState.isSignedOut) signInDestination()
                            else composePostDestination(
                                type = Post.Create.Reply(
                                    parent = action.post,
                                ),
                                sharedElementPrefix = timelineState.timeline.sharedElementPrefix,
                            ),
                        ),
                    )
                }

                is PostAction.OfInteraction -> {
                    postInteractionSheetState.onInteraction(action)
                }

                is PostAction.OfMore -> {
                    postOptionsSheetState.showOptions(
                        post = action.post,
                        feedInteraction = timelineState.timeline.feedInteractionContext(
                            feedContext = action.feedContext,
                            reqId = action.reqId,
                        ),
                    )
                }

                is PostAction.RecordInteraction ->
                    actions(Action.RecordInteraction(action))

                is PostAction.OfMetadata -> when (val metadata = action.metadata) {
                    is PostMetadata.EditHistory -> postVersionsSheetState.show(metadata.postUri)
                    else -> Unit
                }

                else -> Unit
            }
        }
    }

    PullToRefreshBox(
        modifier = Modifier
            .padding(
                horizontal = animateDpAsState(
                    displayState.horizontalPadding(presentation),
                ).value,
            )
            .fillMaxSize(),
        isRefreshing = timelineState.isRefreshing,
        state = pullToRefreshState,
        onRefresh = {
            timelineStateHolder.accept(
                TimelineState.Action.Tile(
                    tilingAction = TilingState.Action.Refresh,
                ),
            )
        },
        indicator = {
            DismissableRefreshIndicator(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(x = 0, y = gridState.layoutInfo.beforeContentPadding)
                    },
                state = pullToRefreshState,
                isRefreshing = timelineState.isRefreshing,
                onDismissRequest = {
                    timelineStateHolder.accept(TimelineState.Action.DismissRefresh)
                },
            )
        },
    ) {
        LookaheadScope {
            LazyVerticalStaggeredGrid(
                modifier = Modifier
                    .fillMaxSize()
                    .onDominantVideoChange(
                        topLeftInset = {
                            IntOffset(
                                x = 0,
                                y = gridState.layoutInfo.beforeContentPadding,
                            ) - tabsNestedScrollConnection.roundedMaxDelta
                        },
                        bottomRightInset = {
                            paneScaffoldState.bottomNavVisibleInset()
                        },
                        isEnabled = {
                            paneScaffoldState.paneState.pane == ThreePane.Primary &&
                                autoPlayTimelineVideos &&
                                isActivePage()
                        },
                        onIdChanged = { videoId ->
                            if (videoId != null) videoPlayerController.play(videoId = videoId)
                            else videoPlayerController.pauseActiveVideo()
                        },
                    )
                    .gridColumnCount(
                        density = density,
                        maxColumnWidth = displayState.cardSize(presentation),
                    ) { numColumns ->
                        timelineStateHolder.accept(
                            TimelineState.Action.Tile(
                                tilingAction = TilingState.Action.GridSize(
                                    numColumns = numColumns,
                                ),
                            ),
                        )
                    },
                state = gridState,
                cacheWindow = displayState.cacheWindow,
                columns = StaggeredGridCells.Adaptive(displayState.cardSize(presentation)),
                verticalItemSpacing = displayState.verticalItemSpacing(presentation),
                contentPadding = UiTokens.bottomNavAndInsetPaddingValues(
                    top = UiTokens.statusAndToolbarHeight + UiTokens.tabsHeight,
                    isCompact = paneScaffoldState.prefersCompactBottomNav,
                ),
                horizontalArrangement = Arrangement.spacedBy(
                    displayState.horizontalItemSpacing(presentation),
                ),
                userScrollEnabled = !paneScaffoldState.isTransitionActive,
            ) {
                items(
                    items = timelineState.tiledItems,
                    key = TimelineItem::id,
                    contentType = TimelineItem::contentType,
                    itemContent = { item ->
                        TimelineItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            paneTransitionScope = paneScaffoldState,
                            presentationLookaheadScope = this@LookaheadScope,
                            now = now,
                            item = item,
                            sharedElementPrefix = timelineState.timeline.sharedElementPrefix,
                            showEngagementMetrics = showEngagementMetrics,
                            presentation = presentation,
                            postActions = postActions,
                        )
                    },
                )
            }
        }
    }

    gridState.PivotedTilingEffect(
        items = timelineState.tiledItems,
        onQueryChanged = { query ->
            timelineStateHolder.accept(
                TimelineState.Action.Tile(
                    tilingAction = TilingState.Action.LoadAround(
                        query = query ?: timelineState.tilingData.currentQuery,
                    ),
                ),
            )
        },
    )

    gridState.TimelineRefreshEffect(
        timelineState = timelineState,
        onRefresh = {
            animateScrollToItem(
                index = 0,
                scrollOffset = abs(tabsNestedScrollConnection.offset.y.roundToInt()),
            )
        },
    )

    LaunchedEffect(gridState) {
        snapshotFlow {
            Action.UpdatePageWithUpdates(
                sourceId = timelineState.timeline.sourceId,
                hasUpdates = timelineState.hasUpdates,
            )
        }
            .collect(actions)
    }
}
