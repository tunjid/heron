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

import com.tunjid.heron.data.core.models.Embed
import com.tunjid.heron.data.core.models.Image
import com.tunjid.heron.data.core.models.ImageList
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.Profile
import com.tunjid.heron.data.core.models.Video
import com.tunjid.heron.data.core.types.GenericId
import com.tunjid.heron.data.core.types.GenericUri
import com.tunjid.heron.data.core.types.ImageUri
import com.tunjid.heron.data.core.types.PostId
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileHandle
import com.tunjid.heron.data.core.types.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class EditAltTextsTest {

    @Test
    fun altText_isThePublishedAltUntilEdited() {
        val edit = Post.Create.Edit(post = post(embed = images("first", "second")))

        assertEquals("first", edit.altText(index = 0))
        assertEquals("second", edit.altText(index = 1))
    }

    @Test
    fun withAltText_keepsTheCurrentTextOfOtherItems() {
        val edit = Post.Create.Edit(post = post(embed = images("first", "second", "third")))
            .withAltText(index = 2, altText = "new third")
            .withAltText(index = 0, altText = "new first")

        assertEquals(listOf("new first", "second", "new third"), edit.altTexts)
    }

    @Test
    fun videoPost_hasOneMediaItem() {
        val edit = Post.Create.Edit(post = post(embed = video(alt = null)))
            .withAltText(index = 0, altText = "a video")

        assertEquals(1, edit.mediaItems.size)
        assertEquals(listOf("a video"), edit.altTexts)
    }

    @Test
    fun postWithoutMedia_hasNoMediaItems() {
        val edit = Post.Create.Edit(post = post(embed = null))

        assertEquals(emptyList(), edit.mediaItems)
    }
}

private fun images(
    vararg alts: String,
) = ImageList(
    images = alts.map { alt ->
        Image(
            thumb = ImageUri("https://cdn.bsky.app/thumb/$alt"),
            fullsize = ImageUri("https://cdn.bsky.app/full/$alt"),
            alt = alt,
            width = null,
            height = null,
        )
    },
)

private fun video(
    alt: String?,
) = Video(
    cid = GenericId("video-cid"),
    playlist = GenericUri("https://video.bsky.app/playlist.m3u8"),
    alt = alt,
    width = null,
    height = null,
)

private fun post(
    embed: Embed?,
) = Post(
    cid = PostId("post-cid"),
    uri = PostUri("at://did:example:123/app.bsky.feed.post/123"),
    author = Profile(
        did = ProfileId("did:example:123"),
        handle = ProfileHandle("example.test"),
        displayName = null,
        description = null,
        avatar = null,
        banner = null,
        followersCount = 0,
        followsCount = 0,
        postsCount = 0,
        joinedViaStarterPack = null,
        indexedAt = Instant.parse("2026-01-01T00:00:00Z"),
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        metadata = Profile.Metadata(
            createdListCount = 0,
            createdFeedGeneratorCount = 0,
            createdStarterPackCount = 0,
            chat = Profile.ChatInfo(
                allowed = Profile.ChatInfo.Allowed.NoOne,
            ),
        ),
        labels = emptyList(),
        isLabeler = false,
        verification = Profile.VerificationStatus(
            verifiedStatus = Profile.VerificationStatus.Status.None,
            trustedVerifierStatus = Profile.VerificationStatus.Status.None,
        ),
    ),
    replyCount = 0,
    repostCount = 0,
    likeCount = 0,
    quoteCount = 0,
    indexedAt = Instant.parse("2026-01-01T00:00:00Z"),
    embed = embed,
    record = Post.Record(
        text = "Hello",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
    ),
    viewerStats = null,
    labels = emptyList(),
)
