"""Build PlantEval from the original training data (data/combined) using the
same validation split settings as retraining.ipynb:

    image_dataset_from_directory(..., validation_split=0.2, subset="both", seed=1337)

Usage:
    python tools/prepare_plant_eval_from_combined.py --source "D:\\path\\to\\data\\combined"
    python tools/prepare_plant_eval_from_combined.py --source "...\\data\\combined" --limit 50

Then:
    powershell -File android/scripts/push_plant_eval.ps1
"""

from __future__ import annotations

import argparse
import random
import shutil
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[1]
OUTPUT = REPO_ROOT / "PlantEval"
IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}

# Must match labels.txt / Keras alphabetical class folder names.
EXPECTED_CLASSES = [
    "maize_common_rust",
    "maize_gray_leaf_spot",
    "maize_healthy",
    "maize_northern_leaf_blight",
    "maize_southern_rust",
    "rice_bacterial_blight",
    "rice_bacterial_leaf_streak",
    "rice_blast",
    "rice_brown_spot",
    "rice_healthy",
    "wheat_healthy",
    "wheat_leaf_rust",
    "wheat_powdery_mildew",
    "wheat_stripe_rust",
    "wheat_tan_spot",
]


def list_images(class_dir: Path) -> list[Path]:
    return sorted(
        p for p in class_dir.iterdir()
        if p.is_file() and p.suffix.lower() in IMAGE_EXTS
    )


def validation_split(files: list[Path], seed: int = 1337, fraction: float = 0.2) -> list[Path]:
    """Approximate Keras image_dataset_from_directory validation subset.

    Keras shuffles each class's file list with the given seed, then takes the
    last `fraction` as validation when subset includes validation.
    """
    if not files:
        return []
    shuffled = files[:]
    rng = random.Random(seed)
    rng.shuffle(shuffled)
    n_val = max(1, int(len(shuffled) * fraction)) if len(shuffled) > 1 else 1
    return shuffled[-n_val:]


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument(
        "--source",
        required=True,
        help="Path to data/combined (folders named like maize_common_rust/...)",
    )
    parser.add_argument("--seed", type=int, default=1337)
    parser.add_argument("--fraction", type=float, default=0.2)
    parser.add_argument(
        "--limit",
        type=int,
        default=0,
        help="Optional cap per class after split (0 = all val images)",
    )
    parser.add_argument("--clean", action="store_true")
    args = parser.parse_args()

    source = Path(args.source)
    if not source.is_dir():
        raise SystemExit(f"Not a directory: {source}")

    class_dirs = sorted([p for p in source.iterdir() if p.is_directory()], key=lambda p: p.name)
    found = [p.name for p in class_dirs]
    missing = [c for c in EXPECTED_CLASSES if c not in found]
    if missing:
        print("WARNING missing class folders:")
        for m in missing:
            print(f"  - {m}")

    if args.clean and OUTPUT.exists():
        shutil.rmtree(OUTPUT)
    OUTPUT.mkdir(parents=True, exist_ok=True)

    total = 0
    for class_dir in class_dirs:
        if class_dir.name.startswith("."):
            continue
        files = list_images(class_dir)
        val_files = validation_split(files, seed=args.seed, fraction=args.fraction)
        if args.limit > 0:
            val_files = val_files[: args.limit]
        dest_dir = OUTPUT / class_dir.name
        dest_dir.mkdir(parents=True, exist_ok=True)
        for src in val_files:
            dest = dest_dir / src.name
            if not dest.exists():
                shutil.copy2(src, dest)
            total += 1
        print(f"{class_dir.name}: val={len(val_files)} / total={len(files)}")

    print(f"\nWrote {total} validation images to {OUTPUT}")
    print("Push with:")
    print("  powershell -File android/scripts/push_plant_eval.ps1")


if __name__ == "__main__":
    main()
