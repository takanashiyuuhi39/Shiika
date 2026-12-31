package me.yuuhi39.shiika.ui.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import me.yuuhi39.shiika.data.CreationKind
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.data.PatternSource
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.data.isDefaultFolderId
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.prosody.Tone
import me.yuuhi39.shiika.prosody.Violation
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.WritingMode

fun bi(isTrad: Boolean, simp: String, trad: String): String = if (isTrad) trad else simp

private val TRADITIONAL_PHRASE_OVERRIDES: List<Pair<String, String>> = listOf(
    // Bibliography / editions
    "自动归并异本" to "自動歸併異本",
    "归并" to "歸併",
    "合并" to "合併",
    "兼并" to "兼併",
    "御定全唐诗" to "御定全唐詩",
    "全唐诗异本" to "全唐詩異本",
    "全唐诗" to "全唐詩",
    "全宋词异本" to "全宋詞異本",
    "全宋词" to "全宋詞",
    "全宋诗" to "全宋詩",
    "唐诗三百首" to "唐詩三百首",
    "宋词三百首" to "宋詞三百首",
    "唐诗纪事" to "唐詩紀事",
    "宋诗纪事" to "宋詩紀事",
    "纪事" to "紀事",
    "东坡词" to "東坡詞",
    "漱玉词" to "漱玉詞",
    "稼轩词" to "稼軒詞",
    "白石道人歌曲" to "白石道人歌曲",
    "词苑丛谈" to "詞苑叢談",
    "沧浪诗话" to "滄浪詩話",
    "六一诗话" to "六一詩話",
    "本事诗" to "本事詩",
    "贵耳集" to "貴耳集",
    "毛诗序" to "毛詩序",
    "维基文库" to "維基文庫",
    "四库全书" to "四庫全書",
    "文渊阁" to "文淵閣",
    "校勘记" to "校勘記",
    "异文校记" to "異文校記",
    "校记" to "校記",
    "札记" to "札記",
    "笔记" to "筆記",
    "异本" to "異本",
    "别本" to "別本",
    "诸本" to "諸本",
    "旧本" to "舊本",
    "汇编" to "彙編",
    "词汇" to "詞彙",
    "字汇" to "字彙",
    "丛谈" to "叢談",
    "丛书" to "叢書",
    "丛刊" to "叢刊",
    "诗话" to "詩話",
    "词话" to "詞話",
    "艺文志" to "藝文志",
    "墓志" to "墓誌",
    "杂志" to "雜誌",
    // Commentary 注 -> 註 & quotation 云 -> 云
    "历代评注" to "歷代評註",
    "评注" to "評註",
    "题注" to "題註",
    "校注" to "校註",
    "集注" to "集註",
    "笺注" to "箋註",
    "原注" to "原註",
    "自注" to "自註",
    "小注" to "小註",
    "夹注" to "夾註",
    "补注" to "補註",
    "编注" to "編註",
    "译注" to "譯註",
    "注释" to "註釋",
    "注云" to "註云",
    "註云" to "註云",
    "一云" to "一云",
    "或云" to "或云",
    "又云" to "又云",
    "自云" to "自云",
    "题云" to "題云",
    "題云" to "題云",
    "诗云" to "詩云",
    "詩云" to "詩云",
    "按云" to "按云",
    // Common 1-to-many classical traps & author names
    "历代" to "歷代",
    "来历" to "來歷",
    "经历" to "經歷",
    "历法" to "曆法",
    "日历" to "日曆",
    "旧历" to "舊曆",
    "农历" to "農曆",
    "系年" to "繫年",
    "系辞" to "繫辭",
    "余词" to "餘詞",
    "余雪" to "餘雪",
    "其余" to "其餘",
    "余韵" to "餘韻",
    "余音" to "餘音",
    "有余" to "有餘",
    "所余" to "所餘",
    "白发" to "白髮",
    "华发" to "華髮",
    "霜发" to "霜髮",
    "鬓发" to "鬢髮",
    "短发" to "短髮",
    "长发" to "長髮",
    "散发" to "散髮",
    "垂发" to "垂髮",
    "青发" to "青髮",
    "须发" to "鬚髮",
    "皇后" to "皇后",
    "太后" to "太后",
    "王后" to "王后",
    "后妃" to "后妃",
    "后土" to "后土",
    "后主" to "後主",
    "后世" to "後世",
    "后来" to "後來",
    "以后" to "以後",
    "前后" to "前後",
    "重复" to "重複",
    "复杂" to "複雜",
    "繁复" to "繁複",
    "反复" to "反覆",
    "复归" to "復歸",
    "回复" to "回復",
    "歌曲" to "歌曲",
    "散曲" to "散曲",
    "词曲" to "詞曲",
    "乐曲" to "樂曲",
    "曲牌" to "曲牌",
    "一曲" to "一曲",
    "七弦" to "七絃",
    "松柏" to "松柏",
    "青松" to "青松",
    "苍松" to "蒼松",
    "孤松" to "孤松",
    "松风" to "松風",
    "山谷" to "山谷",
    "溪谷" to "溪谷",
    "幽谷" to "幽谷",
    "五谷" to "五穀",
    "苏轼" to "蘇軾",
    "辛弃疾" to "辛棄疾",
    "欧阳修" to "歐陽修",
    "歐陽修" to "歐陽修",
    "厉鹗" to "厲鶚",
    "计有功" to "計有功",
    "张端义" to "張端義",
    "严羽" to "嚴羽",
    "陆游" to "陸游",
    "陸游" to "陸游",
    "范仲淹" to "范仲淹",
    "范成大" to "范成大",
    "钟嵘" to "鍾嶸",
    "锺嵘" to "鍾嶸",
    "钟繇" to "鍾繇",
    "徐釚" to "徐釚",
    "孟棨" to "孟棨",
    "姜夔" to "姜夔",
    "彭定求" to "彭定求",
)

