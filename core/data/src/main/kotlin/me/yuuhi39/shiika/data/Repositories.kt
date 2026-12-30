package me.yuuhi39.shiika.data

import androidx.paging.PagingSource
import androidx.room.Embedded
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthProvider {
    val userId: String
}

object GuestAuthProvider : AuthProvider {
    override val userId = LOCAL_GUEST
}

interface PoetryRepository {
    val libraryGeneration: StateFlow<Long>

    /** Stable for the same seed and library. An empty library returns null. */
    suspend fun featuredLine(seed: Long): FeaturedLineDetail?
    suspend fun featuredLineCount(): Int

    fun search(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, Poem>
    suspend fun poem(id: String): Poem?
    suspend fun summariesByIds(ids: List<String>): List<PoemSummary>

    fun searchSummaries(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, PoemSummary>
    fun browsePoems(filter: PoemFilter): PagingSource<Int, PoemSummary>
    suspend fun listDynasties(): List<DynastyWithCount>
    suspend fun listFormCategories(): List<FormCategoryCount>
    suspend fun listCollections(): List<CollectionWithCount>
    suspend fun listCipai(): List<CipaiWithCount>
    suspend fun listAuthors(dynastyId: String? = null): List<AuthorSummary>

    suspend fun poemDetail(id: String): PoemDetail?
    suspend fun commentaries(poemId: String): List<PoemCommentary>
    suspend fun authorDetail(id: String): AuthorDetail?
    suspend fun cipaiDetail(id: String): CipaiDetail?
}

class LocalPoetryRepository(private val databases: DatabaseFactory) : PoetryRepository {
    override val libraryGeneration = databases.libraryGeneration

    override suspend fun featuredLine(seed: Long) = databases.read { featuredLine(seed) }
    override suspend fun featuredLineCount() = databases.read { featuredLineCount() }
    override suspend fun poem(id: String) = databases.read { find(id) }
    override suspend fun summariesByIds(ids: List<String>) = databases.read { summariesByIds(ids) }

    override fun search(keyword: String, scope: Scope) = databases.paging { search(keyword, scope) }
    override fun searchSummaries(keyword: String, scope: Scope) =
        databases.paging { searchSummaries(keyword, scope) }
    override fun browsePoems(filter: PoemFilter) = databases.paging {
        browse(filter.dynastyId, filter.formCategory, filter.subgenre,
            filter.cipaiId, filter.collectionId, filter.authorId)
    }

    override suspend fun listDynasties() = databases.read { listDynasties() }
    override suspend fun listFormCategories() = databases.read { listFormCategories() }
    override suspend fun listCollections() = databases.read { listCollections() }
    override suspend fun listCipai() = databases.read { listCipai() }
    override suspend fun listAuthors(dynastyId: String?) = databases.read { listAuthors(dynastyId) }

    override suspend fun poemDetail(id: String) = databases.read { poemDetail(id) }
    override suspend fun commentaries(poemId: String) = databases.read { commentaries(poemId) }
    override suspend fun authorDetail(id: String) = databases.read { authorDetail(id) }
    override suspend fun cipaiDetail(id: String) = databases.read { cipaiDetail(id) }
}

data class FolderWithCount(@Embedded val folder: Folder, val itemCount: Int)

interface UserLibraryRepository {
    fun observeCreations(kind: CreationKind? = null): Flow<List<Creation>>
    suspend fun creation(id: String): Creation?
    suspend fun saveCreation(item: Creation): Boolean
    suspend fun deleteCreation(id: String): Boolean

    suspend fun add(item: Folder)
    suspend fun ensureDefaultFolders()
    fun defaultFolderId(type: BookmarkType): String
    suspend fun quickBookmarkToDefault(targetType: BookmarkType, targetId: String): Folder
    suspend fun folder(id: String): Folder?
    fun observeFolders(): Flow<List<FolderWithCount>>
    suspend fun renameFolder(id: String, name: String): Boolean
    suspend fun deleteFolder(id: String): Boolean

    suspend fun add(item: Bookmark)
    suspend fun bookmark(id: String): Bookmark?
    fun observeBookmarksInFolder(folderId: String): Flow<List<Bookmark>>
    fun observeBookmarksForTarget(targetType: BookmarkType, targetId: String): Flow<List<Bookmark>>
    suspend fun toggleBookmark(folderId: String, targetType: BookmarkType, targetId: String): Boolean
    suspend fun deleteBookmark(id: String): Boolean

    suspend fun add(item: Excerpt)
    suspend fun excerpt(id: String): Excerpt?
    fun observeExcerptsForPoem(poemId: String): Flow<List<Excerpt>>
    fun observeAllExcerpts(): Flow<List<Excerpt>>
    suspend fun deleteExcerpt(id: String): Boolean

    suspend fun add(item: Note)
    suspend fun note(id: String): Note?
    fun observeNotesForPoem(poemId: String): Flow<List<Note>>
    fun observeAllNotes(): Flow<List<Note>>
    suspend fun updateNoteBody(id: String, body: String): Boolean
    suspend fun deleteNote(id: String): Boolean
}

class LocalUserLibraryRepository(
    private val databases: DatabaseFactory,
    private val auth: AuthProvider,
) : UserLibraryRepository {
    private val dao get() = databases.user.library()

    override fun observeCreations(kind: CreationKind?) = dao.observeCreations(auth.userId, kind)
    override suspend fun creation(id: String) = dao.creation(id, auth.userId)
    override suspend fun saveCreation(item: Creation): Boolean {
        require(item.id.isNotBlank() && item.sync.ownerUserId == auth.userId && item.sync.deletedAt == null)
        return dao.saveCreation(item)
    }
    override suspend fun deleteCreation(id: String) =
        dao.deleteCreation(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Folder) {
        require(item.sync.ownerUserId == auth.userId)
        defaultFolderType(item.id)?.let { require(item.targetType == it) }
        dao.insert(item)
    }

    override suspend fun folder(id: String) = dao.folder(id, auth.userId)
    override suspend fun ensureDefaultFolders() = dao.ensureDefaultFolders(auth.userId)
    override fun defaultFolderId(type: BookmarkType) = type.defaultId
    override suspend fun quickBookmarkToDefault(targetType: BookmarkType, targetId: String): Folder {
        require(targetId.isNotBlank())
        return dao.quickBookmarkToDefault(targetType, targetId, auth.userId)
    }
    override fun observeFolders() = dao.observeFolders(auth.userId)
    override suspend fun renameFolder(id: String, name: String) =
        dao.renameFolder(id, name, auth.userId, System.currentTimeMillis()) == 1
    override suspend fun deleteFolder(id: String) =
        !isDefaultFolderId(id) && dao.deleteFolder(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Bookmark) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun bookmark(id: String) = dao.bookmark(id, auth.userId)
    override fun observeBookmarksInFolder(folderId: String) = dao.observeBookmarksInFolder(folderId, auth.userId)
    override fun observeBookmarksForTarget(targetType: BookmarkType, targetId: String) =
        dao.observeBookmarksForTarget(targetType, targetId, auth.userId)
    override suspend fun toggleBookmark(folderId: String, targetType: BookmarkType, targetId: String) =
        dao.toggleBookmark(folderId, targetType, targetId, auth.userId)
    override suspend fun deleteBookmark(id: String) =
        dao.deleteBookmark(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Excerpt) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun excerpt(id: String) = dao.excerpt(id, auth.userId)
    override fun observeExcerptsForPoem(poemId: String) = dao.observeExcerptsForPoem(poemId, auth.userId)
    override fun observeAllExcerpts() = dao.observeAllExcerpts(auth.userId)
    override suspend fun deleteExcerpt(id: String) =
        dao.deleteExcerpt(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Note) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun note(id: String) = dao.note(id, auth.userId)
    override fun observeNotesForPoem(poemId: String) = dao.observeNotesForPoem(poemId, auth.userId)
    override fun observeAllNotes() = dao.observeAllNotes(auth.userId)
    override suspend fun updateNoteBody(id: String, body: String) =
        dao.updateNoteBody(id, body, auth.userId, System.currentTimeMillis()) == 1
    override suspend fun deleteNote(id: String) =
        dao.deleteNote(id, auth.userId, System.currentTimeMillis()) == 1
}

interface EncyclopediaProvider {
    suspend fun lookup(cacheKey: String): WikiCache?
    suspend fun lookup(query: EncyclopediaQuery): WikiCache? =
        lookup(query.cacheKey)?.takeIf { it.source == query.source }
}

class CacheOnlyProvider(private val databases: DatabaseFactory) : EncyclopediaProvider {
    override suspend fun lookup(cacheKey: String) = databases.user.library().cached(cacheKey)
}

interface EncyclopediaRepository {
    suspend fun lookup(cacheKey: String): WikiCache?
    suspend fun lookup(query: EncyclopediaQuery): WikiCache? =
        lookup(query.cacheKey)?.takeIf { it.source == query.source }
}

class LocalEncyclopediaRepository(private val provider: EncyclopediaProvider) : EncyclopediaRepository {
    override suspend fun lookup(cacheKey: String) = provider.lookup(cacheKey)
    override suspend fun lookup(query: EncyclopediaQuery) = provider.lookup(query)
}
