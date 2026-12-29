package com.fixcobalt.app.core;

/**
 * Ponte JNI para o núcleo Rust (libfixcobalt_core.so).
 * Os nomes dos métodos precisam bater com os símbolos exportados em rust-core/src/lib.rs
 * e são preservados pelo R8 (ver proguard-rules.pro).
 */
public final class RustCore {
    static {
        System.loadLibrary("fixcobalt_core");
    }

    private RustCore() {
    }

    public static native String nativeResolve(
            String input,
            String mode,
            String quality,
            String cobaltUrl,
            String cobaltKey
    );

    public static native String nativeFixEmbedLinks(String input);

    public static native String nativeDetectPlatform(String input);

    public static native String nativeExtractUrl(String input);

    public static native String nativeVersion();
}
