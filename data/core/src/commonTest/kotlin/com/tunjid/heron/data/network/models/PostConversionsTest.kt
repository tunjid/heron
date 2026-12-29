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

package com.tunjid.heron.data.network.models

import app.bsky.embed.Record as BskyEmbedRecord
import app.bsky.feed.Post as BskyPost
import app.bsky.feed.PostEmbedUnion
import com.atproto.repo.StrongRef
import com.tunjid.heron.data.core.models.Record
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.database.entities.asExternalModel
import com.tunjid.heron.data.utilities.asJsonContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import sh.christian.ozone.api.AtUri
import sh.christian.ozone.api.Cid
import sh.christian.ozone.api.Language

class PostConversionsTest {

    @Test
    fun recordData_keepsTheQuotedRecordsCid() {
        val recordData = bskyPost(
            embed = PostEmbedUnion.Record(
                BskyEmbedRecord(
                    record = StrongRef(
                        uri = AtUri(QuotedUri),
                        cid = Cid(QuotedCid),
                    ),
                ),
            ),
        ).asPostEntityRecordData()

        assertEquals(
            expected = PostUri(QuotedUri),
            actual = recordData?.embeddedRecordUri,
        )
        assertEquals(
            expected = Record.Reference(
                id = GenericId(QuotedCid),
                uri = PostUri(QuotedUri),
            ),
            actual = recordData?.asExternalModel()?.embeddedRecordReference,
        )
    }

    @Test
    fun recordData_keepsLangs() {
        val record = bskyPost(
            embed = null,
            langs = listOf(Language("en"), Language("fr")),
        ).asPostEntityRecordData()?.asExternalModel()

        assertEquals(
            expected = listOf("en", "fr"),
            actual = record?.langs,
        )
    }

    @Test
    fun recordData_withoutAnEmbeddedRecord_hasNoReference() {
        val recordData = bskyPost(embed = null).asPostEntityRecordData()

        assertNull(recordData?.embeddedRecordUri)
        assertNull(recordData?.asExternalModel()?.embeddedRecordReference)
    }
}

private fun bskyPost(
    embed: PostEmbedUnion?,
    langs: List<Language>? = null,
) = BskyPost(
    text = "Quoting",
    embed = embed,
    langs = langs,
    createdAt = Instant.parse("2026-12-28T00:00:00Z"),
).asJsonContent(BskyPost.serializer())

private const val QuotedUri = "at://did:plc:other/app.bsky.feed.post/3quoted"
private const val QuotedCid = "bafyquoted"
