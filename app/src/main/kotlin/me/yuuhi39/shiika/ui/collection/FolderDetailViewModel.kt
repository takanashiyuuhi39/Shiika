package me.yuuhi39.shiika.ui.collection

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AuthorSummary
import me.yuuhi39.shiika.data.Bookmark
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.UserLibraryRepository

sealed interface FolderBookmarkEntry {
    val bookmark: Bookmark

    data class PoemItem(
        override val bookmark: Bookmark,
        val summary: PoemSummary?,
    ) : FolderBookmarkEntry

    data class AuthorItem(
        override val bookmark: Bookmark,
        val summary: AuthorSummary?,
    ) : FolderBookmarkEntry
}

@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: UserLibraryRepository,
    private val poetryRepository: PoetryRepository,
) : ViewModel() {
    val folderId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("folderId")))

    private val _folder = MutableStateFlow<Folder?>(null)
    val folder: StateFlow<Folder?> = _folder.asStateFlow()

    val entries: StateFlow<List<FolderBookmarkEntry>> =
        libraryRepository.observeBookmarksInFolder(folderId)
            .map { bookmarks ->
                if (bookmarks.isEmpty()) {
                    emptyList()
                } else {
                    val poemIds = bookmarks.filter { it.targetType == BookmarkType.POEM }
                        .map { it.targetId }.distinct()
                    val poemMap = if (poemIds.isEmpty()) emptyMap()
                    else poetryRepository.summariesByIds(poemIds).associateBy { it.id }

                    val authorIds = bookmarks.filter { it.targetType == BookmarkType.AUTHOR }
                        .map { it.targetId }.distinct()
                    val authorMap = if (authorIds.isEmpty()) emptyMap() else {
                        val all = poetryRepository.listAuthors().associateBy { it.id }.toMutableMap()
                        authorIds.forEach { id ->
                            if (id !in all) {
                                poetryRepository.authorDetail(id)?.let { d ->
                                    all[id] = AuthorSummary(
                                        id = d.author.id,
                                        nameSimp = d.author.nameSimp,
                                        nameTrad = d.author.nameTrad,
                                        primaryDynastyId = d.primaryDynasty.id,
                                        primaryDynastyNameSimp = d.primaryDynasty.nameSimp,
                                        primaryDynastyNameTrad = d.primaryDynasty.nameTrad,
                                        dynastySpan = d.author.dynastySpan,
                                        poemCount = d.poemCount,
                                    )
                                }
                            }
                        }
                        all
                    }

                    bookmarks.map { b ->
                        when (b.targetType) {
                            BookmarkType.POEM -> FolderBookmarkEntry.PoemItem(b, poemMap[b.targetId])
                            BookmarkType.AUTHOR -> FolderBookmarkEntry.AuthorItem(b, authorMap[b.targetId])
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            _folder.value = libraryRepository.folder(folderId)
        }
    }

    fun removeBookmark(bookmarkId: String) {
        viewModelScope.launch {
            libraryRepository.deleteBookmark(bookmarkId)
        }
    }
}
