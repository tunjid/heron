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

@JvmInline
internal value class StringRange(
    val packed: Long,
)

internal fun StringRange(
    start: Int,
    endExclusive: Int,
) = StringRange(
    packed = packInts(start, endExclusive),
)

internal val StringRange.start
    get() = unpackInt1(packed)

internal val StringRange.endExclusive
    get() = unpackInt2(packed)

private fun packInts(val1: Int, val2: Int): Long {
    return (val1.toLong() shl 32) or (val2.toLong() and 0xFFFFFFFF)
}

private fun unpackInt1(value: Long): Int {
    return (value shr 32).toInt()
}

private fun unpackInt2(value: Long): Int {
    return (value and 0xFFFFFFFF).toInt()
}
