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

import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.notifications.NotificationItem
import com.tunjid.heron.timeline.ui.TimeDelta
import com.tunjid.heron.ui.PaneTransitionScope
import com.tunjid.heron.ui.icons.HeronIcons
import com.tunjid.heron.ui.icons.regular.Person
import com.tunjid.heron.ui.modifiers.rootShapedClickable
import com.tunjid.heron.ui.text.CommonPlurals
import com.tunjid.heron.ui.text.CommonStrings
import heron.ui.core.generated.resources.notifications_joined_from_your_started_pack_description
import heron.ui.core.generated.resources.notifications_joined_from_your_starter_pack
import heron.ui.core.generated.resources.notifications_multiple_joined_from_your_starter_pack
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun JoinedStarterPackRow(
    modifier: Modifier = Modifier,
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    item: NotificationItem,
    signedInProfileId: ProfileId?,
    onProfileClicked: (NotificationItem, Profile) -> Unit,
    onViewerStateClicked: (ProfileWithViewerState) -> Unit,
) {
    NotificationAggregateScaffold(
        paneTransitionScope = paneTransitionScope,
        modifier = modifier
            .rootShapedClickable {
                item.actors
                    .firstOrNull()
                    ?.let { actor ->
                        onProfileClicked(item, actor.profile)
                    }
            },
        item = item,
        profiles = item.actors,
        signedInProfileId = signedInProfileId,
        onProfileClicked = onProfileClicked,
        onViewerStateClicked = onViewerStateClicked,
        icon = {
            Icon(
                painter = rememberVectorPainter(HeronIcons.Regular.Person),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = stringResource(CommonStrings.notifications_joined_from_your_started_pack_description),
            )
        },
        content = {
            Row(horizontalArrangement = spacedBy(8.dp)) {
                Text(
                    modifier = Modifier.alignByBaseline(),
                    text = notificationText(
                        item = item,
                        singularResource = CommonStrings.notifications_joined_from_your_starter_pack,
                        pluralResource = CommonPlurals.notifications_multiple_joined_from_your_starter_pack,
                    ),
                )
                TimeDelta(
                    modifier = Modifier.alignByBaseline(),
                    delta = now - item.indexedAt,
                )
            }
        },
    )
}
