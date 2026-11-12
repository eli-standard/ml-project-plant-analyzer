package com.example.test.ml

enum class PreprocessMode {
    /** MobileNet / MobileNetV2: pixel / 127.5 - 1 → [-1, 1] */
    MINUS_ONE_TO_ONE,

    /** EfficientNet: keep 0–255 float values */
    ZERO_TO_255
}

data class ModelSpec(
    val id: String,
    val displayName: String,
    val assetPath: String,
    val preprocess: PreprocessMode,
    val inputSize: Int = 224
)

object ModelCatalog {
    val models: List<ModelSpec> = listOf(
        ModelSpec(
            id = "mobilenet_v1",
            displayName = "MobileNet V1",
            assetPath = "models/mobilenet_1.00_224.tflite",
            preprocess = PreprocessMode.MINUS_ONE_TO_ONE
        ),
        ModelSpec(
            id = "mobilenet_v2",
            displayName = "MobileNet V2",
            assetPath = "models/mobilenetv2_1.00_224.tflite",
            preprocess = PreprocessMode.MINUS_ONE_TO_ONE
        ),
        ModelSpec(
            id = "efficientnet_b0",
            displayName = "EfficientNet B0",
            assetPath = "models/efficientnetb0.tflite",
            preprocess = PreprocessMode.ZERO_TO_255
        ),
        ModelSpec(
            id = "efficientnet_v2_b0",
            displayName = "EfficientNet V2 B0",
            assetPath = "models/efficientnetv2-b0.tflite",
            preprocess = PreprocessMode.ZERO_TO_255
        )
    )

    fun byId(id: String): ModelSpec =
        models.first { it.id == id }
}
