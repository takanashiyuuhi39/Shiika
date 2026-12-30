package me.yuuhi39.shiika.ui.creation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.data.CipaiPattern
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.Creation
import me.yuuhi39.shiika.data.CreationKind
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.data.UserLibraryRepository
import me.yuuhi39.shiika.prosody.CipaiPatternParser
import me.yuuhi39.shiika.prosody.PoemProsodyAnalysis
import me.yuuhi39.shiika.prosody.ProsodyEngine
import me.yuuhi39.shiika.prosody.RhymeSystem

data class CreationEditorUiState(
    val loading: Boolean = true,
    val isExisting: Boolean = false,
    val kind: CreationKind = CreationKind.POEM,
    val title: String = "",
    val content: String = "",
    val cipaiId: String? = null,
    val rhymeSystem: RhymeSystem = RhymeSystem.PINGSHUI,
    val linkedPoemId: String? = null,
    val linkedPoemSummary: PoemSummary? = null,
    val prosodyAssistEnabled: Boolean = false,
    val prosodyAnalysis: PoemProsodyAnalysis? = null,
    val allCipai: List<CipaiWithCount> = emptyList(),
    val cipaiPatterns: List<CipaiPattern> = emptyList(),
    val poemSearchQuery: String = "",
    val poemSearchResults: List<PoemSummary> = emptyList(),
    val saving: Boolean = false,
)

