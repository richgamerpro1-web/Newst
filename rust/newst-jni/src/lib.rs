//! Jembatan JNI: fungsi di sini dipanggil oleh `id.hpdealfinder.core.NewstCore` (Kotlin).
//! Setiap panggilan dibungkus `catch_unwind`; jika Rust panik, Kotlin menerima exception
//! dan otomatis memakai implementasi Kotlin sebagai cadangan.

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

const NONE_INT: jint = jint::MIN;

fn read_string(env: &mut JNIEnv, value: &JString) -> Option<String> {
    if value.is_null() {
        return None;
    }
    env.get_string(value).ok().map(|s| s.into())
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
