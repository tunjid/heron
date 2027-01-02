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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.TimelineItem
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.utilities.asGenericUri
import com.tunjid.heron.media.video.LocalVideoPlayerController
import com.tunjid.heron.sheets.postoptions.PostOption
import com.tunjid.heron.sheets.profile.ProfileRestrictionDialogState.Companion.rememberProfileRestrictionDialogState
import com.tunjid.heron.sheets.rememberMutedWordsSheetState
import com.tunjid.heron.sheets.rememberPostInteractionsSheetState
import com.tunjid.heron.sheets.rememberPostOptionsSheetState
import com.tunjid.heron.sheets.rememberPostVersionsSheetState
import com.tunjid.heron.sheets.rememberTimelineThreadGateSheetState
import com.tunjid.heron.tiling.TilingState
import com.tunjid.heron.tiling.tiledItems
import com.tunjid.heron.timeline.state.TimelineState
import com.tunjid.heron.timeline.state.TimelineStateHolder
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.TimelineItem
import com.tunjid.heron.timeline.ui.post.PostMetadata
import com.tunjid.heron.timeline.ui.sharedElementPrefix
import com.tunjid.heron.timeline.ui.withEmbeddingPostUriPrefix
import com.tunjid.heron.timeline.utilities.contentType
import com.tunjid.heron.timeline.utilities.onDominantVideoChange
import com.tunjid.heron.timeline.utilities.rememberTimelineDisplayState
import com.tunjid.heron.timeline.utilities.sharedElementPrefix
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.UiTokens.bottomNavAndInsetPaddingValues
import com.tunjid.heron.ui.horizontalSpace
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.conversationDestination
import com.tunjid.heron.ui.scaffold.navigation.editPostDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.bottomNavVisibleInset
import com.tunjid.heron.ui.scaffold.scaffold.topAppBarOffset
import com.tunjid.mutator.compose.produceStateWithLifecycle
import com.tunjid.mutator.invoke
import com.tunjid.tiler.compose.PivotedTilingEffect
import com.tunjid.treenav.compose.threepane.ThreePane
import kotlin.time.Clock

