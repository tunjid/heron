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

package com.tunjid.heron.data.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.tunjid.heron.data.core.models.NotificationGroup
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.GenericUri
import com.tunjid.heron.data.core.types.ProfileId

@Entity(
    tableName = "notificationGroupRecords",
    primaryKeys = [
        "ownerId",
        "feed",
        "groupId",
        "recordUri",
    ],
    foreignKeys = [
        ForeignKey(
            entity = NotificationGroupEntity::class,
            parentColumns = [
                "ownerId",
                "feed",
                "id",
            ],
            childColumns = [
                "ownerId",
                "feed",
                "groupId",
            ],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    // Groups load their records by group id alone.
    indices = [
        Index(value = ["groupId"]),
    ],
)
data class NotificationGroupRecordEntity(
    val ownerId: ProfileId,
    val feed: NotificationGroup.Feed,
    val groupId: GenericId,
    val recordUri: GenericUri,
    // For a post, the post it replied to, as the server paired them. Stored whether or not the
    // parent was hydrated; it resolves on read if the parent is cached.
    val parentUri: GenericUri?,
    val position: Int,
)
