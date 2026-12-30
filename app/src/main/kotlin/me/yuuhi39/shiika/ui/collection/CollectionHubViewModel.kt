package me.yuuhi39.shiika.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.UserLibraryRepository

data class ExcerptItem(
    val excerpt: Excerpt,
    val poemSummary: PoemSummary?,
)

data class NoteItem(
    val note: Note,
    val poemSummary: PoemSummary?,
)

@HiltViewModel
class CollectionHubViewModel @Inject constructor(
    private val libraryRepository: UserLibraryRepository,
    private val poetryRepository: PoetryRepository,
    databaseFactory: DatabaseFactory,
) : ViewModel() {

    val folders: StateFlow<List<FolderWithCount>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val excerpts: StateFlow<List<ExcerptItem>> = combine(
        libraryRepository.observeAllExcerpts(),
        databaseFactory.libraryGeneration,
    ) { list, _ ->
        if (list.isEmpty()) {
            emptyList()
        } else {
            val ids = list.map { it.poemId }.distinct()
            val summaryMap = poetryRepository.summariesByIds(ids).associateBy { it.id }
            list.map { ex -> ExcerptItem(ex, summaryMap[ex.poemId]) }
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteItem>> = combine(
        libraryRepository.observeAllNotes(),
        databaseFactory.libraryGeneration,
    ) { list, _ ->
        if (list.isEmpty()) {
            emptyList()
        } else {
            val ids = list.map { it.poemId }.distinct()
            val summaryMap = poetryRepository.summariesByIds(ids).associateBy { it.id }
            list.map { n -> NoteItem(n, summaryMap[n.poemId]) }
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createFolder(name: String, targetType: FolderType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.add(Folder(name = trimmed, targetType = targetType))
        }
    }

    fun renameFolder(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.renameFolder(id, trimmed)
        }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteFolder(id)
        }
    }

    fun deleteExcerpt(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteExcerpt(id)
        }
    }

    fun updateNoteBody(id: String, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.updateNoteBody(id, trimmed)
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteNote(id)
        }
    }
}
