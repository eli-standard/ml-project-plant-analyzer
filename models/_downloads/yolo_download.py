# --- YOLO DOWNLOAD ---
import shutil
from pathlib import Path

from ultralytics import YOLO

ROOT = Path(__file__).resolve().parent.parent.parent
WEIGHTS = ROOT / "models" / "yolo" / "yolo26n.pt"

WEIGHTS.parent.mkdir(parents=True, exist_ok=True)
if not WEIGHTS.exists():
    # ultralytics downloads weights into the cwd
    YOLO("yolo26n.pt")
    shutil.move("yolo26n.pt", WEIGHTS)
print(f"YOLO weights at {WEIGHTS.relative_to(ROOT)}")
