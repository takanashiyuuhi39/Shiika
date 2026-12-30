package me.yuuhi39.shiika.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AuthorSummary
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.CollectionWithCount
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.DynastyWithCount
import me.yuuhi39.shiika.data.FeaturedLineDetail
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
    val featuredLine: FeaturedLineDetail? = null,
    val featuredLineCount: Int = 0,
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
    private val databaseFactory: DatabaseFactory,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private var authorFilterJob: Job? = null
    private var featuredJob: Job? = null
    private val baseDaySeed: Long = LocalDate.now().toEpochDay()
    private var featuredOffset: Long = 0L

    init {
        viewModelScope.launch {
            databaseFactory.libraryGeneration.collectLatest {
                loadAll()
            }
        }
    }

    private suspend fun loadAll() {
        _uiState.update { it.copy(loading = true) }
        val featuredCount = poetryRepository.featuredLineCount()
        val featured = poetryRepository.featuredLine(baseDaySeed + featuredOffset)
        val dynasties = poetryRepository.listDynasties()
        val forms = poetryRepository.listFormCategories()
        val cipai = poetryRepository.listCipai()
        val collections = poetryRepository.listCollections()
        val currentDynastyId = _uiState.value.selectedAuthorDynastyId
        val resolvedDynastyId = currentDynastyId?.takeIf { id -> dynasties.any { it.id == id } }
        val authors = poetryRepository.listAuthors(resolvedDynastyId)
        _uiState.update {
            it.copy(
                loading = false,
                featuredLine = featured,
                featuredLineCount = featuredCount,
                dynasties = dynasties,
                formCategories = forms,
                cipaiList = cipai,
                collections = collections,
                authors = authors,
                selectedAuthorDynastyId = resolvedDynastyId,
            )
        }
    }

    fun nextFeaturedLine() {
        featuredOffset += 1L
        val seed = baseDaySeed + featuredOffset
        featuredJob?.cancel()
        featuredJob = viewModelScope.launch {
            val next = poetryRepository.featuredLine(seed)
            if (next != null) {
                _uiState.update { it.copy(featuredLine = next) }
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
