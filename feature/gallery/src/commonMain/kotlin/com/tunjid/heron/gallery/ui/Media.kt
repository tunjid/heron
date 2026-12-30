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

package com.tunjid.heron.gallery.ui

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.ProfileViewerState
import com.tunjid.heron.data.core.models.path
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.gallery.Action
import com.tunjid.heron.gallery.GalleryItem
import com.tunjid.heron.gallery.posterSharedElementPrefix
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.media.video.LocalVideoPlayerController
import com.tunjid.heron.media.video.VideoPlayer
import com.tunjid.heron.media.video.VideoPlayerController
import com.tunjid.heron.media.video.VideoStill
import com.tunjid.heron.media.video.rememberUpdatedVideoPlayerState
import com.tunjid.heron.sheets.postinteractions.PostInteractionsSheetState
import com.tunjid.heron.sheets.postoptions.PostOptionsSheetState
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.post.MediaPostInteractions
import com.tunjid.heron.timeline.ui.post.PostText
import com.tunjid.heron.timeline.ui.post.sharedElementKey
import com.tunjid.heron.timeline.ui.profile.ProfileWithViewerState
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.ui.ScrimmedContent
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.automirrored.VolumeOff
import com.tunjid.heron.ui.icons.automirrored.VolumeUp
import com.tunjid.heron.ui.icons.regular.Close
import com.tunjid.heron.ui.isPrimaryOrActive
import com.tunjid.heron.ui.modifiers.ifTrue
import com.tunjid.heron.ui.modifiers.shapedClickable
import com.tunjid.heron.ui.scaffold.navigation.NavigationAction
import com.tunjid.heron.ui.scaffold.navigation.pathDestination
import com.tunjid.heron.ui.scaffold.navigation.profileDestination
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.shapes.Rectangle
import com.tunjid.heron.ui.text.CommonStrings
import com.tunjid.treenav.compose.UpdatedMovableStickySharedElementOf
import heron.feature.gallery.generated.resources.Res
import heron.feature.gallery.generated.resources.collapse_alt_text
import heron.feature.gallery.generated.resources.expand_alt_text
import heron.feature.gallery.generated.resources.mute_video
import heron.feature.gallery.generated.resources.unmute_video
import heron.ui.core.generated.resources.close
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GalleryImage(
    scaffoldState: PaneScaffoldState,
    item: GalleryItem.Media.Photo,
    postUri: PostUri,
    sharedElementPrefix: String,
    modifier: Modifier = Modifier,
    isInViewport: (GalleryItem.Media) -> Boolean,
) {
    scaffoldState.UpdatedMovableStickySharedElementOf(
        modifier = modifier,
        sharedContentState = with(scaffoldState) {
            rememberSharedContentState(
                key = item.image.sharedElementKey(
                    prefix = sharedElementPrefix,
                    postUri = postUri,
                ),
                config = viewportSharedContentConfig(
                    item,
                    isInViewport,
                ),
            )
        },
        state = remember(item.image) {
            ImageArgs(
                url = item.image.fullsize.uri,
                thumbnailUrl = item.image.thumb.uri,
                contentDescription = item.image.alt,
                contentScale = ContentScale.Crop,
                shape = PolygonShape.Rectangle,
            )
        },
        sharedElement = { args, innerModifier ->
            AsyncImage(
                modifier = innerModifier,
                args = args,
            )
        },
    )
}

@Composable
internal fun GalleryVideo(
    paneTransitionScope: PaneScaffoldState,
    item: GalleryItem.Media.Video,
    postUri: PostUri,
    sharedElementPrefix: String,
    modifier: Modifier = Modifier,
    isInViewport: (GalleryItem.Media) -> Boolean,
) {
    val videoPlayerState = LocalVideoPlayerController.current.rememberUpdatedVideoPlayerState(
        videoUrl = item.video.playlist.uri,
        thumbnail = item.video.thumbnail?.uri,
        shape = PolygonShape.Rectangle,
    )
    if (!paneTransitionScope.isPrimaryOrActive) VideoStill(
        modifier = modifier,
        state = videoPlayerState,
    )
    else paneTransitionScope.UpdatedMovableStickySharedElementOf(
        modifier = modifier,
        sharedContentState = with(paneTransitionScope) {
            rememberSharedContentState(
                key = item.video.sharedElementKey(
                    prefix = sharedElementPrefix,
                    postUri = postUri,
                ),
                config = viewportSharedContentConfig(
                    item,
                    isInViewport,
                ),
            )
        },
        state = videoPlayerState,
        alternateOutgoingSharedElement = { state, innerModifier ->
            VideoStill(
                modifier = innerModifier,
                state = state,
            )
        },
        sharedElement = { state, innerModifier ->
            VideoPlayer(
                modifier = innerModifier,
                state = state,
            )
        },
    )
}

