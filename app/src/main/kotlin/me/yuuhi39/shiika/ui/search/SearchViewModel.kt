package me.yuuhi39.shiika.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AuthorSummary
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.CollectionWithCount
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.DynastyWithCount
import me.yuuhi39.shiika.data.FormCategoryCount
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.ReferenceLookupRepository
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.ui.reader.ReferenceLookupUiState
import me.yuuhi39.shiika.ui.reader.executeReferenceLookup
import me.yuuhi39.shiika.ui.reader.lookupRhymesForChar

enum class SearchMode {
    POEMS,
    REFERENCE,
}

enum class LibraryDimension {
    DYNASTY,
    FORM,
    COLLECTION,
    CIPAI,
    AUTHOR,
}

data class BrowseDimensionsUiState(
    val selectedDimension: LibraryDimension = LibraryDimension.DYNASTY,
    val loading: Boolean = true,
    val dynasties: List<DynastyWithCount> = emptyList(),
    val formCategories: List<FormCategoryCount> = emptyList(),
    val collections: List<CollectionWithCount> = emptyList(),
    val cipaiList: List<CipaiWithCount> = emptyList(),
    val authors: List<AuthorSummary> = emptyList(),
    val selectedAuthorDynastyId: String? = null,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val poetryRepository: PoetryRepository,
    private val referenceLookupRepository: ReferenceLookupRepository,
    private val databaseFactory: DatabaseFactory,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _scope = MutableStateFlow(Scope.ALL)
    val scope: StateFlow<Scope> = _scope.asStateFlow()

    private val _mode = MutableStateFlow(SearchMode.POEMS)
    val mode: StateFlow<SearchMode> = _mode.asStateFlow()

    private val _browseState = MutableStateFlow(BrowseDimensionsUiState())
    val browseState: StateFlow<BrowseDimensionsUiState> = _browseState.asStateFlow()

    private val _rhymeOverride = MutableStateFlow<Pair<String, ReferenceLookupUiState>?>(null)

    private var authorFilterJob: Job? = null

    private val baseReferenceState: Flow<ReferenceLookupUiState?> = combine(
        _query.debounce(200).distinctUntilChanged(),
        databaseFactory.libraryGeneration,
    ) { q, gen -> q.trim() to gen }
        .distinctUntilChanged()
        .flatMapLatest { (keyword, _) ->
            if (keyword.isBlank()) {
                flowOf(null)
            } else {
                flow {
                    emit(ReferenceLookupUiState(query = keyword, loading = true))
                    emit(executeReferenceLookup(referenceLookupRepository, keyword))
                }
            }
        }

    val referenceState: StateFlow<ReferenceLookupUiState?> = combine(
        baseReferenceState,
        _rhymeOverride,
    ) { base, override ->
        when {
            base == null -> null
            override != null && override.first == base.query && !base.loading -> override.second
            else -> base
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val results: Flow<PagingData<PoemSummary>> = combine(
        _query.debounce(180).distinctUntilChanged(),
        _scope,
        databaseFactory.libraryGeneration,
    ) { q, s, gen -> Triple(q.trim(), s, gen) }
        .distinctUntilChanged()
        .flatMapLatest { (keyword, scope, _) ->
            if (keyword.isBlank()) {
                flowOf(PagingData.empty())
            } else {
                Pager(
                    config = PagingConfig(pageSize = 20, enablePlaceholders = false),
                    pagingSourceFactory = { poetryRepository.searchSummaries(keyword, scope) },
                ).flow
            }
        }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            databaseFactory.libraryGeneration.collectLatest {
                loadAllDimensions()
            }
        }
    }

    private suspend fun loadAllDimensions() {
        _browseState.update { it.copy(loading = true) }
        val dynasties = poetryRepository.listDynasties()
        val forms = poetryRepository.listFormCategories()
        val collections = poetryRepository.listCollections()
        val cipai = poetryRepository.listCipai()
        val currentDynastyId = _browseState.value.selectedAuthorDynastyId
        val resolvedDynastyId = currentDynastyId?.takeIf { id -> dynasties.any { it.id == id } }
        val authors = poetryRepository.listAuthors(resolvedDynastyId)
        _browseState.update {
            it.copy(
                loading = false,
                dynasties = dynasties,
                formCategories = forms,
                collections = collections,
                cipaiList = cipai,
                authors = authors,
                selectedAuthorDynastyId = resolvedDynastyId,
            )
        }
    }

    fun updateQuery(value: String) {
        _query.value = value
        if (value.isBlank()) {
            _rhymeOverride.value = null
        }
    }

    fun updateScope(scope: Scope) {
        _scope.value = scope
    }

    fun updateMode(mode: SearchMode) {
        _mode.value = mode
    }

    fun selectDimension(dimension: LibraryDimension) {
        _browseState.update { it.copy(selectedDimension = dimension) }
    }

    fun filterAuthorsByDynasty(dynastyId: String?) {
        _browseState.update { it.copy(selectedAuthorDynastyId = dynastyId) }
        authorFilterJob?.cancel()
        authorFilterJob = viewModelScope.launch {
            val authors = poetryRepository.listAuthors(dynastyId)
            _browseState.update { it.copy(authors = authors) }
        }
    }

    fun selectRhymeChar(char: String) {
        val current = referenceState.value ?: return
        if (current.loading || char == current.selectedRhymeChar || char !in current.rhymeChars) return
        val expectedQuery = current.query
        viewModelScope.launch {
            val rhymes = lookupRhymesForChar(char)
            val latest = referenceState.value ?: return@launch
            if (latest.query == expectedQuery) {
                _rhymeOverride.value = expectedQuery to latest.copy(
                    selectedRhymeChar = char,
                    rhymeLookups = rhymes,
                )
            }
        }
    }
}
