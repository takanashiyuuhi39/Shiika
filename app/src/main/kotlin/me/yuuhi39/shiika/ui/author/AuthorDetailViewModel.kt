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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AuthorDetail
import me.yuuhi39.shiika.data.Bookmark
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.EncyclopediaQuery
import me.yuuhi39.shiika.data.EncyclopediaRepository
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.PoemFilter
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.PoetryRepository
import me.yuuhi39.shiika.data.PrivacyConsentManager
import me.yuuhi39.shiika.data.UserLibraryRepository
import me.yuuhi39.shiika.data.WikiCache
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository

data class AuthorDetailUiState(
    val loading: Boolean = true,
    val detail: AuthorDetail? = null,
    val notFound: Boolean = false,
    val wikiLoading: Boolean = false,
    val wikiCache: WikiCache? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AuthorDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val poetryRepository: PoetryRepository,
    private val libraryRepository: UserLibraryRepository,
    private val encyclopediaRepository: EncyclopediaRepository,
    private val prefsRepository: ReaderPreferencesRepository,
    private val privacyConsentManager: PrivacyConsentManager,
) : ViewModel() {
    val authorId: String = Uri.decode(checkNotNull(savedStateHandle.get<String>("authorId")))

    private val _uiState = MutableStateFlow(AuthorDetailUiState())
    val uiState: StateFlow<AuthorDetailUiState> = _uiState.asStateFlow()

    private val canonicalAuthorIdFlow = _uiState
        .map { it.detail?.author?.id ?: authorId }
        .distinctUntilChanged()

    private val canonicalAuthorId: String
        get() = _uiState.value.detail?.author?.id ?: authorId

    val folders: StateFlow<List<FolderWithCount>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authorBookmarks: StateFlow<List<Bookmark>> = canonicalAuthorIdFlow
        .flatMapLatest { libraryRepository.observeBookmarksForTarget(BookmarkType.AUTHOR, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val onlineWikiConsent: StateFlow<Boolean> = prefsRepository.onlineWikiConsent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val works: Flow<PagingData<PoemSummary>> = Pager(
        config = PagingConfig(pageSize = 20, enablePlaceholders = false),
        pagingSourceFactory = { poetryRepository.browsePoems(PoemFilter(authorId = authorId)) },
    ).flow.cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            libraryRepository.ensureDefaultFolders()
        }
        viewModelScope.launch {
            val detail = poetryRepository.authorDetail(authorId)
            _uiState.value = AuthorDetailUiState(
                loading = false,
                detail = detail,
                notFound = detail == null,
            )
            if (detail != null) {
                val allowed = prefsRepository.onlineWikiConsent.first()
                privacyConsentManager.setConsent(allowed)
                loadWiki(detail)
            }
        }
    }

    private fun buildWikiQuery(detail: AuthorDetail): EncyclopediaQuery {
        val author = detail.author
        val dynasty = detail.primaryDynasty
        return EncyclopediaQuery(
            cacheKey = "author:${author.id}",
            wikiTitle = author.wikiTitle?.takeIf { it.isNotBlank() } ?: author.nameTrad,
            expectedKeywords = listOfNotNull(
                dynasty.nameSimp,
                dynasty.nameTrad,
                author.courtesyName?.takeIf { it.isNotBlank() },
                "诗人",
                "词人",
                "文学",
                "作家",
            ),
        )
    }

    private suspend fun loadWiki(detail: AuthorDetail) {
        _uiState.update { it.copy(wikiLoading = true) }
        val result = encyclopediaRepository.lookup(buildWikiQuery(detail))
        _uiState.update { it.copy(wikiLoading = false, wikiCache = result) }
    }

    fun enableOnlineWikiAndFetch() {
        val detail = _uiState.value.detail ?: return
        viewModelScope.launch {
            prefsRepository.setOnlineWikiConsent(true)
            privacyConsentManager.setConsent(true)
            loadWiki(detail)
        }
    }

    fun quickBookmarkToDefault(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            libraryRepository.quickBookmarkToDefault(BookmarkType.AUTHOR, canonicalAuthorId)
            onDone()
        }
    }

    fun toggleBookmark(folderId: String) {
        viewModelScope.launch {
            libraryRepository.toggleBookmark(folderId, BookmarkType.AUTHOR, canonicalAuthorId)
        }
    }

    fun createFolder(name: String, targetType: FolderType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val folder = Folder(name = trimmed, targetType = targetType)
            libraryRepository.add(folder)
            if (targetType == FolderType.AUTHOR || targetType == FolderType.MIXED) {
                libraryRepository.toggleBookmark(folder.id, BookmarkType.AUTHOR, canonicalAuthorId)
            }
        }
    }
}
