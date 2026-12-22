//! Jembatan JNI: fungsi di sini dipanggil oleh `id.hpdealfinder.core.NewstCore` (Kotlin).
//! Setiap panggilan dibungkus `catch_unwind`; jika Rust panik, Kotlin menerima exception
//! dan otomatis memakai implementasi Kotlin sebagai cadangan.

use jni::objects::{JClass, JIntArray, JObjectArray, JString};
use jni::sys::{jboolean, jdouble, jint, jintArray, jlong, jsize, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use newst_core::{EventIndex, PostKey};
use std::panic::{catch_unwind, AssertUnwindSafe};

const NONE_INT: jint = jint::MIN;

fn read_string(env: &mut JNIEnv, value: &JString) -> Option<String> {
    if value.is_null() {
        return None;
    }
    // SAFETY: semua pemanggil adalah `external fun` Kotlin dengan parameter bertipe String, jadi objeknya
    // pasti java.lang.String. Versi `get_string` biasa mencari kelas String lewat JNI di setiap panggilan.
    unsafe { env.get_string_unchecked(value) }
        .ok()
        .map(|s| s.into())
}

fn to_jstring(env: &mut JNIEnv, value: Option<String>) -> jstring {
    match value {
        Some(v) => env
            .new_string(v)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        None => std::ptr::null_mut(),
    }
}

fn throw_fallback(env: &mut JNIEnv, what: &str) {
    let _ = env.throw_new(
        "java/lang/IllegalStateException",
        format!("newst-core gagal di {what}; memakai implementasi Kotlin"),
    );
}

macro_rules! guarded {
    ($env:ident, $name:literal, $default:expr, $body:block) => {{
        match catch_unwind(AssertUnwindSafe(|| $body)) {
            Ok(value) => value,
            Err(_) => {
                throw_fallback(&mut $env, $name);
                $default
            }
        }
    }};
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeVersion<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    to_jstring(&mut env, Some(newst_core::VERSION.to_string()))
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeLooksSoldOut<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    text: JString<'local>,
) -> jboolean {
    let input = read_string(&mut env, &text).unwrap_or_default();
    let result = guarded!(env, "looksSoldOut", false, {
        newst_core::looks_sold_out_or_ended(&input)
    });
    if result {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeExtractEndDate<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    text: JString<'local>,
    reference_millis: jlong,
) -> jstring {
    let input = read_string(&mut env, &text).unwrap_or_default();
    let result = guarded!(env, "extractEndDate", None, {
        newst_core::extract_end_date_iso(&input, reference_millis)
    });
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeNormalizeDate<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    raw: JString<'local>,
    reference_millis: jlong,
) -> jstring {
    let input = read_string(&mut env, &raw).unwrap_or_default();
    let result = guarded!(env, "normalizeDate", None, {
        newst_core::normalize_to_iso(&input, reference_millis)
    });
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeDaysUntil<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    iso: JString<'local>,
    now_millis: jlong,
) -> jint {
    let input = read_string(&mut env, &iso).unwrap_or_default();
    guarded!(env, "daysUntil", NONE_INT, {
        newst_core::days_until(&input, now_millis)
            .map(|d| d.clamp((jint::MIN + 1) as i64, jint::MAX as i64) as jint)
            .unwrap_or(NONE_INT)
    })
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeIsPast<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    iso: JString<'local>,
    now_millis: jlong,
) -> jboolean {
    let input = read_string(&mut env, &iso).unwrap_or_default();
    let result = guarded!(env, "isPast", false, {
        newst_core::is_past(&input, now_millis)
    });
    if result {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeDedupSignature<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    event: JString<'local>,
    item: JString<'local>,
    mall: JString<'local>,
    raw_text: JString<'local>,
) -> jstring {
    let event = read_string(&mut env, &event).unwrap_or_default();
    let item = read_string(&mut env, &item).unwrap_or_default();
    let mall = read_string(&mut env, &mall).unwrap_or_default();
    let raw_text = read_string(&mut env, &raw_text).unwrap_or_default();
    let result = guarded!(env, "dedupSignature", None, {
        Some(newst_core::dedup_signature(&event, &item, &mall, &raw_text))
    });
    to_jstring(&mut env, result)
}

/// Token dipisah '\n' (token tidak pernah berisi baris baru).
#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeNormalizeTokens<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    text: JString<'local>,
) -> jstring {
    let input = read_string(&mut env, &text).unwrap_or_default();
    let result = guarded!(env, "normalizeTokens", None, {
        Some(newst_core::normalize_tokens(&input).join("\n"))
    });
    to_jstring(&mut env, result)
}

/// Baris 1: token dipisah spasi. Baris 2: entitas dipisah spasi.
#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeTitleSignature<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    title: JString<'local>,
    url: JString<'local>,
) -> jstring {
    let title = read_string(&mut env, &title).unwrap_or_default();
    let url = read_string(&mut env, &url).unwrap_or_default();
    let result = guarded!(env, "titleSignature", None, {
        Some(format!(
            "{}\n{}",
            newst_core::title_tokens(&title).join(" "),
            newst_core::title_entities(&title, &url).join(" ")
        ))
    });
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeLooksIndonesian<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    text: JString<'local>,
) -> jboolean {
    let input = read_string(&mut env, &text).unwrap_or_default();
    guarded!(env, "looksIndonesian", false, {
        newst_core::looks_indonesian(&input)
    }) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeIsFoodText<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    lower: JString<'local>,
) -> jboolean {
    let input = read_string(&mut env, &lower).unwrap_or_default();
    guarded!(env, "isFoodText", false, {
        newst_core::is_food_text(&input)
    }) as jboolean
}

/// Indeks postingan yang dipertahankan; null bila masukan tidak bisa dibaca.
#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeDedupPosts<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    texts: JObjectArray<'local>,
    authors: JIntArray<'local>,
    images: JIntArray<'local>,
    referrals: JIntArray<'local>,
) -> jintArray {
    let Some(posts) = read_posts(&mut env, &texts, &authors, &images, &referrals) else {
        return std::ptr::null_mut();
    };
    let kept: Option<Vec<jint>> = guarded!(env, "dedupPosts", None, {
        Some(
            newst_core::dedup_posts(&posts)
                .into_iter()
                .map(|i| i as jint)
                .collect(),
        )
    });
    let Some(kept) = kept else {
        return std::ptr::null_mut();
    };
    let Ok(out) = env.new_int_array(kept.len() as jsize) else {
        return std::ptr::null_mut();
    };
    match env.set_int_array_region(&out, 0, &kept) {
        Ok(()) => out.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn read_posts<'local>(
    env: &mut JNIEnv<'local>,
    texts: &JObjectArray<'local>,
    authors: &JIntArray<'local>,
    images: &JIntArray<'local>,
    referrals: &JIntArray<'local>,
) -> Option<Vec<PostKey>> {
    let count = env.get_array_length(texts).ok()?;
    let mut author_ids = vec![0; count as usize];
    let mut image_ids = vec![0; count as usize];
    let mut referral_ids = vec![0; count as usize];
    env.get_int_array_region(authors, 0, &mut author_ids).ok()?;
    env.get_int_array_region(images, 0, &mut image_ids).ok()?;
    env.get_int_array_region(referrals, 0, &mut referral_ids)
        .ok()?;
    let mut posts = Vec::with_capacity(count as usize);
    for i in 0..count {
        let text = JString::from(env.get_object_array_element(texts, i).ok()?);
        let value = read_string(env, &text)?;
        // Tabel referensi lokal JNI terbatas, jadi langsung dilepas.
        let _ = env.delete_local_ref(text);
        posts.push(PostKey {
            text: value,
            author: author_ids[i as usize],
            image: image_ids[i as usize],
            referral: referral_ids[i as usize],
        });
    }
    Some(posts)
}

// ---------------------------------------------------------------- indeks peristiwa Radar Global
//
// `handle` adalah pointer dari `nativeEventIndexNew`. Hanya `EventMatcher` (Kotlin) yang memegangnya:
// ia tidak pernah mengirim 0, melepasnya tepat sekali, dan tidak memakainya dari dua thread sekaligus.

unsafe fn event_index<'a>(handle: jlong) -> &'a mut EventIndex {
    &mut *(handle as *mut EventIndex)
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeEventIndexNew<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jlong {
    Box::into_raw(Box::new(EventIndex::new())) as jlong
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeEventIndexFree<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
) {
    drop(unsafe { Box::from_raw(handle as *mut EventIndex) });
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeEventIndexPushFront<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
    tokens: JString<'local>,
    entities: JString<'local>,
    published_millis: jlong,
) {
    let tokens = read_string(&mut env, &tokens).unwrap_or_default();
    let entities = read_string(&mut env, &entities).unwrap_or_default();
    guarded!(env, "eventIndexPushFront", (), {
        unsafe { event_index(handle) }.push_front(&tokens, &entities, published_millis)
    })
}

#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeEventIndexReplace<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
    index: jint,
    tokens: JString<'local>,
    entities: JString<'local>,
    published_millis: jlong,
) -> jboolean {
    let tokens = read_string(&mut env, &tokens).unwrap_or_default();
    let entities = read_string(&mut env, &entities).unwrap_or_default();
    guarded!(env, "eventIndexReplace", false, {
        usize::try_from(index).is_ok_and(|i| {
            unsafe { event_index(handle) }.replace(i, &tokens, &entities, published_millis)
        })
    }) as jboolean
}

/// Indeks peristiwa pertama yang sama, atau -1.
#[no_mangle]
pub extern "system" fn Java_id_hpdealfinder_core_NewstCore_nativeEventIndexFind<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    handle: jlong,
    tokens: JString<'local>,
    entities: JString<'local>,
    published_millis: jlong,
    title_threshold: jdouble,
    window_millis: jlong,
) -> jint {
    let tokens = read_string(&mut env, &tokens).unwrap_or_default();
    let entities = read_string(&mut env, &entities).unwrap_or_default();
    guarded!(env, "eventIndexFind", -1, {
        unsafe { event_index(handle) }
            .find(
                &tokens,
                &entities,
                published_millis,
                title_threshold,
                window_millis,
            )
            .map_or(-1, |i| i as jint)
    })
}
