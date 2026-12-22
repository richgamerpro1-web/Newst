//! Deteksi stok habis dan normalisasi teks untuk dedup.
//! Port 1:1 dari `MallHuntConstants.looksSoldOutOrEnded`, `FreeAiRouter.buildDedupSignature`,
//! dan `normalizeTokens` di `ThreadsScraperService.deduplicatePosts`.

use crate::chars::{java_hash, utf16};

const STILL_AVAILABLE_PHRASES: [&str; 14] = [
    "sampai stok habis",
    "hingga stok habis",
    "sampai persediaan habis",
    "hingga persediaan habis",
    "sampai habis",
    "hingga habis",
    "selama stok",
    "selama persediaan",
    "sebelum habis",
    "sebelum kehabisan",
    "jangan sampai kehabisan",
    "takut kehabisan",
    "while stock",
    "while supplies",
];

/// Semua kemungkinan teks dari SOLD_OUT_REGEX (regex itu hanya berisi literal & bagian opsional).
fn sold_out_literals() -> Vec<String> {
    let mut out: Vec<String> = vec!["sold out".into(), "soldout".into()];
    for stok in ["stok", "stoknya"] {
        for mid in ["", "sudah ", "udah ", "telah "] {
            out.push(format!("{stok} {mid}habis"));
        }
    }
    for w in ["sudah", "udah", "telah"] {
        out.push(format!("{w} habis"));
    }
    out.push("habis terjual".into());
    for thing in ["promo", "voucher", "kuota", "slot", "tiket", "kupon"] {
        for mid in ["", "sudah ", "udah "] {
            out.push(format!("{thing} {mid}habis"));
        }
    }
    out.push("ludes".into());
    out.push("sudah tutup".into());
    for w in ["sudah", "udah", "telah"] {
        out.push(format!("{w} berakhir"));
    }
    out.push("expired".into());
    out.push("kehabisan".into());
    out
}

fn is_az_byte(b: u8) -> bool {
    b.is_ascii_lowercase()
}

/// Setara `MallHuntConstants.looksSoldOutOrEnded`.
pub fn looks_sold_out_or_ended(text: &str) -> bool {
    let mut lower = text.to_lowercase();
    for phrase in STILL_AVAILABLE_PHRASES {
        lower = lower.replace(phrase, " ");
    }
    sold_out_literals()
        .iter()
        .any(|lit| contains_bounded(&lower, lit))
}

/// Literal muncul di posisi mana pun dengan `(?<![a-z])` sebelum dan `(?![a-z])` sesudahnya.
fn contains_bounded(lower: &str, lit: &str) -> bool {
    let bytes = lower.as_bytes();
    let lit_bytes = lit.as_bytes();
    if lit_bytes.len() > bytes.len() {
        return false;
    }
    (0..=bytes.len() - lit_bytes.len()).any(|pos| {
        &bytes[pos..pos + lit_bytes.len()] == lit_bytes
            && (pos == 0 || !is_az_byte(bytes[pos - 1]))
            && (pos + lit_bytes.len() >= bytes.len() || !is_az_byte(bytes[pos + lit_bytes.len()]))
    })
}

// ---------------------------------------------------------------- regex helper (per code point)

fn is_ascii_ws(c: char) -> bool {
    matches!(c, ' ' | '\t' | '\n' | '\u{0B}' | '\u{0C}' | '\r')
}

/// `https?://\S+` -> " "
fn strip_urls(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut rest = s;
    while let Some(pos) = rest.find("http") {
        let after = &rest[pos + 4..];
        let url = after.strip_prefix('s').unwrap_or(after).strip_prefix("://");
        let tail = url.map(|u| u.trim_start_matches(|c| !is_ascii_ws(c)));
        out.push_str(&rest[..pos]);
        match (url, tail) {
            (Some(u), Some(t)) if t.len() < u.len() => {
                out.push(' ');
                rest = t;
            }
            _ => {
                out.push_str("http");
                rest = after;
            }
        }
    }
    out.push_str(rest);
    out
}

fn is_handle_char(c: char) -> bool {
    c.is_ascii_lowercase() || c.is_ascii_digit() || c == '.' || c == '_'
}

/// `[@#][a-z0-9._]+` -> replacement
fn strip_handles(s: &str, replacement: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut rest = s;
    while let Some(pos) = rest.find(['@', '#']) {
        let after = &rest[pos + 1..];
        let tail = after.trim_start_matches(is_handle_char);
        if tail.len() < after.len() {
            out.push_str(&rest[..pos]);
            out.push_str(replacement);
        } else {
            out.push_str(&rest[..pos + 1]);
        }
        rest = tail;
    }
    out.push_str(rest);
    out
}

/// `[^a-z0-9\s]` -> " "
fn keep_alnum_ws(s: &str) -> String {
    s.chars()
        .map(|c| {
            if c.is_ascii_lowercase() || c.is_ascii_digit() || is_ascii_ws(c) {
                c
            } else {
                ' '
            }
        })
        .collect()
}

