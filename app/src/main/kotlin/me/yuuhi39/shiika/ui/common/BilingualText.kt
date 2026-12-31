package me.yuuhi39.shiika.ui.common

import android.icu.text.Transliterator
import android.os.Build
import androidx.annotation.RequiresApi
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

private val SIMP_TO_TRAD_FALLBACK_MAP: Map<Char, Char> = mapOf(
    '东' to '東', '词' to '詞', '丛' to '叢', '谈' to '談', '苏' to '蘇',
    '轼' to '軾', '编' to '編', '厉' to '厲', '鹗' to '鶚', '计' to '計',
    '张' to '張', '义' to '義', '欧' to '歐', '阳' to '陽', '严' to '嚴',
    '弃' to '棄', '诗' to '詩', '纪' to '紀', '话' to '話', '沧' to '滄',
    '贵' to '貴', '银' to '銀', '红' to '紅', '阶' to '階', '卧' to '臥',
    '异' to '異', '记' to '記', '维' to '維', '库' to '庫', '归' to '歸',
    '并' to '併', '绿' to '綠', '云' to '雲', '欢' to '歡', '边' to '邊',
    '鸣' to '鳴', '频' to '頻', '莱' to '萊', '画' to '畫', '箧' to '篋',
    '断' to '斷', '肠' to '腸', '万' to '萬', '终' to '終', '缘' to '緣',
    '杨' to '楊', '闺' to '閨', '侧' to '側', '听' to '聽', '独' to '獨',
    '阔' to '闊', '犹' to '猶', '试' to '試', '挂' to '掛', '倾' to '傾',
    '层' to '層', '颦' to '顰', '荩' to '藎', '评' to '評', '注' to '註',
    '题' to '題', '辑' to '輯', '录' to '錄', '书' to '書', '经' to '經',
    '传' to '傳', '杂' to '雜', '赋' to '賦', '乐' to '樂', '韵' to '韻',
    '声' to '聲', '调' to '調', '谱' to '譜', '阁' to '閣', '馆' to '館',
    '斋' to '齋', '楼' to '樓', '台' to '臺', '兰' to '蘭', '华' to '華',
    '国' to '國', '学' to '學', '历' to '歷', '汉' to '漢', '晋' to '晉',
    '辽' to '遼', '齐' to '齊', '陈' to '陳', '赵' to '趙', '钱' to '錢',
    '孙' to '孫', '郑' to '鄭', '冯' to '馮', '储' to '儲', '卫' to '衛',
    '蒋' to '蔣', '韩' to '韓', '许' to '許', '吕' to '呂', '吴' to '吳',
    '谢' to '謝', '邹' to '鄒', '窦' to '竇', '鲁' to '魯', '韦' to '韋',
    '马' to '馬', '刘' to '劉', '黄' to '黃', '顾' to '顧', '萧' to '蕭',
    '陆' to '陸', '骆' to '駱', '温' to '溫', '贺' to '賀', '贾' to '賈',
    '卢' to '盧', '乔' to '喬', '关' to '關', '龚' to '龔', '纳' to '納',
    '释' to '釋', '说' to '說', '语' to '語', '论' to '論', '译' to '譯',
    '详' to '詳', '误' to '誤', '证' to '證', '识' to '識', '讽' to '諷',
    '读' to '讀', '诸' to '諸', '请' to '請', '课' to '課', '谁' to '誰',
    '谓' to '謂', '谥' to '諡', '谭' to '譚', '谦' to '謙', '谨' to '謹',
    '该' to '該', '设' to '設', '访' to '訪', '询' to '詢', '诚' to '誠',
    '诞' to '誕', '诱' to '誘', '诫' to '誡', '诬' to '誣', '诵' to '誦',
    '诺' to '諾', '诽' to '誹', '诿' to '諉', '谄' to '諂', '谅' to '諒',
    '谊' to '誼', '谋' to '謀', '谐' to '諧', '谜' to '謎', '谩' to '謾',
    '谪' to '謫', '谬' to '謬', '谴' to '譴', '讳' to '諱', '议' to '議',
    '讯' to '訊', '讲' to '講', '讶' to '訝', '讷' to '訥', '讹' to '訛',
    '讼' to '訟', '讥' to '譏', '讪' to '訕', '训' to '訓', '动' to '動',
    '别' to '別', '旧' to '舊', '见' to '見', '观' to '觀', '觉' to '覺',
    '览' to '覽', '亲' to '親', '规' to '規', '视' to '視', '长' to '長',
    '门' to '門', '闻' to '聞', '问' to '問', '间' to '間', '闲' to '閒',
    '闷' to '悶', '闹' to '鬧', '闭' to '閉', '开' to '開', '风' to '風',
    '飞' to '飛', '饭' to '飯', '饮' to '飲', '饰' to '飾', '饱' to '飽',
    '余' to '餘', '鱼' to '魚', '鸟' to '鳥', '凤' to '鳳', '鸡' to '雞',
    '鸦' to '鴉', '莺' to '鶯', '鹤' to '鶴', '鸿' to '鴻', '鹊' to '鵲',
    '鹅' to '鵝', '鹭' to '鷺', '龙' to '龍', '龟' to '龜', '齿' to '齒',
    '龄' to '齡', '点' to '點', '无' to '無', '为' to '為', '与' to '與',
    '专' to '專', '业' to '業', '丝' to '絲', '两' to '兩', '丧' to '喪',
    '个' to '個', '丰' to '豐', '临' to '臨', '举' to '舉', '乌' to '烏',
    '习' to '習', '乡' to '鄉', '买' to '買', '乱' to '亂', '争' to '爭',
    '于' to '於', '亏' to '虧', '亚' to '亞', '产' to '產', '体' to '體',
    '侠' to '俠', '侣' to '侶', '侦' to '偵', '侨' to '僑', '俭' to '儉',
    '债' to '債', '偿' to '償', '儿' to '兒', '党' to '黨', '兴' to '興',
    '养' to '養', '兽' to '獸', '册' to '冊', '写' to '寫', '军' to '軍',
    '农' to '農', '净' to '淨', '凉' to '涼', '准' to '準', '减' to '減',
    '凑' to '湊', '凛' to '凜', '几' to '幾', '凭' to '憑', '击' to '擊',
    '划' to '劃', '则' to '則', '创' to '創', '删' to '刪', '剂' to '劑',
    '劝' to '勸', '办' to '辦', '务' to '務', '劳' to '勞', '势' to '勢',
    '胜' to '勝', '区' to '區', '医' to '醫', '协' to '協', '单' to '單',
    '卖' to '賣', '却' to '卻', '厂' to '廠', '厌' to '厭', '县' to '縣',
    '参' to '參', '双' to '雙', '发' to '發', '变' to '變', '叙' to '敘',
    '叶' to '葉', '号' to '號', '叹' to '嘆', '咏' to '詠', '响' to '響',
    '哑' to '啞', '唤' to '喚', '团' to '團', '园' to '園', '围' to '圍',
    '图' to '圖', '圆' to '圓', '圣' to '聖', '场' to '場', '坏' to '壞',
    '坚' to '堅', '坠' to '墜', '垒' to '壘', '处' to '處', '备' to '備',
    '复' to '復', '够' to '夠', '头' to '頭', '夺' to '奪', '夹' to '夾',
    '奋' to '奮', '妆' to '妝', '妇' to '婦', '妈' to '媽', '宁' to '寧',
    '宝' to '寶', '实' to '實', '宠' to '寵', '审' to '審', '宪' to '憲',
    '宫' to '宮', '宽' to '寬', '宾' to '賓', '对' to '對', '寻' to '尋',
    '导' to '導', '寿' to '壽', '将' to '將', '尔' to '爾', '尘' to '塵',
    '尝' to '嘗', '尽' to '盡', '属' to '屬', '岁' to '歲', '岂' to '豈',
    '冈' to '岡', '岭' to '嶺', '峡' to '峽', '岚' to '嵐', '岛' to '島',
    '币' to '幣', '师' to '師', '帅' to '帥', '帐' to '帳', '帘' to '簾',
    '带' to '帶', '帮' to '幫', '广' to '廣', '庆' to '慶', '应' to '應',
    '废' to '廢', '庙' to '廟', '弥' to '彌', '弯' to '彎', '当' to '當',
    '彻' to '徹', '径' to '徑', '忆' to '憶', '忧' to '憂', '怀' to '懷',
    '态' to '態', '总' to '總', '恋' to '戀', '怜' to '憐', '恶' to '惡',
    '恼' to '惱', '悬' to '懸', '惊' to '驚', '悯' to '憫', '惨' to '慘',
    '愿' to '願', '戏' to '戲', '战' to '戰', '户' to '戶', '拟' to '擬',
    '拢' to '攏', '择' to '擇', '据' to '據', '损' to '損', '换' to '換',
    '扬' to '揚', '扫' to '掃', '抚' to '撫', '担' to '擔', '拥' to '擁',
    '拨' to '撥', '拦' to '攔', '牵' to '牽', '献' to '獻', '狭' to '狹',
    '狮' to '獅', '猎' to '獵', '环' to '環', '现' to '現', '玛' to '瑪',
    '瑶' to '瑤', '琼' to '瓊', '电' to '電', '畅' to '暢', '畴' to '疇',
    '痴' to '癡', '皑' to '皚', '皱' to '皺', '盏' to '盞', '盘' to '盤',
    '监' to '監', '盖' to '蓋', '众' to '眾', '礼' to '禮', '离' to '離',
    '禅' to '禪', '积' to '積', '称' to '稱', '稳' to '穩', '竞' to '競',
    '笔' to '筆', '筑' to '築', '简' to '簡', '签' to '簽', '箫' to '簫',
    '节' to '節', '荐' to '薦', '获' to '獲', '莲' to '蓮', '莹' to '瑩',
    '萨' to '薩', '萤' to '螢', '营' to '營', '蓝' to '藍', '虚' to '虛',
    '虫' to '蟲', '虽' to '雖', '蚀' to '蝕', '蚁' to '蟻', '蝉' to '蟬',
    '蜡' to '蠟', '补' to '補', '衬' to '襯', '装' to '裝', '袭' to '襲',
    '誉' to '譽', '触' to '觸', '订' to '訂', '认' to '認', '讨' to '討',
    '让' to '讓', '赏' to '賞', '赛' to '賽', '赞' to '讚', '赠' to '贈',
    '赢' to '贏', '赶' to '趕', '跃' to '躍', '践' to '踐', '车' to '車',
    '轻' to '輕', '载' to '載', '较' to '較', '辅' to '輔', '辆' to '輛',
    '辈' to '輩', '辉' to '輝', '输' to '輸', '辞' to '辭', '辩' to '辯',
    '达' to '達', '迁' to '遷', '过' to '過', '迈' to '邁', '运' to '運',
    '还' to '還', '这' to '這', '进' to '進', '远' to '遠', '违' to '違',
    '连' to '連', '迟' to '遲', '适' to '適', '选' to '選', '逊' to '遜',
    '递' to '遞', '遗' to '遺', '遥' to '遙', '邮' to '郵', '邻' to '鄰',
    '酿' to '釀', '鉴' to '鑑', '钟' to '鍾', '铁' to '鐵', '锋' to '鋒',
    '错' to '錯', '锦' to '錦', '锡' to '錫', '键' to '鍵', '镇' to '鎮',
    '镜' to '鏡', '闪' to '閃', '阴' to '陰', '阵' to '陣', '际' to '際',
    '隐' to '隱', '难' to '難', '雾' to '霧', '灵' to '靈', '静' to '靜',
    '顶' to '頂', '项' to '項', '顺' to '順', '须' to '須', '颂' to '頌',
    '领' to '領', '颜' to '顏', '驾' to '駕', '驿' to '驛', '验' to '驗',
    '骏' to '駿', '骑' to '騎', '鬓' to '鬢', '郁' to '鬱', '鲜' to '鮮',
    '鳞' to '鱗', '鸳' to '鴛', '鸯' to '鴦',
)

