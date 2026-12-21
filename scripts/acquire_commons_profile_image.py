#!/usr/bin/env python3
"""Find, verify and integrate one freely redistributable Wikimedia Commons image."""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import sys
import urllib.parse
import urllib.request
from pathlib import Path

from generate_catalog_images_comfy import (
    CATALOG, MANIFEST, OUTPUT, RESULTS, dhash, file_sha, load_records,
    normalize, safe_name, sync_catalog_image_state, write_records,
)

ROOT = Path(__file__).resolve().parents[1]
API = "https://commons.wikimedia.org/w/api.php"
ALLOWED_LICENSES = {
    "cc0", "public domain", "cc by 2.0", "cc by 2.5", "cc by 3.0", "cc by 4.0",
    "cc by-sa 2.0", "cc by-sa 2.5", "cc by-sa 3.0", "cc by-sa 4.0",
    "creative commons cc0", "cc0 1.0 universal",
}


def api_json(params: dict[str, str]) -> dict:
    url = API + "?" + urllib.parse.urlencode(params)
    request = urllib.request.Request(url, headers={"User-Agent": "ProPresetsManualCatalog/1.0 (local offline catalog asset audit)"})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.loads(response.read().decode("utf-8"))


def allowed_license(text: str) -> bool:
    normalized = " ".join(text.casefold().replace("-", " ").split())
    return normalized in {" ".join(x.casefold().replace("-", " ").split()) for x in ALLOWED_LICENSES}


def fetch_candidate(query: str) -> tuple[dict, dict]:
    result = api_json({
        "action": "query", "generator": "search", "gsrsearch": query, "gsrnamespace": "6", "gsrlimit": "12",
        "prop": "imageinfo", "iiprop": "url|extmetadata|mime", "iiurlwidth": "1600", "format": "json", "formatversion": "2",
    })
    for page in result.get("query", {}).get("pages", []):
        info = (page.get("imageinfo") or [{}])[0]
        meta = info.get("extmetadata", {})
        license_name = meta.get("LicenseShortName", {}).get("value", "").strip()
        mime = info.get("mime", "")
        if allowed_license(license_name) and mime in {"image/jpeg", "image/png", "image/webp", "image/tiff"}:
            return page, info
    raise RuntimeError("No first-page Commons candidate had an allowed license and supported image format.")


