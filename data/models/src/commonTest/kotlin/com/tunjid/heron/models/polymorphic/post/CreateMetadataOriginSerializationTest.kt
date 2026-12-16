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

package com.tunjid.heron.models.polymorphic.post

import app.cash.burst.Burst
import app.cash.burst.burstValues
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.types.DraftId
import com.tunjid.heron.fakes.samplePost
import com.tunjid.heron.helpers.SerializationTestHelper
import kotlin.test.Test
import kotlin.test.assertEquals

@Burst
class CreateMetadataOriginSerializationTest(
    val format: SerializationTestHelper.Format = burstValues(
        SerializationTestHelper.Format.CBOR,
        SerializationTestHelper.Format.PROTOBUF,
    ),
    val origin: Post.Create.Origin? = burstValues(
        null,
        Post.Create.Origin.Draft(id = DraftId("draft-1")),
        Post.Create.Edit(post = samplePost()),
    ),
) {
    @Test
    fun roundTrip() {
        val original = Post.Create.Metadata(
            langs = listOf("en"),
            origin = origin,
        )
        val decoded = SerializationTestHelper.roundTrip(
            format = format,
            value = original,
            serializer = Post.Create.Metadata.serializer(),
        )
        assertEquals(original, decoded)
    }
}
