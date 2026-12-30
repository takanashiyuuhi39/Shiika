package me.yuuhi39.shiika.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.UserLibraryRepository
import me.yuuhi39.shiika.data.isDefaultFolderId

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val libraryRepository: UserLibraryRepository,
) : ViewModel() {
    val folders: StateFlow<List<FolderWithCount>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            libraryRepository.ensureDefaultFolders()
        }
    }

    fun createFolder(name: String, targetType: FolderType) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.add(Folder(name = trimmed, targetType = targetType))
        }
    }

    fun renameFolder(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.renameFolder(id, trimmed)
        }
    }

    fun deleteFolder(id: String) {
        if (isDefaultFolderId(id)) return
        viewModelScope.launch {
            libraryRepository.deleteFolder(id)
        }
    }
}
