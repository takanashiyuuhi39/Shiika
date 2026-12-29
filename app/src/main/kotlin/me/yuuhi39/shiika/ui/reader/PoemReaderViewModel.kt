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
import me.yuuhi39.shiika.data.PoemDetail
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.PoemAppearanceOverride
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode

data class PoemReaderUiState(
    val loading: Boolean = true,
    val detail: PoemDetail? = null,
    val notFound: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PoemReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val poetryRepository: PoetryRepository,
    private val prefsRepository: ReaderPreferencesRepository,
) : ViewModel() {
    val poemId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("poemId")))

    private val _uiState = MutableStateFlow(PoemReaderUiState())
    val uiState: StateFlow<PoemReaderUiState> = _uiState.asStateFlow()

    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

    val poemOverride: StateFlow<PoemAppearanceOverride> = _uiState
        .map { it.detail?.poem?.id ?: poemId }
        .distinctUntilChanged()
        .flatMapLatest { prefsRepository.poemOverride(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PoemAppearanceOverride())

    init {
        viewModelScope.launch {
            val detail = poetryRepository.poemDetail(poemId)
            _uiState.value = PoemReaderUiState(
                loading = false,
                detail = detail,
                notFound = detail == null,
            )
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
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(writingMode = mode)
            }
        }
    }

    fun setScriptMode(mode: ScriptMode) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(scriptMode = mode)
            }
        }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(readerTheme = theme)
            }
        }
    }

    fun setFontSizeSp(size: Float) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(fontSizeSp = size)
            }
        }
    }

    fun setLineHeightMultiplier(value: Float) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(lineHeightMultiplier = value)
            }
        }
    }

    fun setLetterSpacingEm(value: Float) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(letterSpacingEm = value)
            }
        }
    }

    fun setPagePaddingDp(value: Int) {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.updatePoemOverride(targetPoemId) {
                it.copy(pagePaddingDp = value)
            }
        }
    }

    fun resetPoemOverrides() {
        viewModelScope.launch {
            val targetPoemId = _uiState.value.detail?.poem?.id ?: poemId
            prefsRepository.resetPoemOverride(targetPoemId)
        }
    }
}
