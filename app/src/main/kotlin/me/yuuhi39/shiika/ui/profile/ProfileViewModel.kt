package me.yuuhi39.shiika.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.AppUpdateChecker
import me.yuuhi39.shiika.data.AppUpdateResult
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.OfflinePackManager
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.data.PrivacyConsentManager
import me.yuuhi39.shiika.data.UserLibraryRepository
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.ui.common.bi

data class ProfileSummaryCounts(
    val folderCount: Int = 0,
    val excerptCount: Int = 0,
    val creationCount: Int = 0,
)

data class ProfileNotice(
    val message: String,
    val needsConsent: Boolean = false,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    libraryRepository: UserLibraryRepository,
    offlinePackManager: OfflinePackManager,
    private val customFontManager: CustomFontManager,
    private val prefsRepository: ReaderPreferencesRepository,
    private val privacyConsentManager: PrivacyConsentManager,
    private val appUpdateChecker: AppUpdateChecker,
) : ViewModel() {
    val summaryCounts: StateFlow<ProfileSummaryCounts> = combine(
        libraryRepository.observeFolders(),
        libraryRepository.observeAllExcerpts(),
        libraryRepository.observeCreations(null),
    ) { folders, excerpts, creations ->
        ProfileSummaryCounts(
            folderCount = folders.size,
            excerptCount = excerpts.size,
            creationCount = creations.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileSummaryCounts())

    val packStates: StateFlow<Map<PackType, PackState>> = offlinePackManager.state

    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

    val onlineConsent: StateFlow<Boolean> = prefsRepository.onlineWikiConsent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()

    private val _updateAvailable = MutableStateFlow<AppUpdateResult.UpdateAvailable?>(null)
    val updateAvailable: StateFlow<AppUpdateResult.UpdateAvailable?> = _updateAvailable.asStateFlow()

    private val _notices = MutableSharedFlow<ProfileNotice>(extraBufferCapacity = 4)
    val notices: SharedFlow<ProfileNotice> = _notices.asSharedFlow()

    init {
        viewModelScope.launch {
            libraryRepository.ensureDefaultFolders()
        }
    }

    fun resolveFontDisplayName(fontId: String, isTrad: Boolean): String {
        if (fontId == "default" || fontId.isBlank()) {
            return bi(isTrad, "霞鹜文楷", "霞鶩文楷")
        }
        return customFontManager.listFonts().firstOrNull { it.id == fontId }?.displayName
            ?: bi(isTrad, "霞鹜文楷", "霞鶩文楷")
    }

    fun enableOnlineConsent(isTrad: Boolean) {
        privacyConsentManager.setConsent(true)
        viewModelScope.launch {
            prefsRepository.setOnlineWikiConsent(true)
            _notices.tryEmit(ProfileNotice(bi(isTrad, "已开启联网功能授权", "已開啟聯網功能授權")))
        }
    }

    /** Manual user action only — never invoked automatically on startup. */
    fun checkForUpdate(currentVersion: String, isTrad: Boolean) {
        if (_checkingUpdate.value) return
        if (!privacyConsentManager.isConsented()) {
            _notices.tryEmit(
                ProfileNotice(
                    message = bi(
                        isTrad,
                        "请先开启「联网功能授权」后再检查更新",
                        "請先開啟「聯網功能授權」後再檢查更新",
                    ),
                    needsConsent = true,
                ),
            )
            return
        }
        _checkingUpdate.value = true
        viewModelScope.launch {
            try {
                when (val result = appUpdateChecker.check(currentVersion)) {
                    AppUpdateResult.UpToDate -> {
                        _notices.tryEmit(
                            ProfileNotice(
                                bi(
                                    isTrad,
                                    "当前已是最新版本（$currentVersion）",
                                    "當前已是最新版本（$currentVersion）",
                                ),
                            ),
                        )
                    }
                    is AppUpdateResult.UpdateAvailable -> {
                        _updateAvailable.value = result
                    }
                    is AppUpdateResult.NetworkError -> {
                        _notices.tryEmit(
                            ProfileNotice(
                                message = result.message,
                                needsConsent = result.message.contains("隐私"),
                            ),
                        )
                    }
                }
            } finally {
                _checkingUpdate.value = false
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateAvailable.value = null
    }
}
