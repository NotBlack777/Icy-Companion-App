use jni::JNIEnv;
use jni::objects::{JClass, JString, JObjectArray, JByteArray, JIntArray};
use jni::sys::{jint, jdouble, jfloat};
use sha2::{Digest, Sha256};

fn jstring_to_string(env: &JNIEnv, value: JString) -> String {
    env.get_string(&value).map(|s| s.into()).unwrap_or_default()
}

fn string_array(env: &JNIEnv, arr: &JObjectArray) -> Vec<String> {
    let len = env.get_array_length(arr).unwrap_or(0) as usize;
    let mut out = Vec::with_capacity(len);
    for i in 0..len {
        let value = env
            .get_object_array_element(arr, i as i32)
            .ok()
            .and_then(|o| JString::from(o))
            .map(|s| jstring_to_string(env, s))
            .unwrap_or_default();
        out.push(value);
    }
    out
}

#[no_mangle]
pub extern "C" fn Java_dev_hub_app_rust_RustBridge_ping(
    env: JNIEnv,
    _class: JClass,
) -> jni::sys::jstring {
    match env.new_string("rust-ok") {
        Ok(value) => value.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "C" fn Java_dev_hub_app_rust_RustBridge_sha256(
    env: JNIEnv,
    _class: JClass,
    input: JByteArray,
) -> JByteArray {
    let data = env.convert_byte_array(&input).unwrap_or_default();
    let mut hasher = Sha256::new();
    hasher.update(&data);
    let result = hasher.finalize();
    env.byte_array_from_slice(&result).unwrap_or_else(|_| JByteArray::default())
}

#[no_mangle]
pub extern "C" fn Java_dev_hub_app_rust_RustBridge_storeSearch(
    env: JNIEnv,
    _class: JClass,
    names: JObjectArray,
    authors: JObjectArray,
    repos: JObjectArray,
    descriptions: JObjectArray,
    added_at: JObjectArray,
    release_dates: JObjectArray,
    query: JString,
    sort: jint,
) -> JIntArray {
    let name_values = string_array(&env, &names);
    let author_values = string_array(&env, &authors);
    let repo_values = string_array(&env, &repos);
    let description_values = string_array(&env, &descriptions);
    let added_values = string_array(&env, &added_at);
    let release_values = string_array(&env, &release_dates);
    let needle = jstring_to_string(&env, query).trim().to_lowercase();
    let len = name_values.len();

    let mut matched: Vec<usize> = (0..len)
        .filter(|&i| {
            if needle.is_empty() {
                true
            } else {
                name_values[i].to_lowercase().contains(&needle)
                    || author_values[i].to_lowercase().contains(&needle)
                    || repo_values[i].to_lowercase().contains(&needle)
                    || description_values[i].to_lowercase().contains(&needle)
            }
        })
        .collect();

    match sort {
        0 => matched.sort_by(|&a, &b| {
            name_values[a].to_lowercase().cmp(&name_values[b].to_lowercase())
        }),
        1 => matched.sort_by(|&a, &b| {
            let da = if added_values[a].trim().is_empty() {
                release_values[a].trim().to_string()
            } else {
                added_values[a].trim().to_string()
            };
            let db = if added_values[b].trim().is_empty() {
                release_values[b].trim().to_string()
            } else {
                added_values[b].trim().to_string()
            };
            db.cmp(&da).then(name_values[a].to_lowercase().cmp(&name_values[b].to_lowercase()))
        }),
        2 => matched.sort_by(|&a, &b| {
            let da = release_values[a].trim();
            let db = release_values[b].trim();
            db.cmp(&da).then(name_values[a].to_lowercase().cmp(&name_values[b].to_lowercase()))
        }),
        _ => {}
    }

    let result: Vec<jint> = matched.into_iter().map(|i| i as jint).collect();
    env.int_array_from_slice(&result).unwrap_or_else(|_| JIntArray::default())
}

#[no_mangle]
pub extern "C" fn Java_dev_hub_app_rust_RustBridge_effectSimulation(
    _env: JNIEnv,
    _class: JClass,
    iterations: jint,
    layers: jint,
    density: jfloat,
) -> jdouble {
    let iterations = iterations.max(1) as usize;
    let layers = layers.clamp(1, 12) as usize;
    let density = if density.is_nan() { 0.0 } else { density.clamp(0.0, 1.0) };
    let count = ((1200.0 * density) as usize).min(1200);
    let mut acc = 0.0f64;
    for frame in 0..iterations {
        for layer in 0..layers {
            for i in 0..count {
                let a = hash01(i as i32, (layer + frame) as i32);
                let b = hash01(i as i32, (layer + frame + 7) as i32);
                acc += (a * 6.2831853).sin() * (b * 6.2831853).cos()
                    + (i + layer + frame) as f64 * 0.000001;
            }
        }
    }
    acc
}

fn hash01(index: i32, salt: i32) -> f32 {
    let mut x = index * 374761393 + salt * 668265263;
    x = (x ^ (x as u32 >> 13) as i32) * 1274126177;
    (x & 0x7fffffff) as f32 / 2147483647.0
}
