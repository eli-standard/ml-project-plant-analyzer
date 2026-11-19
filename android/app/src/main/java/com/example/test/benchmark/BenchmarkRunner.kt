package com.example.test.benchmark

import android.content.Context
import android.os.SystemClock
import com.example.test.ml.EvalImageInventory
import com.example.test.ml.EvalImageRef
import com.example.test.ml.EvalImageStore
import com.example.test.ml.ImagePreprocessor
import com.example.test.ml.ImageSourceKind
import com.example.test.ml.Labels
import com.example.test.ml.LiteRtClassifier
import com.example.test.ml.ModelSpec
import com.example.test.ml.Prediction
import com.example.test.ml.argmax
import com.example.test.ml.toPredictions
import com.google.ai.edge.litert.Accelerator
import java.io.File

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
    val imageSource: String,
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
    val accelerator: Accelerator = Accelerator.CPU,
    val maxImagesPerClass: Int = 50,
    /** How many preprocessed tensors to keep for latency loops (not full dataset). */
    val latencyPoolSize: Int = 8
)

class BenchmarkRunner(
    private val context: Context
) {
    fun plantEvalPath(): String = EvalImageStore.plantEvalDir(context).absolutePath

    fun listEvalImages(maxPerClass: Int = 0): EvalImageInventory =
        EvalImageStore.listImages(context, maxPerClass)

    fun run(
        spec: ModelSpec,
        refs: List<EvalImageRef>,
        config: BenchmarkConfig = BenchmarkConfig(),
        imageSource: ImageSourceKind = ImageSourceKind.ASSETS
    ): BenchmarkResult {
        require(refs.isNotEmpty()) { "At least one image is required" }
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
            // Nudge GC between heavy phases on constrained emulators.
            System.gc()
        }

        trackMemory()
        val initStart = SystemClock.elapsedRealtimeNanos()
        val classifier = LiteRtClassifier(context, spec, config.accelerator)
        val initEnd = SystemClock.elapsedRealtimeNanos()
        trackMemory()

        try {
            // Small pool only for latency timing — avoids holding hundreds of ~600KB tensors.
            val poolSize = minOf(config.latencyPoolSize, refs.size).coerceAtLeast(1)
            val latencyPool = ArrayList<FloatArray>(poolSize)
            for (i in 0 until poolSize) {
                latencyPool += loadInput(spec, refs[i])
            }
            trackMemory()

            val firstStart = SystemClock.elapsedRealtimeNanos()
            val firstOutput = classifier.infer(latencyPool[0])
            val firstEnd = SystemClock.elapsedRealtimeNanos()
            trackMemory()

            repeat(config.warmupRuns) {
                classifier.infer(latencyPool[it % latencyPool.size])
            }

            val latencySamples = ArrayList<Long>(config.timedRuns)
            repeat(config.timedRuns) { i ->
                val input = latencyPool[i % latencyPool.size]
                val start = SystemClock.elapsedRealtimeNanos()
                classifier.infer(input)
                val end = SystemClock.elapsedRealtimeNanos()
                latencySamples += (end - start)
            }
            trackMemory()

            // Accuracy: one image at a time (decode -> infer -> drop).
            val predictionRows = ArrayList<ImagePredictionRow>(refs.size)
            refs.forEachIndexed { index, ref ->
                val input = loadInput(spec, ref)
                val logits = classifier.infer(input)
                val top = logits.toPredictions(labels, topK = 1).first()
                val correct = ref.trueLabel?.let { trueLabel ->
                    trueLabel.equals(top.label, ignoreCase = true) ||
                        trueLabel.equals(labels.getOrNull(logits.argmax()), ignoreCase = true)
                }
                predictionRows += ImagePredictionRow(
                    imageName = ref.displayName,
                    predictedLabel = top.label,
                    confidence = top.confidence,
                    trueLabel = ref.trueLabel,
                    correct = correct
                )
                if (index % 10 == 0) {
                    trackMemory()
                }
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
                imageCount = refs.size,
                imageSource = imageSource.name,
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
            System.gc()
        }
    }

    private fun loadInput(spec: ModelSpec, ref: EvalImageRef): FloatArray {
        val bitmap = ImagePreprocessor.loadBitmap(context, ref, targetSize = spec.inputSize)
        return try {
            ImagePreprocessor.toModelInput(bitmap, spec)
        } finally {
            bitmap.recycle()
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
