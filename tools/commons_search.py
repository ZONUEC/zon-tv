"""Lists freely licensed Wikimedia Commons media for background ideas (run on GitHub Actions)."""
import json, sys, urllib.parse, urllib.request
UA = {"User-Agent": "ZONTV-media-finder/1.0 (https://github.com/ZONUEC/zon-tv)"}
def api(params):
    params.update({"format": "json", "formatversion": "2"})
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    return json.loads(urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=30).read())
for q in sys.argv[1].split("|"):
    kind, query = q.split(":", 1)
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