private fun convertWithFallbackMap(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        sb.append(SIMP_TO_TRAD_FALLBACK_MAP[ch] ?: ch)
    }
    return sb.toString()
}

@RequiresApi(Build.VERSION_CODES.Q)
private object IcuTraditionalConverter {
    private val transliterator = ThreadLocal.withInitial {
        runCatching { Transliterator.getInstance("Simplified-Traditional") }.getOrNull()
    }

    fun convert(text: String): String? =
        transliterator.get()?.transliterate(text)
}

private fun transliterateSegmentToTraditional(segment: String): String {
    if (segment.isEmpty()) return segment
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val converted = IcuTraditionalConverter.convert(segment)
        if (converted != null) return converted
    }
    return convertWithFallbackMap(segment)
}

fun toTraditionalIfNeeded(text: String, isTrad: Boolean): String {
    if (!isTrad || text.isEmpty()) return text
    val out = StringBuilder(text.length)
    var index = 0
    var runStart = 0
    while (index < text.length) {
        val candidates = PHRASE_OVERRIDES_BY_FIRST_CHAR[text[index]]
        var matched: Pair<String, String>? = null
        if (candidates != null) {
            for (entry in candidates) {
                if (text.startsWith(entry.first, startIndex = index)) {
                    matched = entry
                    break
                }
            }
        }
        if (matched != null) {
            if (index > runStart) {
                out.append(transliterateSegmentToTraditional(text.substring(runStart, index)))
            }
            out.append(matched.second)
            index += matched.first.length
            runStart = index
        } else {
            index++
        }
    }
    if (runStart < text.length) {
        out.append(transliterateSegmentToTraditional(text.substring(runStart)))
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
