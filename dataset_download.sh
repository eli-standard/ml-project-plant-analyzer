#!/usr/bin/env bash
# Download every source dataset needed to rebuild the rice / wheat / maize disease dataset.
#
#   ./download_data.sh                      # everything
#   ./download_data.sh plantdoc plantvillage paddy wheat   # only some
#
# Datasets (each goes into data/<name>/):
#   plantdoc      PlantDoc field images, incl. corn rust / gray leaf spot / blight  ~1.9 GB  git      CC BY 4.0
#   plantvillage  PlantVillage corn only: 3 diseases + healthy (lab photos)        ~150 MB  git      see repo
#   paddy         Paddy Doctor rice: blight, streak, blast, brown spot, normal     ~1 GB    Kaggle   competition rules
#   wheat         Wheat Plant Diseases: leaf rust, stripe rust, mildew, tan spot   few GB   Kaggle   CC BY 4.0
#   maize_field   Univ. of Pretoria maize field photos, incl. southern rust        10.8 GB  Figshare CC BY 4.0
#   wheat_leaf    Mendeley Wheat Leaf: stripe rust, septoria, healthy (field)      1.5 GB   Mendeley CC BY 4.0
#
# Needs: git, curl, unzip, python3. For Kaggle: pip install kaggle, plus an API token
#   (kaggle.com -> Settings -> API, saved as ~/.kaggle/access_token or ~/.kaggle/kaggle.json).
#   For Paddy Doctor you must also click "Join Competition" once on
#   https://www.kaggle.com/competitions/paddy-disease-classification to accept its rules.
# For wheat_leaf (a RAR5 file): unar (sudo apt install unar), or 7z with p7zip-rar.
#
# Archives are deleted after extracting. Set KEEP_ARCHIVES=1 to keep them.
# Re-running skips anything already finished (a .done file marks each one).

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DATA="$ROOT/data"
mkdir -p "$DATA"

ALL=(plantdoc plantvillage paddy wheat maize_field wheat_leaf)
SELECTED=("${@:-${ALL[@]}}")
FAILED=()

log()  { printf '\n== %s\n' "$*"; }
done_marker() { [ -f "$DATA/$1/.done" ]; }
mark_done()   { touch "$DATA/$1/.done"; echo "Finished $1 -> $DATA/$1"; }
need() { command -v "$1" >/dev/null 2>&1 || { echo "Missing command: $1 ($2)"; return 1; }; }

extract_zip() {   # extract_zip <archive> <dest>
  unzip -q -o "$1" -d "$2" || return 1
  [ "${KEEP_ARCHIVES:-0}" = 1 ] || rm -f "$1"
}

# ---------------------------------------------------------------------------- PlantDoc
get_plantdoc() {
  local dest="$DATA/plantdoc"
  if [ ! -d "$dest/.git" ]; then
    git clone --depth 1 https://github.com/pratikkayal/PlantDoc-Dataset.git "$dest" || return 1
  fi
  mark_done plantdoc
}

# ---------------------------------------------------------------------------- PlantVillage (corn only)
get_plantvillage() {
  local dest="$DATA/plantvillage"
  if [ ! -d "$dest/.git" ]; then
    # Sparse clone: downloads only the 4 corn folders instead of the whole ~3 GB repo.
    git clone --depth 1 --filter=blob:none --sparse \
      https://github.com/spMohanty/PlantVillage-Dataset.git "$dest" || return 1
  fi
  git -C "$dest" sparse-checkout set --no-cone '/raw/color/Corn_*' || return 1
  mark_done plantvillage
}

# ---------------------------------------------------------------------------- Kaggle helpers
kaggle_ready() {
  need kaggle "pip install kaggle" || return 1
  # Kaggle accepts either the newer access token (~/.kaggle/access_token or KAGGLE_API_TOKEN)
  # or the older kaggle.json file (or KAGGLE_USERNAME + KAGGLE_KEY)
  if [ ! -f "$HOME/.kaggle/access_token" ] && [ ! -f "$HOME/.kaggle/kaggle.json" ] &&
     [ -z "${KAGGLE_API_TOKEN:-}" ] && [ -z "${KAGGLE_KEY:-}" ]; then
    echo "No Kaggle API token found. Create one at kaggle.com -> Settings -> API,"
    echo "and save it as ~/.kaggle/access_token (or the older ~/.kaggle/kaggle.json), chmod 600."
    return 1
  fi
}

# ---------------------------------------------------------------------------- Paddy Doctor (rice)
get_paddy() {
  local dest="$DATA/paddy"
  kaggle_ready || return 1
  mkdir -p "$dest"
  if ! kaggle competitions download -c paddy-disease-classification -p "$dest"; then
    echo "If this says 403/Forbidden, open https://www.kaggle.com/competitions/paddy-disease-classification"
    echo "and click 'Join Competition' to accept the rules, then re-run."
    return 1
  fi
  extract_zip "$dest/paddy-disease-classification.zip" "$dest" || return 1
  mark_done paddy
}

