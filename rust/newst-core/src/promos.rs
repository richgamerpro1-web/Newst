//! Filter promo makanan Mode Swipe dan dedup postingan Threads.
//! Port 1:1 dari `SwipeDeckMath.isFoodPromo` dan `ThreadsScraperService.deduplicatePosts`.

use crate::chars::is_letter;
use crate::text::normalize_tokens;
use std::collections::HashMap;

const FOOD_WORDS: &[&str] = &[
    "makan",
    "makanan",
    "minum",
    "minuman",
    "kopi",
    "coffee",
    "kafe",
    "cafe",
    "resto",
    "restoran",
    "food",
    "burger",
    "pizza",
    "ayam",
    "chicken",
    "boba",
    "teh",
    "tea",
    "es krim",
    "ice cream",
    "donat",
    "donut",
    "roti",
    "bakery",
    "mie",
    "ramen",
    "sushi",
    "nasi",
    "bakso",
    "sate",
    "martabak",
    "snack",
    "jajan",
    "dessert",
    "cake",
    "kue",
    "matcha",
    "latte",
    "mcd",
    "kfc",
    "starbucks",
    "janji jiwa",
    "kopi kenangan",
    "mixue",
    "chatime",
    "hokben",
    "solaria",
    "pempek",
    "seblak",
    "dimsum",
    "steak",
    "breakfast",
    "lunch",
    "dinner",
    "kuliner",
    "buffet",
    "all you can eat",
    "bubble tea",
    "seafood",
    "soto",
    "geprek",
    "richeese",
    "burger king",
    "pizza hut",
    "domino",
    "fore coffee",
    "tomoro",
    "tealive",
    "kopi susu",
    "gofood",
    "grabfood",
    "shopeefood",
];

/// Teks (sudah huruf kecil) memuat kata makanan utuh: `(?<!\p{L})kata(?!\p{L})`.
pub fn is_food_text(lower: &str) -> bool {
    let mut prev_is_letter = false;
    for (pos, c) in lower.char_indices() {
        if !prev_is_letter && c.is_ascii_lowercase() {
            let rest = &lower[pos..];
            let hit = FOOD_WORDS.iter().any(|w| {
                rest.strip_prefix(w)
                    .is_some_and(|after| !after.chars().next().is_some_and(is_letter))
            });
            if hit {
                return true;
            }
        }
        prev_is_letter = is_letter(c);
    }
    false
}

/// Satu postingan untuk [`dedup_posts`], sudah diurutkan dari kualitas tertinggi.
pub struct PostKey {
    pub text: String,
    /// Nomor penulis (sama = penulis sama, huruf besar/kecil diabaikan).
    pub author: i32,
    /// Nomor gambar pertama; negatif = tidak ada gambar.
    pub image: i32,
    /// Nomor kumpulan kode referral Claude; negatif = tidak memuat link referral.
    pub referral: i32,
}

/// Indeks postingan yang dipertahankan, dalam urutan masukan.
pub fn dedup_posts(posts: &[PostKey]) -> Vec<usize> {
    let mut ids: HashMap<String, u32> = HashMap::new();
    let mut accepted: Vec<(usize, Vec<u32>)> = Vec::new();
    for (index, post) in posts.iter().enumerate() {
        let mut tokens: Vec<u32> = normalize_tokens(&post.text)
            .into_iter()
            .map(|t| {
                let next = ids.len() as u32;
                *ids.entry(t).or_insert(next)
            })
            .collect();
        tokens.sort_unstable();
        tokens.dedup();

        let duplicate = accepted.iter().any(|(kept, kept_tokens)| {
            let kept = &posts[*kept];
            // Kalimat referral sering sama persis: yang membedakan hanya kodenya.
            if post.referral >= 0 || kept.referral >= 0 {
                return post.referral == kept.referral;
            }
            let same_image = post.image >= 0 && post.image == kept.image;
            if tokens.is_empty() || kept_tokens.is_empty() {
                return same_image;
            }
            let inter = crate::events::shared(&tokens, kept_tokens);
            let jaccard = inter as f64 / (tokens.len() + kept_tokens.len() - inter) as f64;
            let same_author = post.author == kept.author;
            jaccard >= if same_author { 0.72 } else { 0.82 }
                || same_image && (same_author && jaccard >= 0.50 || jaccard >= 0.72)
        });
        if !duplicate {
            accepted.push((index, tokens));
        }
    }
    accepted.into_iter().map(|(index, _)| index).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn food_needs_whole_words() {
        assert!(is_food_text("gratis kopi susu"));
        assert!(is_food_text("diskon es krim!"));
        assert!(is_food_text("#kopi50"));
        assert!(!is_food_text("teknik mesin"));
        assert!(!is_food_text("kopiña"));
        assert!(!is_food_text(""));
    }

    #[test]
    fn dedup_uses_text_author_and_image() {
        let post = |text: &str, author, image| PostKey {
            text: text.into(),
            author,
            image,
            referral: -1,
        };
        let posts = [
            post("gratis kopi susu di mall kota kasablanka hari ini", 0, 0),
            post("Gratis kopi susu di mall Kota Kasablanka hari ini!!", 1, -1),
            post("bazar buku murah di bandung akhir pekan", 0, 1),
            post("", 2, 1),
            post("", 2, -1),
        ];
        assert_eq!(dedup_posts(&posts), vec![0, 2, 4]);
        assert!(dedup_posts(&[]).is_empty());
    }

    #[test]
    fn referral_posts_are_compared_by_code_only() {
        let post = |text: &str, referral| PostKey {
            text: text.into(),
            author: 0,
            image: 0,
            referral,
        };
        let posts = [
            post("gratis claude seminggu", 0),
            post("gratis claude seminggu", 1),
            post("kalimat lain sama sekali", 0),
            post("gratis claude seminggu", -1),
            post("gratis claude seminggu", -1),
        ];
        assert_eq!(dedup_posts(&posts), vec![0, 1, 3]);
    }
}
