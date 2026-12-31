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

package com.tunjid.heron.compose

import androidx.compose.animation.animateBounds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.PolygonShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.tunjid.heron.compose.ui.MediaAltTextSheetState
import com.tunjid.heron.compose.ui.MediaAltTextSheetState.Companion.rememberMediaAltTextSheetState
import com.tunjid.heron.compose.ui.MediaUploadItems
import com.tunjid.heron.compose.ui.PublishedMediaItems
import com.tunjid.heron.data.core.models.AppliedLabels
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.FeedList
import com.tunjid.heron.data.core.models.Labeler
import com.tunjid.heron.data.core.models.LinkPreview
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.models.MediaList
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.StarterPack
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.models.contentDescription
import com.tunjid.heron.data.core.models.externalEmbeddedRecord
import com.tunjid.heron.data.core.models.nativeEmbeddedRecord
import com.tunjid.heron.data.core.models.primaryRecord
import com.tunjid.heron.data.core.types.Uri
import com.tunjid.heron.data.files.RestrictedFile
import com.tunjid.heron.media.images.AsyncImage
import com.tunjid.heron.media.images.ImageArgs
import com.tunjid.heron.timeline.ui.PostActions
import com.tunjid.heron.timeline.ui.post.ExternalEmbedPreview
import com.tunjid.heron.timeline.ui.post.PostEmbed
import com.tunjid.heron.timeline.ui.profile.ProfileName
import com.tunjid.heron.timeline.ui.profile.ProfileSearchResults
import com.tunjid.heron.timeline.utilities.EmbeddedRecord
import com.tunjid.heron.timeline.utilities.avatarSharedElementKey
import com.tunjid.heron.ui.AvatarSize
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.detectActiveLink
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Close
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.shapes.Circle
import com.tunjid.heron.ui.text.CommonStrings
import com.tunjid.heron.ui.text.formatTextPost
import com.tunjid.heron.ui.text.insertMention
import com.tunjid.heron.ui.text.links
import com.tunjid.treenav.compose.UpdatedMovableStickySharedElementOf
import heron.feature.compose.generated.resources.Res
import heron.feature.compose.generated.resources.edit_time_left
import heron.feature.compose.generated.resources.edit_window_closed
import heron.feature.compose.generated.resources.remove_link_preview
import heron.feature.compose.generated.resources.remove_quoted_post
import heron.feature.compose.generated.resources.remove_shared_record
import heron.ui.core.generated.resources.record_feed
import heron.ui.core.generated.resources.record_labeler
import heron.ui.core.generated.resources.record_list
import heron.ui.core.generated.resources.record_starter_pack
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ComposeScreen(
    paneScaffoldState: PaneScaffoldState,
    state: State,
    modifier: Modifier = Modifier,
    actions: (Action) -> Unit,
) {
    val scrollState = rememberScrollState()
    val altTextSheetState = rememberMediaAltTextSheetState(
        onAltTextSave = { target, altText ->
            when (target) {
                is MediaAltTextSheetState.Target.Upload -> actions(
                    Action.EditMedia.UpdateMedia(target.media.withAltText(altText)),
                )
                is MediaAltTextSheetState.Target.Published -> actions(
                    Action.EditAltText(
                        index = target.index,
                        altText = altText,
                    ),
                )
            }
        },
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
    ) {
        val postText = state.postText
        ReplyingTo(
            paneTransitionScope = paneScaffoldState,
            type = state.postType,
            sharedElementPrefix = state.sharedElementPrefix,
        )
        (state.postType as? Post.Create.Edit)?.let { edit ->
            EditTimeLeft(
                modifier = Modifier
                    .padding(horizontal = 16.dp),
                closesAt = edit.closesAt,
            )
        }
        Post(
            paneScaffoldState = paneScaffoldState,
            signedInProfile = state.signedInProfile,
            postText = postText,
            embeddedRecord = state.embeddedRecord,
            linkPreview = state.linkPreview,
            isLoadingLinkPreview = state.isLoadingLinkPreview,
            photos = state.photos,
            video = state.video,
            paneTransitionScope = paneScaffoldState,
            onPostTextChange = { actions(Action.PostTextChanged(it)) },
            onMentionDetect = {
                if (!state.isEditing) actions(Action.SearchProfiles(it))
            },
            onRemoveUriClick = {
                actions(Action.RemoveDetectedUri(it))
            },
            onUriDetect = { uri ->
                when (uri) {
                    state.embeddedRecord?.embeddableRecordUri?.uri -> Unit
                    state.linkPreview?.embed?.uri?.uri -> Unit
                    state.dismissedUri?.uri -> Unit
                    else -> if (state.canReplaceLinkPreview) actions(Action.UriDetected(uri))
                }
            },
            removeMediaItem = { item ->
                actions(Action.EditMedia.RemoveMedia(item))
            },
            onAltClick = { item ->
                altTextSheetState.editAltText(
                    target = MediaAltTextSheetState.Target.Upload(item),
                )
            },
        )
        (state.postType as? Post.Create.Edit)?.let { edit ->
            val mediaItems = edit.mediaItems
            if (mediaItems.isNotEmpty()) PublishedMediaItems(
                modifier = Modifier
                    .padding(horizontal = 16.dp),
                items = mediaItems,
                onAltClick = { index ->
                    altTextSheetState.editAltText(
                        target = MediaAltTextSheetState.Target.Published(
                            index = index,
                            item = mediaItems[index],
                            altText = edit.altText(index = index),
                        ),
                    )
                },
            )
            EditedPostEmbed(
                modifier = Modifier
                    .padding(horizontal = 16.dp),
                post = edit.post,
                paneTransitionScope = paneScaffoldState,
            )
        }
        if (state.suggestedProfiles.isNotEmpty()) {
            ProfileSearchResults(
                results = state.suggestedProfiles.take(MAX_SUGGESTED_PROFILES),
                onProfileClick = { profile ->
                    // insert handle into text field
                    actions(
                        Action.PostTextChanged(
                            insertMention(state.postText, profile.handle.id),
                        ),
                    )
                    actions(Action.ClearSuggestions)
                },
            )
        }
        Spacer(
            modifier = Modifier
                .height(56.dp),
        )

        LaunchedEffect(Unit) {
            // Only scroll the scroll state if there's no embed preview.
            snapshotFlow { state.postText.text.length }
                .collect {
                    val hasPreview = state.photos.isNotEmpty() ||
                        state.video != null ||
                        state.linkPreview != null ||
                        state.embeddedRecord != null
                    val isCursorAtEnd = state.postText.selection.start == state.postText.text.length
                    if (scrollState.canScrollForward && isCursorAtEnd && !hasPreview) {
                        scrollState.scrollTo(Int.MAX_VALUE)
                    }
                }
        }
    }
}

