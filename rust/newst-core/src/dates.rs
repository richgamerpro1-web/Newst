//! Pengenal tanggal promo berbahasa Indonesia. Port 1:1 dari `PromoDateParser.kt`
//! (termasuk urutan alternatif regex, greedy/backtracking, dan posisi indeks UTF-16).

use crate::chars::*;
use crate::wib::{self, MILLIS_PER_DAY};

const NOT_MENTIONED_PREFIXES: [&str; 2] = ["belum", "tidak"];

fn month_number(word: &str) -> Option<u32> {
    Some(match word {
        "jan" | "januari" | "january" => 1,
        "feb" | "febr" | "februari" | "pebruari" | "february" => 2,
        "mar" | "maret" | "march" => 3,
        "apr" | "april" => 4,
        "mei" | "may" => 5,
        "jun" | "juni" | "june" => 6,
        "jul" | "juli" | "july" => 7,
        "agu" | "agt" | "ags" | "agus" | "agustus" | "aug" | "august" => 8,
        "sep" | "sept" | "september" => 9,
        "okt" | "oktober" | "oct" | "october" => 10,
        "nov" | "nop" | "november" | "nopember" => 11,
        "des" | "desember" | "dec" | "december" => 12,
        _ => return None,
    })
}

#[derive(Clone, Copy, Debug)]
struct Found {
    millis: i64,
    start: usize,
    end: usize,
    after_cue: bool,
}

// ---------------------------------------------------------------- kata kunci "akhir"

/// Posisi akhir (eksklusif) setiap varian END_CUE yang cocok di `pos`, sesuai urutan prioritas regex.
fn cue_variant_ends(t: &[u16], pos: usize) -> Vec<usize> {
    let mut ends = Vec::new();
    let lit = |s: &str, ends: &mut Vec<usize>| {
        if starts_with(t, pos, s) {
            ends.push(pos + s.len());
            true
        } else {
            false
        }
    };
    // with optional "\s+(suffix...)" tried first (greedy)
    let with_suffix = |base_end: usize, suffixes: &[&str], ends: &mut Vec<usize>| {
        let ws_end = skip_ws(t, base_end);
        if ws_end > base_end {
            for suf in suffixes {
                if starts_with(t, ws_end, suf) {
                    ends.push(ws_end + suf.len());
                    break;
                }
            }
        }
        ends.push(base_end);
    };

    lit("s/d", &mut ends);
    if starts_with(t, pos, "s.d") {
        if starts_with(t, pos + 3, ".") {
            ends.push(pos + 4);
        }
        ends.push(pos + 3);
    }
    lit("sd", &mut ends);
    if starts_with(t, pos, "sampai") {
        with_suffix(pos + 6, &["dengan"], &mut ends);
    }
    lit("hingga", &mut ends);
    lit("until", &mut ends);
    lit("till", &mut ends);
    if starts_with(t, pos, "berakhir") {
        with_suffix(pos + 8, &["pada", "tanggal", "tgl"], &mut ends);
    }
    lit("deadline", &mut ends);
    if starts_with(t, pos, "batas") {
        with_suffix(pos + 5, &["waktu"], &mut ends);
    }
    lit("terakhir", &mut ends);
    lit("tutup", &mut ends);
    if starts_with(t, pos, "end") {
        if starts_with(t, pos + 3, "s") {
            ends.push(pos + 4);
        }
        ends.push(pos + 3);
    }
    ends
}

fn lookbehind_not_az(t: &[u16], pos: usize) -> bool {
    pos == 0 || !is_az(t[pos - 1])
}

/// `CUE_REGEX.findAll(...).map { it.range.last }`
fn cue_positions(t: &[u16]) -> Vec<usize> {
    let mut out = Vec::new();
    let mut i = 0;
    while i < t.len() {
        if lookbehind_not_az(t, i) {
            let hit = cue_variant_ends(t, i)
                .into_iter()
                .find(|&e| e >= t.len() || !is_az(t[e]));
            if let Some(e) = hit {
                out.push(e - 1);
                i = e;
                continue;
            }
        }
        i += 1;
    }
    out
}

