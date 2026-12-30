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
