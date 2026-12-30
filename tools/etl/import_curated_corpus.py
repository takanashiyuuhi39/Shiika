"""Rebuild and publish the curated APK asset. Only output/cache holds upstream files.

Run with Python 3.13 and requirements.txt. The first run needs HTTPS access.
The pinned checksums and the reviewed selection are inputs, never regenerated here.
"""
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import quote
from urllib.request import Request, urlopen

from text_rules import HERE, OVERRIDES, SIMP, tokens

CACHE = HERE / "output" / "cache"
SONG_NORTH = "晏殊 晏几道 柳永 秦观 欧阳修 王安石 范仲淹 周邦彦 贺铸 张先".split()
SONG_SOUTH = "陆游 辛弃疾 姜夔 吴文英 史达祖 蒋捷 范成大 张孝祥 刘克庄 岳飞".split()
GENRES = {(5, 4): "五言绝句", (7, 4): "七言绝句", (5, 8): "五言律诗", (7, 8): "七言律诗"}


def load(path):
    return json.loads(path.read_bytes())


def digest(data):
    return hashlib.sha256(data).hexdigest()


def fetch(name, url, validate):
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / name
    if path.exists():
        data = path.read_bytes()
        if validate(data):
            return data
    print("GET", url, flush=True)
    request = Request(url, headers={"User-Agent": "ShiikaETL/1.0 (offline poetry reader; public-domain text verification)"})
    with urlopen(request, timeout=45) as response:
        data = response.read()
    if not validate(data):
        raise ValueError(f"Source changed: {url}")
    path.write_bytes(data)
    return data


def classics():
    packs = load(OVERRIDES / "source_packs.json")
    commit = next(pack["commit"] for pack in packs if pack["pack_id"] == "chinese-poetry")
    base = f"https://raw.githubusercontent.com/chinese-poetry/chinese-poetry/{commit}/"
    for path, checksum in load(OVERRIDES / "curated_files.json").items():
        name = Path(path).name
        data = json.loads(fetch(name, base + quote(path), lambda raw: digest(raw) == checksum))
        if name == "shijing.json":
            for item in data:
                if item["title"] not in ("桃夭", "子衿"):
                    yield dict(dynasty="先秦", author="佚名", title=item["title"], genre="四言诗",
                               paragraphs=item["content"],
                               collections=[dict(name="诗经", note=item["chapter"] + "·" + item["section"])])
        elif name == "chuci.json":
            for item in data:
                if item["section"] in ("九章", "九歌", "离骚", "天问", "远游"):
                    yield dict(dynasty="先秦", author=item["author"], genre="古体诗",
                               title=item["title"], collections=["楚辞"],
                               paragraphs=[p.replace("?", "？") for p in item["content"]])
        elif name == "tangshisanbaishou.json":
            for group in data["content"]:
                genre = SIMP(group["type"]).replace("五言古诗", "古体诗").replace("七言古诗", "古体诗")
                for item in group["content"]:
                    title = item["chapter"]
                    # The first two are hand-edited samples. OpenCC maps 壈 and 摐
                    # in the latter two poems to supplementary characters, breaking R1.
                    if title in ("秋夕", "登鸛雀樓", "丹青引贈曹霸將軍", "燕歌行"):
                        continue
                    # Some editorial parentheses are split across several array entries.
                    body = "".join(item["paragraphs"]).translate(str.maketrans(",?!", "，？！"))
                    if title == "靜夜思":
                        body = body.replace("地上霜，", "地上霜。")
                    body = re.sub(r"([。？！])\s*([（(][^()（）]*[）)])", r"\2\1", body)
                    yield dict(dynasty="唐", source_script="TRAD", genre=genre, author=item["author"],
                               title=title, paragraphs=body_lines(body), collections=["唐詩三百首"])
        else:
            for item in data:
                author = SIMP(item["author"].split()[0])
                if name == "宋词三百首.json":
                    if author not in SONG_NORTH + SONG_SOUTH:
                        continue
                    book = "宋词三百首"
                    epoch = "北宋" if author in SONG_NORTH else "南宋"
                elif name == "poetrys.json":
                    book, epoch = "南唐二主词", "五代十国"
                elif name.startswith("huajianji-"):
                    book = "花间集"
                    epoch = "唐" if author in ("温庭筠", "皇甫松", "薛昭蕴", "牛峤", "韦庄") else "五代十国"
                else:
                    raise ValueError(path)
                tune = SIMP(item["rhythmic"].split("・")[0])
                # Normalize mixed spelling without introducing surrogate pairs into
                # these BMP originals. Keep rare glyphs at their source width.
                paragraphs = [SIMP(line).translate(str.maketrans("𫛸𫓩𫛶", "鶗鏦鶒"))
                              for line in item["paragraphs"]]
                first = re.split(r"[，。？！、；]", paragraphs[0])[0]
                first = re.sub(r"（[^）]*）", "", first)
                if len(tune) > 1 and first:
                    yield dict(dynasty=epoch, genre="词", author=author, cipai=tune, title=tune + "·" + first,
                               paragraphs=paragraphs, notes=item.get("notes"), collections=[book])