# ---------------------------------------------------------------------------- Wheat Plant Diseases
get_wheat() {
  local dest="$DATA/wheat"
  kaggle_ready || return 1
  mkdir -p "$dest"
  kaggle datasets download -d kushagra3204/wheat-plant-diseases -p "$dest" || return 1
  extract_zip "$dest/wheat-plant-diseases.zip" "$dest" || return 1
  mark_done wheat
}

# ---------------------------------------------------------------------------- Univ. of Pretoria maize (Figshare)
get_maize_field() {
  local dest="$DATA/maize_field"
  mkdir -p "$dest"
  echo "This is a 10.8 GB download (resumes if interrupted)."
  # Files listed by the Figshare API for article 20237613 ("Diseases of maize in the field")
  curl -fL --retry 3 -o "$dest/ReadMe.txt"   https://ndownloader.figshare.com/files/36203592 || return 1
  curl -fL --retry 3 -o "$dest/Database.csv" https://ndownloader.figshare.com/files/36203595 || return 1
  curl -fL --retry 3 -C - -o "$dest/leaf_images.zip" https://ndownloader.figshare.com/files/36203652 || return 1
  extract_zip "$dest/leaf_images.zip" "$dest" || return 1
  echo "Disease labels are in Database.csv (see ReadMe.txt), not in folder names."
  mark_done maize_field
}

# ---------------------------------------------------------------------------- Mendeley Wheat Leaf
get_wheat_leaf() {
  local dest="$DATA/wheat_leaf" rar="$DATA/wheat_leaf/wheat_leaf.rar" url
  mkdir -p "$dest"
  # Download only if the finished .rar isn't already there (a partial one is saved as .part)
  if [ ! -f "$rar" ]; then
    # Ask Mendeley's public API for the file's download link
    url="$(curl -fsS 'https://data.mendeley.com/public-api/datasets/wgd66f8n6h/files?folder_id=root&version=1' |
           python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["content_details"]["download_url"])')" || return 1
    curl -fL --retry 3 -C - -o "$rar.part" "$url" || return 1
    mv "$rar.part" "$rar"
  fi
  # This is a RAR5 archive with compressed files. Some extractors can't read it:
  #   - p7zip's "7z" without the p7zip-rar plugin prints "Unsupported Method" and leaves 0-byte files
  #   - unrar-free can't read RAR5 at all
  # So each available extractor is tried in turn until one works.
  local extracted=0
  for tool in unar 7zz 7z bsdtar unrar; do
    command -v "$tool" >/dev/null || continue
    echo "Extracting with $tool ..."
    case "$tool" in
      unar)   unar -f -q -o "$dest" "$rar"          >/dev/null 2>&1 ;;
      7zz|7z) "$tool" x -y -o"$dest" "$rar"          >/dev/null 2>&1 ;;
      bsdtar) bsdtar -xf "$rar" -C "$dest"           >/dev/null 2>&1 ;;
      unrar)  unrar x -o+ "$rar" "$dest/"            >/dev/null 2>&1 ;;
    esac
    # Success only if no empty (0-byte) images were left behind
    if [ -n "$(find "$dest" -iname '*.jpg' -size +0 -print -quit)" ] &&
       [ -z "$(find "$dest" -iname '*.jpg' -size 0 -print -quit)" ]; then
      extracted=1
      break
    fi
    echo "  $tool couldn't extract it, trying the next one"
  done
  if [ "$extracted" != 1 ]; then
    echo "None of the installed tools could extract $rar. Install one of these, then re-run:"
    echo "  sudo apt install unar          (simplest, works on all Ubuntu/Pop!_OS versions)"
    echo "  sudo apt install p7zip-rar     (adds RAR support to your existing 7z)"
    return 1
  fi
  [ "${KEEP_ARCHIVES:-0}" = 1 ] || rm -f "$rar"
  mark_done wheat_leaf
}

# ---------------------------------------------------------------------------- run
need git "install git" && need curl "install curl" && need unzip "install unzip" && need python3 "install Python 3" || exit 1

for name in "${SELECTED[@]}"; do
  if [[ ! " ${ALL[*]} " =~ " $name " ]]; then
    echo "Unknown dataset '$name'. Choose from: ${ALL[*]}"; exit 1
  fi
  if done_marker "$name"; then
    log "$name: already downloaded, skipping"
    continue
  fi
  log "$name"
  if ! "get_$name"; then
    FAILED+=("$name")
  fi
done

log "Summary"
for name in "${SELECTED[@]}"; do
  if done_marker "$name"; then echo "  OK      $name  ($(du -sh "$DATA/$name" | cut -f1))"
  else echo "  FAILED  $name"; fi
done
if [ ${#FAILED[@]} -gt 0 ]; then
  echo "Fix the messages above and re-run: bash dataset_download.sh ${FAILED[*]}"
  exit 1
fi
echo "All datasets are in $DATA"