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

package com.tunjid.heron.timeline.utilities

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunjid.heron.data.core.models.AspectRatio
import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.ExternalEmbed
import com.tunjid.heron.data.core.models.MediaList
import com.tunjid.heron.data.core.models.TimelineItem
import com.tunjid.heron.data.core.models.UnknownEmbed
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.models.aspectRatioOrSquare
import com.tunjid.heron.ui.ScrimmedContent
import com.tunjid.heron.ui.modifiers.blockClickEvents
import com.tunjid.heron.ui.modifiers.blur
import com.tunjid.heron.ui.modifiers.ifTrue
import heron.ui.timeline.generated.resources.Res
import kotlin.math.abs

typealias TimelineStrings = Res.string

val TimelineItem.contentType: String
    get() = when (this) {
        is TimelineItem.Single -> post.embed.postContentType

        is TimelineItem.Threaded -> "threaded"
        is TimelineItem.Loading -> "loading"
        is TimelineItem.Empty -> "empty"
    }

private val Embed?.postContentType: String
    get() = when (this) {
        is Video -> "post-video"
        is MediaList -> "post-media"
        is ExternalEmbed -> "post-link"
        null, UnknownEmbed -> "post"
    }

internal fun Modifier.sensitiveContentBlur(
    shape: Shape,
) = drawWithCache {
    val density = Density(density)
    val color = Color.Black.copy(alpha = 0.5f)
    onDrawWithContent {
        drawContent()
        drawOutline(
            outline = shape.createOutline(
                size = size,
                layoutDirection = layoutDirection,
                density = density,
            ),
            color = color,
        )
    }
}
    .blur(
        shape = shape,
        radius = ::SensitiveContentBlurRadius,
        clip = ::SensitiveContentBlurClip,
        progress = { 1f },
    )

internal fun AspectRatio.bucketedRatio() =
    AspectRatioBuckets.minBy {
        abs(it - aspectRatioOrSquare)
    }

@Composable
internal fun SensitiveContentBox(
    isBlurred: Boolean,
    canUnblur: Boolean,
    label: String,
    icon: ImageVector?,
    onUnblurClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isBlurred: Boolean) -> Unit,
) {
    Box(
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier
                    .ifTrue(
                        predicate = isBlurred,
                        block = Modifier::blockClickEvents,
                    ),
                content = {
                    content(isBlurred)
                },
            )

            if (isBlurred && canUnblur) {
                SensitiveContentButton(
                    modifier = Modifier
                        .align(Alignment.Center),
                    icon = icon,
                    label = label,
                    onClick = onUnblurClick,
                )
            }
        },
    )
}

// The padding after clickable keeps the tap target larger than the visible circle.
@Suppress("ktlint:compose:modifier-clickable-order")
@Composable
internal fun MediaOverlayBackground(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val color = Color.Black.copy(alpha = 0.6f)
    ScrimmedContent {
        Box(
            modifier = modifier
                .clip(CircleShape)
                .clickable {
                    onClick()
                }
                .padding(all = 8.dp)
                .background(
                    color = color,
                    shape = CircleShape,
                )
                .height(24.dp),
        ) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                content = { content() },
            )
        }
    }
}

@Composable
internal fun MediaOverlayText(
    text: String,
    modifier: Modifier = Modifier,
) {
    MediaOverlayBackground(
        modifier = modifier,
    ) {
        BasicText(
            modifier = Modifier
                .padding(horizontal = 8.dp),
            text = text,
            style = MaterialTheme.typography.bodySmall,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = 10.sp,
            ),
            color = Color.Companion::White,
        )
    }
}

@Composable
private fun SensitiveContentButton(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        modifier = modifier,
        onClick = {
            onClick()
        },
        content = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(
                    imageVector = icon,
                    contentDescription = null,
                )
                Text(
                    text = label,
                )
            }
        },
    )
}

private val AspectRatioBuckets = listOf(
    Wide,
    Square,
    Tall,
)

private val SensitiveContentBlurRadius = 120.dp
private const val SensitiveContentBlurClip = true

private const val Wide = 16 / 9f
private const val Square = 1f
private const val Tall = 9 / 16f
