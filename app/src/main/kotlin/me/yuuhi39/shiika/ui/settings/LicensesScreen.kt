package me.yuuhi39.shiika.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var documents by remember { mutableStateOf<List<LicenseDocument>?>(null) }
    LaunchedEffect(Unit) {
        documents = LicensesRepository.loadAll(context)
    }
    LicensesScreenContent(
        isTrad = isTrad,
        documents = documents,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LicensesScreenContent(
    isTrad: Boolean,
    documents: List<LicenseDocument>?,
    onBack: () -> Unit,
) {
    var expandedIds by remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = bi(isTrad, "开源与语料许可", "開源與語料許可"),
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
            if (documents == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "corpus_notice") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = bi(isTrad, "语料与韵书来源声明", "語料與韻書來源聲明"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "拾叶内置古典诗文、近代公有领域诗选（按作者逝年严格筛选至 1955 年前）、拾叶精校样本、清代《御定词谱》、古代《平水韵》及戈载《词林正韵》，均为公有领域底本或经开源许可整理。应用不内置第三方现代注释、译文或赏析。",
                                        "拾葉內置古典詩文、近代公有領域詩選（按作者逝年嚴格篩選至 1955 年前）、拾葉精校樣本、清代《御定詞譜》、古代《平水韻》及戈載《詞林正韻》，均為公有領域底本或經開源許可整理。應用不內置第三方現代註釋、譯文或賞析。",
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "本页全部许可文本均已随安装包离线内置，阅览不产生任何网络请求。",
                                        "本頁全部許可文本均已隨安裝包離線內置，閱覽不產生任何網絡請求。",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ShiikaThemeExtras.colors.subtle,
                                )
                            }
                        }
                    }

                    items(documents, key = { it.id }) { doc ->
                        val expanded = doc.id in expandedIds
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            expandedIds = if (expanded) {
                                                expandedIds - doc.id
                                            } else {
                                                expandedIds + doc.id
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = bi(isTrad, doc.titleSimp, doc.titleTrad),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (expanded) {
                                                bi(isTrad, "收起", "收起")
                                            } else {
                                                bi(isTrad, "查看全文", "查看全文")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (expanded) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(start = 12.dp),
                                        )
                                    }
                                    Text(
                                        text = bi(isTrad, doc.licenseTypeSimp, doc.licenseTypeTrad),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ShiikaThemeExtras.colors.subtle,
                                    )
                                    Text(
                                        text = bi(isTrad, doc.summarySimp, doc.summaryTrad),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                        Text(
                                            text = doc.fullText.ifBlank {
                                                bi(isTrad, "未能读取许可全文", "未能讀取許可全文")
                                            },
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "runtime_deps") {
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
                                    text = bi(isTrad, "运行时基础组件", "運行時基礎組件"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "本应用基于 Kotlin 标准库、AndroidX（Compose、Navigation、Room、Paging、DataStore、WebKit）、Dagger Hilt 与 SQLite 构建，遵循对应上游开源许可。种子辞典仅含少量公开示例词条用于界面演示与离线回退。",
                                        "本應用基於 Kotlin 標準庫、AndroidX（Compose、Navigation、Room、Paging、DataStore、WebKit）、Dagger Hilt 與 SQLite 構建，遵循對應上游開源許可。種子辭典僅含少量公開示例詞條用於界面演示與離線回退。",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
