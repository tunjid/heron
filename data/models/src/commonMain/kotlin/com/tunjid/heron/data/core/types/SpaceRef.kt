/*
 *    Copyright 2026 Adetunji Dahunsi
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

package com.tunjid.heron.data.core.types

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class SpaceRef(
    override val uri: String,
) : Uri {
    override fun toString(): String = uri

    companion object {
        const val PREFIX = "at:space/"
    }
}

internal val RecordUri.isInSpace: Boolean
    get() = uri.startsWith(SpaceRef.PREFIX)

internal fun RecordUri.spaceRefOrNull(): SpaceRef? =
    uri.atSpaceUriComponents { _, _, skeyRange ->
        SpaceRef(uri.substring(0, skeyRange.endExclusive))
    }

internal val SpaceRef.authority: ProfileId
    get() = requireNotNull(
        uri.atSpaceUriComponents { authorityRange, _, _ ->
            ProfileId(uri.substring(authorityRange.start, authorityRange.endExclusive))
        },
    )

internal val SpaceRef.spaceType: String
    get() = requireNotNull(
        uri.atSpaceUriComponents { _, spaceTypeRange, _ ->
            uri.substring(spaceTypeRange.start, spaceTypeRange.endExclusive)
        },
    )

internal val SpaceRef.skey: String
    get() = requireNotNull(
        uri.atSpaceUriComponents { _, _, skeyRange ->
            uri.substring(skeyRange.start, skeyRange.endExclusive)
        },
    )

internal fun String.asSpaceRefOrNull(): SpaceRef? =
    atSpaceUriComponents { _, _, skeyRange ->
        if (skeyRange.endExclusive == length) SpaceRef(this)
        else null
    }

/**
 * Parses the space coordinates of an AT URI that references a space, or a record in one.
 *
 * Format expected: at:space/{spaceDid}/{spaceType}/{skey}[/{authorDid}/{collection}/{rkey}]
 *
 * @param action A lambda to consume the parsed parts. `skeyRange.endExclusive` is also the end
 * of the space reference within the string.
 * @return The result of [action] if the string addresses a space, or `null` otherwise.
 */
internal inline fun <T> String.atSpaceUriComponents(
    action: (authorityRange: StringRange, spaceTypeRange: StringRange, skeyRange: StringRange) -> T,
): T? {
    if (!startsWith(SpaceRef.PREFIX)) return null
    val authorityStart = SpaceRef.PREFIX.length
    if (hasQueryOrFragment(start = authorityStart)) return null

    // Unlike public AT URIs, the space authority must be a DID, never a handle.
    if (!startsWith(DidPrefix, startIndex = authorityStart)) return null
    val authorityEnd = segmentEndOrNegative(start = authorityStart)
    if (authorityEnd < 0) return null
    val spaceTypeEnd = segmentEndOrNegative(start = authorityEnd + 1)
    if (spaceTypeEnd < 0) return null

    // The skey either ends the string, or is followed by the record's path.
    val skeyStart = spaceTypeEnd + 1
    val skeyEnd = indexOf('/', startIndex = skeyStart)
        .takeIf { it != -1 } ?: length
    if (skeyEnd <= skeyStart) return null

    return action(
        StringRange(authorityStart, authorityEnd),
        StringRange(authorityEnd + 1, spaceTypeEnd),
        StringRange(skeyStart, skeyEnd),
    )
}

internal fun String.segmentEndOrNegative(
    start: Int,
): Int {
    val end = indexOf('/', startIndex = start)
    return if (end > start) end else -1
}

/**
 * Space URIs carry no query, and a fragment addresses a part of a record rather than the
 * record itself.
 */
internal fun String.hasQueryOrFragment(
    start: Int,
): Boolean {
    for (i in start until length) if (this[i] == '?' || this[i] == '#') return true
    return false
}

internal const val DidPrefix = "did:"