// ---------------------------------------------------------------- pola-pola tanggal

/// `\b(20\d{2})-(\d{1,2})-(\d{1,2})\b` pada posisi i -> (end, y, m, d)
fn match_iso_at(t: &[u16], i: usize) -> Option<(usize, i64, i64, i64)> {
    if !is_boundary(t, i) || !starts_with(t, i, "20") {
        return None;
    }
    if i + 5 > t.len() || !is_digit(t[i + 2]) || !is_digit(t[i + 3]) || t[i + 4] != b'-' as u16 {
        return None;
    }
    let y = parse_digits(t, i, 4);
    let mp = i + 5;
    let mr = digit_run(t, mp);
    if !(1..=2).contains(&mr) || mp + mr >= t.len() || t[mp + mr] != b'-' as u16 {
        return None;
    }
    let dp = mp + mr + 1;
    let dr = digit_run(t, dp);
    if !(1..=2).contains(&dr) {
        return None;
    }
    let end = dp + dr;
    if !is_boundary(t, end) {
        return None;
    }
    Some((end, y, parse_digits(t, mp, mr), parse_digits(t, dp, dr)))
}

fn find_iso(t: &[u16]) -> Vec<(usize, usize, i64, i64, i64)> {
    let mut out = Vec::new();
    let mut i = 0;
    while i < t.len() {
        if let Some((end, y, m, d)) = match_iso_at(t, i) {
            out.push((i, end, y, m, d));
            i = end;
        } else {
            i += 1;
        }
    }
    out
}

fn is_num_sep(c: u16) -> bool {
    c == b'/' as u16 || c == b'.' as u16 || c == b'-' as u16
}

/// `\b(\d{1,2})[/.-](\d{1,2})[/.-](\d{2}|\d{4})\b`
fn match_numeric_with_year_at(t: &[u16], i: usize) -> Option<(usize, i64, i64, String)> {
    if i >= t.len() || !is_digit(t[i]) || !is_boundary(t, i) {
        return None;
    }
    let dr = digit_run(t, i);
    if !(1..=2).contains(&dr) || i + dr >= t.len() || !is_num_sep(t[i + dr]) {
        return None;
    }
    let mp = i + dr + 1;
    let mr = digit_run(t, mp);
    if !(1..=2).contains(&mr) || mp + mr >= t.len() || !is_num_sep(t[mp + mr]) {
        return None;
    }
    let yp = mp + mr + 1;
    let yr = digit_run(t, yp);
    let year_len = if yr >= 2 && is_boundary(t, yp + 2) {
        2
    } else if yr >= 4 && is_boundary(t, yp + 4) {
        4
    } else {
        return None;
    };
    let year_raw: String = t[yp..yp + year_len]
        .iter()
        .map(|&c| c as u8 as char)
        .collect();
    Some((
        yp + year_len,
        parse_digits(t, i, dr),
        parse_digits(t, mp, mr),
        year_raw,
    ))
}

/// `(?<![a-z])END_CUE\s*:?\s*(?:tgl\.?|tanggal)?\s*(\d{1,2})/(\d{1,2})(?![/\d])`
fn match_numeric_after_cue_at(t: &[u16], i: usize) -> Option<(usize, i64, i64)> {
    if !lookbehind_not_az(t, i) {
        return None;
    }
    for cue_end in cue_variant_ends(t, i) {
        let mut p = skip_ws(t, cue_end);
        if p < t.len() && t[p] == b':' as u16 {
            p += 1;
        }
        p = skip_ws(t, p);
        if starts_with(t, p, "tgl") {
            p += 3;
            if p < t.len() && t[p] == b'.' as u16 {
                p += 1;
            }
        } else if starts_with(t, p, "tanggal") {
            p += 7;
        }
        p = skip_ws(t, p);
        let dr = digit_run(t, p);
        if !(1..=2).contains(&dr) || p + dr >= t.len() || t[p + dr] != b'/' as u16 {
            continue;
        }
        let mp = p + dr + 1;
        let mr = digit_run(t, mp);
        if !(1..=2).contains(&mr) {
            continue;
        }
        let end = mp + mr;
        if end < t.len() && (t[end] == b'/' as u16 || is_digit(t[end])) {
            continue;
        }
        return Some((end, parse_digits(t, p, dr), parse_digits(t, mp, mr)));
    }
    None
}

