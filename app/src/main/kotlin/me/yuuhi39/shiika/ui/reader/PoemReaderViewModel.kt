package me.yuuhi39.shiika.ui.reader

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.Bookmark
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.CipaiPattern
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.data.PoemDetail
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.ReferenceLookupRepository
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.data.UserLibraryRepository
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.PoemAppearanceOverride
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode

data class PoemReaderUiState(
    val loading: Boolean = true,
    val detail: PoemDetail? = null,
    val cipaiPatterns: List<CipaiPattern> = emptyList(),
    val notFound: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PoemReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val poetryRepository: PoetryRepository,
    private val libraryRepository: UserLibraryRepository,
    private val referenceLookupRepository: ReferenceLookupRepository,
    private val prefsRepository: ReaderPreferencesRepository,
    private val customFontManager: CustomFontManager,
) : ViewModel() {
    fun resolveFontFile(fontId: String): java.io.File? = customFontManager.resolveFontFile(fontId)
    val poemId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("poemId")))

    private val _uiState = MutableStateFlow(PoemReaderUiState())
    val uiState: StateFlow<PoemReaderUiState> = _uiState.asStateFlow()

    private val canonicalPoemIdFlow = _uiState
        .map { it.detail?.poem?.id ?: poemId }
        .distinctUntilChanged()

    private val canonicalPoemId: String
        get() = _uiState.value.detail?.poem?.id ?: poemId

    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

    val poemOverride: StateFlow<PoemAppearanceOverride> = canonicalPoemIdFlow
        .flatMapLatest { prefsRepository.poemOverride(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PoemAppearanceOverride())

    val folders: StateFlow<List<FolderWithCount>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val poemBookmarks: StateFlow<List<Bookmark>> = canonicalPoemIdFlow
        .flatMapLatest { libraryRepository.observeBookmarksForTarget(BookmarkType.POEM, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val excerpts: StateFlow<List<Excerpt>> = canonicalPoemIdFlow
        .flatMapLatest { libraryRepository.observeExcerptsForPoem(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<Note>> = canonicalPoemIdFlow
        .flatMapLatest { libraryRepository.observeNotesForPoem(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dictionaryState = MutableStateFlow<ReferenceLookupUiState?>(null)
    val dictionaryState: StateFlow<ReferenceLookupUiState?> = _dictionaryState.asStateFlow()

    init {
        viewModelScope.launch {
            libraryRepository.ensureDefaultFolders()
        }
        viewModelScope.launch {
            val detail = poetryRepository.poemDetail(poemId)
            val patterns = detail?.poem?.cipaiId?.let { cipaiId ->
                poetryRepository.cipaiDetail(cipaiId)?.patterns.orEmpty()
            }.orEmpty()
            _uiState.value = PoemReaderUiState(
                loading = false,
                detail = detail,
                cipaiPatterns = patterns,
                notFound = detail == null,
            )
        }
    }

    fun lookupDictionary(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _dictionaryState.value = ReferenceLookupUiState(query = trimmed, loading = true)
        viewModelScope.launch {
            val result = executeReferenceLookup(referenceLookupRepository, trimmed)
            if (_dictionaryState.value?.query == trimmed) {
                _dictionaryState.value = result
            }
        }
    }

    fun selectDictionaryRhymeChar(char: String) {
        val current = _dictionaryState.value ?: return
        if (char == current.selectedRhymeChar || char !in current.rhymeChars) return
        viewModelScope.launch {
            val rhymes = lookupRhymesForChar(char)
            val latest = _dictionaryState.value ?: return@launch
            if (latest.query == current.query) {
                _dictionaryState.value = latest.copy(
                    selectedRhymeChar = char,
                    rhymeLookups = rhymes,
                )
            }
        }
    }

    fun dismissDictionary() {
        _dictionaryState.value = null
    }

    fun addExcerpt(anchor: TextAnchor, isTrad: Boolean) {
        viewModelScope.launch {
            libraryRepository.add(
                Excerpt(
                    poemId = canonicalPoemId,
                    anchor = anchor,
                    isTrad = isTrad,
                ),
            )
        }
    }

    fun deleteExcerpt(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteExcerpt(id)
        }
    }

    fun addAnnotation(anchor: TextAnchor, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.add(
                Note(
                    poemId = canonicalPoemId,
                    noteType = NoteType.ANNOTATION,
                    anchor = anchor,
                    body = trimmed,
                ),
            )
        }
    }

    fun addWholeNote(body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.add(
                Note(
                    poemId = canonicalPoemId,
                    noteType = NoteType.WHOLE,
                    anchor = null,
                    body = trimmed,
                ),
            )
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

    fun quickBookmarkToDefault(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            libraryRepository.quickBookmarkToDefault(BookmarkType.POEM, canonicalPoemId)
            onDone()
        }
    }

    fun toggleBookmark(folderId: String) {
        viewModelScope.launch {
            libraryRepository.toggleBookmark(folderId, BookmarkType.POEM, canonicalPoemId)
        }
    }

    fun createFolder(name: String, targetType: FolderType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val folder = Folder(name = trimmed, targetType = targetType)
            libraryRepository.add(folder)
            if (targetType == FolderType.POEM || targetType == FolderType.MIXED) {
                libraryRepository.toggleBookmark(folder.id, BookmarkType.POEM, canonicalPoemId)
            }
        }
    }

    fun toggleWritingMode(current: WritingMode) {
        val next = if (current == WritingMode.HORIZONTAL_TB) {
            WritingMode.VERTICAL_RL
        } else {
            WritingMode.HORIZONTAL_TB
        }
        setWritingMode(next)
    }

    fun toggleScript(current: ScriptMode) {
        val next = if (current == ScriptMode.SIMP) ScriptMode.TRAD else ScriptMode.SIMP
        setScriptMode(next)
    }

    fun setWritingMode(mode: WritingMode) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(writingMode = mode)
            }
        }
    }

    fun setScriptMode(mode: ScriptMode) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(scriptMode = mode)
            }
        }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(readerTheme = theme)
            }
        }
    }

    fun setFontSizeSp(size: Float) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(fontSizeSp = size)
            }
        }
    }

    fun setLineHeightMultiplier(value: Float) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(lineHeightMultiplier = value)
            }
        }
    }

    fun setLetterSpacingEm(value: Float) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(letterSpacingEm = value)
            }
        }
    }

    fun setPagePaddingDp(value: Int) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(pagePaddingDp = value)
            }
        }
    }

    fun setShowPingZe(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(showPingZe = enabled)
            }
        }
    }

    fun setShowRhyme(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(showRhyme = enabled)
            }
        }
    }

    fun setRhymeSystem(system: RhymeSystem) {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(rhymeSystem = system)
            }
        }
    }

    fun resetProsodyOverrides() {
        viewModelScope.launch {
            prefsRepository.updatePoemOverride(canonicalPoemId) {
                it.copy(showPingZe = null, showRhyme = null, rhymeSystem = null)
            }
        }
    }

    fun resetPoemOverrides() {
        viewModelScope.launch {
            prefsRepository.resetPoemOverride(canonicalPoemId)
        }
    }
}
