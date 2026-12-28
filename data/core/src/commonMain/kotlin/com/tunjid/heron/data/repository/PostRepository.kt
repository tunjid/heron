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

package com.tunjid.heron.data.repository

import app.bsky.bookmark.CreateBookmarkRequest
import app.bsky.bookmark.DeleteBookmarkRequest
import app.bsky.bookmark.GetBookmarksQueryParams
import app.bsky.bookmark.GetBookmarksResponse
import app.bsky.feed.GetLikesQueryParams
import app.bsky.feed.GetLikesResponse
import app.bsky.feed.GetPostVersionsQueryParams
import app.bsky.feed.GetPostsQueryParams
import app.bsky.feed.GetQuotesQueryParams
import app.bsky.feed.GetQuotesResponse
import app.bsky.feed.GetQuotesSort
import app.bsky.feed.GetRepostedByQueryParams
import app.bsky.feed.GetRepostedByResponse
import app.bsky.feed.Like
import app.bsky.feed.Like as BskyLike
import app.bsky.feed.Post as BskyPost
import app.bsky.feed.PostReplyRef
import app.bsky.feed.PostView
import app.bsky.feed.Repost
import app.bsky.feed.Repost as BskyRepost
import com.atproto.repo.ApplyWritesCreate
import com.atproto.repo.ApplyWritesRequest
import com.atproto.repo.ApplyWritesRequestWriteUnion
import com.atproto.repo.CreateRecordRequest
import com.atproto.repo.CreateRecordResponse
import com.atproto.repo.CreateRecordValidationStatus
import com.atproto.repo.DeleteRecordRequest
import com.atproto.repo.PutRecordRequest
import com.atproto.repo.StrongRef
import com.atproto.repo.UploadBlobResponse
import com.tunjid.heron.data.core.models.Cursor
import com.tunjid.heron.data.core.models.CursorList
import com.tunjid.heron.data.core.models.CursorQuery
import com.tunjid.heron.data.core.models.Link
import com.tunjid.heron.data.core.models.LinkPreview
import com.tunjid.heron.data.core.models.Post
import com.tunjid.heron.data.core.models.PostUri
import com.tunjid.heron.data.core.models.ProfileWithViewerState
import com.tunjid.heron.data.core.models.TimelineItem
import com.tunjid.heron.data.core.models.externalEmbed
import com.tunjid.heron.data.core.models.offset
import com.tunjid.heron.data.core.models.value
import com.tunjid.heron.data.core.types.DraftId
import com.tunjid.heron.data.core.types.Id
import com.tunjid.heron.data.core.types.LikeUri
import com.tunjid.heron.data.core.types.PostUri
import com.tunjid.heron.data.core.types.ProfileId
import com.tunjid.heron.data.core.types.RecordKey
import com.tunjid.heron.data.core.types.RepostUri
import com.tunjid.heron.data.core.types.ThreadGateUri
import com.tunjid.heron.data.core.types.UnauthorizedException
import com.tunjid.heron.data.core.types.recordKey
import com.tunjid.heron.data.core.utilities.File
import com.tunjid.heron.data.core.utilities.Outcome
import com.tunjid.heron.data.core.utilities.asFailureOutcome
import com.tunjid.heron.data.database.TransactionWriter
import com.tunjid.heron.data.database.daos.EventDao
import com.tunjid.heron.data.database.daos.PostDao
import com.tunjid.heron.data.database.daos.partialUpsert
import com.tunjid.heron.data.database.entities.PopulatedProfileEntity
import com.tunjid.heron.data.database.entities.PostEntity
import com.tunjid.heron.data.database.entities.asExternalModel
import com.tunjid.heron.data.database.entities.asExternalModelWithViewerState
import com.tunjid.heron.data.database.entities.postembeds.PostExternalAssociatedRecordEntity
import com.tunjid.heron.data.database.entities.profile.PostViewerStatisticsEntity
import com.tunjid.heron.data.di.IODispatcher
import com.tunjid.heron.data.files.FileManager
import com.tunjid.heron.data.network.NetworkService
import com.tunjid.heron.data.network.VideoUploadService
import com.tunjid.heron.data.network.models.post
import com.tunjid.heron.data.network.models.toNetworkRecord
import com.tunjid.heron.data.platform.Platform
import com.tunjid.heron.data.platform.current
import com.tunjid.heron.data.repository.records.editRecord
import com.tunjid.heron.data.repository.records.putEventRecord
import com.tunjid.heron.data.repository.records.withPostEdits
import com.tunjid.heron.data.utilities.MediaBlob
import com.tunjid.heron.data.utilities.add
import com.tunjid.heron.data.utilities.asJsonContent
import com.tunjid.heron.data.utilities.distinctUntilChangedMapNotNull
import com.tunjid.heron.data.utilities.draft.PostDraftDataSource
import com.tunjid.heron.data.utilities.facet
import com.tunjid.heron.data.utilities.mapCatchingUnlessCancelled
import com.tunjid.heron.data.utilities.mediaFileUploads
import com.tunjid.heron.data.utilities.multipleEntitysaver.MultipleEntitySaverProvider
import com.tunjid.heron.data.utilities.multipleEntitysaver.add
import com.tunjid.heron.data.utilities.nextCursorFlow
import com.tunjid.heron.data.utilities.postEmbedUnion
import com.tunjid.heron.data.utilities.profileLookup.ProfileLookup
import com.tunjid.heron.data.utilities.recordResolver.RecordResolver
import com.tunjid.heron.data.utilities.runCatchingUnlessCancelled
import com.tunjid.heron.data.utilities.toOutcome
import com.tunjid.heron.data.utilities.uploadFileBlob
import com.tunjid.heron.data.utilities.withRefresh
import com.tunjid.heron.data.utilities.writequeue.WriteProgress
import dev.zacsweers.metro.Inject
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.put
import sh.christian.ozone.api.AtUri
import sh.christian.ozone.api.Cid
import sh.christian.ozone.api.Did
import sh.christian.ozone.api.Language
import sh.christian.ozone.api.Nsid
import sh.christian.ozone.api.RKey
import sh.christian.ozone.api.model.Blob
import sh.christian.ozone.api.model.JsonContent

