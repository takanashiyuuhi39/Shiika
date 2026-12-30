package me.yuuhi39.shiika.prosody

enum class RhymeSystem { PINGSHUI, CILIN, ZHONGHUA }
enum class Tone { PING, ZE, BOTH, UNKNOWN }
enum class ExpectedTone { PING, ZE, ANY }
enum class Violation { TONE, RHYME, LONE_PING, TRIPLE_PING }

/** The printed sound category preserves historical 入声 and all four Mandarin tones. */
data class Reading(val group: String, val sound: String) {
    val tone = when (sound) {
        "平", "阴平", "阳平" -> Tone.PING
        "仄", "入", "上声", "去声" -> Tone.ZE
        else -> error("Unknown tone category $sound")
    }
}

/** One Unicode scalar. Offsets refer to the original input, including punctuation and line breaks. */
data class CharProsody(
    val char: String,
    val utf16Offset: Int,
    val tone: Tone,
    val rhymeGroups: List<String>,
    val readings: List<Reading>,
    val isRhymePosition: Boolean = false,
    val expectedTone: ExpectedTone? = null,
    val violations: Set<Violation> = emptySet(),
) {
    val isViolation get() = violations.isNotEmpty()
    val isEnteringTone get() = readings.any { it.sound == "入" }
}

data class LineProsody(val chars: List<CharProsody>, val stanzaIndex: Int = 0) {
    val text get() = chars.joinToString("") { it.char }
    val violations get() = chars.flatMap { it.violations }.toSet()
}

data class PoemProsodyAnalysis(
    val recommendedEnabled: Boolean,
    val detectedForm: String?,
    val dominantRhymeGroups: List<String>,
    val lines: List<LineProsody>,
    val system: RhymeSystem,
    val patternMatchedLength: Boolean? = null,
)

/** Each book is loaded at most once and only when requested. No Android or database dependency. */
internal object RhymeBook {
    private fun rows(name: String, consume: (List<String>) -> Unit) {
        val stream = checkNotNull(javaClass.getResourceAsStream("/prosody/$name.tsv"))
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { consume(it.split('\t')) }
        }
    }

    private val variants by lazy {
        buildMap<Int, Int> {
            rows("variants") { (simple, traditional) ->
                traditional.codePoints().forEach { put(it, simple.codePointAt(0)) }
            }
        }
    }

    private fun load(system: RhymeSystem): Map<Int, List<Reading>> {
        val index = mutableMapOf<Int, MutableList<Reading>>()
        rows(system.name.lowercase()) { (group, sound, chars) ->
            val reading = Reading(group, sound)
            chars.codePoints().forEach { index.getOrPut(it) { mutableListOf() }.add(reading) }
        }
        return index.mapValues { java.util.Collections.unmodifiableList(it.value) }
    }

    private val books = RhymeSystem.entries.associateWith { lazy { load(it) } }

    fun lookup(cp: Int, offset: Int, system: RhymeSystem): CharProsody {
        val readings = books.getValue(system).value[variants[cp] ?: cp].orEmpty()
        val tone = when {
            readings.isEmpty() -> Tone.UNKNOWN
            readings.any { it.tone != readings.first().tone } -> Tone.BOTH
            else -> readings.first().tone
        }
        return CharProsody(String(Character.toChars(cp)), offset, tone, readings.map { it.group }.distinct(), readings)
    }
}

internal fun ExpectedTone.conflicts(tone: Tone) =
    (this == ExpectedTone.PING && tone == Tone.ZE) || (this == ExpectedTone.ZE && tone == Tone.PING)
