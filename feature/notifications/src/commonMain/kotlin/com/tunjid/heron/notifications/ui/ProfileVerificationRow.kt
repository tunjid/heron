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

import androidx.compose.foundation.clickable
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
import com.tunjid.heron.ui.text.CommonStrings
import heron.ui.core.generated.resources.notifications_account_unverified
import heron.ui.core.generated.resources.notifications_account_verified
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileVerificationRow(
    modifier: Modifier = Modifier,
    paneTransitionScope: PaneTransitionScope,
    now: Instant,
    isVerified: Boolean,
    item: NotificationItem,
    signedInProfileId: ProfileId?,
    onProfileClicked: (NotificationItem, Profile) -> Unit,
    onViewerStateClicked: (ProfileWithViewerState) -> Unit,
) {
    NotificationAggregateScaffold(
        paneTransitionScope = paneTransitionScope,
        modifier = modifier
            .clickable {
                item.actors
                    .firstOrNull()
                    ?.let { actor ->
                        onProfileClicked(item, actor.profile)
                    }
            },
        item = item,
        profiles = emptyList(),
        signedInProfileId = signedInProfileId,
        onProfileClicked = onProfileClicked,
        onViewerStateClicked = onViewerStateClicked,
        icon = {
            Icon(
                painter = rememberVectorPainter(HeronIcons.Regular.Person),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = stringResource(
                    if (isVerified) CommonStrings.notifications_account_verified
                    else CommonStrings.notifications_account_unverified,
                ),
            )
        },
        content = {
            Row(horizontalArrangement = spacedBy(8.dp)) {
                Text(
                    modifier = Modifier.alignByBaseline(),
                    text = stringResource(
                        if (isVerified) CommonStrings.notifications_account_verified
                        else CommonStrings.notifications_account_unverified,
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
