import json, sys, re, time, urllib.request, urllib.parse, pathlib, html
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from species import SPECIES
UA = {"User-Agent": "HunterBGStudyApp/1.0 (educational offline app)"}
API = "https://commons.wikimedia.org/w/api.php?"
out = pathlib.Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
override = json.loads(pathlib.Path(sys.argv[2]).read_text()) if len(sys.argv) > 2 else {}
def get(params):
    params["format"] = "json"
    for i in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(API + urllib.parse.urlencode(params), headers=UA), timeout=30) as r:
                return json.load(r)
        except Exception as e:
            time.sleep(3 * (i + 1)); err = e
    raise err
BAD = re.compile(r"map|range|distribution|skull|skelet|illustrat|drawing|naumann|egg|stamp|coin|track|footprint|\.svg|\.png|\.gif|\.tif|\.webm|\.ogg|\.ogv", re.I)
def candidates(sci):
    r = get({"action": "query", "titles": sci, "prop": "images", "imlimit": "100", "redirects": "1"})
    files = []
    for p in r["query"]["pages"].values():
        files += [i["title"] for i in p.get("images", [])]
    # keep gallery order via parse of wikitext order
    r2 = get({"action": "parse", "page": sci, "prop": "images", "redirects": "1"})
    order = ["File:" + x.replace("_", " ") for x in r2.get("parse", {}).get("images", [])]
    ordered = [f for f in order if f in files] or files
    return [f for f in ordered if not BAD.search(f)]
meta = {}
for topic, lst in SPECIES.items():
    for cap, sci in lst:
        fname = re.sub(r"[^a-z]", "_", sci.lower()) + ".jpg"
        old = json.loads((out.parent / "photos.json").read_text()) if (out.parent / "photos.json").exists() else {}
        if sci in old and (out / fname).exists() and sci not in override:
            meta[sci] = old[sci]; continue
        title = override.get(sci) or (candidates(sci) or [None])[0]
        if not title:
            print("NO IMAGE", sci); continue
        ii = get({"action": "query", "titles": title, "prop": "imageinfo", "iiprop": "url|extmetadata|size", "iiurlwidth": "720"})
        info = list(ii["query"]["pages"].values())[0]["imageinfo"][0]
        em = info["extmetadata"]
        strip = lambda s: html.unescape(re.sub("<[^>]+>", "", s or "")).strip()
        lic = strip(em.get("LicenseShortName", {}).get("value"))
        artist = strip(em.get("Artist", {}).get("value"))
        url = info["thumburl"].replace("https://thumb.wikimedia.org/", "https://upload.wikimedia.org/")
        data = None
        for attempt in range(6):
            try:
                data = urllib.request.urlopen(urllib.request.Request(url if attempt < 3 else info["url"], headers=UA), timeout=120).read(); break
            except Exception as e:
                print("retry", sci, e); time.sleep(5 * (attempt + 1))
        if data is None: continue
        from PIL import Image; import io
        im = Image.open(io.BytesIO(data)).convert("RGB"); im.thumbnail((720, 720))
        im.save(out / fname, "JPEG", quality=78, optimize=True)
        meta[sci] = {"file": fname, "caption": cap, "title": title, "author": artist, "license": lic, "page": info["descriptionurl"]}
        print(sci, "|", title, "|", lic, "|", artist[:40])
        time.sleep(2)
        (out.parent / "photos.json").write_text(json.dumps(meta, ensure_ascii=False, indent=1))
(out.parent / "photos.json").write_text(json.dumps(meta, ensure_ascii=False, indent=1))
