package me.yuuhi39.shiika.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.FontImportResult
import me.yuuhi39.shiika.data.FontInfo
import me.yuuhi39.shiika.data.OfflinePackManager
import me.yuuhi39.shiika.data.PackOperationResult
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.data.PrivacyConsentManager
import me.yuuhi39.shiika.data.UserBackupManager
import me.yuuhi39.shiika.data.WebDavBackupClient
import me.yuuhi39.shiika.data.WebDavConfig
import me.yuuhi39.shiika.data.WebDavResult
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.StoredWebDavSettings
import me.yuuhi39.shiika.settings.WebDavSettingsStore
import me.yuuhi39.shiika.ui.common.bi

data class PackOpProgress(
    val type: PackType,
    val isDownload: Boolean,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long? = null,
)

data class SettingsNotice(
    val message: String,
    val needsConsent: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val offlinePackManager: OfflinePackManager,
    private val customFontManager: CustomFontManager,
    private val userBackupManager: UserBackupManager,
    private val webDavBackupClient: WebDavBackupClient,
    private val prefsRepository: ReaderPreferencesRepository,
    private val privacyConsentManager: PrivacyConsentManager,
    private val webDavSettingsStore: WebDavSettingsStore,
) : ViewModel() {
    val packStates: StateFlow<Map<PackType, PackState>> = offlinePackManager.state
    val defaultFont: FontInfo = customFontManager.defaultFont

    private val _customFonts = MutableStateFlow(customFontManager.listFonts())
    val customFonts: StateFlow<List<FontInfo>> = _customFonts.asStateFlow()

    val activeFontId: StateFlow<String> = prefsRepository.globalAppearance
        .map { it.fontId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "default")

    val onlineConsent: StateFlow<Boolean> = prefsRepository.onlineWikiConsent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _activePackOp = MutableStateFlow<PackOpProgress?>(null)
    val activePackOp: StateFlow<PackOpProgress?> = _activePackOp.asStateFlow()

    private val _webDavSettings = MutableStateFlow(webDavSettingsStore.load())
    val webDavSettings: StateFlow<StoredWebDavSettings> = _webDavSettings.asStateFlow()

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private val _webDavBusy = MutableStateFlow(false)
    val webDavBusy: StateFlow<Boolean> = _webDavBusy.asStateFlow()

    private val _notices = MutableSharedFlow<SettingsNotice>(extraBufferCapacity = 4)
    val notices: SharedFlow<SettingsNotice> = _notices.asSharedFlow()

    private var packJob: Job? = null

    fun setOnlineConsent(allowed: Boolean, isTrad: Boolean) {
        privacyConsentManager.setConsent(allowed)
        viewModelScope.launch {
            prefsRepository.setOnlineWikiConsent(allowed)
            _notices.tryEmit(
                SettingsNotice(
                    if (allowed) {
                        bi(isTrad, "已开启联网功能授权", "已開啟聯網功能授權")
                    } else {
                        bi(isTrad, "已关闭联网授权，应用保持纯离线", "已關閉聯網授權，應用保持純離線")
                    },
                ),
            )
        }
    }

    fun importPack(type: PackType, isTrad: Boolean, openStream: () -> InputStream?) {
        if (_activePackOp.value != null) return
        packJob = viewModelScope.launch {
            _activePackOp.value = PackOpProgress(type = type, isDownload = false)
            try {
                val result = withContext(Dispatchers.IO) {
                    val stream = openStream() ?: return@withContext PackOperationResult.IoError
                    stream.use { offlinePackManager.importPack(type, it) }
                }
                emitPackResult(type, result, isTrad)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _notices.tryEmit(SettingsNotice(bi(isTrad, "导入失败，请检查文件是否完整", "導入失敗，請檢查文件是否完整")))
            } finally {
                _activePackOp.value = null
            }
        }
    }

    fun downloadPack(
        type: PackType,
        url: String,
        expectedSha256: String?,
        isTrad: Boolean,
    ) {
        if (_activePackOp.value != null) return
        val cleanUrl = url.trim()
        val cleanSha = expectedSha256?.trim()?.ifBlank { null }
        packJob = viewModelScope.launch {
            _activePackOp.value = PackOpProgress(type = type, isDownload = true)
            try {
                val result = offlinePackManager.downloadPack(
                    type = type,
                    url = cleanUrl,
                    expectedSha256 = cleanSha,
                ) { downloaded, total ->
                    _activePackOp.value = PackOpProgress(
                        type = type,
                        isDownload = true,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                    )
                }
                emitPackResult(type, result, isTrad)
            } catch (e: CancellationException) {
                _notices.tryEmit(SettingsNotice(bi(isTrad, "已取消下载", "已取消下載")))
                throw e
            } catch (_: Exception) {
                _notices.tryEmit(SettingsNotice(bi(isTrad, "下载失败，请稍后重试", "下載失敗，請稍後重試")))
            } finally {
                _activePackOp.value = null
            }
        }
    }

    fun cancelPackDownload() {
        packJob?.cancel()
        packJob = null
    }

    fun removePack(type: PackType, isTrad: Boolean) {
        if (_activePackOp.value != null) return
        viewModelScope.launch {
            val removed = offlinePackManager.removePack(type)
            val label = packDisplayName(type, isTrad)
            _notices.tryEmit(
                SettingsNotice(
                    if (removed) {
                        bi(isTrad, "已卸载$label，已回退至内置库", "已卸載$label，已回退至內置庫")
                    } else {
                        bi(isTrad, "卸载$label 失败，请重试", "卸載$label 失敗，請重試")
                    },
                ),
            )
        }
    }

    private fun emitPackResult(type: PackType, result: PackOperationResult, isTrad: Boolean) {
        val label = packDisplayName(type, isTrad)
        val notice = when (result) {
            is PackOperationResult.Installed -> SettingsNotice(
                bi(isTrad, "$label 安装完成并已切换", "$label 安裝完成並已切換"),
            )
            PackOperationResult.ConsentRequired -> SettingsNotice(
                message = bi(
                    isTrad,
                    "请先开启「联网功能授权」后再下载扩展包",
                    "請先開啟「聯網功能授權」後再下載擴展包",
                ),
                needsConsent = true,
            )
            PackOperationResult.InvalidUrl -> SettingsNotice(
                bi(isTrad, "下载地址无效，请使用安全链接（https://）", "下載地址無效，請使用安全鏈接（https://）"),
            )
            PackOperationResult.HashMismatch -> SettingsNotice(
                bi(isTrad, "文件校验码不匹配，已放弃安装", "文件校驗碼不匹配，已放棄安裝"),
            )
            PackOperationResult.InvalidDatabase -> SettingsNotice(
                bi(isTrad, "数据库结构校验未通过，请确认包文件与类型匹配", "數據庫結構校驗未通過，請確認包文件與類型匹配"),
            )
            is PackOperationResult.HttpError -> SettingsNotice(
                bi(isTrad, "下载失败，服务器返回状态码 ${result.status}", "下載失敗，服務器返回狀態碼 ${result.status}"),
            )
            PackOperationResult.IoError -> SettingsNotice(
                bi(isTrad, "读写失败，请检查网络或存储空间", "讀寫失敗，請檢查網絡或存儲空間"),
            )
        }
        _notices.tryEmit(notice)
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
                        SettingsNotice(
                            bi(
                                isTrad,
                                "已导入并切换字体：${result.font.displayName}",
                                "已導入並切換字體：${result.font.displayName}",
                            ),
                        ),
                    )
                }
                FontImportResult.InvalidHeader -> _notices.tryEmit(
                    SettingsNotice(
                        bi(isTrad, "不支持的字体文件，请选择有效的字库文件", "不支持的字體文件，請選擇有效的字庫文件"),
                    ),
                )
                FontImportResult.TooLarge -> _notices.tryEmit(
                    SettingsNotice(
                        bi(isTrad, "字体文件过大（上限 40 兆字节）", "字體文件過大（上限 40 兆字節）"),
                    ),
                )
                FontImportResult.IoError -> _notices.tryEmit(
                    SettingsNotice(
                        bi(isTrad, "读取字体文件失败，请重试", "讀取字體文件失敗，請重試"),
                    ),
                )
            }
        }
    }

    fun selectFont(fontId: String, isTrad: Boolean) {
        viewModelScope.launch {
            prefsRepository.setFontId(fontId)
            val name = if (fontId == "default") {
                defaultFont.displayName
            } else {
                _customFonts.value.firstOrNull { it.id == fontId }?.displayName ?: defaultFont.displayName
            }
            _notices.tryEmit(
                SettingsNotice(
                    bi(isTrad, "已切换为「$name」", "已切換為「$name」"),
                ),
            )
        }
    }

    fun deleteFont(fontId: String, isTrad: Boolean) {
        viewModelScope.launch {
            val wasActive = activeFontId.value == fontId
            if (wasActive) {
                prefsRepository.setFontId("default")
            }
            val deleted = withContext(Dispatchers.IO) { customFontManager.deleteFont(fontId) }
            _customFonts.value = customFontManager.listFonts()
            _notices.tryEmit(
                SettingsNotice(
                    when {
                        deleted && wasActive -> bi(
                            isTrad,
                            "已删除字体，已自动回退至霞鹜文楷",
                            "已刪除字體，已自動回退至霞鶩文楷",
                        )
                        deleted -> bi(isTrad, "已删除自定义字体", "已刪除自定義字體")
                        else -> bi(isTrad, "删除字体失败，请重试", "刪除字體失敗，請重試")
                    },
                ),
            )
        }
    }

    fun exportLocalBackup(isTrad: Boolean, openOutput: () -> OutputStream?) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                val json = userBackupManager.exportJson()
                val ok = withContext(Dispatchers.IO) {
                    val out = openOutput() ?: return@withContext false
                    out.use {
                        it.write(json.toByteArray(Charsets.UTF_8))
                        it.flush()
                    }
                    true
                }
                _notices.tryEmit(
                    SettingsNotice(
                        if (ok) {
                            bi(isTrad, "本地备份已导出", "本地備份已導出")
                        } else {
                            bi(isTrad, "导出备份失败，请重试", "導出備份失敗，請重試")
                        },
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _notices.tryEmit(
                    SettingsNotice(bi(isTrad, "导出备份失败，请重试", "導出備份失敗，請重試")),
                )
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun importLocalBackup(isTrad: Boolean, openInput: () -> InputStream?) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    val input = openInput() ?: throw IOException("No input stream")
                    input.use { readUtf8Bounded(it, MAX_BACKUP_BYTES) }
                }
                val stats = userBackupManager.importJson(json)
                _notices.tryEmit(
                    SettingsNotice(
                        bi(
                            isTrad,
                            "恢复完成：新增 ${stats.inserted}、更新 ${stats.updated}、跳过 ${stats.skipped}",
                            "恢復完成：新增 ${stats.inserted}、更新 ${stats.updated}、跳過 ${stats.skipped}",
                        ),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                _notices.tryEmit(
                    SettingsNotice(
                        bi(isTrad, "备份文件格式无效或版本不兼容", "備份文件格式無效或版本不兼容"),
                    ),
                )
            } catch (_: Exception) {
                _notices.tryEmit(
                    SettingsNotice(bi(isTrad, "读取备份失败，请检查文件是否完整", "讀取備份失敗，請檢查文件是否完整")),
                )
            } finally {
                _backupBusy.value = false
            }
        }
    }

    private val settingsWrites = Mutex()
    private var passwordWarningShown = false

    fun updateWebDavSettings(transform: (StoredWebDavSettings) -> StoredWebDavSettings) {
        val next = transform(_webDavSettings.value)
        _webDavSettings.value = next
        viewModelScope.launch {
            settingsWrites.withLock {
                if (_webDavSettings.value != next) return@withLock
                val saved = withContext(Dispatchers.IO) { webDavSettingsStore.save(next) }
                if (saved) {
                    passwordWarningShown = false
                } else if (!passwordWarningShown && _webDavSettings.value == next) {
                    val isTrad = prefsRepository.globalAppearance.first().scriptMode == ScriptMode.TRAD
                    val message = if (next.password.isEmpty()) {
                        bi(isTrad, "未能保存设置，请稍后重试", "未能儲存設置，請稍後重試")
                    } else {
                        bi(isTrad, "密码未能加密保存，仅供本次会话使用", "密碼未能加密儲存，僅供本次會話使用")
                    }
                    _notices.emit(SettingsNotice(message))
                    passwordWarningShown = true
                }
            }
        }
    }

    private fun buildWebDavConfig(): WebDavConfig {
        val s = _webDavSettings.value
        return WebDavConfig(
            baseUrl = s.baseUrl.trim(),
            username = s.username,
            password = s.password,
            remoteFileName = s.remoteFileName.trim().ifEmpty { StoredWebDavSettings.DEFAULT_REMOTE_FILE },
        )
    }

    fun testWebDavConnection(isTrad: Boolean) {
        if (_webDavBusy.value) return
        viewModelScope.launch {
            _webDavBusy.value = true
            try {
                val result = webDavBackupClient.testConnection(buildWebDavConfig())
                emitWebDavResult(result, isTrad, successText = bi(isTrad, "远程连接正常", "遠程連接正常"))
            } finally {
                _webDavBusy.value = false
            }
        }
    }

    fun uploadWebDavBackup(isTrad: Boolean) {
        if (_webDavBusy.value) return
        viewModelScope.launch {
            _webDavBusy.value = true
            try {
                val result = webDavBackupClient.uploadBackup(buildWebDavConfig())
                emitWebDavResult(result, isTrad, successText = bi(isTrad, "已上传备份至远程目录", "已上傳備份至遠程目錄"))
            } finally {
                _webDavBusy.value = false
            }
        }
    }

    fun restoreWebDavBackup(isTrad: Boolean) {
        if (_webDavBusy.value) return
        viewModelScope.launch {
            _webDavBusy.value = true
            try {
                val result = webDavBackupClient.restoreBackup(buildWebDavConfig())
                emitWebDavResult(result, isTrad, successText = bi(isTrad, "已拉取并合并远程备份", "已拉取並合併遠程備份"))
            } finally {
                _webDavBusy.value = false
            }
        }
    }

    private fun emitWebDavResult(result: WebDavResult, isTrad: Boolean, successText: String) {
        val notice = when (result) {
            WebDavResult.Success -> SettingsNotice(successText)
            is WebDavResult.Restored -> SettingsNotice(
                bi(
                    isTrad,
                    "已拉取并合并：新增 ${result.stats.inserted}、更新 ${result.stats.updated}、跳过 ${result.stats.skipped}",
                    "已拉取並合併：新增 ${result.stats.inserted}、更新 ${result.stats.updated}、跳過 ${result.stats.skipped}",
                ),
            )
            WebDavResult.ConsentRequired -> SettingsNotice(
                message = bi(
                    isTrad,
                    "请先开启「联网功能授权」后再使用远程同步",
                    "請先開啟「聯網功能授權」後再使用遠程同步",
                ),
                needsConsent = true,
            )
            WebDavResult.InvalidConfig -> SettingsNotice(
                bi(
                    isTrad,
                    "同步配置无效，请检查服务器地址（https://）、用户名与文件名",
                    "同步配置無效，請檢查服務器地址（https://）、用戶名與文件名",
                ),
            )
            WebDavResult.Unauthorized -> SettingsNotice(
                bi(isTrad, "认证失败，请检查用户名与密码", "認證失敗，請檢查用戶名與密碼"),
            )
            WebDavResult.NotFound -> SettingsNotice(
                bi(isTrad, "远程备份文件不存在", "遠程備份文件不存在"),
            )
            WebDavResult.NetworkError -> SettingsNotice(
                bi(isTrad, "网络连接失败，请稍后重试", "網絡連接失敗，請稍後重試"),
            )
            WebDavResult.InvalidBackup -> SettingsNotice(
                bi(isTrad, "远程备份内容格式无效", "遠程備份內容格式無效"),
            )
            WebDavResult.StorageError -> SettingsNotice(
                bi(isTrad, "写入本地用户库失败", "寫入本地用戶庫失敗"),
            )
            is WebDavResult.HttpError -> SettingsNotice(
                bi(isTrad, "远程服务器返回状态码 ${result.status}", "遠程服務器返回狀態碼 ${result.status}"),
            )
        }
        _notices.tryEmit(notice)
    }

    private fun readUtf8Bounded(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw IllegalArgumentException("Backup too large")
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun packDisplayName(type: PackType, isTrad: Boolean): String = when (type) {
        PackType.POETRY_FULL -> bi(isTrad, "全量诗库包", "全量詩庫包")
        PackType.DICTIONARY -> bi(isTrad, "完整辞典包", "完整辭典包")
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
