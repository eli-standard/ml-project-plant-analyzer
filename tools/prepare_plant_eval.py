"""Map Test_Datasets folders into PlantEval/<training_label>/ for the Android app.

Usage:
    python tools/prepare_plant_eval.py
    python tools/prepare_plant_eval.py --source "C:\\Users\\ellis\\OneDrive\\Documents\\GitHub\\ml-project-plant-analyzer\\Test_Datasets"
    python tools/prepare_plant_eval.py --limit 100
    python tools/prepare_plant_eval.py --limit 0   # all images

Then push:
    adb push PlantEval/. /sdcard/Android/data/com.example.test/files/PlantEval/
"""

from __future__ import annotations

import argparse
import shutil
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[1]
OUTPUT = REPO_ROOT / "PlantEval"

# Common places this repo / Test_Datasets may live on the same machine.
DEFAULT_SOURCE_CANDIDATES = [
    REPO_ROOT / "Test_Datasets",
    Path(r"C:\Users\ellis\OneDrive\Documents\GitHub\ml-project-plant-analyzer\Test_Datasets"),
]

IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}

# (relative path under Test_Datasets, destination training label)
SOURCE_MAP = [
    (
        "Open-Source_Multi-Format_Maize_Leaf_Image_Dataset/Maize Leaf Dataset/"
        "maize (corn) leaf images/Converted raw Images/2. Common Rust",
        "maize_common_rust",
    ),
    (
        "Open-Source_Multi-Format_Maize_Leaf_Image_Dataset/Maize Leaf Dataset/"
        "maize (corn) leaf images/Converted raw Images/3. Gray Leaf Spot",
        "maize_gray_leaf_spot",
    ),
    (
        "Open-Source_Multi-Format_Maize_Leaf_Image_Dataset/Maize Leaf Dataset/"
        "maize (corn) leaf images/Converted raw Images/1. Corn Leaf Blight",
        "maize_northern_leaf_blight",
    ),
    (
        "Open-Source_Multi-Format_Maize_Leaf_Image_Dataset/Maize Leaf Dataset/"
        "maize (corn) leaf images/Converted raw Images/7. Healthy Leaf",
        "maize_healthy",
    ),
    ("Rice-Leaf-Diseases-Images/Bacterialblight", "rice_bacterial_blight"),
    ("Rice-Leaf-Diseases-Images/Blast", "rice_blast"),
    ("Rice-Leaf-Diseases-Images/Brownspot", "rice_brown_spot"),
    (
        "Disease-Dataset-of-Wheat_Original-Augmented-Balanced/Wheat Disease/"
        "Split Dataset/Test/HealthyLeaf",
        "wheat_healthy",
    ),
]


def resolve_source(explicit: str | None) -> Path:
    if explicit:
        path = Path(explicit)
        if not path.is_dir():
            raise SystemExit(f"--source is not a directory: {path}")
        return path
    for candidate in DEFAULT_SOURCE_CANDIDATES:
        if candidate.is_dir():
            return candidate
    checked = "\n  ".join(str(p) for p in DEFAULT_SOURCE_CANDIDATES)
    raise SystemExit(
        "Could not find Test_Datasets. Pass --source PATH.\nChecked:\n  " + checked
    )


def iter_images(folder: Path):
    if not folder.is_dir():
        return []
    return sorted(
        p for p in folder.rglob("*") if p.is_file() and p.suffix.lower() in IMAGE_EXTS
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--source",
        type=str,
        default=None,
        help="Path to Test_Datasets (defaults to known local locations)",
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=0,
        help="Max images copied per class (0 = all)",
    )
    parser.add_argument(
        "--clean",
        action="store_true",
        help="Delete existing PlantEval output before copying",
    )
    args = parser.parse_args()

    test_datasets = resolve_source(args.source)
    print(f"Using Test_Datasets at: {test_datasets}")

    if args.clean and OUTPUT.exists():
        shutil.rmtree(OUTPUT)
    OUTPUT.mkdir(parents=True, exist_ok=True)

    total = 0
    for rel, label in SOURCE_MAP:
        src = test_datasets / rel
        images = iter_images(src)
        if not images:
            print(f"WARN missing/empty: {rel}")
            continue
        if args.limit > 0:
            images = images[: args.limit]
        dest_dir = OUTPUT / label
        dest_dir.mkdir(parents=True, exist_ok=True)
        for img in images:
            dest = dest_dir / img.name
            if not dest.exists():
                shutil.copy2(img, dest)
            total += 1
        print(f"{label}: {len(images)} from {src}")

    print(f"\nWrote {total} images under {OUTPUT}")
    print("Push with:")
    print(
        "  adb push PlantEval/. /sdcard/Android/data/com.example.test/files/PlantEval/"
    )
    print("or:")
    print("  powershell -File android/scripts/push_plant_eval.ps1")


if __name__ == "__main__":
    main()
