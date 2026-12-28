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

package com.tunjid.heron.data.database

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.tunjid.heron.data.database.callbacks.DatabaseCleanupCallback
import com.tunjid.heron.data.database.callbacks.UnknownProfileInsertionCallback
import com.tunjid.heron.data.database.daos.EmbedDao
import com.tunjid.heron.data.database.daos.EventDao
import com.tunjid.heron.data.database.daos.FeedGeneratorDao
import com.tunjid.heron.data.database.daos.LabelDao
import com.tunjid.heron.data.database.daos.ListDao
import com.tunjid.heron.data.database.daos.MessageDao
import com.tunjid.heron.data.database.daos.NotificationsDao
import com.tunjid.heron.data.database.daos.PostDao
import com.tunjid.heron.data.database.daos.PostDraftDao
import com.tunjid.heron.data.database.daos.ProfileDao
import com.tunjid.heron.data.database.daos.RockskyDao
import com.tunjid.heron.data.database.daos.StandardSiteDao
import com.tunjid.heron.data.database.daos.StarterPackDao
import com.tunjid.heron.data.database.daos.ThreadGateDao
import com.tunjid.heron.data.database.daos.TimelineDao
import com.tunjid.heron.data.database.entities.BookmarkEntity
import com.tunjid.heron.data.database.entities.ConversationEntity
import com.tunjid.heron.data.database.entities.ConversationMembersEntity
import com.tunjid.heron.data.database.entities.EventEntity
import com.tunjid.heron.data.database.entities.FeedGeneratorEntity
import com.tunjid.heron.data.database.entities.LabelDefinitionEntity
import com.tunjid.heron.data.database.entities.LabelEntity
import com.tunjid.heron.data.database.entities.LabelerEntity
import com.tunjid.heron.data.database.entities.ListEntity
import com.tunjid.heron.data.database.entities.ListMemberEntity
import com.tunjid.heron.data.database.entities.MessageEntity
import com.tunjid.heron.data.database.entities.MessageLocalIdEntity
import com.tunjid.heron.data.database.entities.MessageReactionEntity
import com.tunjid.heron.data.database.entities.NotificationEntity
import com.tunjid.heron.data.database.entities.NotificationGroupEntity
import com.tunjid.heron.data.database.entities.NotificationGroupRecordEntity
import com.tunjid.heron.data.database.entities.PostAuthorsEntity
import com.tunjid.heron.data.database.entities.PostDraftEntity
import com.tunjid.heron.data.database.entities.PostEntity
import com.tunjid.heron.data.database.entities.PostLikeEntity
import com.tunjid.heron.data.database.entities.PostRepostEntity
import com.tunjid.heron.data.database.entities.PostThreadDetailsEntity
import com.tunjid.heron.data.database.entities.PostThreadEntity
import com.tunjid.heron.data.database.entities.ProfileEntity
import com.tunjid.heron.data.database.entities.RockskyAlbumEntity
import com.tunjid.heron.data.database.entities.RockskyArtistEntity
import com.tunjid.heron.data.database.entities.RockskyScrobbleEntity
import com.tunjid.heron.data.database.entities.RockskyTrackEntity
import com.tunjid.heron.data.database.entities.RsvpEntity
import com.tunjid.heron.data.database.entities.StandardDocumentEntity
import com.tunjid.heron.data.database.entities.StandardPublicationEntity
import com.tunjid.heron.data.database.entities.StandardRecommendationEntity
import com.tunjid.heron.data.database.entities.StandardSubscriptionEntity
import com.tunjid.heron.data.database.entities.StarterPackEntity
import com.tunjid.heron.data.database.entities.StarterPackMemberView
import com.tunjid.heron.data.database.entities.ThreadGateAllowedListEntity
import com.tunjid.heron.data.database.entities.ThreadGateEntity
import com.tunjid.heron.data.database.entities.ThreadGateHiddenPostEntity
import com.tunjid.heron.data.database.entities.TimelineItemEntity
import com.tunjid.heron.data.database.entities.TimelinePreferencesEntity
import com.tunjid.heron.data.database.entities.messageembeds.MessageFeedGeneratorEntity
import com.tunjid.heron.data.database.entities.messageembeds.MessageListEntity
import com.tunjid.heron.data.database.entities.messageembeds.MessagePostEntity
import com.tunjid.heron.data.database.entities.messageembeds.MessageStarterPackEntity
import com.tunjid.heron.data.database.entities.postembeds.ExternalEmbedEntity
import com.tunjid.heron.data.database.entities.postembeds.ImageEntity
import com.tunjid.heron.data.database.entities.postembeds.PostExternalAssociatedProfilesEntity
import com.tunjid.heron.data.database.entities.postembeds.PostExternalAssociatedRecordEntity
import com.tunjid.heron.data.database.entities.postembeds.PostExternalEmbedEntity
import com.tunjid.heron.data.database.entities.postembeds.PostImageEntity
import com.tunjid.heron.data.database.entities.postembeds.PostPostEntity
import com.tunjid.heron.data.database.entities.postembeds.PostVideoEntity
import com.tunjid.heron.data.database.entities.postembeds.VideoEntity
import com.tunjid.heron.data.database.entities.profile.PostViewerStatisticsEntity
import com.tunjid.heron.data.database.entities.profile.ProfileAtmosphereAppEntity
import com.tunjid.heron.data.database.entities.profile.ProfileLinkEntity
import com.tunjid.heron.data.database.entities.profile.ProfileTabsEntity
import com.tunjid.heron.data.database.entities.profile.ProfileVerificationEntity
import com.tunjid.heron.data.database.entities.profile.ProfileViewerStateEntity
import com.tunjid.heron.data.database.migrations.Migration12To13FeedAndListsCreatedAt
import com.tunjid.heron.data.database.migrations.Migration17To18TimelineViewer
import com.tunjid.heron.data.database.migrations.Migration18To19PostViewerStatistics
import com.tunjid.heron.data.database.migrations.Migration19To20UriPrimaryKeys
import com.tunjid.heron.data.database.migrations.Migration21To22NotificationsOwnerIds
import com.tunjid.heron.data.database.migrations.Migration22To23ConversationOwnerIds
import com.tunjid.heron.data.database.migrations.Migration23To24NotificationAndConversationCompositePrimaryKeys
import com.tunjid.heron.data.database.migrations.Migration27To28LabelEntityPrimaryKeys
import com.tunjid.heron.data.database.migrations.Migration29To30PostBookmarkViewingProfileId
import com.tunjid.heron.data.database.migrations.Migration30To31ThreadGateAutoMigration
import com.tunjid.heron.data.database.migrations.Migration32To33ItemSortOnTimelineEntity
import com.tunjid.heron.data.database.migrations.Migration33To34OnUpdateForeignKey
import com.tunjid.heron.data.database.migrations.Migration37To38StandardSubscriptionViewerIds
import com.tunjid.heron.data.database.migrations.Migration42To43RockskyCreatorId
import com.tunjid.heron.data.database.migrations.Migration45To46GroupConversations
import com.tunjid.heron.data.database.migrations.Migration57To58RsvpAuthorAutoMigration
import com.tunjid.heron.data.database.migrations.Migration5To6NonNullPostUriAndAuthor
import com.tunjid.heron.data.database.migrations.Migration6To7PostViewerStatisticsAutoMigration
import com.tunjid.heron.data.database.migrations.Migration8To9ProfileViewersAutoMigration
import com.tunjid.heron.data.database.migrations.Migration9To10TimelineItemEntityAutoMigration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    version = 60,
    entities = [
        BookmarkEntity::class,
        PostDraftEntity::class,
        ExternalEmbedEntity::class,
        ImageEntity::class,
        VideoEntity::class,
        PostExternalEmbedEntity::class,
        PostExternalAssociatedRecordEntity::class,
        PostExternalAssociatedProfilesEntity::class,
        PostImageEntity::class,
        PostVideoEntity::class,
        PostPostEntity::class,
        PostEntity::class,
        PostAuthorsEntity::class,
        PostThreadEntity::class,
        PostThreadDetailsEntity::class,
        PostViewerStatisticsEntity::class,
        ProfileTabsEntity::class,
        ProfileAtmosphereAppEntity::class,
        ProfileViewerStateEntity::class,
        ProfileEntity::class,
        ProfileVerificationEntity::class,
        ProfileLinkEntity::class,
        PostLikeEntity::class,
        PostRepostEntity::class,
        LabelEntity::class,
        LabelerEntity::class,
        LabelDefinitionEntity::class,
        ListEntity::class,
        ListMemberEntity::class,
        FeedGeneratorEntity::class,
        NotificationEntity::class,
        NotificationGroupEntity::class,
        NotificationGroupRecordEntity::class,
        TimelineItemEntity::class,
        TimelinePreferencesEntity::class,
        StarterPackEntity::class,
        ConversationEntity::class,
        ConversationMembersEntity::class,
        MessageEntity::class,
        MessageLocalIdEntity::class,
        MessageFeedGeneratorEntity::class,
        MessageListEntity::class,
        MessagePostEntity::class,
        MessageReactionEntity::class,
        MessageStarterPackEntity::class,
        ThreadGateEntity::class,
        ThreadGateAllowedListEntity::class,
        ThreadGateHiddenPostEntity::class,
        StandardPublicationEntity::class,
        StandardDocumentEntity::class,
        StandardSubscriptionEntity::class,
        StandardRecommendationEntity::class,
        EventEntity::class,
        RsvpEntity::class,
        RockskyTrackEntity::class,
        RockskyScrobbleEntity::class,
        RockskyAlbumEntity::class,
        RockskyArtistEntity::class,
    ],
    views = [
        StarterPackMemberView::class,
    ],
    autoMigrations = [
        // firstMigration
        AutoMigration(from = 1, to = 2),
        // listsAndFeedGeneratorsMigration
        AutoMigration(from = 2, to = 3),
        // notificationMigration
        AutoMigration(from = 3, to = 4),
        // serializedPostRecordMigration
        AutoMigration(from = 4, to = 5),
        AutoMigration(
            from = 6,
            to = 7,
            spec = Migration6To7PostViewerStatisticsAutoMigration::class,
        ),
        // Migration 5 - 6 is a manual migration
        // postLikes and postReposts
        AutoMigration(from = 7, to = 8),
        // profile profile relationships, follows, mutes, blocks, etc
        AutoMigration(
            from = 8,
            to = 9,
            spec = Migration8To9ProfileViewersAutoMigration::class,
        ),
        // TimelineFetchKeyEntity to TimelinePreferencesEntity
        AutoMigration(
            from = 9,
            to = 10,
            spec = Migration9To10TimelineItemEntityAutoMigration::class,
        ),
        // Add StarterPackEntity and ListItemEntity
        AutoMigration(from = 10, to = 11),
        // Add commonFollowersCount to ProfileViewerStateEntity
        AutoMigration(from = 11, to = 12),
        // Migration 12 - 13 is a manual migration
        // Add Profile.Associated as embedded field to ProfileEntity
        AutoMigration(from = 13, to = 14),
        // Add description to StarterPackEntity
        AutoMigration(from = 14, to = 15),
        // Add ConversationEntity, MessagesEntity and other messaging related entities
        AutoMigration(from = 15, to = 16),
        // Add LabelEntity and index uris for many entities
        AutoMigration(from = 16, to = 17),
        // Migration 17 - 18 is a manual migration
        // Migration 18 - 19 is a manual migration
        // Migration 19 - 20 is a manual migration
        // Add post bookmarks
        AutoMigration(from = 20, to = 21),
        // Migration 21 - 22 is a manual migration
        // Migration 22 - 23 is a manual migration
        // Migration 23 - 24 is a manual migration
        // add support of embedded records in post
        AutoMigration(from = 24, to = 25),
        // Add LabelerEntity and LabelDefinitionEntity
        AutoMigration(from = 25, to = 26),
        // Add indices to ProfileEntity and LabelEntity for did and uri
        AutoMigration(from = 26, to = 27),
        // Migration 27 - 28 is a manual migration
        // Add message metadata to message
        AutoMigration(from = 28, to = 29),
        // Migration 29 - 30 is a manual migration
        // Remove bookmarkCount from posts and and add PostGate models
        AutoMigration(
            from = 30,
            to = 31,
            spec = Migration30To31ThreadGateAutoMigration::class,
        ),
        // Add embedded record uris to root and parent posts for TimelineItemEntity
        AutoMigration(from = 31, to = 32),
        // Migration 32 - 33 is a manual migration
        // Migration 33 - 34 is a manual migration
        // Add Profile Status
        AutoMigration(from = 34, to = 35),
        // Add standard site tables (publications, documents, subscriptions)
        AutoMigration(from = 35, to = 36),
        // Add expiresAt to LabelEntity for timed label support
        AutoMigration(from = 36, to = 37),
        // Migration 37 - 38 is a manual migration
        // Add ProfileTabsEntity
        AutoMigration(from = 38, to = 39),
        // Add `via` column to posts and `pronouns` column to profiles
        AutoMigration(from = 39, to = 40),
        // add RockSkyTrackEntity, RockSkyScrobbleEntity, RockSkyAlbumEntity and RockSkyArtistEntity
        AutoMigration(from = 40, to = 41),
        // Add ProfileAtmosphereAppEntity
        AutoMigration(from = 41, to = 42),
        // Migration 42-43 is a manual migration
        // Add standard-site external embed support: PostExternalAssociatedRecordEntity,
        // PostExternalAssociatedProfilesEntity, and readingTime/createdAt/updatedAt on externalEmbeds
        AutoMigration(from = 43, to = 44),
        // Add index to ImageEntity and VideoEntity
        AutoMigration(from = 44, to = 45),
        // Migration 45 - 46 is a manual migration
        // Add feedContext and reqId to timelineItems for feed generator interactions
        AutoMigration(from = 46, to = 47),
        // Add PostDraftEntity for cached post drafts
        AutoMigration(from = 47, to = 48),
        // Add mutedOnlyReposts and mutedOnlyQuoteposts to ProfileViewerStateEntity
        AutoMigration(from = 48, to = 49),
        // Add resumeCursor to timelinePreferences for offline-first pagination resume
        AutoMigration(from = 49, to = 50),
        // Add ProfileVerificationEntity and verification_* embedded columns on profiles
        AutoMigration(from = 50, to = 51),
        // Add starterPackMembers view and index listMembers.listUri
        AutoMigration(from = 51, to = 52),
        // Add postThreadDetails
        AutoMigration(from = 52, to = 53),
        // Add MessageLocalIdEntity to match pending messages to sent ones
        AutoMigration(from = 53, to = 54),
        // Add ProfileLinkEntity for profile links
        AutoMigration(from = 54, to = 55),
        // Add standard recommendations, events and RSVPs
        AutoMigration(from = 55, to = 56),
        // Add event thumbnails
        AutoMigration(from = 56, to = 57),
        // Key RSVPs by their author rather than the viewer, and add event Bluesky post refs
        AutoMigration(
            from = 57,
            to = 58,
            spec = Migration57To58RsvpAuthorAutoMigration::class,
        ),
        // Add notificationGroups and notificationGroupRecords for grouped notifications
        AutoMigration(from = 58, to = 59),
        // Add post edit timestamps and embedded record CIDs
        AutoMigration(from = 59, to = 60),
    ],
    exportSchema = true,
)
@TypeConverters(
    DateConverters::class,
    UriConverters::class,
    IdConverters::class,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun listDao(): ListDao
    abstract fun postDao(): PostDao
    abstract fun postDraftDao(): PostDraftDao
    abstract fun embedDao(): EmbedDao
    abstract fun labelDao(): LabelDao
    abstract fun timelineDao(): TimelineDao
    abstract fun feedGeneratorDao(): FeedGeneratorDao
    abstract fun notificationsDao(): NotificationsDao
    abstract fun starterPackDao(): StarterPackDao
    abstract fun messagesDao(): MessageDao
    abstract fun threadGateDao(): ThreadGateDao
    abstract fun standardSiteDao(): StandardSiteDao
    abstract fun rockskyDao(): RockskyDao
    abstract fun eventDao(): EventDao
}

// The Room compiler generates the `actual` implementations.
@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

fun interface TransactionWriter {
    suspend fun inTransaction(block: suspend () -> Unit)
}

fun RoomDatabase.Builder<AppDatabase>.configureAndBuild() =
    fallbackToDestructiveMigrationOnDowngrade(
        dropAllTables = true,
    )
        .addMigrations(
            Migration5To6NonNullPostUriAndAuthor,
            Migration12To13FeedAndListsCreatedAt,
            Migration17To18TimelineViewer,
            Migration18To19PostViewerStatistics,
            Migration19To20UriPrimaryKeys,
            Migration21To22NotificationsOwnerIds,
            Migration22To23ConversationOwnerIds,
            Migration23To24NotificationAndConversationCompositePrimaryKeys,
            Migration27To28LabelEntityPrimaryKeys,
            Migration29To30PostBookmarkViewingProfileId,
            Migration32To33ItemSortOnTimelineEntity,
            Migration33To34OnUpdateForeignKey,
            Migration37To38StandardSubscriptionViewerIds,
            Migration42To43RockskyCreatorId,
            Migration45To46GroupConversations,
        )
        .addCallback(UnknownProfileInsertionCallback)
        .addCallback(DatabaseCleanupCallback)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
