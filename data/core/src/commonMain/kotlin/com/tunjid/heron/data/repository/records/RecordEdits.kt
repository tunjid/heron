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

package com.tunjid.heron.data.repository.records

import app.bsky.richtext.Facet
import com.atproto.repo.GetRecordQueryParams
import com.atproto.repo.PutRecordRequest
import com.tunjid.heron.data.core.models.Event
import com.tunjid.heron.data.core.models.RecordPostReference
import com.tunjid.heron.data.core.types.EventUri
import com.tunjid.heron.data.core.types.RecordUri
import com.tunjid.heron.data.core.types.StandardDocumentUri
import com.tunjid.heron.data.core.types.profileId
import com.tunjid.heron.data.core.types.recordKey
import com.tunjid.heron.data.core.types.requireCollection
import com.tunjid.heron.data.core.utilities.File
import com.tunjid.heron.data.network.BlueskyJson
import com.tunjid.heron.data.network.NetworkService
import com.tunjid.heron.data.utilities.edit
import com.tunjid.heron.data.utilities.mapCatchingUnlessCancelled
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import sh.christian.ozone.api.Cid
import sh.christian.ozone.api.Did
import sh.christian.ozone.api.Nsid
import sh.christian.ozone.api.RKey
import sh.christian.ozone.api.model.Blob

/**
 * Rewrites the record at [uri] with [transform]. The write fails if the record no longer has
 * the [swapRecord] cid, which defaults to that of the record [transform] was applied to.
 */
internal suspend fun NetworkService.editRecord(
    uri: RecordUri,
    swapRecord: Cid? = null,
    transform: JsonObject.() -> JsonObject,
): Result<Cid> {
    val repo = Did(uri.profileId().id)
    val collection = Nsid(uri.requireCollection())
    val rkey = RKey(uri.recordKey.value)
    return runCatchingWithMonitoredNetworkRetry {
        getRecord(
            GetRecordQueryParams(
                repo = repo,
                collection = collection,
                rkey = rkey,
            ),
        )
    }
        .mapCatchingUnlessCancelled { current ->
            val record = current.value.edit(transform)
            val response = runCatchingWithMonitoredNetworkRetry {
                putRecord(
                    PutRecordRequest(
                        repo = repo,
                        collection = collection,
                        rkey = rkey,
                        swapRecord = swapRecord ?: current.cid,
                        record = record,
                    ),
                )
            }.getOrThrow()
            response.cid
        }
}

internal fun JsonObject.withBskyPostRef(
    reference: RecordPostReference,
): JsonObject = when (reference) {
    is RecordPostReference.Unlink -> JsonObject(this - BskyPostRefKey)
    is RecordPostReference.Link -> JsonObject(
        this + Pair(
            BskyPostRefKey,
            buildJsonObject {
                put("uri", reference.postUri.uri)
                put("cid", reference.postCid.id)
                when (reference.recordUri) {
                    // atmo.rsvp only renders an event's comments when asked to; keep the
                    // author's existing choice when moving the reference to another post.
                    is EventUri -> put(
                        key = "showComments",
                        value = (this@withBskyPostRef[BskyPostRefKey] as? JsonObject)
                            ?.get("showComments")
                            ?.jsonPrimitive
                            ?.booleanOrNull
                            ?: true,
                    )
                    is StandardDocumentUri -> Unit
                }
            },
        ),
    )
}

/**
 * Writes the user editable [details] of an event over its current record. Locations other than
 * the online link, and media other than the thumbnail, are kept as they were.
 */