private val PHRASE_OVERRIDES_BY_FIRST_CHAR: Map<Char, List<Pair<String, String>>> =
    TRADITIONAL_PHRASE_OVERRIDES
        .groupBy { it.first[0] }
        .mapValues { (_, entries) -> entries.sortedByDescending { it.first.length } }

// OpenCC s2t first-choice readings. A Char would split supplementary ideographs.
private object TraditionalCharacters {
    val readings: Map<Int, Int> by lazy {
        val input = checkNotNull(javaClass.getResourceAsStream("/s2t_chars.tsv"))
        input.bufferedReader().useLines { lines ->
            lines.associate { line ->
                line.codePointAt(0) to line.codePointAt(line.indexOf('\t') + 1)
            }
        }
    }
}

fun toTraditionalIfNeeded(text: String, isTrad: Boolean): String {
    if (!isTrad || text.isEmpty()) return text
    val out = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        val phrase = PHRASE_OVERRIDES_BY_FIRST_CHAR[text[index]]
            ?.firstOrNull { text.startsWith(it.first, startIndex = index) }
        if (phrase != null) {
            out.append(phrase.second)
            index += phrase.first.length
        } else {
            val codePoint = text.codePointAt(index)
            out.appendCodePoint(TraditionalCharacters.readings[codePoint] ?: codePoint)
            index += Character.charCount(codePoint)
        }
    }
    return out.toString()
}

fun formCategoryLabel(category: FormCategory, isTrad: Boolean): String = when (category) {
    FormCategory.SHI -> bi(isTrad, "诗", "詩")
    FormCategory.CI -> bi(isTrad, "词", "詞")
    FormCategory.QU -> bi(isTrad, "曲", "曲")
    FormCategory.FU -> bi(isTrad, "赋", "賦")
    FormCategory.MODERN -> bi(isTrad, "现代诗", "現代詩")
}

fun formCategoryDescription(category: FormCategory, isTrad: Boolean): String = when (category) {
    FormCategory.SHI -> bi(isTrad, "古体诗、乐府与近体格律诗", "古體詩、樂府與近體格律詩")
    FormCategory.CI -> bi(isTrad, "唐宋长短句与名家词调", "唐宋長短句與名家詞調")
    FormCategory.QU -> bi(isTrad, "元明散曲小令、套数与杂剧唱词", "元明散曲小令、套數與雜劇唱詞")
    FormCategory.FU -> bi(isTrad, "辞赋与骚体篇章", "辭賦與騷體篇章")
    FormCategory.MODERN -> bi(isTrad, "近代与民国公有领域新诗", "近代與民國公有領域新詩")
}

fun subgenreLabel(subgenre: String, isTrad: Boolean): String = when (subgenre) {
    "WUJUE" -> bi(isTrad, "五言绝句", "五言絕句")
    "QIJUE" -> bi(isTrad, "七言绝句", "七言絕句")
    "WULV" -> bi(isTrad, "五言律诗", "五言律詩")
    "QILV" -> bi(isTrad, "七言律诗", "七言律詩")
    "YUEFU" -> bi(isTrad, "乐府", "樂府")
    "GUTI" -> bi(isTrad, "古体", "古體")
    "SAOTI" -> bi(isTrad, "骚体", "騷體")
    "CI" -> bi(isTrad, "词", "詞")
    "XIAOLING" -> bi(isTrad, "小令", "小令")
    "TAOSHU" -> bi(isTrad, "套数", "套數")
    "ZAJU" -> bi(isTrad, "杂剧", "雜劇")
    else -> ""
}

