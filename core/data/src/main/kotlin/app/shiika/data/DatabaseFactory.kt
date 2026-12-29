package app.shiika.data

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

object DatabaseFactory {
    private const val CORE = "poetry_core.db"

    fun poetry(context: Context): PoetryCoreDatabase {
        val app = context.applicationContext
        val file = File(app.noBackupFilesDir, CORE)
        return Room.databaseBuilder(app, PoetryCoreDatabase::class.java, file.absolutePath)
            .setDriver(AssetDriver(app))
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
    }

    fun user(context: Context): UserDataDatabase =
        Room.databaseBuilder(context, UserDataDatabase::class.java, "user_data.db").build()

    // Room 2.7's createFromAsset cannot be combined with setDriver. Copy under Room's
    // open lock, then open every connection read-only using the bundled FTS5 build.
    private class AssetDriver(private val app: Context) : SQLiteDriver {
        private val sqlite = BundledSQLiteDriver()

        override fun open(fileName: String): SQLiteConnection {
            val file = File(fileName)
            if (!file.exists() || file.lastModified() < File(app.applicationInfo.sourceDir).lastModified()) {
                val tmp = File.createTempFile("poetry", ".tmp", file.parentFile)
                try {
                    app.assets.open("databases/$CORE").use { src ->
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
