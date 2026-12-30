package me.yuuhi39.shiika.prosody

enum class RhymeMark { NONE, RHYME, CHANGE, REPEAT, LINK }

data class ToneSlot(
    val expectedTone: ExpectedTone,
    val rhyme: RhymeMark = RhymeMark.NONE,
    val pauseAfter: Boolean = false,
)

data class CipaiClause(val slots: List<ToneSlot>) {
    val rhyme get() = slots.last().rhyme
}

data class CipaiStanza(val clauses: List<CipaiClause>) {
    val charCount get() = clauses.sumOf { it.slots.size }
}

data class ParsedCipaiPattern(val original: String, val stanzas: List<CipaiStanza>) {
    val charCount get() = stanzas.sumOf { it.charCount }
    val description get() = original.takeIf { stanzas.isEmpty() }
}

/**
 * 平、仄、中各占一字。句末韵、换、叠、叶分别表示押韵、另换韵、叠韵、平仄通叶，
 * 均修饰前一字。顿号标句中读，逗号或句号断句，双竖线或换行分阕。
 * 仅整篇符合语法才展开。旧版文字说明和不完整的谱面按原文返回。
 */
object CipaiPatternParser {
    private val boundary = Regex("""\|\||\r\n?|\n""")
    private val clause = Regex("""[平仄中]+(?:、[平仄中]+)*[韵换叠叶]?""")

    fun parse(text: String): ParsedCipaiPattern {
        val fallback = ParsedCipaiPattern(text, emptyList())
        val stanzas = text.trim().split(boundary).map { stanza ->
            val parts = stanza.filterNot(Char::isWhitespace).removeSuffix("。").split('，', '。', '；', ',')
            CipaiStanza(parts.map { part ->
                if (!clause.matches(part)) return fallback
                val slots = mutableListOf<ToneSlot>()
                for (symbol in part) {
                    when (symbol) {
                        '平' -> slots.add(ToneSlot(ExpectedTone.PING))
                        '仄' -> slots.add(ToneSlot(ExpectedTone.ZE))
                        '中' -> slots.add(ToneSlot(ExpectedTone.ANY))
                        '、' -> slots[slots.lastIndex] = slots.last().copy(pauseAfter = true)
                        else -> {
                            val mark = when (symbol) {
                                '韵' -> RhymeMark.RHYME
                                '换' -> RhymeMark.CHANGE
                                '叠' -> RhymeMark.REPEAT
                                '叶' -> RhymeMark.LINK
                                else -> return fallback
                            }
                            slots[slots.lastIndex] = slots.last().copy(rhyme = mark)
                        }
                    }
                }
                CipaiClause(slots)
            })
        }
        return ParsedCipaiPattern(text, stanzas)
    }
}