internal fun JsonObject.withEventDetails(
    details: Event.Details,
    thumbnail: File.Media.Photo?,
    thumbnailBlob: Blob?,
): JsonObject {
    val updated = toMutableMap()

    updated["name"] = JsonPrimitive(details.name)
    updated.putOrRemove("description", details.description?.let(::JsonPrimitive))
    updated.putOrRemove("startsAt", details.startsAt?.toString()?.let(::JsonPrimitive))
    updated.putOrRemove("endsAt", details.endsAt?.toString()?.let(::JsonPrimitive))
    if (details.mode != Event.Mode.Unknown) updated["mode"] = JsonPrimitive(details.mode.id)
    details.timezone?.let { updated["timezone"] = JsonPrimitive(it) }

    val otherLocations = (this["locations"] as? JsonArray)
        .orEmpty()
        .filterNot { it.lexiconType == OnlineLocationType }
    val locations = otherLocations + listOfNotNull(
        details.onlineLink?.let { link ->
            buildJsonObject {
                put("\$type", OnlineLocationType)
                put("uri", link.uri)
            }
        },
    )
    updated.putOrRemove(
        "locations",
        locations.takeIf(List<JsonElement>::isNotEmpty)?.let(::JsonArray),
    )

    if (thumbnailBlob != null) {
        val otherMedia = (this["media"] as? JsonArray)
            .orEmpty()
            .filterNot { (it as? JsonObject)?.get("role")?.jsonPrimitive?.contentOrNull == ThumbnailRole }
        updated["media"] = JsonArray(
            listOf(
                buildJsonObject {
                    put("role", ThumbnailRole)
                    put("content", BlueskyJson.encodeToJsonElement(Blob.serializer(), thumbnailBlob))
                    thumbnail?.altText?.let { put("alt", it) }
                    if (thumbnail != null) put(
                        "aspect_ratio",
                        buildJsonObject {
                            put("width", thumbnail.width)
                            put("height", thumbnail.height)
                        },
                    )
                },
            ) + otherMedia,
        )
    }

    return JsonObject(updated)
}

/**
 * Writes the editable parts of a post over its current record. Everything else, its embed
 * included, is kept as it was since the AppView rejects edits that change it.
 */
internal fun JsonObject.withPostEdits(
    text: String,
    facets: List<Facet>,
    langs: List<String>,
    altTexts: List<String>,
): JsonObject {
    val updated = toMutableMap()

    updated["text"] = JsonPrimitive(text)
    updated.putOrRemove(
        "facets",
        facets.takeIf(List<Facet>::isNotEmpty)?.let {
            BlueskyJson.encodeToJsonElement(ListSerializer(Facet.serializer()), it)
        },
    )
    // The lexicon caps a post at three languages.
    updated.putOrRemove(
        "langs",
        langs.take(3)
            .takeIf(List<String>::isNotEmpty)
            ?.let { JsonArray(it.map(::JsonPrimitive)) },
    )
    (this["embed"] as? JsonObject)?.let { embed ->
        updated["embed"] = embed.withMediaAltTexts(altTexts)
    }

    return JsonObject(updated)
}

private fun JsonObject.withMediaAltTexts(
    altTexts: List<String>,
): JsonObject = when (lexiconType) {
    RecordWithMediaEmbedType -> (this["media"] as? JsonObject)
        ?.let { media -> JsonObject(this + Pair("media", media.withMediaAltTexts(altTexts))) }
        ?: this
    ImagesEmbedType -> withItemAltTexts(
        key = "images",
        altTexts = altTexts,
    )
    GalleryEmbedType -> withItemAltTexts(
        key = "items",
        altTexts = altTexts,
    )
    VideoEmbedType -> altTexts.firstOrNull()
        ?.let { alt -> JsonObject(this + Pair("alt", JsonPrimitive(alt))) }
        ?: this
    else -> this
}

private fun JsonObject.withItemAltTexts(
    key: String,
    altTexts: List<String>,
): JsonObject {
    val items = this[key] as? JsonArray ?: return this
    return JsonObject(
        this + Pair(
            key,
            JsonArray(
                items.mapIndexed { index, item ->
                    val alt = altTexts.getOrNull(index)
                    if (alt == null || item !is JsonObject) item
                    else JsonObject(item + Pair("alt", JsonPrimitive(alt)))
                },
            ),
        ),
    )
}

private fun MutableMap<String, JsonElement>.putOrRemove(
    key: String,
    value: JsonElement?,
) {
    if (value == null) remove(key) else put(key, value)
}

private val JsonElement.lexiconType: String?
    get() = (this as? JsonObject)?.get("\$type")?.jsonPrimitive?.contentOrNull

private const val BskyPostRefKey = "bskyPostRef"
private const val ThumbnailRole = "thumbnail"
private const val OnlineLocationType = "community.lexicon.calendar.event#uri"
private const val ImagesEmbedType = "app.bsky.embed.images"
private const val VideoEmbedType = "app.bsky.embed.video"
private const val GalleryEmbedType = "app.bsky.embed.gallery"
private const val RecordWithMediaEmbedType = "app.bsky.embed.recordWithMedia"
