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

package com.tunjid.heron.data.database.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.tunjid.heron.data.database.entities.NotificationEntity
import com.tunjid.heron.data.database.entities.NotificationGroupEntity
import com.tunjid.heron.data.database.entities.NotificationGroupRecordEntity
import com.tunjid.heron.data.database.entities.PopulatedNotificationEntity
import com.tunjid.heron.data.database.entities.PopulatedNotificationGroupEntity
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationsDao {
    @Query(
        """
            SELECT * FROM notifications
            LEFT JOIN profileViewerStates
            ON notifications.authorId = profileViewerStates.otherProfileId
            AND ownerId = profileViewerStates.profileId
            LEFT JOIN postPosts
            ON notifications.associatedPostUri = postPosts.postUri
            WHERE ownerId = :ownerId
            AND indexedAt < :before
            ORDER BY indexedAt DESC
            LIMIT :limit
            OFFSET :offset
        """,
    )
    @Transaction
    fun notifications(
        ownerId: String,
        before: Instant,
        limit: Long,
        offset: Long,
    ): Flow<List<PopulatedNotificationEntity>>

    @Query(
        """
            SELECT * FROM notifications
            LEFT JOIN profileViewerStates
            ON notifications.authorId = profileViewerStates.otherProfileId
            AND ownerId = profileViewerStates.profileId
            WHERE ownerId = :ownerId
            AND isRead = 0
            AND indexedAt >= :after
            ORDER BY indexedAt DESC
        """,
    )
    @Transaction
    fun unreadNotifications(
        ownerId: String,
        after: Instant,
    ): Flow<List<PopulatedNotificationEntity>>

    @Upsert
    suspend fun upsertNotifications(
        entities: List<NotificationEntity>,
    )

    @Query(
        """
        DELETE FROM notifications
    """,
    )
    suspend fun deleteAllNotifications()

    @Query(
        """
            SELECT * FROM notificationGroups
            WHERE ownerId = :ownerId
            AND feed = :feed
            ORDER BY indexedAt DESC, id
            LIMIT :limit
            OFFSET :offset
        """,
    )
    @Transaction
    fun notificationGroups(
        ownerId: String,
        feed: String,
        limit: Long,
        offset: Long,
    ): Flow<List<PopulatedNotificationGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceNotificationGroups(
        entities: List<NotificationGroupEntity>,
    )

    @Upsert
    suspend fun upsertNotificationGroupRecords(
        entities: List<NotificationGroupRecordEntity>,
    )

    @Query(
        """
            DELETE FROM notificationGroups
            WHERE ownerId = :ownerId
            AND feed = :feed
        """,
    )
    suspend fun deleteNotificationGroups(
        ownerId: String,
        feed: String,
    )

    @Query(
        """
            DELETE FROM notificationGroups
            WHERE ownerId = :ownerId
            AND feed = :feed
            AND indexedAt >= :onOrAfter
            AND indexedAt < :before
        """,
    )
    suspend fun deleteNotificationGroupsBetween(
        ownerId: String,
        feed: String,
        onOrAfter: Instant,
        before: Instant,
    )
}
