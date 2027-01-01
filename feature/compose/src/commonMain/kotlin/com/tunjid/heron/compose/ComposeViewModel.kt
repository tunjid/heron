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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import com.tunjid.heron.compose.di.ComposeRequest
import com.tunjid.heron.compose.di.composeRequest
import com.tunjid.heron.data.core.models.Cursor
import com.tunjid.heron.data.core.models.CursorQuery
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.Link
import com.tunjid.heron.data.core.models.LinkPreview
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.PostLanguageSelection
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.models.ThreadGate
import com.tunjid.heron.data.core.models.asLinkPreview
import com.tunjid.heron.data.core.types.EmbeddableRecordUri
import com.tunjid.heron.data.core.types.EventUri
import com.tunjid.heron.data.core.types.GenericUri
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.asEmbeddableRecordUriOrNull
import com.tunjid.heron.data.core.types.profileId
import com.tunjid.heron.data.core.types.recordKey
import com.tunjid.heron.data.files.FileManager
import com.tunjid.heron.data.files.RestrictedFile
import com.tunjid.heron.data.ml.language.LanguageDetector
import com.tunjid.heron.data.repository.AuthRepository
import com.tunjid.heron.data.repository.ProfileRepository
import com.tunjid.heron.data.repository.ProfileSearchQuery
import com.tunjid.heron.data.repository.RecordRepository
import com.tunjid.heron.data.repository.UserDataRepository
import com.tunjid.heron.data.utilities.writequeue.Writable
import com.tunjid.heron.data.utilities.writequeue.WriteQueue
import com.tunjid.heron.feature.FeatureWhileSubscribed
import com.tunjid.heron.timeline.utilities.writeStatusMessage
import com.tunjid.heron.ui.scaffold.navigation.NavigationMutation
import com.tunjid.heron.ui.scaffold.navigation.model
import com.tunjid.heron.ui.scaffold.navigation.sharedUri
import com.tunjid.heron.ui.stateproduction.RouteStateHolder
import com.tunjid.heron.ui.text.Memo
import com.tunjid.heron.ui.text.links
import com.tunjid.mutator.coroutines.ActionSuspendingStateMutator
import com.tunjid.mutator.coroutines.actionSuspendingStateMutator
import com.tunjid.mutator.coroutines.launchMutationsIn
import com.tunjid.mutator.coroutines.launchedCollect
import com.tunjid.mutator.coroutines.launchedCollectLatest
import com.tunjid.treenav.strings.Route
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import heron.feature.compose.generated.resources.Res
import heron.feature.compose.generated.resources.edit_already_edited
import heron.feature.compose.generated.resources.edit_links_removed
import heron.feature.compose.generated.resources.edit_window_closed
import heron.feature.compose.generated.resources.saving_draft
import heron.feature.compose.generated.resources.saving_edit
import heron.feature.compose.generated.resources.sending_post
import heron.feature.compose.generated.resources.unsupported_video
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

@Stable
internal interface ComposeStateHolder :
    RouteStateHolder,
    ActionSuspendingStateMutator<Action, State>

@AssistedFactory
fun interface ComposeViewModelInitializer {
    fun invoke(
        scope: CoroutineScope,
        route: Route,
    ): ActualComposeViewModel
}

