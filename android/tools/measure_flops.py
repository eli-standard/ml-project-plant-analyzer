"""Offline FLOPs / parameter estimates for the four plant-disease backbones.

Run from the ml-project-plant-analyzer repo (with Keras/TF installed), e.g.:
    uv run python tools/measure_flops.py

These numbers are architecture metadata for the comparison sheet — they are not
measured on the Android emulator.
"""

from __future__ import annotations

try:
    import keras
    from keras.applications.efficientnet import EfficientNetB0
    from keras.applications.efficientnet_v2 import EfficientNetV2B0
    from keras.applications.mobilenet import MobileNet
    from keras.applications.mobilenet_v2 import MobileNetV2
except ImportError as exc:  # pragma: no cover
    raise SystemExit(
        "Install the project Python env first (uv sync), then re-run."
    ) from exc


NUM_CLASSES = 15
INPUT_SHAPE = (224, 224, 3)


def build_like_training(base_cls, rescale: bool):
    """Mirror retraining.ipynb head attachment (approx. trainable graph)."""
    base = base_cls(weights=None, include_top=False, pooling="avg", input_shape=INPUT_SHAPE)
    inputs = keras.Input(shape=INPUT_SHAPE)
    x = inputs
    if rescale:
        x = keras.layers.Rescaling(1 / 127.5, offset=-1)(x)
    x = base(x)
    x = keras.layers.Dropout(0.2)(x)
    outputs = keras.layers.Dense(NUM_CLASSES)(x)
    return keras.Model(inputs, outputs, name=base.name)


def try_profile(model: keras.Model) -> str:
    try:
        from tensorflow.python.framework.convert_to_constants import (
            convert_variables_to_constants_v2_as_graph,
        )
        import tensorflow as tf

        concrete = tf.function(lambda x: model(x)).get_concrete_function(
            tf.TensorSpec([1, *INPUT_SHAPE], tf.float32)
        )
        frozen, _ = convert_variables_to_constants_v2_as_graph(concrete)
        flops = tf.compat.v1.profiler.profile(
            frozen,
            options=tf.compat.v1.profiler.ProfileOptionBuilder.float_operation(),
        )
        return str(flops.total_float_ops)
    except Exception as exc:  # pragma: no cover
        return f"unavailable ({exc.__class__.__name__}: {exc})"


def main() -> None:
    specs = [
        ("mobilenet_1.00_224", MobileNet, True),
        ("mobilenetv2_1.00_224", MobileNetV2, True),
        ("efficientnetb0", EfficientNetB0, False),
        ("efficientnetv2-b0", EfficientNetV2B0, False),
    ]
    print("model,params,flops_or_note")
    for name, cls, rescale in specs:
        model = build_like_training(cls, rescale)
        params = model.count_params()
        flops = try_profile(model)
        print(f"{name},{params},{flops}")


if __name__ == "__main__":
    main()
