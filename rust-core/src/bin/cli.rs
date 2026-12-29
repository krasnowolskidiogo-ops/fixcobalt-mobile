//! CLI de teste do núcleo Rust no PC (usa exatamente o mesmo código do APK).
//!
//! Uso:
//!   fixcobalt-cli [--mode auto|audio|mute] [--quality max|1080|720|480|360]
//!                 [--cobalt-url URL] [--cobalt-key KEY] [--links|--platform] <link ou texto>

use fixcobalt_core::{
    detect_platform, generate_fix_embed_links, resolve_envelope, ResolveOptions,
};

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let mut options = ResolveOptions::default();
    let mut mode_flag: Option<&str> = None;
    let mut input_parts: Vec<String> = Vec::new();
    let mut i = 0;

    while i < args.len() {
        match args[i].as_str() {
            "--mode" if i + 1 < args.len() => {
                options.mode = args[i + 1].clone();
                i += 2;
            }
            "--quality" if i + 1 < args.len() => {
                options.quality = args[i + 1].clone();
                i += 2;
            }
            "--cobalt-url" if i + 1 < args.len() => {
                options.cobalt_url = args[i + 1].clone();
                i += 2;
            }
            "--cobalt-key" if i + 1 < args.len() => {
                options.cobalt_key = args[i + 1].clone();
                i += 2;
            }
            "--links" => {
                mode_flag = Some("links");
                i += 1;
            }
            "--platform" => {
                mode_flag = Some("platform");
                i += 1;
            }
            "--help" | "-h" => {
                eprintln!(
                    "Uso: fixcobalt-cli [--mode auto|audio|mute] [--quality max|1080|720|480|360] [--cobalt-url URL] [--cobalt-key KEY] [--links|--platform] <link>"
                );
                return;
            }
            other => {
                input_parts.push(other.to_string());
                i += 1;
            }
        }
    }

    let input = input_parts.join(" ");
    if input.trim().is_empty() {
        eprintln!("Informe um link. Use --help para ver as opções.");
        std::process::exit(2);
    }

    match mode_flag {
        Some("links") => {
            let links = generate_fix_embed_links(&input);
            println!(
                "{}",
                serde_json::to_string_pretty(&links).unwrap_or_else(|_| "[]".to_string())
            );
        }
        Some("platform") => {
            let platform = detect_platform(&input);
            println!(
                "{}",
                serde_json::to_string_pretty(&platform).unwrap_or_else(|_| "null".to_string())
            );
        }
        _ => {
            let envelope = resolve_envelope(&input, &options);
            println!(
                "{}",
                serde_json::to_string_pretty(&envelope).unwrap_or_else(|_| "{}".to_string())
            );
            if !envelope.ok {
                std::process::exit(1);
            }
        }
    }
}
