package me.yuuhi39.shiika.data

import android.content.Context
import android.system.Os
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.UUID
import java.util.WeakHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

// Static packs are immutable. Check SQLite's big-endian user_version before
// opening Room, which cannot run an in-place migration on a read-only handle.
internal fun File.hasCurrentPoetryVersion(): Boolean = try {
    RandomAccessFile(this, "r").use {
        it.seek(60)
        it.readInt() == POETRY_VERSION
    }
} catch (_: IOException) {
    false
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS creations (
                id TEXT NOT NULL PRIMARY KEY,
                owner_user_id TEXT NOT NULL DEFAULT 'local_guest',
                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER,
                sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                kind TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL,
                cipai_id TEXT, rhyme_system TEXT, linked_poem_id TEXT, tags_json TEXT NOT NULL
            )
        """)
        db.execSQL("""
            CREATE INDEX IF NOT EXISTS index_creations_owner_user_id_deleted_at_updated_at
            ON creations(owner_user_id, deleted_at, updated_at)
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS index_creations_linked_poem_id ON creations(linked_poem_id)")
    }
}

class DatabaseFactory(context: Context) : AutoCloseable {
    internal val app: Context = context.applicationContext
    internal val packs by lazy { PackStorage(this) }
    private val core = File(app.noBackupFilesDir, "poetry_core.db")
    private val full = File(app.filesDir, "poetry_full.db")
    private val generation = MutableStateFlow(0L)
    val libraryGeneration = generation.asStateFlow()

    private class Library(val db: PoetryCoreDatabase, val file: File) {
        var deleteOnClose = false
        var readers = 0
        var retired = false
        val pages = WeakHashMap<PagingSource<*, *>, Unit>()

        fun close() {
            db.close()
            if (deleteOnClose) deleteVersion(file)
        }
    }

    private val versions = File(app.noBackupFilesDir, "poetry-readers")
    private var active: Library? = null
    private var inode = fullInode()
    private var selected = selectedFile()
    private var closed = false

    init {
        synchronized(readerDirectories) {
            if (readerDirectories.add(versions)) {
                // Clean abandoned generations on the first open after process death.
                val installed = full.canonicalFile
                versions.listFiles()?.filter { it != installed }?.forEach { it.delete() }
            }
        }
    }

    private fun fullInode() = if (full.isFile) Os.stat(full.path).st_ino else null
    private fun selectedFile() = if (inode != null && full.hasCurrentPoetryVersion()) full.canonicalFile else core

    private fun current(): Library {
        active?.let { return it }
        val database = Room.databaseBuilder(app, PoetryCoreDatabase::class.java, selected.path)
            .setDriver(ReadOnlyDriver(app, copyAsset = selected == core))
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        return Library(database, selected).also { active = it }
    }

    // Detach under the same lock as acquisition. Invoke Paging callbacks outside
    // the lock: a callback can immediately request a replacement source.
    private fun retireLocked(): () -> Unit {
        val old = active ?: return {}
        active = null
        old.retired = true
        val pages = old.pages.keys.toList()
        val closeNow = old.readers == 0
        return {
            try {
                pages.forEach { it.invalidate() }
            } finally {
                if (closeNow) old.close()
            }
        }
    }

    private fun <T> access(change: () -> Unit = {}, block: () -> T): T {
        var retire: (() -> Unit)? = null
        try {
            return synchronized(this) {
                check(!closed)
                change()
                val current = fullInode()
                if (current != inode) {
                    if (selected.parentFile == versions) {
                        val library = active
                        if (library == null) deleteVersion(selected) else library.deleteOnClose = true
                    }
                    inode = current
                    selected = selectedFile()
                    retire = retireLocked()
                    generation.value++
                }
                block()
            }
        } finally {
            retire?.invoke()
        }
    }

    // Resolve the symlink once per generation, before Room lazily opens its first
    // connection. The public path always names a complete SQLite file.
    internal fun publishPoetry(temp: File?) = access(change = {
        if (temp == null) {
            Files.deleteIfExists(full.toPath())
        } else {
            versions.mkdirs()
            val version = File(versions, "${UUID.randomUUID()}.db")
            val link = File(full.parentFile, "${version.name}.link")
            Files.move(temp.toPath(), version.toPath(), ATOMIC_MOVE)
            try {
                Files.createSymbolicLink(link.toPath(), version.toPath())
                Files.move(link.toPath(), full.toPath(), ATOMIC_MOVE)
            } catch (e: Exception) {
                link.delete()
                version.delete()
                throw e
            }
        }
    }) { Unit }

    // Internal inspection only. Repository operations must hold a lease.
    internal fun poetry() = access { current().db }

    private fun release(library: Library) {
        val close = synchronized(this) {
            library.readers--
            library.retired && library.readers == 0
        }
        if (close) library.close()
    }

    internal suspend fun <T> read(block: suspend PoemDao.() -> T): T {
        val library = access { current().also { it.readers++ } }
        return try {
            library.db.poems().block()
        } finally {
            release(library)
        }
    }

    internal fun <T : Any> paging(create: PoemDao.() -> PagingSource<Int, T>): PagingSource<Int, T> =
        access {
            val library = current()
            val delegate = library.db.poems().create()
            val source = object : PagingSource<Int, T>() {
                override val jumpingSupported get() = delegate.jumpingSupported
                override val keyReuseSupported get() = delegate.keyReuseSupported
                override fun getRefreshKey(state: PagingState<Int, T>) = delegate.getRefreshKey(state)

                override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
                    synchronized(this@DatabaseFactory) {
                        if (invalid || library.retired) return LoadResult.Invalid()
                        library.readers++
                    }
                    return try {
                        val result = delegate.load(params)
                        if (invalid) LoadResult.Invalid() else result
                    } finally {
                        release(library)
                    }
                }
            }
            delegate.registerInvalidatedCallback(source::invalidate)
            source.registerInvalidatedCallback(delegate::invalidate)
            library.pages[source] = Unit
            source
        }

    internal fun openUserDatabase(name: String): UserDataDatabase =
        Room.databaseBuilder(app, UserDataDatabase::class.java, name)
            .addMigrations(MIGRATION_2_3)
            .build()

    private val userDatabase = lazy { openUserDatabase("user_data.db") }
    internal val user by userDatabase

    override fun close() {
        val retire = synchronized(this) {
            closed = true
            retireLocked()
        }
        retire()
        if (userDatabase.isInitialized()) user.close()
    }

    private companion object {
        val readerDirectories = mutableSetOf<File>()

        fun deleteVersion(file: File) {
            file.delete()
            File("${file.path}.lck").delete()
        }
    }

    // Room 2.7's createFromAsset cannot be combined with setDriver. Copy under Room's
    // open lock, then open every connection read-only using the bundled FTS5 build.
    private class ReadOnlyDriver(private val app: Context, private val copyAsset: Boolean) : SQLiteDriver {
        private val sqlite = BundledSQLiteDriver()

        override fun open(fileName: String): SQLiteConnection {
            val file = File(fileName)
            if (copyAsset && (!file.hasCurrentPoetryVersion() ||
                    file.lastModified() < File(app.applicationInfo.sourceDir).lastModified())) {
                val tmp = File.createTempFile("poetry", ".tmp", file.parentFile)
                try {
                    app.assets.open("databases/${file.name}").use { src ->
                        tmp.outputStream().use { src.copyTo(it) }
                    }
                    Files.move(tmp.toPath(), file.toPath(), ATOMIC_MOVE)
                } finally {
                    tmp.delete()
                }
            }
            return sqlite.open(fileName, SQLITE_OPEN_READONLY)
        }
    }
}
