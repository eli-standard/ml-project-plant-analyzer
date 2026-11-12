package com.example.test.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.test.BenchmarkUiState
import com.example.test.benchmark.BenchmarkResult

@Composable
fun BenchmarkScreen(
    state: BenchmarkUiState,
    onToggleModel: (String) -> Unit,
    onWarmupChange: (Int) -> Unit,
    onTimedChange: (Int) -> Unit,
    onGpuChange: (Boolean) -> Unit,
    onRun: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Plant Disease LiteRT Benchmark", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Bundled images: ${state.bundledImageCount}  ·  CPU by default for emulator/old-device comparison",
            style = MaterialTheme.typography.bodyMedium
        )

        Text("Models", style = MaterialTheme.typography.titleMedium)
        state.models.forEach { model ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = model.id in state.selectedModelIds,
                    onCheckedChange = { onToggleModel(model.id) }
                )
                Text(model.displayName)
            }
        }

        Text("Warm-up runs: ${state.warmupRuns}")
        Slider(
            value = state.warmupRuns.toFloat(),
            onValueChange = { onWarmupChange(it.toInt()) },
            valueRange = 0f..50f,
            steps = 49
        )

        Text("Timed runs: ${state.timedRuns}")
        Slider(
            value = state.timedRuns.toFloat(),
            onValueChange = { onTimedChange(it.toInt()) },
            valueRange = 1f..100f,
            steps = 98
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = !state.useGpu,
                onClick = { onGpuChange(false) },
                label = { Text("CPU") }
            )
            Spacer(Modifier.padding(8.dp))
            FilterChip(
                selected = state.useGpu,
                onClick = { onGpuChange(true) },
                label = { Text("GPU (may fail on emulator)") }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRun, enabled = !state.running) {
                Text("Run benchmark")
            }
            OutlinedButton(
                onClick = onExport,
                enabled = state.results.isNotEmpty() && !state.running
            ) {
                Text("Export CSV/JSON")
            }
        }

        if (state.running) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(state.status)
            }
        } else {
            Text(state.status)
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        state.exportPath?.let {
            Text("Saved: $it", style = MaterialTheme.typography.bodySmall)
        }

        if (state.results.isNotEmpty()) {
            HorizontalDivider()
            Text("Results", style = MaterialTheme.typography.titleMedium)
            state.results.forEach { result ->
                ResultCard(result)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ResultCard(result: BenchmarkResult) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(result.modelDisplayName, style = MaterialTheme.typography.titleSmall)
        Mono("size_mb=${"%.2f".format(result.modelSizeBytes / (1024.0 * 1024.0))}")
        Mono("init_ms=${"%.2f".format(result.initTimeMs)}")
        Mono("first_ms=${"%.2f".format(result.firstInferenceMs)}")
        Mono("steady_mean_ms=${"%.2f".format(result.steadyStateMeanMs)}")
        Mono("median_ms=${"%.2f".format(result.medianMs)}")
        Mono("p95_ms=${"%.2f".format(result.p95Ms)}")
        Mono("peak_pss_mb=${"%.1f".format(result.peakPssMb)}")
        Mono(
            "accuracy=" + (result.top1Accuracy?.let { "%.1f%%".format(it * 100) } ?: "n/a") +
                " (labeled=${result.labeledCount})"
        )
        result.topPrediction?.let {
            Mono("sample_pred=${it.label} (${"%.1f".format(it.confidence * 100)}%)")
        }
    }
}

@Composable
private fun Mono(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
}
