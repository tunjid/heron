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

package com.tunjid.heron.data.utilities.writequeue

import com.tunjid.heron.data.core.models.Conversation
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.FeedGenerator
import com.tunjid.heron.data.core.models.ListMember
import com.tunjid.heron.data.core.models.Message
import com.tunjid.heron.data.core.models.NotificationPreferences
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.RecordPostReference
import com.tunjid.heron.data.core.models.Rsvp
import com.tunjid.heron.data.core.models.StandardDocument
import com.tunjid.heron.data.core.models.StandardPublication
import com.tunjid.heron.data.core.models.StandardRecommendation
import com.tunjid.heron.data.core.models.StandardSubscription
import com.tunjid.heron.data.core.models.Timeline
import com.tunjid.heron.data.core.models.asRecordPostReference
import com.tunjid.heron.data.core.models.sourceId
import com.tunjid.heron.data.core.types.DraftId
import com.tunjid.heron.data.core.types.RecordKey
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.core.types.recordKey
import com.tunjid.heron.data.core.utilities.Outcome
import com.tunjid.heron.data.utilities.toOutcome
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Interface definition for data that is written to disk or over the wire.
 * If written to disk, it is using protobufs and all the rules about constructor argument
 * order apply.
 */
@Serializable
sealed interface Writable {
    /**
     * An id to identify if a [Writable] is in the [WriteQueue]
     */
    val queueId: String

    /**
     * Whether this write should be handed to the platform's background task runner instead of being
     * processed inline on the [WriteQueue] drain — for long, media-bearing writes that must survive
     * the app being backgrounded. Computed, never persisted.
     */
    val shouldBeProcessedInBackground: Boolean get() = false

    suspend fun WriteQueue.write(): Outcome

    @Serializable
    data class Interaction(
        val interaction: Post.Interaction,
    ) : Writable {

        override val queueId: String
            get() = when (interaction) {
                is Post.Interaction.Create.Like -> "like-${interaction.postUri}"
                is Post.Interaction.Create.Repost -> "repost-${interaction.postUri}"
                is Post.Interaction.Delete.RemoveRepost -> "remove-repost-${interaction.postUri}"
                is Post.Interaction.Delete.Unlike -> "remove-like-${interaction.postUri}"
                is Post.Interaction.Create.Bookmark -> "bookmark-${interaction.postUri}"
                is Post.Interaction.Delete.RemoveBookmark -> "remove-bookmark-${interaction.postUri}"
                is Post.Interaction.Upsert.Gate -> "update-thread-gate-$interaction"
            }

        override suspend fun WriteQueue.write(): Outcome =
            postRepository.sendInteraction(interaction)
    }

    @ConsistentCopyVisibility
    @Serializable
    data class FeedInteraction internal constructor(
        val interactions: List<FeedGenerator.Interaction>,
    ) : Writable {

        override val queueId: String
            get() = "feed-interaction-" + interactions.joinToString(separator = ",") {
                "${it.feedUri}|${it.postUri}|${it.event}"
            }

        override suspend fun WriteQueue.write(): Outcome =
            timelineRepository.sendFeedInteractions(interactions)

        companion object {
            operator fun invoke(
                requests: List<FeedGenerator.Interaction.Request>,
            ): FeedInteraction = FeedInteraction(interactions = requests)
        }
    }

    @Serializable
    data class Create(
        val request: Post.Create.Request,
        @Deprecated("Use Post.Create.Metadata.origin")
        @ProtoNumber(2)
        val sourceDraftId: DraftId? = null,
    ) : Writable {

        override val queueId: String
            get() = when (request.metadata.origin) {
                // Drop the trailing origin so the id matches the ones queued
                // before Post.Create.Metadata.origin existed.
                null -> "create-post-$request".removeSuffix(NullOriginSuffix) + "))"
                else -> "create-post-$request"
            }

        override val shouldBeProcessedInBackground: Boolean
            get() = request.metadata.embeddedMedia.isNotEmpty() ||
                request.metadata.event?.thumbnail != null

        override suspend fun WriteQueue.write(): Outcome =
            postRepository.putPost(
                request = requestWithOrigin(),
            )

        // Writes queued before Post.Create.Metadata.origin existed carry their draft here.
        @Suppress("DEPRECATION")
        private fun requestWithOrigin(): Post.Create.Request {
            val legacyDraftId = sourceDraftId
            if (legacyDraftId == null || request.metadata.origin != null) return request
            return request.copy(
                metadata = request.metadata.copy(
                    origin = Post.Create.Origin.Draft(
                        id = legacyDraftId,
                    ),
                ),
            )
        }
    }

