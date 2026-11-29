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

package com.tunjid.heron.postdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post.Create.Reply
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.TimelineItem
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.data.core.types.profileId
import com.tunjid.heron.data.utilities.asGenericUri
import com.tunjid.heron.media.video.LocalVideoPlayerController
import com.tunjid.heron.sheets.postoptions.PostOption
import com.tunjid.heron.sheets.profile.ProfileRestrictionDialogState.Companion.rememberProfileRestrictionDialogState
import com.tunjid.heron.sheets.rememberMutedWordsSheetState
import com.tunjid.heron.sheets.rememberPostInteractionsSheetState
import com.tunjid.heron.sheets.rememberPostOptionsSheetState
import com.tunjid.heron.sheets.rememberProfileVerificationsSheetState
import com.tunjid.heron.sheets.rememberTimelineThreadGateSheetState
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.TimelineItem
import com.tunjid.heron.timeline.ui.post.PostMetadata
import com.tunjid.heron.timeline.ui.profile.verificationBadge
import com.tunjid.heron.timeline.ui.sharedElementPrefix
import com.tunjid.heron.timeline.ui.withEmbeddingPostUriPrefix
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.timeline.utilities.contentType
import com.tunjid.heron.timeline.utilities.onDominantVideoChange
import com.tunjid.heron.timeline.utilities.rememberTimelineDisplayState
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.fillMaxRestrictedWidth
import com.tunjid.heron.ui.horizontalSpace
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.composePostDestination
import com.tunjid.heron.ui.scaffold.navigation.conversationDestination
import com.tunjid.heron.ui.scaffold.navigation.galleryDestination
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.postLikesDestination
import com.tunjid.heron.ui.scaffold.navigation.postQuotesDestination
import com.tunjid.heron.ui.scaffold.navigation.postRepostsDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.navigation.recordDestination
import com.tunjid.heron.ui.scaffold.navigation.signInDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.bottomNavVisibleInset
import com.tunjid.heron.ui.scaffold.scaffold.headerBlur
import com.tunjid.heron.ui.scaffold.scaffold.paneClip
import com.tunjid.heron.ui.scaffold.scaffold.rememberTopAppBarHeaderState
import com.tunjid.heron.ui.scaffold.scaffold.topAppBarOffset
import com.tunjid.heron.ui.statusAndToolbarHeight
import com.tunjid.treenav.compose.threepane.ThreePane
import kotlin.time.Clock

