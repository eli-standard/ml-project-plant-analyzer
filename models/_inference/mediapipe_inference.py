# --- MEDIAPIPE MOBILENET INFERENCE ---
# Run `uv run models/_downloads/mediapipe_download.py` first to get the weights.
from pathlib import Path

import cv2
import mediapipe as mp
from mediapipe.tasks import python
from mediapipe.tasks.python import vision

ROOT = Path(__file__).resolve().parent.parent.parent

options = vision.ObjectDetectorOptions(
    base_options=python.BaseOptions(
        model_asset_path=str(ROOT / "models" / "mediapipe" / "ssd_mobilenet_v2.tflite")
    ),
    score_threshold=0.3,
)
detector = vision.ObjectDetector.create_from_options(options)

image = mp.Image.create_from_file(str(ROOT / "data" / "test" / "bus.jpg"))
result = detector.detect(image)

annotated = cv2.cvtColor(image.numpy_view(), cv2.COLOR_RGB2BGR)
for det in result.detections:
    box = det.bounding_box
    top_left = (box.origin_x, box.origin_y)
    cv2.rectangle(annotated, top_left, (box.origin_x + box.width, box.origin_y + box.height), (0, 255, 0), 2)
    category = det.categories[0]
    cv2.putText(annotated, f"{category.category_name} {category.score:.2f}",
                (box.origin_x, max(box.origin_y - 5, 15)), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (0, 255, 0), 2)

cv2.imwrite(str(ROOT / "data" / "test" / "mediapipe_bus_prediction.jpg"), annotated)
print(f"{len(result.detections)} detections")
print("Saved test prediction to data/test/mediapipe_bus_prediction.jpg")