/// `split(Regex("\\s+"))`
fn split_ws(s: &str) -> Vec<&str> {
    s.split(is_ascii_ws).collect()
}

fn token_ok(t: &str) -> bool {
    t.encode_utf16().count() >= 2 || t.chars().any(|c| c.is_ascii_digit())
}

/// Token yang dipakai untuk kemiripan Jaccard di deduplicatePosts (urutan asli, boleh duplikat).
pub fn normalize_tokens(text: &str) -> Vec<String> {
    let cleaned = keep_alnum_ws(&strip_handles(&strip_urls(&text.to_lowercase()), " "));
    split_ws(&cleaned)
        .into_iter()
        .filter(|t| token_ok(t))
        .map(str::to_string)
        .collect()
}

const STOP_WORDS: [&str; 21] = [
    "yang", "dan", "atau", "untuk", "dari", "dengan", "di", "ke", "ini", "itu", "yuk", "guys",
    "gaes", "nih", "info", "aja", "banget", "ya", "yg", "the", "and",
];

/// Kotlin `Char.isWhitespace()` untuk `trim()`.
fn kotlin_is_whitespace(c: char) -> bool {
    c.is_whitespace() || matches!(c, '\u{1C}'..='\u{1F}')
}

/// Setara `FreeAiRouter.buildDedupSignature`.
pub fn dedup_signature(event: &str, item: &str, mall: &str, raw_text: &str) -> String {
    let cleaned = keep_alnum_ws(&strip_handles(&strip_urls(&raw_text.to_lowercase()), " "));
    let mut tokens: Vec<&str> = Vec::new();
    for t in split_ws(&cleaned) {
        if token_ok(t) && !STOP_WORDS.contains(&t) && !tokens.contains(&t) {
            tokens.push(t);
            if tokens.len() == 16 {
                break;
            }
        }
    }

    if tokens.len() >= 4 {
        let mut sorted = tokens.clone();
        sorted.sort_by(|a, b| utf16(a).cmp(&utf16(b)));
        let core = sorted.join("_");
        let hash = java_hash(&utf16(&core)) as u32;
        let prefix: String = core.chars().take(36).collect();
        return format!("sig_{hash}_{prefix}");
    }

    let combined = format!("{event}_{item}_{mall}_{raw_text}").to_lowercase();
    let no_handles = strip_handles(&combined, "");
    let mut collapsed = String::with_capacity(no_handles.len());
    let mut in_ws = false;
    for c in no_handles.chars() {
        if is_ascii_ws(c) {
            if !in_ws {
                collapsed.push(' ');
            }
            in_ws = true;
        } else {
            collapsed.push(c);
            in_ws = false;
        }
    }
    let trimmed = collapsed.trim_matches(kotlin_is_whitespace);
    let units: Vec<u16> = utf16(trimmed).into_iter().take(140).collect();
    format!("sig_{}", java_hash(&units) as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sold_out_cases_match_kotlin_tests() {
        assert!(!looks_sold_out_or_ended("Berlaku sampai stok habis!"));
        assert!(!looks_sold_out_or_ended(
            "Promo berakhir 31 Des, jangan sampai kehabisan"
        ));
        assert!(looks_sold_out_or_ended("Udah habis guys, makasih"));
        assert!(looks_sold_out_or_ended("SOLD OUT"));
        assert!(looks_sold_out_or_ended("Kuota habis ya"));
        assert!(looks_sold_out_or_ended("promo sudah berakhir"));
        assert!(!looks_sold_out_or_ended("menghabiskan waktu"));
    }

    #[test]
    fn java_hash_matches_known_values() {
        assert_eq!(java_hash(&utf16("hello")), 99_162_322);
        assert_eq!(java_hash(&utf16("")), 0);
    }

    #[test]
    fn tokens_strip_urls_handles_and_symbols() {
        let t = normalize_tokens("Promo GRATIS @kopi.kenangan https://x.co/a #diskon 50%! a 1");
        assert_eq!(t, vec!["promo", "gratis", "50", "1"]);
    }

    #[test]
    fn url_and_handle_edges() {
        assert_eq!(
            strip_urls("a http://x b https:// c httphttps://y"),
            "a   b https:// c http "
        );
        assert_eq!(strip_handles("@@a.b# #é #x", "-"), "@-# #é -");
    }

    #[test]
    fn signature_uses_sorted_tokens() {
        let sig = dedup_signature(
            "e",
            "i",
            "m",
            "Gratis kopi susu di Kota Kasablanka hari ini",
        );
        assert_eq!(sig, "sig_1366505318_gratis_hari_kasablanka_kopi_kota_sus");
        // < 4 token -> jalur cadangan dengan hash Java dari teks gabungan
        assert_eq!(
            dedup_signature("Event", "Item", "Mall", "ya"),
            "sig_296330604"
        );
    }
}
