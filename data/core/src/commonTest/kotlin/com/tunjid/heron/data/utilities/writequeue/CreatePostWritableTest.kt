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

import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.types.DraftId
import com.tunjid.heron.data.core.types.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf

@OptIn(ExperimentalSerializationApi::class)
class CreatePostWritableTest {

    @Test
    fun queueId_withoutOrigin_matchesIdFromBeforeOriginExisted() {
        val queueId = Writable.Create(
            request = request(origin = null),
        ).queueId

        assertFalse("origin" in queueId)
        assertTrue(queueId.endsWith("event=null))"))
    }

    @Test
    fun queueId_withOrigin_includesOrigin() {
        val queueId = Writable.Create(
            request = request(
                origin = Post.Create.Origin.Draft(id = DraftId("draft-1")),
            ),
        ).queueId

        assertTrue("origin=Draft(" in queueId)
    }

    @Test
    fun create_roundTripsAsPersistedWritable_withStableQueueId() {
        listOf(
            null,
            Post.Create.Origin.Draft(id = DraftId("draft-1")),
        ).forEach { origin ->
            val writable: Writable = Writable.Create(
                request = request(origin = origin),
            )

            val bytes = ProtoBuf.encodeToByteArray(Writable.serializer(), writable)
            val decoded = ProtoBuf.decodeFromByteArray(Writable.serializer(), bytes)

            assertEquals(
                expected = writable,
                actual = decoded,
            )
            assertEquals(
                expected = writable.queueId,
                actual = decoded.queueId,
            )
        }
    }
}

private fun request(
    origin: Post.Create.Origin?,
) = Post.Create.Request(
    authorId = ProfileId("did:plc:author"),
    text = "hello",
    links = emptyList(),
    metadata = Post.Create.Metadata(
        origin = origin,
    ),
)
