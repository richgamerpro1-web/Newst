//! Pengelompokan berita Radar Global. Port 1:1 dari `EventClusterer` di `IntelIntelligence.kt`.
//!
//! [`EventIndex`] adalah bagian terberat saat sinkronisasi: setiap berita baru dibandingkan dengan
//! hingga ±1.500 peristiwa. Di sini token disimpan sebagai angka terurut, jadi satu perbandingan
//! hanya beberapa operasi bilangan bulat, bukan pencarian `Set<String>`.

use crate::chars::{is_boundary, is_decimal, is_digit, is_letter, len16, utf16};
use std::collections::HashMap;

const STOP_WORDS: &[&str] = &[
    // Inggris
    "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "is", "are", "was", "be",
    "by", "at", "as", "it", "its", "this", "that", "from", "new", "now", "how", "why", "what",
    "you", "your", "will", "can", "has", "have", "after", "about", "into", "over", "more", "than",
    "just", "out", "up", // Indonesia
    "dan", "di", "ke", "dari", "yang", "untuk", "dengan", "ini", "itu", "pada", "akan", "bisa",
    "baru", "jadi", "juga", "atau", "oleh", "dalam", "sudah", "kini", "cara", "apa",
];

fn is_stop_word(w: &str) -> bool {
    // Kata terpanjang di daftar 6 huruf; sebagian besar kata judul gugur di sini.
    w.len() <= 6 && STOP_WORDS.contains(&w)
}

fn is_java_ws(c: char) -> bool {
    matches!(c, ' ' | '\t' | '\n' | '\u{0B}' | '\u{0C}' | '\r')
}

/// `\[r/[^\]\s]+\]` -> " "
fn strip_subreddit_tags(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut rest = s;
    while let Some(pos) = rest.find("[r/") {
        out.push_str(&rest[..pos]);
        let body = &rest[pos + 3..];
        let end = body.find(|c| c == ']' || is_java_ws(c));
        match end {
            Some(e) if e > 0 && body.as_bytes()[e] == b']' => {
                out.push(' ');
                rest = &body[e + 1..];
            }
            _ => {
                out.push('[');
                rest = &rest[pos + 1..];
            }
        }
    }
    out.push_str(rest);
    out
}

fn push_unique(out: &mut Vec<String>, value: String) {
    if !out.contains(&value) {
        out.push(value);
    }
}

/// Setara `EventClusterer.tokens` (urutan kemunculan, tanpa duplikat).
pub fn title_tokens(title: &str) -> Vec<String> {
    let cleaned = strip_subreddit_tags(&title.to_lowercase());
    let mut out = Vec::new();
    for piece in cleaned
        .split(|c: char| !(is_letter(c) || c.is_numeric() || matches!(c, '.' | '+' | '#' | '-')))
    {
        let word = piece.trim_matches(|c| matches!(c, '.' | '-' | '+'));
        let units = len16(word);
        if !(units >= 2 || word.chars().any(is_decimal)) || is_stop_word(word) {
            continue;
        }
        let stem = if units > 4 && word.ends_with('s') && !word.ends_with("ss") {
            &word[..word.len() - 1]
        } else {
            word
        };
        push_unique(&mut out, stem.to_string());
    }
    out
}

fn lower_unit(c: u16) -> u16 {
    if (b'A' as u16..=b'Z' as u16).contains(&c) {
        c + 32
    } else {
        c
    }
}

fn starts_with_ci(t: &[u16], pos: usize, lit: &str) -> bool {
    pos + lit.len() <= t.len()
        && lit
            .bytes()
            .enumerate()
            .all(|(i, b)| lower_unit(t[pos + i]) == b as u16)
}

fn is_alnum_ci(c: u16) -> bool {
    is_digit(c) || (b'a' as u16..=b'z' as u16).contains(&lower_unit(c))
}

fn digits_at(t: &[u16], pos: usize) -> usize {
    t[pos.min(t.len())..]
        .iter()
        .take_while(|&&c| is_digit(c))
        .count()
}

/// `cve-\d{4}-\d{4,7}`; mengembalikan posisi akhir.
fn match_cve(t: &[u16], pos: usize) -> Option<usize> {
    if !starts_with_ci(t, pos, "cve-") || digits_at(t, pos + 4) < 4 {
        return None;
    }
    let dash = pos + 8;
    if t.get(dash) != Some(&(b'-' as u16)) {
        return None;
    }
    let n = digits_at(t, dash + 1);
    (n >= 4).then(|| dash + 1 + n.min(7))
}

