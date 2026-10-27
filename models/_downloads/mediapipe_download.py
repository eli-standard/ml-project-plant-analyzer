# --- MEDIAPIPE MOBILENET DOWNLOAD ---
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
URL = "https://storage.googleapis.com/mediapipe-models/object_detector/ssd_mobilenet_v2/float32/latest/ssd_mobilenet_v2.tflite"
WEIGHTS = ROOT / "models" / "mediapipe" / "ssd_mobilenet_v2.tflite"

WEIGHTS.parent.mkdir(parents=True, exist_ok=True)
if not WEIGHTS.exists():
    urllib.request.urlretrieve(URL, WEIGHTS)
print(f"MediaPipe weights at {WEIGHTS.relative_to(ROOT)}")
