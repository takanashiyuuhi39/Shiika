package me.yuuhi39.shiika.ui.author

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
import me.yuuhi39.shiika.data.AuthorDetail
import me.yuuhi39.shiika.data.PoemFilter
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository

data class AuthorDetailUiState(
    val loading: Boolean = true,
    val detail: AuthorDetail? = null,
    val notFound: Boolean = false,
)

@HiltViewModel
class AuthorDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    poetryRepository: PoetryRepository,
) : ViewModel() {
    val authorId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("authorId")))

    private val _uiState = MutableStateFlow(AuthorDetailUiState())
    val uiState: StateFlow<AuthorDetailUiState> = _uiState.asStateFlow()

    val works: Flow<PagingData<PoemSummary>> = Pager(
        config = PagingConfig(pageSize = 20, enablePlaceholders = false),
        pagingSourceFactory = { poetryRepository.browsePoems(PoemFilter(authorId = authorId)) },
    ).flow.cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            val detail = poetryRepository.authorDetail(authorId)
            _uiState.value = AuthorDetailUiState(
                loading = false,
                detail = detail,
                notFound = detail == null,
            )
        }
    }
}