/// `ghsa(-[0-9a-z]{4}){3}`
fn match_ghsa(t: &[u16], pos: usize) -> Option<usize> {
    if !starts_with_ci(t, pos, "ghsa") {
        return None;
    }
    let end = pos + 4 + 15;
    if end > t.len() {
        return None;
    }
    let ok = t[pos + 4..end]
        .chunks(5)
        .all(|g| g[0] == b'-' as u16 && g[1..].iter().all(|&c| is_alnum_ci(c)));
    ok.then_some(end)
}

/// `(-[a-z0-9.]+)?\b` dengan urutan backtracking yang sama dengan regex.
fn match_version_tail(t: &[u16], pos: usize) -> Option<usize> {
    if t.get(pos) == Some(&(b'-' as u16)) {
        let run = t[pos + 1..]
            .iter()
            .take_while(|&&c| is_alnum_ci(c) || c == b'.' as u16)
            .count();
        for len in (1..=run).rev() {
            if is_boundary(t, pos + 1 + len) {
                return Some(pos + 1 + len);
            }
        }
    }
    is_boundary(t, pos).then_some(pos)
}

/// `\bv?\d+\.\d+(\.\d+)?(-[a-z0-9.]+)?\b`
fn match_version(t: &[u16], pos: usize) -> Option<usize> {
    if !is_boundary(t, pos) {
        return None;
    }
    let dot = b'.' as u16;
    let start = if lower_unit(t[pos]) == b'v' as u16 {
        pos + 1
    } else {
        pos
    };
    let major = digits_at(t, start);
    if major == 0 || t.get(start + major) != Some(&dot) {
        return None;
    }
    let minor_start = start + major + 1;
    for minor in (1..=digits_at(t, minor_start)).rev() {
        let after = minor_start + minor;
        if t.get(after) == Some(&dot) {
            for patch in (1..=digits_at(t, after + 1)).rev() {
                if let Some(end) = match_version_tail(t, after + 1 + patch) {
                    return Some(end);
                }
            }
        }
        if let Some(end) = match_version_tail(t, after) {
            return Some(end);
        }
    }
    None
}

/// `Regex.findAll` untuk pencocok di atas; hasilnya sudah huruf kecil. `first` = syarat unit pertama.
fn find_all(
    t: &[u16],
    first: fn(u16) -> bool,
    matcher: fn(&[u16], usize) -> Option<usize>,
) -> Vec<String> {
    let mut out = Vec::new();
    let mut pos = 0;
    while pos < t.len() {
        if !first(t[pos]) {
            pos += 1;
            continue;
        }
        match matcher(t, pos) {
            Some(end) => {
                out.push(String::from_utf16_lossy(&t[pos..end]).to_lowercase());
                pos = end;
            }
            None => pos += 1,
        }
    }
    out
}

/// Grup 1 dari `github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)`.
fn github_repo(url: &str) -> Option<String> {
    let ok = |c: &char| c.is_ascii_alphanumeric() || matches!(c, '_' | '.' | '-');
    let mut rest = url;
    while let Some(pos) = rest.find("github.com/") {
        let body = &rest[pos + "github.com/".len()..];
        let owner = body.chars().take_while(ok).count();
        if owner > 0 && body.as_bytes().get(owner) == Some(&b'/') {
            let name = body[owner + 1..].chars().take_while(ok).count();
            if name > 0 {
                let repo = body[..owner + 1 + name].to_ascii_lowercase();
                return Some(repo.strip_suffix(".git").unwrap_or(&repo).to_string());
            }
        }
        rest = &rest[pos + 1..];
    }
    None
}

/// Setara `EventClusterer.entities` tanpa `extraKeys` (ditambahkan pemanggil di akhir).
pub fn title_entities(title: &str, url: &str) -> Vec<String> {
    let units = utf16(title);
    let mut out = Vec::new();
    for v in find_all(&units, |c| lower_unit(c) == b'c' as u16, match_cve) {
        push_unique(&mut out, format!("cve:{v}"));
    }
    for v in find_all(&units, |c| lower_unit(c) == b'g' as u16, match_ghsa) {
        push_unique(&mut out, format!("ghsa:{v}"));
    }
    if let Some(repo) = github_repo(url) {
        push_unique(&mut out, format!("repo:{repo}"));
    }
    for v in find_all(
        &units,
        |c| is_digit(c) || lower_unit(c) == b'v' as u16,
        match_version,
    ) {
        push_unique(
            &mut out,
            format!("ver:{}", v.strip_prefix('v').unwrap_or(&v)),
        );
    }

    let cleaned = strip_subreddit_tags(title);
    let words = cleaned
        .split(|c: char| !(is_letter(c) || c.is_numeric() || c == '-'))
        .filter(|w| !w.is_empty());
    for (index, word) in words.enumerate() {
        // Kotlin memeriksa per unit UTF-16, jadi karakter di luar BMP tidak pernah dianggap huruf besar/kecil.
        let bmp = |c: char| c.len_utf16() == 1;
        let units = len16(word);
        let is_acronym = (2..=8).contains(&units)
            && word
                .chars()
                .all(|c| bmp(c) && (c.is_uppercase() || is_decimal(c)))
            && word.chars().any(is_letter);
        let mut chars = word.chars();
        let is_proper_noun = index > 0
            && units >= 3
            && chars.next().is_some_and(|c| bmp(c) && c.is_uppercase())
            && chars.any(|c| bmp(c) && c.is_lowercase());
        if is_acronym || is_proper_noun {
            let lower = word.to_lowercase();
            if !is_stop_word(&lower) {
                push_unique(&mut out, format!("ent:{lower}"));
            }
        }
    }
    out
}

