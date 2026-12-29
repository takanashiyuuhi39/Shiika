package me.yuuhi39.shiika.data

import androidx.paging.PagingSource

interface AuthProvider {
    val userId: String
}

object GuestAuthProvider : AuthProvider {
    override val userId = LOCAL_GUEST
}

interface PoetryRepository {
    fun search(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, Poem>
    suspend fun poem(id: String): Poem?

    fun searchSummaries(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, PoemSummary>
    fun browsePoems(filter: PoemFilter): PagingSource<Int, PoemSummary>
    suspend fun listDynasties(): List<DynastyWithCount>
    suspend fun listFormCategories(): List<FormCategoryCount>
    suspend fun listCollections(): List<CollectionWithCount>
    suspend fun listCipai(): List<CipaiWithCount>
    suspend fun listAuthors(dynastyId: String? = null): List<AuthorSummary>

    suspend fun poemDetail(id: String): PoemDetail?
    suspend fun authorDetail(id: String): AuthorDetail?
    suspend fun cipaiDetail(id: String): CipaiDetail?
}

class LocalPoetryRepository(private val databases: DatabaseFactory) : PoetryRepository {
    // Resolve once per operation. A prior DAO may belong to the now-inactive database.
    private val dao get() = databases.poetry().poems()

    override fun search(keyword: String, scope: Scope) = dao.search(keyword, scope)
    override suspend fun poem(id: String) = dao.find(id)
    override fun searchSummaries(keyword: String, scope: Scope) = dao.searchSummaries(keyword, scope)
    override fun browsePoems(filter: PoemFilter) = dao.browse(
        filter.dynastyId, filter.formCategory, filter.subgenre,
        filter.cipaiId, filter.collectionId, filter.authorId,
    )

    override suspend fun listDynasties() = dao.listDynasties()
    override suspend fun listFormCategories() = dao.listFormCategories()
    override suspend fun listCollections() = dao.listCollections()
    override suspend fun listCipai() = dao.listCipai()
    override suspend fun listAuthors(dynastyId: String?) = dao.listAuthors(dynastyId)

    override suspend fun poemDetail(id: String) = dao.poemDetail(id)
    override suspend fun authorDetail(id: String) = dao.authorDetail(id)
    override suspend fun cipaiDetail(id: String) = dao.cipaiDetail(id)
}

interface UserLibraryRepository {
    suspend fun add(item: Folder)
    suspend fun folder(id: String): Folder?
    suspend fun deleteFolder(id: String): Boolean

    suspend fun add(item: Bookmark)
    suspend fun bookmark(id: String): Bookmark?
    suspend fun deleteBookmark(id: String): Boolean

    suspend fun add(item: Excerpt)
    suspend fun excerpt(id: String): Excerpt?
    suspend fun deleteExcerpt(id: String): Boolean

    suspend fun add(item: Note)
    suspend fun note(id: String): Note?
    suspend fun deleteNote(id: String): Boolean
}

class LocalUserLibraryRepository(
    private val databases: DatabaseFactory,
    private val auth: AuthProvider,
) : UserLibraryRepository {
    private val dao get() = databases.user.library()

    override suspend fun add(item: Folder) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun folder(id: String) = dao.folder(id, auth.userId)
    override suspend fun deleteFolder(id: String) =
        dao.deleteFolder(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Bookmark) {
        require(item.sync.ownerUserId == auth.userId)
        require(folder(item.folderId) != null)
        dao.insert(item)
    }

    override suspend fun bookmark(id: String) = dao.bookmark(id, auth.userId)
    override suspend fun deleteBookmark(id: String) =
        dao.deleteBookmark(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Excerpt) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun excerpt(id: String) = dao.excerpt(id, auth.userId)
    override suspend fun deleteExcerpt(id: String) =
        dao.deleteExcerpt(id, auth.userId, System.currentTimeMillis()) == 1

    override suspend fun add(item: Note) {
        require(item.sync.ownerUserId == auth.userId)
        dao.insert(item)
    }

    override suspend fun note(id: String) = dao.note(id, auth.userId)
    override suspend fun deleteNote(id: String) =
        dao.deleteNote(id, auth.userId, System.currentTimeMillis()) == 1
}

interface EncyclopediaProvider {
    suspend fun lookup(cacheKey: String): WikiCache?
}

class CacheOnlyProvider(private val databases: DatabaseFactory) : EncyclopediaProvider {
    override suspend fun lookup(cacheKey: String) = databases.user.library().cached(cacheKey)
}

interface EncyclopediaRepository {
    suspend fun lookup(cacheKey: String): WikiCache?
}

class LocalEncyclopediaRepository(private val provider: EncyclopediaProvider) : EncyclopediaRepository {
    override suspend fun lookup(cacheKey: String) = provider.lookup(cacheKey)
}
