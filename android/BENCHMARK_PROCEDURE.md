# LiteRT on-device benchmark procedure

This app loads the four grain-crop disease `.tflite` models with the **bundled LiteRT 2.3.2** runtime, runs inference on plant images, and records latency / memory metrics for comparison.

## 1. Open and run

1. Open this Android project in Android Studio (the folder that contains `settings.gradle.kts`).
2. Start the AVD described in `app/environment_config.md` (Pixel profile, Android 15, 2 GB RAM, 2 CPU cores, Graphics Automatic is the baseline).
3. Run the **app** configuration on that emulator.
4. Confirm the UI shows **Bundled images ≥ 1** and all four models selected.

## 2. Recommended measurement protocol

1. Force-stop the app before a full suite (`adb shell am force-stop com.example.test`) so init/memory start from a cold process.
2. In the app, set **Warm-up = 10**, **Timed runs = 50**, accelerator **CPU**.
3. Tap **Run benchmark**. Wait until all selected models finish (one model is loaded at a time).
4. Tap **Export CSV/JSON**.
5. Pull results:
   ```bash
   adb pull /sdcard/Android/data/com.example.test/files/benchmarks ./benchmark_results
   ```
6. Record the AVD/host fields in `app/environment_config.md` for the session.
7. Optionally repeat after changing AVD RAM/CPU to mimic older devices; keep the same warm-up/timed counts.

### Metrics produced by the app

| Metric | Meaning |
|---|---|
| Model size | Asset file size (MB) |
| Initialization time | `CompiledModel.create` + buffer allocation |
| First-inference latency | First real image after init (before warm-up discard) |
| Steady-state latency | Mean of timed runs after warm-ups |
| Median / p95 latency | From the timed-run sample list |
| Peak PSS / Java / native | Max sampled memory during init + inference |
| Classification accuracy | Only if images are labeled (see below); otherwise `n/a` |
| Per-image predictions | Always exported (label + confidence) |

### FLOPs (offline)

FLOPs are **not** measured on the phone. From the repo root (Python / training env):

```bash
uv run python tools/measure_flops.py
```

Paste the printed FLOPs / parameter counts into your comparison sheet next to model size.

## 3. Images and accuracy labels (use full Test_Datasets via adb)

The APK only ships a small smoke-test set. For real accuracy runs, feed images from device storage:

### One-time prep on your PC

#### A) In-distribution check (original training data) — do this first
Uses a validation-style split from `data/combined` (same seed/split idea as `retraining.ipynb`).

```powershell
cd C:\Users\ellis\AndroidStudioProjects\ml-project-plant-analyzer
# point --source at YOUR data/combined path
python tools/prepare_plant_eval_from_combined.py --source "PATH\TO\data\combined" --clean
# optional smaller run: add --limit 50
powershell -File android/scripts/push_plant_eval.ps1
```

In the app: **Refresh image list** → should show all 15 class folders and much higher accuracy if export/preprocess are correct.

#### B) External generalization (`Test_Datasets`)
1. Locate `Test_Datasets/` (may be in a different clone than the Android Studio project), e.g.
   `C:\Users\ellis\OneDrive\Documents\GitHub\ml-project-plant-analyzer\Test_Datasets`
2. Build PlantEval from the external set:
   ```powershell
   python tools/prepare_plant_eval.py --source "C:\Users\ellis\OneDrive\Documents\GitHub\ml-project-plant-analyzer\Test_Datasets" --clean
   powershell -File android/scripts/push_plant_eval.ps1
   ```

3. Install/run the app once on the emulator before the first push (creates the app files directory).
4. Push images (no runtime storage permission needed):
   ```powershell
   powershell -File android/scripts/push_plant_eval.ps1
   ```
5. In the app, tap **Refresh image list**. Source should show **Device PlantEval**.

### How the app picks images
1. Prefer `.../files/PlantEval/<class_name>/*.jpg` on device
2. Else fall back to bundled `assets/test_images/<class_name>/`

Folder names must match `labels.txt`. Use **Max images per class** in the UI (default 50; `0` = all) so full-dataset accuracy runs stay practical on the emulator.

`labels.txt` class order matches Keras `image_dataset_from_directory` alphabetical folders:

```
maize_common_rust
maize_gray_leaf_spot
maize_healthy
maize_northern_leaf_blight
maize_southern_rust
rice_bacterial_blight
rice_bacterial_leaf_streak
rice_blast
rice_brown_spot
rice_healthy
wheat_healthy
wheat_leaf_rust
wheat_powdery_mildew
wheat_stripe_rust
wheat_tan_spot
```

## 4. Preprocessing (must match training)

| Model | Input | Normalize |
|---|---|---|
| MobileNet V1 / V2 | 224×224×3 float32 | `pixel / 127.5 - 1` → [-1, 1] |
| EfficientNet B0 / V2-B0 | 224×224×3 float32 | keep 0–255 floats |

Outputs are 15 logits (softmax applied in-app for confidence display).

## 5. Teammate checklist

1. Clone `ml-project-plant-analyzer`.
2. Open the `android/` project in Android Studio.
3. Sync Gradle (needs network for LiteRT Maven artifacts).
4. Create/start the AVD settings above.
5. Run app → benchmark → export → fill `environment_config.md`.
