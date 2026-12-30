"""Source-preserving conversion, annotations and the Android unigram contract."""
import re
from pathlib import Path

from opencc import OpenCC

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OVERRIDES = HERE / "overrides"
SIMP = OpenCC("t2s").convert
S2T = OpenCC("s2t").convert


def dictionary(path):
    entries = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            key, value = line.split("\t")
            entries[key] = value.split()[0]
    return entries


POETRY = dictionary(OVERRIDES / "s2t_poetry_dict.txt")
PHRASES = re.compile("|".join(map(re.escape, sorted(POETRY, key=len, reverse=True))))
SEARCH = dictionary(ROOT / "core/data/src/main/resources/shiika/TSCharacters.txt")


def pair(text, script):
    if script == "TRAD":
        return SIMP(text), text
    if script != "SIMP":
        raise ValueError(f"Unknown source_script {script}")
    parts, start = [], 0
    for match in PHRASES.finditer(text):
        parts.extend((S2T(text[start:match.start()]), POETRY[match[0]]))
        start = match.end()
    parts.append(S2T(text[start:]))
    return text, "".join(parts)


def letters(text):
    """Keep code points in the simplified edition, without punctuation or spacing."""
    return "".join(c for c in text if c.isalnum())


def tokens(text):
    return " ".join(SEARCH.get(c, c) for c in text if c.isalnum())


def token_groups(values):
    # A single private-use unicode61 token blocks matches across two aliases/collections.
    return " \ue000 ".join(tokens(s) for s in dict.fromkeys(values))


def utf16(text):
    return len(text.encode("utf-16-le")) // 2


BRACKET = re.compile(r"[（(]([^()（）]+)[）)]")
TRIGGER = re.compile(r"一作|又作|亦作|本作|或作")
VARIANT = re.compile(r"([\w·]*?)\s*(?:一作|又作|亦作|本作|或作)\s*[:：]?\s*"
                     r'[「『“"]?([\w·]+)[」』”"]?')


def parse_paragraph(text, index, is_qu):
    """Return the unconverted text. The two scripts must share UTF-16 span boundaries."""
    clean, cursor = "", 0
    spans, variants, notes = [], [], []
    for match in BRACKET.finditer(text):
        clean += text[cursor:match.start()]
        cursor = match.end()
        inner = match[1].strip()
        # Compact sung syllables or explicit 衬字 markers. Unknown fragments are audit-only.
        if is_qu and not TRIGGER.search(inner):
            filler = re.fullmatch(r"(?:[衬襯]字[：:]([\u3400-\u9fff]+)|([\u3400-\u9fff]{1,3}))", inner)
            if filler and not re.search("注|按|疑|校|原文|异文|異文|说明|說明|未知|缺字", inner):
                word = filler[1] or filler[2]
                start = utf16(clean)
                clean += word
                spans.append(dict(paragraph_index=index, start_offset=start, end_offset=utf16(clean)))
                continue
        variant = VARIANT.fullmatch(inner)
        if not variant:
            notes.append(match[0])
            continue
        base, alt = variant.groups()
        if not base:
            preceding = clean.rstrip("，。！？；、")
            candidate = preceding[-len(alt):]
            base = candidate if len(candidate) == len(alt) and candidate.isalpha() else ""
        pos = clean.rfind(base) if base else -1
        item = dict(base_text=SIMP(base), variant_text=SIMP(alt), source_note=match[0],
                    granularity="NOTE_ONLY")
        if item["base_text"] == item["variant_text"]:
            notes.append(match[0])
            continue
        if pos >= 0:
            start = utf16(clean[:pos])
            item.update(granularity="INLINE", paragraph_index=index,
                        start_offset=start, end_offset=start + utf16(base))
        variants.append(item)
    clean += text[cursor:]
    if re.search(r"[()（）]", clean):
        notes.append(clean)
        # Malformed or nested markup makes span positions unreliable. Let the
        # caller reject the record instead of silently truncating the poem.
        return None, [], [], notes
    return clean, spans, variants, notes


def featured_lines(paragraphs):
    seen = set()
    for paragraph in paragraphs:
        for sentence in re.findall(r"[^。！？；]+[。！？]", paragraph):
            line = sentence.strip()
            clauses = re.split("[，、]", line[:-1])
            if (2 <= len(clauses) <= 3
                    and all(re.fullmatch(r"[\u3400-\u9fff]{3,10}", s) for s in clauses)
                    and not re.search("[□〇○�缺]|[()（）]", line) and line not in seen):
                seen.add(line)
                yield line
