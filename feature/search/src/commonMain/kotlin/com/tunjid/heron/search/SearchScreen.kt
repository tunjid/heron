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

package com.tunjid.heron.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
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
import com.tunjid.heron.data.core.models.Trend
import com.tunjid.heron.data.core.models.destinationPath
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.utilities.path
import com.tunjid.heron.search.ui.searchresults.AutoCompleteProfileSearchResults
import com.tunjid.heron.search.ui.searchresults.GeneralSearchResults
import com.tunjid.heron.search.ui.searchresults.avatarSharedElementKey
import com.tunjid.heron.search.ui.suggestions.SuggestedContent
import com.tunjid.heron.tiling.toCursors
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.timeline.utilities.sharedElementPrefix
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.composePostDestination
import com.tunjid.heron.ui.scaffold.navigation.galleryDestination
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.navigation.recordDestination
import com.tunjid.heron.ui.scaffold.navigation.signInDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.SignInPopUpState.Companion.rememberSignInPopUpState

@Composable
internal fun SearchScreen(
    paneScaffoldState: PaneScaffoldState,
    state: State,
    actions: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigateTo = remember {
        { destination: NavigationAction.Destination ->
            actions(Action.Navigate.To(destination))
        }
    }
    val signInPopUpState = rememberSignInPopUpState {
        navigateTo(signInDestination())
    }

    val pagerState = rememberPagerState {
        if (state.appliedFilter == null) state.searchStateHolders.size
        else state.searchStateHolders.count { it is SearchScreenStateHolders.Posts }
    }
    val onProfileClick: (Profile, String) -> Unit = remember(navigateTo) {
        { profile, sharedElementPrefix ->
            navigateTo(
                profileDestination(
                    profile = profile,
                    avatarSharedElementKey = profile.avatarSharedElementKey(sharedElementPrefix),
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                ),
            )
        }
    }
    val onViewerStateClick: (ProfileWithViewerState) -> Unit =
        remember(state.signedInProfile?.did) {
            { profileWithViewerState ->
                state.signedInProfile?.did?.let {
                    actions(
                        Action.ToggleViewerState(
                            signedInProfileId = it,
                            viewedProfileId = profileWithViewerState.profile.did,
                            following = profileWithViewerState.viewerState?.following,
                            followedBy = profileWithViewerState.viewerState?.followedBy,
                        ),
                    )
                }
            }
        }
    val onLinkTargetClick = remember(navigateTo) {
        { linkTarget: LinkTarget ->
            if (linkTarget is LinkTarget.Navigable) navigateTo(
                pathDestination(
                    path = linkTarget.path,
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                ),
            )
        }
    }
    val onPostSearchResultProfileClick = remember(navigateTo) {
        { profile: Profile, post: Post, sharedElementPrefix: String ->
            navigateTo(
                profileDestination(
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                    profile = profile,
                    avatarSharedElementKey = post.avatarSharedElementKey(
                        prefix = sharedElementPrefix,
                    ),
                ),
            )
        }
    }
    val onListMemberClick = remember(navigateTo) {
        { listMember: ListMember, sharedElementPrefix: String ->
            navigateTo(
                profileDestination(
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                    profile = listMember.subject,
                    avatarSharedElementKey = listMember.avatarSharedElementKey(
                        prefix = sharedElementPrefix,
                    ),
                ),
            )
        }
    }
    val onTrendClick = remember(navigateTo) {
        { trend: Trend ->
            navigateTo(
                pathDestination(
                    path = trend.destinationPath,
                    models = listOf(trend),
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                ),
            )
        }
    }
    val onFeedGeneratorClick = remember(navigateTo) {
        { feedGenerator: FeedGenerator, sharedElementPrefix: String ->
            navigateTo(
                pathDestination(
                    path = feedGenerator.uri.path,
                    models = listOf(feedGenerator),
                    sharedElementPrefix = sharedElementPrefix,
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                ),
            )
        }
    }
    val onStarterPackClick = remember(navigateTo) {
        { starterPack: StarterPack, sharedElementPrefix: String ->
            navigateTo(
                pathDestination(
                    path = starterPack.uri.path,
                    models = listOf(starterPack),
                    sharedElementPrefix = sharedElementPrefix,
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                ),
            )
        }
    }
    val onTimelineUpdateClick = remember {
        { update: Timeline.Update ->
            if (paneScaffoldState.isSignedOut) signInPopUpState.show()
            else actions(Action.UpdateFeedGeneratorStatus(update))
        }
    }
    val onPostSearchResultClick = remember(navigateTo) {
        { post: Post, sharedElementPrefix: String ->
            navigateTo(
                recordDestination(
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                    sharedElementPrefix = sharedElementPrefix,
                    record = post,
                ),
            )
        }
    }
    val onReplyToPost = remember(navigateTo) {
        { post: Post, sharedElementPrefix: String ->
            navigateTo(
                if (paneScaffoldState.isSignedOut) signInDestination()
                else composePostDestination(
                    type = Post.Create.Reply(
                        parent = post,
                    ),
                    sharedElementPrefix = sharedElementPrefix,
                ),
            )
        }
    }
    val onPostRecordClick = remember(navigateTo) {
        { record: Record, sharedElementPrefix: String ->
            navigateTo(
                recordDestination(
                    referringRouteOption = NavigationAction.ReferringRouteOption.ParentOrCurrent,
                    sharedElementPrefix = sharedElementPrefix,
                    record = record,
                ),
            )
        }
    }
    val onMediaClick = remember(navigateTo) {
        { media: Embed.Media, index: Int, postUri: PostUri, sharedElementPrefix: String ->
            navigateTo(
                galleryDestination(
                    postUri = postUri,
                    media = media,
                    startIndex = index,
                    sharedElementPrefix = sharedElementPrefix,
                    otherModels = state.searchStateHolders
                        .filterIsInstance<SearchScreenStateHolders.Posts>()
                        .firstOrNull {
                            it.state.timeline.sharedElementPrefix == sharedElementPrefix
                        }
                        ?.state
                        ?.let { timelineState ->
                            listOfNotNull(
                                when (val source = timelineState.timeline.source) {
                                    // One off searches need to be updated manually
                                    is Timeline.Source.Search.OneOff -> source.copy(
                                        query = state.searchBarText,
                                        filter = state.appliedFilter ?: source.filter,
                                    )
                                    else -> source
                                },
                                timelineState.toCursors(),
                            )
                        }
                        ?: emptyList(),
                ),
            )
        }
    }
    AnimatedContent(
        targetState = state.layout,
    ) { targetLayout ->
        when (targetLayout) {
            ScreenLayout.Suggested -> SuggestedContent(
                modifier = modifier
                    .fillMaxSize(),
                paneScaffoldState = paneScaffoldState,
                isRootQuery = state.query.isRoot,
                showTrendingTopics = state.preferences.local.showTrendingTopics,
                trends = state.trends,
                suggestedProfiles = state.categoriesToSuggestedProfiles[
                    state.suggestedProfileCategory,
                ] ?: emptyList(),
                suggestedStarterPacks = state.suggestedStarterPacks,
                feedGenerators = state.feedGenerators,
                timelineRecordUrisToPinnedStatus = state.timelineRecordUrisToPinnedStatus,
                onProfileClick = onProfileClick,
                onViewerStateClick = onViewerStateClick,
                onListMemberClick = onListMemberClick,
                onTrendClick = onTrendClick,
                onFeedGeneratorClick = onFeedGeneratorClick,
                onUpdateTimelineClick = onTimelineUpdateClick,
                onStarterPackClick = onStarterPackClick,
            )

            ScreenLayout.AutoCompleteProfiles -> AutoCompleteProfileSearchResults(
                modifier = Modifier
                    .fillMaxSize(),
                paneTransitionScope = paneScaffoldState,
                isRootQuery = state.query.isRoot,
                results = state.autoCompletedProfiles,
                onProfileClick = onProfileClick,
                onViewerStateClick = onViewerStateClick,
            )

            ScreenLayout.GeneralSearchResults -> GeneralSearchResults(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                pagerState = pagerState,
                state = state,
                paneScaffoldState = paneScaffoldState,
                onProfileClick = onProfileClick,
                onViewerStateClick = onViewerStateClick,
                onLinkTargetClick = onLinkTargetClick,
                onPostSearchResultProfileClick = onPostSearchResultProfileClick,
                onPostSearchResultClick = onPostSearchResultClick,
                onReplyToPost = onReplyToPost,
                onPostRecordClick = onPostRecordClick,
                onRecordInteraction = {
                    actions(Action.RecordInteraction(it))
                },
                onMediaClick = onMediaClick,
                onNavigate = navigateTo,
                onFeedGeneratorClick = onFeedGeneratorClick,
                onStarterPackClick = onStarterPackClick,
                onListMemberClick = onListMemberClick,
                onTimelineUpdateClick = onTimelineUpdateClick,
                onMuteAccountClick = { signInProfileId, profileId ->
                    actions(
                        Action.MuteAccount(
                            signedInProfileId = signInProfileId,
                            profileId = profileId,
                        ),
                    )
                },
                onBlockAccountClick = { signInProfileId, profileId ->
                    actions(
                        Action.BlockAccount(
                            signedInProfileId = signInProfileId,
                            profileId = profileId,
                        ),
                    )
                },
                onDeletePostClick = {
                    actions(Action.DeleteRecord(it))
                },
                onPresentationSelect = {
                    actions(Action.UpdatePresentation(it))
                },
            )
        }
    }

    LifecycleStartEffect(Unit) {
        actions(
            Action.FetchSuggestedProfiles(
                category = state.suggestedProfileCategory,
            ),
        )
        onStopOrDispose { }
    }
}