@Composable
internal fun MediaActions(
    media: GalleryItem.Media,
    imageDownloadState: ImageDownloadState,
    videoPlayerController: VideoPlayerController,
    onCloseClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            modifier = Modifier
                .size(OverlayIconSize)
                .shapedClickable(
                    shape = CircleShape,
                    onClick = onCloseClicked,
                ),
            imageVector = HeronIcons.Regular.Close,
            tint = OverlayIconTint,
            contentDescription = stringResource(CommonStrings.close),
        )
        when (media) {
            is GalleryItem.Media.Photo -> imageDownloadState.DownloadButton(media)
            is GalleryItem.Media.Video -> videoPlayerController.MuteButton()
        }
    }
}

@Composable
internal fun MediaCreatorAndDescription(
    signedInProfileId: ProfileId?,
    item: GalleryItem,
    media: GalleryItem.Media,
    paneScaffoldState: PaneScaffoldState,
    modifier: Modifier = Modifier,
    actions: (Action) -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val viewedProfileId = item.post.author.did
        MediaPoster(
            post = item.post,
            signedInProfileId = signedInProfileId,
            viewerState = item.viewerState,
            sharedElementPrefix = item.posterSharedElementPrefix,
            paneScaffoldState = paneScaffoldState,
            onProfileClicked = { post ->
                actions(
                    Action.Navigate.To(
                        profileDestination(
                            profile = post.author,
                            avatarSharedElementKey = post.avatarSharedElementKey(
                                prefix = item.posterSharedElementPrefix,
                            ),
                            referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                        ),
                    ),
                )
            },
            onViewerStateToggled = remember(signedInProfileId, viewedProfileId) {
                { viewerState ->
                    signedInProfileId?.let {
                        actions(
                            Action.ToggleViewerState(
                                signedInProfileId = it,
                                viewedProfileId = viewedProfileId,
                                following = viewerState?.following,
                                followedBy = viewerState?.followedBy,
                            ),
                        )
                    }
                }
            },
        )
        GalleryText(
            post = item.post,
            paneScaffoldState = paneScaffoldState,
            onClick = {},
            onLinkTargetClicked = { _, target ->
                if (target is LinkTarget.Navigable) actions(
                    Action.Navigate.To(
                        pathDestination(
                            path = target.path,
                            referringRouteOption = NavigationAction.ReferringRouteOption.Current,
                        ),
                    ),
                )
            },
        )
        val altText = when (media) {
            is GalleryItem.Media.Photo -> media.image.alt
            is GalleryItem.Media.Video -> media.video.alt
        }
        if (!altText.isNullOrBlank()) MediaAltText(
            modifier = Modifier
                .fillMaxWidth(),
            altText = altText,
        )
    }
}

@Composable
private fun MediaAltText(
    altText: String,
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember(altText) { mutableStateOf(false) }
    var hasOverflow by remember(altText) { mutableStateOf(false) }
    val scrollState = remember(altText) { ScrollState(initial = 0) }

    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val maxExpandedHeight = with(density) {
        (windowInfo.containerSize.height * MaxExpandedAltTextHeightFraction).toDp()
    }

    ElevatedCard(
        modifier = modifier
            .animateContentSize(),
    ) {
        Text(
            modifier = Modifier
                .ifTrue(isExpanded) {
                    heightIn(max = maxExpandedHeight)
                }
                .clickable(
                    enabled = isExpanded || hasOverflow,
                    onClickLabel = stringResource(
                        if (isExpanded) Res.string.collapse_alt_text
                        else Res.string.expand_alt_text,
                    ),
                    onClick = { isExpanded = !isExpanded },
                )
                .ifTrue(isExpanded) {
                    verticalScroll(scrollState)
                }
                .padding(
                    horizontal = 12.dp,
                    vertical = 8.dp,
                ),
            text = altText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines =
            if (isExpanded) Int.MAX_VALUE
            else CollapsedAltTextMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!isExpanded) hasOverflow = result.hasVisualOverflow
            },
        )
    }
}

@Composable
internal fun MediaOverlayBox(
    media: GalleryItem.Media,
    isVisible: () -> Boolean,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(item: GalleryItem.Media) -> Unit,
) {
    ScrimmedContent {
        val zIndex by remember {
            derivedStateOf {
                when {
                    // When animating in, raise the z index of the overlay
                    isVisible() -> VisibleOverlayZIndex
                    // Only when fully transparent is the zIndex dropped below the actual media
                    alpha() == 0f -> InVisibleOverlayZIndex
                    // Animating out, keep on top
                    else -> VisibleOverlayZIndex
                }
            }
        }

        // The Overlay is stateful, so it should not be removed from the composition.
        // So instead of AnimatedVisibility, alpha and zIndices are  manipulated.
        Box(
            modifier = modifier
                .zIndex(zIndex)
                .fillMaxSize()
                .graphicsLayer {
                    this.alpha = alpha()
                }
                .background(color = Color.Black.copy(alpha = 0.8f)),
            content = {
                content(media)
            },
        )
    }
}

