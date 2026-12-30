package me.yuuhi39.shiika.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlin.math.roundToInt
import me.yuuhi39.shiika.BuildConfig
import me.yuuhi39.shiika.data.AppUpdateResult
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.readerThemeLabel
import me.yuuhi39.shiika.ui.common.writingModeLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun ProfileScreen(
    isTrad: Boolean,
    onOpenCollections: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenDataPacks: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val counts by viewModel.summaryCounts.collectAsState()
    val packStates by viewModel.packStates.collectAsState()
    val globalAppearance by viewModel.globalAppearance.collectAsState()
    val checkingUpdate by viewModel.checkingUpdate.collectAsState()
    val updateAvailable by viewModel.updateAvailable.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val activeFontName = remember(globalAppearance.fontId, isTrad) {
        viewModel.resolveFontDisplayName(globalAppearance.fontId, isTrad)
    }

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

    Box(modifier = Modifier.fillMaxSize()) {
        ProfileScreenContent(
            isTrad = isTrad,
            counts = counts,
            packStates = packStates,
            appearance = globalAppearance,
            activeFontName = activeFontName,
            versionName = BuildConfig.VERSION_NAME,
            checkingUpdate = checkingUpdate,
            onOpenCollections = onOpenCollections,
            onOpenPreferences = onOpenPreferences,
            onOpenDataPacks = onOpenDataPacks,
            onCheckUpdate = { viewModel.checkForUpdate(BuildConfig.VERSION_NAME, isTrad) },
            onOpenAbout = onOpenAbout,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }

    updateAvailable?.let { update ->
        UpdateAvailableDialog(
            update = update,
            isTrad = isTrad,
            onDismiss = viewModel::dismissUpdateDialog,
            onOpenUrl = { url -> openExternalUrl(context, url) },
        )
    }
}

@Composable
internal fun ProfileScreenContent(
    isTrad: Boolean,
    counts: ProfileSummaryCounts,
    packStates: Map<PackType, PackState>,
    appearance: GlobalAppearance,
    activeFontName: String,
    versionName: String,
    checkingUpdate: Boolean,
    onOpenCollections: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenDataPacks: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    ResponsiveContentBox {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Account reservation card
            item(key = "account_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .border(
                                        width = 0.9.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(4.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "客",
                                    fontFamily = ShiikaThemeExtras.wenKai,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = bi(isTrad, "本地访客", "本地訪客"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(isTrad, "数据仅存本机", "數據僅存本機"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = bi(isTrad, "账号同步（预留）", "賬號同步（預留）"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShiikaThemeExtras.colors.subtle,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            SummaryStat(
                                value = counts.folderCount.toString(),
                                label = bi(isTrad, "收藏夹", "收藏夾"),
                            )
                            SummaryStat(
                                value = counts.excerptCount.toString(),
                                label = bi(isTrad, "摘抄", "摘抄"),
                            )
                            SummaryStat(
                                value = counts.creationCount.toString(),
                                label = bi(isTrad, "随笔", "隨筆"),
                            )
                        }
                    }
                }
            }

            // 2. Main entries
            item(key = "main_entries") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileNavRow(
                            title = bi(isTrad, "我的收藏", "我的收藏"),
                            subtitle = bi(
                                isTrad,
                                "管理 ${counts.folderCount} 个收藏夹与书签分组",
                                "管理 ${counts.folderCount} 個收藏夾與書籤分組",
                            ),
                            onClick = onOpenCollections,
                        )
                        RowDivider()
                        val prefSummary = listOf(
                            readerThemeLabel(appearance.readerTheme, isTrad),
                            writingModeLabel(appearance.writingMode, isTrad),
                            bi(
                                isTrad,
                                "${appearance.fontSizeSp.roundToInt()} 号",
                                "${appearance.fontSizeSp.roundToInt()} 號",
                            ),
                            activeFontName,
                        ).joinToString(" · ")
                        ProfileNavRow(
                            title = bi(isTrad, "偏好管理", "偏好管理"),
                            subtitle = prefSummary,
                            onClick = onOpenPreferences,
                        )
                        RowDivider()
                        val dictInstalled = packStates[PackType.DICTIONARY]?.installed == true
                        val poetryInstalled = packStates[PackType.POETRY_FULL]?.installed == true
                        val packSummary = buildList {
                            add(
                                if (poetryInstalled) {
                                    bi(isTrad, "全量诗库", "全量詩庫")
                                } else {
                                    bi(isTrad, "精选诗库", "精選詩庫")
                                },
                            )
                            add(
                                if (dictInstalled) {
                                    bi(isTrad, "全量辞典", "全量辭典")
                                } else {
                                    bi(isTrad, "种子辞典", "種子辭典")
                                },
                            )
                        }.joinToString(" · ") + bi(isTrad, " · 备份与同步", " · 備份與同步")
                        ProfileNavRow(
                            title = bi(isTrad, "词库与数据", "詞庫與數據"),
                            subtitle = packSummary,
                            onClick = onOpenDataPacks,
                        )
                    }
                }
            }

            // 3. Update & About
            item(key = "app_entries") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileNavRow(
                            title = bi(isTrad, "检查更新", "檢查更新"),
                            subtitle = bi(
                                isTrad,
                                "当前版本 $versionName · 仅手动点击时联网",
                                "當前版本 $versionName · 僅手動點擊時聯網",
                            ),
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
                        RowDivider()
                        ProfileNavRow(
                            title = bi(isTrad, "关于拾叶", "關於拾葉"),
                            subtitle = bi(
                                isTrad,
                                "版本信息、开源与语料许可、仓库地址",
                                "版本信息、開源與語料許可、倉庫地址",
                            ),
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ShiikaThemeExtras.colors.subtle,
        )
    }
}

@Composable
private fun ProfileNavRow(
    title: String,
    subtitle: String,
    trailing: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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

@Composable
private fun RowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
fun UpdateAvailableDialog(
    update: AppUpdateResult.UpdateAvailable,
    isTrad: Boolean,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val downloadUrl = update.apkDownloadUrl ?: update.releaseUrl
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                text = bi(
                    isTrad,
                    "发现新版本 ${update.latestTag}",
                    "發現新版本 ${update.latestTag}",
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (update.releaseNotes.isNotBlank()) {
                    Text(
                        text = update.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Text(
                        text = bi(
                            isTrad,
                            "可前往发布页面查看详情并下载新版本安装包。",
                            "可前往發布頁面查看詳情並下載新版本安裝包。",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        dismissButton = {
            Row {
                if (update.apkDownloadUrl != null && update.apkDownloadUrl != update.releaseUrl) {
                    TextButton(onClick = { onOpenUrl(update.releaseUrl) }) {
                        Text(
                            text = bi(isTrad, "发布页", "發布頁"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = bi(isTrad, "稍后", "稍後"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onOpenUrl(downloadUrl)
                },
            ) {
                Text(
                    text = bi(isTrad, "前往下载", "前往下載"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
    )
}

internal fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }
}
