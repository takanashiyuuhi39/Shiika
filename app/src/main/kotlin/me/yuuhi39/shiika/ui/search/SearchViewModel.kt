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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.Scope

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val poetryRepository: PoetryRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _scope = MutableStateFlow(Scope.ALL)
    val scope: StateFlow<Scope> = _scope.asStateFlow()

    val results: Flow<PagingData<PoemSummary>> = combine(
        _query.debounce(180).distinctUntilChanged(),
        _scope,
    ) { q, s -> q.trim() to s }
        .distinctUntilChanged()
        .flatMapLatest { (keyword, scope) ->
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

    fun updateQuery(value: String) {
        _query.value = value
    }

    fun updateScope(scope: Scope) {
        _scope.value = scope
    }
}
