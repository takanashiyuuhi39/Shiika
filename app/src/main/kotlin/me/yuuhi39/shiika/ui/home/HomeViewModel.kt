package me.yuuhi39.shiika.ui.home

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
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.FeaturedLineDetail
import me.yuuhi39.shiika.data.PoetryRepository

data class HomeUiState(
    val loading: Boolean = true,
    val featuredLine: FeaturedLineDetail? = null,
    val featuredLineCount: Int = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val poetryRepository: PoetryRepository,
    private val databaseFactory: DatabaseFactory,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val baseDaySeed: Long = LocalDate.now().toEpochDay()
    private var featuredOffset: Long = 0L
    private var featuredJob: Job? = null

    init {
        viewModelScope.launch {
            databaseFactory.libraryGeneration.collectLatest {
                loadFeatured()
            }
        }
    }

    private suspend fun loadFeatured() {
        _uiState.update { it.copy(loading = true) }
        val count = poetryRepository.featuredLineCount()
        val featured = poetryRepository.featuredLine(baseDaySeed + featuredOffset)
        _uiState.update {
            HomeUiState(
                loading = false,
                featuredLine = featured,
                featuredLineCount = count,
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
}
