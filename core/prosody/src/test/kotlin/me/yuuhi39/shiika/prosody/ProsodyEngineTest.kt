package me.yuuhi39.shiika.prosody

import org.junit.Assert.*
import org.junit.Test

class ProsodyEngineTest {
    private val engine = ProsodyEngine

    @Test fun rhymeLookupRanksCommonPeersPerReadingAcrossBooks() {
        val results = engine.lookupRhymes("東")
        assertEquals(RhymeSystem.entries, results.map { it.system })
        assertEquals("上平一东", results.first().matches.single().reading.group)
        for (book in results) {
            assertFalse(book.isPolyphonic)
            assertEquals(Tone.PING, book.tone)
            val peers = book.matches.single().commonCharacters
            assertTrue("风" in peers)
            assertFalse("东" in peers)
            assertEquals(peers.distinct(), peers)
            for (peer in peers) {
                assertTrue(engine.lookup(peer, book.system).readings.any {
                    it.group == book.matches.single().reading.group && it.tone == Tone.PING
                })
            }
        }
    }

    @Test fun rhymeLookupKeepsBothTonesAndUnknownScalars() {
        val book = engine.lookupRhymes("長", RhymeSystem.CILIN, 3).single()
        assertTrue(book.isPolyphonic)
        assertEquals(Tone.BOTH, book.tone)
        assertTrue(book.matches.all { it.commonCharacters.size == 3 })
        assertTrue(engine.lookupRhymes("𠮷").all { it.matches.isEmpty() })
        assertTrue(runCatching { engine.lookupRhymes("明月") }.isFailure)
    }

    @Test fun ancientEnteringTonesAndModernReadings() {
        val chars = "白黑竹石雪月发国十一"
        for (book in listOf(RhymeSystem.PINGSHUI, RhymeSystem.CILIN)) {
            for (char in chars) {
                val entry = engine.lookup(char, book)
                assertTrue("$char", entry.isEnteringTone)
                assertEquals("$char", Tone.ZE, entry.tone)
            }
        }
        // 石 also has dàn (unit of measure), 发 represents fā and fà.
        val modern = chars.map { engine.lookup(it, RhymeSystem.ZHONGHUA) }
        assertEquals(listOf(Tone.PING, Tone.PING, Tone.PING, Tone.BOTH, Tone.ZE,
            Tone.ZE, Tone.BOTH, Tone.PING, Tone.PING, Tone.PING), modern.map { it.tone })
        assertEquals(setOf("阳平", "去声"), modern[3].readings.map { it.sound }.toSet())
        assertTrue(modern.none { it.isEnteringTone })
        assertEquals(listOf("十二齐"), modern.last().rhymeGroups)
    }

    @Test fun ambiguousReadingsAreNotCollapsedByScriptConversion() {
        val simple = "看望忘中为重长过教应相思漫难论醒听分令"
        val trad = "看望忘中為重長過教應相思漫難論醒聽分令"
        for (book in RhymeSystem.entries) {
            for ((a, b) in (simple + "发发国").zip(trad + "髮發國")) {
                val entry = engine.lookup(a, book)
                assertEquals("$book $a", entry.readings, engine.lookup(b, book).readings)
                if (book != RhymeSystem.ZHONGHUA && a in simple) assertEquals("$book $a", Tone.BOTH, entry.tone)
            }
        }
    }

    @Test fun unknownHanAndSupplementaryOffsetsRemainAligned() {
        val text = "「𠮷」🌙白，\r\n漢字！"
        val chars = engine.analyze(text).lines.flatMap { it.chars }
        assertEquals(listOf("𠮷", "白", "漢", "字"), chars.map { it.char })
        assertEquals(listOf(1, 6, 10, 11), chars.map { it.utf16Offset })
        assertEquals(Tone.UNKNOWN, chars.first().tone)
        assertTrue(chars.first().rhymeGroups.isEmpty())
        chars.forEach { assertTrue(text.startsWith(it.char, it.utf16Offset)) }
        assertTrue(engine.analyze("？！").lines.isEmpty())
    }

    @Test fun recommendationDoesNotBlockManualLookup() {
        for (genre in listOf("WUJUE", "QIJUE", "WULV", "QILV", "CI")) {
            assertTrue(engine.recommendedEnabled(genre))
        }
        for (genre in listOf("GUTI", "YUEFU", "FU", "MODERN", "QU")) {
            val result = engine.analyze(tower, genre)
            assertFalse(result.recommendedEnabled)
            assertNull(result.detectedForm)
            assertEquals(Tone.ZE, result.lines.first().chars.first().tone)
        }
        assertFalse(engine.analyze(tower, "WUJUE", "pre_qin").recommendedEnabled)
        assertEquals(RhymeSystem.PINGSHUI, engine.defaultSystem("QILV"))
        assertEquals(RhymeSystem.CILIN, engine.defaultSystem("CI"))
        assertNull(engine.analyze("白日依山尽。", "WUJUE").detectedForm)
    }

