package com.example.test.ml

enum class PreprocessMode {
    /** MobileNet / MobileNetV2: pixel / 127.5 - 1 → [-1, 1] */
    MINUS_ONE_TO_ONE,

    /** EfficientNet: keep 0–255 float values */
    ZERO_TO_255
}

enum class ModelVariant {
    TUNED,
    MINIMAL
}

data class ModelSpec(
    val id: String,
    val displayName: String,
    val assetPath: String,
    val preprocess: PreprocessMode,
    val variant: ModelVariant,
    val inputSize: Int = 224
)

object ModelCatalog {
    private fun spec(
        architectureId: String,
        displayArchitecture: String,
        fileName: String,
        preprocess: PreprocessMode,
        variant: ModelVariant
    ): ModelSpec {
        val folder = variant.name.lowercase()
        val variantLabel = variant.name.lowercase().replaceFirstChar { it.titlecase() }
        return ModelSpec(
            id = "${architectureId}_$folder",
            displayName = "$displayArchitecture ($variantLabel)",
            assetPath = "models/$folder/$fileName",
            preprocess = preprocess,
            variant = variant
        )
    }

    val models: List<ModelSpec> = listOf(
        spec("mobilenet_v1", "MobileNet V1", "mobilenet_1.00_224.tflite", PreprocessMode.MINUS_ONE_TO_ONE, ModelVariant.TUNED),
        spec("mobilenet_v1", "MobileNet V1", "mobilenet_1.00_224.tflite", PreprocessMode.MINUS_ONE_TO_ONE, ModelVariant.MINIMAL),
        spec("mobilenet_v2", "MobileNet V2", "mobilenetv2_1.00_224.tflite", PreprocessMode.MINUS_ONE_TO_ONE, ModelVariant.TUNED),
        spec("mobilenet_v2", "MobileNet V2", "mobilenetv2_1.00_224.tflite", PreprocessMode.MINUS_ONE_TO_ONE, ModelVariant.MINIMAL),
        spec("efficientnet_b0", "EfficientNet B0", "efficientnetb0.tflite", PreprocessMode.ZERO_TO_255, ModelVariant.TUNED),
        spec("efficientnet_b0", "EfficientNet B0", "efficientnetb0.tflite", PreprocessMode.ZERO_TO_255, ModelVariant.MINIMAL),
        spec("efficientnet_v2_b0", "EfficientNet V2 B0", "efficientnetv2-b0.tflite", PreprocessMode.ZERO_TO_255, ModelVariant.TUNED),
        spec("efficientnet_v2_b0", "EfficientNet V2 B0", "efficientnetv2-b0.tflite", PreprocessMode.ZERO_TO_255, ModelVariant.MINIMAL)
    )

    fun byId(id: String): ModelSpec =
        models.first { it.id == id }
}