@Composable
internal fun PostSearchResults(
    timelineStateHolder: TimelineStateHolder,
    gridState: LazyStaggeredGridState,
    presentation: Timeline.Presentation,
    autoPlayTimelineVideos: Boolean,
    isActivePage: () -> Boolean,
    showEngagementMetrics: Boolean,
    paneScaffoldState: PaneScaffoldState,
    onLinkTargetClick: (LinkTarget) -> Unit,
    onPostSearchResultProfileClick: (profile: Profile, post: Post, sharedElementPrefix: String) -> Unit,
    onPostSearchResultClick: (post: Post, sharedElementPrefix: String) -> Unit,
    onReplyToPost: (post: Post, sharedElementPrefix: String) -> Unit,
    onPostRecordClick: (record: Record, sharedElementPrefix: String) -> Unit,
    onRecordInteraction: (PostAction.RecordInteraction) -> Unit,
    onMediaClick: (media: Embed.Media, index: Int, postUri: PostUri, sharedElementPrefix: String) -> Unit,
    onNavigate: (NavigationAction.Destination) -> Unit,
    onMuteAccountClick: (signedInProfileId: ProfileId, profileId: ProfileId) -> Unit,
    onBlockAccountClick: (signedInProfileId: ProfileId, profileId: ProfileId) -> Unit,
    onDeletePostClick: (RecordUri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val timelineState = timelineStateHolder.produceStateWithLifecycle()
    val now = remember { Clock.System.now() }
    val displayState = rememberTimelineDisplayState(
        extraSpacing = paneScaffoldState.navigationRailInsets::horizontalSpace,
    )
    val videoPlayerController = LocalVideoPlayerController.current
    val sharedElementPrefix = timelineState.timeline.sharedElementPrefix
    val postInteractionSheetState = paneScaffoldState.rememberPostInteractionsSheetState(
        sharedElementPrefix = null,
    )
    val threadGateSheetState = paneScaffoldState.rememberTimelineThreadGateSheetState()
    val postVersionsSheetState = paneScaffoldState.rememberPostVersionsSheetState()
    val mutedWordsSheetState = paneScaffoldState.rememberMutedWordsSheetState()

    val profileRestrictionDialogState = rememberProfileRestrictionDialogState(
        onProfileRestrict = { profileRestriction ->
            when (profileRestriction) {
                is PostOption.Moderation.BlockAccount ->
                    onBlockAccountClick(
                        profileRestriction.signedInProfileId,
                        profileRestriction.post.author.did,
                    )

                is PostOption.Moderation.MuteAccount ->
                    onMuteAccountClick(
                        profileRestriction.signedInProfileId,
                        profileRestriction.post.author.did,
                    )
            }
        },
    )
    val postOptionsSheetState = paneScaffoldState.rememberPostOptionsSheetState(
        onOptionClick = { option ->
            when (option) {
                is PostOption.ShareInConversation ->
                    onNavigate(
                        conversationDestination(
                            id = option.conversation.id,
                            members = option.conversation.members,
                            sharedElementPrefix = option.conversation.id.id,
                            sharedUri = option.post.uri.asGenericUri(),
                            referringRouteOption = NavigationAction.ReferringRouteOption.Current,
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
                    onNavigate(
                        editPostDestination(
                            post = option.post,
                        ),
                    )
                is PostOption.Delete -> onDeletePostClick(option.postUri)
            }
        },
    )
    val postActions = remember(
        sharedElementPrefix,
        onLinkTargetClick,
        onPostSearchResultClick,
        onPostSearchResultProfileClick,
        onPostRecordClick,
        onRecordInteraction,
        onMediaClick,
        onReplyToPost,
    ) {
        PostActions { action ->
            when (action) {
                is PostAction.OfLinkTarget -> onLinkTargetClick(action.linkTarget)

                is PostAction.OfPost -> onPostSearchResultClick(
                    action.post,
                    sharedElementPrefix,
                )

                is PostAction.OfProfile -> onPostSearchResultProfileClick(
                    action.profile,
                    action.post,
                    sharedElementPrefix.withEmbeddingPostUriPrefix(action.quotingPostUri),
                )

                is PostAction.OfRecord -> onPostRecordClick(
                    action.record,
                    action.sharedElementPrefix(
                        prefix = sharedElementPrefix,
                    ),
                )

                is PostAction.RecordInteraction -> onRecordInteraction(action)

                is PostAction.OfMedia -> onMediaClick(
                    action.media,
                    action.index,
                    action.postUri,
                    sharedElementPrefix.withEmbeddingPostUriPrefix(action.quotingPostUri),
                )

                is PostAction.OfReply -> onReplyToPost(action.post, sharedElementPrefix)

                is PostAction.OfInteraction -> postInteractionSheetState.onInteraction(action)

                is PostAction.OfMore -> postOptionsSheetState.showOptions(action.post)

                is PostAction.OfMetadata -> when (val metadata = action.metadata) {
                    is PostMetadata.EditHistory -> postVersionsSheetState.show(metadata.postUri)
                    else -> Unit
                }

                else -> Unit
            }
        }
    }
    LazyVerticalStaggeredGrid(
        modifier = modifier.onDominantVideoChange(
            topLeftInset = {
                IntOffset(
                    x = 0,
                    y = gridState.layoutInfo.beforeContentPadding,
                ) + paneScaffoldState.topAppBarOffset()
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
        ),
        state = gridState,
        cacheWindow = displayState.cacheWindow,
        columns = StaggeredGridCells.Adaptive(
            displayState.cardSize(presentation),
        ),
        verticalItemSpacing = displayState.verticalItemSpacing(presentation),
        contentPadding = bottomNavAndInsetPaddingValues(
            top = UiTokens.statusBarHeight + UiTokens.toolbarHeight + UiTokens.tabsHeight,
            isCompact = paneScaffoldState.prefersCompactBottomNav,
        ),
        horizontalArrangement = Arrangement.spacedBy(
            displayState.horizontalItemSpacing(presentation),
        ),
    ) {
        items(
            items = timelineState.tiledItems,
            key = { it.id },
            contentType = TimelineItem::contentType,
            itemContent = { result ->
                TimelineItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    paneTransitionScope = paneScaffoldState,
                    presentationLookaheadScope = paneScaffoldState,
                    now = now,
                    item = result,
                    sharedElementPrefix = sharedElementPrefix,
                    showEngagementMetrics = showEngagementMetrics,
                    presentation = presentation,
                    postActions = postActions,
                )
            },
        )
    }
    gridState.PivotedTilingEffect(
        items = timelineState.tiledItems,
        onQueryChanged = { query ->
            timelineStateHolder(
                TimelineState.Action.Tile(
                    tilingAction = TilingState.Action.LoadAround(
                        query ?: timelineState.tilingData.currentQuery,
                    ),
                ),
            )
        },
    )
}
