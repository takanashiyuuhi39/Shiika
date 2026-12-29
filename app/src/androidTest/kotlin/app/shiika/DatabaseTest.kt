package app.shiika

import androidx.paging.PagingSource
import androidx.room.RoomDatabase
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import app.shiika.data.DatabaseFactory
import app.shiika.data.Folder
import app.shiika.data.FolderType
import app.shiika.data.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private inline fun <D : RoomDatabase, R> D.use(block: (D) -> R): R =
        try {
            block(this)
        } finally {
            close()
        }

    @Test
    fun packagedAssetSupportsScopeAndPaging() = runBlocking {
        DatabaseFactory.poetry(context).use { db ->
            suspend fun titles(text: String, scope: Scope): List<String> {
                val page = db.poems().search(text, scope).load(
                    PagingSource.LoadParams.Refresh(null, 10, false),
                )
                if (page is PagingSource.LoadResult.Error) throw page.throwable
                return (page as PagingSource.LoadResult.Page).data.map { it.titleSimp }
            }
            assertEquals(listOf("秋夕"), titles("天阶", Scope.ALL))
            assertEquals(listOf("登鹳雀楼"), titles("鸛雀", Scope.TITLE_ONLY))
            assertEquals(listOf("秋夕"), titles("臥看", Scope.CONTENT_ONLY))
            assertEquals(listOf("水调歌头·明月几时有"), titles("東坡樂府", Scope.COLLECTION))
            assertEquals(2, titles("全宋词", Scope.COLLECTION).size)
            assertTrue(titles("天阶", Scope.TITLE_ONLY).isEmpty())
            assertTrue(titles("秋夕", Scope.CONTENT_ONLY).isEmpty())
            assertTrue(titles("天阶", Scope.COLLECTION).isEmpty())
            assertTrue(titles("\" OR *", Scope.ALL).isEmpty())
            assertTrue(titles(" ", Scope.ALL).isEmpty())
        }
    }

    @Test
    fun coreRejectsWritesEvenOnWriterConnection() = runBlocking {
        DatabaseFactory.poetry(context).use { db ->
            db.useWriterConnection { connection ->
                val failure = runCatching {
                    connection.execSQL("UPDATE poems SET title_simp = title_simp WHERE id = 301")
                }.exceptionOrNull()
                assertTrue(failure.toString(), failure?.message?.contains("readonly", ignoreCase = true) == true)
            }
        }
    }

    @Test
    fun userDataPersistsAcrossReopen() = runBlocking {
        val folder = Folder(name = "诗选", targetType = FolderType.POEM, createdAt = 1L)
        val id = DatabaseFactory.user(context).use { it.folders().insert(folder) }
        DatabaseFactory.user(context).use { db ->
            assertEquals(folder.copy(id = id), db.folders().find(id))
        }
    }
}