    private val tower = "白日依山尽，黄河入海流。欲穷千里目，更上一层楼。"

    @Test fun classicFormsAndRhymeGroups() {
        fun verify(text: String, form: String, group: String, feet: String) {
            val analysis = engine.analyze(text)
            assertEquals(form, analysis.detectedForm)
            assertEquals(listOf(group), analysis.dominantRhymeGroups)
            assertEquals(feet, analysis.lines.flatMap { it.chars }.filter { it.isRhymePosition }.joinToString("") { it.char })
            assertTrue(analysis.lines.all { Violation.RHYME !in it.violations })
        }
        verify(tower, "五言绝句·仄起首句不入韵", "下平十一尤", "流楼")
        verify("银烛秋光冷画屏，轻罗小扇扑流萤。天阶夜色凉如水，卧看牵牛织女星。",
            "七言绝句·仄起首句入韵", "下平九青", "屏萤星")
        verify("朝辭白帝彩雲間，千里江陵一日還。兩岸猿聲啼不住，輕舟已過萬重山。",
            "七言绝句·平起首句入韵", "上平十五删", "間還山")
        verify("空山新雨后，天气晚来秋。明月松间照，清泉石上流。竹喧归浣女，莲动下渔舟。随意春芳歇，王孙自可留。",
            "五言律诗·平起首句不入韵", "下平十一尤", "秋流舟留")
        verify("风急天高猿啸哀，渚清沙白鸟飞回。无边落木萧萧下，不尽长江滚滚来。万里悲秋常作客，百年多病独登台。艰难苦恨繁霜鬓，潦倒新停浊酒杯。",
            "七言律诗·仄起首句入韵", "上平十灰", "哀回来台杯")
    }

    @Test fun fourOpeningsAtBothWidthsAndLengths() {
        val cases = mapOf(
            "仄起首句不入韵" to "白白山山白，山山白白山，山山山白白，白白白山山",
            "仄起首句入韵" to "白白白山山，山山白白山，山山山白白，白白白山山",
            "平起首句不入韵" to "山山山白白，白白白山山，白白山山白，山山白白山",
            "平起首句入韵" to "山山白白山，白白白山山，白白山山白，山山白白山",
        )
        for ((name, poem) in cases) for (seven in listOf(false, true)) for (eight in listOf(false, true)) {
            val quatrain = poem.split('，')
            // Second quatrain repeats the cycle with a non-rhyming fifth line.
            val fifth = if (name.startsWith("平")) "山山山白白" else "白白山山白"
            val lines = if (eight) quatrain + fifth + quatrain.drop(1) else quatrain
            val text = lines.joinToString("。") { if (!seven) it else (if (it.first() == '白') "山山" else "白白") + it }
            val result = engine.analyze(text)
            val opening = if (!seven) name else (if (name.startsWith("平")) "仄" else "平") + name.drop(1)
            assertTrue(result.detectedForm.toString(), result.detectedForm!!.endsWith(opening))
            assertTrue(text, result.lines.all { it.violations.isEmpty() })
        }
    }

    @Test fun flexibleSlotsLonePingRescueTriplePingAndWrongRhyme() {
        fun scan(second: String) = engine.analyze("白白山山白，$second，山山山白白，白白白山山。")
        assertEquals(setOf(Violation.LONE_PING), scan("白山白白山").lines[1].violations)
        assertTrue(scan("白山山白山").lines[1].violations.isEmpty())
        assertTrue(Violation.TONE in scan("山白白白山").lines[1].violations)
        assertTrue(scan("山看白白山").lines[1].violations.isEmpty())
        val three = engine.analyze("白白山山白，山山白白山，山山山白白，白白山山山。")
        assertTrue(Violation.TRIPLE_PING in three.lines.last().violations)
        val wrong = engine.analyze(tower.replace("楼", "山"))
        assertTrue(Violation.RHYME in wrong.lines.last().violations)
        assertEquals(ExpectedTone.ANY, wrong.lines.first().chars.first().expectedTone)
        assertEquals(ExpectedTone.ZE, wrong.lines.first().chars[1].expectedTone)
    }
}
