package me.yuuhi39.shiika.ui.creation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.Creation
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.Excerpt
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

data class CreationListItem(
    val creation: Creation,
    val linkedPoem: PoemSummary?,
    val cipai: CipaiWithCount?,
)

@HiltViewModel
class CreationHubViewModel @Inject constructor(
    private val libraryRepository: UserLibraryRepository,
    private val poetryRepository: PoetryRepository,
    databaseFactory: DatabaseFactory,
) : ViewModel() {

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creations: StateFlow<List<CreationListItem>> = combine(
        libraryRepository.observeCreations(null),
        databaseFactory.libraryGeneration,
    ) { list, _ ->
        if (list.isEmpty()) {
            emptyList()
        } else {
            val poemIds = list.mapNotNull { it.linkedPoemId }.distinct()
            val summaryMap = if (poemIds.isEmpty()) {
                emptyMap()
            } else {
                poetryRepository.summariesByIds(poemIds).associateBy { it.id }
            }
            val needsCipai = list.any { !it.cipaiId.isNullOrBlank() }
            val cipaiMap = if (needsCipai) {
                poetryRepository.listCipai().associateBy { it.id }
            } else {
                emptyMap()
            }
            list.map { item ->
                CreationListItem(
                    creation = item,
                    linkedPoem = item.linkedPoemId?.let { summaryMap[it] },
                    cipai = item.cipaiId?.let { cipaiMap[it] },
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteExcerpt(id: String) {
        viewModelScope.launch { libraryRepository.deleteExcerpt(id) }
    }

    fun updateNoteBody(id: String, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { libraryRepository.updateNoteBody(id, trimmed) }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { libraryRepository.deleteNote(id) }
    }

    fun deleteCreation(id: String) {
        viewModelScope.launch { libraryRepository.deleteCreation(id) }
    }
}
