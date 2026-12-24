"""python3 -m unittest tools/smartfeed/test_push_ping.py (tanpa jaringan)"""
import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import push_ping as pp  # noqa: E402


def rss(*items, date="Thu, 24 Dec 2026 00:00:00 +0000"):
    rows = "".join(f"<item><title>{t}</title><link>https://mall.example/{t}</link><pubDate>{date}</pubDate></item>" for t in items)
    return f"<rss><channel>{rows}</channel></rss>".encode()


FEEDS = [{"id": "a", "url": "a"}, {"id": "b", "url": "b"}]


class PushPingTest(unittest.TestCase):
    def run_with(self, pages, seen):
        def fetch(url):
            if isinstance(pages[url], Exception):
                raise pages[url]
            return pages[url]
        return pp.find_new(FEEDS, seen, fetch)

    def test_first_run_only_records(self):
        fresh, seen = self.run_with({"a": rss("1", "2"), "b": rss()}, {})
        self.assertEqual(0, fresh)
        self.assertEqual(2, len(seen["a"]))

    def test_only_new_items_count_and_redated_items_do_not(self):
        _, seen = self.run_with({"a": rss("1", "2"), "b": rss()}, {})
        fresh, seen = self.run_with({"a": rss("1", "2", date="Fri, 25 Dec 2026 00:00:00 +0000"), "b": rss()}, seen)
        self.assertEqual(0, fresh)
        fresh, seen = self.run_with({"a": rss("3", "1"), "b": rss("x")}, seen)
        self.assertEqual(2, fresh)
        fresh, _ = self.run_with({"a": rss("2"), "b": rss("x")}, seen)
        self.assertEqual(0, fresh, "item lama yang muncul lagi bukan item baru")

    def test_a_dead_site_does_not_forget_or_block(self):
        _, seen = self.run_with({"a": rss("1"), "b": rss("x")}, {})
        fresh, after = self.run_with({"a": OSError("mati"), "b": rss("x", "y")}, seen)
        self.assertEqual(1, fresh)
        self.assertEqual(seen["a"], after["a"])
        fresh, _ = self.run_with({"a": b"<html>rusak", "b": rss("x", "y")}, after)
        self.assertEqual(0, fresh)

    def test_only_official_deal_feeds_are_read(self):
        feeds = pp.deal_feeds(json.loads(pp.SOURCES.read_text()))
        self.assertTrue(feeds)
        self.assertTrue(all(f["reliability"] == "OFFICIAL" and f.get("mallId") for f in feeds))

    def test_message_carries_no_content_and_matches_the_app(self):
        kotlin = (pp.SOURCES.parents[2] / "java/id/hpdealfinder/notify/PushCheck.kt").read_text()
        self.assertIn(f'const val TOPIC = "{pp.TOPIC}"', kotlin)
        self.assertEqual({"type": pp.TOPIC}, pp.message()["message"]["data"])
        self.assertNotIn("notification", pp.message()["message"])


if __name__ == "__main__":
    unittest.main()
