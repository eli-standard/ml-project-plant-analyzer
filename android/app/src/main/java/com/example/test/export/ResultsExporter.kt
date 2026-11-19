package com.example.test.export

import android.content.Context
import com.example.test.benchmark.BenchmarkResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ResultsExporter {
    fun export(context: Context, results: List<BenchmarkResult>): Pair<File, File> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = File(context.getExternalFilesDir(null), "benchmarks").apply { mkdirs() }
        val csv = File(dir, "benchmark_$stamp.csv")
        val json = File(dir, "benchmark_$stamp.json")

        csv.writeText(buildCsv(results))
        json.writeText(buildJson(results).toString(2))
        return csv to json
    }

    private fun buildCsv(results: List<BenchmarkResult>): String {
        val header = listOf(
            "model_id",
            "model_name",
            "model_size_mb",
            "accelerator",
            "warmup_runs",
            "timed_runs",
            "image_count",
            "image_source",
            "init_ms",
            "first_inference_ms",
            "steady_state_mean_ms",
            "median_ms",
            "p95_ms",
            "peak_pss_mb",
            "peak_java_heap_mb",
            "peak_native_heap_mb",
            "top1_accuracy",
            "labeled_count"
        ).joinToString(",")

        val rows = results.map { r ->
            listOf(
                r.modelId,
                escape(r.modelDisplayName),
                "%.3f".format(r.modelSizeBytes / (1024.0 * 1024.0)),
                r.accelerator,
                r.warmupRuns,
                r.timedRuns,
                r.imageCount,
                r.imageSource,
                "%.3f".format(r.initTimeMs),
                "%.3f".format(r.firstInferenceMs),
                "%.3f".format(r.steadyStateMeanMs),
                "%.3f".format(r.medianMs),
                "%.3f".format(r.p95Ms),
                "%.2f".format(r.peakPssMb),
                "%.2f".format(r.peakJavaHeapMb),
                "%.2f".format(r.peakNativeHeapMb),
                r.top1Accuracy?.let { "%.4f".format(it) } ?: "",
                r.labeledCount
            ).joinToString(",")
        }

        val predHeader = "model_id,image,predicted_label,confidence,true_label,correct"
        val predRows = results.flatMap { r ->
            r.predictions.map { p ->
                listOf(
                    r.modelId,
                    escape(p.imageName),
                    escape(p.predictedLabel),
                    "%.6f".format(p.confidence),
                    escape(p.trueLabel.orEmpty()),
                    p.correct?.toString().orEmpty()
                ).joinToString(",")
            }
        }

        return buildString {
            appendLine("# summary")
            appendLine(header)
            rows.forEach { appendLine(it) }
            appendLine()
            appendLine("# predictions")
            appendLine(predHeader)
            predRows.forEach { appendLine(it) }
        }
    }

    private fun buildJson(results: List<BenchmarkResult>): JSONObject {
        val arr = JSONArray()
        results.forEach { r ->
            arr.put(
                JSONObject()
                    .put("modelId", r.modelId)
                    .put("modelDisplayName", r.modelDisplayName)
                    .put("modelSizeBytes", r.modelSizeBytes)
                    .put("accelerator", r.accelerator)
                    .put("warmupRuns", r.warmupRuns)
                    .put("timedRuns", r.timedRuns)
                    .put("imageCount", r.imageCount)
                    .put("imageSource", r.imageSource)
                    .put("initTimeMs", r.initTimeMs)
                    .put("firstInferenceMs", r.firstInferenceMs)
                    .put("steadyStateMeanMs", r.steadyStateMeanMs)
                    .put("medianMs", r.medianMs)
                    .put("p95Ms", r.p95Ms)
                    .put("peakPssMb", r.peakPssMb)
                    .put("peakJavaHeapMb", r.peakJavaHeapMb)
                    .put("peakNativeHeapMb", r.peakNativeHeapMb)
                    .put("top1Accuracy", r.top1Accuracy)
                    .put("labeledCount", r.labeledCount)
                    .put(
                        "predictions",
                        JSONArray().also { preds ->
                            r.predictions.forEach { p ->
                                preds.put(
                                    JSONObject()
                                        .put("imageName", p.imageName)
                                        .put("predictedLabel", p.predictedLabel)
                                        .put("confidence", p.confidence.toDouble())
                                        .put("trueLabel", p.trueLabel)
                                        .put("correct", p.correct)
                                )
                            }
                        }
                    )
            )
        }
        return JSONObject()
            .put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
            .put("results", arr)
    }

    private fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
