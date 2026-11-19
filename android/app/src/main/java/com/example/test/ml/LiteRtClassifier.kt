package com.example.test.ml

import android.content.Context
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import java.io.File

class LiteRtClassifier(
    context: Context,
    private val spec: ModelSpec,
    accelerator: Accelerator = Accelerator.CPU,
    environment: Environment = sharedEnvironment
) : AutoCloseable {

    private var model: CompiledModel? = null
    private val inputs = mutableListOf<TensorBuffer>()
    private val outputs = mutableListOf<TensorBuffer>()

    init {
        val staged = stageModelAsset(context, spec.assetPath)
        try {
            val compiled = CompiledModel.create(
                staged.absolutePath,
                CompiledModel.Options(accelerator),
                environment
            )
            model = compiled
            inputs += compiled.createInputBuffers()
            outputs += compiled.createOutputBuffers()
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    fun infer(input: FloatArray): FloatArray {
        val compiled = requireNotNull(model) { "Classifier is closed" }
        inputs[0].writeFloat(input)
        compiled.run(inputs, outputs)
        return outputs[0].readFloat()
    }

    override fun close() {
        (inputs + outputs).forEach { runCatching { it.close() } }
        inputs.clear()
        outputs.clear()
        runCatching { model?.close() }
        model = null
    }

    companion object {
        val sharedEnvironment: Environment by lazy { Environment.create() }

        fun stageModelAsset(context: Context, assetPath: String, version: String = "v2"): File {
            // Include full asset path so tuned/ and minimal/ files with the same name
            // do not collide in the on-device cache.
            val safeName = assetPath.replace('/', '_')
            val staged = File(context.noBackupFilesDir, "$version-$safeName")
            if (!staged.isFile) {
                // Drop legacy filename-only cache (v1-<basename>) that collided across variants.
                val basename = assetPath.substringAfterLast('/')
                File(context.noBackupFilesDir, "v1-$basename").takeIf { it.isFile }?.delete()
                val tmp = File("${staged.path}.tmp")
                context.assets.open(assetPath).use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                check(tmp.renameTo(staged)) { "Failed to stage model $assetPath" }
            }
            return staged
        }
    }
}

data class Prediction(
    val index: Int,
    val label: String,
    val confidence: Float
)

fun FloatArray.toPredictions(labels: List<String>, topK: Int = 3): List<Prediction> {
    val probs = softmax(this)
    return probs.indices
        .sortedByDescending { probs[it] }
        .take(topK)
        .map { idx ->
            Prediction(
                index = idx,
                label = labels.getOrElse(idx) { "class_$idx" },
                confidence = probs[idx]
            )
        }
}

fun FloatArray.argmax(): Int {
    var best = 0
    for (i in 1 until size) {
        if (this[i] > this[best]) best = i
    }
    return best
}

private fun softmax(logits: FloatArray): FloatArray {
    var max = Float.NEGATIVE_INFINITY
    for (v in logits) if (v > max) max = v
    val exps = FloatArray(logits.size)
    var sum = 0.0
    for (i in logits.indices) {
        val e = kotlin.math.exp((logits[i] - max).toDouble())
        exps[i] = e.toFloat()
        sum += e
    }
    for (i in exps.indices) {
        exps[i] = (exps[i] / sum).toFloat()
    }
    return exps
}
