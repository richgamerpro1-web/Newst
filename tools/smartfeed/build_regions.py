#!/usr/bin/env python3
"""Membangun app/src/main/assets/smartfeed/boundaries.json dari batas wilayah resmi.

Sumber: "Indonesia - Subnational Administrative Boundaries" (COD-AB, OCHA/HDX), data Badan Pusat Statistik (BPS),
lisensi CC BY 3.0 IGO: https://data.humdata.org/dataset/cod-ab-idn

Cara pakai:
    pip install geopandas pyogrio shapely topojson
    curl -L -o idn.gdb.zip <tautan idn_admin_boundaries.gdb.zip dari halaman di atas>
    python3 tools/smartfeed/build_regions.py idn.gdb.zip

Batas disederhanakan secara topologis, jadi garis yang dipakai bersama dua wilayah tetap berimpit. Skrip mengukur
ketelitiannya terhadap poligon asli dan berhenti bila hasilnya tidak memenuhi batas di bawah.
"""
import json
import pathlib
import sys

import geopandas as gpd
import numpy as np
import topojson
from shapely import STRtree
from shapely.geometry import Point, shape
from shapely.validation import make_valid

OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/smartfeed/boundaries.json"
TOLERANCE_DEG = 0.00025  # kira-kira 28 m
MAX_MISMATCH = 0.004     # paling banyak 0,4% titik acak boleh berpindah wilayah
MAX_SHIFT_M = 60         # titik yang berpindah harus sedekat ini dari batas aslinya

JAKARTA = {
    "ID3171": "jakarta-selatan", "ID3172": "jakarta-timur", "ID3173": "jakarta-pusat",
    "ID3174": "jakarta-barat", "ID3175": "jakarta-utara", "ID3101": "kepulauan-seribu",
}

# Pembagian kawasan Badung memakai desa/kelurahan resmi. "Nusa Dua", "Uluwatu", dan "Canggu" sebagai kawasan bukan nama
# satuan administratif tunggal, jadi isinya ditulis terang di sini.
BADUNG = {
    "Kuta": "kuta", "Legian": "kuta", "Tuban": "kuta", "Kedonganan": "kuta",
    "Seminyak": "seminyak",
    "Canggu": "canggu", "Tibubeneng": "canggu",
    "Kerobokan Kelod": "kerobokan", "Kerobokan": "kerobokan", "Kerobokan Kaja": "kerobokan", "Dalung": "kerobokan",
    "Jimbaran": "jimbaran",
    "Benoa": "nusa-dua", "Tanjung Benoa": "nusa-dua",
    "Pecatu": "uluwatu", "Ungasan": "uluwatu", "Kutuh": "uluwatu",
}
BADUNG_KECAMATAN = {"Mengwi": "mengwi", "Abiansemal": "abiansemal", "Petang": "petang"}

# Tetangga dikenali supaya tidak pernah salah dianggap Jakarta atau Badung.
NEIGHBOURS = {
    "ID5171": ("denpasar", "Kota Denpasar"), "ID5102": ("tabanan", "Kabupaten Tabanan"),
    "ID5104": ("gianyar", "Kabupaten Gianyar"), "ID5106": ("bangli", "Kabupaten Bangli"),
    "ID5108": ("buleleng", "Kabupaten Buleleng"), "ID5101": ("jembrana", "Kabupaten Jembrana"),
    "ID5105": ("klungkung", "Kabupaten Klungkung"), "ID5107": ("karangasem", "Kabupaten Karangasem"),
    "ID3603": ("tangerang", "Kabupaten Tangerang"), "ID3671": ("tangerang", "Kota Tangerang"),
    "ID3674": ("tangerang", "Kota Tangerang Selatan"), "ID3275": ("bekasi", "Kota Bekasi"),
    "ID3216": ("bekasi", "Kabupaten Bekasi"), "ID3276": ("depok", "Kota Depok"),
    "ID3201": ("bogor", "Kabupaten Bogor"), "ID3271": ("bogor", "Kota Bogor"),
}


def encode(ring):
    """Polyline Google, presisi 5 desimal (sekitar 1 m)."""
    out, prev_lat, prev_lon = [], 0, 0
    for lon, lat in ring:
        for value, prev in ((round(lat * 1e5), prev_lat), (round(lon * 1e5), prev_lon)):
            delta = value - prev
            delta = ~(delta << 1) if delta < 0 else delta << 1
            while delta >= 0x20:
                out.append(chr((0x20 | (delta & 0x1F)) + 63))
                delta >>= 5
            out.append(chr(delta + 63))
        prev_lat, prev_lon = round(lat * 1e5), round(lon * 1e5)
    return "".join(out)