@Serializable
data class PostDataQuery(
    val profileId: Id.Profile,
    val postRecordKey: RecordKey,
    override val data: CursorQuery.Data,
) : CursorQuery

@Serializable
data class PostQuotesQuery(
    val sort: Sort,
    val profileId: Id.Profile,
    val postRecordKey: RecordKey,
    override val data: CursorQuery.Data,
) : CursorQuery {
    enum class Sort {
        Top,
        Latest,
    }
}

interface PostRepository {

    fun likedBy(
        query: PostDataQuery,
        cursor: Cursor,
    ): Flow<CursorList<ProfileWithViewerState>>

    fun repostedBy(
        query: PostDataQuery,
        cursor: Cursor,
    ): Flow<CursorList<ProfileWithViewerState>>

    fun quotes(
        query: PostQuotesQuery,
        cursor: Cursor,
    ): Flow<CursorList<TimelineItem>>

    fun saved(
        query: CursorQuery,
        cursor: Cursor,
    ): Flow<CursorList<TimelineItem>>

    fun post(
        uri: PostUri,
    ): Flow<Post>

    /**
     * The versions of the post at [uri], newest first, including the current one. These are
     * fetched from the network and not stored, so nothing is emitted when offline.
     */
    fun postVersions(
        uri: PostUri,
    ): Flow<List<Post>>

    fun drafts(
        query: CursorQuery,
        cursor: Cursor,
    ): Flow<CursorList<Post.Draft>>

    suspend fun sendInteraction(
        interaction: Post.Interaction,
    ): Outcome

    suspend fun putPost(
        request: Post.Create.Request,
    ): Outcome

    suspend fun saveDraft(
        draft: Post.Draft,
    ): Result<DraftId>

    suspend fun deleteDraft(
        id: DraftId,
    ): Outcome
}

