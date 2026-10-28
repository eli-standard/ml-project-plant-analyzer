"""
Combine the datasets downloaded by download_data.sh into one folder per class:
 
    data/combined/<class_name>/<image files>
    data/combined/sources.csv      (where every image came from)
 
Run:  python combine_data.py
"""
import csv
import os
import shutil
from pathlib import Path
 
DATA_DIR = Path("data")
OUTPUT_DIR = DATA_DIR / "combined"
IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}
 
 
# -----------------------------------------------------------------------------
# The 15 classes from the original paper (3 crops x 4 diseases + healthy)
# -----------------------------------------------------------------------------
CLASSES = [
    "maize_common_rust",
    "maize_gray_leaf_spot",
    "maize_northern_leaf_blight",
    "maize_southern_rust",
    "maize_healthy",
    "rice_bacterial_blight",
    "rice_bacterial_leaf_streak",
    "rice_blast",
    "rice_brown_spot",
    "rice_healthy",
    "wheat_leaf_rust",
    "wheat_stripe_rust",
    "wheat_powdery_mildew",
    "wheat_tan_spot",
    "wheat_healthy",
]
 
# Running count of images copied into each class (used to number the new files)
IMAGES_PER_CLASS = {class_name: 0 for class_name in CLASSES}
 
 
# -----------------------------------------------------------------------------
# Which source folders go into which class.
# Format: (dataset folder inside data/, folder name inside that dataset, class)
# Folder names are matched exactly (ignoring upper/lower case), anywhere inside
# the dataset, so train/, test/ and valid/ copies of a folder are all included.
# -----------------------------------------------------------------------------
FOLDER_MAPPING = [
    # PlantDoc (field photos)
    ("plantdoc", "Corn rust leaf",      "maize_common_rust"),
    ("plantdoc", "Corn Gray leaf spot", "maize_gray_leaf_spot"),
    ("plantdoc", "Corn leaf blight",    "maize_northern_leaf_blight"),
 
    # PlantVillage (lab photos, plain background)
    ("plantvillage", "Corn_(maize)___Common_rust_",                        "maize_common_rust"),
    ("plantvillage", "Corn_(maize)___Cercospora_leaf_spot Gray_leaf_spot", "maize_gray_leaf_spot"),
    ("plantvillage", "Corn_(maize)___Northern_Leaf_Blight",                "maize_northern_leaf_blight"),
    ("plantvillage", "Corn_(maize)___healthy",                             "maize_healthy"),
 
    # Paddy Doctor (rice field photos)
    ("paddy", "bacterial_leaf_blight",  "rice_bacterial_blight"),
    ("paddy", "bacterial_leaf_streak",  "rice_bacterial_leaf_streak"),
    ("paddy", "blast",                  "rice_blast"),
    ("paddy", "brown_spot",             "rice_brown_spot"),
    ("paddy", "normal",                 "rice_healthy"),
 
    # Wheat Plant Diseases (Kaggle)
    ("wheat", "Brown Rust",  "wheat_leaf_rust"),
    ("wheat", "Yellow Rust", "wheat_stripe_rust"),
    ("wheat", "Mildew",      "wheat_powdery_mildew"),
    ("wheat", "Tan spot",    "wheat_tan_spot"),
    ("wheat", "Healthy",     "wheat_healthy"),
]
 
# Mendeley Wheat Leaf: its exact folder names weren't published, so these match
# any folder whose name CONTAINS the word (e.g. "Stripe Rust", "stripe_rust").
# Format: (dataset folder inside data/, word in folder name, class)
KEYWORD_MAPPING = [
    ("wheat_leaf", "stripe",  "wheat_stripe_rust"),
    ("wheat_leaf", "healthy", "wheat_healthy"),
]
 
 
# -----------------------------------------------------------------------------
# Helper functions
# -----------------------------------------------------------------------------
def find_folders_named(dataset_dir, folder_name):
    """Return every folder inside dataset_dir whose name equals folder_name (any case)."""
    matches = []
    for current_dir, subfolders, files in os.walk(dataset_dir):
        if ".git" in subfolders:
            subfolders.remove(".git")
        for subfolder in subfolders:
            if subfolder.lower() == folder_name.lower():
                matches.append(Path(current_dir) / subfolder)
    return matches
 
 
