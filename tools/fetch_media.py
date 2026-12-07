"""Downloads freely licensed backgrounds from Wikimedia Commons and makes TV-friendly files:
videos -> 1280x720 H.264 MP4 (20 s loop, no sound), images -> 1920x1080 JPEG, plus small thumbnails.
Writes site/media/manifest.json with author and license for the credits screen."""
import json, os, re, subprocess, urllib.parse, urllib.request

OUT = "site/media"
UA = {"User-Agent": "ZONTV-media/1.0 (https://github.com/ZONUEC/zon-tv)"}
M = [
    # id, category, kind, Commons title, start second
    ("fire2", "fire", "v", "Fireplace 1 2021-02-14.webm", 0),
    ("fire3", "fire", "v", "Fire pit 1 2017-11-21.webm", 0),
    ("makkah1", "makkah", "v", "Kaaba at Night (video) - Sep 28, 2016.webm", 5),
    ("makkah2", "makkah", "v", "Great Mosque of Mecca (4k video) - May 27, 2014.webm", 5),
    ("makkah3", "makkah", "v", "Makkah Al-Mukarramah -Kaaba- Ramadan 2016.webm", 10),
    ("makkah4", "makkah", "i", "Masjid al-Haram 2022.jpg", 0),
    ("madinah1", "madinah", "i", "Wide shot of the Green Dome at The Prophet's Mosque (Al Masjid-e-Nabawi).jpg", 0),
    ("madinah2", "madinah", "i", "Al-Masjid An-Nabawi (Bird's Eye View).jpg", 0),
    ("madinah3", "madinah", "i", "Masjid Al Nabawi (17948287651).jpg", 0),
    ("nature1", "nature", "v", "Calmly waving grass and flowers.ogv", 0),
    ("nature2", "nature", "v", "Delaneys Falls.webm", 3),
    ("nature4", "nature", "v", "Waves crashing on rocks off Beach 4, Kalaloch Beach, Washington 01.webm", 5),
    ("nature6", "nature", "v", "Mojave Desert Sunset (40480403760).webm", 0),
    ("saudi1", "saudi", "i", "Elephant rock, Al-'Ula.jpg", 0),
    ("saudi2", "saudi", "i", "AlUla Hot Air Balloon (2023).jpg", 0),
    ("saudi3", "saudi", "i", "Al Ula (6708183213).jpg", 0),
    ("saudi4", "saudi", "i", "Clouds above the sand (8398897171).jpg", 0),
    ("saudi5", "saudi", "i", "View of the camels from the top of the sand dune (12465156114).jpg", 0),
    ("adhan1", "adhan", "a", "Beautiful adhan.ogg", 0),
    ("adhan2", "adhan", "a", "The Adhan - Muslim Call to Prayer - Aaqib Azeez.mp3", 0),
    ("adhan3", "adhan", "a", "Azan.ogg", 0),
]


def api(params):
    params.update({"format": "json", "formatversion": "2", "action": "query"})
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    return json.loads(urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read())


def download(url, path):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=600) as r, open(path, "wb") as f:
        while True:
            b = r.read(1 << 20)
            if not b:
                break
            f.write(b)


def ff(*args):
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", *args], check=True)


def clean(html):
    return re.sub(r"\s+", " ", re.sub("<[^>]+>", "", html or "")).strip()


os.makedirs(OUT, exist_ok=True)
manifest = []
for mid, cat, kind, title, start in M:
    try:
        d = api({"titles": "File:" + title, "prop": "imageinfo", "iiprop": "url|extmetadata", "iiurlwidth": 2560})
        ii = d["query"]["pages"][0]["imageinfo"][0]
        md = ii.get("extmetadata", {})
        src = os.path.join("/tmp", mid + "_src")
        if kind == "a":
            download(ii["url"], src)
            ff("-i", src, "-vn", "-ac", "1", "-ar", "44100", "-b:a", "96k", f"{OUT}/{mid}.mp3")
            file = f"{mid}.mp3"
        elif kind == "v":
            download(ii["url"], src)
            ff("-ss", str(start), "-i", src, "-t", "20", "-an",
               "-vf", "scale=1280:720:force_original_aspect_ratio=increase,crop=1280:720,fps=25",
               "-c:v", "libx264", "-profile:v", "main", "-level", "3.1", "-pix_fmt", "yuv420p",
               "-crf", "27", "-preset", "slow", "-movflags", "+faststart", f"{OUT}/{mid}.mp4")
            ff("-ss", str(start + 2), "-i", src, "-frames:v", "1",
               "-vf", "scale=480:270:force_original_aspect_ratio=increase,crop=480:270", "-q:v", "4", f"{OUT}/{mid}_t.jpg")
            file = f"{mid}.mp4"
        else:
            download(ii.get("thumburl") or ii["url"], src)
            ff("-i", src, "-vf", "scale=1920:1080:force_original_aspect_ratio=increase,crop=1920:1080", "-q:v", "3", f"{OUT}/{mid}.jpg")
            ff("-i", src, "-vf", "scale=480:270:force_original_aspect_ratio=increase,crop=480:270", "-q:v", "4", f"{OUT}/{mid}_t.jpg")
            file = f"{mid}.jpg"
        os.remove(src)
        manifest.append({
            "id": mid, "cat": cat, "kind": {"v": "video", "a": "audio"}.get(kind, "image"), "file": file, "thumb": "" if kind == "a" else f"{mid}_t.jpg",
            "title": title.rsplit(".", 1)[0], "author": clean(md.get("Artist", {}).get("value"))[:80],
            "license": clean(md.get("LicenseShortName", {}).get("value")),
            "source": "https://commons.wikimedia.org/wiki/File:" + urllib.parse.quote(title.replace(" ", "_")),
        })
        print("ok", mid, os.path.getsize(f"{OUT}/{file}") // 1024, "KB")
    except Exception as e:
        print("FAILED", mid, title, e)

with open(f"{OUT}/manifest.json", "w", encoding="utf-8") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=1)
print("total", len(manifest))