@Stable
class ActualComposeViewModel(
    mutator: ActionSuspendingStateMutator<Action, State>,
    scope: CoroutineScope,
) : ViewModel(viewModelScope = scope),
    ComposeStateHolder,
    ActionSuspendingStateMutator<Action, State> by mutator {

    @AssistedInject
    constructor(
        navActions: (NavigationMutation) -> Unit,
        authRepository: AuthRepository,
        profileRepository: ProfileRepository,
        userDataRepository: UserDataRepository,
        recordRepository: RecordRepository,
        fileManager: FileManager,
        writeQueue: WriteQueue,
        languageDetector: LanguageDetector,
        @Assisted scope: CoroutineScope,
        @Assisted route: Route,
    ) : this(
        mutator = scope.actionSuspendingStateMutator(
            state = State(route).toSnapshotMutable(),
            started = SharingStarted.WhileSubscribed(FeatureWhileSubscribed),
            producer = { state, actions ->
                launchLoadSignedInProfileMutations(
                    state = state,
                    authRepository = authRepository,
                )
                launchInteractionSettingsMutations(
                    state = state,
                    userDataRepository = userDataRepository,
                )
                launchPostLanguageDefaultMutations(
                    state = state,
                    userDataRepository = userDataRepository,
                )
                launchPostLanguageDetectionMutations(
                    state = state,
                    languageDetector = languageDetector,
                )
                when (val request = route.composeRequest) {
                    is ComposeRequest.Edit -> launchEditedPostMutations(
                        state = state,
                        postUri = request.postUri,
                        recordRepository = recordRepository,
                    )
                    is ComposeRequest.New -> Unit
                }
                launchEmbeddedRecordMutations(
                    state = state,
                    embeddedRecordUri = when (val creationType = route.model<Post.Create.Quote>()) {
                        is Post.Create.Quote -> creationType.interaction.postUri
                        else -> route.sharedUri?.asEmbeddableRecordUriOrNull()
                    },
                    recordRepository = recordRepository,
                )

                actions.launchMutationsIn(
                    productionScope = this,
                    keySelector = Action::key,
                ) {
                    when (val action = type()) {
                        is Action.PostTextChanged -> action.flow.launchPostTextMutations(
                            state = state,
                        )
                        is Action.SetFabExpanded -> action.flow.launchFabExpansionMutations(
                            state = state,
                        )
                        is Action.SetPostLanguages -> action.flow.launchPostLanguageMutations(
                            state = state,
                        )
                        is Action.EditAltText -> action.flow.launchEditAltTextMutations(
                            state = state,
                        )
                        is Action.SnackbarDismissed -> action.flow.launchSnackbarDismissalMutations(
                            state = state,
                        )
                        is Action.UpdateInteractionSettings -> action.flow.launchUpdateInteractionSettingsMutations(
                            state = state,
                        )
                        is Action.EditMedia -> action.flow.launchEditMediaMutations(
                            state = state,
                            fileManager = fileManager,
                        )
                        is Action.CreatePost -> action.flow.launchCreatePostMutations(
                            state = state,
                            navActions = navActions,
                            userDataRepository = userDataRepository,
                            writeQueue = writeQueue,
                            fileManager = fileManager,
                        )
                        is Action.LoadDraft -> action.flow.launchLoadDraftMutations(
                            state = state,
                        )
                        is Action.SaveDraft -> action.flow.launchSaveDraftMutations(
                            state = state,
                            navActions = navActions,
                            writeQueue = writeQueue,
                            fileManager = fileManager,
                        )
                        is Action.SearchProfiles -> action.flow.launchSearchMutations(
                            state = state,
                            profileRepository = profileRepository,
                        )
                        is Action.ClearSuggestions -> action.flow.launchClearSuggestionsMutations(
                            state = state,
                        )
                        is Action.RemoveDetectedUri -> action.flow.launchRemoveDetectedUriMutations(
                            state = state,
                        )
                        is Action.UriDetected -> action.flow.launchEmbedUrlMutations(
                            state = state,
                            recordRepository = recordRepository,
                        )
                        is Action.SelectGif -> action.flow.launchSelectGifMutations(
                            state = state,
                        )
                        is Action.AttachEvent -> action.flow.launchAttachEventMutations(
                            state = state,
                        )
                        is Action.Navigate -> action.flow.collect { navAction ->
                            navActions(navAction.navigationMutation)
                        }
                    }
                }
            },
        ),
        scope = scope,
    )
}

context(productionScope: CoroutineScope)
private fun launchLoadSignedInProfileMutations(
    state: State.Mutable,
    authRepository: AuthRepository,
) = authRepository.signedInUser.launchedCollect {
    state.signedInProfile = it
}

