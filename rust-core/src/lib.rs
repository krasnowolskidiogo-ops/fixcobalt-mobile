//! Núcleo do FixCobalt Mobile.
//!
//! Este crate é compilado como biblioteca nativa Android (`libfixcobalt_core.so`)
//! e exposto ao Kotlin via JNI. A função [`resolve`] também pode ser usada em
//! testes e na CLI (`fixcobalt-cli`) no PC.

pub mod links;
pub mod model;
pub mod resolvers;

pub use links::{
    detect_platform, extract_first_url, generate_fix_embed_links, normalize_input, PlatformInfo,
};
pub use model::{DownloadOption, ResolveEnvelope, ResolveOptions, ResolveResult};
pub use resolvers::resolve;

/// Resolve um link e devolve o envelope JSON usado pela ponte JNI e pela CLI.
pub fn resolve_envelope(input: &str, options: &ResolveOptions) -> ResolveEnvelope {
    match resolve(input, options) {
        Ok(result) => ResolveEnvelope::success(result),
        Err(message) => ResolveEnvelope::failure(message),
    }
}

/// Versão do núcleo (mantida em sincronia com o Cargo.toml e o app).
pub fn core_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}

#[cfg(target_os = "android")]
mod android_bridge {
    use super::*;
    use jni::objects::{JClass, JString};
    use jni::sys::jstring;
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};

    fn read_string(env: &mut JNIEnv, value: &JString) -> String {
        let converted: Result<String, _> = env
            .get_string(value)
            .map(|java_string| java_string.into());
        converted.unwrap_or_default()
    }

    fn write_string(env: &mut JNIEnv, value: String) -> jstring {
        match env.new_string(value) {
            Ok(java_string) => java_string.into_raw(),
            Err(_) => std::ptr::null_mut(),
        }
    }

    fn guarded(operation: impl FnOnce() -> String) -> String {
        match catch_unwind(AssertUnwindSafe(operation)) {
            Ok(value) => value,
            Err(_) => {
                r#"{"ok":false,"error":"Falha interna no núcleo Rust. Tente novamente."}"#.to_string()
            }
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_fixcobalt_app_core_RustCore_nativeResolve(
        mut env: JNIEnv,
        _class: JClass,
        input: JString,
        mode: JString,
        quality: JString,
        cobalt_url: JString,
        cobalt_key: JString,
    ) -> jstring {
        let input = read_string(&mut env, &input);
        let mode = read_string(&mut env, &mode);
        let quality = read_string(&mut env, &quality);
        let cobalt_url = read_string(&mut env, &cobalt_url);
        let cobalt_key = read_string(&mut env, &cobalt_key);

        let payload = guarded(|| {
            let options = ResolveOptions {
                mode,
                quality,
                cobalt_url,
                cobalt_key,
            };
            let envelope = resolve_envelope(&input, &options);
            serde_json::to_string(&envelope).unwrap_or_else(|_| {
                r#"{"ok":false,"error":"Não foi possível serializar a resposta do núcleo."}"#.to_string()
            })
        });
        write_string(&mut env, payload)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_fixcobalt_app_core_RustCore_nativeFixEmbedLinks(
        mut env: JNIEnv,
        _class: JClass,
        input: JString,
    ) -> jstring {
        let input = read_string(&mut env, &input);
        let payload = guarded(|| {
            let links = generate_fix_embed_links(&input);
            serde_json::to_string(&links).unwrap_or_else(|_| "[]".to_string())
        });
        write_string(&mut env, payload)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_fixcobalt_app_core_RustCore_nativeDetectPlatform(
        mut env: JNIEnv,
        _class: JClass,
        input: JString,
    ) -> jstring {
        let input = read_string(&mut env, &input);
        let payload = guarded(|| match detect_platform(&input) {
            Some(platform) => serde_json::to_string(&platform).unwrap_or_else(|_| "null".to_string()),
            None => "null".to_string(),
        });
        write_string(&mut env, payload)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_fixcobalt_app_core_RustCore_nativeExtractUrl(
        mut env: JNIEnv,
        _class: JClass,
        input: JString,
    ) -> jstring {
        let input = read_string(&mut env, &input);
        let payload = guarded(|| extract_first_url(&input).unwrap_or_default());
        write_string(&mut env, payload)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_fixcobalt_app_core_RustCore_nativeVersion(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let mut env = env;
        write_string(&mut env, core_version().to_string())
    }
}