/// Setara `looksIndonesian` di `IntelTranslator.kt`.
pub fn looks_indonesian(text: &str) -> bool {
    const MARKERS: [&str; 16] = [
        "yang", "dan", "di", "ke", "dari", "untuk", "dengan", "ini", "itu", "akan", "tidak",
        "adalah", "pada", "bisa", "juga", "sudah",
    ];
    let lower = text.to_lowercase();
    let (mut words, mut hits) = (0usize, 0usize);
    for w in lower.split(|c: char| !c.is_ascii_lowercase()) {
        if !w.is_empty() {
            words += 1;
            hits += MARKERS.contains(&w) as usize;
        }
    }
    words >= 4 && hits as f64 / words as f64 >= 0.12
}

// ---------------------------------------------------------------- indeks peristiwa

struct Signature {
    tokens: Vec<u32>,
    /// Entitas `ver:`.
    versions: Vec<u32>,
    /// Entitas `ent:`.
    names: Vec<u32>,
    /// Entitas `cve:`, `ghsa:`, dan `rel:`.
    strong: Vec<u32>,
    published: i64,
}

/// Jumlah elemen yang sama dari dua daftar terurut tanpa duplikat.
pub(crate) fn shared(a: &[u32], b: &[u32]) -> usize {
    let (mut i, mut j, mut n) = (0, 0, 0);
    while i < a.len() && j < b.len() {
        let (x, y) = (a[i], b[j]);
        n += (x == y) as usize;
        i += (x <= y) as usize;
        j += (y <= x) as usize;
    }
    n
}

/// Daftar peristiwa kandidat; urutan & indeks sama dengan `candidates` di `IntelCollector`.
#[derive(Default)]
pub struct EventIndex {
    ids: HashMap<String, u32>,
    /// `marked[id]` = token kandidat yang sedang dicari; membuat irisan token cukup satu kali baca per token.
    marked: Vec<bool>,
    /// Disimpan terbalik (peristiwa terbaru di akhir) supaya menambah di depan tidak menggeser isi.
    reversed: Vec<Signature>,
}

impl EventIndex {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn len(&self) -> usize {
        self.reversed.len()
    }

    pub fn is_empty(&self) -> bool {
        self.reversed.is_empty()
    }

    fn intern(&mut self, key: &str) -> u32 {
        if let Some(&id) = self.ids.get(key) {
            return id;
        }
        let id = self.ids.len() as u32;
        self.ids.insert(key.to_string(), id);
        id
    }

    /// `tokens` dan `entities` dipisah '\n'.
    fn signature(&mut self, tokens: &str, entities: &str, published: i64) -> Signature {
        let mut sig = Signature {
            tokens: Vec::new(),
            versions: Vec::new(),
            names: Vec::new(),
            strong: Vec::new(),
            published,
        };
        for t in tokens.split('\n').filter(|t| !t.is_empty()) {
            let id = self.intern(t);
            sig.tokens.push(id);
        }
        for e in entities.split('\n') {
            let is_strong = ["cve:", "ghsa:", "rel:"].iter().any(|p| e.starts_with(p));
            let list = if is_strong {
                &mut sig.strong
            } else if e.starts_with("ver:") {
                &mut sig.versions
            } else if e.starts_with("ent:") {
                &mut sig.names
            } else {
                continue;
            };
            list.push(self.intern(e));
        }
        for list in [
            &mut sig.tokens,
            &mut sig.versions,
            &mut sig.names,
            &mut sig.strong,
        ] {
            list.sort_unstable();
            list.dedup();
        }
        sig
    }

