package me.yuuhi39.shiika.data

import android.util.JsonReader
import android.util.JsonToken
import android.util.MalformedJsonException
import java.io.EOFException
import java.io.Reader
import java.nio.charset.CharacterCodingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val SCHEMA_VERSION = 3

class UserBackupManager(
    private val databases: DatabaseFactory,
    private val auth: AuthProvider = GuestAuthProvider,
) {
    /** A fixed exportedAt makes repeated exports of the same snapshot byte-identical. */
    suspend fun exportJson(exportedAt: Long = System.currentTimeMillis()): String = withContext(Dispatchers.IO) {
        val owner = auth.userId
        require(exportedAt >= 0 && owner.isNotBlank())
        val rows = databases.user.backup().snapshot(owner)
        JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAt", exportedAt)
            .put("ownerUserId", owner)
            .put("folders", JSONArray(rows.folders.map {
                record(it.id, it.sync).put("name", it.name)
                    .put("targetType", it.targetType.name).put("sortOrder", it.sortOrder)
            }))
            .put("bookmarks", JSONArray(rows.bookmarks.map {
                record(it.id, it.sync).put("folderId", it.folderId)
                    .put("targetType", it.targetType.name).put("targetId", it.targetId)
            }))
            .put("excerpts", JSONArray(rows.excerpts.map {
                record(it.id, it.sync).put("poemId", it.poemId)
                    .put("anchor", it.anchor.json()).put("isTrad", it.isTrad)
            }))
            .put("notes", JSONArray(rows.notes.map {
                record(it.id, it.sync).put("poemId", it.poemId).put("noteType", it.noteType.name)
                    .put("anchor", it.anchor?.json() ?: JSONObject.NULL).put("body", it.body)
            }))
            .put("creations", JSONArray(rows.creations.map {
                record(it.id, it.sync).put("kind", it.kind.name)
                    .put("title", it.title).put("content", it.content)
                    .put("cipaiId", it.cipaiId ?: JSONObject.NULL)
                    .put("rhymeSystem", it.rhymeSystem ?: JSONObject.NULL)
                    .put("linkedPoemId", it.linkedPoemId ?: JSONObject.NULL)
                    .put("tagsJson", it.tagsJson)
            })).toString()
    }

    /** Malformed, unsupported or cross-owner input fails before opening a write transaction. */
    suspend fun importJson(json: String): BackupImportStats = importJson(json.reader())

    internal suspend fun importJson(reader: Reader): BackupImportStats = withContext(Dispatchers.IO) {
        val owner = auth.userId
        val rows = try {
            parseBackup(reader, owner)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid backup fields", e)
        } catch (e: CharacterCodingException) {
            throw IllegalArgumentException("Invalid encoding", e)
        } catch (e: EOFException) {
            throw IllegalArgumentException("Incomplete JSON", e)
        } catch (e: MalformedJsonException) {
            throw IllegalArgumentException("Invalid JSON", e)
        } catch (e: IllegalStateException) {
            throw IllegalArgumentException("Invalid JSON structure", e)
        }
        databases.user.backup().merge(owner, rows)
    }
}

private fun record(id: String, sync: SyncMetadata) = JSONObject()
    .put("id", id).put("ownerUserId", sync.ownerUserId)
    .put("createdAt", sync.createdAt).put("updatedAt", sync.updatedAt)
    .put("deletedAt", sync.deletedAt ?: JSONObject.NULL).put("syncStatus", sync.syncStatus.name)

private fun TextAnchor.json() = JSONObject()
    .put("paragraphIndex", paragraphIndex).put("startOffset", startOffset).put("endOffset", endOffset)
    .put("prefixContext", prefixContext).put("quotedText", quotedText).put("suffixContext", suffixContext)

