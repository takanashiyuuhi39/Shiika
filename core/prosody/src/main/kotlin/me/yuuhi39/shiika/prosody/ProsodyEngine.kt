package me.yuuhi39.shiika.prosody

/** Pure JVM entry point. Form and dynasty keys follow the static library, with no dependency on Room. */
object ProsodyEngine {
    /** One result per requested book. Same-group examples also match the reading's 平仄. */
    fun lookupRhymes(char: String, system: RhymeSystem? = null, limit: Int = 24): List<RhymeLookup> {
        require(char.codePointCount(0, char.length) == 1 && limit >= 0)
        val systems = if (system == null) RhymeSystem.entries else listOf(system)
        return systems.map { RhymeBook.rhymes(char, it, limit) }
    }

    fun recommendedEnabled(
        subgenre: String?,
        dynastyId: String? = null,
        formCategory: String? = null,
    ): Boolean = dynastyId != "pre_qin" && formCategory !in setOf("FU", "MODERN", "QU") &&
        (subgenre in Meter.forms || subgenre == "CI" || formCategory == "CI")

    fun defaultSystem(subgenre: String?, formCategory: String? = null) =
        if (subgenre == "CI" || formCategory == "CI") RhymeSystem.CILIN else RhymeSystem.PINGSHUI

    fun lookup(char: String, system: RhymeSystem = RhymeSystem.PINGSHUI): CharProsody {
        require(char.codePointCount(0, char.length) == 1)
        return RhymeBook.lookup(char.codePointAt(0), 0, system)
    }

    fun lookup(char: Char, system: RhymeSystem = RhymeSystem.PINGSHUI) = lookup(char.toString(), system)

    /**
     * Pass body text only. Explicit genre metadata wins over auto-detection. A recommendation
     * controls the initial UI setting, never whether the caller may inspect individual readings.
     */
    fun analyze(
        text: String,
        subgenre: String? = null,
        dynastyId: String? = null,
        system: RhymeSystem? = null,
        pattern: ParsedCipaiPattern? = null,
        formCategory: String? = null,
    ): PoemProsodyAnalysis {
        val genre = subgenre ?: if (pattern != null) "CI" else null
        val ci = genre == "CI" || formCategory == "CI"
        val book = system ?: defaultSystem(genre, formCategory)
        val raw = splitLines(text, book)
        val enabled = recommendedEnabled(genre, dynastyId, formCategory)
        val autoDetect = genre == null && dynastyId != "pre_qin" && (formCategory == null || formCategory == "SHI")
        val meter = if (!ci && (enabled || autoDetect)) Meter.match(raw, genre) else null
        val parsed = pattern?.takeIf { ci && it.stanzas.isNotEmpty() }
        val fits = parsed?.let { it.charCount == raw.sumOf { line -> line.chars.size } }
        val layout = when {
            parsed != null && fits == true -> align(raw, parsed)
            meter != null -> raw.mapIndexed { i, line ->
                val hint = meter.hint(i, line)
                val slots = line.chars.indices.map { j ->
                    val end = j == line.chars.lastIndex && meter.isRhyme(i)
                    ToneSlot(meter.expected(i, j), if (end) RhymeMark.RHYME else RhymeMark.NONE)
                }
                ScannedLine(line, slots, hint)
            }
            ci -> return inferEndings(raw, enabled, book, fits)
            else -> raw.map { ScannedLine(it) }
        }
        val (lines, groups) = evaluate(layout)
        return PoemProsodyAnalysis(
            enabled || meter != null, meter?.title ?: if (fits == true) "词" else null,
            groups, lines, book, fits,
        )
    }