@Inject
internal class OfflinePostRepository(
    @param:IODispatcher
    private val ioDispatcher: CoroutineDispatcher,
    private val postDao: PostDao,
    private val multipleEntitySaverProvider: MultipleEntitySaverProvider,
    private val networkService: NetworkService,
    private val httpClient: HttpClient,
    private val videoUploadService: VideoUploadService,
    private val transactionWriter: TransactionWriter,
    private val fileManager: FileManager,
    private val savedStateDataSource: SavedStateDataSource,
    private val profileLookup: ProfileLookup,
    private val recordResolver: RecordResolver,
    private val postDraftDataSource: PostDraftDataSource,
    private val eventDao: EventDao,
) : PostRepository {

    override fun likedBy(
        query: PostDataQuery,
        cursor: Cursor,
    ): Flow<CursorList<ProfileWithViewerState>> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            withResolvedPostUri(
                signedInProfileId = signedInProfileId,
                profileId = query.profileId,
                postRecordKey = query.postRecordKey,
            ) { postUri ->
                combine(
                    postDao.likedBy(
                        postUri = postUri.uri,
                        viewingProfileId = signedInProfileId?.id,
                        offset = query.data.offset,
                        limit = query.data.limit,
                    )
                        .distinctUntilChanged()
                        .map(List<PopulatedProfileEntity>::asExternalModels),

                    networkService.nextCursorFlow(
                        currentCursor = cursor,
                        currentRequestWithNextCursor = {
                            getLikes(
                                GetLikesQueryParams(
                                    uri = postUri.uri.let(::AtUri),
                                    limit = query.data.limit,
                                    cursor = cursor.value,
                                ),
                            )
                        },
                        nextCursor = GetLikesResponse::cursor,
                        onResponse = {
                            multipleEntitySaverProvider.saveInTransaction {
                                likes.forEach {
                                    add(
                                        viewingProfileId = signedInProfileId,
                                        postUri = postUri,
                                        like = it,
                                    )
                                }
                            }
                        },
                    ),
                    ::CursorList,
                ).distinctUntilChanged()
            }
        }
            .flowOn(ioDispatcher)

    override fun repostedBy(
        query: PostDataQuery,
        cursor: Cursor,
    ): Flow<CursorList<ProfileWithViewerState>> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            withResolvedPostUri(
                signedInProfileId = signedInProfileId,
                profileId = query.profileId,
                postRecordKey = query.postRecordKey,
            ) { postUri ->
                // indexedAt and other metadata is not provided by the response;
                // nothing is persistedand this request does not work offline.
                profileLookup.profilesWithViewerState(
                    signedInProfileId = signedInProfileId,
                    cursor = cursor,
                    responseFetcher = {
                        getRepostedBy(
                            GetRepostedByQueryParams(
                                uri = postUri.uri.let(::AtUri),
                                limit = query.data.limit,
                                cursor = cursor.value,
                            ),
                        )
                    },
                    responseProfileViews = GetRepostedByResponse::repostedBy,
                    responseCursor = GetRepostedByResponse::cursor,
                )
            }
        }
            .flowOn(ioDispatcher)

    override fun quotes(
        query: PostQuotesQuery,
        cursor: Cursor,
    ): Flow<CursorList<TimelineItem>> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            withResolvedPostUri(
                signedInProfileId = signedInProfileId,
                profileId = query.profileId,
                postRecordKey = query.postRecordKey,
            ) { postUri ->
                combine(
                    when (query.sort) {
                        PostQuotesQuery.Sort.Latest -> postDao.quotedPostLatestUriAndEmbeddedRecordUris(
                            quotedPostUri = postUri.uri,
                            offset = query.data.offset,
                            limit = query.data.limit,
                        )
                        PostQuotesQuery.Sort.Top -> postDao.quotedPostTopUriAndEmbeddedRecordUris(
                            quotedPostUri = postUri.uri,
                            offset = query.data.offset,
                            limit = query.data.limit,
                        )
                    }
                        .distinctUntilChanged()
                        .flatMapLatest { quotedPostUriAndEmbeddedRecordUris ->
                            recordResolver.timelineItems(
                                items = quotedPostUriAndEmbeddedRecordUris,
                                signedInProfileId = signedInProfileId,
                                postUri = PostEntity.UriWithEmbeddedRecordUri::uri,
                                associatedRecordUris = { post ->
                                    buildList {
                                        post.embeddedRecordUri?.let(::add)
                                        post.associatedRecords
                                            .mapTo(this, PostExternalAssociatedRecordEntity::recordUri)
                                        post.quotedPostAssociatedRecords
                                            .mapTo(this, PostExternalAssociatedRecordEntity::recordUri)
                                    }
                                },
                                associatedProfileIds = {
                                    emptyList()
                                },
                                block = { item ->
                                    push(
                                        TimelineItem.Single(
                                            id = item.uri.uri,
                                            post = post,
                                            isMuted = isMuted(post),
                                            threadGate = threadGate(item.uri),
                                            appliedLabels = appliedLabels,
                                            signedInProfileId = signedInProfileId,
                                        ),
                                    )
                                },
                            )
                        },
                    networkService.nextCursorFlow(
                        currentCursor = cursor,
                        currentRequestWithNextCursor = {
                            getQuotes(
                                GetQuotesQueryParams(
                                    uri = postUri.uri.let(::AtUri),
                                    sort = when (query.sort) {
                                        PostQuotesQuery.Sort.Latest -> GetQuotesSort.Latest
                                        PostQuotesQuery.Sort.Top -> GetQuotesSort.Top
                                    },
                                    limit = query.data.limit,
                                    cursor = cursor.value,
                                ),
                            )
                        },
                        nextCursor = GetQuotesResponse::cursor,
                        onResponse = {
                            multipleEntitySaverProvider.saveInTransaction {
                                posts.forEach { postView ->
                                    add(
                                        viewingProfileId = signedInProfileId,
                                        postView = postView,
                                    )
                                }
                            }
                        },
                    ),
                    ::CursorList,
                )
            }
        }
            .flowOn(ioDispatcher)

    override fun saved(
        query: CursorQuery,
        cursor: Cursor,
    ): Flow<CursorList<TimelineItem>> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            if (signedInProfileId == null) {
                return@singleSessionFlow emptyFlow()
            }

            combine(
                postDao.bookmarkedPostUriAndEmbeddedRecordUris(
                    viewingProfileId = signedInProfileId.id,
                    offset = query.data.offset,
                    limit = query.data.limit,
                )
                    .distinctUntilChanged()
                    .flatMapLatest { bookmarkedPostUriAndEmbeddedRecordUris ->
                        recordResolver.timelineItems(
                            items = bookmarkedPostUriAndEmbeddedRecordUris,
                            signedInProfileId = signedInProfileId,
                            postUri = PostEntity.UriWithEmbeddedRecordUri::uri,
                            associatedRecordUris = { post ->
                                buildList {
                                    post.embeddedRecordUri?.let(::add)
                                    post.associatedRecords
                                        .mapTo(this, PostExternalAssociatedRecordEntity::recordUri)
                                    post.quotedPostAssociatedRecords
                                        .mapTo(this, PostExternalAssociatedRecordEntity::recordUri)
                                }
                            },
                            associatedProfileIds = {
                                emptyList()
                            },
                            block = { item ->
                                push(
                                    TimelineItem.Single(
                                        id = item.uri.uri,
                                        post = post,
                                        isMuted = isMuted(post),
                                        threadGate = threadGate(item.uri),
                                        appliedLabels = appliedLabels,
                                        signedInProfileId = signedInProfileId,
                                    ),
                                )
                            },
                        )
                    },
                networkService.nextCursorFlow(
                    currentCursor = cursor,
                    currentRequestWithNextCursor = {
                        getBookmarks(
                            GetBookmarksQueryParams(
                                limit = query.data.limit,
                                cursor = cursor.value,
                            ),
                        )
                    },
                    nextCursor = GetBookmarksResponse::cursor,
                    onResponse = {
                        multipleEntitySaverProvider.saveInTransaction {
                            bookmarks.forEach { bookmarkView ->
                                add(
                                    viewingProfileId = signedInProfileId,
                                    bookmarkView = bookmarkView,
                                )
                            }
                        }
                    },
                ),
                ::CursorList,
            )
        }
            .flowOn(ioDispatcher)

    override fun post(
        uri: PostUri,
    ): Flow<Post> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            postDao.posts(
                viewingProfileId = signedInProfileId?.id,
                postUris = setOf(uri),
            )
                .distinctUntilChangedMapNotNull {
                    it.firstOrNull()?.asExternalModel(
                        embeddedRecords = emptyList(),
                    )
                }
        }
            .flowOn(ioDispatcher)

    override fun postVersions(
        uri: PostUri,
    ): Flow<List<Post>> =
        savedStateDataSource.singleSessionFlow { signedInProfileId ->
            flow {
                val versions = networkService.runCatchingWithMonitoredNetworkRetry {
                    getPostVersions(
                        params = GetPostVersionsQueryParams(
                            uri = uri.uri.let(::AtUri),
                        ),
                    )
                }
                    .getOrNull()
                    ?.versions
                    ?: return@flow

                emit(
                    versions.map { postView ->
                        postView.post(
                            viewingProfileId = signedInProfileId,
                        )
                    },
                )
            }
        }
            .flowOn(ioDispatcher)

    override fun drafts(
        query: CursorQuery,
        cursor: Cursor,
    ): Flow<CursorList<Post.Draft>> =
        postDraftDataSource.drafts(
            query = query,
            cursor = cursor,
        )

    override suspend fun saveDraft(
        draft: Post.Draft,
    ): Result<DraftId> = postDraftDataSource.saveDraft(draft)

    override suspend fun deleteDraft(
        id: DraftId,
    ): Outcome = postDraftDataSource.deleteDraft(id)

    override suspend fun putPost(
        request: Post.Create.Request,
    ): Outcome = when (val origin = request.metadata.origin) {
        is Post.Create.Edit -> editPost(
            request = request,
            edit = origin,
        )
        is Post.Create.Origin.Draft -> createPost(
            request = request,
            sourceDraftId = origin.id,
        )
        null -> createPost(
            request = request,
            sourceDraftId = null,
        )
    }

    private suspend fun editPost(
        request: Post.Create.Request,
        edit: Post.Create.Edit,
    ): Outcome = savedStateDataSource.inCurrentProfileSession currentSession@{ signedInProfileId ->
        if (signedInProfileId == null) return@currentSession expiredSessionOutcome()

        val post = edit.post
        if (post.author.did != signedInProfileId) return@currentSession UnauthorizedException(
            signedInProfileId = signedInProfileId,
            profileId = post.author.did,
        ).asFailureOutcome()

        // The AppView ignores late or repeat edits, but the PDS would still take them and drift
        // from it.
        if (Clock.System.now() >= edit.closesAt) return@currentSession IllegalStateException(
            "The edit window for ${post.uri} has closed",
        ).asFailureOutcome()
        if (post.editedAt != null) return@currentSession IllegalStateException(
            "${post.uri} has already been edited",
        ).asFailureOutcome()

        val facets = profileLookup.resolveProfileHandleLinks(
            links = request.links,
        ).facet()

        networkService.editRecord(
            uri = post.uri,
            swapRecord = post.cid.id.let(::Cid),
            transform = {
                withPostEdits(
                    text = request.text,
                    facets = facets,
                    langs = request.metadata.langs,
                    altTexts = edit.altTexts,
                )
            },
        )
            .mapCatchingUnlessCancelled { cid ->
                // The PDS takes any update, but the AppView only shows the edits it accepts.
                val updatedPostView = networkService.awaitPostView(
                    postUri = post.uri,
                    isUpdated = { postView ->
                        postView.cid == cid
                    },
                )
                requireNotNull(updatedPostView) {
                    "The AppView did not accept the edit to ${post.uri}"
                }
            }
            .toOutcome { postView ->
                currentCoroutineContext()[WriteProgress]?.onPublished()
                multipleEntitySaverProvider.saveInTransaction {
                    add(
                        viewingProfileId = signedInProfileId,
                        postView = postView,
                    )
                }
            }
    } ?: expiredSessionOutcome()

    private suspend fun createPost(
        request: Post.Create.Request,
        sourceDraftId: DraftId?,
    ): Outcome = savedStateDataSource.inCurrentProfileSession currentSession@{ signedInProfileId ->
        if (signedInProfileId == null) return@currentSession expiredSessionOutcome()

        val writes = mutableListOf<ApplyWritesCreate>()
        val now = Clock.System.now()

        val postRecordKey = RecordKey.generate()
        val rKey = RKey(postRecordKey.value)
        val postUri = PostUri(
            profileId = request.authorId,
            postRecordKey = postRecordKey,
        )

        val blobsResult = fileManager.mediaFileUploads(
            files = request.metadata.embeddedMedia,
        ) { file ->
            when (file) {
                is File.Media.Photo -> networkService.uploadFileBlob(
                    file = file,
                )

                is File.Media.Video -> videoUploadService.uploadVideo(
                    file = file,
                )
            }
        }
        val blobs = blobsResult.getOrNull() ?: return@currentSession Outcome.Failure(
            requireNotNull(blobsResult.exceptionOrNull()),
        )

        // Write an event if applicable. If that fails, so does the post.
        // The post then links to the event's atmo.rsvp page and reuses its thumbnail.
        val event = request.metadata.event
        val eventThumbBlob = event?.let { upsert ->
            networkService.putEventRecord(
                put = upsert,
                signedInProfileId = signedInProfileId,
                fileManager = fileManager,
                eventDao = eventDao,
                multipleEntitySaverProvider = multipleEntitySaverProvider,
            ).getOrElse { return@currentSession Outcome.Failure(it) }
        }

        // An external link card only applies when the post has no media.
        val linkPreview = when (event) {
            null -> request.metadata.linkPreview
            else -> LinkPreview(embed = event.externalEmbed)
        }?.takeIf {
            blobs.isEmpty()
        }
        val externalThumbBlob = if (event != null) eventThumbBlob else linkPreview?.embed
            ?.thumb
            ?.uri
            ?.let {
                runCatchingUnlessCancelled {
                    httpClient.prepareGet(it).execute { response ->
                        networkService.pipeNetworkBlob(
                            data = response,
                        ).getOrThrow()
                    }
                }.getOrNull()
            }

        writes.add(
            ApplyWritesCreate(
                collection = Nsid(PostUri.NAMESPACE),
                rkey = rKey,
                value = request.postNetworkRecord(
                    blobs = blobs,
                    linkPreview = linkPreview,
                    externalThumbBlob = externalThumbBlob,
                    createdAt = now,
                ),
            ),
        )

        val threadGateAllowed = request.metadata.allowed
        if (threadGateAllowed != null) writes.add(
            ApplyWritesCreate(
                collection = Nsid(ThreadGateUri.NAMESPACE),
                rkey = rKey,
                value = threadGateAllowed.toNetworkRecord(
                    postUri = postUri,
                    createdAt = now,
                ),
            ),
        )

        networkService.runCatchingWithMonitoredNetworkRetry {
            applyWrites(
                ApplyWritesRequest(
                    repo = request.authorId.id.let(::Did),
                    writes = writes.map(ApplyWritesRequestWriteUnion::Create),
                    validate = true,
                ),
            )
        }.toOutcome {
            currentCoroutineContext()[WriteProgress]?.onPublished()
            // Only delete the uploaded media once the post has been created, so the
            // write can be safely retried with the source files intact if it fails.
            (request.metadata.embeddedMedia + listOfNotNull(event?.thumbnail)).forEach { file ->
                runCatchingUnlessCancelled {
                    fileManager.delete(file)
                }
            }
            // If this post was published from a draft, remove the draft now that it is live.
            if (sourceDraftId != null) runCatchingUnlessCancelled {
                postDraftDataSource.deleteDraft(sourceDraftId)
            }
        }
    } ?: expiredSessionOutcome()

    override suspend fun sendInteraction(
        interaction: Post.Interaction,
    ): Outcome = savedStateDataSource.inCurrentProfileSession { signedInProfileId ->
        if (signedInProfileId == null) return@inCurrentProfileSession expiredSessionOutcome()

        when (interaction) {
            is Post.Interaction.Create -> networkService.runCatchingWithMonitoredNetworkRetry {
                when (interaction) {
                    is Post.Interaction.Create.Bookmark -> createBookmark(
                        CreateBookmarkRequest(
                            uri = interaction.postUri.uri.let(::AtUri),
                            cid = interaction.postId.id.let(::Cid),
                        ),
                    ).map { true to interaction.postId.id }

                    is Post.Interaction.Create.Like -> createRecord(
                        CreateRecordRequest(
                            repo = signedInProfileId.id.let(::Did),
                            collection = Nsid(LikeUri.NAMESPACE),
                            record = BskyLike(
                                subject = StrongRef(
                                    cid = interaction.postId.id.let(::Cid),
                                    uri = interaction.postUri.uri.let(::AtUri),
                                ),
                                createdAt = Clock.System.now(),
                            ).asJsonContent(Like.serializer()),
                        ),
                    ).map(CreateRecordResponse::successWithUri)

                    is Post.Interaction.Create.Repost -> createRecord(
                        CreateRecordRequest(
                            repo = signedInProfileId.id.let(::Did),
                            collection = Nsid(RepostUri.NAMESPACE),
                            record = BskyRepost(
                                subject = StrongRef(
                                    cid = interaction.postId.id.let(::Cid),
                                    uri = interaction.postUri.uri.let(::AtUri),
                                ),
                                createdAt = Clock.System.now(),
                            ).asJsonContent(Repost.serializer()),
                        ),
                    ).map(CreateRecordResponse::successWithUri)
                }
            }.toOutcome { (succeeded, uriOrCidString) ->
                if (!succeeded) throw Exception("Record creation failed validation")
                transactionWriter.inTransaction {
                    when (interaction) {
                        is Post.Interaction.Create.Like -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Like(
                                    likeUri = uriOrCidString.let(::LikeUri),
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                            postDao.updateLikeCount(
                                postUri = interaction.postUri.uri,
                                isIncrement = true,
                            )
                        }
                        is Post.Interaction.Create.Repost -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Repost(
                                    repostUri = uriOrCidString.let(::RepostUri),
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                            postDao.updateRepostCount(
                                postUri = interaction.postUri.uri,
                                isIncrement = true,
                            )
                        }
                        is Post.Interaction.Create.Bookmark -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Bookmark(
                                    bookmarked = true,
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                        }
                    }
                }
            }

            is Post.Interaction.Delete -> networkService.runCatchingWithMonitoredNetworkRetry {
                when (interaction) {
                    is Post.Interaction.Delete.RemoveBookmark -> deleteBookmark(
                        DeleteBookmarkRequest(interaction.postUri.uri.let(::AtUri)),
                    )
                    is Post.Interaction.Delete.RemoveRepost -> deleteRecord(
                        DeleteRecordRequest(
                            repo = signedInProfileId.id.let(::Did),
                            collection = Nsid(RepostUri.NAMESPACE),
                            rkey = interaction.repostUri.recordKey.value.let(::RKey),
                        ),
                    )
                    is Post.Interaction.Delete.Unlike -> deleteRecord(
                        DeleteRecordRequest(
                            repo = signedInProfileId.id.let(::Did),
                            collection = Nsid(LikeUri.NAMESPACE),
                            rkey = interaction.likeUri.recordKey.value.let(::RKey),
                        ),
                    )
                }
            }.toOutcome {
                transactionWriter.inTransaction {
                    when (interaction) {
                        is Post.Interaction.Delete.Unlike -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Like(
                                    likeUri = null,
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                            postDao.updateLikeCount(interaction.postUri.uri, false)
                        }
                        is Post.Interaction.Delete.RemoveRepost -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Repost(
                                    repostUri = null,
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                            postDao.updateRepostCount(interaction.postUri.uri, false)
                        }
                        is Post.Interaction.Delete.RemoveBookmark -> {
                            upsertInteraction(
                                partial = PostViewerStatisticsEntity.Partial.Bookmark(
                                    bookmarked = false,
                                    postUri = interaction.postUri,
                                    viewingProfileId = signedInProfileId,
                                ),
                            )
                            postDao.deleteBookmark(
                                postUri = interaction.postUri,
                                viewingProfileId = signedInProfileId,
                            )
                        }
                    }
                }
            }
            is Post.Interaction.Upsert.Gate -> {
                val repo = signedInProfileId.id.let(::Did)
                val collection = Nsid(ThreadGateUri.NAMESPACE)
                val record = interaction.toNetworkRecord()
                val recordKey = interaction.postUri
                    .recordKey
                    .value
                    .let(::RKey)

                networkService.runCatchingWithMonitoredNetworkRetry {
                    putRecord(
                        PutRecordRequest(
                            repo = repo,
                            collection = collection,
                            record = record,
                            rkey = recordKey,
                        ),
                    )
                }
                    .mapCatchingUnlessCancelled { response ->
                        val updatedPostView = networkService.awaitPostView(
                            postUri = interaction.postUri,
                            isUpdated = { postView ->
                                postView.threadgate?.cid == response.cid
                            },
                        )
                        requireNotNull(updatedPostView) {
                            "Failed to update thread gate"
                        }
                    }
                    .toOutcome { postView ->
                        multipleEntitySaverProvider.saveInTransaction {
                            add(
                                viewingProfileId = signedInProfileId,
                                postView = postView,
                            )
                        }
                    }
            }
        }
    } ?: expiredSessionOutcome()

    private suspend fun upsertInteraction(
        partial: PostViewerStatisticsEntity.Partial,
    ) {
        partialUpsert(
            items = listOf(partial.asFull()),
            partialMapper = { listOf(partial) },
            insertEntities = postDao::insertOrIgnorePostStatistics,
            updatePartials = {
                when (partial) {
                    is PostViewerStatisticsEntity.Partial.Like ->
                        postDao.updatePostStatisticsLikes(listOf(partial))

                    is PostViewerStatisticsEntity.Partial.Repost ->
                        postDao.updatePostStatisticsReposts(listOf(partial))

                    is PostViewerStatisticsEntity.Partial.Bookmark ->
                        postDao.updatePostStatisticsBookmarks(listOf(partial))
                }
            },
        )
    }

    private fun <T> withResolvedPostUri(
        signedInProfileId: ProfileId?,
        profileId: Id.Profile,
        postRecordKey: RecordKey,
        block: (PostUri) -> Flow<T>,
    ): Flow<T> = flow {
        val profileDid = profileLookup.lookupProfileDid(
            profileId = profileId,
        ) ?: return@flow

        val resolvedId = ProfileId(profileDid.did)
        val postUri = PostUri(
            profileId = resolvedId,
            postRecordKey = postRecordKey,
        )

        emitAll(
            block(postUri)
                .withRefresh {
                    profileLookup.refreshProfile(
                        signedInProfileId = signedInProfileId,
                        profileId = resolvedId,
                    )
                },
        )
    }

    private suspend fun Post.Create.Request.postNetworkRecord(
        blobs: List<MediaBlob>,
        linkPreview: LinkPreview?,
        externalThumbBlob: Blob?,
        createdAt: Instant,
    ): JsonContent {
        val resolvedLinks: List<Link> = profileLookup.resolveProfileHandleLinks(
            links = links,
        )
        val reply = metadata.reply?.parent?.let { parent ->
            val parentRef = StrongRef(
                uri = parent.uri.uri.let(::AtUri),
                cid = parent.cid.id.let(::Cid),
            )
            when (val ref = parent.record?.replyRef) {
                // Starting a new thread
                null -> PostReplyRef(
                    root = parentRef,
                    parent = parentRef,
                )
                // Continuing a thread
                else -> PostReplyRef(
                    root = StrongRef(
                        uri = ref.rootUri.uri.let(::AtUri),
                        cid = ref.rootCid.id.let(::Cid),
                    ),
                    parent = parentRef,
                )
            }
        }
        return BskyPost(
            text = text,
            reply = reply,
            embed = postEmbedUnion(
                embeddedRecordReference = metadata.embeddedRecordReference,
                mediaBlobs = blobs,
                linkPreview = linkPreview,
                externalThumbBlob = externalThumbBlob,
            ),
            facets = resolvedLinks.facet(),
            // The lexicon caps a post at three languages; clamp so the record's own
            // `require` never trips on publish, and omit the field entirely when unset.
            langs = metadata.langs
                .take(3)
                .map(::Language)
                .takeIf(List<Language>::isNotEmpty),
            createdAt = createdAt,
        )
            .asJsonContent(BskyPost.serializer())
            .add {
                put("via", Platform.current.description)
            }
    }
}

