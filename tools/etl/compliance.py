"""Source locks, admission rules and per-build audit."""
import hashlib
import json
import re
import subprocess
from collections import Counter, defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory

from text_rules import HERE, OVERRIDES, ROOT

REGISTRY = HERE / "source_packs.json"
MAX_DEATH_YEAR = 1955
FIELDS = ("notes", "translation", "appreciation")


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def fetch(pack, cache):
    url = pack["download"]
    repo = pack["repo_or_url"].removeprefix("https://github.com/")
    commit = pack["commit"]
    if not re.fullmatch("[0-9a-f]{40}", commit) or not re.fullmatch("[0-9a-f]{64}", pack["sha256"]):
        raise ValueError(f"Invalid source lock: {pack['pack_id']}")
    if not (url.startswith(f"https://raw.githubusercontent.com/{repo}/{commit}/")
            or url == f"https://codeload.github.com/{repo}/zip/{commit}"):
        raise ValueError(f"Unregistered source URL: {url}")
    cache.mkdir(parents=True, exist_ok=True)
    target = cache / pack["sha256"]
    if target.is_file() and digest(target) == pack["sha256"]:
        return target
    print("Downloading", pack["name"], flush=True)
    with TemporaryDirectory(dir=cache) as directory:
        temp = Path(directory) / "download"
        subprocess.run(["java", str(HERE / "FetchDictionary.java"), url, str(temp)], check=True)
        if digest(temp) != pack["sha256"]:
            raise ValueError(f"Source SHA-256 mismatch: {url}")
        temp.replace(target)
    return target


def registered_packs(registry=OVERRIDES / "source_packs.json"):
    packs = json.loads(registry.read_text("utf-8"))
    license_file = ROOT / "THIRD_PARTY_LICENSES.md"
    if not license_file.is_file():
        return {}
    doc = license_file.read_text("utf-8").splitlines()
    result = {}
    for pack in packs:
        if not all(pack.get(field) for field in ("pack_id", "name", "license", "license_doc_anchor", "repo_or_url")):
            continue
        key = pack["pack_id"]
        anchor = '<a id="' + pack["license_doc_anchor"] + '"></a>'
        rows = [line for line in doc if line.startswith("|") and anchor in line]
        if len(rows) != 1:
            continue
        cells = rows[0].split("|")[1:-1]
        if (len(cells) == 8 and f"{anchor}`{key}`" in cells[0]
                and pack.get("commit", "") in cells[0]
                and (not pack.get("source_author") or
                     (pack["source_author"] == cells[2].strip() and pack["name"] in cells[0]))
                and f"({pack['repo_or_url']})" in cells[3]
                and re.search(r"(?<![A-Za-z])" + re.escape(pack["license"]) + r"(?![A-Za-z])", cells[4])):
            if key in result:
                raise ValueError(f"Duplicate source pack: {key}")
            result[key] = pack
    return result


def dictionary_packs():
    return {k: p for k, p in registered_packs(REGISTRY).items()
            if p.get("category", "dictionary") == "dictionary"}


def identifier(value):
    return value if isinstance(value, str) and value and not re.search(r"\s", value) else ""


def rejection(row, modern, cutoff):
    year = row.get("year")
    if year is not None:
        if not re.fullmatch(r"-?[0-9]{1,4}", str(year)) or not int(year):
            return "invalid_work_year"
        if int(year) > 1949:
            return "post_1949"
    if any(int(y) > 1949 for y in re.findall(r"[0-9]{4,}", str(row.get("year_hint", "")))):
        return "post_1949"
    if modern:
        death = row.get("death_year")
        if not re.fullmatch(r"[1-9][0-9]{0,3}", str(death)):
            return "missing_death_year"
        if int(death) > min(MAX_DEATH_YEAR, cutoff):
            return "death_year_exceeded"
        if year is None and int(death) > 1949:
            return "unknown_work_year"
        if year is not None and int(year) > int(death):
            return "posthumous_work_year"
    if not (row.get("author") or "").strip():
        return "missing_author"
    if not (row.get("title") or "").strip() or not row.get("paragraphs"):
        return "missing_text"


class Audit:
    def __init__(self):
        self.packs = registered_packs()
        self.totals = defaultdict(Counter)
        self.reasons = Counter()
        self.stripped = Counter()
        self.modern = []

    def prepare(self, row):
        pack = identifier(row.get("source_pack"))
        self.totals[pack]["input"] += 1
        policy = self.packs.get(pack)
        if not policy or policy.get("allow_public_domain_notes") is not True:
            for field in FIELDS:
                if row.get(field):
                    self.stripped[field] += 1
                row[field] = None
        if not pack:
            return "missing_source_pack"
        if not policy:
            return "unregistered_source_pack"
        if not identifier(row.get("source_id")):
            return "missing_source_id"

    def accept(self, row, key, modern):
        pack = row["source_pack"]
        self.totals[pack]["accepted"] += 1
        if modern:
            self.modern.append((key, row["title"], row["author"], row["death_year"], pack, row["source_id"]))

    def write(self, path, cutoff):
        def table(header, rows):
            def line(values):
                return "| " + " | ".join(str(v).replace("|", r"\|").replace("\n", " ") for v in values) + " |"
            return [line(header), line(["---"] * len(header)), *map(line, rows), ""]

        total = sum(c["input"] for c in self.totals.values())
        accepted = sum(c["accepted"] for c in self.totals.values())
        merged = sum(c["merged_variant"] for c in self.totals.values())
        rejected = sum(self.reasons.values())
        assert total == accepted + merged + rejected
        merge_summary = f"，归并异本 {merged}" if merged else ""
        lines = [
            "# 拾叶语料合规审计", "",
            f"总输入 {total}，入库 {accepted}{merge_summary}，拒收 {rejected}。近代诗 {len(self.modern)} 首。",
            f"作者卒年上限 {min(cutoff, MAX_DEATH_YEAR)}，创作年上限 1949。", "",
            "## 按来源统计", "",
            *table(["source_pack", "输入", "入库", "merged_variant", "拒收"],
                   ((k or "（缺失）", c["input"], c["accepted"], c["merged_variant"],
                     c["input"] - c["accepted"] - c["merged_variant"])
                    for k, c in sorted(self.totals.items()))),
            "## 拒收原因（每条记首个原因）", "",
            *table(["原因", "条数"], sorted(self.reasons.items()) or [("无", 0)]),
            "## 默认剥离（按输入非空字段计）", "",
            *table(FIELDS, [[self.stripped[k] for k in FIELDS]]),
            "## 入库近代诗逐首核验", "",
            *table(["poem_id", "诗题", "作者", "death_year", "source_pack", "source_id"], sorted(self.modern)),
        ]
        path.write_text("\n".join(lines), encoding="utf-8")
