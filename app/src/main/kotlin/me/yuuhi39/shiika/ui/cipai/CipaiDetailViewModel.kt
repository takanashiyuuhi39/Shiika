package me.yuuhi39.shiika.ui.cipai

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.CipaiDetail
import me.yuuhi39.shiika.data.PoemFilter
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository

data class CipaiDetailUiState(
    val loading: Boolean = true,
    val detail: CipaiDetail? = null,
    val notFound: Boolean = false,
)

@HiltViewModel
class CipaiDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    poetryRepository: PoetryRepository,
) : ViewModel() {
    val cipaiId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("cipaiId")))

    private val _uiState = MutableStateFlow(CipaiDetailUiState())
    val uiState: StateFlow<CipaiDetailUiState> = _uiState.asStateFlow()

    val works: Flow<PagingData<PoemSummary>> = Pager(
        config = PagingConfig(pageSize = 20, enablePlaceholders = false),
        pagingSourceFactory = { poetryRepository.browsePoems(PoemFilter(cipaiId = cipaiId)) },
    ).flow.cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            val detail = poetryRepository.cipaiDetail(cipaiId)
            _uiState.value = CipaiDetailUiState(
                loading = false,
                detail = detail,
                notFound = detail == null,
            )
        }
    }
}
