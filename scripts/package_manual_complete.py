#!/usr/bin/env python3
"""Build the offline Manual V2 catalog/assets handoff ZIP (no model or APK)."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs/manual-catalog-v2"
ASSETS = ROOT / "app/src/main/res/drawable-nodpi"
OUT = ROOT / "dist/ProPresets-V1-Complete.zip"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=OUT)
    args = parser.parse_args()
    catalog = ROOT / "app/src/manual/assets/manual-catalog-v2.json"
    data = json.loads(catalog.read_text(encoding="utf-8"))
    profile_count = len(data.get("profiles", []))
    if data.get("profileCount") != profile_count or not profile_count:
        raise SystemExit("Refusing to package: catalog profileCount does not match its profile rows.")

    files: dict[Path, str] = {
        catalog: "catalog/manual-catalog-v2.json",
        DOCS / "categories.json": "catalog/categories.json",
        DOCS / "parameter-registry.json": "catalog/parameter-registry.json",
        DOCS / "manual-guide-review.csv": "catalog/manual-guide-review.csv",
        DOCS / "profiles-review.csv": "catalog/profiles-review.csv",
        DOCS / "image-production.csv": "images/image-production.csv",
        DOCS / "image-provenance-v2.csv": "images/image-provenance-v2.csv",
        DOCS / "original-photo-manifest.csv": "images/original-photo-manifest.csv",
        ROOT / "docs/V1-photo-manifest.csv": "images/legacy-photo-provenance.csv",
        DOCS / "IMAGE_GENERATION.md": "automation/IMAGE_GENERATION.md",
        DOCS / "IMAGE_VALIDATION_REPORT.md": "reports/IMAGE_VALIDATION_REPORT.md",
        ROOT / "docs/THIRD_PARTY_NOTICES.md": "licenses/THIRD_PARTY_NOTICES.md",
        ROOT / "docs/ASSET_LICENSES.md": "licenses/ASSET_LICENSES.md",
        ROOT / "docs/V1-FINAL-CATALOG-REVIEW.md": "reports/V1-FINAL-CATALOG-REVIEW.md",
        ROOT / "app/src/manual/res/raw/image_credits.txt": "licenses/image_credits-es.txt",
        ROOT / "app/src/manual/res/raw-en/image_credits.txt": "licenses/image_credits-en.txt",
        DOCS / "README.md": "integration/manual-catalog-readme.md",
        DOCS / "comfyui-sdxl-turbo-workflow.template.json": "automation/comfyui-sdxl-turbo-workflow.template.json",
        ROOT / "scripts/generate_catalog_images_comfy.py": "automation/generate_catalog_images_comfy.py",
        ROOT / "scripts/acquire_commons_profile_image.py": "automation/acquire_commons_profile_image.py",
        ROOT / "scripts/validate_catalog_images.py": "automation/validate_catalog_images.py",
        ROOT / "scripts/package_manual_complete.py": "automation/package_manual_complete.py",
        ROOT / "scripts/integrate_manual_catalog_v2.ps1": "automation/integrate_manual_catalog_v2.ps1",
    }
    missing = [str(path.relative_to(ROOT)) for path in files if not path.is_file()]
    if missing:
        raise SystemExit("Refusing to package; required file(s) missing: " + ", ".join(missing))

    output = args.output if args.output.is_absolute() else ROOT / args.output
    output.parent.mkdir(parents=True, exist_ok=True)
    manifest = list(__import__("csv").DictReader((DOCS / "image-provenance-v2.csv").open(encoding="utf-8-sig", newline="")))
    by_id = {row["profile_id"]: row for row in manifest}
    if set(by_id) != {profile["id"] for profile in data["profiles"]}:
        raise SystemExit("Refusing to package: image provenance IDs differ from catalog IDs.")
    for profile in data["profiles"]:
        row = by_id[profile["id"]]
        image = ASSETS / row["file"]
        if not image.is_file() or row["status"] not in {"existing-normalized", "commons-integrated", "generated-integrated"}:
            raise SystemExit(f"Refusing to package incomplete image for {profile['id']}.")
        files[image] = f"images/{image.name}"

    readme = f"""# Pro Presets V1 Manual — paquete completo de catálogo\n\nEste paquete contiene el catálogo Manual V2, {profile_count} imágenes locales, categorías, parámetros, procedencia, licencias, herramientas de generación/validación e instrucciones de integración. Las ilustraciones generadas por IA se identifican como ilustrativas.\n\nNo incluye APK, código fuente Android completo, pesos del modelo SDXL Turbo, configuración local de ComfyUI, credenciales, ni capturas o candidatos de pruebas. El paquete sirve como entrega de contenido e integración offline. Revise `reports/IMAGE_VALIDATION_REPORT.md` y las licencias antes de redistribuir públicamente.\n"""
    with ZipFile(output, "w", compression=ZIP_DEFLATED, compresslevel=8) as archive:
        archive.writestr("README.md", readme)
        for source, name in sorted(files.items(), key=lambda item: item[1]):
            archive.write(source, name)
    with ZipFile(output) as archive:
        bad = archive.testzip()
        if bad:
            raise SystemExit(f"ZIP integrity check failed at {bad}.")
        print(f"Profiles: {len(data['profiles'])}")
        print(f"Images: {sum(name.startswith('images/profile_') for name in archive.namelist())}")
        print(f"Entries: {len(archive.namelist())}")
    print(f"Package: {output}")
    print(f"Bytes: {output.stat().st_size}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