private fun List<PopulatedProfileEntity>.asExternalModels() =
    map(PopulatedProfileEntity::asExternalModelWithViewerState)

private fun CreateRecordResponse.successWithUri(): Pair<Boolean, String> =
    Pair(validationStatus is CreateRecordValidationStatus.Valid, uri.atUri)

private suspend fun NetworkService.pipeNetworkBlob(
    data: HttpResponse,
): Result<Blob> = runCatchingWithMonitoredNetworkRetry(
    // Response is a one-shot stream
    times = 1,
) {
    if (data.status.value !in 200..299) {
        throw Exception("Failed to fetch network blob: ${data.status}")
    }
    uploadBlob(data.bodyAsChannel())
        .map(UploadBlobResponse::blob)
}

private suspend fun NetworkService.awaitPostView(
    postUri: PostUri,
    isUpdated: (PostView) -> Boolean,
): PostView? {
    repeat(MaxPostViewPollAttempts) {
        val postView = runCatchingWithMonitoredNetworkRetry {
            getPosts(
                GetPostsQueryParams(
                    uris = listOf(postUri.uri.let(::AtUri)),
                ),
            )
        }
            .getOrNull()
            ?.posts
            ?.firstOrNull()

        if (postView != null && isUpdated(postView)) return postView
        delay(PostViewPollDelay)
    }
    return null
}

private val PostViewPollDelay = 2.seconds
private const val MaxPostViewPollAttempts = 4
