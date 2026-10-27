#!/usr/bin/env bash
# Downloads DEIMv2 Pico and Nano COCO weights (and the DEIMv2 code they run with).
#   models/deimv2_pico/deimv2_pico_coco.pth
#   models/deimv2_nano/deimv2_n_coco.pth
# Run inference afterwards with: uv run models/_inference/deimv2_pico_inference.py
#                                uv run models/_inference/deimv2_nano_inference.py
#
# LICENSE: DEIMv2 has its own license; commercial use needs one from Intellindust.
# Requirements: git, uv. Run from anywhere: bash models/_downloads/deimv2_download.sh

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
REPO="$ROOT/models/DEIMv2"

mkdir -p "$ROOT/models/deimv2_pico" "$ROOT/models/deimv2_nano"

if [ ! -d "$REPO" ]; then
  git clone https://github.com/Intellindust-AI-Lab/DEIMv2.git "$REPO"
fi

# Weights (Google Drive ids from the DEIMv2 model zoo)
[ -f "$ROOT/models/deimv2_pico/deimv2_pico_coco.pth" ] || \
  uv run --project "$ROOT" gdown "1PXpUxYSnQO-zJHtzrCPqQZ3KKatZwzFT" -O "$ROOT/models/deimv2_pico/deimv2_pico_coco.pth"
[ -f "$ROOT/models/deimv2_nano/deimv2_n_coco.pth" ] || \
  uv run --project "$ROOT" gdown "1G_Q80EVO4T7LZVPfHwZ3sT65FX5egp9K" -O "$ROOT/models/deimv2_nano/deimv2_n_coco.pth"

echo "Downloaded DEIMv2 code and weights to $ROOT/models"