    /// `candidates.add(0, …)`
    pub fn push_front(&mut self, tokens: &str, entities: &str, published: i64) {
        let sig = self.signature(tokens, entities, published);
        self.reversed.push(sig);
    }

    /// `candidates[index] = …`; false bila indeks di luar daftar.
    pub fn replace(&mut self, index: usize, tokens: &str, entities: &str, published: i64) -> bool {
        if index >= self.reversed.len() {
            return false;
        }
        let slot = self.reversed.len() - 1 - index;
        self.reversed[slot] = self.signature(tokens, entities, published);
        true
    }

    /// `candidates.indexOfFirst { isSameEvent(candidate, it, config) }`
    pub fn find(
        &mut self,
        tokens: &str,
        entities: &str,
        published: i64,
        title_threshold: f64,
        window_millis: i64,
    ) -> Option<usize> {
        let candidate = self.signature(tokens, entities, published);
        self.marked.resize(self.ids.len(), false);
        for &t in &candidate.tokens {
            self.marked[t as usize] = true;
        }
        let found = self.reversed.iter().rev().position(|e| {
            is_same_event(&candidate, e, &self.marked, title_threshold, window_millis)
        });
        for &t in &candidate.tokens {
            self.marked[t as usize] = false;
        }
        found
    }
}

fn is_same_event(
    c: &Signature,
    e: &Signature,
    marked: &[bool],
    title_threshold: f64,
    window_millis: i64,
) -> bool {
    if !c.strong.is_empty() && !e.strong.is_empty() {
        return shared(&c.strong, &e.strong) > 0;
    }
    if c.published.abs_diff(e.published) as i128 > window_millis as i128 {
        return false;
    }
    let similarity = if c.tokens.is_empty() || e.tokens.is_empty() {
        0.0
    } else {
        let inter: usize = e.tokens.iter().map(|&t| marked[t as usize] as usize).sum();
        inter as f64 / (c.tokens.len() + e.tokens.len() - inter) as f64
    };
    let loose = similarity >= (title_threshold - 0.25).max(0.2);
    if similarity < title_threshold && !loose {
        return false;
    }
    let shared_versions = shared(&c.versions, &e.versions);
    if !c.versions.is_empty() && !e.versions.is_empty() && shared_versions == 0 {
        return false;
    }
    similarity >= title_threshold || shared(&c.names, &e.names) + shared_versions >= 2
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn tokens_drop_stop_words_and_plurals() {
        assert_eq!(
            title_tokens("[r/linux] The Kernels, v6.20 released with C++ and x -- Apa"),
            vec!["kernel", "v6.20", "released"]
        );
    }

    #[test]
    fn entities_cover_every_kind() {
        assert_eq!(
            title_entities(
                "Patch OpenSSH now: CVE-2026-12345, GHSA-ab12-cd34-ef56 in NASA V1.2.3-rc1",
                "https://github.com/Owner/Repo.git/releases"
            ),
            vec![
                "cve:cve-2026-12345",
                "ghsa:ghsa-ab12-cd34-ef56",
                "repo:owner/repo",
                "ver:1.2.3-rc1",
                "ent:openssh",
                "ent:ghsa-ab12-cd34-ef56",
                "ent:nasa",
                "ent:v1",
            ]
        );
    }

    #[test]
    fn index_keeps_kotlin_list_order() {
        const DAY: i64 = 86_400_000;
        let mut index = EventIndex::new();
        index.push_front("linux\nreleased", "ver:6.19", 0);
        index.push_front("openai\nmode\nreasoning", "ent:openai", 0);
        assert_eq!(
            index.find("linux\nreleased", "ver:6.19", DAY, 0.6, 2 * DAY),
            Some(1)
        );
        assert_eq!(
            index.find("linux\nreleased", "ver:6.20", DAY, 0.6, 2 * DAY),
            None
        );
        assert_eq!(
            index.find("linux\nreleased", "ver:6.19", 3 * DAY, 0.6, 2 * DAY),
            None
        );
        assert!(index.replace(0, "x", "cve:cve-2026-0001", 0));
        assert_eq!(
            index.find("y", "cve:cve-2026-0001", 99 * DAY, 0.6, DAY),
            Some(0)
        );
        assert!(!index.replace(2, "x", "", 0));
        assert_eq!(index.len(), 2);
    }

    #[test]
    fn indonesian_markers() {
        assert!(looks_indonesian("Promo ini berlaku untuk semua"));
        assert!(!looks_indonesian("Linux kernel released with fixes"));
        assert!(!looks_indonesian("ini itu dan"));
    }
}
