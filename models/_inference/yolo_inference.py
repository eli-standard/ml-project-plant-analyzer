# --- YOLO INFERENCE EXAMPLE ---
from pathlib import Path

from ultralytics import YOLO

ROOT = Path(__file__).resolve().parent.parent.parent

model = YOLO(ROOT / "models" / "yolo" / "yolo26n.pt")
results = model.predict(ROOT / "data" / "test" / "bus.jpg")
(ROOT / "data" / "test").mkdir(parents=True, exist_ok=True)
results[0].save(filename=str(ROOT / "data" / "test" / "yolo_bus_prediction.jpg"))
print("Saved test prediction to data/test/yolo_bus_prediction.jpg")
