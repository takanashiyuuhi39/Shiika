package me.yuuhi39.shiika.ui.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.LocalDate
import java.util.Locale
import me.yuuhi39.shiika.BuildConfig
import me.yuuhi39.shiika.data.FontInfo
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.settings.StoredWebDavSettings
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun SettingsScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    screenTitle: String? = null,
    showFontSection: Boolean = true,
    showLicensesRow: Boolean = true,
    showVersionFooter: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val packStates by viewModel.packStates.collectAsState()
    val activePackOp by viewModel.activePackOp.collectAsState()
    val customFonts by viewModel.customFonts.collectAsState()
    val activeFontId by viewModel.activeFontId.collectAsState()
    val onlineConsent by viewModel.onlineConsent.collectAsState()
    val webDavSettings by viewModel.webDavSettings.collectAsState()
    val backupBusy by viewModel.backupBusy.collectAsState()
    val webDavBusy by viewModel.webDavBusy.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingImportPackType by remember { mutableStateOf<PackType?>(null) }

    LaunchedEffect(viewModel, isTrad) {
        viewModel.notices.collect { notice ->
            if (notice.needsConsent) {
                val res = snackbarHostState.showSnackbar(
                    message = notice.message,
                    actionLabel = bi(isTrad, "开启授权", "開啟授權"),
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.setOnlineConsent(true, isTrad)
                }
            } else {
                snackbarHostState.showSnackbar(
                    message = notice.message,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    val importPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val type = pendingImportPackType
        pendingImportPackType = null
        if (uri != null && type != null) {
            viewModel.importPack(type, isTrad) {
                context.contentResolver.openInputStream(uri)
            }
        }
    }

    val importFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
                ?: bi(isTrad, "自定义字体", "自定義字體")
            viewModel.importFont(name, isTrad) {
                context.contentResolver.openInputStream(uri)
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportLocalBackup(isTrad) {
                context.contentResolver.openOutputStream(uri)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalBackup(isTrad) {
                context.contentResolver.openInputStream(uri)
            }
        }
    }

    SettingsScreenContent(
        isTrad = isTrad,
        packStates = packStates,
        activePackOp = activePackOp,
        defaultFont = viewModel.defaultFont,
        customFonts = customFonts,
        activeFontId = activeFontId,
        onlineConsent = onlineConsent,
        webDavSettings = webDavSettings,
        backupBusy = backupBusy,
        webDavBusy = webDavBusy,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenLicenses = onOpenLicenses,
        onRequestImportPack = { type ->
            pendingImportPackType = type
            importPackLauncher.launch(arrayOf("*/*"))
        },
        onDownloadPack = { type, url, sha256 ->
            viewModel.downloadPack(type, url, sha256, isTrad)
        },
        onCancelPackDownload = viewModel::cancelPackDownload,
        onRemovePack = { type -> viewModel.removePack(type, isTrad) },
        onRequestImportFont = { importFontLauncher.launch(arrayOf("*/*")) },
        onSelectFont = { id -> viewModel.selectFont(id, isTrad) },
        onDeleteFont = { id -> viewModel.deleteFont(id, isTrad) },
        onExportBackup = {
            val today = LocalDate.now().toString()
            exportBackupLauncher.launch("shiika_backup_$today.json")
        },
        onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
        onWebDavSettingsChange = viewModel::updateWebDavSettings,
        onTestWebDav = { viewModel.testWebDavConnection(isTrad) },
        onUploadWebDav = { viewModel.uploadWebDavBackup(isTrad) },
        onRestoreWebDav = { viewModel.restoreWebDavBackup(isTrad) },
        onOnlineConsentChange = { allowed -> viewModel.setOnlineConsent(allowed, isTrad) },
        screenTitle = screenTitle,
        showFontSection = showFontSection,
        showLicensesRow = showLicensesRow,
        showVersionFooter = showVersionFooter,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreenContent(
    isTrad: Boolean,
    packStates: Map<PackType, PackState>,
    activePackOp: PackOpProgress?,
    defaultFont: FontInfo,
    customFonts: List<FontInfo>,
    activeFontId: String,
    onlineConsent: Boolean,
    webDavSettings: StoredWebDavSettings,
    backupBusy: Boolean,
    webDavBusy: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    onRequestImportPack: (PackType) -> Unit,
    onDownloadPack: (PackType, String, String?) -> Unit,
    onCancelPackDownload: () -> Unit,
    onRemovePack: (PackType) -> Unit,
    onRequestImportFont: () -> Unit,
    onSelectFont: (String) -> Unit,
    onDeleteFont: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onWebDavSettingsChange: ((StoredWebDavSettings) -> StoredWebDavSettings) -> Unit,
    onTestWebDav: () -> Unit,
    onUploadWebDav: () -> Unit,
    onRestoreWebDav: () -> Unit,
    onOnlineConsentChange: (Boolean) -> Unit,
    screenTitle: String? = null,
    showFontSection: Boolean = true,
    showLicensesRow: Boolean = true,
    showVersionFooter: Boolean = true,
) {
    var downloadDialogType by remember { mutableStateOf<PackType?>(null) }
    var removePackDialogType by remember { mutableStateOf<PackType?>(null) }
    var deleteFontTarget by remember { mutableStateOf<FontInfo?>(null) }
    var showPassword by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = screenTitle ?: bi(isTrad, "设置与管理", "設置與管理"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi(isTrad, "返回", "返回"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        ResponsiveContentBox(modifier = Modifier.padding(padding)) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. Offline Packs
                item(key = "section_packs") {
                    SettingsSection(title = bi(isTrad, "离线书库与辞典", "離線書庫與辭典")) {
                        PackRowItem(
                            title = bi(isTrad, "诗词库", "詩詞庫"),
                            state = packStates[PackType.POETRY_FULL],
                            builtInLabel = bi(isTrad, "当前使用内置核心精选库", "當前使用內置核心精選庫"),
                            installedLabel = bi(isTrad, "已安装全量扩展诗库", "已安裝全量擴展詩庫"),
                            progress = activePackOp?.takeIf { it.type == PackType.POETRY_FULL },
                            busyOther = activePackOp != null && activePackOp.type != PackType.POETRY_FULL,
                            isTrad = isTrad,
                            onImport = { onRequestImportPack(PackType.POETRY_FULL) },
                            onDownload = { downloadDialogType = PackType.POETRY_FULL },
                            onCancel = onCancelPackDownload,
                            onRemove = { removePackDialogType = PackType.POETRY_FULL },
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        PackRowItem(
                            title = bi(isTrad, "离线辞典", "離線辭典"),
                            state = packStates[PackType.DICTIONARY],
                            builtInLabel = bi(
                                isTrad,
                                "当前使用内置种子辞典（可导入全量辞典包）",
                                "當前使用內置種子辭典（可導入全量辭典包）",
                            ),
                            installedLabel = bi(isTrad, "已安装完整离线辞典", "已安裝完整離線辭典"),
                            progress = activePackOp?.takeIf { it.type == PackType.DICTIONARY },
                            busyOther = activePackOp != null && activePackOp.type != PackType.DICTIONARY,
                            isTrad = isTrad,
                            onImport = { onRequestImportPack(PackType.DICTIONARY) },
                            onDownload = { downloadDialogType = PackType.DICTIONARY },
                            onCancel = onCancelPackDownload,
                            onRemove = { removePackDialogType = PackType.DICTIONARY },
                        )
                    }
                }

                // 2. Custom Fonts
                if (showFontSection) {
                item(key = "section_fonts") {
                    SettingsSection(title = bi(isTrad, "阅读与界面字体", "閱讀與界面字體")) {
                        val effectiveSelectedId = if (
                            activeFontId == "default" || customFonts.any { it.id == activeFontId }
                        ) {
                            activeFontId
                        } else {
                            "default"
                        }
                        FontRowItem(
                            font = defaultFont,
                            selected = effectiveSelectedId == "default",
                            isTrad = isTrad,
                            onSelect = { onSelectFont("default") },
                            onDelete = null,
                        )
                        customFonts.forEach { font ->
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            FontRowItem(
                                font = font,
                                selected = effectiveSelectedId == font.id,
                                isTrad = isTrad,
                                onSelect = { onSelectFont(font.id) },
                                onDelete = { deleteFontTarget = font },
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRequestImportFont,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(bi(isTrad, "导入本地字体文件", "導入本地字體文件"))
                            }
                            Text(
                                text = bi(
                                    isTrad,
                                    "支持常见字库文件（上限 40 兆字节），切换后原生界面、阅读正文与诗笺同步生效。",
                                    "支持常見字庫文件（上限 40 兆字節），切換後原生界面、閱讀正文與詩箋同步生效。",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )
                        }
                    }
                }
                }

                // 3. Backup & WebDAV
                item(key = "section_backup") {
                    SettingsSection(title = bi(isTrad, "用户数据备份与恢复", "用戶數據備份與恢復")) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = bi(isTrad, "本地文件备份", "本地文件備份"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = bi(
                                    isTrad,
                                    "导出或合并收藏夹、书签、摘抄与批注，不会影响离线诗库。",
                                    "導出或合併收藏夾、書籤、摘抄與批註，不會影響離線詩庫。",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onExportBackup,
                                    enabled = !backupBusy,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Text(bi(isTrad, "导出备份", "導出備份"))
                                }
                                OutlinedButton(
                                    onClick = onImportBackup,
                                    enabled = !backupBusy,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Text(bi(isTrad, "导入恢复", "導入恢復"))
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = bi(isTrad, "远程目录同步", "遠程目錄同步"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (webDavBusy) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Text(
                                text = bi(
                                    isTrad,
                                    "兼容标准网络文件协议（仅限加密地址，凭据仅保存于本机加密区）。",
                                    "兼容標準網絡文件協議（僅限加密地址，憑據僅保存於本機加密區）。",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )

                            OutlinedTextField(
                                value = webDavSettings.baseUrl,
                                onValueChange = { value ->
                                    onWebDavSettingsChange { it.copy(baseUrl = value) }
                                },
                                label = { Text(bi(isTrad, "服务器地址", "服務器地址")) },
                                placeholder = { Text("https://") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = webDavSettings.username,
                                onValueChange = { value ->
                                    onWebDavSettingsChange { it.copy(username = value) }
                                },
                                label = { Text(bi(isTrad, "用户名", "用戶名")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = webDavSettings.password,
                                onValueChange = { value ->
                                    onWebDavSettingsChange { it.copy(password = value) }
                                },
                                label = { Text(bi(isTrad, "密码", "密碼")) },
                                singleLine = true,
                                visualTransformation = if (showPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .widthIn(min = 48.dp)
                                            .clickable { showPassword = !showPassword }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (showPassword) {
                                                bi(isTrad, "隐藏", "隱藏")
                                            } else {
                                                bi(isTrad, "显示", "顯示")
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = webDavSettings.remoteFileName,
                                onValueChange = { value ->
                                    onWebDavSettingsChange { it.copy(remoteFileName = value) }
                                },
                                label = { Text(bi(isTrad, "远程文件名", "遠程文件名")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LightActionButton(
                                    label = bi(isTrad, "测试连接", "測試連接"),
                                    enabled = !webDavBusy,
                                    onClick = onTestWebDav,
                                    modifier = Modifier.weight(1f),
                                )
                                LightActionButton(
                                    label = bi(isTrad, "上传备份", "上傳備份"),
                                    enabled = !webDavBusy,
                                    onClick = onUploadWebDav,
                                    modifier = Modifier.weight(1f),
                                )
                                LightActionButton(
                                    label = bi(isTrad, "拉取恢复", "拉取恢復"),
                                    enabled = !webDavBusy,
                                    onClick = onRestoreWebDav,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 4. Privacy & About / Licenses
                item(key = "section_privacy_about") {
                    SettingsSection(title = bi(isTrad, "隐私与关于", "隱私與關於")) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bi(isTrad, "联网功能授权", "聯網功能授權"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "默认纯离线、零外联。开启后仅影响作者百科简介、扩展包在线下载与远程目录同步，可随时关闭。",
                                        "默認純離線、零外聯。開啟後僅影響作者百科簡介、擴展包在線下載與遠程目錄同步，可隨時關閉。",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = onlineConsent,
                                onCheckedChange = onOnlineConsentChange,
                            )
                        }

                        if (showLicensesRow) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(onClick = onOpenLicenses)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bi(isTrad, "开源与语料许可", "開源與語料許可"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "查看内置许可全文与古籍语料来源说明（纯离线）",
                                        "查看內置許可全文與古籍語料來源說明（純離線）",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ShiikaThemeExtras.colors.subtle,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        }
                    }
                }

                if (showVersionFooter) {
                item(key = "version_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = bi(
                                isTrad,
                                "拾叶 · 离线版本 ${BuildConfig.VERSION_NAME}",
                                "拾葉 · 離線版本 ${BuildConfig.VERSION_NAME}",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ShiikaThemeExtras.colors.subtle,
                        )
                    }
                }
                }
            }
        }
    }

    downloadDialogType?.let { type ->
        DownloadPackDialog(
            packType = type,
            isTrad = isTrad,
            onDismiss = { downloadDialogType = null },
            onConfirm = { url, sha256 ->
                downloadDialogType = null
                onDownloadPack(type, url, sha256)
            },
        )
    }

    removePackDialogType?.let { type ->
        val name = if (type == PackType.POETRY_FULL) {
            bi(isTrad, "全量扩展诗库", "全量擴展詩庫")
        } else {
            bi(isTrad, "完整离线辞典", "完整離線辭典")
        }
        AlertDialog(
            onDismissRequest = { removePackDialogType = null },
            title = { Text(bi(isTrad, "卸载$name", "卸載$name")) },
            text = {
                Text(
                    bi(
                        isTrad,
                        "卸载后将自动回退至内置基础库，不会删除您的收藏、摘抄与批注。",
                        "卸載後將自動回退至內置基礎庫，不會刪除您的收藏、摘抄與批註。",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removePackDialogType = null
                        onRemovePack(type)
                    },
                ) {
                    Text(
                        text = bi(isTrad, "确认卸载", "確認卸載"),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { removePackDialogType = null }) {
                    Text(bi(isTrad, "取消", "取消"))
                }
            },
        )
    }

    deleteFontTarget?.let { font ->
        AlertDialog(
            onDismissRequest = { deleteFontTarget = null },
            title = { Text(bi(isTrad, "删除自定义字体", "刪除自定義字體")) },
            text = {
                Text(
                    bi(
                        isTrad,
                        "确定删除「${font.displayName}」？若为当前生效字体，将自动回退至霞鹜文楷。",
                        "確定刪除「${font.displayName}」？若為當前生效字體，將自動回退至霞鶩文楷。",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteFontTarget = null
                        onDeleteFont(font.id)
                    },
                ) {
                    Text(
                        text = bi(isTrad, "删除", "刪除"),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteFontTarget = null }) {
                    Text(bi(isTrad, "取消", "取消"))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun PackRowItem(
    title: String,
    state: PackState?,
    builtInLabel: String,
    installedLabel: String,
    progress: PackOpProgress?,
    busyOther: Boolean,
    isTrad: Boolean,
    onImport: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val installed = state?.installed == true
    val sizeText = if (state != null && state.installed && state.sizeBytes > 0L) {
        formatBytesZh(state.sizeBytes, isTrad)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (installed) installedLabel else builtInLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sizeText != null) {
                Text(
                    text = sizeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = ShiikaThemeExtras.colors.subtle,
                )
            }
        }

        if (progress != null) {
            val total = progress.totalBytes
            if (total != null && total > 0L) {
                LinearProgressIndicator(
                    progress = { (progress.bytesDownloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = if (progress.isDownload) {
                        bi(
                            isTrad,
                            "下载中：${formatBytesZh(progress.bytesDownloaded, isTrad)} / ${formatBytesZh(total, isTrad)}",
                            "下載中：${formatBytesZh(progress.bytesDownloaded, isTrad)} / ${formatBytesZh(total, isTrad)}",
                        )
                    } else {
                        bi(isTrad, "正在校验并导入…", "正在校驗並導入…")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = if (progress.isDownload) {
                        bi(
                            isTrad,
                            "下载中：${formatBytesZh(progress.bytesDownloaded, isTrad)}",
                            "下載中：${formatBytesZh(progress.bytesDownloaded, isTrad)}",
                        )
                    } else {
                        bi(isTrad, "正在校验并导入…", "正在校驗並導入…")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
            }
            if (progress.isDownload) {
                LightActionButton(
                    label = bi(isTrad, "取消下载", "取消下載"),
                    enabled = true,
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LightActionButton(
                    label = bi(isTrad, "本地导入", "本地導入"),
                    enabled = !busyOther,
                    onClick = onImport,
                    modifier = Modifier.weight(1f),
                )
                LightActionButton(
                    label = bi(isTrad, "在线下载", "在線下載"),
                    enabled = !busyOther,
                    onClick = onDownload,
                    modifier = Modifier.weight(1f),
                )
                if (installed) {
                    LightActionButton(
                        label = bi(isTrad, "卸载回退", "卸載回退"),
                        enabled = !busyOther,
                        onClick = onRemove,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FontRowItem(
    font: FontInfo,
    selected: Boolean,
    isTrad: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onSelect)
            .padding(start = 16.dp, end = if (onDelete != null) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(
                    width = if (selected) 4.5.dp else 1.2.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    shape = CircleShape,
                ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = font.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildString {
                if (font.builtIn) {
                    append(bi(isTrad, "内置默认", "內置默認"))
                } else {
                    append(bi(isTrad, "已导入", "已導入"))
                }
                if (font.sizeBytes > 0L) {
                    append(" · ")
                    append(formatBytesZh(font.sizeBytes, isTrad))
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = ShiikaThemeExtras.colors.subtle,
            )
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics {
                    contentDescription = bi(isTrad, "删除字体${font.displayName}", "刪除字體${font.displayName}")
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LightActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DownloadPackDialog(
    packType: PackType,
    isTrad: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (url: String, sha256: String?) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var sha256 by remember { mutableStateOf("") }
    val title = if (packType == PackType.POETRY_FULL) {
        bi(isTrad, "在线下载全量诗库", "在線下載全量詩庫")
    } else {
        bi(isTrad, "在线下载完整辞典", "在線下載完整辭典")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(bi(isTrad, "下载地址", "下載地址")) },
                    placeholder = { Text("https://") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sha256,
                    onValueChange = { sha256 = it },
                    label = { Text(bi(isTrad, "校验码（可选）", "校驗碼（可選）")) },
                    placeholder = { Text(bi(isTrad, "64 位摘要值", "64 位摘要值")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = bi(
                        isTrad,
                        "下载前会校验数据库结构；若填写校验码则严格比对一致性。",
                        "下載前會校驗數據庫結構；若填寫校驗碼則嚴格比對一致性。",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(url, sha256) },
                enabled = url.isNotBlank(),
            ) {
                Text(bi(isTrad, "开始下载", "開始下載"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bi(isTrad, "取消", "取消"))
            }
        },
    )
}

private fun formatBytesZh(bytes: Long, isTrad: Boolean): String {
    val mb = bytes / (1024.0 * 1024.0)
    if (mb >= 1.0) {
        return String.format(Locale.CHINA, "%.1f 兆字节", mb).let {
            if (isTrad) it.replace("字节", "字節") else it
        }
    }
    val kb = (bytes / 1024.0).coerceAtLeast(1.0)
    return String.format(Locale.CHINA, "%.0f 千字节", kb).let {
        if (isTrad) it.replace("字节", "字節") else it
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}.getOrNull()
