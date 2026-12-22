//! Utilitas karakter yang meniru kelas karakter regex Java/Kotlin yang dipakai versi Kotlin.
//! Teks diproses sebagai unit UTF-16 supaya posisi indeks sama persis dengan `String` Kotlin.

use crate::unicode_tables::{DECIMAL, LETTER};

pub fn utf16(s: &str) -> Vec<u16> {
    s.encode_utf16().collect()
}

#[inline]
pub fn is_az(c: u16) -> bool {
    (b'a' as u16..=b'z' as u16).contains(&c)
}

#[inline]
pub fn is_digit(c: u16) -> bool {
    (b'0' as u16..=b'9' as u16).contains(&c)
}

/// `\s` (ASCII): spasi, \t, \n, \x0B, \f, \r.
#[inline]
pub fn is_ws(c: u16) -> bool {
    matches!(c, 0x20 | 0x09 | 0x0A | 0x0B | 0x0C | 0x0D)
}

/// Karakter "kata" untuk `\b`: huruf/angka ASCII, `_`, atau huruf/angka Unicode (seperti ICU di Android).
#[inline]
pub fn is_word(c: u16) -> bool {
    if c < 0x80 {
        let b = c as u8;
        return b.is_ascii_alphanumeric() || b == b'_';
    }
    match char::from_u32(c as u32) {
        Some(ch) => ch.is_alphanumeric(),
        None => false,
    }
}

/// Batas kata `\b` di posisi `pos` (antara `pos-1` dan `pos`).
pub fn is_boundary(t: &[u16], pos: usize) -> bool {
    let before = pos > 0 && is_word(t[pos - 1]);
    let after = pos < t.len() && is_word(t[pos]);
    before != after
}

pub fn starts_with(t: &[u16], pos: usize, lit: &str) -> bool {
    let bytes = lit.as_bytes();
    if pos + bytes.len() > t.len() {
        return false;
    }
    bytes
        .iter()
        .enumerate()
        .all(|(i, &b)| t[pos + i] == b as u16)
}

/// Seperti `starts_with`, tetapi literal boleh berisi karakter non-ASCII (mis. "–").
pub fn starts_with_unicode(t: &[u16], pos: usize, lit: &str) -> bool {
    let units = utf16(lit);
    if pos + units.len() > t.len() {
        return false;
    }
    units.iter().enumerate().all(|(i, &u)| t[pos + i] == u)
}

pub fn skip_ws(t: &[u16], mut pos: usize) -> usize {
    while pos < t.len() && is_ws(t[pos]) {
        pos += 1;
    }
    pos
}

pub fn digit_run(t: &[u16], pos: usize) -> usize {
    let mut end = pos;
    while end < t.len() && is_digit(t[end]) {
        end += 1;
    }
    end - pos
}

pub fn parse_digits(t: &[u16], pos: usize, len: usize) -> i64 {
    t[pos..pos + len]
        .iter()
        .fold(0i64, |acc, &c| acc * 10 + (c - b'0' as u16) as i64)
}

pub fn contains_unicode(t: &[u16], lit: &str) -> bool {
    let units = utf16(lit);
    if units.is_empty() || units.len() > t.len() {
        return units.is_empty();
    }
    t.windows(units.len()).any(|w| w == units.as_slice())
}

/// `String.hashCode()` Java: h = 31*h + unit (wrapping i32) atas unit UTF-16.
pub fn java_hash(units: &[u16]) -> i32 {
    units
        .iter()
        .fold(0i32, |h, &c| h.wrapping_mul(31).wrapping_add(c as i32))
}

fn in_ranges(table: &[(u32, u32)], c: char) -> bool {
    let cp = c as u32;
    table
        .binary_search_by(|&(lo, hi)| {
            if cp < lo {
                std::cmp::Ordering::Greater
            } else if cp > hi {
                std::cmp::Ordering::Less
            } else {
                std::cmp::Ordering::Equal
            }
        })
        .is_ok()
}

/// `\p{L}`. Berbeda dari `char::is_alphabetic`, yang juga memuat tanda vokal dan angka Romawi.
#[inline]
pub fn is_letter(c: char) -> bool {
    if c.is_ascii() {
        c.is_ascii_alphabetic()
    } else {
        in_ranges(&LETTER, c)
    }
}

/// `Char.isDigit()` Kotlin (kategori Nd).
#[inline]
pub fn is_decimal(c: char) -> bool {
    if c.is_ascii() {
        c.is_ascii_digit()
    } else {
        in_ranges(&DECIMAL, c)
    }
}

/// `String.length` Kotlin (jumlah unit UTF-16).
#[inline]
pub fn len16(s: &str) -> usize {
    s.chars().map(char::len_utf16).sum()
}