@Composable
internal fun MediaPoster(
    post: Post?,
    signedInProfileId: ProfileId?,
    viewerState: ProfileViewerState?,
    sharedElementPrefix: String,
    paneScaffoldState: PaneScaffoldState,
    onProfileClicked: (Post) -> Unit,
    onViewerStateToggled: (ProfileViewerState?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (post == null) return

    ProfileWithViewerState(
        modifier = modifier,
        paneTransitionScope = paneScaffoldState,
        signedInProfileId = signedInProfileId,
        profile = post.author,
        viewerState = viewerState,
        profileSharedElementKey = {
            post.avatarSharedElementKey(sharedElementPrefix)
        },
        onProfileClicked = {
            onProfileClicked(post)
        },
        onViewerStateClicked = onViewerStateToggled,
    )
}

@Composable
private fun GalleryText(
    post: Post?,
    paneScaffoldState: PaneScaffoldState,
    onClick: () -> Unit,
    onLinkTargetClicked: (Post, LinkTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (post == null) return

    PostText(
        modifier = modifier,
        post = post,
        sharedElementPrefix = UnmatchedPrefix,
        paneTransitionScope = paneScaffoldState,
        maxLines = 3,
        onClick = onClick,
        onLinkTargetClicked = onLinkTargetClicked,
    )
}

@Composable
internal fun MediaInteractions(
    media: GalleryItem.Media,
    imageDownloadState: ImageDownloadState,
    videoPlayerController: VideoPlayerController,
    actions: (Action) -> Unit,
    item: GalleryItem,
    paneScaffoldState: PaneScaffoldState,
    showEngagementMetrics: Boolean,
    postInteractionSheetState: PostInteractionsSheetState,
    postOptionsSheetState: PostOptionsSheetState,
    commentsState: CommentsState,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.SpaceBetween,
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    MediaActions(
        modifier = Modifier
            .weight(1f)
            .padding(bottom = 8.dp),
        media = media,
        imageDownloadState = imageDownloadState,
        videoPlayerController = videoPlayerController,
        onCloseClicked = {
            actions(Action.Navigate.Pop)
        },
    )
    MediaPostInteractions(
        post = item.post,
        iconSize = OverlayIconSize,
        uncheckedTint = OverlayIconTint,
        sharedElementPrefix = UnmatchedPrefix,
        showEngagementMetrics = showEngagementMetrics,
        paneTransitionScope = paneScaffoldState,
        onInteraction = { interaction ->
            when (interaction) {
                is PostAction.OfInteraction -> postInteractionSheetState.onInteraction(
                    interaction,
                )
                is PostAction.OfMetadata -> Unit
                is PostAction.OfMore -> postOptionsSheetState.showOptions(
                    interaction.post,
                )
                is PostAction.OfReply -> {
                    commentsState.expand()
                    actions(
                        Action.LoadComments(
                            post = item.post,
                            order = null,
                        ),
                    )
                }
            }
        },
    )
}

@Composable
private fun viewportSharedContentConfig(
    media: GalleryItem.Media,
    isInViewport: (GalleryItem.Media) -> Boolean,
): SharedTransitionScope.SharedContentConfig {
    val updatedIsInViewport = rememberUpdatedState(isInViewport)
    return remember(media) {
        object : SharedTransitionScope.SharedContentConfig {
            override val SharedTransitionScope.SharedContentState.isEnabled: Boolean
                get() = updatedIsInViewport.value(media)
        }
    }
}

@Composable
private fun VideoPlayerController.MuteButton(
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector =
        if (isMuted) HeronIcons.AutoMirrored.VolumeOff
        else HeronIcons.AutoMirrored.VolumeUp,
        contentDescription = stringResource(
            if (isMuted) Res.string.mute_video
            else Res.string.unmute_video,
        ),
        tint = OverlayIconTint,
        modifier = modifier
            .size(OverlayIconSize)
            .shapedClickable(CircleShape) {
                isMuted = !isMuted
            },
    )
}

internal val OverlayIconSize = 36.dp

internal val OverlayIconTint = Color.LightGray

private const val UnmatchedPrefix = "UnmatchedPrefix"
private const val CollapsedAltTextMaxLines = 8
private const val MaxExpandedAltTextHeightFraction = 0.5f
private const val VisibleOverlayZIndex = 1f
private const val InVisibleOverlayZIndex = -1f
