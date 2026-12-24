#!/usr/bin/env python3
"""Periksa RSS resmi mall; bila ada item baru, kirim satu pesan push "silakan periksa" ke aplikasi Newst.

Skrip ini adalah seluruh "backend" notifikasi: tidak menyimpan pengguna, token, wilayah, atau isi promo. HP yang
mengambil promonya sendiri dan menyaringnya dengan wilayah tersimpan. Tanpa FIREBASE_SERVICE_ACCOUNT tidak ada yang dikirim.

    python3 tools/smartfeed/push_ping.py --state seen.json --dry-run
"""
import argparse
import hashlib
import json
import os
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

SOURCES = Path(__file__).resolve().parents[2] / "app/src/main/assets/smartfeed/sources.json"
TOPIC = "cek_promo"  # sama dengan PushCheck.TOPIC di aplikasi
DEAL_KINDS = {"VOUCHER", "PROMO", "EVENT"}  # kabar dan berita tidak perlu membangunkan HP
FCM = "https://fcm.googleapis.com"
USER_AGENT = "Mozilla/5.0 (compatible; feed-reader/1.0)"
MAX_BYTES = 3_000_000
KEEP = 5_000


def deal_feeds(sources):
    return [f for f in sources["feeds"] if f["kind"] in DEAL_KINDS and f.get("reliability") == "OFFICIAL"]


def item_keys(feed_id, xml_bytes):
    """Kunci dari tautan dan judul, bukan tanggal: sebagian mall menanggali ulang item yang sama setiap hari."""
    if b"<!DOCTYPE" in xml_bytes[:2000] or b"<!ENTITY" in xml_bytes[:2000]:
        raise ValueError("bukan RSS biasa")
    keys = []
    for item in ET.fromstring(xml_bytes).iter("item"):
        text = "|".join([feed_id, (item.findtext("link") or "").strip(), (item.findtext("title") or "").strip()])
        keys.append(hashlib.sha256(text.encode()).hexdigest()[:20])
    return keys


def download(url):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=20) as response:
        body = response.read(MAX_BYTES + 1)
    if len(body) > MAX_BYTES:
        raise ValueError("terlalu besar")
    return body


def find_new(feeds, seen, fetch=download):
    """Mengembalikan (jumlah item baru, catatan terbaru). Feed yang baru pertama kali dibaca hanya dicatat."""
    known = dict(seen)
    fresh = 0
    for feed in feeds:
        try:
            keys = item_keys(feed["id"], fetch(feed["url"]))
        except Exception as error:  # satu situs yang mati tidak menghentikan yang lain
            print(f"{feed['id']}: gagal dibaca ({error})")
            continue
        old = known.get(feed["id"])
        new = [k for k in keys if old is not None and k not in old]
        fresh += len(new)
        known[feed["id"]] = list(dict.fromkeys(keys + (old or [])))[:KEEP]
        print(f"{feed['id']}: {len(keys)} item, {len(new)} baru" + ("" if old is not None else " (pertama kali, dicatat saja)"))
    return fresh, known


def message():
    return {
        "message": {
            "topic": TOPIC,
            "data": {"type": TOPIC},
            # Prioritas normal: menghemat baterai, dan hanya pesan terakhir yang perlu sampai.
            "android": {"priority": "NORMAL", "ttl": "21600s", "collapse_key": TOPIC},
        }
    }


def send(account):
    from google.auth.transport.requests import AuthorizedSession
    from google.oauth2 import service_account

    credentials = service_account.Credentials.from_service_account_info(
        account, scopes=["https://www.googleapis.com/auth/firebase.messaging"]
    )
    url = f"{FCM}/v1/projects/{account['project_id']}/messages:send"
    response = AuthorizedSession(credentials).post(url, json=message(), timeout=20)
    if response.status_code != 200:
        raise SystemExit(f"FCM menolak pesan: HTTP {response.status_code} {response.json().get('error', {}).get('status', '')}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--state", required=True, help="berkas catatan item yang sudah pernah terlihat")
    parser.add_argument("--dry-run", action="store_true", help="tampilkan hasilnya tanpa mengirim push")
    args = parser.parse_args()

    state = Path(args.state)
    seen = json.loads(state.read_text()) if state.is_file() else {}
    fresh, known = find_new(deal_feeds(json.loads(SOURCES.read_text())), seen)

    raw = os.environ.get("FIREBASE_SERVICE_ACCOUNT", "").strip()
    if fresh == 0:
        print("Tidak ada yang baru, tidak ada push.")
    elif args.dry_run or not raw:
        print(f"{fresh} item baru. Push TIDAK dikirim ({'uji coba' if args.dry_run else 'FIREBASE_SERVICE_ACCOUNT belum diisi'}).")
    else:
        send(json.loads(raw))
        print(f"{fresh} item baru. Push terkirim ke topik {TOPIC}.")
    # Dicatat paling akhir: bila pengiriman gagal, item yang sama dicoba lagi pada jadwal berikutnya.
    if not args.dry_run:
        state.write_text(json.dumps(known))
    return 0


if __name__ == "__main__":
    sys.exit(main())
