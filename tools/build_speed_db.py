#!/usr/bin/env python3
"""
Build the offline speed-limit database used by the Mpora app (Layers 1 and 2).

Input : OpenStreetMap data for the bounding box below, either
          - downloaded tile by tile from the OpenStreetMap API (default, fine for one city), or
          - read from a local .osm.pbf extract (needs `pip install osmium`; use for larger regions)
Output: android/app/src/main/assets/speed_limits.json

    python tools/build_speed_db.py            # OSM API tiles
    python tools/build_speed_db.py file.osm.pbf

Layer 1 (zones): schools, hospitals, markets, places of worship, ... become circles with a 30 km/h limit
          (Traffic and Road Safety (Prescription of Speed Limits) Regulations, 2024: 30 km/h on
          urban roads with high pedestrian activity).
Layer 2 (roads): named/classified roads with an optional OSM `maxspeed`. The app applies the
          statutory rules (50 km/h built-up, 80 km/h open road) when `maxspeed` is missing.
Data (c) OpenStreetMap contributors, ODbL.
"""
import json
import math
import sys
from pathlib import Path
from datetime import date


# Region covered (Mbarara and surroundings). Change to build another region.
REGION = "Mbarara"
BBOX = (-0.66, 30.62, -0.56, 30.70)  # south, west, north, east (about 11 x 9 km)
BUILT_UP = [  # approximate built-up areas: name, lat, lon, radius (m)
    {"name": "Mbarara city", "lat": -0.6072, "lon": 30.6545, "radiusM": 4500},
]
ROAD_CLASSES = {
    "trunk", "primary", "secondary", "tertiary", "unclassified", "residential", "living_street",
    "trunk_link", "primary_link", "secondary_link", "tertiary_link",
}
# amenity -> (radius m, short type code)
ZONE_TYPES = {
    "school": (100, "school"), "kindergarten": (70, "school"), "college": (100, "school"),
    "university": (100, "school"), "hospital": (100, "hospital"), "clinic": (70, "hospital"),
    "marketplace": (100, "market"), "place_of_worship": (70, "worship"),
}
ZONE_LIMIT_KMH = 30


def inside(lat, lon):
    return BBOX[0] <= lat <= BBOX[2] and BBOX[1] <= lon <= BBOX[3]


def parse_maxspeed(v):
    if not v:
        return None
    v = v.strip().lower()
    try:
        if v.endswith("mph"):
            kmh = round(float(v[:-3]) * 1.609)
        else:
            kmh = int(float(v.replace("km/h", "").strip()))
    except ValueError:
        return None
    return kmh if 10 <= kmh <= 120 else None


class Collector:
    def __init__(self):
        self.roads, self.zones = [], []
        self.seen_ways = set()

    def _zone(self, tags, lat, lon):
        a = tags.get("amenity")
        if a in ZONE_TYPES and inside(lat, lon):
            r, kind = ZONE_TYPES[a]
            self.zones.append([round(lat, 5), round(lon, 5), r, kind, tags.get("name", "")])

    def add_point(self, tags, lat, lon):
        if "amenity" in tags:
            self._zone(tags, lat, lon)

    def add_way(self, tags, pts):
        if not pts:
            return
        if "amenity" in tags:
            self._zone(tags, sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts))
        hw = tags.get("highway")
        if hw in ROAD_CLASSES and any(inside(*p) for p in pts):
            flat = []
            for la, lo in pts:
                flat += [round(la, 5), round(lo, 5)]
            self.roads.append({
                "n": tags.get("name", ""), "c": hw, "m": parse_maxspeed(tags.get("maxspeed")), "p": flat,
            })


def load_pbf(c, pbf):
    import osmium

    class H(osmium.SimpleHandler):
        def node(self, n):
            if n.location.valid():
                c.add_point(n.tags, n.location.lat, n.location.lon)

        def way(self, w):
            c.add_way(w.tags, [(n.lat, n.lon) for n in w.nodes if n.location.valid()])

    H().apply_file(pbf, locations=True)


def load_api(c, tile=0.02):
    """Download the bbox from the OSM API in small tiles, one request at a time."""
    import time
    import urllib.error
    import urllib.request
    import xml.etree.ElementTree as ET

    def fetch(s, w, n, e, depth=0):
        url = f"https://api.openstreetmap.org/api/0.6/map?bbox={w:.5f},{s:.5f},{e:.5f},{n:.5f}"
        req = urllib.request.Request(url, headers={"User-Agent": "mpora-speed-db-builder/0.1"})
        try:
            with urllib.request.urlopen(req, timeout=120) as r:
                data = r.read()
        except urllib.error.HTTPError as err:
            if err.code == 400 and depth < 3:  # too many nodes: split the tile
                ms, mw = (s + n) / 2, (w + e) / 2
                for ts, tn in ((s, ms), (ms, n)):
                    for tw, te in ((w, mw), (mw, e)):
                        fetch(ts, tw, tn, te, depth + 1)
                return
            raise
        root = ET.fromstring(data)
        nodes = {}
        for el in root.iter("node"):
            nodes[el.get("id")] = (float(el.get("lat")), float(el.get("lon")))
            tags = {t.get("k"): t.get("v") for t in el.findall("tag")}
            if tags:
                c.add_point(tags, *nodes[el.get("id")])
        for el in root.iter("way"):
            wid = el.get("id")
            if wid in c.seen_ways:
                continue
            c.seen_ways.add(wid)
            tags = {t.get("k"): t.get("v") for t in el.findall("tag")}
            if not tags:
                continue
            c.add_way(tags, [nodes[nd.get("ref")] for nd in el.findall("nd") if nd.get("ref") in nodes])
        time.sleep(1.5)  # be polite to the public API

    s0, w0, n0, e0 = BBOX
    y = s0
    while y < n0 - 1e-9:
        x = w0
        while x < e0 - 1e-9:
            fetch(y, x, min(y + tile, n0), min(x + tile, e0))
            x += tile
        y += tile


def main(pbf=None):
    h = Collector()
    if pbf:
        load_pbf(h, pbf)
    else:
        load_api(h)
    out = {
        "meta": {
            "region": REGION, "bbox": BBOX, "generated": date.today().isoformat(),
            "rules": {"builtUpKmh": 50, "openRoadKmh": 80, "zoneKmh": ZONE_LIMIT_KMH, "fallbackKmh": 50},
            "builtUp": BUILT_UP,
            "sources": [
                "OpenStreetMap contributors (ODbL), Geofabrik extract",
                "Traffic and Road Safety (Prescription of Speed Limits) Regulations, 2024: 30 km/h urban high-pedestrian roads, 50 km/h other urban roads (as cited in the Kampala Road Safety Report 2025)",
                "selfdrivesafarisuganda.com/speed-limits-in-uganda: 50 km/h built-up, 80 km/h open road (commercial source, not official, unverified)",
            ],
        },
        "zones": [list(z) for z in {tuple(z) for z in h.zones}],
        "roads": h.roads,
    }
    path = str(Path(__file__).resolve().parent.parent / "android/app/src/main/assets/speed_limits.json")
    import os
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, separators=(",", ":"), ensure_ascii=False)
    named = sum(1 for r in h.roads if r["n"])
    tagged = sum(1 for r in h.roads if r["m"])
    print(f"zones={len(h.zones)} roads={len(h.roads)} named={named} maxspeed_tagged={tagged}")
    print(f"wrote {path} ({os.path.getsize(path)/1e6:.2f} MB)")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else None)
