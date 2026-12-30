package me.yuuhi39.shiika.ui.settings

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LicenseDocument(
    val id: String,
    val titleSimp: String,
    val titleTrad: String,
    val licenseTypeSimp: String,
    val licenseTypeTrad: String,
    val summarySimp: String,
    val summaryTrad: String,
    val fullText: String,
)

object LicensesRepository {
    suspend fun loadAll(context: Context): List<LicenseDocument> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        listOf(
            LicenseDocument(
                id = "chinese-poetry",
                titleSimp = "中华古诗词数据库精选",
                titleTrad = "中華古詩詞數據庫精選",
                licenseTypeSimp = "MIT 许可",
                licenseTypeTrad = "MIT 許可",
                summarySimp = "固定提交精选诗经、楚辞、唐诗三百首、花间集、南唐二主词与宋词三百首，仅含古典原作与必要书目信息，不含现代注译赏析。",
                summaryTrad = "固定提交精選詩經、楚辭、唐詩三百首、花間集、南唐二主詞與宋詞三百首，僅含古典原作與必要書目信息，不含現代注譯賞析。",
                fullText = readClasspath("shiika/CHINESE-POETRY-LICENSE.txt"),
            ),
            LicenseDocument(
                id = "opencc",
                titleSimp = "OpenCC 简繁字表",
                titleTrad = "OpenCC 簡繁字表",
                licenseTypeSimp = "Apache 2.0 许可",
                licenseTypeTrad = "Apache 2.0 許可",
                summarySimp = "APK 内置 TSCharacters.txt 供离线检索简繁归一使用，字表内容未作改动。",
                summaryTrad = "APK 內置 TSCharacters.txt 供離線檢索簡繁歸一使用，字表內容未作改動。",
                fullText = readClasspath("shiika/OPENCC-LICENSE.txt"),
            ),
            LicenseDocument(
                id = "lxgw-wenkai",
                titleSimp = "霞鹜文楷（v1.530）",
                titleTrad = "霞鶩文楷（v1.530）",
                licenseTypeSimp = "SIL OFL 1.1 开源字体许可",
                licenseTypeTrad = "SIL OFL 1.1 開源字體許可",
                summarySimp = "应用默认内置字体，由原生界面与阅读正文共享加载，字形未经修改。",
                summaryTrad = "應用默認內置字體，由原生界面與閱讀正文共享加載，字形未經修改。",
                fullText = readAsset(app, "licenses/LXGW-WENKAI-OFL.txt"),
            ),
            LicenseDocument(
                id = "cipai-mit",
                titleSimp = "词谱结构参考（chinese_word_rhyme）",
                titleTrad = "詞譜結構參考（chinese_word_rhyme）",
                licenseTypeSimp = "MIT 许可",
                licenseTypeTrad = "MIT 許可",
                summarySimp = "配合清代王奕清等奉敕编《御定词谱》（公有领域）整理高频词牌分阕、句中读与韵脚记号，未收录现代解说及例词正文。",
                summaryTrad = "配合清代王奕清等奉敕編《御定詞譜》（公有領域）整理高頻詞牌分闋、句中讀與韻腳記號，未收錄現代解說及例詞正文。",
                fullText = readClasspath("prosody/CHINESE-WORD-RHYME-LICENSE.txt"),
            ),
            LicenseDocument(
                id = "unicode",
                titleSimp = "Unicode Unihan 读音数据",
                titleTrad = "Unicode Unihan 讀音數據",
                licenseTypeSimp = "Unicode License V3",
                licenseTypeTrad = "Unicode License V3",
                summarySimp = "依据 Unicode 17.0.0 Unihan_Readings.txt 普通话注音生成中华新韵十四韵字表，未转录任何现代韵书正文。",
                summaryTrad = "依據 Unicode 17.0.0 Unihan_Readings.txt 普通話注音生成中華新韻十四韻字表，未轉錄任何現代韻書正文。",
                fullText = readClasspath("prosody/UNICODE-LICENSE.txt"),
            ),
        )
    }

    private fun readClasspath(path: String): String = runCatching {
        LicensesRepository::class.java.classLoader?.getResourceAsStream(path)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?.trim()
            .orEmpty()
    }.getOrDefault("")

    private fun readAsset(context: Context, path: String): String = runCatching {
        context.assets.open(path)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
            .trim()
    }.getOrDefault("")
}
