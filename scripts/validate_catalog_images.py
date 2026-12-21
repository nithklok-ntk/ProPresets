#!/usr/bin/env python3
"""Validate image coverage, metadata, dimensions, hashes and duplicates for Manual V2."""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "docs/manual-catalog-v2/image-provenance-v2.csv"
CATALOG = ROOT / "app/src/manual/assets/manual-catalog-v2.json"
ASSETS = ROOT / "app/src/main/res/drawable-nodpi"
ACCEPTED = {"existing-normalized", "commons-integrated", "generated-integrated"}
MODEL_LICENSE = "Stability AI Community License Agreement (2024-07-05); output redistribution is owned to the extent permitted by law, with appropriateness determined by distributor"
OPENAI_TERMS_URL = "https://openai.com/policies/terms-of-use/"
OPENAI_OUTPUT_TERMS = "OpenAI Terms of Use (effective 2026-01-01); OpenAI assigns its interest in output to the user as between the parties, to the extent permitted by law; no separate open license or third-party clearance is asserted"


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def dhash(path: Path) -> int:
    with Image.open(path) as source:
        image = source.convert("L").resize((9, 8))
    value = 0
    for y in range(8):
        for x in range(8):
            value = (value << 1) | int(image.getpixel((x, y)) > image.getpixel((x + 1, y)))
    return value


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--expected-count", type=int, default=None,
                        help="Optional fixed count; by default validate against catalog.profileCount.")
    parser.add_argument("--max-bytes", type=int, default=100_000)
    args = parser.parse_args()

    with MANIFEST.open(encoding="utf-8-sig", newline="") as stream:
        records = list(csv.DictReader(stream))
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    profiles = catalog.get("profiles", [])
    expected_count = args.expected_count if args.expected_count is not None else catalog.get("profileCount", len(profiles))
    if catalog.get("profileCount") != len(profiles):
        errors = [f"Catalog profileCount {catalog.get('profileCount')} != profile rows {len(profiles)}"]
    else:
        errors = []
    warnings: list[str] = []
    if len(records) != expected_count:
        errors.append(f"Manifest rows {len(records)} != expected {expected_count}")
    if len(profiles) != expected_count:
        errors.append(f"Catalog profiles {len(profiles)} != expected {expected_count}")

    record_ids = [row.get("profile_id", "") for row in records]
    profile_ids = [profile.get("id", "") for profile in profiles]
    if len(set(record_ids)) != len(record_ids):
        errors.append("Manifest contains duplicate profile IDs")
    if len(set(profile_ids)) != len(profile_ids):
        errors.append("Catalog contains duplicate profile IDs")
    if set(record_ids) != set(profile_ids):
        errors.append("Manifest and catalog profile ID sets differ")

    by_id = {row["profile_id"]: row for row in records}
    profile_by_id = {profile["id"]: profile for profile in profiles}
    hashes: dict[str, str] = {}
    perceptual: list[tuple[str, int]] = []
    size_total = 0
    over_limit = 0
    for profile_id in profile_ids:
        row = by_id.get(profile_id, {})
        profile = profile_by_id[profile_id]
        status = row.get("status", "")
        if status not in ACCEPTED:
            errors.append(f"{profile_id}: not integrated ({status or 'missing status'})")
            continue
        filename = row.get("file", "")
        path = ASSETS / filename
        if not filename or not path.is_file():
            errors.append(f"{profile_id}: missing asset {filename!r}")
            continue
        try:
            with Image.open(path) as image:
                if image.format != "JPEG":
                    errors.append(f"{profile_id}: format is {image.format}, expected JPEG")
                if image.size != (960, 540):
                    errors.append(f"{profile_id}: dimensions {image.size}, expected 960x540")
                image.verify()
        except Exception as exc:  # Pillow surfaces multiple image integrity errors.
            errors.append(f"{profile_id}: image cannot be decoded ({exc})")
            continue
        digest = sha256(path)
        if row.get("sha256", "").lower() != digest:
            errors.append(f"{profile_id}: SHA-256 mismatch")
        if digest in hashes:
            errors.append(f"{profile_id}: exact duplicate of {hashes[digest]}")
        hashes[digest] = profile_id
        perceptual.append((profile_id, dhash(path)))
        size = path.stat().st_size
        size_total += size
        if row.get("bytes", "") != str(size):
            errors.append(f"{profile_id}: manifest byte count mismatch")
        if size > args.max_bytes:
            over_limit += 1
        image_info = profile.get("image", {})
        if image_info.get("bundled") is not True:
            errors.append(f"{profile_id}: catalog does not mark asset bundled")
        if image_info.get("path", "").replace("\\", "/") != f"app/src/main/res/drawable-nodpi/{filename}":
            errors.append(f"{profile_id}: catalog image path mismatch")
        if image_info.get("illustrative") is not (row.get("source_type") == "AI-generated illustrative"):
            errors.append(f"{profile_id}: illustrative flag mismatch")
        if status == "generated-integrated":
            source_url = row.get("source_url", "")
            if source_url == "https://huggingface.co/stabilityai/sdxl-turbo":
                if not row.get("prompt") or not row.get("seed") or not row.get("model"):
                    errors.append(f"{profile_id}: SDXL generation provenance is incomplete")
                if row.get("model_license") != MODEL_LICENSE:
                    errors.append(f"{profile_id}: SDXL model license text is not current")
            elif source_url == OPENAI_TERMS_URL:
                if "ChatGPT" not in row.get("model", ""):
                    errors.append(f"{profile_id}: ChatGPT generator is not identified")
                if row.get("model_license") != OPENAI_OUTPUT_TERMS:
                    errors.append(f"{profile_id}: OpenAI output terms text is not current")
                if row.get("prompt") or row.get("seed"):
                    errors.append(f"{profile_id}: unavailable ChatGPT prompt/seed must not be invented")
                if "prompt, exact model/version, and seed were not supplied" not in row.get("note", ""):
                    errors.append(f"{profile_id}: missing note for unavailable ChatGPT generation metadata")
            else:
                errors.append(f"{profile_id}: generated asset source/provider is not recognized")
        elif status == "commons-integrated":
            if not row.get("source_url", "").startswith("https://commons.wikimedia.org/wiki/"):
                errors.append(f"{profile_id}: Commons source URL missing")
            if not row.get("source_license"):
                errors.append(f"{profile_id}: Commons license missing")

    near_duplicates: list[str] = []
    for index, (left_id, left_hash) in enumerate(perceptual):
        for right_id, right_hash in perceptual[index + 1 :]:
            if (left_hash ^ right_hash).bit_count() <= 3:
                near_duplicates.append(f"{left_id} ~ {right_id}")
    if near_duplicates:
        errors.extend(f"Perceptual duplicate: {pair}" for pair in near_duplicates)
    if over_limit:
        warnings.append(f"{over_limit} image(s) exceed the orientative {args.max_bytes} byte target")

    print(f"Profiles: {len(profiles)}/{expected_count}")
    print(f"Integrated assets: {len(hashes)}/{expected_count}")
    print(f"Total asset bytes: {size_total}; average: {size_total // max(len(hashes), 1)}")
    print(f"Images above orientative size: {over_limit}")
    print(f"Exact duplicates: {sum(1 for x in errors if x.startswith('Perceptual duplicate:'))} perceptual; {sum(1 for x in errors if 'exact duplicate' in x)} exact")
    for warning in warnings:
        print(f"WARNING: {warning}")
    for error in errors:
        print(f"ERROR: {error}")
    print("RESULT: " + ("FAIL" if errors else "PASS"))
    return 1 if errors else 0


if __name__ == "__main__":
    raise SystemExit(main())
