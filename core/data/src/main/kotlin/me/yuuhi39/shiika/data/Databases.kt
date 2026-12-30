package me.yuuhi39.shiika.data

import androidx.room.Database
import androidx.room.RoomDatabase

internal const val POETRY_VERSION = 3

// FTS5 and its shadow tables belong to the ETL, outside Room's managed entities.
@Database(
    entities = [
        Poem::class, Author::class, CipaiInfo::class, PoetryCollection::class,
        PoemCollection::class, PoemVariant::class, FeaturedLine::class,
        Dynasty::class, AuthorAlias::class, CipaiAlias::class, CipaiPattern::class,
        EntityRedirect::class, PoemCommentary::class,
    ],
    version = POETRY_VERSION,
)
abstract class PoetryCoreDatabase : RoomDatabase() {
    internal abstract fun poems(): PoemDao
}

@Database(
    entities = [Folder::class, Bookmark::class, Excerpt::class, Note::class, WikiCache::class, Creation::class],
    version = 3,
)
abstract class UserDataDatabase : RoomDatabase() {
    internal abstract fun library(): LibraryDao
    internal abstract fun backup(): BackupDao
}