@Composable
private fun Post(
    paneScaffoldState: PaneScaffoldState,
    signedInProfile: Profile?,
    postText: TextFieldValue,
    embeddedRecord: Record.Embeddable.Native?,
    linkPreview: LinkPreview?,
    isLoadingLinkPreview: Boolean,
    photos: List<RestrictedFile.Media.Photo>,
    video: RestrictedFile.Media.Video?,
    paneTransitionScope: PaneTransitionScope,
    onPostTextChange: (TextFieldValue) -> Unit,
    onMentionDetect: (String) -> Unit,
    onRemoveUriClick: (Uri) -> Unit,
    onUriDetect: (String) -> Unit,
    removeMediaItem: (RestrictedFile.Media) -> Unit,
    onAltClick: (RestrictedFile.Media) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AuthorAndPost(
            avatar = {
                AsyncImage(
                    modifier = Modifier.size(UiTokens.avatarSize),
                    args = remember(signedInProfile?.avatar) {
                        ImageArgs(
                            url = signedInProfile?.avatar?.uri,
                            contentDescription = signedInProfile?.contentDescription,
                            contentScale = ContentScale.Crop,
                            shape = PolygonShape.Circle,
                        )
                    },
                )
            },
            postContent = {
                PostComposition(
                    modifier = Modifier
                        .fillMaxWidth(),
                    postText = postText,
                    onPostTextChange = onPostTextChange,
                    onMentionDetect = onMentionDetect,
                    onUriDetect = onUriDetect,
                )
            },
        )

        MediaUploadItems(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            photos = photos,
            video = video,
            removeMediaItem = removeMediaItem,
            onAltClick = onAltClick,
        )

        if (photos.isEmpty() && video == null) {
            if (isLoadingLinkPreview && linkPreview == null) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(32.dp),
                )
            }

            linkPreview?.let { preview ->
                Row(
                    modifier = Modifier
                        .animateBounds(paneScaffoldState)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ExternalEmbedPreview(
                        modifier = Modifier
                            .weight(1f),
                        embed = preview.embed,
                        externalRecord = preview.primaryRecord,
                        paneTransitionScope = paneTransitionScope,
                    )
                    FilledTonalIconButton(
                        onClick = {
                            onRemoveUriClick(preview.embed.uri)
                        },
                        content = {
                            Icon(
                                imageVector = HeronIcons.Regular.Close,
                                contentDescription = stringResource(Res.string.remove_link_preview),
                            )
                        },
                    )
                }
            }
        }

        if (embeddedRecord != null) Row(
            modifier = Modifier
                .animateBounds(paneScaffoldState)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            EmbeddedRecord(
                modifier = Modifier
                    .weight(1f),
                record = embeddedRecord,
                appliedLabels = AppliedLabels.Empty,
                sharedElementPrefix = NeverMatchedSharedElementPrefix,
                paneTransitionScope = paneTransitionScope,
                postActions = PostActions.NoOp,
            )
            val contentDescription = when (embeddedRecord) {
                is Labeler -> stringResource(
                    Res.string.remove_shared_record,
                    stringResource(CommonStrings.record_labeler),
                )
                is Post -> stringResource(Res.string.remove_quoted_post)
                is FeedGenerator -> stringResource(
                    Res.string.remove_shared_record,
                    stringResource(CommonStrings.record_feed),
                )
                is FeedList -> stringResource(
                    Res.string.remove_shared_record,
                    stringResource(CommonStrings.record_list),
                )
                is StarterPack -> stringResource(
                    Res.string.remove_shared_record,
                    stringResource(CommonStrings.record_starter_pack),
                )
            }
            FilledTonalIconButton(
                onClick = {
                    onRemoveUriClick(embeddedRecord.embeddableRecordUri)
                },
                content = {
                    Icon(
                        imageVector = HeronIcons.Regular.Close,
                        contentDescription = contentDescription,
                    )
                },
            )
        }
    }
}

