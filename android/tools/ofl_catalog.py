"""Turn the verified OFL manifest into on-demand Android catalogue entries."""
import csv
import re
from pathlib import Path, PurePosixPath
from urllib.parse import unquote, urlsplit

ASSET_REF = "8fbdbbbb272fabd88bfb4a6f0b348dfd563d93e2"
UPSTREAM_REF = "99c71a05dd6b9e1224bd42d3ecef52ad91f72f65"
SECTIONS = {
    "SC": ("简体中文（已核实）", None),
    "CJK": ("东亚字体", None),
    "Multiscript": ("多文字字体", None),
    "Sans": ("无衬线 / 界面", "无衬线"),
    "Serif": ("衬线 / 阅读", "衬线"),
    "Display": ("展示 / 海报", "展示"),
    "Handwriting": ("手写 / 书法", "手写"),
    "Mono": ("等宽 / 编程", "等宽"),
}
SC_NAMES = {
    "liujianmaocao": ("刘建毛草", "Liu Jian Mao Cao"),
    "longcang": ("龙藏体", "Long Cang"),
    "mashanzheng": ("马善政楷书", "Ma Shan Zheng"),
    "wdxllubrifontsc": ("WDXL 润笔字体（简体）", "WDXL Lubrifont SC"),
    "zcoolkuaile": ("站酷快乐体", "ZCOOL KuaiLe"),
    "zcoolqingkehuangyou": ("站酷庆科黄油体", "ZCOOL QingKe HuangYou"),
    "zcoolxiaowei": ("站酷小薇体", "ZCOOL XiaoWei"),
    "zhimangxing": ("志莽行书", "Zhi Mang Xing"),
}
# Translate only advertised coverage, not a guess based on CJK grouping or font name.
COVERAGE = {
    "拉丁文": (("拉丁字母",), ("English",)),
    "扩展拉丁文": (("拉丁字母",), ()),
    "越南语": (("拉丁字母",), ("Tiếng Việt",)),
    "日文": (("假名", "汉字"), ("日本語",)),
    "韩文": (("谚文",), ("한국어",)),
    "繁中": (("汉字",), ("中文（繁體）",)),
    "西里尔": (("西里尔字母",), ("Русский",)),
    "cyrillic-ext": (("西里尔字母",), ()),
    "希腊文": (("希腊字母",), ("Ελληνικά",)),
    "greek-ext": (("希腊字母",), ()),
    "阿拉伯文": (("阿拉伯字母",), ("العربية",)),
    "GB2312 一级 3,755/3,755": (("汉字",), ("中文（简体）",)),
}


def read_ofl(index: Path) -> list[dict]:
    families = []
    ids = set()
    names = set()
    with index.open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            path = PurePosixPath(row["path"])
            section, slug, filename = path.parts
            if (section not in SECTIONS or not re.fullmatch(r"[a-z0-9]+", slug)
                    or path.suffix.lower() != ".ttf" or row["license_path"] != str(path.with_name("OFL.txt"))
                    or not re.fullmatch(r"[0-9a-f]{64}", row["sha256"]) or int(row["size"]) <= 0):
                raise ValueError(f"Invalid OFL manifest row: {path}")
            upstream = urlsplit(row["upstream"])
            up_prefix = f"/google/fonts/blob/{UPSTREAM_REF}/"
            if (upstream.scheme != "https" or upstream.netloc != "github.com"
                    or not upstream.path.startswith(up_prefix) or upstream.query or upstream.fragment):
                raise ValueError(f"Invalid upstream path for {path}")
            mirror = PurePosixPath(unquote(upstream.path[len(up_prefix):]))
            if mirror.name != filename or ".." in mirror.parts:
                raise ValueError(f"Invalid mirror for {path}")
            name, english = SC_NAMES[slug] if section == "SC" else (row["family"], row["family"])
            family_id = f"ofl-{slug}"
            if family_id in ids or english.casefold() in names:
                raise ValueError(f"Duplicate OFL family: {name}")
            ids.add(family_id)
            names.add(english.casefold())
            subsets = row["subsets"].split(", ")
            scripts, languages = set(), set()
            for subset in subsets:
                bases, localized = COVERAGE.get(subset, ((), ()))
                scripts.update(bases)
                languages.update(localized)
            if ("中文（简体）" in languages) != (section == "SC"):
                raise ValueError(f"Unexpected GB2312 evidence for {path}")
            variable = bool(re.search(r"\[(?:[^\]]*,)?wght(?:,[^\]]*)?\]", filename))
            italic = "italic" in filename.lower()
            families.append({
                "id": family_id, "name": name, "nameEn": english, "group": "ofl",
                "section": f"ofl-{section.lower()}", "tags": [row["category"], *subsets],
                "summary": f"开源原版 TrueType 字体。字集：{row['subsets']}。",
                "license": "SIL Open Font License 1.1（OFL）",
                "licenseUrl": f"https://github.com/ichiyotsu/Tokifonts/blob/{ASSET_REF}/Fonts/OFL/{row['license_path']}",
                "languageInfo": {"scripts": sorted(scripts), "languages": sorted(languages), "category": SECTIONS[section][1]},
                "sources": ["Tokifonts", "Google Fonts"],
                "faces": [{
                    "id": family_id, "fileName": filename, "exportName": filename, "format": "ttf",
                    "bytes": int(row["size"]), "sha256": row["sha256"], "repo": "ichiyotsu/Tokifonts",
                    "ref": ASSET_REF, "path": "Fonts/OFL/" + str(path), "mirrorRepo": "google/fonts",
                    "mirrorRef": UPSTREAM_REF, "mirrorPath": str(mirror), "weight": 400,
                    "weightName": "Variable" if variable else "Regular",
                    "weightLabel": "可变" if variable else "常规", "variable": variable, "italic": italic,
                }],
            })
    return families