    private fun splitLines(text: String, book: RhymeSystem): List<LineProsody> = buildList {
        var chars = mutableListOf<CharProsody>()
        var offset = 0
        while (offset < text.length) {
            val cp = text.codePointAt(offset)
            if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN) {
                chars.add(RhymeBook.lookup(cp, offset, book))
            } else if (cp <= Char.MAX_VALUE.code && cp.toChar() in "，。？！；：、,.?!;:\n\r" && chars.isNotEmpty()) {
                add(LineProsody(chars))
                chars = mutableListOf()
            }
            offset += Character.charCount(cp)
        }
        if (chars.isNotEmpty()) add(LineProsody(chars))
    }

    private data class ScannedLine(
        val line: LineProsody,
        val slots: List<ToneSlot> = emptyList(),
        val hint: Pair<Int, Violation>? = null,
    )

    private fun align(lines: List<LineProsody>, pattern: ParsedCipaiPattern): List<ScannedLine> {
        val chars = lines.flatMap { it.chars }
        var cursor = 0
        return pattern.stanzas.flatMapIndexed { index, stanza ->
            stanza.clauses.map { clause ->
                val start = cursor
                cursor += clause.slots.size
                ScannedLine(LineProsody(chars.subList(start, cursor), index), clause.slots)
            }
        }
    }

    // No score (or an incompatible score): only repeated clause-final groups provide evidence.
    private fun inferEndings(
        lines: List<LineProsody>,
        enabled: Boolean,
        book: RhymeSystem,
        fits: Boolean?,
    ): PoemProsodyAnalysis {
        val frequencies = lines.flatMap { it.chars.last().rhymeGroups }.groupingBy { it }.eachCount()
        val repeated = frequencies.filterValues { it > 1 }.keys
        val marked = lines.map { line ->
            val end = line.chars.last()
            if (end.rhymeGroups.none { it in repeated }) line
            else line.copy(chars = line.chars.dropLast(1) + end.copy(isRhymePosition = true))
        }
        return PoemProsodyAnalysis(enabled, null, repeated.toList(), marked, book, fits)
    }

    private data class Foot(val line: Int, val channel: Int, val groups: List<String>)

    /** Independent ping/ze channels allow interleaving. 换 starts a new channel, 叶 links tones. */
    private fun evaluate(layout: List<ScannedLine>): Pair<List<LineProsody>, List<String>> {
        val channels = mutableMapOf<ExpectedTone, Int>()
        var next = 0
        var previous: Int? = null
        val feet = mutableListOf<Foot>()
        layout.forEachIndexed { i, scan ->
            val slot = scan.slots.lastOrNull() ?: return@forEachIndexed
            if (slot.rhyme == RhymeMark.NONE) return@forEachIndexed
            val tone = slot.expectedTone
            val channel = when (slot.rhyme) {
                RhymeMark.REPEAT -> previous ?: channels.getOrPut(tone) { next++ }
                RhymeMark.LINK -> {
                    val other = if (tone == ExpectedTone.ZE) ExpectedTone.PING else ExpectedTone.ZE
                    channels.getOrPut(other) { next++ }
                }
                RhymeMark.CHANGE -> {
                    channels[tone] = next
                    next++
                }
                else -> channels.getOrPut(tone) { next++ }
            }
            previous = channel
            val groups = scan.line.chars.last().readings.filterNot { tone.conflicts(it.tone) }
                .map { it.group }.distinct()
            feet += Foot(i, channel, groups)
        }

        val misses = mutableSetOf<Int>()
        val dominant = linkedSetOf<String>()
        for (series in feet.groupBy { it.channel }.values) {
            val counts = series.flatMap { it.groups }.groupingBy { it }.eachCount()
            val best = counts.values.maxOrNull() ?: continue
            val leaders = counts.filterValues { it == best }.keys
            dominant += leaders
            // In a complete tie report the disagreement on subsequent endings, not a false consensus.
            val anchor = series.first { foot -> foot.groups.any { it in leaders } }.groups.intersect(leaders)
            for (foot in series) {
                if (foot.groups.isNotEmpty() && foot.groups.none(anchor::contains)) misses += foot.line
            }
        }
        val lines = layout.mapIndexed { i, scan ->
            if (scan.slots.isEmpty()) return@mapIndexed scan.line
            scan.line.copy(chars = scan.line.chars.mapIndexed { j, char ->
                val slot = scan.slots[j]
                val rhyme = slot.rhyme != RhymeMark.NONE
                val violations = buildSet {
                    if (slot.expectedTone.conflicts(char.tone)) add(Violation.TONE)
                    if (rhyme && i in misses) add(Violation.RHYME)
                    if (scan.hint?.first == j) add(scan.hint.second)
                }
                char.copy(expectedTone = slot.expectedTone, isRhymePosition = rhyme, violations = violations)
            })
        }
        return lines to dominant.toList()
    }
}