def body_lines(body):
    return [line.strip() for line in re.split(r"(?<=[。！？])", body) if line.strip()]


def modern():
    for entry in load(OVERRIDES / "modern_review.json"):
        rev = entry["oldid"]
        page = entry["page"]

        def valid(data):
            return f'"wgRevisionId":{rev},' in data.decode()

        try:
            raw = fetch(f"{rev}.html", f"https://zh.wikisource.org/w/index.php?oldid={rev}", valid)
        except (OSError, ValueError):
            raw = fetch(f"{rev}.html", "https://zh.wikisource.org/wiki/" + quote(page), valid)
        html = raw.decode()
        if entry["author"] not in html:
            raise ValueError(f"Author mismatch: {page}")
        book = page.split("/")[0]
        if page == "日本雜事詩":
            # dt contains the poem, dd contains commentary. Never import the latter.
            volume = html.split('<h2 id="卷一">')[1].split('<h2')[0]
            poems = re.findall(r"<dt>(.*?)</dt>", volume, re.S)
        for anchor, expected in entry["sha256"].items():
            if page == "日本雜事詩":
                body = poems[int(anchor) - 1]
                title = book + "·" + body.split("，")[0]
            else:
                section = html.split(f'<h3 id="{anchor}">')[1].split("<h3")[0]
                body, = re.findall(r"<p>(.*?)</p>", section, re.S)
                body = re.sub(r"<br />|\s", "", body)
                title = re.sub("五絕|七絕|五律|七律", "", anchor)
            if digest(body.encode()) != expected:
                raise ValueError(f"Review required: {page}#{anchor}")
            clauses = re.findall(r"[\u3400-\u9fff]+", re.sub("[《》、]", "", body))
            genre = GENRES[len(clauses[0]), len(clauses)]
            yield dict(source_pack="wikisource-modern", source_id=f"ws:{page}#{anchor}",
                       dynasty="近代", author=entry["author"], death_year=entry["death_year"],
                       genre=genre, source_script="TRAD", title=title, paragraphs=body_lines(body),
                       collections=[book])


def curated_rows():
    yield from load(HERE / "sample/poems.json")
    yield from modern()
    seen = set()
    for item in classics():
        body = "".join(item["paragraphs"])
        if re.search(r"[□○�<>\[\]?]|[a-zA-Z]", body):
            continue
        # Content identity is independent of list order, tags and editorial notes.
        text = tokens(re.sub(r"[（(][^()（）]*[）)]", "", body))
        if not text or text in seen:
            continue
        seen.add(text)
        item.update(source_pack="chinese-poetry", source_id="cp:" + digest(text.encode())[:32])
        yield item


if __name__ == "__main__":
    from build_core_db import main

    main(curated_rows)
