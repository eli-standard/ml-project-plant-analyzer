# Emulator / host environment log

Fill this in for every benchmark session so results stay reproducible.

| Setting | Value |
|---|---|
| Android Studio version | |
| Android Emulator version | |
| AVD name and device profile | Pixel (standard profile) |
| Android version and API level | 15 |
| System image architecture | |
| Configured RAM | 2 GB |
| Configured CPU cores | 2 |
| VM heap | default |
| Internal storage | default |
| Graphics acceleration | Automatic |
| Host computer CPU | |
| Host computer RAM | |
| LiteRT runtime version | 2.3.2 (bundled `com.google.ai.edge.litert`) |
| Hardware acceleration enabled | CPU default (GPU optional in app) |
| Warm-up runs | 10 |
| Timed runs | 50 |
| Notes | |

## Models under test

Tuned + minimal variants of each architecture:

- `models/tuned/mobilenet_1.00_224.tflite`
- `models/minimal/mobilenet_1.00_224.tflite`
- `models/tuned/mobilenetv2_1.00_224.tflite`
- `models/minimal/mobilenetv2_1.00_224.tflite`
- `models/tuned/efficientnetb0.tflite`
- `models/minimal/efficientnetb0.tflite`
- `models/tuned/efficientnetv2-b0.tflite`
- `models/minimal/efficientnetv2-b0.tflite`

Labeled eval images: `assets/test_images/<class_name>/` (subset mapped from repo `Test_Datasets/`).
