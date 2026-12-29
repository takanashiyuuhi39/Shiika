package me.yuuhi39.shiika.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AuthorSummary
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.CollectionWithCount
import me.yuuhi39.shiika.data.DynastyWithCount
import me.yuuhi39.shiika.data.FormCategoryCount
import me.yuuhi39.shiika.data.PoetryRepository

enum class LibraryDimension {
    DYNASTY,
    FORM,
    CIPAI,
    COLLECTION,
    AUTHOR,
}

data class LibraryUiState(
    val selectedDimension: LibraryDimension = LibraryDimension.DYNASTY,
    val loading: Boolean = true,
    val dynasties: List<DynastyWithCount> = emptyList(),
    val formCategories: List<FormCategoryCount> = emptyList(),
    val cipaiList: List<CipaiWithCount> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val authors: List<AuthorSummary> = emptyList(),
    val selectedAuthorDynastyId: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val poetryRepository: PoetryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private var authorFilterJob: Job? = null

    init {
        loadAll()
    }

    private fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val dynasties = poetryRepository.listDynasties()
            val forms = poetryRepository.listFormCategories()
            val cipai = poetryRepository.listCipai()
            val collections = poetryRepository.listCollections()
            val authors = poetryRepository.listAuthors(null)
            _uiState.update {
                it.copy(
                    loading = false,
                    dynasties = dynasties,
                    formCategories = forms,
                    cipaiList = cipai,
                    collections = collections,
                    authors = authors,
                )
            }
        }
    }

    fun selectDimension(dimension: LibraryDimension) {
        _uiState.update { it.copy(selectedDimension = dimension) }
    }

    fun filterAuthorsByDynasty(dynastyId: String?) {
        _uiState.update { it.copy(selectedAuthorDynastyId = dynastyId) }
        authorFilterJob?.cancel()
        authorFilterJob = viewModelScope.launch {
            val authors = poetryRepository.listAuthors(dynastyId)
            _uiState.update { it.copy(authors = authors) }
        }
    }
}
