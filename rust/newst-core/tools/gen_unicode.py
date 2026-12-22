#!/usr/bin/env python3
"""Membuat ulang src/unicode_tables.rs (kategori Unicode L* dan Nd) dari modul unicodedata Python.

Pakai: python3 tools/gen_unicode.py > src/unicode_tables.rs
"""
import unicodedata


def ranges(pred):
    out, start = [], None
    for cp in range(0x110000):
        ok = pred(unicodedata.category(chr(cp)))
        if ok and start is None:
            start = cp
        elif not ok and start is not None:
            out.append((start, cp - 1))
            start = None
    return out


def emit(name, doc, rows):
    print(f"\n/// {doc}")
    print(f"pub const {name}: [(u32, u32); {len(rows)}] = [")
    for a, b in rows:
        print(f"    (0x{a:X}, 0x{b:X}),")
    print("];")


print("//! DIBUAT OTOMATIS oleh tools/gen_unicode.py — jangan diedit manual.")
print(f"//! Unicode {unicodedata.unidata_version}.")
emit("LETTER", "Kategori umum L* (`\\p{L}`).", ranges(lambda c: c[0] == "L"))
emit("DECIMAL", "Kategori umum Nd (`Char.isDigit()`).", ranges(lambda c: c == "Nd"))