    @Serializable
    sealed class PostDraft : Writable {
        @Serializable
        data class Save(
            val draft: Post.Draft,
        ) : PostDraft() {

            override val queueId: String
                get() = "save-draft-${draft.id ?: draft}"

            override suspend fun WriteQueue.write(): Outcome =
                postRepository.saveDraft(draft).toOutcome()
        }

        @Serializable
        data class Delete(
            val draftId: DraftId,
        ) : PostDraft() {

            override val queueId: String
                get() = "delete-draft-$draftId"

            override suspend fun WriteQueue.write(): Outcome =
                postRepository.deleteDraft(draftId)
        }
    }

    @Serializable
    data class Send(
        val request: Message.Create,
    ) : Writable {

        override val queueId: String
            get() = when (request.localId) {
                // Drop the trailing localId so the id matches the ones queued
                // before Message.Create.localId existed.
                null -> "send-message-$request".removeSuffix(NullLocalIdSuffix) + ")"
                else -> "send-message-$request"
            }

        override suspend fun WriteQueue.write(): Outcome =
            messageRepository.sendMessage(request)
    }

    @Serializable
    data class Reaction(
        val update: Message.UpdateReaction,
    ) : Writable {

        override val queueId: String
            get() = "update-reaction-$update"

        override suspend fun WriteQueue.write(): Outcome =
            messageRepository.updateReaction(update)
    }

    @Serializable
    data class ConversationUpdate(
        val update: Conversation.Update,
    ) : Writable {

        override val queueId: String
            get() = when (update) {
                is Conversation.Update.Accept -> "accept-convo-${update.conversationId}"
                is Conversation.Update.Leave -> "leave-convo-${update.conversationId}"
                is Conversation.Update.Mute -> "mute-convo-${update.conversationId}-${update.muted}"
            }

        override suspend fun WriteQueue.write(): Outcome =
            messageRepository.updateConversation(update)
    }

    @Serializable
    data class Connection(
        val connection: Profile.Connection,
    ) : Writable {

        override val queueId: String
            get() = when (connection) {
                is Profile.Connection.Follow -> "follow-$connection"
                is Profile.Connection.Unfollow -> "unfollow-$connection"
                is Profile.Connection.FollowStarterPack ->
                    "follow-starter-pack-${connection.starterPackUri}"
            }

        override suspend fun WriteQueue.write(): Outcome =
            profileRepository.sendConnection(connection)
    }

    @Serializable
    sealed interface FeedList {
        @Serializable
        data class AddMember(
            val create: ListMember.Create,
        ) : FeedList,
            Writable {
            override val queueId: String
                get() = "add-list-member-$this"

            override suspend fun WriteQueue.write(): Outcome =
                recordRepository.addListMember(create)
        }
    }

    @Serializable
    sealed interface StandardSite {
        @Serializable
        data class Subscribe(
            val create: StandardSubscription.Create,
        ) : StandardSite,
            Writable {
            override val queueId: String
                get() = "subscribe-standard-publication-${create.publicationUri}"

            override suspend fun WriteQueue.write(): Outcome =
                recordRepository.createSubscription(create)
        }

        @Serializable
        data class Recommend(
            val create: StandardRecommendation.Create,
        ) : StandardSite,
            Writable {
            override val queueId: String
                get() = "recommend-standard-document-${create.documentUri}"

            override suspend fun WriteQueue.write(): Outcome =
                recordRepository.createRecommendation(create)
        }

        @Serializable
        data class UpdatePostReference(
            val reference: StandardDocument.PostReference,
        ) : StandardSite,
            Writable {
            override val queueId: String
                get() = "document-post-ref-$reference"

            // Superseded by [Writable.UpdatePostReference]; kept so queued writes still decode.
            override suspend fun WriteQueue.write(): Outcome =
                recordRepository.updatePostReference(reference.asRecordPostReference())
        }
    }

    @Serializable
    data class RsvpUpdate(
        val put: Rsvp.Put,
    ) : Writable {
        override val queueId: String
            get() = "rsvp-event-${put.eventUri}-${put.status}"

        override suspend fun WriteQueue.write(): Outcome =
            recordRepository.putRsvp(put)
    }

    @Serializable
    data class Restriction(
        val restriction: Profile.Restriction,
    ) : Writable {

        override val queueId: String
            get() = when (restriction) {
                is Profile.Restriction.Block.Add -> "block-$restriction"
                is Profile.Restriction.Block.Remove -> "unblock-$restriction"
                is Profile.Restriction.Mute.Add -> "mute-$restriction"
                is Profile.Restriction.Mute.Remove -> "unmute-$restriction"
            }

        override suspend fun WriteQueue.write(): Outcome =
            profileRepository.updateRestriction(restriction)
    }