context(productionScope: CoroutineScope)
private fun launchInteractionSettingsMutations(
    state: State.Mutable,
    userDataRepository: UserDataRepository,
) = userDataRepository.preferences.launchedCollect {
    state.interactionsPreference = it.postInteractionSettings
}

context(productionScope: CoroutineScope)
private fun launchPostLanguageDefaultMutations(
    state: State.Mutable,
    userDataRepository: UserDataRepository,
) = userDataRepository.preferences.launchedCollect { preferences ->
    if (state.postLanguages.isEmpty() && !state.languagesManuallySet && !state.isEditing) {
        state.postLanguages = preferences.local.recentPostLanguages
            .firstOrNull()
            ?.tags
            .orEmpty()
    }
}

context(productionScope: CoroutineScope)
private fun launchPostLanguageDetectionMutations(
    state: State.Mutable,
    languageDetector: LanguageDetector,
) = snapshotFlow { state.postText.text }
    .debounce(500.milliseconds)
    .launchedCollectLatest { text ->
        // Auto-detect the language from the text until the user picks one themselves.
        if (state.languagesManuallySet || state.isEditing) return@launchedCollectLatest
        val detectedTag = text
            .takeUnless(String::isBlank)
            ?.let { languageDetector.detectLanguageTag(it) }
            ?: return@launchedCollectLatest
        // Detection can return script/region subtags (e.g. "zh-Hant"); the picker and feeds work
        // in bare language codes, so keep the primary subtag.
        state.postLanguages = listOf(detectedTag.substringBefore('-'))
    }

context(productionScope: CoroutineScope)
private fun launchEditedPostMutations(
    state: State.Mutable,
    postUri: PostUri,
    recordRepository: RecordRepository,
) = recordRepository.embeddableRecord(postUri)
    .filterIsInstance<Post>()
    .launchedCollect { post ->
        state.postType = when (val type = state.postType) {
            is Post.Create.Edit -> type.copy(post = post)
            else -> Post.Create.Edit(post = post)
        }
        // The post passed in may predate stored languages, so take the fresh ones unless the
        // user has already picked some.
        if (!state.languagesManuallySet) state.postLanguages = post.record?.langs.orEmpty()
    }

context(productionScope: CoroutineScope)
private fun launchEmbeddedRecordMutations(
    state: State.Mutable,
    embeddedRecordUri: EmbeddableRecordUri?,
    recordRepository: RecordRepository,
) {
    when (embeddedRecordUri) {
        null -> Unit
        // Posts can't embed events, so share them as a link card to their atmo.rsvp page.
        is EventUri -> productionScope.launch {
            try {
                state.isLoadingLinkPreview = true
                state.linkPreview = recordRepository.externalLinkPreview(
                    Event.atmoRsvpLink(
                        authorId = embeddedRecordUri.profileId(),
                        recordKey = embeddedRecordUri.recordKey,
                    ),
                )
            } finally {
                state.isLoadingLinkPreview = false
            }
        }
        else -> recordRepository.embeddableRecord(embeddedRecordUri).launchedCollect {
            state.embeddedRecord = it as? Record.Embeddable.Native
        }
    }
}

context(productionScope: CoroutineScope)
private fun Flow<Action.UriDetected>.launchEmbedUrlMutations(
    state: State.Mutable,
    recordRepository: RecordRepository,
) = debounce(400.milliseconds)
    .launchedCollectLatest { action ->
        val trimmedUrl = action.url.trimEnd('/', '\n', '\r', ' ')
        when (val uri = trimmedUrl.asEmbeddableRecordUriOrNull()) {
            null -> try {
                // Not an embeddable AT-record; resolve the URL to an external link card preview.
                state.isLoadingLinkPreview = true
                state.linkPreview = recordRepository.externalLinkPreview(GenericUri(action.url))
            } finally {
                state.isLoadingLinkPreview = false
            }
            else -> {
                state.embeddedRecord = recordRepository.embeddableRecord(uri)
                    .firstOrNull() as? Record.Embeddable.Native
            }
        }
    }