@Composable
internal fun PostDetailScreen(
    paneScaffoldState: PaneScaffoldState,
    state: State,
    actions: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val items by rememberUpdatedState(state.items)

    val now = remember { Clock.System.now() }
    val presentation = Timeline.Presentation.Text.WithEmbed
    val videoPlayerController = LocalVideoPlayerController.current
    val navigateTo = remember(actions) {
        { destination: NavigationAction.Destination ->
            actions(Action.Navigate.To(destination))
        }
    }
    val postInteractionSheetState = paneScaffoldState.rememberPostInteractionsSheetState(
        sharedElementPrefix = state.sharedElementPrefix,
    )
    val threadGateSheetState = paneScaffoldState.rememberTimelineThreadGateSheetState()
    val mutedWordsSheetState = paneScaffoldState.rememberMutedWordsSheetState()
    val verificationsSheetState = paneScaffoldState.rememberProfileVerificationsSheetState(
        onProfileClicked = { profile ->
            navigateTo(
                profileDestination(
                    referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                    profile = profile,
                    avatarSharedElementKey = null,
                ),
            )
        },
    )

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
                    navigateTo(
                        conversationDestination(
                            id = option.conversation.id,
                            members = option.conversation.members,
                            sharedElementPrefix = option.conversation.id.id,
                            sharedUri = option.post.uri.asGenericUri(),
                            referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                        ),
                    )

                is PostOption.ThreadGate ->
                    items.firstOrNull { it.post.uri == option.postUri }
                        ?.let(threadGateSheetState::show)
                is PostOption.Moderation.BlockAccount ->
                    profileRestrictionDialogState.show(option)
                is PostOption.Moderation.MuteAccount ->
                    profileRestrictionDialogState.show(option)
                is PostOption.Moderation.MuteWords -> mutedWordsSheetState.show()
                is PostOption.Delete -> actions(Action.DeleteRecord(option.postUri))
            }
        },
    )

    val currentLanguageTag = LocalLocale.current.toLanguageTag()
    LaunchedEffect(currentLanguageTag) {
        actions(Action.UpdateCurrentLanguageTag(currentLanguageTag))
    }

    Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        LookaheadScope {
            val displayState = rememberTimelineDisplayState(
                extraSpacing = paneScaffoldState.navigationRailInsets::horizontalSpace,
            )
            LazyColumn(
                modifier = Modifier
                    .headerBlur(
                        state = paneScaffoldState.rememberTopAppBarHeaderState(
                            topAppBarHeight = UiTokens.statusAndToolbarHeight,
                        ),
                    )
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp)
                    .fillMaxHeight()
                    .fillMaxRestrictedWidth()
                    .paneClip()
                    .onDominantVideoChange(
                        topLeftInset = {
                            IntOffset(
                                x = 0,
                                y = listState.layoutInfo.beforeContentPadding,
                            ) + paneScaffoldState.topAppBarOffset()
                        },
                        bottomRightInset = {
                            paneScaffoldState.bottomNavVisibleInset()
                        },
                        isEnabled = {
                            paneScaffoldState.paneState.pane == ThreePane.Primary &&
                                state.preferences.local.autoPlayTimelineVideos
                        },
                        onIdChanged = { videoId ->
                            if (videoId != null) videoPlayerController.play(videoId = videoId)
                            else videoPlayerController.pauseActiveVideo()
                        },
                    ),
                state = listState,
                cacheWindow = displayState.cacheWindow,
                contentPadding = UiTokens.bottomNavAndInsetPaddingValues(
                    top = UiTokens.statusAndToolbarHeight,
                    isCompact = paneScaffoldState.prefersCompactBottomNav,
                ),
                verticalArrangement = Arrangement.spacedBy(displayState.verticalItemSpacing(presentation)),
                userScrollEnabled = !paneScaffoldState.isTransitionActive,
            ) {
                items(
                    items = items,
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
                            sharedElementPrefix = state.sharedElementPrefix,
                            showEngagementMetrics = state.preferences.local.showPostEngagementMetrics,
                            presentation = presentation,
                            postActions = remember(state.sharedElementPrefix, state.signedInProfileId) {
                                PostActions { action ->
                                    when (action) {
                                        is PostAction.OfLinkTarget -> {
                                            val linkTarget = action.linkTarget
                                            if (linkTarget is LinkTarget.Navigable) navigateTo(
                                                pathDestination(
                                                    path = linkTarget.path,
                                                    referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                                ),
                                            )
                                        }

                                        is PostAction.OfPost -> {
                                            navigateTo(
                                                recordDestination(
                                                    referringRouteOption = NavigationAction.ReferringRouteOption.Parent,
                                                    sharedElementPrefix = state.sharedElementPrefix,
                                                    otherModels = buildList {
                                                        action.warnedAppliedLabels?.let(::add)
                                                        if (action.isMainPost && action.post.uri == state.anchorPost?.uri) {
                                                            state.source?.let(::add)
                                                            state.referringTimelineCursors?.let(::add)
                                                        }
                                                    },
                                                    record = action.post,
                                                ),
                                            )
                                        }

                                        is PostAction.OfProfile -> {
                                            if (action.clickedElement == PostAction.OfProfile.ClickedElement.Name &&
                                                action.profile.verificationBadge() != null
                                            ) {
                                                verificationsSheetState.show(action.profile.did)
                                            } else navigateTo(
                                                profileDestination(
                                                    referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                                                    profile = action.profile,
                                                    avatarSharedElementKey = action.post.avatarSharedElementKey(
                                                        prefix = state.sharedElementPrefix,
                                                        quotingPostUri = action.quotingPostUri,
                                                    )
                                                        .takeIf { action.post.author.did == action.profile.did },
                                                ),
                                            )
                                        }

                                        is PostAction.OfRecord -> {
                                            val record = action.record
                                            navigateTo(
                                                recordDestination(
                                                    referringRouteOption = NavigationAction.ReferringRouteOption.Parent,
                                                    sharedElementPrefix = action.sharedElementPrefix(
                                                        prefix = state.sharedElementPrefix,
                                                    ),
                                                    record = record,
                                                ),
                                            )
                                        }

                                        is PostAction.OfMedia -> {
                                            navigateTo(
                                                galleryDestination(
                                                    post = action.post,
                                                    media = action.media,
                                                    startIndex = action.index,
                                                    sharedElementPrefix = state.sharedElementPrefix.withEmbeddingPostUriPrefix(
                                                        embeddingPostUri = action.quotingPostUri,
                                                    ),
                                                    otherModels = when {
                                                        action.isMainPost && action.post.uri == state.anchorPost?.uri -> buildList {
                                                            state.source?.let(::add)
                                                            state.referringTimelineCursors?.let(::add)
                                                        }
                                                        else -> emptyList()
                                                    },
                                                ),
                                            )
                                        }

                                        is PostAction.OfReply -> {
                                            navigateTo(
                                                if (paneScaffoldState.isSignedOut) signInDestination()
                                                else composePostDestination(
                                                    type = Reply(
                                                        parent = action.post,
                                                    ),
                                                    sharedElementPrefix = state.sharedElementPrefix,
                                                ),
                                            )
                                        }

                                        is PostAction.OfMetadata -> {
                                            when (val postMetadata = action.metadata) {
                                                is PostMetadata.Likes -> navigateTo(
                                                    postLikesDestination(
                                                        profileId = postMetadata.profileId,
                                                        postRecordKey = postMetadata.postRecordKey,
                                                    ),
                                                )

                                                is PostMetadata.Quotes -> navigateTo(
                                                    postQuotesDestination(
                                                        profileId = postMetadata.profileId,
                                                        postRecordKey = postMetadata.postRecordKey,
                                                    ),
                                                )

                                                is PostMetadata.Reposts -> navigateTo(
                                                    postRepostsDestination(
                                                        profileId = postMetadata.profileId,
                                                        postRecordKey = postMetadata.postRecordKey,
                                                    ),
                                                )

                                                is PostMetadata.Gate ->
                                                    if (state.signedInProfileId == postMetadata.postUri.profileId()) {
                                                        items.firstOrNull { it.post.uri == postMetadata.postUri }
                                                            ?.let(threadGateSheetState::show)
                                                    }
                                            }
                                        }

                                        is PostAction.OfInteraction -> {
                                            postInteractionSheetState.onInteraction(action)
                                        }

                                        is PostAction.OfMore -> {
                                            postOptionsSheetState.showOptions(action.post)
                                        }

                                        is PostAction.RecordInteraction ->
                                            actions(Action.RecordInteraction(action))
                                    }
                                }
                            },
                        )
                    },
                )
                // Allow for scrolling to the post selected even if others came before.
                item {
                    Spacer(Modifier.height(400.dp))
                }
            }
        }
    }
}
