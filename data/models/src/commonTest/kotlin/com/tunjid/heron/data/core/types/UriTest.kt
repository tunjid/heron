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

package com.tunjid.heron.data.core.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class UriTest {

    private val authority = "did:plc:abc123"
    private val rkey = "3kxyz"

    // ----- asRecordUriOrNull: prefixed input (canonical form) -----

    @Test
    fun asRecordUriOrNull_parsesPrefixedPostUri() {
        val input = "at://$authority/${PostUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesPrefixedFeedGeneratorUri() {
        val input = "at://$authority/${FeedGeneratorUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesPrefixedListUri() {
        val input = "at://$authority/${ListUri.NAMESPACE}/$rkey"
        assertIs<ListUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_unknownCollectionBecomesUnknownRecordUri() {
        val input = "at://$authority/made.up.collection/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<UnknownRecordUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    // ----- asRecordUriOrNull: unprefixed input (leniency) -----

    @Test
    fun asRecordUriOrNull_parsesUnprefixedPostUri() {
        val input = "$authority/${PostUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        // Output is normalized to include the at:// prefix.
        assertEquals("at://$input", parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedFeedGeneratorUri() {
        val input = "$authority/${FeedGeneratorUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals("at://$input", parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedListUri() {
        val input = "$authority/${ListUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<ListUri>(parsed)
        assertEquals("at://$input", parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedStarterPackUri() {
        val input = "$authority/${StarterPackUri.NAMESPACE}/$rkey"
        assertIs<StarterPackUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedLikeUri() {
        val input = "$authority/${LikeUri.NAMESPACE}/$rkey"
        assertIs<LikeUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedRepostUri() {
        val input = "$authority/${RepostUri.NAMESPACE}/$rkey"
        assertIs<RepostUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedFollowUri() {
        val input = "$authority/${FollowUri.NAMESPACE}/$rkey"
        assertIs<FollowUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedBlockUri() {
        val input = "$authority/${BlockUri.NAMESPACE}/$rkey"
        assertIs<BlockUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedListMemberUri() {
        val input = "$authority/${ListMemberUri.NAMESPACE}/$rkey"
        assertIs<ListMemberUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedLabelerUri() {
        val input = "$authority/${LabelerUri.NAMESPACE}/$rkey"
        assertIs<LabelerUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedStandardPublicationUri() {
        val input = "$authority/${StandardPublicationUri.NAMESPACE}/$rkey"
        assertIs<StandardPublicationUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedStandardDocumentUri() {
        val input = "$authority/${StandardDocumentUri.NAMESPACE}/$rkey"
        assertIs<StandardDocumentUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedStandardSubscriptionUri() {
        val input = "$authority/${StandardSubscriptionUri.NAMESPACE}/$rkey"
        assertIs<StandardSubscriptionUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedStandardRecommendationUri() {
        val input = "$authority/${StandardRecommendationUri.NAMESPACE}/$rkey"
        assertIs<StandardRecommendationUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedEventUri() {
        val input = "$authority/${EventUri.NAMESPACE}/$rkey"
        assertIs<EventUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedRsvpUri() {
        val input = "$authority/${RsvpUri.NAMESPACE}/$rkey"
        assertIs<RsvpUri>(input.asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_unprefixedUnknownCollectionBecomesUnknownRecordUri() {
        val input = "$authority/made.up.collection/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<UnknownRecordUri>(parsed)
        assertEquals("at://$input", parsed.uri)
    }

    // ----- asRecordUriOrNull: invalid inputs -----

    @Test
    fun asRecordUriOrNull_emptyStringReturnsNull() {
        assertNull("".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_prefixOnlyReturnsNull() {
        assertNull("at://".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_missingRkeyReturnsNull() {
        assertNull("at://$authority/${PostUri.NAMESPACE}/".asRecordUriOrNull())
        assertNull("$authority/${PostUri.NAMESPACE}/".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_missingCollectionReturnsNull() {
        assertNull("at://$authority//$rkey".asRecordUriOrNull())
        assertNull("$authority//$rkey".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_leadingSlashUnprefixedReturnsNull() {
        assertNull("/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_onlyAuthorityReturnsNull() {
        assertNull(authority.asRecordUriOrNull())
        assertNull("at://$authority".asRecordUriOrNull())
    }

    // ----- asEmbeddableRecordUriOrNull: leniency -----

    @Test
    fun asEmbeddableRecordUriOrNull_parsesUnprefixedPostUri() {
        val input = "$authority/${PostUri.NAMESPACE}/$rkey"
        val parsed = input.asEmbeddableRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals("at://$input", parsed.uri)
    }

    @Test
    fun asEmbeddableRecordUriOrNull_parsesPrefixedStarterPackUri() {
        val input = "at://$authority/${StarterPackUri.NAMESPACE}/$rkey"
        val parsed = input.asEmbeddableRecordUriOrNull()
        assertIs<StarterPackUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    @Test
    fun asEmbeddableRecordUriOrNull_unprefixedNonEmbeddableCollectionReturnsNull() {
        val input = "$authority/${FollowUri.NAMESPACE}/$rkey"
        assertNull(input.asEmbeddableRecordUriOrNull())
    }

    // ----- Round-trip: downstream helpers work on both inputs -----

    @Test
    fun recordKey_and_profileId_workForUnprefixedInput() {
        val parsed = "$authority/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(ProfileId(authority), parsed.profileId())
        assertEquals(RecordKey(rkey), parsed.recordKey)
    }

    @Test
    fun normalization_isIdempotent() {
        val unprefixed = "$authority/${PostUri.NAMESPACE}/$rkey"
        val first = unprefixed.asRecordUriOrNull()
        val second = first?.uri?.asRecordUriOrNull()
        assertEquals(first, second)
        assertEquals(first?.uri?.startsWith("at://"), true)
    }

    // ----- asEmbeddableRecordUriOrNull: bsky.app https URLs (bskyHttpsUrlToAtUri) -----
    //
    // bskyHttpsUrlToAtUri() is file-private and is exercised here through its only public
    // entry point, asEmbeddableRecordUriOrNull(), which invokes it for https inputs. These
    // cover every Record.Embeddable.Native type's bsky.app URL form. The handle authority is
    // preserved at this layer; handle -> DID resolution happens later, at fetch time in
    // RecordResolver.

    private val handle = "heron.tunji.dev"

    @Test
    fun bskyHttpsUrl_resolvesPostUri() {
        val parsed = "https://bsky.app/profile/$handle/post/$rkey"
            .asEmbeddableRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals("at://$handle/${PostUri.NAMESPACE}/$rkey", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_resolvesFeedGeneratorUri() {
        val parsed = "https://bsky.app/profile/$handle/feed/herons"
            .asEmbeddableRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals("at://$handle/${FeedGeneratorUri.NAMESPACE}/herons", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_resolvesListUri() {
        val parsed = "https://bsky.app/profile/$handle/lists/$rkey"
            .asEmbeddableRecordUriOrNull()
        assertIs<ListUri>(parsed)
        assertEquals("at://$handle/${ListUri.NAMESPACE}/$rkey", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_resolvesStarterPackUri() {
        val parsed = "https://bsky.app/starter-pack/$handle/$rkey"
            .asEmbeddableRecordUriOrNull()
        assertIs<StarterPackUri>(parsed)
        assertEquals("at://$handle/${StarterPackUri.NAMESPACE}/$rkey", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_resolvesStarterPackUriFromShortStartLink() {
        val parsed = "https://bsky.app/start/$handle/$rkey"
            .asEmbeddableRecordUriOrNull()
        assertIs<StarterPackUri>(parsed)
        assertEquals("at://$handle/${StarterPackUri.NAMESPACE}/$rkey", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_resolvesLabelerUri() {
        val parsed = "https://bsky.app/profile/$handle/labeler"
            .asEmbeddableRecordUriOrNull()
        assertIs<LabelerUri>(parsed)
        assertEquals("at://$handle/${LabelerUri.NAMESPACE}/self", parsed.uri)
    }

    // ----- bsky.app https URLs: format leniency -----

    @Test
    fun bskyHttpsUrl_skipsWwwPrefix() {
        val parsed = "https://www.bsky.app/profile/$handle/feed/herons"
            .asEmbeddableRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals("at://$handle/${FeedGeneratorUri.NAMESPACE}/herons", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_stripsQueryString() {
        val parsed = "https://bsky.app/profile/$handle/feed/herons?ref=share"
            .asEmbeddableRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals("at://$handle/${FeedGeneratorUri.NAMESPACE}/herons", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_stripsFragment() {
        val parsed = "https://bsky.app/profile/$handle/post/$rkey#comments"
            .asEmbeddableRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals("at://$handle/${PostUri.NAMESPACE}/$rkey", parsed.uri)
    }

    @Test
    fun bskyHttpsUrl_preservesDidAuthority() {
        val parsed = "https://bsky.app/profile/$authority/feed/herons"
            .asEmbeddableRecordUriOrNull()
        assertIs<FeedGeneratorUri>(parsed)
        assertEquals("at://$authority/${FeedGeneratorUri.NAMESPACE}/herons", parsed.uri)
    }

    // ----- bsky.app https URLs: invalid inputs -----

    @Test
    fun bskyHttpsUrl_nonBskyHostReturnsNull() {
        assertNull(
            "https://example.com/profile/$handle/feed/herons".asEmbeddableRecordUriOrNull(),
        )
    }

    @Test
    fun bskyHttpsUrl_profileOnlyReturnsNull() {
        assertNull("https://bsky.app/profile/$handle".asEmbeddableRecordUriOrNull())
    }

    @Test
    fun bskyHttpsUrl_unknownSegmentReturnsNull() {
        assertNull(
            "https://bsky.app/profile/$handle/widget/$rkey".asEmbeddableRecordUriOrNull(),
        )
    }

    // ----- ProfileVerificationUri -----

    @Test
    fun asRecordUriOrNull_parsesPrefixedProfileVerificationUri() {
        val input = "at://$authority/${ProfileVerificationUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<ProfileVerificationUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_parsesUnprefixedProfileVerificationUri() {
        val input = "$authority/${ProfileVerificationUri.NAMESPACE}/$rkey"
        assertIs<ProfileVerificationUri>(input.asRecordUriOrNull())
    }

    @Test
    fun requireCollection_returnsNamespaceForProfileVerificationUri() {
        val parsed = "at://$authority/${ProfileVerificationUri.NAMESPACE}/$rkey".asRecordUriOrNull()
        assertIs<ProfileVerificationUri>(parsed)
        assertEquals(ProfileVerificationUri.NAMESPACE, parsed.requireCollection())
    }

    @Test
    fun asEmbeddableRecordUriOrNull_profileVerificationReturnsNull() {
        val input = "$authority/${ProfileVerificationUri.NAMESPACE}/$rkey"
        assertNull(input.asEmbeddableRecordUriOrNull())
    }

    // ----- ProfileLinkUri -----

    @Test
    fun asRecordUriOrNull_parsesProfileLinkUri() {
        val input = "at://$authority/${ProfileLinkUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<ProfileLinkUri>(parsed)
        assertEquals(input, parsed.uri)
        assertEquals(ProfileLinkUri.NAMESPACE, parsed.requireCollection())
    }

    @Test
    fun asEmbeddableRecordUriOrNull_profileLinkReturnsNull() {
        val input = "$authority/${ProfileLinkUri.NAMESPACE}/$rkey"
        assertNull(input.asEmbeddableRecordUriOrNull())
    }

    // ----- Spaces -----

    private val spaceAuthority = "did:plc:space123"
    private val spaceType = "com.example.forum"
    private val skey = "general"
    private val spaceRef = "at:space/$spaceAuthority/$spaceType/$skey"

    private fun spaceRecordUri(
        collection: String,
    ) = "$spaceRef/$authority/$collection/$rkey"

    @Test
    fun asRecordUriOrNull_spaceRecordKeepsCollectionType() {
        val post = spaceRecordUri(collection = PostUri.NAMESPACE)
        val parsedPost = post.asRecordUriOrNull()
        assertIs<PostUri>(parsedPost)
        assertEquals(post, parsedPost.uri)

        assertIs<ListUri>(spaceRecordUri(collection = ListUri.NAMESPACE).asRecordUriOrNull())
        assertIs<EventUri>(spaceRecordUri(collection = EventUri.NAMESPACE).asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_spaceRecordUnknownCollectionBecomesUnknownRecordUri() {
        val input = spaceRecordUri(collection = "made.up.collection")
        val parsed = input.asRecordUriOrNull()
        assertIs<UnknownRecordUri>(parsed)
        assertEquals(input, parsed.uri)
    }

    @Test
    fun asRecordUriOrNull_spaceRecordIsNotRewrittenWithAtProtoPrefix() {
        val input = spaceRecordUri(collection = PostUri.NAMESPACE)
        val parsed = input.asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(input, parsed.uri)
        assertEquals(false, parsed.uri.startsWith("at://"))
    }

    @Test
    fun asRecordUriOrNull_spaceRecordWithoutPrefixIsNotInSpace() {
        // Without "at:space/" the string is read as an unprefixed public URI, never a space one.
        val input = spaceRecordUri(collection = PostUri.NAMESPACE)
            .removePrefix(SpaceRef.PREFIX)
        val parsed = input.asRecordUriOrNull()
        assertEquals(false, parsed?.isInSpace)
        assertNull(input.asSpaceRefOrNull())
    }

    @Test
    fun asRecordUriOrNull_oldAlphaSpaceSyntaxIsNotASpaceRecord() {
        val input = "at://$spaceAuthority/space/$spaceType/$skey/$authority/${PostUri.NAMESPACE}/$rkey"
        val parsed = input.asRecordUriOrNull()
        assertIs<UnknownRecordUri>(parsed)
        assertEquals(false, parsed.isInSpace)
    }

    @Test
    fun spaceRecord_accessorsResolveAuthorCollectionAndRkey() {
        val parsed = spaceRecordUri(collection = PostUri.NAMESPACE).asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(ProfileId(authority), parsed.profileId())
        assertEquals(RecordKey(rkey), parsed.recordKey)
        assertEquals(PostUri.NAMESPACE, parsed.requireCollection())
    }

    @Test
    fun spaceRecord_isInSpaceAndResolvesItsSpace() {
        val parsed = spaceRecordUri(collection = PostUri.NAMESPACE).asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(true, parsed.isInSpace)

        val space = parsed.spaceRefOrNull()
        assertEquals(SpaceRef(spaceRef), space)
        assertEquals(ProfileId(spaceAuthority), space?.authority)
        assertEquals(spaceType, space?.spaceType)
        assertEquals(skey, space?.skey)
    }

    @Test
    fun publicRecord_isNotInSpace() {
        val parsed = "at://$authority/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(false, parsed.isInSpace)
        assertNull(parsed.spaceRefOrNull())
    }

    @Test
    fun asRecordUriOrNull_spaceReferenceIsNotARecord() {
        assertNull(spaceRef.asRecordUriOrNull())
    }

    @Test
    fun asSpaceRefOrNull_parsesSpaceReference() {
        val parsed = spaceRef.asSpaceRefOrNull()
        assertEquals(SpaceRef(spaceRef), parsed)
        assertEquals(ProfileId(spaceAuthority), parsed?.authority)
        assertEquals(spaceType, parsed?.spaceType)
        assertEquals(skey, parsed?.skey)
    }

    @Test
    fun asSpaceRefOrNull_rejectsRecordsAndPublicUris() {
        assertNull(spaceRecordUri(collection = PostUri.NAMESPACE).asSpaceRefOrNull())
        assertNull("at://$authority/${PostUri.NAMESPACE}/$rkey".asSpaceRefOrNull())
        assertNull("at:space/$spaceAuthority/$spaceType".asSpaceRefOrNull())
        assertNull("at:space/$spaceAuthority/$spaceType/".asSpaceRefOrNull())
        assertNull("$spaceRef/".asSpaceRefOrNull())
        assertNull("$spaceRef?ref=share".asSpaceRefOrNull())
        assertNull("at://$spaceAuthority/space/$spaceType/$skey".asSpaceRefOrNull())
    }

    @Test
    fun asSpaceRefOrNull_rejectsHandleAuthority() {
        assertNull("at:space/heron.tunji.dev/$spaceType/$skey".asSpaceRefOrNull())
    }

    @Test
    fun asRecordUriOrNull_malformedSpaceRecordsReturnNull() {
        // Missing segments
        assertNull("$spaceRef/$authority/${PostUri.NAMESPACE}".asRecordUriOrNull())
        assertNull("$spaceRef/$authority".asRecordUriOrNull())
        assertNull("at:space/$spaceAuthority/$spaceType".asRecordUriOrNull())
        assertNull("at:space/$spaceAuthority".asRecordUriOrNull())
        // Empty segments
        assertNull("at:space/$spaceAuthority/$spaceType//$authority/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull())
        assertNull("$spaceRef//${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull())
        assertNull("$spaceRef/$authority//$rkey".asRecordUriOrNull())
        // Trailing slash and extra segments
        assertNull("${spaceRecordUri(collection = PostUri.NAMESPACE)}/".asRecordUriOrNull())
        assertNull("${spaceRecordUri(collection = PostUri.NAMESPACE)}/extra".asRecordUriOrNull())
        // Query and fragment
        assertNull("${spaceRecordUri(collection = PostUri.NAMESPACE)}?ref=share".asRecordUriOrNull())
        assertNull("${spaceRecordUri(collection = PostUri.NAMESPACE)}#/text".asRecordUriOrNull())
    }

    @Test
    fun asRecordUriOrNull_spaceRecordRejectsHandles() {
        // Handle as the space authority
        assertNull("at:space/heron.tunji.dev/$spaceType/$skey/$authority/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull())
        // Handle as the author
        assertNull("$spaceRef/heron.tunji.dev/${PostUri.NAMESPACE}/$rkey".asRecordUriOrNull())
        assertNull(
            recordUriOrNull(
                profileId = ProfileId("heron.tunji.dev"),
                namespace = PostUri.NAMESPACE,
                recordKey = RecordKey(rkey),
                space = SpaceRef(spaceRef),
            ),
        )
    }

    @Test
    fun asRecordUriOrNull_publicRkeyWithSlashKeepsExistingBehavior() {
        val input = "at://$authority/${PostUri.NAMESPACE}/$rkey/extra"
        val parsed = input.asRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(RecordKey("$rkey/extra"), parsed.recordKey)
        assertEquals(false, parsed.isInSpace)
    }

    @Test
    fun asEmbeddableRecordUriOrNull_parsesSpaceRecord() {
        val input = spaceRecordUri(collection = PostUri.NAMESPACE)
        val parsed = input.asEmbeddableRecordUriOrNull()
        assertIs<PostUri>(parsed)
        assertEquals(input, parsed.uri)
        assertNull(spaceRecordUri(collection = FollowUri.NAMESPACE).asEmbeddableRecordUriOrNull())
    }

    @Test
    fun recordUriOrNull_buildsSpaceRecordUri() {
        val built = recordUriOrNull(
            profileId = ProfileId(authority),
            namespace = PostUri.NAMESPACE,
            recordKey = RecordKey(rkey),
            space = SpaceRef(spaceRef),
        )
        assertIs<PostUri>(built)
        assertEquals(spaceRecordUri(collection = PostUri.NAMESPACE), built.uri)
    }

    @Test
    fun recordUriOrNull_withoutSpaceBuildsPublicUri() {
        val built = recordUriOrNull(
            profileId = ProfileId(authority),
            namespace = PostUri.NAMESPACE,
            recordKey = RecordKey(rkey),
        )
        assertIs<PostUri>(built)
        assertEquals("at://$authority/${PostUri.NAMESPACE}/$rkey", built.uri)
    }
}