context(productionScope: CoroutineScope)
private fun Flow<Action.SelectGif>.launchSelectGifMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.linkPreview = action.gif.asLinkPreview()
}

context(productionScope: CoroutineScope)
private fun Flow<Action.AttachEvent>.launchAttachEventMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    val author = state.signedInProfile ?: return@launchedCollect
    state.event = action.event
    state.linkPreview = action.event.asLinkPreview(
        author = author,
        now = Clock.System.now(),
    )
}

context(productionScope: CoroutineScope)
private fun Flow<Action.PostTextChanged>.launchPostTextMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.postText = action.textFieldValue
}

context(productionScope: CoroutineScope)
private fun Flow<Action.SetFabExpanded>.launchFabExpansionMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.fabExpanded = action.expanded
}

context(productionScope: CoroutineScope)
private fun Flow<Action.SetPostLanguages>.launchPostLanguageMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.postLanguages = action.languages
    state.languagesManuallySet = true
}

context(productionScope: CoroutineScope)
private fun Flow<Action.EditAltText>.launchEditAltTextMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    val edit = state.postType as? Post.Create.Edit ?: return@launchedCollect
    state.postType = edit.withAltText(
        index = action.index,
        altText = action.altText,
    )
}

context(productionScope: CoroutineScope)
private fun Flow<Action.SnackbarDismissed>.launchSnackbarDismissalMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.messages -= action.message
}

context(productionScope: CoroutineScope)
private fun Flow<Action.RemoveDetectedUri>.launchRemoveDetectedUriMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    when (action.uri) {
        state.embeddedRecord?.embeddableRecordUri -> state.embeddedRecord = null
        state.linkPreview?.embed?.uri -> {
            state.linkPreview = null
            state.event = null
        }
        else -> Unit
    }
    state.dismissedUri = action.uri
}

context(productionScope: CoroutineScope)
private fun Flow<Action.UpdateInteractionSettings>.launchUpdateInteractionSettingsMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.interactionsPreference = action.interactionSettingsPreference
}

context(productionScope: CoroutineScope)
private fun Flow<Action.EditMedia>.launchEditMediaMutations(
    state: State.Mutable,
    fileManager: FileManager,
) = launchedCollect { action ->
    // Invoke in IO context as creating media items may perform IO
    val media = withContext(Dispatchers.IO) {
        when (action) {
            is Action.EditMedia.AddPhotos -> action.photos

            is Action.EditMedia.AddVideo -> listOfNotNull(action.video)
                .filter { fileManager.isUploadable(it) }
            is Action.EditMedia.RemoveMedia -> emptyList()
            is Action.EditMedia.UpdateMedia -> listOfNotNull(action.media)
        }
    }
    when (action) {
        is Action.EditMedia.AddPhotos -> {
            state.photos += media.filterIsInstance<RestrictedFile.Media.Photo>()
            state.video = null
        }

        is Action.EditMedia.AddVideo -> when {
            action.video != null && media.isEmpty() ->
                state.messages += Memo.Resource(stringResource = Res.string.unsupported_video)

            else -> {
                state.photos = emptyList()
                state.video = media.filterIsInstance<RestrictedFile.Media.Video>().firstOrNull()
            }
        }

        is Action.EditMedia.RemoveMedia -> {
            state.photos = state.photos.filter { it != action.media }
            state.video = state.video?.takeIf { it != action.media }
        }

        is Action.EditMedia.UpdateMedia -> when (val item = media.firstOrNull()) {
            is RestrictedFile.Media.Photo -> state.photos = state.photos.map { photo ->
                if (photo.path == item.path) item
                else photo
            }

            is RestrictedFile.Media.Video -> state.video = item
            else -> Unit
        }
    }
}

