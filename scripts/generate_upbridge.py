#!/usr/bin/env python3
"""Gera o upbridge.json consumido pelo botão "Atualizar agora" do FixCobalt Mobile.

O manifesto acompanha o APK na release móvel `dev-latest` do GitHub:

    {
      "app": "FixCobalt",
      "package": "com.fixcobalt.app",
      "versionCode": 1,
      "versionName": "1.0.0",
      "apk": "FixCobalt.apk",
      "sha256": "...",
      "size": 8123456,
      "releaseTag": "dev-latest",
      "notes": "primeiras linhas de docs/RELEASE_NOTES.md"
    }

Uso:
    python scripts/generate_upbridge.py --apk dist/FixCobalt.apk \
        --version-code 1 --version-name 1.0.0 \
        --notes docs/RELEASE_NOTES.md --out dist/upbridge.json
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
from datetime import datetime, timezone
from pathlib import Path

REPO = "krasnowolskidiogo-ops/fixcobalt-mobile"
RELEASE_TAG = "dev-latest"


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def read_version_from_properties(path: Path) -> tuple[int, str]:
    values: dict[str, str] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if "=" in line:
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip()
    return int(values["VERSION_CODE"]), values["VERSION_NAME"]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--version-code", type=int)
    parser.add_argument("--version-name")
    parser.add_argument("--version-file", type=Path, default=Path("version.properties"))
    parser.add_argument("--notes", type=Path)
    args = parser.parse_args()

    apk: Path = args.apk
    if not apk.exists():
        raise SystemExit(f"APK não encontrado: {apk}")

    version_code = args.version_code
    version_name = args.version_name
    if version_code is None or version_name is None:
        vc, vn = read_version_from_properties(args.version_file)
        version_code = version_code or vc
        version_name = version_name or vn

    if not re.fullmatch(r"\d+(\.\d+){1,3}", str(version_name)):
        raise SystemExit(f"VERSION_NAME inválido: {version_name!r} (use algo como 1.0.0)")

    notes = ""
    if args.notes and args.notes.exists():
        notes = args.notes.read_text(encoding="utf-8").strip()
    notes = "\n".join(notes.splitlines()[:80])[:1500]

    manifest = {
        "app": "FixCobalt",
        "package": "com.fixcobalt.app",
        "versionCode": int(version_code),
        "versionName": str(version_name),
        "apk": "FixCobalt.apk",
        "sha256": sha256_of(apk),
        "size": apk.stat().st_size,
        "releaseTag": RELEASE_TAG,
        "repo": REPO,
        "downloadUrl": f"https://github.com/{REPO}/releases/download/{RELEASE_TAG}/FixCobalt.apk",
        "notes": notes,
        "builtAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }

    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"upbridge.json gerado: v{version_name} (código {version_code}), sha256={manifest['sha256']}")


if __name__ == "__main__":
    main()
