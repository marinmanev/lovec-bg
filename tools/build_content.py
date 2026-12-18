#!/usr/bin/env python3
"""Converts content/*.txt into app/src/main/assets/content.json."""
import json, sys, pathlib

root = pathlib.Path(sys.argv[1])
sections = []
for name in ["lessons1.txt", "lessons2.txt"]:
    cur_sec = cur_top = None
    for line in (root / "content" / name).read_text(encoding="utf-8").splitlines():
        line = line.rstrip()
        if line.startswith("# "):
            n, title, hours, exam = line[2:].split("|")
            cur_sec = {"id": int(n), "title": title, "hours": int(hours), "exam": int(exam), "topics": []}
            sections.append(cur_sec)
        elif line.startswith("## "):
            cur_top = {"title": line[3:], "body": []}
            cur_sec["topics"].append(cur_top)
        elif line.strip():
            cur_top["body"].append(line)

# ---- images: photos (photos/photos.json) and track schematics (tracks/) ----
sys.path.insert(0, str(root / "tools"))
from species import SPECIES
photos = {}
for nm in ("photos.json", "photos_extra.json"):
    if (root / "photos" / nm).exists():
        photos.update(json.loads((root / "photos" / nm).read_text(encoding="utf-8-sig")))
import re as _re, shutil
img_out = root / "app/src/main/assets/img"
if img_out.exists(): shutil.rmtree(img_out)
img_out.mkdir(parents=True)
credits = []
ill = {}
for d in ("bird_illustrations", "protected_illustrations"):
    if (root / d).exists():
        for j in (root / d).glob("*.json"):
            for k, v in json.loads(j.read_text(encoding="utf-8-sig")).items():
                v["dir"] = d; ill.setdefault(k, v)
tphotos = json.loads((root / "tracks_photos" / "tracks.json").read_text(encoding="utf-8-sig")) if (root / "tracks_photos" / "tracks.json").exists() else {}
for t in sections[0]["topics"]:
    t["photos"] = []
    for cap, sci in SPECIES.get(t["title"], []):
        m = photos.get(sci)
        if m and (root / "photos" / m["file"]).exists():
            shutil.copy(root / "photos" / m["file"], img_out / m["file"])
            t["photos"].append({"f": m["file"], "cap": cap, "sci": sci})
            credits.append({"f": m["file"], "cap": cap, "sci": sci, "author": m.get("author", ""), "license": m.get("license", ""), "page": m.get("page", "")})
        il = ill.get(sci)
        if il and (root / il["dir"] / il["file"]).exists():
            shutil.copy(root / il["dir"] / il["file"], img_out / il["file"])
            t.setdefault("illus", []).append({"f": il["file"], "cap": il.get("note") or f"{cap} – илюстрация", "sci": sci})
            credits.append({"f": il["file"], "cap": il.get("note") or f"{cap} – илюстрация", "sci": sci, "author": il.get("author", ""), "license": il.get("license", ""), "page": il.get("page", "")})
        tp = tphotos.get(sci)
        if tp and (root / "tracks_photos" / tp["file"]).exists() and not t.get("trackPhotos"):
            shutil.copy(root / "tracks_photos" / tp["file"], img_out / tp["file"])
            t["trackPhotos"] = [{"f": tp["file"], "cap": tp.get("note") or f"Следа – {cap}", "sci": sci}]
            credits.append({"f": tp["file"], "cap": tp.get("note") or f"Следа – {cap}", "sci": sci, "author": tp.get("author", ""), "license": tp.get("license", ""), "page": tp.get("page", "")})
        key = _re.sub(r"[^a-z]", "_", sci.lower())
        tr = root / "tracks" / f"track_{key}.png"
        if tr.exists() and "track" not in t:
            shutil.copy(tr, img_out / tr.name)
            t["track"] = tr.name
print("illustrations", sum(len(t.get("illus", [])) for t in sections[0]["topics"]))
print("track photos", sum(len(t.get("trackPhotos", [])) for t in sections[0]["topics"]))
print("photos", sum(len(t["photos"]) for t in sections[0]["topics"]), "tracks", sum(1 for t in sections[0]["topics"] if "track" in t))

questions = []
sec = None
q = None
for line in (root / "content" / "questions.txt").read_text(encoding="utf-8").splitlines():
    line = line.rstrip()
    if not line:
        continue
    tag, text = line[0], line[2:]
    if tag == "#":
        sec = int(text)
    elif tag == "?":
        q = {"s": sec, "q": text, "a": [], "e": ""}
        questions.append(q)
    elif tag == "+":
        q["a"].insert(0, text)
    elif tag == "-":
        q["a"].append(text)
    elif tag == "!":
        q["e"] = text
    else:
        raise SystemExit(f"bad line: {line}")

for i, q in enumerate(questions):
    assert len(q["a"]) == 4, q
    q["id"] = i
counts = {}
for q in questions:
    counts[q["s"]] = counts.get(q["s"], 0) + 1
for s in sections:
    assert counts.get(s["id"], 0) >= s["exam"], (s["title"], counts.get(s["id"]))
    print(s["id"], s["title"], "topics:", len(s["topics"]), "questions:", counts.get(s["id"]), "exam:", s["exam"])
print("total questions", len(questions))
import html as _html
for c in credits:
    for k in ("author", "license", "cap"):
        c[k] = _html.unescape(_html.unescape(c.get(k, "")))
out = root / "app/src/main/assets/content.json"
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps({"sections": sections, "questions": questions, "credits": credits}, ensure_ascii=False), encoding="utf-8")
