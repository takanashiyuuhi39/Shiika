package me.yuuhi39.shiika.ui.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.data.PatternSource
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.WritingMode

fun bi(isTrad: Boolean, simp: String, trad: String): String = if (isTrad) trad else simp

fun formCategoryLabel(category: FormCategory, isTrad: Boolean): String = when (category) {
    FormCategory.SHI -> bi(isTrad, "诗", "詩")
    FormCategory.CI -> bi(isTrad, "词", "詞")
    FormCategory.QU -> bi(isTrad, "曲", "曲")
    FormCategory.FU -> bi(isTrad, "赋", "賦")
    FormCategory.MODERN -> bi(isTrad, "现代诗", "現代詩")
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
    else -> subgenre
}

fun scopeLabel(scope: Scope, isTrad: Boolean): String = when (scope) {
    Scope.ALL -> bi(isTrad, "全部", "全部")
    Scope.TITLE_ONLY -> bi(isTrad, "仅标题", "僅標題")
    Scope.CONTENT_ONLY -> bi(isTrad, "仅正文", "僅正文")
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
    ReaderTheme.XUAN_PAPER -> bi(isTrad, "宣纸", "宣紙")
    ReaderTheme.EYE_CARE -> bi(isTrad, "淡竹青", "淡竹青")
    ReaderTheme.DARK -> bi(isTrad, "夜间墨黑", "夜間墨黑")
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

private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

fun formatDate(epochMs: Long): String = Instant.ofEpochMilli(epochMs)
    .atZone(ZoneId.systemDefault())
    .toLocalDate()
    .format(DATE_FORMATTER)
