#!/usr/bin/env python3
"""Perbarui direktori tenant mall dari situs resminya.

Jalankan dari akar repo:  python3 tools/smartfeed/update_tenants.py
Hasil: app/src/main/assets/smartfeed/tenants.json. Aplikasi mengambil versi terbarunya dari repo,
jadi menambah mall atau tenant tidak perlu mengubah kode aplikasi.

Hanya memakai API publik WordPress yang diterbitkan situs mall dan halaman yang diizinkan robots.txt.
Fakta yang disimpan cuma nama, kategori, dan lantai. Sumber yang gagal dibaca dipertahankan data lamanya.
"""
import concurrent.futures
import datetime
import html
import json
import pathlib
import re
import sys
import urllib.parse
import urllib.request
import urllib.robotparser

UA = "Mozilla/5.0 (compatible; feed-reader/1.0)"
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/smartfeed/tenants.json"

# mallId -> cara membaca direktori resminya.
SOURCES = {
    "mall-of-indonesia": ("wp", "https://mallofindonesia.com", "tenant_category", "https://mallofindonesia.com/tenant/"),
    "pik-avenue": ("wp", "https://pikavenue.com", "tenant_category", "https://pikavenue.com/tenant/"),
    "discovery-mall-bali": ("wp", "https://www.discoverymallbali.com", "business_category", "https://www.discoverymallbali.com/directory/"),
    "mal-bali-galeria": ("galeria", "https://www.malbaligaleria.co.id/", None, "https://www.malbaligaleria.co.id/directory"),
}

# Kategori situs mall -> kategori tenant di Newst (lihat TenantCategory di MallDirectory.kt).
CATEGORY_RULES = [
    ("FOOD", r"food|beverage|dining|restaurant|cafe|bakery|snack|culinary|f&b"),
    ("KIDS", r"kids|toy|baby|play"),
    ("ELECTRONICS", r"electronic|gadget|games|digital|phone|\bit\b"),
    ("SPORTS", r"sport|swim"),
    ("FASHION", r"fashion"),  # "Fashion, Beauty & Accessories" didominasi toko pakaian.
    ("BEAUTY", r"beauty|health|cosmetic|salon|skincare|optic"),
    ("ENTERTAINMENT", r"entertain|cinema|leisure|karaoke"),
    ("GROCERY", r"supermarket|grocery|hypermarket"),
    ("HOME", r"home|furniture|living|houseware"),
    ("FASHION", r"accessor|apparel|jewel|watch|shoes|bag|department"),
    ("SERVICES", r"service|bank|atm|office|money|travel|education"),
]


def fetch(url):
    robots = urllib.robotparser.RobotFileParser()
    root = "{0.scheme}://{0.netloc}".format(urllib.parse.urlsplit(url))
    try:
        robots.parse(open_url(root + "/robots.txt").splitlines())
    except OSError:
        robots.parse([])  # Tidak ada robots.txt: tidak ada larangan.
    if not robots.can_fetch(UA, url):
        raise PermissionError(f"robots.txt melarang {url}")
    return open_url(url)


def open_url(url):
    request = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Language": "id,en"})
    with urllib.request.urlopen(request, timeout=25) as response:
        return response.read(6_000_000).decode("utf-8", "replace")


def clean(text):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", text))).strip()


def category_of(labels):
    joined = " ".join(labels).lower()
    return next((code for code, rule in CATEGORY_RULES if re.search(rule, joined)), "OTHER")


def read_wordpress(base, taxonomy):
    terms = json.loads(fetch(f"{base}/wp-json/wp/v2/{taxonomy}?per_page=100&_fields=id,name"))
    names = {term["id"]: clean(term["name"]) for term in terms}
    tenants = []
    for page in range(1, 11):
        rows = json.loads(fetch(f"{base}/wp-json/wp/v2/tenant?per_page=100&page={page}&_fields=title,{taxonomy}"))
        for row in rows:
            labels = [names.get(i, "") for i in row.get(taxonomy, [])]
            tenants.append((clean(row["title"]["rendered"]), category_of(labels), ""))
        if len(rows) < 100:
            return tenants
    return tenants


def read_galeria(url):
    """Halaman depan Mal Bali Galeria memuat seluruh tenant: nama, kategori, lantai."""
    body = re.sub(r"(?is)<(script|style).*?</\1>", " ", fetch(url))
    lines = [clean(line) for line in re.sub(r"<[^>]+>", "\n", body).split("\n")]
    lines = [line for line in lines if line]
    start = lines.index("Featured Tenants") + 1
    tenants, i = [], start
    while i + 2 < len(lines) and re.fullmatch(r"\d\w{2} Floor", lines[i + 2]):
        name, label, floor = lines[i:i + 3]
        # "Anchor Tenant" dan "Island Counter" menyebut jenis lapak, bukan jenis barangnya.
        category = "OTHER" if label in ("Anchor Tenant", "Island Counter") else category_of([label])
        tenants.append((name, category, "Lantai " + floor[0]))
        i += 3
    return tenants


def main():
    old = json.loads(OUT.read_text("utf-8")) if OUT.exists() else {"malls": {}}
    today = datetime.date.today().isoformat()
    malls, failed = dict(old["malls"]), []
    pool = concurrent.futures.ThreadPoolExecutor(len(SOURCES))
    jobs = {
        mall_id: pool.submit(read_wordpress, url, taxonomy) if kind == "wp" else pool.submit(read_galeria, url)
        for mall_id, (kind, url, taxonomy, _) in SOURCES.items()
    }
    for mall_id, job in jobs.items():
        page = SOURCES[mall_id][3]
        try:
            rows = job.result()
            unique = {name.casefold(): (name, category, floor) for name, category, floor in rows if name}
            if not unique:
                raise ValueError("direktori kosong")
            items = [list(row) if row[2] else list(row[:2]) for row in sorted(unique.values(), key=lambda r: r[0].casefold())]
            malls[mall_id] = {"source": page, "checkedAt": today, "items": items}
            print(f"{mall_id}: {len(items)} tenant")
        except Exception as error:  # Satu situs gagal tidak boleh menghapus data mall lain.
            failed.append(mall_id)
            print(f"{mall_id}: GAGAL ({error}), data lama dipertahankan", file=sys.stderr)
    lines = ",\n".join(
        f'    {json.dumps(k)}: {{"source": {json.dumps(v["source"])}, "checkedAt": {json.dumps(v["checkedAt"])}, "items": [\n      '
        + ",\n      ".join(json.dumps(i, ensure_ascii=False) for i in v["items"]) + "\n    ]}"
        for k, v in sorted(malls.items())
    )
    OUT.write_text('{\n  "version": 1,\n  "malls": {\n' + lines + "\n  }\n}\n", "utf-8")
    json.loads(OUT.read_text("utf-8"))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
