package com.example.test.benchmark

import android.content.Context
import android.os.SystemClock
import com.example.test.ml.ImagePreprocessor
import com.example.test.ml.Labels
import com.example.test.ml.LiteRtClassifier
import com.example.test.ml.ModelSpec
import com.example.test.ml.Prediction
import com.example.test.ml.argmax
import com.example.test.ml.toPredictions
import com.google.ai.edge.litert.Accelerator
import java.io.File

data class ImageCase(
    val name: String,
    val input: FloatArray,
    val trueLabel: String? = null
)

data class ImagePredictionRow(
    val imageName: String,
    val predictedLabel: String,
    val confidence: Float,
    val trueLabel: String?,
    val correct: Boolean?
)

data class BenchmarkResult(
    val modelId: String,
    val modelDisplayName: String,
    val modelSizeBytes: Long,
    val accelerator: String,
    val warmupRuns: Int,
    val timedRuns: Int,
    val imageCount: Int,
    val initTimeMs: Double,
    val firstInferenceMs: Double,
    val steadyStateMeanMs: Double,
    val medianMs: Double,
    val p95Ms: Double,
    val peakPssMb: Double,
    val peakJavaHeapMb: Double,
    val peakNativeHeapMb: Double,
    val top1Accuracy: Double?,
    val labeledCount: Int,
    val predictions: List<ImagePredictionRow>,
    val topPrediction: Prediction?,
    val latencySamplesMs: List<Double>
)

data class BenchmarkConfig(
    val warmupRuns: Int = 10,
    val timedRuns: Int = 50,
    val accelerator: Accelerator = Accelerator.CPU
)

class BenchmarkRunner(
    private val context: Context
) {
    fun listBundledImages(): List<String> {
        val root = "test_images"
        val names = context.assets.list(root)?.toList().orEmpty()
        return names
            .filter { it.lowercase().endsWith(".jpg") || it.lowercase().endsWith(".jpeg") || it.lowercase().endsWith(".png") }
            .map { "$root/$it" }
    }

    fun prepareAssetImages(spec: ModelSpec, assetPaths: List<String>): List<ImageCase> {
        return assetPaths.map { path ->
            val bitmap = ImagePreprocessor.loadBitmap(context, path)
            val input = ImagePreprocessor.toModelInput(bitmap, spec)
            bitmap.recycle()
            ImageCase(
                name = path.substringAfterLast('/'),
                input = input,
                trueLabel = null
            )
        }
    }

    fun run(
        spec: ModelSpec,
        images: List<ImageCase>,
        config: BenchmarkConfig = BenchmarkConfig()
    ): BenchmarkResult {
        require(images.isNotEmpty()) { "At least one image is required" }
        val labels = Labels.load(context)
        val modelSize = assetSizeBytes(spec.assetPath)

        var peakPss = 0.0
        var peakJava = 0.0
        var peakNative = 0.0
        fun trackMemory() {
            val sample = MemorySampler.sample()
            peakPss = maxOf(peakPss, sample.totalPssMb)
            peakJava = maxOf(peakJava, sample.javaUsedMb)
            peakNative = maxOf(peakNative, sample.nativeHeapMb)
        }

        trackMemory()
        val initStart = SystemClock.elapsedRealtimeNanos()
        val classifier = LiteRtClassifier(context, spec, config.accelerator)
        val initEnd = SystemClock.elapsedRealtimeNanos()
        trackMemory()

        try {
            val primary = images.first()

            val firstStart = SystemClock.elapsedRealtimeNanos()
            val firstOutput = classifier.infer(primary.input)
            val firstEnd = SystemClock.elapsedRealtimeNanos()
            trackMemory()

            repeat(config.warmupRuns) {
                classifier.infer(images[it % images.size].input)
                if (it % 5 == 0) trackMemory()
            }

            val latencySamples = ArrayList<Long>(config.timedRuns)
            repeat(config.timedRuns) { i ->
                val input = images[i % images.size].input
                val start = SystemClock.elapsedRealtimeNanos()
                classifier.infer(input)
                val end = SystemClock.elapsedRealtimeNanos()
                latencySamples += (end - start)
                if (i % 5 == 0) trackMemory()
            }
            trackMemory()

            val predictionRows = images.map { case ->
                val logits = classifier.infer(case.input)
                val top = logits.toPredictions(labels, topK = 1).first()
                val correct = case.trueLabel?.let { trueLabel ->
                    trueLabel.equals(top.label, ignoreCase = true) ||
                        trueLabel.equals(labels.getOrNull(logits.argmax()), ignoreCase = true)
                }
                ImagePredictionRow(
                    imageName = case.name,
                    predictedLabel = top.label,
                    confidence = top.confidence,
                    trueLabel = case.trueLabel,
                    correct = correct
                )
            }

            val labeled = predictionRows.filter { it.correct != null }
            val accuracy = if (labeled.isNotEmpty()) {
                labeled.count { it.correct == true }.toDouble() / labeled.size
            } else {
                null
            }

            return BenchmarkResult(
                modelId = spec.id,
                modelDisplayName = spec.displayName,
                modelSizeBytes = modelSize,
                accelerator = config.accelerator.name,
                warmupRuns = config.warmupRuns,
                timedRuns = config.timedRuns,
                imageCount = images.size,
                initTimeMs = (initEnd - initStart) / 1_000_000.0,
                firstInferenceMs = (firstEnd - firstStart) / 1_000_000.0,
                steadyStateMeanMs = MetricsCalculator.meanMs(latencySamples),
                medianMs = MetricsCalculator.medianMs(latencySamples),
                p95Ms = MetricsCalculator.percentileMs(latencySamples, 95.0),
                peakPssMb = peakPss,
                peakJavaHeapMb = peakJava,
                peakNativeHeapMb = peakNative,
                top1Accuracy = accuracy,
                labeledCount = labeled.size,
                predictions = predictionRows,
                topPrediction = firstOutput.toPredictions(labels, topK = 1).firstOrNull(),
                latencySamplesMs = latencySamples.map { it / 1_000_000.0 }
            )
        } finally {
            classifier.close()
        }
    }

    private fun assetSizeBytes(assetPath: String): Long {
        context.assets.openFd(assetPath).use { fd ->
            return fd.declaredLength
        }
    }
}

fun parseOptionalLabelMap(file: File?): Map<String, String> {
    if (file == null || !file.isFile) return emptyMap()
    return file.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val parts = line.split(',', limit = 2)
            if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
        }
        .toMap()
}
