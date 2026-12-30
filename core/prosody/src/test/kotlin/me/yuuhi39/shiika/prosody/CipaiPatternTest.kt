package me.yuuhi39.shiika.prosody

import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CipaiPatternTest {
    private val catalog = File(System.getProperty("shiika.catalog")).reader().use {
        JsonParser.parseReader(it).asJsonObject.getAsJsonArray("cipai")
    }

    @Test fun everyQindingRecordParsesWithExactSize() {
        var count = 0
        var legacy = 0
        for (entry in catalog) {
            val tune = entry.asJsonObject
            val patterns = tune.getAsJsonArray("patterns")
            assertTrue(patterns.any { it.asJsonObject["source"].asString == "QINDING" })
            for (value in patterns) {
                val pattern = value.asJsonObject
                val text = pattern["pattern_text"].asString
                val result = CipaiPatternParser.parse(text)
                if (pattern["source"].asString == "LONGPU") {
                    assertEquals(text, result.description)
                    assertTrue(result.stanzas.isEmpty())
                    legacy++
                } else {
                    assertEquals("QINDING", pattern["source"].asString)
                    val id = tune["name"].asString + pattern["variant_name"].asString
                    assertNull(id, result.description)
                    assertEquals(id, pattern["char_count"].asInt, result.charCount)
                    assertEquals(id, text.split("||").size, result.stanzas.size)
                    assertTrue(id, result.stanzas.all { it.clauses.isNotEmpty() })
                    assertTrue(id, result.stanzas.flatMap { it.clauses }.any { it.rhyme != RhymeMark.NONE })
                    count++
                }
            }
        }
        assertEquals(1, legacy)
        assertEquals(411, count)
    }

    @Test fun notationSupportsPausesRhymeChangesAndLinkedOrRepeatedEndings() {
        val score = CipaiPatternParser.parse("平中、仄韵，平仄叠。\n仄平换，平仄叶。")
        assertEquals(9, score.charCount)
        assertEquals(listOf(5, 4), score.stanzas.map { it.charCount })
        val clauses = score.stanzas.flatMap { it.clauses }
        assertEquals(listOf(RhymeMark.RHYME, RhymeMark.REPEAT, RhymeMark.CHANGE, RhymeMark.LINK),
            clauses.map { it.rhyme })
        assertTrue(clauses.first().slots[1].pauseAfter)
        assertEquals(ExpectedTone.ANY, clauses.first().slots[1].expectedTone)
        for (invalid in listOf("", "平中、", "平平||", "仄韵平", "中仄，，平", "三十三字，五仄韵")) {
            assertEquals(invalid, CipaiPatternParser.parse(invalid).description)
        }
    }

    @Test fun dreamUsesTheActualDatabaseScoreIncludingRepetition() {
        val dream = catalog.single { it.asJsonObject["name"].asString == "如梦令" }.asJsonObject
        val regular = dream.getAsJsonArray("patterns").single {
            it.asJsonObject["variant_name"].asString == "正体·后唐庄宗"
        }
        val score = CipaiPatternParser.parse(regular.asJsonObject["pattern_text"].asString)
        val text = "昨夜雨疏风骤，浓睡不消残酒。试问卷帘人，却道海棠依旧。知否？知否？应是绿肥红瘦。"
        val result = ProsodyEngine.analyze(text, "CI", pattern = score)
        assertEquals(true, result.patternMatchedLength)
        assertEquals(RhymeSystem.CILIN, result.system)
        assertEquals(listOf("第十二部"), result.dominantRhymeGroups)
        assertEquals(6, result.lines.count { it.chars.last().isRhymePosition })
        assertEquals(RhymeMark.REPEAT, score.stanzas.single().clauses[5].rhyme)
        assertTrue(result.lines.all { it.violations.isEmpty() })
        val truncated = ProsodyEngine.analyze(text.drop(1), "CI", pattern = score)
        assertEquals(false, truncated.patternMatchedLength)
        assertTrue(truncated.lines.flatMap { it.chars }.all { it.expectedTone == null })
    }

    @Test fun enteringRhymeAndChangingRhymeAreScoredSeparately() {
        val result = ProsodyEngine.analyze("明月，飞雪。||山竹，空谷。",
            pattern = CipaiPatternParser.parse("平仄韵，平仄韵。||平仄换，平仄韵。"))
        assertEquals(listOf("第十八部", "第十五部"), result.dominantRhymeGroups)
        assertEquals(listOf(0, 0, 1, 1), result.lines.map { it.stanzaIndex })
        assertTrue(result.lines.all { it.chars.last().isEnteringTone && it.violations.isEmpty() })
        val free = ProsodyEngine.analyze("明月，飞雪。", "CI")
        assertTrue(free.lines.all { it.chars.last().isRhymePosition })
        assertEquals(listOf("第十八部"), free.dominantRhymeGroups)
    }

    @Test fun linkedRhymesShareAGroupWhileIndependentTonesMayInterleave() {
        fun scan(text: String, pattern: String) =
            ProsodyEngine.analyze(text, pattern = CipaiPatternParser.parse(pattern))
        val linked = scan("东，动，钟。", "平韵，仄叶，平韵。")
        assertEquals(listOf("第一部"), linked.dominantRhymeGroups)
        assertTrue(linked.lines.all { it.violations.isEmpty() })
        val wrong = scan("东，月，钟。", "平韵，仄叶，平韵。")
        assertTrue(Violation.RHYME in wrong.lines[1].violations)
        val independent = scan("东，月，钟，雪。", "平韵，仄韵，平韵，仄韵。")
        assertTrue(independent.lines.all { it.violations.isEmpty() })
        assertEquals(listOf("第十七部"), ProsodyEngine.analyze("国，白。", "CI").dominantRhymeGroups)
    }

    @Test fun allBooksHaveTheDocumentedGroupCounts() {
        for ((name, count) in mapOf("pingshui" to 106, "cilin" to 19, "zhonghua" to 14)) {
            val rows = javaClass.getResourceAsStream("/prosody/$name.tsv")!!.bufferedReader().use { it.readLines() }
            assertEquals(count, rows.map { it.substringBefore('\t') }.toSet().size)
            assertTrue(rows.all { it.split('\t').size == 3 && it.substringAfterLast('\t').isNotEmpty() })
            if (name != "zhonghua") assertEquals(if (name == "cilin") 5 else 17, rows.count { "\t入\t" in it })
        }
    }
}