fun aliasTypeLabel(rawType: String, isTrad: Boolean): String = when (rawType.trim().uppercase()) {
    "COURTESY", "ZI", "字" -> bi(isTrad, "字", "字")
    "ART_NAME", "HAO", "号", "號" -> bi(isTrad, "号", "號")
    "PEN_NAME", "笔名", "筆名" -> bi(isTrad, "笔名", "筆名")
    "REAL_NAME", "ORIGINAL_NAME", "本名" -> bi(isTrad, "本名", "本名")
    "POSTHUMOUS", "谥号", "諡號" -> bi(isTrad, "谥号", "諡號")
    else -> if (rawType.any { it in 'A'..'Z' || it in 'a'..'z' }) {
        bi(isTrad, "别名", "別名")
    } else rawType
}

fun scopeLabel(scope: Scope, isTrad: Boolean): String = when (scope) {
    Scope.ALL -> bi(isTrad, "全部", "全部")
    Scope.TITLE_ONLY -> bi(isTrad, "诗题", "詩題")
    Scope.CONTENT_ONLY -> bi(isTrad, "正文", "正文")
    Scope.COLLECTION -> bi(isTrad, "作品集", "作品集")
}

fun patternSourceLabel(source: PatternSource, isTrad: Boolean): String = when (source) {
    PatternSource.QINDING -> bi(isTrad, "钦定词谱", "欽定詞譜")
    PatternSource.LONGPU -> bi(isTrad, "龙榆生谱", "龍榆生譜")
}

fun writingModeLabel(mode: WritingMode, isTrad: Boolean): String = when (mode) {
    WritingMode.HORIZONTAL_TB -> bi(isTrad, "横排", "橫排")
    WritingMode.VERTICAL_RL -> bi(isTrad, "竖排", "直排")
}

fun readerThemeLabel(theme: ReaderTheme, isTrad: Boolean): String = when (theme) {
    ReaderTheme.FOLLOW_SYSTEM -> bi(isTrad, "跟随系统", "跟隨系統")
    ReaderTheme.XUAN_PAPER -> bi(isTrad, "素白宣", "素白宣")
    ReaderTheme.EYE_CARE -> bi(isTrad, "浅竹青", "淺竹青")
    ReaderTheme.DARK -> bi(isTrad, "静夜墨", "靜夜墨")
}

fun rhymeSystemLabel(system: RhymeSystem, isTrad: Boolean): String = when (system) {
    RhymeSystem.PINGSHUI -> bi(isTrad, "平水韵", "平水韻")
    RhymeSystem.CILIN -> bi(isTrad, "词林正韵", "詞林正韻")
    RhymeSystem.ZHONGHUA -> bi(isTrad, "中华通韵", "中華通韻")
}

fun creationKindLabel(kind: CreationKind, isTrad: Boolean): String = when (kind) {
    CreationKind.POEM -> bi(isTrad, "诗歌", "詩歌")
    CreationKind.ESSAY -> bi(isTrad, "小作文", "小作文")
}

fun toneLabel(tone: Tone, isTrad: Boolean): String = when (tone) {
    Tone.PING -> bi(isTrad, "平声", "平聲")
    Tone.ZE -> bi(isTrad, "仄声", "仄聲")
    Tone.BOTH -> bi(isTrad, "平仄两读", "平仄兩讀")
    Tone.UNKNOWN -> bi(isTrad, "未收", "未收")
}

fun violationLabel(violation: Violation, isTrad: Boolean): String = when (violation) {
    Violation.TONE -> bi(isTrad, "出律", "出律")
    Violation.RHYME -> bi(isTrad, "出韵", "出韻")
    Violation.LONE_PING -> bi(isTrad, "孤平", "孤平")
    Violation.TRIPLE_PING -> bi(isTrad, "三平调", "三平調")
}

fun formatYearRange(birth: Int?, death: Int?): String? {
    if (birth == null && death == null) return null
    val b = birth?.toString() ?: "?"
    val d = death?.toString() ?: "?"
    return "$b – $d"
}

fun folderTypeLabel(type: FolderType, isTrad: Boolean): String = when (type) {
    FolderType.POEM -> bi(isTrad, "诗文", "詩文")
    FolderType.AUTHOR -> bi(isTrad, "作者", "作者")
    FolderType.MIXED -> bi(isTrad, "综合", "綜合")
}

fun folderDisplayName(folder: Folder, isTrad: Boolean): String =
    if (isDefaultFolderId(folder.id) && folder.name == "默认收藏夹") {
        bi(isTrad, "默认收藏夹", "預設收藏夾")
    } else {
        folder.name
    }

private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

fun formatDate(epochMs: Long): String = Instant.ofEpochMilli(epochMs)
    .atZone(ZoneId.systemDefault())
    .toLocalDate()
    .format(DATE_FORMATTER)