struct DayMonthMatch {
    end: usize,
    first_day: i64,
    range_end_day: Option<i64>,
    word: String,
    year: Option<i64>,
}

const DAY_JOINERS: [&str; 7] = ["-", "\u{2013}", "\u{2014}", "s/d", "sd", "sampai", "hingga"];

/// `\s+(20\d{2})` diikuti `\b`
fn try_year(t: &[u16], p: usize) -> Option<(usize, i64)> {
    let q = skip_ws(t, p);
    if q == p
        || !starts_with(t, q, "20")
        || q + 4 > t.len()
        || !is_digit(t[q + 2])
        || !is_digit(t[q + 3])
    {
        return None;
    }
    if !is_boundary(t, q + 4) {
        return None;
    }
    Some((q + 4, parse_digits(t, q, 4)))
}

/// Bagian `\s+([a-z]{3,9})\.?(?:\s+(20\d{2}))?\b`
fn day_month_rest(t: &[u16], p: usize) -> Option<(usize, String, Option<i64>)> {
    let w = skip_ws(t, p);
    if w == p {
        return None;
    }
    let mut e = w;
    while e < t.len() && is_az(t[e]) {
        e += 1;
    }
    let len = e - w;
    if !(3..=9).contains(&len) {
        return None;
    }
    let word: String = t[w..e].iter().map(|&c| c as u8 as char).collect();
    if e < t.len() && t[e] == b'.' as u16 {
        let e1 = e + 1;
        if let Some((ye, y)) = try_year(t, e1) {
            return Some((ye, word, Some(y)));
        }
        if is_boundary(t, e1) {
            return Some((e1, word, None));
        }
    }
    if let Some((ye, y)) = try_year(t, e) {
        return Some((ye, word, Some(y)));
    }
    if is_boundary(t, e) {
        return Some((e, word, None));
    }
    None
}

/// `\b(\d{1,2})(?:\s*(?:-|–|—|s/d|sd|sampai|hingga)\s*(\d{1,2}))?\s+([a-z]{3,9})\.?(?:\s+(20\d{2}))?\b`
fn match_day_month_at(t: &[u16], i: usize) -> Option<DayMonthMatch> {
    if i >= t.len() || !is_digit(t[i]) || !is_boundary(t, i) {
        return None;
    }
    let r1 = digit_run(t, i);
    if r1 > 2 {
        return None;
    }
    let first_day = parse_digits(t, i, r1);
    let p = i + r1;

    // Jalur A: dengan rentang hari.
    let q = skip_ws(t, p);
    if let Some(joiner) = DAY_JOINERS.iter().find(|j| starts_with_unicode(t, q, j)) {
        let q2 = skip_ws(t, q + utf16(joiner).len());
        let r2 = digit_run(t, q2);
        if (1..=2).contains(&r2) {
            let day2 = parse_digits(t, q2, r2);
            if let Some((end, word, year)) = day_month_rest(t, q2 + r2) {
                return Some(DayMonthMatch {
                    end,
                    first_day,
                    range_end_day: Some(day2),
                    word,
                    year,
                });
            }
        }
    }
    // Jalur B: tanpa rentang.
    day_month_rest(t, p).map(|(end, word, year)| DayMonthMatch {
        end,
        first_day,
        range_end_day: None,
        word,
        year,
    })
}

// ---------------------------------------------------------------- tahun & validasi

fn build_date(year: i64, month: i64, day: i64) -> Option<i64> {
    if !(1..=12).contains(&month) || !(1..=31).contains(&day) || !(2000..=2100).contains(&year) {
        return None;
    }
    let month = month as u32;
    if day as u32 > wib::days_in_month(year, month) {
        return None;
    }
    Some(wib::wib_midnight_millis(year, month, day as u32))
}