@Composable
private fun ReplyingTo(
    paneTransitionScope: PaneTransitionScope,
    type: Post.Create?,
    sharedElementPrefix: String?,
    modifier: Modifier = Modifier,
) {
    when (type) {
        is Post.Create.Mention -> Unit
        is Post.Create.Reply -> AuthorAndPost(
            modifier = modifier,
            avatar = {
                paneTransitionScope.UpdatedMovableStickySharedElementOf(
                    modifier = Modifier
                        .size(AvatarSize),
                    sharedContentState = with(paneTransitionScope) {
                        rememberSharedContentState(
                            key = type.parent.avatarSharedElementKey(sharedElementPrefix),
                        )
                    },
                    state = remember(type.parent.author.avatar) {
                        ImageArgs(
                            url = type.parent.author.avatar?.uri,
                            contentScale = ContentScale.Crop,
                            contentDescription = type.parent.author.displayName
                                ?: type.parent.author.handle.id,
                            shape = PolygonShape.Circle,
                        )
                    },
                    sharedElement = { state, modifier ->
                        AsyncImage(state, modifier)
                    },
                )
            },
            postContent = {
                Column {
                    ProfileName(
                        profile = type.parent.author,
                        ellipsize = true,
                    )
                    Text(text = type.parent.record?.text ?: "")
                }
            },
        )

        Post.Create.Timeline -> Unit
        else -> Unit
    }
}

