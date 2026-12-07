"""Lists freely licensed Wikimedia Commons media for background ideas (run on GitHub Actions)."""
import json, sys, urllib.parse, urllib.request
UA = {"User-Agent": "ZONTV-media-finder/1.0 (https://github.com/ZONUEC/zon-tv)"}
def api(params):
    params.update({"format": "json", "formatversion": "2"})
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    return json.loads(urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=30).read())
for q in sys.argv[1].split("|"):
    kind, query = q.split(":", 1)
    if kind == "d":
        d = api({"action": "query", "titles": "File:" + query, "prop": "imageinfo|categories", "iiprop": "extmetadata", "cllimit": 30})
        pg = d["query"]["pages"][0]
        md = ((pg.get("imageinfo") or [{}])[0]).get("extmetadata", {})
        import re as _r
        print("=====", query)
        for k in ("ImageDescription", "Artist", "LicenseShortName", "DateTimeOriginal", "Credit"):
            print(k, ":", _r.sub("<[^>]+>", "", (md.get(k) or {}).get("value", ""))[:400])
        print("cats:", [c["title"] for c in pg.get("categories", [])])
        continue
    d = api({"action": "query", "generator": "search", "gsrsearch": query + (" filetype:video" if kind == "v" else " filetype:audio" if kind == "a" else " filetype:bitmap"),
             "gsrnamespace": 6, "gsrlimit": 40, "prop": "imageinfo", "iiprop": "url|size|mime|extmetadata", "iiurlwidth": 1920})
    print("=====", kind, query)
    for p in (d.get("query") or {}).get("pages", []):
        ii = (p.get("imageinfo") or [{}])[0]
        md = ii.get("extmetadata") or {}
        lic = (md.get("LicenseShortName") or {}).get("value", "")
        w, h = ii.get("width", 0), ii.get("height", 0)
        if kind == "i" and (w < 1800 or w < h):
            continue
        if kind == "v" and w < 1000:
            continue
        import re as _re
        art = _re.sub("<[^>]+>", "", (md.get("Artist") or {}).get("value", ""))[:40]
        print(f"{p['title']} | {w}x{h} | {lic} | {ii.get('duration','')} | {art}")