fn infer_year(day: i64, month: i64, reference: i64) -> Option<i64> {
    let (ref_year, _, _) = wib::wib_date(reference);
    let candidate = build_date(ref_year, month, day)?;
    if candidate < reference - 60 * MILLIS_PER_DAY {
        build_date(ref_year + 1, month, day)
    } else {
        Some(candidate)
    }
}

// ---------------------------------------------------------------- inti

fn find_all_dates(t: &[u16], reference: i64) -> Vec<Found> {
    let cues = cue_positions(t);
    let is_after_cue = |start: usize| cues.iter().any(|&c| start > c && start - c <= 14);
    let mut out: Vec<Found> = Vec::new();

    for (start, end, y, m, d) in find_iso(t) {
        if let Some(ms) = build_date(y, m, d) {
            out.push(Found {
                millis: ms,
                start,
                end,
                after_cue: is_after_cue(start),
            });
        }
    }

    let mut i = 0;
    while i < t.len() {
        match match_numeric_with_year_at(t, i) {
            Some((end, d, m, y_raw)) => {
                let contains_iso = !find_iso(&t[i..end]).is_empty();
                if !contains_iso {
                    let y: i64 = y_raw.parse().unwrap_or(0);
                    let y = if y_raw.len() == 2 { 2000 + y } else { y };
                    if let Some(ms) = build_date(y, m, d) {
                        out.push(Found {
                            millis: ms,
                            start: i,
                            end,
                            after_cue: is_after_cue(i),
                        });
                    }
                }
                i = end;
            }
            None => i += 1,
        }
    }

    let mut i = 0;
    while i < t.len() {
        match match_numeric_after_cue_at(t, i) {
            Some((end, d, m)) => {
                if let Some(ms) = infer_year(d, m, reference) {
                    out.push(Found {
                        millis: ms,
                        start: i,
                        end,
                        after_cue: true,
                    });
                }
                i = end;
            }
            None => i += 1,
        }
    }

    let mut i = 0;
    while i < t.len() {
        match match_day_month_at(t, i) {
            Some(dm) => {
                if let Some(month) = month_number(&dm.word) {
                    let day = dm.range_end_day.unwrap_or(dm.first_day);
                    let ms = match dm.year {
                        Some(y) => build_date(y, month as i64, day),
                        None => infer_year(day, month as i64, reference),
                    };
                    if let Some(ms) = ms {
                        let after = is_after_cue(i) || dm.range_end_day.is_some();
                        out.push(Found {
                            millis: ms,
                            start: i,
                            end: dm.end,
                            after_cue: after,
                        });
                    }
                }
                i = dm.end;
            }
            None => i += 1,
        }
    }

    // Rentang "20 Des - 5 Jan": tanggal kedua dianggap tanggal akhir.
    let mut sorted = out.clone();
    sorted.sort_by_key(|f| f.start); // stabil, sama seperti sortedBy Kotlin
    let mut result = sorted.clone();
    for idx in 1..sorted.len() {
        let prev = sorted[idx - 1];
        let cur = sorted[idx];
        if cur.start <= prev.end {
            continue;
        }
        let between = &t[prev.end..cur.start];
        if between.len() <= 12
            && ["-", "\u{2013}", "\u{2014}", "s/d", "sampai", "hingga"]
                .iter()
                .any(|j| contains_unicode(between, j))
        {
            result[idx].after_cue = true;
        }
    }

    let min_allowed = reference - 120 * MILLIS_PER_DAY;
    let max_allowed = reference + 400 * MILLIS_PER_DAY;
    result
        .into_iter()
        .filter(|f| f.millis >= min_allowed && f.millis <= max_allowed)
        .collect()
}

/// maxByOrNull Kotlin: elemen PERTAMA dengan nilai maksimum.
fn max_first(items: &[Found]) -> Option<Found> {
    let mut best: Option<Found> = None;
    for f in items {
        match best {
            Some(b) if f.millis <= b.millis => {}
            _ => best = Some(*f),
        }
    }
    best
}

/// Setara `PromoDateParser.normalizeToIso`.
pub fn normalize_to_iso(raw: &str, reference: i64) -> Option<String> {
    let lower = raw.trim().to_lowercase();
    if lower.is_empty() {
        return None;
    }
    if NOT_MENTIONED_PREFIXES.iter().any(|p| lower.starts_with(p)) {
        return None;
    }
    let t = utf16(&lower);
    let all = find_all_dates(&t, reference);
    max_first(&all).map(|f| wib::wib_iso(f.millis))
}

