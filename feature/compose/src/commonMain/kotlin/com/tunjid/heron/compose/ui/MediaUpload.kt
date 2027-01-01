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

package com.tunjid.heron.compose.ui

import androidx.compose.animation.animateBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Image
import com.tunjid.heron.data.core.models.MediaItem
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.files.RestrictedFile
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.media.video.LocalVideoPlayerController
import com.tunjid.heron.media.video.VideoPlayer
import com.tunjid.heron.media.video.rememberUpdatedVideoPlayerState
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Add
import com.tunjid.heron.ui.icons.regular.DoNotDisturbOn
import com.tunjid.heron.ui.shapes.roundedRectangle
import heron.feature.compose.generated.resources.Res
import heron.feature.compose.generated.resources.alt_text_add
import heron.feature.compose.generated.resources.remove_media
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaUploadItems(
    photos: List<RestrictedFile.Media.Photo>,
    video: RestrictedFile.Media.Video?,
    removeMediaItem: (RestrictedFile.Media) -> Unit,
    onAltClick: (RestrictedFile.Media) -> Unit,
    modifier: Modifier = Modifier,
) = LookaheadScope {
    Box(modifier = modifier) {
        val itemSum = photos.size + if (video == null) 0 else 1
        if (video != null) VideoUpload(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            video = video,
            removeMediaItem = removeMediaItem,
            onAltClick = { onAltClick(video) },
        )
        else FlowRow(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(if (itemSum < 2) 0.6f else 1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = MaxItemsInRow,
        ) {
            photos.forEach {
                key(it.path) {
                    ImageUpload(
                        modifier = Modifier
                            .animateBounds(this@LookaheadScope)
                            .weight(1f)
                            .aspectRatio(
                                ratio = 1f,
                                matchHeightConstraintsFirst = true,
                            ),
                        photo = it,
                        removeMediaItem = removeMediaItem,
                        onAltClick = { onAltClick(it) },
                    )
                }
            }
            val remainder = photos.size % MaxItemsInRow
            if (photos.size > MaxItemsInRow && remainder != 0) repeat(MaxItemsInRow - remainder) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(
                            ratio = 1f,
                            matchHeightConstraintsFirst = true,
                        ),
                )
            }
        }
    }
}

@Composable
private fun ImageUpload(
    photo: RestrictedFile.Media.Photo,
    removeMediaItem: (RestrictedFile.Media) -> Unit,
    onAltClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MediaUpload(
        modifier = modifier,
        media = photo,
        removeMediaItem = removeMediaItem,
        onAltClick = onAltClick,
        content = {
            AsyncImage(
                modifier = Modifier
                    .matchParentSize(),
                args = ImageArgs(
                    item = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    shape = MediaUploadItemShape,
                ),
            )
        },
    )
}

@Composable
private fun VideoUpload(
    video: RestrictedFile.Media.Video,
    removeMediaItem: (RestrictedFile.Media) -> Unit,
    onAltClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MediaUpload(
        modifier = modifier,
        media = video,
        removeMediaItem = removeMediaItem,
        onAltClick = onAltClick,
        content = {
            video.path?.let { videoPath ->
                val videoPlayerController = LocalVideoPlayerController.current
                val videoPlayerState = videoPlayerController.rememberUpdatedVideoPlayerState(
                    videoUrl = videoPath,
                    thumbnail = null,
                    shape = MediaUploadItemShape,
                )
                VideoPlayer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    state = videoPlayerState,
                )
                LaunchedEffect(video) {
                    videoPlayerController.play(videoPath)
                    snapshotFlow { videoPlayerState.hasRenderedFirstFrame }
                        .first(true::equals)
                    videoPlayerController.pauseActiveVideo()
                }
            }
        },
    )
}

@Composable
private fun MediaUpload(
    media: RestrictedFile.Media,
    removeMediaItem: (RestrictedFile.Media) -> Unit,
    onAltClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier,
    ) {
        content()
        Icon(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-8).dp, y = 8.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = CircleShape,
                )
                .size(32.dp)
                .clip(CircleShape)
                .clickable { removeMediaItem(media) },
            imageVector = HeronIcons.Regular.DoNotDisturbOn,
            contentDescription = stringResource(Res.string.remove_media),
        )
        AltTextButton(
            modifier = Modifier
                .align(Alignment.BottomEnd),
            onClick = onAltClick,
        )
    }
}

@Composable
internal fun PublishedMediaItems(
    items: List<MediaItem>,
    onAltClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth(if (items.size < 2) 0.6f else 1f),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = MaxItemsInRow,
    ) {
        items.forEachIndexed { index, item ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(
                        ratio = 1f,
                        matchHeightConstraintsFirst = true,
                    ),
            ) {
                AsyncImage(
                    modifier = Modifier
                        .matchParentSize(),
                    args = ImageArgs(
                        url = when (item) {
                            is Image -> item.thumb.uri
                            is Video -> item.thumbnail?.uri
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        shape = MediaUploadItemShape,
                    ),
                )
                AltTextButton(
                    modifier = Modifier
                        .align(Alignment.BottomEnd),
                    onClick = { onAltClick(index) },
                )
            }
        }
        val remainder = items.size % MaxItemsInRow
        if (items.size > MaxItemsInRow && remainder != 0) repeat(MaxItemsInRow - remainder) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(
                        ratio = 1f,
                        matchHeightConstraintsFirst = true,
                    ),
            )
        }
    }
}

@Composable
private fun AltTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addAltTextContentDescription = stringResource(Res.string.alt_text_add)
    Row(
        modifier = modifier
            .offset(x = (-8).dp, y = (-8).dp)
            .background(
                color = Color.Black.copy(alpha = 0.6f),
                shape = CircleShape,
            )
            .padding(horizontal = 8.dp)
            .height(32.dp)
            .clip(CircleShape)
            .semantics { contentDescription = addAltTextContentDescription }
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Icon(
            modifier = Modifier
                .size(16.dp),
            imageVector = HeronIcons.Regular.Add,
            contentDescription = null,
        )
        Text(
            modifier = Modifier,
            text = AltTextSymbol,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

internal val MediaUploadItemShape = PolygonShape.roundedRectangle(0.1f)
private const val AltTextSymbol = "ALT"

private const val MaxItemsInRow = 4
