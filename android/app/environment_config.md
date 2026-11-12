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

- `models/mobilenet_1.00_224.tflite`
- `models/mobilenetv2_1.00_224.tflite`
- `models/efficientnetb0.tflite`
- `models/efficientnetv2-b0.tflite`
