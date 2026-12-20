//! Kalender WIB (UTC+7, tanpa daylight saving) tanpa dependensi eksternal.
//! Perilaku setara dengan `MallHuntConstants.currentWibDateIso` dan
//! `parseIsoDateToWibStartMillis` di Kotlin.

pub const MILLIS_PER_DAY: i64 = 86_400_000;
pub const MILLIS_PER_HOUR: i64 = 3_600_000;
const WIB_OFFSET_MS: i64 = 7 * MILLIS_PER_HOUR;

pub fn is_leap(year: i64) -> bool {
    (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
}

pub fn days_in_month(year: i64, month: u32) -> u32 {
    match month {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
        4 | 6 | 9 | 11 => 30,
        2 => {
            if is_leap(year) {
                29
            } else {
                28
            }
        }
        _ => 0,
    }
}

/// Jumlah hari sejak 1970-01-01 (algoritma Howard Hinnant).
pub fn days_from_civil(year: i64, month: u32, day: u32) -> i64 {
    let y = if month <= 2 { year - 1 } else { year };
    let era = (if y >= 0 { y } else { y - 399 }) / 400;
    let yoe = y - era * 400;
    let mp = (month as i64 + 9) % 12;
    let doy = (153 * mp + 2) / 5 + day as i64 - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468
}

pub fn civil_from_days(days: i64) -> (i64, u32, u32) {
    let z = days + 719_468;
    let era = (if z >= 0 { z } else { z - 146_096 }) / 146_097;
    let doe = z - era * 146_097;
    let yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365;
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = (doy - (153 * mp + 2) / 5 + 1) as u32;
    let m = (if mp < 10 { mp + 3 } else { mp - 9 }) as u32;
    (if m <= 2 { y + 1 } else { y }, m, d)
}

/// Milidetik Unix untuk pukul 00:00 WIB pada tanggal tersebut.
pub fn wib_midnight_millis(year: i64, month: u32, day: u32) -> i64 {
    days_from_civil(year, month, day) * MILLIS_PER_DAY - WIB_OFFSET_MS
}

/// Tanggal kalender WIB dari milidetik Unix.
pub fn wib_date(millis: i64) -> (i64, u32, u32) {
    civil_from_days((millis + WIB_OFFSET_MS).div_euclid(MILLIS_PER_DAY))
}

pub fn wib_iso(millis: i64) -> String {
    let (y, m, d) = wib_date(millis);
    format!("{:04}-{:02}-{:02}", y, m, d)
}

/// Setara `SimpleDateFormat("yyyy-MM-dd", lenient=false).parse(iso.trim().take(10))` di zona WIB.
pub fn parse_iso_to_wib_start(iso: &str) -> Option<i64> {
    let trimmed: Vec<u16> = iso.trim().encode_utf16().take(10).collect();
    let mut pos = 0usize;
    let year = read_number(&trimmed, &mut pos)?;
    if trimmed.get(pos) != Some(&(b'-' as u16)) {
        return None;
    }
    pos += 1;
    let month = read_number(&trimmed, &mut pos)?;
    if trimmed.get(pos) != Some(&(b'-' as u16)) {
        return None;
    }
    pos += 1;
    let day = read_number(&trimmed, &mut pos)?;
    if year < 1 || !(1..=12).contains(&month) {
        return None;
    }
    let month = month as u32;
    if day < 1 || day > days_in_month(year, month) as i64 {
        return None;
    }
    Some(wib_midnight_millis(year, month, day as u32))
}

fn read_number(units: &[u16], pos: &mut usize) -> Option<i64> {
    let start = *pos;
    let mut value: i64 = 0;
    while let Some(&c) = units.get(*pos) {
        if !(b'0' as u16..=b'9' as u16).contains(&c) {
            break;
        }
        value = value
            .checked_mul(10)?
            .checked_add((c - b'0' as u16) as i64)?;
        *pos += 1;
    }
    if *pos == start {
        None
    } else {
        Some(value)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn civil_roundtrip() {
        for days in -1000..40_000 {
            let (y, m, d) = civil_from_days(days);
            assert_eq!(days_from_civil(y, m, d), days);
        }
    }

    #[test]
    fn wib_dates() {
        // 2026-12-20 10:00 WIB
        assert_eq!(wib_iso(1_797_735_600_000), "2026-12-20");
        // 2026-12-19 23:30 WIB = 16:30 UTC
        assert_eq!(wib_iso(1_797_697_800_000), "2026-12-19");
        assert_eq!(
            parse_iso_to_wib_start("2026-12-20"),
            Some(wib_midnight_millis(2026, 12, 20))
        );
        assert_eq!(parse_iso_to_wib_start("2026-02-29"), None);
        assert_eq!(parse_iso_to_wib_start("2028-02-29").is_some(), true);
        assert_eq!(parse_iso_to_wib_start("Belum disebutkan"), None);
        assert_eq!(parse_iso_to_wib_start("2026-13-01"), None);
    }
}
