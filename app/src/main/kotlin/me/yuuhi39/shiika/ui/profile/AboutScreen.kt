package me.yuuhi39.shiika.ui.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import me.yuuhi39.shiika.BuildConfig
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

private const val REPOSITORY_URL = "https://github.com/takanashiyuuhi39/Shiika"

@Composable
fun AboutScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val checkingUpdate by viewModel.checkingUpdate.collectAsState()
    val updateAvailable by viewModel.updateAvailable.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, isTrad) {
        viewModel.notices.collect { notice ->
            if (notice.needsConsent) {
                val res = snackbarHostState.showSnackbar(
                    message = notice.message,
                    actionLabel = bi(isTrad, "开启授权", "開啟授權"),
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.enableOnlineConsent(isTrad)
                }
            } else {
                snackbarHostState.showSnackbar(
                    message = notice.message,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    AboutScreenContent(
        isTrad = isTrad,
        versionName = BuildConfig.VERSION_NAME,
        checkingUpdate = checkingUpdate,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenLicenses = onOpenLicenses,
        onCheckUpdate = { viewModel.checkForUpdate(BuildConfig.VERSION_NAME, isTrad) },
        onOpenRepository = { openExternalUrl(context, REPOSITORY_URL) },
    )

    updateAvailable?.let { update ->
        UpdateAvailableDialog(
            update = update,
            isTrad = isTrad,
            onDismiss = viewModel::dismissUpdateDialog,
            onOpenUrl = { url -> openExternalUrl(context, url) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AboutScreenContent(
    isTrad: Boolean,
    versionName: String,
    checkingUpdate: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenRepository: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = bi(isTrad, "关于拾叶", "關於拾葉"),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi(isTrad, "返回", "返回"),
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "emblem") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(4.dp),
                                )
                                .padding(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .border(
                                        width = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(2.dp),
                                    )
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "拾葉",
                                    fontFamily = ShiikaThemeExtras.wenKai,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = bi(isTrad, "当前版本 $versionName", "當前版本 $versionName"),
                            style = MaterialTheme.typography.bodySmall,
                            color = ShiikaThemeExtras.colors.subtle,
                        )
                    }
                }

                item(key = "intro") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = bi(isTrad, "素纸文楷，离线静读", "素紙文楷，離線靜讀"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = bi(
                                    isTrad,
                                    "拾叶是一款面向中文古典诗词的纯离线阅读与写作应用。支持横排与竖排阅读、平仄与韵脚独立标注、多维辞典查检、摘抄批注与随笔创作，默认零外联。",
                                    "拾葉是一款面向中文古典詩詞的純離線閱讀與寫作應用。支持橫排與直排閱讀、平仄與韻腳獨立標註、多維辭典查檢、摘抄批註與隨筆創作，默認零外聯。",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item(key = "links") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AboutRow(
                                title = bi(isTrad, "检查更新", "檢查更新"),
                                subtitle = bi(isTrad, "仅在手动点击时联网查询新版本", "僅在手動點擊時聯網查詢新版本"),
                                trailing = {
                                    if (checkingUpdate) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = onCheckUpdate,
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            AboutRow(
                                title = bi(isTrad, "开源与语料许可", "開源與語料許可"),
                                subtitle = bi(isTrad, "离线查看内置许可全文与语料声明", "離線查看內置許可全文與語料聲明"),
                                onClick = onOpenLicenses,
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            AboutRow(
                                title = bi(isTrad, "开源仓库", "開源倉庫"),
                                subtitle = REPOSITORY_URL,
                                onClick = onOpenRepository,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(
    title: String,
    subtitle: String,
    trailing: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
