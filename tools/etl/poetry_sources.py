"""Recreate the reviewed Mao prefaces from the locked source. No raw notes are admitted."""
import json
import re
import zipfile
from urllib.parse import quote

from compliance import REGISTRY, fetch, registered_packs
from import_curated_corpus import digest, fetch as curated_fetch, load
from text_rules import HERE, OVERRIDES, SIMP, tokens

PREFACES = HERE / "raw/mao_prefaces.json"


def poetry_pack(key):
    pack = registered_packs(REGISTRY).get(key)
    if not pack:
        raise ValueError(f"Missing R7 license binding: {key}")
    license_name = "MIT" if key == "chinese-poetry-full" else "Public Domain"
    if (pack.get("category") != "poetry" or pack["license"] != license_name
            or (key.startswith("kr") and not pack.get("source_author"))
            or not re.fullmatch("[0-9a-f]{40}", pack["commit"])
            or not re.fullmatch("[0-9a-f]{64}", pack["sha256"])
            or pack["allow_public_domain_notes"] is not False):
        raise ValueError(f"Invalid poetry source lock: {key}")
    return pack


def canonical(rows):
    return json.dumps(rows, ensure_ascii=False, indent=2).encode("utf-8")


def reviewed_prefaces():
    pack = poetry_pack("mao-shi")
    rows = load(PREFACES)
    if digest(canonical(rows)) != pack["extract_sha256"] or len(rows) != 305:
        raise ValueError("Unreviewed Mao prefaces")
    return rows


def prefaces(z):
    for name in sorted(z.namelist()):
        if not name.endswith(".txt"):
            continue
        raw = z.read(name).decode("utf-8")
        raw = re.sub(r"<pb:[^>]*>|¶", "", raw)
        raw = re.sub(r"\n+(?:# (?:src|dating):[^\n]*\n)+", "\n", raw)
        for m in re.finditer(r"^(\d+)《([^》]+)》\s*\n((?:《|綢繆、)[^\n]*(?:\n[^\n#]+)*)\n\n", raw, re.M):
            number, title, text = m.groups()
            yield int(number), title, re.sub(r"\s", "", text)


def extract(z, shijing):
    # The two editions share the Mao numbering, including repeated titles.
    variants = {"芣苢": "芣苡", "殷其靁": "殷其雷", "野有死麇": "野有死麕", "著": "着",
                "常棣": "棠棣", "鴻鴈": "鸿雁", "緜蠻": "绵蛮", "緜": "绵"}
    rows = {}
    for num, title, text in prefaces(z):
        poem = shijing[num - 1]
        if (num != len(rows) + 1 or SIMP(variants.get(title, title)) != SIMP(poem["title"])
                or not text.endswith(("。", "！")) or re.search(r"[#<>¶A-Za-z0-9]", text)):
            raise ValueError(f"Review Mao {num}: {title}")
        source = {6: "sample:101", 91: "sample:102"}.get(num)
        if not source:
            source = "cp:" + digest(tokens("".join(poem["content"])).encode())[:32]
        rows[source] = text
    return rows


if __name__ == "__main__":
    pack = poetry_pack("mao-shi")
    with zipfile.ZipFile(fetch(pack, HERE / "output/cache")) as z:
        source = "诗经/shijing.json"
        cp = registered_packs()["chinese-poetry"]
        url = f"https://raw.githubusercontent.com/chinese-poetry/chinese-poetry/{cp['commit']}/" + quote(source)
        checksum = load(OVERRIDES / "curated_files.json")[source]
        shijing = json.loads(curated_fetch("shijing.json", url, lambda raw: digest(raw) == checksum))
        data = canonical(extract(z, shijing))
    if digest(data) != pack["extract_sha256"]:
        raise ValueError("Extract does not match review")
    PREFACES.write_bytes(data + b"\n")
