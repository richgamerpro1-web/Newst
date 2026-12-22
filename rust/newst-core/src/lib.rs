//! newst-core: logika inti MallHunt AI (Newst) yang dipindah dari Kotlin ke Rust.
//!
//! Setiap fungsi publik adalah port 1:1 dari versi Kotlin dan diuji kesetaraannya
//! (lihat `RustParityTest.kt`). Crate ini sengaja tanpa dependensi eksternal.

mod chars;
pub mod dates;
pub mod events;
pub mod promos;
pub mod text;
mod unicode_tables;
pub mod wib;

pub use dates::{days_until, extract_end_date_iso, is_past, normalize_to_iso};
pub use events::{looks_indonesian, title_entities, title_tokens, EventIndex};
pub use promos::{dedup_posts, is_food_text, PostKey};
pub use text::{dedup_signature, looks_sold_out_or_ended, normalize_tokens};

pub const VERSION: &str = env!("CARGO_PKG_VERSION");