@HiltViewModel
class CreationEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: UserLibraryRepository,
    private val poetryRepository: PoetryRepository,
) : ViewModel() {
    private val rawId: String = Uri.decode(savedStateHandle.get<String>("creationId").orEmpty())
    private val initialKind: CreationKind = Uri.decode(savedStateHandle.get<String>("kind").orEmpty())
        .let { runCatching { CreationKind.valueOf(it) }.getOrNull() }
        ?: CreationKind.POEM

    private var existingCreation: Creation? = null
    private var prosodyJob: Job? = null
    private var searchJob: Job? = null

    private val _uiState = MutableStateFlow(CreationEditorUiState(kind = initialKind))
    val uiState: StateFlow<CreationEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val allCipai = poetryRepository.listCipai()
            val loaded = rawId.takeIf { it.isNotBlank() }?.let { libraryRepository.creation(it) }
            existingCreation = loaded
            val linkedSummary = loaded?.linkedPoemId?.let { id ->
                poetryRepository.summariesByIds(listOf(id)).firstOrNull()
            }
            val patterns = loaded?.cipaiId?.let { id ->
                poetryRepository.cipaiDetail(id)?.patterns.orEmpty()
            }.orEmpty()
            val rhyme = loaded?.rhymeSystem
                ?.let { runCatching { RhymeSystem.valueOf(it) }.getOrNull() }
                ?: RhymeSystem.PINGSHUI
            _uiState.value = CreationEditorUiState(
                loading = false,
                isExisting = loaded != null,
                kind = loaded?.kind ?: initialKind,
                title = loaded?.title.orEmpty(),
                content = loaded?.content.orEmpty(),
                cipaiId = loaded?.cipaiId,
                rhymeSystem = rhyme,
                linkedPoemId = loaded?.linkedPoemId,
                linkedPoemSummary = linkedSummary,
                allCipai = allCipai,
                cipaiPatterns = patterns,
            )
        }
    }

    fun updateTitle(value: String) {
        _uiState.update { it.copy(title = value) }
    }

    fun updateContent(value: String) {
        _uiState.update { it.copy(content = value) }
        recomputeProsodyIfNeeded()
    }

    fun selectCipai(cipaiId: String?) {
        _uiState.update { it.copy(cipaiId = cipaiId, cipaiPatterns = emptyList()) }
        viewModelScope.launch {
            val patterns = cipaiId?.let { id ->
                poetryRepository.cipaiDetail(id)?.patterns.orEmpty()
            }.orEmpty()
            if (_uiState.value.cipaiId == cipaiId) {
                _uiState.update { state ->
                    state.copy(
                        cipaiPatterns = patterns,
                        rhymeSystem = if (cipaiId != null) RhymeSystem.CILIN else state.rhymeSystem,
                    )
                }
                recomputeProsodyIfNeeded()
            }
        }
    }

    fun selectRhymeSystem(system: RhymeSystem) {
        _uiState.update { it.copy(rhymeSystem = system) }
        recomputeProsodyIfNeeded()
    }

    fun setProsodyAssistEnabled(enabled: Boolean) {
        _uiState.update { it.copy(prosodyAssistEnabled = enabled) }
        if (enabled) {
            recomputeProsodyIfNeeded()
        } else {
            prosodyJob?.cancel()
            _uiState.update { it.copy(prosodyAnalysis = null) }
        }
    }

    private fun recomputeProsodyIfNeeded() {
        val snapshot = _uiState.value
        if (snapshot.kind != CreationKind.POEM || !snapshot.prosodyAssistEnabled) return
        prosodyJob?.cancel()
        if (snapshot.content.isBlank()) {
            _uiState.update { it.copy(prosodyAnalysis = null) }
            return
        }
        prosodyJob = viewModelScope.launch {
            delay(180)
            val analysis = withContext(Dispatchers.Default) {
                val hanCount = snapshot.content.codePoints().filter {
                    Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN
                }.count().toInt()
                val matchedPattern = snapshot.cipaiPatterns
                    .asSequence()
                    .map { CipaiPatternParser.parse(it.patternText) }
                    .filter { it.stanzas.isNotEmpty() }
                    .firstOrNull { it.charCount == hanCount }
                    ?: snapshot.cipaiPatterns
                        .asSequence()
                        .map { CipaiPatternParser.parse(it.patternText) }
                        .firstOrNull { it.stanzas.isNotEmpty() }
                ProsodyEngine.analyze(
                    text = snapshot.content,
                    subgenre = if (snapshot.cipaiId != null) "CI" else null,
                    system = snapshot.rhymeSystem,
                    pattern = matchedPattern,
                    formCategory = if (snapshot.cipaiId != null) "CI" else "SHI",
                )
            }
            _uiState.update { it.copy(prosodyAnalysis = analysis) }
        }
    }

    fun searchPoems(query: String) {
        _uiState.update { it.copy(poemSearchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(poemSearchResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(180)
            val page = poetryRepository.searchSummaries(trimmed, Scope.ALL)
                .load(PagingSource.LoadParams.Refresh(null, 20, false))
            val list = (page as? PagingSource.LoadResult.Page)?.data.orEmpty()
            _uiState.update { it.copy(poemSearchResults = list) }
        }
    }

    fun linkPoem(summary: PoemSummary?) {
        _uiState.update {
            it.copy(
                linkedPoemId = summary?.id,
                linkedPoemSummary = summary,
            )
        }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.saving) return
        val cleanTitle = state.title.trim()
        val cleanContent = state.content.trim()
        if (cleanTitle.isEmpty() && cleanContent.isEmpty()) return

        _uiState.update { it.copy(saving = true) }
        viewModelScope.launch {
            val base = existingCreation
            val item = if (base != null) {
                base.copy(
                    title = cleanTitle,
                    content = cleanContent,
                    cipaiId = if (state.kind == CreationKind.POEM) state.cipaiId else null,
                    rhymeSystem = if (state.kind == CreationKind.POEM) state.rhymeSystem.name else null,
                    linkedPoemId = state.linkedPoemId,
                )
            } else {
                Creation(
                    kind = state.kind,
                    title = cleanTitle,
                    content = cleanContent,
                    cipaiId = if (state.kind == CreationKind.POEM) state.cipaiId else null,
                    rhymeSystem = if (state.kind == CreationKind.POEM) state.rhymeSystem.name else null,
                    linkedPoemId = state.linkedPoemId,
                )
            }
            val saved = libraryRepository.saveCreation(item)
            _uiState.update { it.copy(saving = false) }
            if (saved) {
                onSaved()
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val target = existingCreation ?: return
        viewModelScope.launch {
            if (libraryRepository.deleteCreation(target.id)) {
                onDeleted()
            }
        }
    }
}