/// Setara `PromoDateParser.extractEndDateIso`.
pub fn extract_end_date_iso(text: &str, reference: i64) -> Option<String> {
    let lower = text.to_lowercase();
    if lower.trim().is_empty() {
        return None;
    }
    let t = utf16(&lower);
    let all = find_all_dates(&t, reference);
    if all.is_empty() {
        return None;
    }
    let cued: Vec<Found> = all.iter().copied().filter(|f| f.after_cue).collect();
    let pool = if cued.is_empty() { &all } else { &cued };
    max_first(pool).map(|f| wib::wib_iso(f.millis))
}

/// Setara `PromoDateParser.daysUntil` (0 = hari ini, 1 = besok, negatif = lewat).
pub fn days_until(iso: &str, now: i64) -> Option<i64> {
    let target = wib::parse_iso_to_wib_start(iso)?;
    let today = wib::parse_iso_to_wib_start(&wib::wib_iso(now))?;
    let diff = (target - today) as f64 / MILLIS_PER_DAY as f64;
    Some(diff.round() as i64)
}

/// Setara `PromoDateParser.isPast`.
pub fn is_past(iso: &str, now: i64) -> bool {
    match wib::parse_iso_to_wib_start(iso) {
        Some(start) => start + MILLIS_PER_DAY - 1 < now,
        None => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const REF: i64 = 1_797_735_600_000; // 2026-12-20 10:00 WIB

    fn end(s: &str) -> Option<String> {
        extract_end_date_iso(s, REF)
    }

    #[test]
    fn same_cases_as_kotlin_tests() {
        assert_eq!(
            end("Promo berlaku s/d 31 Desember 2026 ya!").as_deref(),
            Some("2026-12-31")
        );
        assert_eq!(
            end("Gratis kopi, sampai tanggal 25 Des").as_deref(),
            Some("2026-12-25")
        );
        assert_eq!(
            end("Bazaar 20-27 Des di Kokas").as_deref(),
            Some("2026-12-27")
        );
        assert_eq!(end("Periode 20 Des - 5 Jan").as_deref(), Some("2027-01-05"));
        assert_eq!(end("Berlaku hingga 25/12").as_deref(), Some("2026-12-25"));
        assert_eq!(
            end("jam 10.00-22.00 tgl 31/12/2026").as_deref(),
            Some("2026-12-31")
        );
        assert_eq!(end("Diskon 1/2 harga untuk 2 orang"), None);
        assert_eq!(end("12.12 sale besar-besaran"), None);
    }

    #[test]
    fn normalize_cases() {
        assert_eq!(
            normalize_to_iso("2026-12-31", REF).as_deref(),
            Some("2026-12-31")
        );
        assert_eq!(
            normalize_to_iso("2 Januari 2027", REF).as_deref(),
            Some("2027-01-02")
        );
        assert_eq!(normalize_to_iso("Belum disebutkan", REF), None);
        assert_eq!(normalize_to_iso("", REF), None);
    }

    #[test]
    fn past_and_days() {
        assert!(is_past("2026-12-19", REF));
        assert!(!is_past("2026-12-20", REF));
        assert!(!is_past("Belum disebutkan", REF));
        assert_eq!(days_until("2026-12-20", REF), Some(0));
        assert_eq!(days_until("2026-12-21", REF), Some(1));
        assert_eq!(days_until("2026-12-19", REF), Some(-1));
        assert_eq!(days_until("Belum disebutkan", REF), None);
    }

    #[test]
    fn year_out_of_window_is_ignored() {
        assert_eq!(end("berlaku s/d 31 Desember 2099"), None);
    }

    #[test]
    fn emoji_positions_use_utf16_units() {
        // emoji = 2 unit UTF-16; jarak ke kata kunci tetap dihitung seperti Kotlin
        assert_eq!(end("s/d 🎉 25 des").as_deref(), Some("2026-12-25"));
    }
}
