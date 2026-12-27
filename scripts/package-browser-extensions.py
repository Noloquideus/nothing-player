#!/usr/bin/env python3
"""Build unsigned browser-extension ZIPs with root-level manifests and SHA-256 files."""

import argparse
import hashlib
import json
import re
import zipfile
from pathlib import Path


def package_browser(source: Path, output: Path, version: str, browser: str) -> Path:
    manifest_path = source / "manifest.json"
    if not manifest_path.is_file() or manifest_path.is_symlink():
        raise ValueError(f"Missing regular manifest: {manifest_path}")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    manifest_version = version.split("-", 1)[0]
    if manifest.get("manifest_version") != 3 or manifest.get("version") != manifest_version:
        raise ValueError(f"{browser} manifest must use MV3 and version {manifest_version}")

    files = sorted(source.rglob("*"))
    if any(path.is_symlink() for path in files):
        raise ValueError(f"Symlinks not allowed in {browser} build output")
    files = [path for path in files if path.is_file()]
    if len(files) < 2:
        raise ValueError(f"Incomplete {browser} build output")

    archive_path = output / f"nothing-player-{version}-{browser}.zip"
    # Browser developer tools expect manifest.json at the extension root, not
    # under a dist/chrome or dist/firefox directory inside the ZIP.
    with zipfile.ZipFile(archive_path, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in files:
            archive.write(path, path.relative_to(source).as_posix())
    with zipfile.ZipFile(archive_path) as archive:
        if "manifest.json" not in archive.namelist() or archive.testzip() is not None:
            raise ValueError(f"Invalid archive: {archive_path}")

    with archive_path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    archive_path.with_suffix(".zip.sha256").write_text(
        f"{digest}  {archive_path.name}\n", encoding="ascii", newline="\n"
    )
    return archive_path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True, help="Release version, without v prefix")
    parser.add_argument("--source", type=Path, default=Path("browser-extension/dist"))
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if not re.fullmatch(r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)(?:-[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*)?", args.version):
        parser.error("Expected numeric major.minor.patch with optional prerelease suffix")
    args.output.mkdir(parents=True, exist_ok=True)
    for browser in ("chrome", "firefox"):
        path = package_browser(args.source / browser, args.output, args.version, browser)
        print(f"Verified {path} ({path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
