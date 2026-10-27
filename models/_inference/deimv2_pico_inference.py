# --- DEIMV2 PICO INFERENCE ---
# Run `bash models/_downloads/deimv2_download.sh` first to get the code and weights.
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
REPO = ROOT / "models" / "DEIMv2"

CONFIG = "configs/deimv2/deimv2_hgnetv2_pico_coco.yml"
WEIGHTS = ROOT / "models" / "deimv2_pico" / "deimv2_pico_coco.pth"
INPUT = ROOT / "data" / "test" / "bus.jpg"
OUTPUT = ROOT / "data" / "test" / "deimv2_pico_bus_prediction.jpg"

# torch_inf.py always writes torch_results.jpg into the cwd
subprocess.run(
    [
        sys.executable, "tools/inference/torch_inf.py",
        "-c", CONFIG, "-r", str(WEIGHTS),
        "--input", str(INPUT), "--device", "cpu",
    ],
    cwd=REPO,
    check=True,
)
shutil.move(REPO / "torch_results.jpg", OUTPUT)
print("Saved test prediction to data/test/deimv2_pico_bus_prediction.jpg")
