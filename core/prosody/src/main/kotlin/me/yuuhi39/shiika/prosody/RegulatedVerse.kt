package me.yuuhi39.shiika.prosody

internal data class Meter(val title: String, val patterns: List<String>, val rhymesFirst: Boolean) {
    fun isRhyme(index: Int) = index % 2 == 1 || (index == 0 && rhymesFirst)

    fun expected(line: Int, position: Int): ExpectedTone {
        val pattern = patterns[line]
        if (position % 2 == 0 && position != pattern.lastIndex) return ExpectedTone.ANY
        return if (pattern[position] == '平') ExpectedTone.PING else ExpectedTone.ZE
    }

    private fun score(lines: List<LineProsody>): Int {
        var penalty = 0
        lines.forEachIndexed { i, line ->
            line.chars.forEachIndexed { j, ch ->
                if (expected(i, j).conflicts(ch.tone)) penalty += if (j == line.chars.lastIndex) 3 else 2
            }
        }
        // A polyphonic first ending is resolved against the even lines, not the first dictionary entry.
        val first = lines.first().chars.last()
        val groups = first.readings.filter { it.tone == Tone.PING }.map { it.group }
        if (first.tone == Tone.BOTH && rhymesFirst) {
            val agrees = lines.filterIndexed { i, _ -> i % 2 == 1 }.any {
                it.chars.last().readings.any { r -> r.tone == Tone.PING && r.group in groups }
            }
            penalty += if (agrees) -1 else 1
        }
        return penalty
    }

    fun hint(index: Int, line: LineProsody): Pair<Int, Violation>? {
        val chars = line.chars
        if (chars.takeLast(3).all { it.tone == Tone.PING }) return chars.size - 3 to Violation.TRIPLE_PING
        // In the 平平仄仄平 cadence, 仄平平仄平 is self-rescued. Never convict an ambiguous reading.
        if (patterns[index].endsWith("平平仄仄平") &&
            chars.takeLast(5).map { it.tone } == listOf(Tone.ZE, Tone.PING, Tone.ZE, Tone.ZE, Tone.PING)
        ) return chars.size - 5 to Violation.LONE_PING
        return null
    }

    companion object {
        val forms = mapOf(
            "WUJUE" to (5 to 4), "QIJUE" to (7 to 4),
            "WULV" to (5 to 8), "QILV" to (7 to 8),
        )

        fun match(lines: List<LineProsody>, subgenre: String?): Meter? {
            if (lines.size !in listOf(4, 8)) return null
            val length = lines.first().chars.size
            if (length !in listOf(5, 7) || lines.any { it.chars.size != length }) return null
            if (subgenre != null && forms[subgenre] != (length to lines.size)) return null
            val name = (if (length == 5) "五言" else "七言") + (if (lines.size == 4) "绝句" else "律诗")
            // The two couplets alternate. Seven-character lines prepend a contrasting pair.
            val cycle = listOf("仄仄平平仄", "平平仄仄平", "平平平仄仄", "仄仄仄平平").map {
                if (length == 5) it else (if (it.first() == '仄') "平平" else "仄仄") + it
            }
            val candidates = buildList {
                for (start in listOf(0, 2)) for (rhymed in listOf(false, true)) {
                    val sequence = List(lines.size) { i ->
                        if (i == 0 && rhymed) cycle[(start + 3) % 4] else cycle[(start + i) % 4]
                    }
                    val opening = sequence.first()[1] + "起首句" + if (rhymed) "入韵" else "不入韵"
                    add(Meter("$name·$opening", sequence, rhymed))
                }
            }
            return candidates.minBy { it.score(lines) }
        }
    }
}