def load(gdb):
    path = f"/vsizip/{pathlib.Path(gdb).resolve()}"
    fine = gpd.read_file(path, layer="idn_admin4", engine="pyogrio",
                         where="adm1_pcode='IDN.011' OR (adm1_pcode='IDN.017' AND adm2_name='Badung')")
    coarse = gpd.read_file(path, layer="idn_admin2", engine="pyogrio",
                           where="adm1_pcode IN ('IDN.012','IDN.016','IDN.017')")
    rows = []
    for r in fine.itertuples():
        if r.adm2_srcid in JAKARTA:
            region = JAKARTA[r.adm2_srcid]
            # Danau Sunter dicatat BPS sebagai satuan sendiri; letaknya di Tanjung Priok.
            district = "Tanjung Priok" if "Danau" in r.adm3_name else r.adm3_name
            district = "Kepulauan Seribu" if region == "kepulauan-seribu" else district
            rows.append((region, district.replace("Setia Budi", "Setiabudi"), r.adm2_srcid, r.geometry))
        elif r.adm3_name in BADUNG_KECAMATAN:
            rows.append((BADUNG_KECAMATAN[r.adm3_name], r.adm3_name, "ID5103", r.geometry))
        else:
            rows.append((BADUNG[r.adm4_name], r.adm4_name, "ID5103", r.geometry))
    for r in coarse.itertuples():
        if r.adm2_srcid in NEIGHBOURS:
            region, name = NEIGHBOURS[r.adm2_srcid]
            rows.append((region, name, r.adm2_srcid, r.geometry))
    frame = gpd.GeoDataFrame(rows, columns=["region", "district", "bps", "geometry"], crs="EPSG:4326")
    return frame.dissolve(by=["region", "district", "bps"], as_index=False)


def rings_of(geom):
    polys = getattr(geom, "geoms", [geom])
    for poly in polys:
        if poly.geom_type == "Polygon" and not poly.is_empty:
            yield poly.exterior.coords
            for hole in poly.interiors:
                yield hole.coords


def measure(original, simplified, samples=60_000, seed=7):
    """Bandingkan jawaban poligon asli dan sederhana di sekitar Jakarta dan Badung."""
    rng = np.random.default_rng(seed)
    index_a, index_b = STRtree(list(original.geometry)), STRtree(simplified)
    regions = list(original["region"])
    checked = moved = 0
    worst = 0.0
    for west, south, east, north in ((106.65, -6.40, 107.00, -6.05), (115.07, -8.86, 115.28, -8.40)):
        points = [Point(x, y) for x, y in zip(rng.uniform(west, east, samples // 2), rng.uniform(south, north, samples // 2))]
        found = [{}, {}]
        for slot, index in enumerate((index_a, index_b)):
            for p, unit in zip(*index.query(points, predicate="within")):
                found[slot].setdefault(int(p), regions[unit])
        for i, region in found[0].items():
            checked += 1
            if found[1].get(i) != region:
                moved += 1
                same = original[original["region"] == region].geometry.union_all()
                worst = max(worst, same.boundary.distance(points[i]) * 111_000)
    return checked, moved, worst


def main():
    frame = load(sys.argv[1])
    topo = topojson.Topology(frame, prequantize=False, toposimplify=TOLERANCE_DEG, prevent_oversimplify=True)
    features = json.loads(topo.to_geojson())["features"]
    simplified, units = [], []
    for row, feature in zip(frame.itertuples(), features):
        geom = make_valid(shape(feature["geometry"]))
        simplified.append(geom)
        units.append({
            "region": row.region, "district": row.district, "bps": row.bps,
            "rings": [encode(ring) for ring in rings_of(geom) if len(ring) >= 4],
        })
    checked, moved, worst = measure(frame, simplified)
    print(f"{len(units)} satuan wilayah; {checked} titik uji, {moved} berpindah ({moved / checked:.3%}), paling jauh {worst:.0f} m dari batas")
    if moved / checked > MAX_MISMATCH or worst > MAX_SHIFT_M:
        sys.exit("Penyederhanaan terlalu kasar")
    OUT.write_text(json.dumps({
        "source": "BPS via OCHA COD-AB Indonesia, https://data.humdata.org/dataset/cod-ab-idn",
        "license": "CC BY 3.0 IGO",
        "validFrom": "2020-04-01",
        "note": "Disederhanakan untuk Newst; bukan rujukan batas hukum.",
        "units": units,
    }, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{OUT.name}: {OUT.stat().st_size / 1024:.0f} KB")


if __name__ == "__main__":
    main()