context(productionScope: CoroutineScope)
private fun Flow<Action.CreatePost>.launchCreatePostMutations(
    state: State.Mutable,
    navActions: (NavigationMutation) -> Unit,
    fileManager: FileManager,
    userDataRepository: UserDataRepository,
    writeQueue: WriteQueue,
) = launchedCollect { action ->
    val edit = action.postType as? Post.Create.Edit
    val links = when (edit) {
        null -> action.links
        else -> {
            val problem = edit.problem(now = Clock.System.now())
            if (problem != null) {
                state.messages += Memo.Resource(stringResource = problem)
                return@launchedCollect
            }
            editedLinks(
                originalText = edit.post.record?.text.orEmpty(),
                originalLinks = edit.post.record?.links.orEmpty(),
                editedText = action.text,
            ) ?: run {
                state.messages += Memo.Resource(stringResource = Res.string.edit_links_removed)
                return@launchedCollect
            }
        }
    }
    val postWrite = withContext(Dispatchers.IO) {
        Writable.Create(
            request = if (edit != null) composeRequest(
                authorId = action.authorId,
                text = action.text,
                links = links,
                langs = action.langs,
                reply = null,
                media = emptyList(),
                embeddedRecordReference = null,
                linkPreview = null,
                allowed = null,
                event = null,
                origin = edit,
                fileManager = fileManager,
            ) else composeRequest(
                authorId = action.authorId,
                text = action.text,
                links = action.links,
                langs = action.langs,
                reply = action.postType as? Post.Create.Reply,
                media = action.media,
                embeddedRecordReference = action.embeddedRecordReference,
                linkPreview = action.linkPreview,
                allowed = action.interactionPreference?.threadGateAllowed,
                event = action.event,
                origin = action.sourceDraftId?.let(Post.Create.Origin::Draft),
                fileManager = fileManager,
            ),
        )
    }

    val status = writeQueue.enqueue(postWrite)
    val memo = postWrite.writeStatusMessage(status)
    if (memo != null) state.messages += memo

    if (status !is WriteQueue.Status.Enqueued) return@launchedCollect

    // Remember the languages so the next post defaults to them.
    if (action.langs.isNotEmpty()) userDataRepository.addRecentPostLanguage(
        selection = PostLanguageSelection(tags = action.langs),
    )

    state.messages += Memo.Resource(
        stringResource = if (edit != null) Res.string.saving_edit else Res.string.sending_post,
    )

    // Wait for the user to read the message
    delay(1400.milliseconds)

    navActions(Action.Navigate.Pop.navigationMutation)
}

private fun Post.Create.Edit.problem(
    now: Instant,
): StringResource? = when {
    post.editedAt != null -> Res.string.edit_already_edited
    now >= closesAt -> Res.string.edit_window_closed
    else -> null
}

context(productionScope: CoroutineScope)
private fun Flow<Action.SaveDraft>.launchSaveDraftMutations(
    state: State.Mutable,
    navActions: (NavigationMutation) -> Unit,
    fileManager: FileManager,
    writeQueue: WriteQueue,
) = launchedCollect {
    val authorId = state.signedInProfile?.did ?: return@launchedCollect
    val draftWrite = withContext(Dispatchers.IO) {
        Writable.PostDraft.Save(
            draft = Post.Draft(
                id = state.draftId,
                authorId = authorId,
                langs = state.postLanguages,
                posts = listOf(
                    composeRequest(
                        authorId = authorId,
                        text = state.postText.text,
                        links = state.postText.annotatedString.links(),
                        langs = state.postLanguages,
                        // Drafts have no reply parent, so a draft is always a top-level post.
                        reply = null,
                        media = state.video?.let(::listOf) ?: state.photos,
                        embeddedRecordReference = state.embeddedRecord?.reference,
                        linkPreview = state.linkPreview,
                        allowed = state.interactionsPreference?.threadGateAllowed,
                        // Drafts only restore their text, so an attached event is not kept.
                        event = null,
                        origin = null,
                        fileManager = fileManager,
                    ),
                ),
            ),
        )
    }

    val status = writeQueue.enqueue(draftWrite)
    val memo = draftWrite.writeStatusMessage(status)
    if (memo != null) state.messages += memo

    if (status !is WriteQueue.Status.Enqueued) return@launchedCollect

    state.messages += Memo.Resource(stringResource = Res.string.saving_draft)

    // Wait for the user to read the message
    delay(1400.milliseconds)

    navActions(Action.Navigate.Pop.navigationMutation)
}