@Composable
private inline fun AuthorAndPost(
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    postContent: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        avatar()
        postContent()
    }
}

@Composable
private fun PostComposition(
    postText: TextFieldValue,
    onPostTextChange: (TextFieldValue) -> Unit,
    onMentionDetect: (String) -> Unit,
    onUriDetect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textFieldFocusRequester = remember { FocusRequester() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    BasicTextField(
        modifier = modifier
            .focusRequester(textFieldFocusRequester)
            .bringIntoViewRequester(bringIntoViewRequester),
        value = postText,
        onValueChange = {
            val links = it.annotatedString.links()
            val annotated = formatTextPost(
                text = it.text,
                textLinks = links,
            )
            onPostTextChange(
                it.copy(annotatedString = annotated),
            )
            when (val target = links.detectActiveLink(it.selection)) {
                is LinkTarget.UserHandleMention -> onMentionDetect(target.handle.id)
                is LinkTarget.ExternalLink -> onUriDetect(target.uri.uri)
                is LinkTarget.Hashtag -> {
                    // TODO: Implement hashtag search
                }
                else -> Unit
            }
        },
        onTextLayout = {
            val cursorRect = it.getCursorRect(postText.selection.start)
            coroutineScope.launch {
                bringIntoViewRequester.bringIntoView(cursorRect)
            }
        },
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = LocalContentColor.current,
        ),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Default,
        ),
    )

    LaunchedEffect(Unit) {
        textFieldFocusRequester.requestFocus()
    }
}

@Composable
private fun EditTimeLeft(
    closesAt: Instant,
    modifier: Modifier = Modifier,
) {
    val timeLeft by produceState(
        initialValue = closesAt - Clock.System.now(),
        key1 = closesAt,
    ) {
        while (value > Duration.ZERO) {
            delay(1.seconds)
            value = closesAt - Clock.System.now()
        }
    }
    Text(
        modifier = modifier,
        text = when {
            timeLeft > Duration.ZERO -> stringResource(
                Res.string.edit_time_left,
                timeLeft.toComponents { minutes, seconds, _ ->
                    "$minutes:${seconds.toString().padStart(2, '0')}"
                },
            )
            else -> stringResource(Res.string.edit_window_closed)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EditedPostEmbed(
    post: Post,
    paneTransitionScope: PaneTransitionScope,
    modifier: Modifier = Modifier,
) {
    val embed = post.embed.takeUnless { it is MediaList || it is Video }
    if (embed == null && post.nativeEmbeddedRecord == null) return
    PostEmbed(
        modifier = modifier,
        now = remember { Clock.System.now() },
        embed = embed,
        nativeEmbeddedRecord = post.nativeEmbeddedRecord,
        embeddedRecordReference = post.record?.embeddedRecordReference,
        externalEmbeddedRecord = post.externalEmbeddedRecord,
        postUri = post.uri,
        isBlurred = false,
        canUnblur = true,
        blurLabel = "",
        blurIcon = null,
        sharedElementPrefix = NeverMatchedSharedElementPrefix,
        appliedLabels = AppliedLabels.Empty,
        paneTransitionScope = paneTransitionScope,
        onUnblurClick = {},
        onLinkTargetClick = { _, _ -> },
        onPostMediaClick = { _, _, _ -> },
        onEmbeddedRecordClick = { _, _ -> },
        onQuotedProfileClick = { _, _ -> },
        onRecordInteraction = {},
        presentation = Timeline.Presentation.Text.WithEmbed,
    )
}

@OptIn(ExperimentalUuidApi::class)
private val NeverMatchedSharedElementPrefix = Uuid.random().toString()
