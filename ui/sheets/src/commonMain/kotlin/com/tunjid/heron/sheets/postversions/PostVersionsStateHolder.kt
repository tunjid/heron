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

package com.tunjid.heron.sheets.postversions

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.repository.PostRepository
import com.tunjid.heron.sheets.utilities.SheetWhileSubscribed
import com.tunjid.heron.ui.stateproduction.SheetStateHolder
import com.tunjid.mutator.coroutines.ActionSuspendingStateMutator
import com.tunjid.mutator.coroutines.actionSuspendingStateMutator
import com.tunjid.mutator.coroutines.launchMutationsIn
import com.tunjid.mutator.coroutines.launchedCollectLatest
import com.tunjid.snapshottable.SnapshotSpec
import com.tunjid.snapshottable.Snapshottable
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted

@Stable
internal interface PostVersionsStateHolder :
    SheetStateHolder,
    ActionSuspendingStateMutator<PostVersionsAction, PostVersionsState>

@AssistedFactory
internal fun interface PostVersionsViewModelInitializer {
    fun invoke(
        scope: CoroutineScope,
    ): PostVersionsViewModel
}

internal class PostVersionsViewModel(
    mutator: ActionSuspendingStateMutator<PostVersionsAction, PostVersionsState>,
    scope: CoroutineScope,
) : ViewModel(viewModelScope = scope),
    PostVersionsStateHolder,
    ActionSuspendingStateMutator<PostVersionsAction, PostVersionsState> by mutator {
    @AssistedInject
    constructor(
        postRepository: PostRepository,
        @Assisted scope: CoroutineScope,
    ) : this(
        mutator = scope.actionSuspendingStateMutator(
            state = PostVersionsState.Immutable().toSnapshotMutable(),
            started = SharingStarted.WhileSubscribed(SheetWhileSubscribed),
            producer = { state, actions ->
                actions.launchMutationsIn(
                    productionScope = this,
                    keySelector = PostVersionsAction::key,
                ) {
                    when (val action = type()) {
                        is PostVersionsAction.Load -> action.flow.launchLoadMutations(
                            state = state,
                            postRepository = postRepository,
                        )
                    }
                }
            },
        ),
        scope = scope,
    )
}

context(productionScope: CoroutineScope)
private fun Flow<PostVersionsAction.Load>.launchLoadMutations(
    state: PostVersionsState.Mutable,
    postRepository: PostRepository,
) = launchedCollectLatest { action ->
    if (state.postUri != action.postUri) {
        state.postUri = action.postUri
        state.versions = emptyList()
    }
    state.isLoading = true
    // The read emits nothing when the network fails, so loading ends when it completes.
    postRepository.postVersions(action.postUri).collect { versions ->
        state.versions = versions
    }
    state.isLoading = false
}

@Snapshottable
internal interface PostVersionsState {
    @SnapshotSpec
    data class Immutable(
        val postUri: PostUri? = null,
        val versions: List<Post> = emptyList(),
        val isLoading: Boolean = false,
    ) : PostVersionsState
}

internal sealed class PostVersionsAction(
    val key: String,
) {
    data class Load(
        val postUri: PostUri,
    ) : PostVersionsAction("Load")
}
