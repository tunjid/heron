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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Image
import com.tunjid.heron.data.core.models.MediaList
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.sheets.utilities.BottomSheetItemCard
import com.tunjid.heron.timeline.utilities.formatDate
import com.tunjid.heron.timeline.utilities.formatTime
import com.tunjid.heron.ui.sheets.BottomSheetScope
import com.tunjid.heron.ui.sheets.BottomSheetScope.Companion.ModalBottomSheet
import com.tunjid.heron.ui.sheets.BottomSheetScope.Companion.rememberBottomSheetState
import com.tunjid.heron.ui.sheets.BottomSheetState
import com.tunjid.mutator.compose.produceState
import com.tunjid.mutator.invoke
import heron.ui.timeline.generated.resources.Res
import heron.ui.timeline.generated.resources.edit_history
import heron.ui.timeline.generated.resources.edit_history_alt_text
import heron.ui.timeline.generated.resources.edit_history_current
import heron.ui.timeline.generated.resources.edit_history_original
import heron.ui.timeline.generated.resources.edit_history_unavailable
import org.jetbrains.compose.resources.stringResource

@Stable
class PostVersionsSheetState internal constructor(
    scope: BottomSheetScope,
    internal val stateHolder: PostVersionsStateHolder,
) : BottomSheetState(scope) {

    fun show(
        postUri: PostUri,
    ) {
        stateHolder(PostVersionsAction.Load(postUri))
        show()
    }

    override fun onHidden() = Unit

    companion object {
        @Composable
        internal fun rememberUpdatedPostVersionsSheetState(
            stateHolder: PostVersionsStateHolder,
        ): PostVersionsSheetState {
            val state = rememberBottomSheetState(
                stateHolder = stateHolder,
                block = ::PostVersionsSheetState,
            )
            PostVersionsBottomSheet(
                sheetState = state,
            )
            return state
        }
    }
}

@Composable
private fun PostVersionsBottomSheet(
    sheetState: PostVersionsSheetState,
) {
    sheetState.ModalBottomSheet {
        val state = sheetState.stateHolder.produceState()
        val versions = state.versions
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.edit_history),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            if (versions.isEmpty()) item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (state.isLoading) CircularProgressIndicator(
                        modifier = Modifier
                            .size(32.dp),
                    )
                    else Text(
                        text = stringResource(Res.string.edit_history_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(
                items = versions,
                key = { _, version -> version.cid.id },
            ) { index, version ->
                PostVersion(
                    version = version,
                    label = when {
                        index == 0 -> stringResource(Res.string.edit_history_current)
                        index == versions.lastIndex -> stringResource(Res.string.edit_history_original)
                        else -> null
                    },
                )
            }
            item {
                Spacer(
                    modifier = Modifier
                        .height(240.dp),
                )
            }
        }
    }
}

@Composable
private fun PostVersion(
    version: Post,
    label: String?,
) {
    BottomSheetItemCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (label != null) Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                val time = version.editedAt ?: version.indexedAt
                Text(
                    text = "${time.formatDate()} • ${time.formatTime()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            version.record?.text?.takeIf(String::isNotBlank)?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            version.altTexts.forEach { altText ->
                Text(
                    text = stringResource(Res.string.edit_history_alt_text, altText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val Post.altTexts: List<String>
    get() = when (val embed = embed) {
        is MediaList -> embed.media.map { item ->
            when (item) {
                is Image -> item.alt
                is Video -> item.alt.orEmpty()
            }
        }
        is Video -> listOfNotNull(embed.alt)
        else -> emptyList()
    }.filter(String::isNotBlank)
