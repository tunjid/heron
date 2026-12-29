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

package com.tunjid.heron.compose

import com.tunjid.heron.data.core.models.Link
import com.tunjid.heron.data.core.models.LinkTarget
import com.tunjid.heron.data.core.types.GenericUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditedLinksTest {

    @Test
    fun unchangedText_keepsLinks() {
        assertEquals(
            expected = OriginalLinks,
            actual = editedLinks(
                originalText = OriginalText,
                originalLinks = OriginalLinks,
                editedText = OriginalText,
            ),
        )
    }

    @Test
    fun insertedText_movesLinksByBytes() {
        // The emoji is one character pair but four UTF-8 bytes.
        val prefix = "Oops 🙃 "
        val shift = prefix.encodeToByteArray().size

        assertEquals(
            expected = OriginalLinks.map {
                it.copy(
                    start = it.start + shift,
                    end = it.end + shift,
                )
            },
            actual = editedLinks(
                originalText = OriginalText,
                originalLinks = OriginalLinks,
                editedText = prefix + OriginalText,
            ),
        )
    }

    @Test
    fun removedLinkText_isRejected() {
        assertNull(
            editedLinks(
                originalText = OriginalText,
                originalLinks = OriginalLinks,
                editedText = "Read example.com today",
            ),
        )
    }

    @Test
    fun repeatedLinkText_matchesInOrder() {
        val text = "#tag and #tag"
        val links = listOf(
            hashtag(start = 0, end = 4),
            hashtag(start = 9, end = 13),
        )

        assertEquals(
            expected = listOf(
                hashtag(start = 6, end = 10),
                hashtag(start = 15, end = 19),
            ),
            actual = editedLinks(
                originalText = text,
                originalLinks = links,
                editedText = "Edit: #tag and #tag",
            ),
        )
    }
}

private const val OriginalText = "Read example.com about #kotlin"

private val OriginalLinks = listOf(
    Link(
        start = 5,
        end = 16,
        target = LinkTarget.ExternalLink(GenericUri("https://example.com")),
    ),
    hashtag(start = 23, end = 30),
)

private fun hashtag(
    start: Int,
    end: Int,
) = Link(
    start = start,
    end = end,
    target = LinkTarget.Hashtag("tag"),
)
