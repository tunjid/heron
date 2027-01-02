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

package com.tunjid.heron.search.ui.searchresults

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.ListMember
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.search.RouteQuery
import com.tunjid.heron.search.SearchScreenStateHolders
import com.tunjid.heron.search.State
import com.tunjid.heron.search.isRoot
import com.tunjid.heron.search.presentationOptions
import com.tunjid.heron.search.supportsNonPostSearch
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.TimelinePresentationSelector
import com.tunjid.heron.ui.PagerTopGapCloseEffect
import com.tunjid.heron.ui.QuickReturnTabbedLayout
import com.tunjid.heron.ui.Tab
import com.tunjid.heron.ui.Tabs
import com.tunjid.heron.ui.TabsCollapseHintEffect
import com.tunjid.heron.ui.TabsState.Companion.rememberTabsState
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.headerBlur
import com.tunjid.heron.ui.scaffold.scaffold.paneClip
import com.tunjid.heron.ui.scaffold.scaffold.rememberTopAppBarHeaderState
import com.tunjid.heron.ui.scaffold.scaffold.renderHeaderInTransitionOverlay
import com.tunjid.heron.ui.tabBackground
import com.tunjid.heron.ui.tabIndex
import heron.feature.search.generated.resources.Res
import heron.feature.search.generated.resources.feeds
import heron.feature.search.generated.resources.latest
import heron.feature.search.generated.resources.people
import heron.feature.search.generated.resources.starter_packs
import heron.feature.search.generated.resources.top
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GeneralSearchResults(
    pagerState: PagerState,
    state: State,
    paneScaffoldState: PaneScaffoldState,
    onProfileClick: (Profile, String) -> Unit,
    onViewerStateClick: (ProfileWithViewerState) -> Unit,
    onLinkTargetClick: (LinkTarget) -> Unit,
    onPostSearchResultProfileClick: (profile: Profile, post: Post, sharedElementPrefix: String) -> Unit,
    onPostSearchResultClick: (post: Post, sharedElementPrefix: String) -> Unit,
    onReplyToPost: (post: Post, sharedElementPrefix: String) -> Unit,
    onPostRecordClick: (record: Record, sharedElementPrefix: String) -> Unit,
    onRecordInteraction: (PostAction.RecordInteraction) -> Unit,
    onMediaClick: (media: Embed.Media, index: Int, postUri: PostUri, sharedElementPrefix: String) -> Unit,
    onNavigate: (NavigationAction.Destination) -> Unit,
    onFeedGeneratorClick: (FeedGenerator, String) -> Unit,
    onStarterPackClick: (StarterPack, String) -> Unit,
    onListMemberClick: (ListMember, String) -> Unit,
    onTimelineUpdateClick: (Timeline.Update) -> Unit,
    onMuteAccountClick: (signedInProfileId: ProfileId, profileId: ProfileId) -> Unit,
    onBlockAccountClick: (signedInProfileId: ProfileId, profileId: ProfileId) -> Unit,
    onDeletePostClick: (RecordUri) -> Unit,
    onPresentationSelect: (Timeline.Presentation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var tabsCollapsed by rememberSaveable {
        mutableStateOf(false)
    }
    val availablePresentations = state.presentationOptions(pagerState.currentPage)
    val resolvedPresentation = remember(
        state.preferredPresentation,
        availablePresentations,
    ) {
        if (state.preferredPresentation in availablePresentations) state.preferredPresentation
        else Timeline.Presentation.Text.WithEmbed
    }
    QuickReturnTabbedLayout(
        modifier = modifier,
        header = {
            val tabsBackgroundColor = MaterialTheme.colorScheme.surface
            val tabsBackgroundProgress = animateFloatAsState(if (tabsCollapsed) 0f else 1f)
            Row(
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // This Box is needed to occupy space the tabs may grow into
                Box(
                    modifier = Modifier
                        .weight(1f),
                ) {
                    Tabs(
                        modifier = Modifier
                            .drawBehind {
                                val chipHeight = 32.dp.toPx()
                                drawRoundRect(
                                    color = tabsBackgroundColor,
                                    topLeft = Offset(x = 0f, y = (size.height - chipHeight) / 2),
                                    size = size.copy(height = chipHeight),
                                    cornerRadius = CornerRadius(size.maxDimension, size.maxDimension),
                                )
                            }
                            .animateContentSize(),
                        tabsState = rememberTabsState(
                            tabs = searchTabs(
                                isSignedIn = state.signedInProfile != null,
                                hasAdvancedSearchFilters = state.appliedFilter != null,
                                query = state.query,
                            ),
                            isCollapsed = tabsCollapsed,
                            selectedTabIndex = pagerState::tabIndex,
                            onTabSelect = {
                                scope.launch {
                                    pagerState.animateScrollToPage(it)
                                }
                            },
                            onTabReselect = { },
                        ),
                    )
                }
                TimelinePresentationSelector(
                    selected = resolvedPresentation,
                    available = availablePresentations,
                    onPresentationSelect = onPresentationSelect,
                )
            }
        },
        body = {
            HorizontalPager(
                modifier = Modifier
                    .headerBlur(
                        state = paneScaffoldState.rememberTopAppBarHeaderState(
                            topAppBarHeight = when {
                                state.query.isRoot -> topClearance + UiTokens.tabsHeight
                                else -> topClearance
                            },
                            isOffsetByScroll = state.query.isRoot,
                        ),
                    )
                    .paneClip(),
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { page ->
                    state.searchStateHolders[page].key
                },
                pageContent = { page ->
                    when (val searchResultStateHolder = state.searchStateHolders[page]) {
                        is SearchScreenStateHolders.Posts -> {
                            val gridState = rememberLazyStaggeredGridState()
                            PostSearchResults(
                                timelineStateHolder = searchResultStateHolder,
                                gridState = gridState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                presentation = resolvedPresentation,
                                autoPlayTimelineVideos = state.preferences.local.autoPlayTimelineVideos,
                                isActivePage = { pagerState.currentPage == page },
                                showEngagementMetrics = state.preferences.local.showPostEngagementMetrics,
                                paneScaffoldState = paneScaffoldState,
                                onLinkTargetClick = onLinkTargetClick,
                                onPostSearchResultProfileClick = onPostSearchResultProfileClick,
                                onPostSearchResultClick = onPostSearchResultClick,
                                onReplyToPost = onReplyToPost,
                                onPostRecordClick = onPostRecordClick,
                                onRecordInteraction = onRecordInteraction,
                                onMediaClick = onMediaClick,
                                onNavigate = onNavigate,
                                onMuteAccountClick = onMuteAccountClick,
                                onBlockAccountClick = onBlockAccountClick,
                                onDeletePostClick = onDeletePostClick,
                            )
                            PagerTopGapCloseEffect(
                                pagerState = pagerState,
                                firstVisibleItemIndex = gridState::firstVisibleItemIndex,
                                firstVisibleItemScrollOffset = gridState::firstVisibleItemScrollOffset,
                                scrollBy = gridState::animateScrollBy,
                            )
                        }

                        is SearchScreenStateHolders.Profiles -> {
                            val listState = rememberLazyListState()
                            ProfileSearchResults(
                                stateHolder = searchResultStateHolder,
                                listState = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                paneScaffoldState = paneScaffoldState,
                                onProfileClick = onProfileClick,
                                onViewerStateClick = {
                                    onViewerStateClick(it.profileWithViewerState)
                                },
                            )
                            PagerTopGapCloseEffect(
                                pagerState = pagerState,
                                firstVisibleItemIndex = listState::firstVisibleItemIndex,
                                firstVisibleItemScrollOffset = listState::firstVisibleItemScrollOffset,
                                scrollBy = listState::animateScrollBy,
                            )
                        }

                        is SearchScreenStateHolders.Feeds -> {
                            val listState = rememberLazyListState()
                            FeedSearchResults(
                                stateHolder = searchResultStateHolder,
                                listState = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                paneScaffoldState = paneScaffoldState,
                                timelineRecordUrisToPinnedStatus = state.timelineRecordUrisToPinnedStatus,
                                onFeedGeneratorClick = onFeedGeneratorClick,
                                onTimelineUpdateClick = onTimelineUpdateClick,
                            )
                            PagerTopGapCloseEffect(
                                pagerState = pagerState,
                                firstVisibleItemIndex = listState::firstVisibleItemIndex,
                                firstVisibleItemScrollOffset = listState::firstVisibleItemScrollOffset,
                                scrollBy = listState::animateScrollBy,
                            )
                        }

                        is SearchScreenStateHolders.StarterPacks -> {
                            val listState = rememberLazyListState()
                            StarterPackSearchResults(
                                stateHolder = searchResultStateHolder,
                                listState = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                paneScaffoldState = paneScaffoldState,
                                onStarterPackClick = onStarterPackClick,
                                onListMemberClick = onListMemberClick,
                            )
                            PagerTopGapCloseEffect(
                                pagerState = pagerState,
                                firstVisibleItemIndex = listState::firstVisibleItemIndex,
                                firstVisibleItemScrollOffset = listState::firstVisibleItemScrollOffset,
                                scrollBy = listState::animateScrollBy,
                            )
                        }
                    }
                },
            )

            TabsCollapseHintEffect { shouldCollapse ->
                tabsCollapsed = shouldCollapse
            }
        },
    )
}

@Composable
private fun searchTabs(
    isSignedIn: Boolean,
    query: RouteQuery,
    hasAdvancedSearchFilters: Boolean,
): List<Tab> {
    val top = stringResource(resource = Res.string.top)
    val latest = stringResource(resource = Res.string.latest)
    val people = stringResource(resource = Res.string.people)
    val feeds = stringResource(resource = Res.string.feeds)
    val starterPacks = stringResource(resource = Res.string.starter_packs)
    val supportsNonPostSearch = query.supportsNonPostSearch
    // top proxies latest/people/feeds/starterPacks as a remember key since they all
    // change together on locale; keying on just one avoids the >4 arg vararg allocation.
    return remember(
        isSignedIn,
        supportsNonPostSearch,
        hasAdvancedSearchFilters,
        top,
    ) {
        buildList {
            if (isSignedIn) {
                add(top)
                add(latest)
            }
            if (supportsNonPostSearch && !hasAdvancedSearchFilters) {
                add(people)
                add(feeds)
                add(starterPacks)
            }
        }.map { Tab(title = it, hasUpdate = false) }
    }
}
