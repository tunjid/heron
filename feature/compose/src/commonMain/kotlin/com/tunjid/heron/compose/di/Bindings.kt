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

package com.tunjid.heron.compose.di

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.tunjid.heron.compose.Action
import com.tunjid.heron.compose.ComposeScreen
import com.tunjid.heron.compose.ComposeStateHolder
import com.tunjid.heron.compose.ComposeViewModelInitializer
import com.tunjid.heron.compose.canAddEvent
import com.tunjid.heron.compose.canAddMedia
import com.tunjid.heron.compose.canDraft
import com.tunjid.heron.compose.drafts.DraftsStateHolder
import com.tunjid.heron.compose.drafts.DraftsViewModelInitializer
import com.tunjid.heron.compose.gifs.GifPickerStateHolder
import com.tunjid.heron.compose.gifs.GifPickerViewModelInitializer
import com.tunjid.heron.compose.gifs.rememberGifPickerSheetState
import com.tunjid.heron.compose.hasComposedContent
import com.tunjid.heron.compose.ui.ComposePostBottomBar
import com.tunjid.heron.compose.ui.ComposePostFabRow
import com.tunjid.heron.compose.ui.PaneActions
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileHandleOrId
import com.tunjid.heron.data.core.types.RecordKey
import com.tunjid.heron.data.core.types.Uri
import com.tunjid.heron.sheets.rememberEventEditorSheetState
import com.tunjid.heron.ui.DestructiveDialogButton
import com.tunjid.heron.ui.NeutralDialogButton
import com.tunjid.heron.ui.PrimaryDialogButton
import com.tunjid.heron.ui.SimpleDialog
import com.tunjid.heron.ui.SimpleDialogText
import com.tunjid.heron.ui.SimpleDialogTitle
import com.tunjid.heron.ui.UiTokens
import com.tunjid.heron.ui.platformNavigationBars
import com.tunjid.heron.ui.rememberSimpleDialogState
import com.tunjid.heron.ui.scaffold.di.NavigationScope
import com.tunjid.heron.ui.scaffold.navigation.model
import com.tunjid.heron.ui.scaffold.scaffold.NavigationContentTransformer
import com.tunjid.heron.ui.scaffold.scaffold.PaneNavigationRail
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffold
import com.tunjid.heron.ui.scaffold.scaffold.PaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.PoppableDestinationTopAppBar
import com.tunjid.heron.ui.scaffold.scaffold.rememberPaneScaffoldState
import com.tunjid.heron.ui.scaffold.scaffold.retainRouteStateHolder
import com.tunjid.heron.ui.stateproduction.RouteStateHolderInitializer
import com.tunjid.heron.ui.stateproduction.SheetStateHolderInitializer
import com.tunjid.mutator.compose.produceStateWithLifecycle
import com.tunjid.treenav.compose.PaneEntry
import com.tunjid.treenav.compose.threepane.ThreePane
import com.tunjid.treenav.compose.threepane.threePaneEntry
import com.tunjid.treenav.strings.Route
import com.tunjid.treenav.strings.RouteMatcher
import com.tunjid.treenav.strings.RouteParams
import com.tunjid.treenav.strings.mappedRoutePath
import com.tunjid.treenav.strings.routeOf
import com.tunjid.treenav.strings.trieOf
import com.tunjid.treenav.strings.urlRouteMatcher
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ClassKey
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.StringKey
import heron.feature.compose.generated.resources.Res
import heron.feature.compose.generated.resources.discard
import heron.feature.compose.generated.resources.keep_editing
import heron.feature.compose.generated.resources.save_draft
import heron.feature.compose.generated.resources.save_draft_dialog_text
import heron.feature.compose.generated.resources.save_draft_dialog_title
import org.jetbrains.compose.resources.stringResource

private const val RoutePattern = "/compose"
private const val EditRoutePattern = "/profile/{profileHandleOrId}/post/{postRecordKey}/edit"

private fun createRoute(
    routeParams: RouteParams,
) = routeOf(
    params = routeParams,
)

