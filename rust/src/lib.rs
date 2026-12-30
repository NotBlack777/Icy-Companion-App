use jni::JNIEnv;
use jni::objects::JClass;
use jni::sys::jstring;

/// Minimal JNI smoke test for the Rust crate. It returns a fixed string so Kotlin can prove
/// that the native library loaded and a call crossed the JNI boundary.
#[no_mangle]
pub extern "C" fn Java_dev_hub_app_rust_RustBridge_ping(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    match env.new_string("rust-ok") {
        Ok(value) => value.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}