def fetch_title(title: str) -> tuple[dict, dict]:
    result = api_json({
        "action": "query", "titles": title if title.startswith("File:") else "File:" + title,
        "prop": "imageinfo", "iiprop": "url|extmetadata|mime", "iiurlwidth": "1600", "format": "json", "formatversion": "2",
    })
    for page in result.get("query", {}).get("pages", []):
        if page.get("missing") is not None:
            continue
        info = (page.get("imageinfo") or [{}])[0]
        meta = info.get("extmetadata", {})
        license_name = meta.get("LicenseShortName", {}).get("value", "").strip()
        if allowed_license(license_name) and info.get("mime") in {"image/jpeg", "image/png", "image/webp", "image/tiff"}:
            return page, info
        raise RuntimeError(f"Exact Commons file rejected by license or format: {license_name} / {info.get('mime')}")
    raise RuntimeError(f"Commons file not found: {title}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--profile-id", required=True)
    parser.add_argument("--query", help="English Commons search words describing this profile")
    parser.add_argument("--file-title", help="Exact Wikimedia Commons File: title")
    parser.add_argument("--stage-only", action="store_true", help="Download, verify and normalize a candidate without integrating it")
    parser.add_argument("--accept-staged", action="store_true", help="Integrate a previously staged and visually checked candidate")
    parser.add_argument("--replace-existing", action="store_true", help="Allow a reviewed replacement of this profile's current bundled image")
    parser.add_argument("--timeout", type=int, default=90)
    args = parser.parse_args()

    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    profile = next((x for x in catalog["profiles"] if x["id"] == args.profile_id), None)
    if profile is None:
        raise SystemExit(f"Unknown profile ID: {args.profile_id}")
    image_file = OUTPUT / f"{profile['image']['expectedResourceName']}.jpg"
    records = load_records(MANIFEST)
    if image_file.exists() and records.get(args.profile_id, {}).get("status") in {"existing-normalized", "generated-integrated", "commons-integrated"} and not args.replace_existing:
        print(f"Already integrated and verified: {args.profile_id}")
        return 0

    candidate_dir = RESULTS / "source-candidates"
    candidate_dir.mkdir(parents=True, exist_ok=True)
    candidate = candidate_dir / f"{safe_name(args.profile_id)}.jpg"
    image_file = OUTPUT / f"{profile['image']['expectedResourceName']}.jpg"
    if args.accept_staged:
        record = records.get(args.profile_id, {})
        if record.get("status") != "licensed-candidate" or not candidate.is_file():
            raise RuntimeError("No previously verified staged candidate exists for this profile.")
        license_name = record.get("source_license", "")
        if not allowed_license(license_name):
            raise RuntimeError(f"Staged license is not in the redistributable allowlist: {license_name}")
        sha = file_sha(candidate)
        phash = dhash(candidate)
        for profile_id, existing in records.items():
            if profile_id == args.profile_id or existing.get("status") not in {"existing-normalized", "generated-integrated", "commons-integrated"}:
                continue
            other = OUTPUT / existing.get("file", "")
            if other.is_file() and (existing.get("sha256") == sha or (dhash(candidate) ^ dhash(other)).bit_count() <= 3):
                raise RuntimeError(f"Candidate duplicates existing artwork for {profile_id}; not integrated.")
        image_file.parent.mkdir(parents=True, exist_ok=True)
        if image_file.exists():
            if not args.replace_existing:
                raise RuntimeError("A bundled asset exists; pass --replace-existing only after reviewing its visual mismatch.")
            backup_dir = RESULTS / "review-replacements"
            backup_dir.mkdir(parents=True, exist_ok=True)
            shutil.copy2(image_file, backup_dir / f"{safe_name(args.profile_id)}.before-commons.jpg")
            old_record = backup_dir / f"{safe_name(args.profile_id)}.before-commons.json"
            old_record.write_text(json.dumps(records.get(args.profile_id, {}), ensure_ascii=False, indent=2), encoding="utf-8")
        candidate.replace(image_file)
        record.update(status="commons-integrated", source_type="licensed real photograph", bytes=str(image_file.stat().st_size), sha256=file_sha(image_file), dhash=f"{dhash(image_file):016x}")
        records[args.profile_id] = record
        write_records(MANIFEST, records)
        sync_catalog_image_state(catalog, records)
        print(f"INTEGRATED {args.profile_id}: {record['source_url']} [{license_name}], SHA-256 {record['sha256']}")
        return 0

    if not args.query and not args.file_title:
        raise SystemExit("--query or --file-title is required unless --accept-staged is used.")
    page, info = fetch_title(args.file_title) if args.file_title else fetch_candidate(args.query)
    meta = info.get("extmetadata", {})
    license_name = meta.get("LicenseShortName", {}).get("value", "").strip()
    if not allowed_license(license_name):
        raise RuntimeError(f"Rejected unapproved license: {license_name}")
    source_url = "https://commons.wikimedia.org/wiki/" + urllib.parse.quote(page["title"].replace(" ", "_"), safe=":_()")
    download_url = info.get("thumburl") or info.get("url")
    if not download_url:
        raise RuntimeError("Commons provided no media URL.")

    temp_dir = ROOT / "profile-photo-input/commons"
    temp_dir.mkdir(parents=True, exist_ok=True)
    source_file = temp_dir / f"{safe_name(args.profile_id)}.source"
    request = urllib.request.Request(download_url, headers={"User-Agent": "ProPresetsManualCatalog/1.0 (offline app artwork)"})
    with urllib.request.urlopen(request, timeout=args.timeout) as response, source_file.open("wb") as target:
        while block := response.read(1024 * 1024):
            target.write(block)
    with source_file.open("rb") as stream:
        signature = stream.read(16)
    tiff_signature = signature.startswith((b"II*\x00", b"MM\x00*"))
    if not (signature.startswith(b"\xff\xd8\xff") or signature.startswith(b"\x89PNG\r\n\x1a\n") or signature.startswith(b"RIFF") or tiff_signature):
        raise RuntimeError("Downloaded content does not match a supported raster image.")
    temporary = temp_dir / f"{safe_name(args.profile_id)}.normalized.jpg"
    normalize(source_file, temporary)
    sha = file_sha(temporary)
    phash = dhash(temporary)
    for profile_id, record in records.items():
        if profile_id == args.profile_id:
            continue
        if record.get("status") not in {"existing-normalized", "generated-integrated", "commons-integrated"}:
            continue
        other = OUTPUT / record.get("file", "")
        if other.is_file() and (record.get("sha256") == sha or (dhash(temporary) ^ dhash(other)).bit_count() <= 3):
            raise RuntimeError(f"Candidate duplicates existing artwork for {profile_id}; not staged.")

    artist = meta.get("Artist", {}).get("value", "").strip()
    attribution = meta.get("Attribution", {}).get("value", "").strip()
    license_url = meta.get("LicenseUrl", {}).get("value", "").strip()
    description = meta.get("ImageDescription", {}).get("value", "").strip()
    temporary.replace(candidate)
    if args.replace_existing:
        backup_dir = RESULTS / "review-replacements"
        backup_dir.mkdir(parents=True, exist_ok=True)
        old_record = backup_dir / f"{safe_name(args.profile_id)}.before-commons.json"
        if args.profile_id in records and not old_record.exists():
            old_record.write_text(json.dumps(records[args.profile_id], ensure_ascii=False, indent=2), encoding="utf-8")
    records[args.profile_id] = {
        "profile_id": args.profile_id, "profile_name": profile["name"], "file": image_file.name,
        "status": "licensed-candidate", "source_type": "licensed real photograph candidate",
        "source_url": source_url, "source_license": license_name, "model": "", "model_license": "",
        "prompt": "", "negative_prompt": "", "seed": "", "steps": "", "cfg": "", "sampler": "", "scheduler": "",
        "width": "960", "height": "540", "bytes": str(candidate.stat().st_size), "sha256": file_sha(candidate),
        "dhash": f"{dhash(candidate):016x}", "generated_at_utc": "",
        "note": f"Commons title: {page['title']}; author: {artist}; attribution: {attribution}; license URL: {license_url}; description: {description}; downloaded source SHA-256: {file_sha(source_file)}; query: {args.query or ''}",
    }
    write_records(MANIFEST, records)
    print(f"STAGED {args.profile_id}: {candidate}; source={source_url}; license={license_name}; sha256={file_sha(candidate)}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, RuntimeError, ValueError, KeyError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
