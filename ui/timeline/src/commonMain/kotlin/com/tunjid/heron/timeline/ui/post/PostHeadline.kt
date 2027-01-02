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

package com.tunjid.heron.timeline.ui.post

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.types.PostId
import com.tunjid.heron.timeline.ui.TimeDelta
import com.tunjid.heron.timeline.ui.profile.ProfileHandle
import com.tunjid.heron.timeline.ui.profile.ProfileName
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Info
import com.tunjid.heron.ui.modifiers.shapedClickable
import com.tunjid.heron.ui.text.SmallOutlinedText
import heron.ui.timeline.generated.resources.Res
import heron.ui.timeline.generated.resources.edited
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun PostHeadline(
    now: Instant,
    createdAt: Instant,
    editedAt: Instant?,
    author: Profile,
    postId: PostId,
    sharedElementPrefix: String,
    paneTransitionScope: PaneTransitionScope,
    onPostClick: () -> Unit,
    onAuthorClick: () -> Unit,
    onPostEditedClick: () -> Unit,
    modifier: Modifier = Modifier,
) = with(paneTransitionScope) {
    Column(
        modifier = modifier,
    ) {
        val primaryText = author.displayName ?: author.handle.id
        val secondaryText = author.handle.id.takeUnless { it == primaryText }

        Row(
            horizontalArrangement = spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .alignByBaseline()
                    .weight(1f)
                    .clickable { onPostClick() },
            ) {
                PaneStickySharedElement(
                    boundsTransform = sharedElementBoundsTransform,
                    clipInOverlayDuringTransition = paneOverlayClip,
                    sharedContentState = rememberSharedContentState(
                        key = author.rememberTextSharedElementKey(
                            prefix = sharedElementPrefix,
                            postId = postId,
                            text = primaryText,
                        ),
                    ),
                ) {
                    ProfileName(
                        modifier = Modifier
                            .shapedClickable { onAuthorClick() }
                            .padding(horizontal = 2.dp),
                        profile = author,
                    )
                }
            }
            TimeDelta(
                modifier = Modifier.alignByBaseline(),
                delta = now - createdAt,
            )
        }
        if (secondaryText != null) {
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = spacedBy(4.dp)) {
                PaneStickySharedElement(
                    boundsTransform = sharedElementBoundsTransform,
                    clipInOverlayDuringTransition = paneOverlayClip,
                    modifier = Modifier,
                    sharedContentState = rememberSharedContentState(
                        key = author.rememberTextSharedElementKey(
                            prefix = sharedElementPrefix,
                            postId = postId,
                            text = secondaryText,
                        ),
                    ),
                ) {
                    ProfileHandle(
                        modifier = Modifier
                            .shapedClickable { onAuthorClick() }
                            .padding(horizontal = 2.dp),
                        profile = author,
                    )
                }
                Spacer(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onPostClick() },
                )
                if (editedAt != null) PaneStickySharedElement(
                    boundsTransform = sharedElementBoundsTransform,
                    clipInOverlayDuringTransition = paneOverlayClip,
                    modifier = Modifier
                        .align(Alignment.CenterVertically),
                    sharedContentState = rememberSharedContentState(
                        key = author.rememberTextSharedElementKey(
                            prefix = sharedElementPrefix,
                            postId = postId,
                            text = Res.string.edited.key,
                        ),
                    ),
                ) {
                    Row(
                        horizontalArrangement = spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false),
                                onClick = onPostEditedClick,
                            ),
                    ) {
                        Icon(
                            imageVector = HeronIcons.Regular.Info,
                            contentDescription = stringResource(Res.string.edited),
                            modifier = Modifier
                                .size(14.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                        SmallOutlinedText(
                            text = stringResource(Res.string.edited),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Profile.rememberTextSharedElementKey(
    prefix: String,
    postId: PostId,
    text: String,
): String {
    val start = remember(prefix, postId.id) {
        "$prefix-${postId.id}"
    }
    val end = remember(did.id, text) {
        "${did.id}-$text"
    }
    return remember(start, end) {
        "$start-$end"
    }
}