context(productionScope: CoroutineScope)
private fun Flow<Action.LoadDraft>.launchLoadDraftMutations(
    state: State.Mutable,
) = launchedCollect { action ->
    state.draftId = action.draft.id
    state.postLanguages = action.draft.langs
    // Treat a draft that carried languages as a deliberate choice so detection does not overwrite
    // it while the draft is edited.
    state.languagesManuallySet = action.draft.langs.isNotEmpty()
    val firstPost = action.draft.posts.firstOrNull()
    val text = firstPost?.text.orEmpty()
    state.photos = emptyList()
    state.video = null
    state.embeddedRecord = null
    state.linkPreview = null
    state.event = null
    state.postText = TextFieldValue(
        annotatedString = AnnotatedString(text),
        selection = TextRange(text.length),
    )
    // Media and link previews are best-effort: a draft's media is cached but has no path back to
    // the [RestrictedFile] it came from, and its link card is not stored, so only text is
    // rehydrated. The link card re-resolves via URL detection once the text is edited.
}

private suspend fun composeRequest(
    authorId: ProfileId,
    text: String,
    links: List<Link>,
    langs: List<String>,
    reply: Post.Create.Reply?,
    media: List<RestrictedFile.Media>,
    embeddedRecordReference: Record.Reference?,
    linkPreview: LinkPreview?,
    allowed: ThreadGate.Allowed?,
    event: Event.Put?,
    origin: Post.Create.Origin?,
    fileManager: FileManager,
): Post.Create.Request = Post.Create.Request(
    authorId = authorId,
    text = text,
    links = links,
    metadata = Post.Create.Metadata(
        reply = reply,
        embeddedRecordReference = embeddedRecordReference,
        embeddedMedia = media.mapNotNull { item ->
            fileManager.cacheWithoutRestrictions(
                restrictedFile = item,
                maxSizeInBytes = MAX_POST_IMAGE_SIZE_IN_BYTES,
            )
        },
        allowed = allowed,
        linkPreview = linkPreview,
        langs = langs,
        event = event,
        origin = origin,
    ),
)

context(productionScope: CoroutineScope)
private fun Flow<Action.SearchProfiles>.launchSearchMutations(
    state: State.Mutable,
    profileRepository: ProfileRepository,
) = debounce(SEARCH_DEBOUNCE)
    .launchedCollectLatest { action ->
        profileRepository.autoCompleteProfileSearch(
            query = ProfileSearchQuery(
                query = action.query,
                data = CursorQuery.Data(
                    page = 0,
                    cursorAnchor = Clock.System.now(),
                    limit = MAX_SUGGESTED_PROFILES.toLong(),
                ),
            ),
            cursor = Cursor.Initial(),
        ).collect { profiles ->
            state.suggestedProfiles = profiles.map(ProfileWithViewerState::profile)
        }
    }

context(productionScope: CoroutineScope)
private fun Flow<Action.ClearSuggestions>.launchClearSuggestionsMutations(
    state: State.Mutable,
) = launchedCollect {
    state.suggestedProfiles = emptyList()
}

private val SEARCH_DEBOUNCE = 300.milliseconds
const val MAX_SUGGESTED_PROFILES = 5

// The blob limit for an image in app.bsky.embed.images.
private const val MAX_POST_IMAGE_SIZE_IN_BYTES = 2_000_000L