    @Serializable
    data class StatusUpdate(
        val update: Profile.StatusUpdate,
    ) : Writable {

        override val queueId: String
            get() = "status-update-${update.signedInProfileId}"

        override suspend fun WriteQueue.write(): Outcome =
            profileRepository.updateProfileStatus(update)
    }

    @Serializable
    data class TimelineUpdate(
        val update: Timeline.Update,
    ) : Writable {
        override val queueId: String
            get() = when (update) {
                is Timeline.Update.Bulk -> update.timelines.joinToString(
                    separator = "-",
                    transform = Timeline.Home::sourceId,
                )
                is Timeline.Update.HomeFeed.Pin -> "pin-${update.uri}"
                is Timeline.Update.HomeFeed.Remove -> "remove-${update.uri}"
                is Timeline.Update.HomeFeed.Save -> "save-${update.uri}"
                is Timeline.Update.OfContentLabel -> "visibility-change-$update"
                is Timeline.Update.OfLabeler.Subscription -> "labeler-subscription-$update"
                is Timeline.Update.OfAdultContent -> "adult-content-change-$update"
                is Timeline.Update.OfMutedWord -> "muted-words-change-$update"
                is Timeline.Update.OfInteractionSettings -> "interaction-settings-$update"
                is Timeline.Update.OfFeedPreference.Add -> "feed-preference-$update"
                is Timeline.Update.OfThreadViewPreference.ThreadView -> "thread-view-preference-$update"
            }

        override suspend fun WriteQueue.write(): Outcome =
            timelineRepository.updateHomeTimelines(update)
    }

    @Serializable
    data class ProfileUpdate(
        val update: Profile.Update,
    ) : Writable {

        override val queueId: String
            get() = "update-profile-${update.profileId}-$update"

        override val shouldBeProcessedInBackground: Boolean
            get() = update.avatarFile != null || update.bannerFile != null

        override suspend fun WriteQueue.write(): Outcome =
            profileRepository.updateProfile(update)
    }

    @Serializable
    data class NotificationUpdate(
        val updates: List<NotificationPreferences.Update>,
    ) : Writable {

        override val queueId: String
            get() = "notification-pref-$updates"

        override suspend fun WriteQueue.write(): Outcome =
            notificationRepository.updateNotificationPreferences(updates)
    }

    @Serializable
    data class UpdatePostReference(
        val reference: RecordPostReference,
    ) : Writable {

        override val queueId: String
            get() = "post-ref-$reference"

        override suspend fun WriteQueue.write(): Outcome =
            recordRepository.updatePostReference(reference)
    }

    @Serializable
    data class EventPut(
        val put: Event.Put,
    ) : Writable {

        override val queueId: String
            get() = "put-event-${put.uri}"

        override val shouldBeProcessedInBackground: Boolean
            get() = put.thumbnail != null

        override suspend fun WriteQueue.write(): Outcome =
            recordRepository.putEvent(put)
    }

    @Serializable
    data class RecordDeletion(
        val recordUri: RecordUri,
    ) : Writable {

        override val queueId: String
            get() = "delete-$recordUri"

        override suspend fun WriteQueue.write(): Outcome =
            recordRepository.deleteRecord(recordUri)
    }
}

fun StandardPublication.toSubscriptionWritable(): Writable =
    when (val existingSubscription = subscription) {
        null -> Writable.StandardSite.Subscribe(
            create = StandardSubscription.Create(publicationUri = uri),
        )
        else -> Writable.RecordDeletion(recordUri = existingSubscription.uri)
    }

fun StandardDocument.recommendationWritable(): Writable =
    when (val existingRecommendation = recommendation) {
        null -> Writable.StandardSite.Recommend(
            create = StandardRecommendation.Create(documentUri = uri),
        )
        else -> Writable.RecordDeletion(recordUri = existingRecommendation.uri)
    }

fun Event.rsvpWritable(
    status: Rsvp.Status?,
): Writable? {
    val existingRsvp = rsvp
    return when (status) {
        null -> existingRsvp?.let {
            Writable.RecordDeletion(recordUri = it.uri)
        }
        existingRsvp?.status -> null
        else -> cid?.let { eventCid ->
            Writable.RsvpUpdate(
                put = Rsvp.Put(
                    eventUri = uri,
                    eventCid = eventCid,
                    status = status,
                    recordKey = existingRsvp?.uri?.recordKey ?: RecordKey.generate(),
                    previousStatus = existingRsvp?.status,
                ),
            )
        }
    }
}

@Serializable
data class FailedWrite(
    val writable: Writable,
    val failedAt: Instant,
    val reason: Reason?,
) {
    @Serializable
    enum class Reason {
        IO,
    }
}

private const val NullLocalIdSuffix = ", localId=null)"
private const val NullOriginSuffix = ", origin=null))"