def find_folders_containing(dataset_dir, word):
    """Return every folder inside dataset_dir whose name contains word (any case)."""
    matches = []
    for current_dir, subfolders, files in os.walk(dataset_dir):
        if ".git" in subfolders:
            subfolders.remove(".git")
        for subfolder in subfolders:
            if word.lower() in subfolder.lower():
                matches.append(Path(current_dir) / subfolder)
    return matches
 
 
def list_images(folder):
    """Return the image files directly inside folder (not in its subfolders)."""
    images = []
    for file in sorted(folder.iterdir()):
        if file.is_file() and file.suffix.lower() in IMAGE_EXTENSIONS:
            images.append(file)
    return images
 
 
def copy_images(folders, dataset_name, class_name, records):
    """Copy every image in folders into OUTPUT_DIR/class_name, and record where it came from."""
    class_dir = OUTPUT_DIR / class_name
    copied = 0
    for folder in folders:
        for image in list_images(folder):
            # New name: <dataset>_<number>.<ext>, so files from different sources never clash
            number = IMAGES_PER_CLASS[class_name]
            IMAGES_PER_CLASS[class_name] += 1
            new_name = f"{dataset_name}_{number:05d}{image.suffix.lower()}"
            new_path = class_dir / new_name
            shutil.copy2(image, new_path)
            records.append({
                "image": str(new_path),
                "class": class_name,
                "source_dataset": dataset_name,
                "original_file": str(image),
            })
            copied += 1
    return copied
 
 
# -----------------------------------------------------------------------------
# Main
# -----------------------------------------------------------------------------
def main():
    # 1. Start with an empty output folder, one subfolder per class
    if OUTPUT_DIR.exists():
        shutil.rmtree(OUTPUT_DIR)
    for class_name in CLASSES:
        (OUTPUT_DIR / class_name).mkdir(parents=True)
 
    records = []
 
    # 2. Copy images from folders matched by exact name
    for dataset_name, folder_name, class_name in FOLDER_MAPPING:
        dataset_dir = DATA_DIR / dataset_name
        if not dataset_dir.exists():
            print(f"SKIP   {dataset_name}: not downloaded")
            continue
        folders = find_folders_named(dataset_dir, folder_name)
        if not folders:
            print(f"WARN   {dataset_name}: no folder named '{folder_name}' found")
            continue
        copied = copy_images(folders, dataset_name, class_name, records)
        print(f"COPY   {dataset_name:12s} '{folder_name}' -> {class_name}: {copied} images")
 
    # 3. Copy images from folders matched by a word in their name
    for dataset_name, word, class_name in KEYWORD_MAPPING:
        dataset_dir = DATA_DIR / dataset_name
        if not dataset_dir.exists():
            print(f"SKIP   {dataset_name}: not downloaded")
            continue
        folders = find_folders_containing(dataset_dir, word)
        if not folders:
            print(f"WARN   {dataset_name}: no folder with '{word}' in its name found")
            continue
        copied = copy_images(folders, dataset_name, class_name, records)
        names = ", ".join(f"'{f.name}'" for f in folders)
        print(f"COPY   {dataset_name:12s} {names} -> {class_name}: {copied} images")
 
    # 4. Pretoria maize field set: labels are in Database.csv, format not yet known
    maize_csv = DATA_DIR / "maize_field" / "Database.csv"
    if maize_csv.exists():
        print("\nTODO   maize_field is not combined yet (it's the only source of maize_southern_rust).")
        print("       Its labels are in Database.csv. Its first lines are below;")
        print("       share them so the exact column mapping can be added:\n")
        with open(maize_csv, newline="", encoding="utf-8", errors="replace") as f:
            for line_number, line in enumerate(f):
                if line_number >= 6:
                    break
                print("       " + line.rstrip())
    else:
        print("SKIP   maize_field: not downloaded")
 
    # 5. Save where every image came from
    with open(OUTPUT_DIR / "sources.csv", "w", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=["image", "class", "source_dataset", "original_file"])
        writer.writeheader()
        writer.writerows(records)
 
    # 6. Print the image count per class
    print(f"\n{'class':30s} images")
    for class_name in CLASSES:
        count = len(list_images(OUTPUT_DIR / class_name))
        note = "   <- EMPTY" if count == 0 else ""
        print(f"{class_name:30s} {count:6d}{note}")
    print(f"{'TOTAL':30s} {len(records):6d}")
    print(f"\nSaved to {OUTPUT_DIR}/ (sources listed in {OUTPUT_DIR}/sources.csv)")
 
 
if __name__ == "__main__":
    main()