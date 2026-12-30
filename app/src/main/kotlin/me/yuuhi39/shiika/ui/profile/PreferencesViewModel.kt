package me.yuuhi39.shiika.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.FontImportResult
import me.yuuhi39.shiika.data.FontInfo
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.common.bi

@HiltViewModel
class PreferencesViewModel @Inject constructor(
    private val prefsRepository: ReaderPreferencesRepository,
    private val customFontManager: CustomFontManager,
) : ViewModel() {
    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

    val defaultFont: FontInfo = customFontManager.defaultFont

    private val _customFonts = MutableStateFlow(customFontManager.listFonts())
    val customFonts: StateFlow<List<FontInfo>> = _customFonts.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val notices: SharedFlow<String> = _notices.asSharedFlow()

    fun setTheme(theme: ReaderTheme) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(readerTheme = theme) } }
    }

    fun setScriptMode(mode: ScriptMode) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(scriptMode = mode) } }
    }

    fun setWritingMode(mode: WritingMode) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(writingMode = mode) } }
    }

    fun setFontSizeSp(size: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(fontSizeSp = size) } }
    }

    fun setLineHeightMultiplier(value: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(lineHeightMultiplier = value) } }
    }

    fun setLetterSpacingEm(value: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(letterSpacingEm = value) } }
    }

    fun setPagePaddingDp(value: Int) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(pagePaddingDp = value) } }
    }

    fun setDefaultShowPingZe(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(showPingZe = enabled) } }
    }

    fun setDefaultShowRhyme(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(showRhyme = enabled) } }
    }

    fun selectFont(fontId: String, isTrad: Boolean) {
        viewModelScope.launch {
            prefsRepository.setFontId(fontId)
            val name = if (fontId == "default") {
                bi(isTrad, "霞鹜文楷", "霞鶩文楷")
            } else {
                _customFonts.value.firstOrNull { it.id == fontId }?.displayName
                    ?: bi(isTrad, "霞鹜文楷", "霞鶩文楷")
            }
            _notices.tryEmit(bi(isTrad, "已切换为「$name」", "已切換為「$name」"))
        }
    }

    fun importFont(displayName: String, isTrad: Boolean, openStream: () -> InputStream?) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val stream = openStream() ?: return@withContext FontImportResult.IoError
                    stream.use { customFontManager.importFont(displayName, it) }
                } catch (_: IOException) {
                    FontImportResult.IoError
                } catch (_: SecurityException) {
                    FontImportResult.IoError
                }
            }
            when (result) {
                is FontImportResult.Installed -> {
                    _customFonts.value = customFontManager.listFonts()
                    prefsRepository.setFontId(result.font.id)
                    _notices.tryEmit(
                        bi(
                            isTrad,
                            "已导入并切换字体：${result.font.displayName}",
                            "已導入並切換字體：${result.font.displayName}",
                        ),
                    )
                }
                FontImportResult.InvalidHeader -> _notices.tryEmit(
                    bi(isTrad, "不支持的字体文件，请选择有效的字库文件", "不支持的字體文件，請選擇有效的字庫文件"),
                )
                FontImportResult.TooLarge -> _notices.tryEmit(
                    bi(isTrad, "字体文件过大（上限 40 兆字节）", "字體文件過大（上限 40 兆字節）"),
                )
                FontImportResult.IoError -> _notices.tryEmit(
                    bi(isTrad, "读取字体文件失败，请重试", "讀取字體文件失敗，請重試"),
                )
            }
        }
    }

    fun deleteFont(fontId: String, isTrad: Boolean) {
        viewModelScope.launch {
            val wasActive = globalAppearance.value.fontId == fontId
            if (wasActive) {
                prefsRepository.setFontId("default")
            }
            val deleted = withContext(Dispatchers.IO) { customFontManager.deleteFont(fontId) }
            _customFonts.value = customFontManager.listFonts()
            _notices.tryEmit(
                when {
                    deleted && wasActive -> bi(
                        isTrad,
                        "已删除字体，已自动回退至霞鹜文楷",
                        "已刪除字體，已自動回退至霞鶩文楷",
                    )
                    deleted -> bi(isTrad, "已删除自定义字体", "已刪除自定義字體")
                    else -> bi(isTrad, "删除字体失败，请重试", "刪除字體失敗，請重試")
                },
            )
        }
    }
}
