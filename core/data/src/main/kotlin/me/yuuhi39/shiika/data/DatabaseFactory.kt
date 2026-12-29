package me.yuuhi39.shiika.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE

class DatabaseFactory(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val core = File(app.noBackupFilesDir, "poetry_core.db")
    private val full = File(app.filesDir, "poetry_full.db")
    private var active: Pair<File, PoetryCoreDatabase>? = null

    // Only publish completed full packages at the final path. Re-evaluate on repository access.
    @Synchronized
    internal fun poetry(): PoetryCoreDatabase {
        val file = if (full.isFile) full else core
        active?.let { (previous, db) ->
            if (previous == file) return db
            db.close()
            active = null
        }
        val database = Room.databaseBuilder(app, PoetryCoreDatabase::class.java, file.absolutePath)
            .setDriver(ReadOnlyDriver(app, copyAsset = file == core))
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        active = file to database
        return database
    }

    private val userDatabase = lazy {
        Room.databaseBuilder(app, UserDataDatabase::class.java, "user_data.db").build()
    }
    internal val user by userDatabase

    @Synchronized
    override fun close() {
        active?.second?.close()
        active = null
        if (userDatabase.isInitialized()) user.close()
    }

    // Room 2.7's createFromAsset cannot be combined with setDriver. Copy under Room's
    // open lock, then open every connection read-only using the bundled FTS5 build.
    private class ReadOnlyDriver(private val app: Context, private val copyAsset: Boolean) : SQLiteDriver {
        private val sqlite = BundledSQLiteDriver()

        override fun open(fileName: String): SQLiteConnection {
            val file = File(fileName)
            if (copyAsset && (!file.exists() || file.lastModified() < File(app.applicationInfo.sourceDir).lastModified())) {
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
