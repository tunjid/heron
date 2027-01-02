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

package com.tunjid.heron.notifications.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.isRestricted
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.PostAction
import com.tunjid.heron.timeline.ui.profile.ProfileViewerState
import com.tunjid.heron.ui.CountDown
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.KeyboardArrowDown
import com.tunjid.heron.ui.modifiers.shapedClickable
import com.tunjid.heron.ui.shapes.Circle
import com.tunjid.heron.ui.skippableBoundsTransform
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun NotificationAggregateScaffold(
    paneTransitionScope: PaneTransitionScope,
    item: NotificationItem,
    profiles: List<ProfileWithViewerState>,
    signedInProfileId: ProfileId?,
    onProfileClick: (NotificationItem, Profile) -> Unit,
    onViewerStateClick: (ProfileWithViewerState) -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onPostMediaClick: (NotificationItem.OfPost, Embed.Media, Int, Post?) -> Unit = { _, _, _, _ -> },
    onLinkTargetClick: (NotificationItem, LinkTarget) -> Unit = { _, _ -> },
    onEmbeddedRecordClick: (NotificationItem.OfPost, Record, Post?) -> Unit = { _, _, _ -> },
    onQuotedProfileClick: (NotificationItem.OfPost, Post, Profile) -> Unit = { _, _, _ -> },
    onPostInteraction: (NotificationItem.OfPost, PostAction.Options) -> Unit = { _, _ -> },
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.width(UiTokens.avatarSize),
                contentAlignment = Alignment.TopCenter,
            ) {
                icon()
            }
            Spacer(Modifier.height(8.dp))
            if (!item.isRead) Badge(Modifier.size(4.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // TODO: Consider moving this to the VM.
            var isExpanded by rememberSaveable { mutableStateOf(false) }

            val expansionCountDown = remember { CountDown() }
            val boundsTransform = remember {
                skippableBoundsTransform(
                    delegate = paneTransitionScope.childBoundsTransform,
                    skip = expansionCountDown::lapsed,
                )
            }
            val onExpansionToggle: (Boolean) -> Unit = { expanded ->
                expansionCountDown.reset()
                isExpanded = expanded
            }

            val renderedProfiles = remember(profiles) {
                when (profiles.size) {
                    in 0..6 -> profiles
                    else -> profiles.take(6)
                }
            }
            val expandButton = remember {
                movableContentWithReceiverOf<PaneTransitionScope, Boolean> { expanded ->
                    ExpandButton(
                        isExpanded = expanded,
                        boundsTransform = boundsTransform,
                        onExpansionToggle = onExpansionToggle,
                    )
                }
            }
            // The movable content below is remembered once, so read these through state.
            val currentSignedInProfileId by rememberUpdatedState(signedInProfileId)
            val currentOnViewerStateClick by rememberUpdatedState(onViewerStateClick)
            val items = remember {
                movableContentWithReceiverOf<
                    PaneTransitionScope,
                    Boolean,
                    NotificationItem,
                    List<ProfileWithViewerState>,
                    >
                { isExpanded, item, renderedProfiles ->
                    ExpandableProfiles(
                        isExpanded = isExpanded,
                        item = item,
                        renderedProfiles = renderedProfiles,
                        boundsTransform = boundsTransform,
                        signedInProfileId = currentSignedInProfileId,
                        onProfileClick = onProfileClick,
                        onViewerStateClick = currentOnViewerStateClick,
                    )
                }
            }
            with(paneTransitionScope) {
                Box(
                    modifier = Modifier
                        .animateBounds(
                            lookaheadScope = this,
                            boundsTransform = boundsTransform,
                        )
                        .clip(ExpandableAvatarRowShape),
                ) {
                    if (isExpanded) Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onExpansionToggle(!isExpanded) },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (renderedProfiles.size > 1) expandButton(isExpanded)
                        items(isExpanded, item, renderedProfiles)
                    }
                    else Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onExpansionToggle(!isExpanded) },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(isExpanded, item, renderedProfiles)
                        Spacer(Modifier.weight(1f))
                        if (renderedProfiles.size > 1) expandButton(isExpanded)
                    }
                }
            }
            Column(
                modifier = Modifier.animateBounds(
                    lookaheadScope = paneTransitionScope,
                    boundsTransform = boundsTransform,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                content()
                if (item is NotificationItem.OfPost) {
                    NotificationEmbed(
                        item = item,
                        paneTransitionScope = paneTransitionScope,
                        onLinkTargetClick = onLinkTargetClick,
                        onPostMediaClick = onPostMediaClick,
                        onEmbeddedRecordClick = onEmbeddedRecordClick,
                        onQuotedProfileClick = onQuotedProfileClick,
                        onPostInteraction = onPostInteraction,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaneTransitionScope.ExpandButton(
    isExpanded: Boolean,
    boundsTransform: BoundsTransform,
    onExpansionToggle: (Boolean) -> Unit,
) {
    val rotationState = animateFloatAsState(if (isExpanded) 180f else 0f)
    IconButton(
        modifier = Modifier
            .animateBounds(
                lookaheadScope = this@ExpandButton,
                boundsTransform = boundsTransform,
            )
            .size(32.dp)
            .graphicsLayer {
                rotationZ = rotationState.value
            },
        onClick = {
            onExpansionToggle(!isExpanded)
        },
        content = {
            Icon(
                imageVector = HeronIcons.Regular.KeyboardArrowDown,
                contentDescription = null,
            )
        },
    )
}

@Composable
private fun PaneTransitionScope.ExpandableProfiles(
    isExpanded: Boolean,
    item: NotificationItem,
    renderedProfiles: List<ProfileWithViewerState>,
    boundsTransform: BoundsTransform,
    signedInProfileId: ProfileId?,
    onProfileClick: (NotificationItem, Profile) -> Unit,
    onViewerStateClick: (ProfileWithViewerState) -> Unit,
) {
    renderedProfiles.forEach { profileWithViewerState ->
        val profile = profileWithViewerState.profile
        val viewerState = profileWithViewerState.viewerState
        Row(
            modifier = Modifier.animateBounds(
                lookaheadScope = this@ExpandableProfiles,
                boundsTransform = boundsTransform,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaneStickySharedElement(
                boundsTransform = sharedElementBoundsTransform,
                modifier = Modifier
                    .size(ExpandableAvatarSize)
                    .clip(CircleShape)
                    .shapedClickable(CircleShape) {
                        onProfileClick(item, profile)
                    },
                sharedContentState = rememberSharedContentState(
                    key = item.avatarSharedElementKey(profile),
                ),
            ) {
                AsyncImage(
                    modifier = Modifier
                        .fillParentAxisIfFixedOrWrap(),
                    args = ImageArgs(
                        url = profile.avatar?.uri,
                        contentScale = ContentScale.Crop,
                        contentDescription = profile.displayName ?: profile.handle.id,
                        shape = PolygonShape.Circle,
                    ),
                )
            }
            AnimatedVisibility(
                modifier = Modifier
                    // Not filled, so the collapsed row of avatars keeps its width.
                    .weight(
                        weight = 1f,
                        fill = false,
                    ),
                visible = isExpanded,
                exit = fadeOut(),
            ) {
                Text(
                    modifier = Modifier
                        // Fill max width is needed so the text measuring doesn't cause
                        // animation glitches. This is also why the link is used for clicking
                        // as opposed to the full text.
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    text = remember {
                        buildAnnotatedString {
                            val profileText = profile.displayName ?: ""
                            append(profileText)
                            addLink(
                                clickable = LinkAnnotation.Clickable(profileText) {
                                    onProfileClick(item, profile)
                                },
                                start = 0,
                                end = profileText.length,
                            )
                        }
                    },
                    overflow = TextOverflow.Visible,
                    maxLines = 1,
                )
            }
            AnimatedVisibility(
                visible = isExpanded &&
                    viewerState != null &&
                    profile.did != signedInProfileId &&
                    !viewerState.isRestricted,
                exit = fadeOut(),
            ) {
                ProfileViewerState(
                    viewerState = viewerState,
                    isSignedInProfile = false,
                    onClick = {
                        onViewerStateClick(profileWithViewerState)
                    },
                )
            }
        }
    }
}

@Composable
internal fun notificationText(
    item: NotificationItem,
    singularResource: StringResource,
    pluralResource: PluralStringResource,
): String {
    val profileText = item.firstActorText()
    if (item.count <= 1) return stringResource(singularResource, profileText)
    // The plural names the first actor and the rest are counted as "others".
    val otherCount = (item.count - 1).toInt()
    return pluralStringResource(
        pluralResource,
        otherCount,
        profileText,
        otherCount,
    )
}

internal fun NotificationItem.firstActorText(): String =
    actors.firstOrNull()
        ?.profile
        ?.let { it.displayName ?: "@${it.handle}" }
        ?: ""

internal fun NotificationItem.avatarSharedElementKey(
    profile: Profile,
): String = "${sharedElementPrefix()}-${profile.did.id}"

internal fun NotificationItem.sharedElementPrefix(): String = "notification-$tabKey-$id"

private val ExpandableAvatarSize = 32.dp
private val ExpandableAvatarRowShape = RoundedCornerShape(8.dp)