private val Route.profileHandleOrId by mappedRoutePath(
    mapper = ::ProfileHandleOrId,
)
private val Route.postRecordKey by mappedRoutePath(
    mapper = ::RecordKey,
)

internal sealed class ComposeRequest {
    data class New(
        val type: Post.Create?,
    ) : ComposeRequest()

    data class Edit(
        val postUri: PostUri,
    ) : ComposeRequest()
}

private val RequestTrie = trieOf(
    RoutePattern to { route: Route ->
        ComposeRequest.New(
            type = route.model<Post.Create>(),
        )
    },
    EditRoutePattern to { route: Route ->
        ComposeRequest.Edit(
            // The authority may be a handle; the record repository resolves it to a DID.
            postUri = PostUri(
                uri = "${Uri.Host.AtProto.prefix}${route.profileHandleOrId.id}/${PostUri.NAMESPACE}/${route.postRecordKey.value}",
            ),
        )
    },
)

internal val Route.composeRequest: ComposeRequest
    get() = checkNotNull(RequestTrie[this]).invoke(this)

private fun composeRouteMatcher(
    pattern: String,
) = urlRouteMatcher(
    routePattern = pattern,
    routeMapper = ::createRoute,
)

@BindingContainer
@ContributesTo(NavigationScope::class)
object ComposeNavigationBindings {

    @Provides
    @IntoMap
    @StringKey(RoutePattern)
    fun provideRouteMatcher(): RouteMatcher = composeRouteMatcher(
        pattern = RoutePattern,
    )

    @Provides
    @IntoMap
    @StringKey(EditRoutePattern)
    fun provideEditRouteMatcher(): RouteMatcher = composeRouteMatcher(
        pattern = EditRoutePattern,
    )
}

@BindingContainer
@ContributesTo(AppScope::class)
object ComposeBindings {

    @Provides
    @IntoMap
    @ClassKey(ComposeStateHolder::class)
    fun provideRouteStateHolderInitializer(
        initializer: ComposeViewModelInitializer,
    ): RouteStateHolderInitializer = RouteStateHolderInitializer(initializer::invoke)

    @Provides
    @IntoMap
    @ClassKey(DraftsStateHolder::class)
    fun provideDraftsViewModelInitializer(
        initializer: DraftsViewModelInitializer,
    ): SheetStateHolderInitializer = SheetStateHolderInitializer(initializer::invoke)

    @Provides
    @IntoMap
    @ClassKey(GifPickerStateHolder::class)
    fun provideGifPickerViewModelInitializer(
        initializer: GifPickerViewModelInitializer,
    ): SheetStateHolderInitializer = SheetStateHolderInitializer(initializer::invoke)

    @Provides
    @IntoMap
    @StringKey(RoutePattern)
    fun providePaneEntry(
        navigationContentTransformer: NavigationContentTransformer,
    ): PaneEntry<ThreePane, Route> = routePaneEntry(
        navigationContentTransformer = navigationContentTransformer,
    )

    @Provides
    @IntoMap
    @StringKey(EditRoutePattern)
    fun provideEditPaneEntry(
        navigationContentTransformer: NavigationContentTransformer,
    ): PaneEntry<ThreePane, Route> = routePaneEntry(
        navigationContentTransformer = navigationContentTransformer,
    )

    private fun routePaneEntry(
        navigationContentTransformer: NavigationContentTransformer,
    ) = threePaneEntry(
        contentTransform = navigationContentTransformer::contentTransform,
        render = { route ->
            Route(
                route = route,
                paneScaffoldState = rememberPaneScaffoldState(),
            )
        },
    )
}