// Android's JSONObject(String) accepts comments, trailing input and coercions.
// Read strictly, retaining only the value types present in the backup format.
private fun JsonReader.value(depth: Int = 0): Any {
    require(depth <= 4)
    return when (peek()) {
        JsonToken.BEGIN_OBJECT -> JSONObject().also { obj ->
            beginObject()
            while (hasNext()) {
                val key = nextName()
                require(!obj.has(key))
                obj.put(key, value(depth + 1))
            }
            endObject()
        }
        JsonToken.BEGIN_ARRAY -> JSONArray().also { array ->
            beginArray()
            while (hasNext()) array.put(value(depth + 1))
            endArray()
        }
        JsonToken.NUMBER -> nextString().toLong()
        JsonToken.STRING -> nextString()
        JsonToken.BOOLEAN -> nextBoolean()
        JsonToken.NULL -> { nextNull(); JSONObject.NULL }
        else -> throw IllegalArgumentException("Unexpected JSON token")
    }
}

private inline fun <reified T> JSONObject.field(key: String): T =
    requireNotNull(get(key) as? T) { "Invalid $key" }

private fun JSONObject.id(key: String) = field<String>(key).also { require(it.isNotBlank()) }
private fun JSONObject.time(key: String) = field<Long>(key).also { require(it >= 0) }
private fun JSONObject.integer(key: String) = field<Long>(key).also { require(it in Int.MIN_VALUE..Int.MAX_VALUE) }.toInt()

private fun JSONObject.anchor(): TextAnchor = TextAnchor(
    integer("paragraphIndex"), integer("startOffset"), integer("endOffset"),
    field("prefixContext"), field("quotedText"), field("suffixContext"),
).also {
    require(it.paragraphIndex >= 0 && it.startOffset >= 0 && it.endOffset > it.startOffset)
    require(it.endOffset - it.startOffset == it.quotedText.length)
}

private fun parseBackup(reader: Reader, owner: String): BackupRows {
    val root = JsonReader(reader).use {
        val value = it.value()
        require(value is JSONObject && it.peek() == JsonToken.END_DOCUMENT)
        value
    }
    val version = root.integer("schemaVersion")
    require(version in 2..SCHEMA_VERSION && root.id("ownerUserId") == owner)
    root.time("exportedAt")

    fun <T> rows(key: String, decode: JSONObject.(String, SyncMetadata) -> T): List<T> {
        val array = root.getJSONArray(key)
        val ids = mutableSetOf<String>()
        return List(array.length()) { index ->
            val row = array.getJSONObject(index)
            val id = row.id("id")
            require(ids.add(id) && row.id("ownerUserId") == owner)
            val sync = SyncMetadata(
                owner, row.time("createdAt"), row.time("updatedAt"),
                if (row.get("deletedAt") === JSONObject.NULL) null else row.time("deletedAt"),
                SyncStatus.valueOf(row.field("syncStatus")),
            )
            row.decode(id, sync)
        }
    }

    val folders = rows("folders") { id, sync ->
        val type = FolderType.valueOf(field("targetType"))
        defaultFolderType(id)?.let { require(type == it) }
        Folder(id, sync, field("name"), type, integer("sortOrder"))
    }
    val parents = folders.associateBy { it.id }
    val bookmarks = rows("bookmarks") { id, sync ->
        val parent = requireNotNull(parents[id("folderId")])
        val type = BookmarkType.valueOf(field("targetType"))
        require(parent.targetType == FolderType.MIXED || parent.targetType.name == type.name)
        Bookmark(id, sync, parent.id, type, id("targetId"))
    }
    val excerpts = rows("excerpts") { id, sync ->
        Excerpt(id, sync, id("poemId"), getJSONObject("anchor").anchor(), field("isTrad"))
    }
    val notes = rows("notes") { id, sync ->
        val type = NoteType.valueOf(field("noteType"))
        val anchor = if (get("anchor") === JSONObject.NULL) null else getJSONObject("anchor").anchor()
        require((type == NoteType.ANNOTATION) == (anchor != null))
        Note(id, sync, id("poemId"), type, anchor, field("body"))
    }
    fun JSONObject.optional(key: String): String? =
        if (get(key) === JSONObject.NULL) null else field<String>(key)

    val creations = if (version == 2) emptyList() else rows("creations") { id, sync ->
        Creation(id, sync, CreationKind.valueOf(field("kind")), field("title"), field("content"),
            optional("cipaiId"), optional("rhymeSystem"), optional("linkedPoemId"), field("tagsJson"))
    }
    return BackupRows(folders, bookmarks, excerpts, notes, creations)
}
