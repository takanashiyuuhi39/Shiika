package me.yuuhi39.shiika.ui.browse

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
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.data.PoemFilter
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository

@HiltViewModel
class BrowseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    poetryRepository: PoetryRepository,
) : ViewModel() {
    val title: String = savedStateHandle.get<String>("title")?.let(Uri::decode).orEmpty()

    private val dynastyId = savedStateHandle.get<String>("dynastyId")?.takeIf { it.isNotEmpty() }?.let(Uri::decode)
    private val formCategory = savedStateHandle.get<String>("formCategory")?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { FormCategory.valueOf(it) }.getOrNull() }
    private val collectionId = savedStateHandle.get<String>("collectionId")?.takeIf { it.isNotEmpty() }?.let(Uri::decode)
    private val cipaiId = savedStateHandle.get<String>("cipaiId")?.takeIf { it.isNotEmpty() }?.let(Uri::decode)
    private val authorId = savedStateHandle.get<String>("authorId")?.takeIf { it.isNotEmpty() }?.let(Uri::decode)

    val filter = PoemFilter(
        dynastyId = dynastyId,
        formCategory = formCategory,
        collectionId = collectionId,
        cipaiId = cipaiId,
        authorId = authorId,
    )

    val poems: Flow<PagingData<PoemSummary>> = Pager(
        config = PagingConfig(pageSize = 20, enablePlaceholders = false),
        pagingSourceFactory = { poetryRepository.browsePoems(filter) },
    ).flow.cachedIn(viewModelScope)
}
