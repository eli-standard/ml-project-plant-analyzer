# ml-project-plant-analyzer

## Setup

Make sure you have uv and git installed.

1. Install environment
```
uv sync
```

2. Download models
```
uv run models/_downloads/yolo_download.py
bash models/_downloads/deimv2_download.sh # This one takes a while
uv run models/_downloads/mediapipe_download.py
```

3. Inference test
```
uv run models/_inference/yolo_inference.py
uv run models/_inference/deimv2_pico_inference.py
uv run models/_inference/deimv2_nano_inference.py
uv run models/_inference/mediapipe_inference.py
```

## Models Used
|          |YOLO26n|DEIMV2 (Pico)|DEIMV2 (Nano)|SSD MobileNetV2                                          |
|----------|-------|-------------|-------------|---------------------------------------------------------|
|Parameters|2.4M   |1.5M         |3.5M         |2.7M                                                     |

## Helpful Reference Docs
[YOLO Retraining](https://docs.ultralytics.com/modes/train)

[YOLO Inference](https://docs.ultralytics.com/modes/predict)

[DEIMv2 Repo](https://github.com/Intellindust-AI-Lab/DEIMv2) (Also in the project at models/DEIMv2 since it's needed for setup)

[MediaPipe SSD MobileNetV2 Inference](https://developers.google.com/edge/mediapipe/solutions/vision/object_detector/python)

[MediaPipe Model List](https://ai.google.dev/edge/mediapipe/solutions/vision/object_detector) (We can always choose a different model/method instead of MobileNetV2 if we need to for any reason)

[Retraining with MediaPipe](https://ai.google.dev/edge/mediapipe/solutions/customization/object_detector)