@Composable
internal fun Route(
    route: Route,
    paneScaffoldState: PaneScaffoldState,
) {
    val stateHolder = paneScaffoldState.retainRouteStateHolder<ComposeStateHolder>(
        route = route,
    )
    val state = stateHolder.produceStateWithLifecycle()

    val discardDialogState = rememberSimpleDialogState()

    val gifPickerSheetState = paneScaffoldState.rememberGifPickerSheetState { gif ->
        stateHolder.accept(Action.SelectGif(gif))
    }

    val eventEditorSheetState = paneScaffoldState.rememberEventEditorSheetState { event ->
        stateHolder.accept(Action.AttachEvent(event))
    }

    // Only interrupt leaving when there is unsaved content on a post that could become a draft.
    // Replies and quotes can't be drafted, so they pop immediately.
    val shouldOfferDraft = state.canDraft && state.hasComposedContent

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = shouldOfferDraft,
        onBackCompleted = discardDialogState::show,
    )

    paneScaffoldState.PaneScaffold(
        modifier = Modifier
            .fillMaxSize(),
        snackBarMessages = state.messages,
        onSnackBarMessageConsumed = {
            stateHolder.accept(Action.SnackbarDismissed(it))
        },
        topBar = {
            PoppableDestinationTopAppBar(
                actions = {
                    PaneActions(
                        state = state,
                        actions = stateHolder.accept,
                    )
                },
                onBackPressed = {
                    if (shouldOfferDraft) discardDialogState.show()
                    else stateHolder.accept(Action.Navigate.Pop)
                },
            )
        },
        floatingActionButton = {
            ComposePostFabRow(
                modifier = Modifier,
                state = state,
                onAction = stateHolder.accept,
            )
        },
        navigationBar = {
            val borderColor = MaterialTheme.colorScheme.outline
            val imePadding = WindowInsets.ime.asPaddingValues()
            val navBarPadding = WindowInsets.platformNavigationBars.asPaddingValues()
            val imeShowing by remember {
                derivedStateOf {
                    imePadding.calculateBottomPadding() > navBarPadding.calculateBottomPadding()
                }
            }
            val hasBlankText by remember {
                derivedStateOf { state.postText.text.isBlank() }
            }
            ComposePostBottomBar(
                modifier = Modifier
                    .drawBehind {
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1f,
                        )
                    }
                    .padding(horizontal = 8.dp)
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.platformNavigationBars),
                postText = state.postText,
                photos = state.photos,
                canAddMedia = state.canAddMedia,
                canAddGif = state.photos.isEmpty() && state.video == null && state.canAddMedia,
                canAddEvent = state.canAddEvent,
                onMediaEdited = stateHolder.accept,
                onGifClicked = gifPickerSheetState::showGifPicker,
                onEventClicked = eventEditorSheetState::createEvent,
            )

            DisposableEffect(hasBlankText, imeShowing) {
                val fabExpanded = hasBlankText || !imeShowing
                stateHolder.accept(Action.SetFabExpanded(expanded = fabExpanded))
                onDispose { }
            }
        },
        navigationRail = {
            PaneNavigationRail(
                actions = {
                    PaneActions(
                        state = state,
                        actions = stateHolder.accept,
                    )
                },
            )
        },
        content = { paddingValues ->
            ComposeScreen(
                paneScaffoldState = this,
                modifier = Modifier
                    .padding(paddingValues)
                    .padding(
                        // This padding is solely for the post interaction button
                        bottom = UiTokens.toolbarHeight,
                    ),
                state = state,
                actions = stateHolder.accept,
            )
        },
    )

    SimpleDialog(
        state = discardDialogState,
        title = {
            SimpleDialogTitle(text = stringResource(Res.string.save_draft_dialog_title))
        },
        text = {
            SimpleDialogText(text = stringResource(Res.string.save_draft_dialog_text))
        },
        confirmButton = {
            PrimaryDialogButton(
                text = stringResource(Res.string.save_draft),
                onClick = {
                    discardDialogState.hide()
                    stateHolder.accept(Action.SaveDraft)
                },
            )
        },
        dismissButton = {
            Row {
                DestructiveDialogButton(
                    text = stringResource(Res.string.discard),
                    onClick = {
                        discardDialogState.hide()
                        stateHolder.accept(Action.Navigate.Pop)
                    },
                )
                NeutralDialogButton(
                    text = stringResource(Res.string.keep_editing),
                    onClick = discardDialogState::hide,
                )
            }
        },
    )
}
