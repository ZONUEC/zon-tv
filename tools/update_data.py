"""Fetches today's football matches (ESPN public scoreboard) and Saudi Google Trends,
and writes small JSON files the TV app reads. Runs on GitHub Actions on a schedule,
so TVs never talk to these services directly (old TVs fail on many HTTPS sites)."""
import json
import re
import os
import sys
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone

OUT = sys.argv[1] if len(sys.argv) > 1 else "out"
os.makedirs(OUT, exist_ok=True)
UA = {"User-Agent": "Mozilla/5.0 (X11; Linux x86_64) ZONTV-data/1.0"}

LEAGUES = [
    ("ksa.1", "دوري روشن", True),
    ("ksa.kings.cup", "كأس الملك", True),
    ("afc.champions", "أبطال آسيا للنخبة", False),
    ("uefa.champions", "دوري أبطال أوروبا", False),
    ("eng.1", "الدوري الإنجليزي", False),
    ("esp.1", "الدوري الإسباني", False),
    ("ita.1", "الدوري الإيطالي", False),
    ("ger.1", "الدوري الألماني", False),
    ("fra.1", "الدوري الفرنسي", False),
]


def get(url):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=25) as r:
        return r.read()


def matches():
    now = datetime.now(timezone.utc)
    days = [(now + timedelta(days=d)).strftime("%Y%m%d") for d in (-1, 0, 1)]
    out, ok, seen = [], 0, set()
    for slug, name, saudi in LEAGUES:
        base = f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/scoreboard"
        got = False
        for q in [f"?dates={d}" for d in days] + [""]:
            try:
                data = json.loads(get(base + q))
            except Exception as e:
                print("fetch failed", slug, q, e)
                continue
            got = True
            for e in data.get("events", []):
                if e.get("id") in seen:
                    continue
                seen.add(e.get("id"))
                comp = (e.get("competitions") or [{}])[0]
                cs = comp.get("competitors") or []
                home = next((c for c in cs if c.get("homeAway") == "home"), cs[0] if cs else {})
                away = next((c for c in cs if c.get("homeAway") == "away"), cs[1] if len(cs) > 1 else {})
                st = (e.get("status") or {}).get("type") or {}
                out.append({
                    "lg": name, "saudi": saudi, "ts": e.get("date"),
                    "state": st.get("state", "pre"),
                    "clock": (e.get("status") or {}).get("displayClock", ""),
                    "h": (home.get("team") or {}).get("displayName", ""),
                    "a": (away.get("team") or {}).get("displayName", ""),
                    "hs": home.get("score", ""), "as": away.get("score", ""),
                })
            if q == "" and got:
                break
        ok += 1 if got else 0
    print("leagues ok:", ok, "events:", len(out))
    if ok == 0:
        raise SystemExit("no league could be fetched")
    return {"updated": now.isoformat(), "events": out}


def trends():
    raw = get("https://trends.google.com/trending/rss?geo=SA")
    root = ET.fromstring(raw)
    ns = {"ht": "https://trends.google.com/trending/rss"}
    items = []
    for it in root.iter("item"):
        title = (it.findtext("title") or "").strip()
        traffic = (it.findtext("ht:approx_traffic", default="", namespaces=ns) or "").strip()
        news = it.find("ht:news_item", ns)
        headline = (news.findtext("ht:news_item_title", default="", namespaces=ns) if news is not None else "").strip()
        if title:
            items.append({"t": title, "n": headline, "v": traffic})
    print("trends:", len(items))
    return {"updated": datetime.now(timezone.utc).isoformat(), "items": items[:15]}


CHANNELS = {
    "makkah": "@saudiqurantv",
    "madinah": "channel/UCROKYPep-UuODNwyipe6JMw",
    "ekhbariya": "@SaudiNewsTV",
    "saudi": "@SaudiChannelOne",
    "arabiya": "@AlArabiya",
    "sbc": "channel/UCfG0mfIwxrZn1MjsA994oAg",
    }
YT_HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36",
    "Accept-Language": "ar,en;q=0.8",
    "Cookie": "CONSENT=YES+1; SOCS=CAI",
}


def live_ids():
    out = {}
    for key, path in CHANNELS.items():
        try:
            req = urllib.request.Request(f"https://www.youtube.com/{path}/live", headers=YT_HEADERS)
            html = urllib.request.urlopen(req, timeout=25).read().decode("utf-8", "ignore")
        except Exception as e:
            print("live failed", key, e)
            continue
        vid = None
        for pat in (r'"videoDetails":\{"videoId":"([\w-]{11})"',
                    r'<link rel="canonical" href="https://www\.youtube\.com/watch\?v=([\w-]{11})"',
                    r'<meta property="og:url" content="https://www\.youtube\.com/watch\?v=([\w-]{11})"'):
            m = re.search(pat, html)
            if m:
                vid = m.group(1)
                break
        is_live = '"isLiveNow":true' in html or '"isLive":true' in html
        if vid and is_live:
            t = re.search(r'<meta name="title" content="([^"]*)"', html)
            out[key] = {"v": vid, "t": t.group(1) if t else ""}
        title = re.search(r"<title>([^<]*)</title>", html)
        print("page", key, title.group(1)[:80] if title else "", "| canon:", (re.search(r'rel="canonical" href="([^"]+)"', html) or [None, ""])[1])
        print("live", key, out.get(key, {}).get("v", "-"), "live" if is_live else "not live")
    return {"updated": datetime.now(timezone.utc).isoformat(), "live": out}


def write(name, obj):
    with open(os.path.join(OUT, name), "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, separators=(",", ":"))


if __name__ == "__main__":
    try:
        write("matches.json", matches())
    except SystemExit as e:
        print("matches skipped:", e)
    try:
        write("live.json", live_ids())
    except Exception as e:
        print("live skipped:", e)
    try:
        write("trends.json", trends())
    except Exception as e:
        print("trends skipped:", e)
