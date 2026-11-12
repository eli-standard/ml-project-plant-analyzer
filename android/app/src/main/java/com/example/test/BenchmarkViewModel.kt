package com.example.test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.test.benchmark.BenchmarkConfig
import com.example.test.benchmark.BenchmarkResult
import com.example.test.benchmark.BenchmarkRunner
import com.example.test.export.ResultsExporter
import com.example.test.ml.ModelCatalog
import com.example.test.ml.ModelSpec
import com.google.ai.edge.litert.Accelerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

data class BenchmarkUiState(
    val models: List<ModelSpec> = ModelCatalog.models,
    val selectedModelIds: Set<String> = ModelCatalog.models.map { it.id }.toSet(),
    val warmupRuns: Int = 10,
    val timedRuns: Int = 50,
    val useGpu: Boolean = false,
    val bundledImageCount: Int = 0,
    val status: String = "Ready",
    val running: Boolean = false,
    val results: List<BenchmarkResult> = emptyList(),
    val exportPath: String? = null,
    val error: String? = null
)

class BenchmarkViewModel(app: Application) : AndroidViewModel(app) {
    private val inferenceExecutor = Executors.newSingleThreadExecutor()
    private val inferenceDispatcher = inferenceExecutor.asCoroutineDispatcher()
    private val runner = BenchmarkRunner(app.applicationContext)

    private val _uiState = MutableStateFlow(BenchmarkUiState())
    val uiState: StateFlow<BenchmarkUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        refreshBundledImageCount()
    }

    fun refreshBundledImageCount() {
        val count = runner.listBundledImages().size
        _uiState.update { it.copy(bundledImageCount = count) }
    }

    fun toggleModel(id: String) {
        _uiState.update { state ->
            val next = state.selectedModelIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            state.copy(selectedModelIds = next)
        }
    }

    fun setWarmupRuns(value: Int) {
        _uiState.update { it.copy(warmupRuns = value.coerceIn(0, 100)) }
    }

    fun setTimedRuns(value: Int) {
        _uiState.update { it.copy(timedRuns = value.coerceIn(1, 500)) }
    }

    fun setUseGpu(value: Boolean) {
        _uiState.update { it.copy(useGpu = value) }
    }

    fun runBenchmark() {
        if (_uiState.value.running) return
        val selected = _uiState.value.selectedModelIds
        if (selected.isEmpty()) {
            _uiState.update { it.copy(error = "Select at least one model") }
            return
        }

        job?.cancel()
        job = viewModelScope.launch {
            _uiState.update {
                it.copy(running = true, error = null, status = "Starting…", exportPath = null)
            }
            try {
                val results = withContext(inferenceDispatcher) {
                    val assetImages = runner.listBundledImages()
                    require(assetImages.isNotEmpty()) {
                        "No images found in assets/test_images"
                    }
                    val out = mutableListOf<BenchmarkResult>()
                    val accelerator = if (_uiState.value.useGpu) Accelerator.GPU else Accelerator.CPU
                    val config = BenchmarkConfig(
                        warmupRuns = _uiState.value.warmupRuns,
                        timedRuns = _uiState.value.timedRuns,
                        accelerator = accelerator
                    )
                    for (spec in ModelCatalog.models.filter { it.id in selected }) {
                        _uiState.update { it.copy(status = "Benchmarking ${spec.displayName}…") }
                        val images = runner.prepareAssetImages(spec, assetImages)
                        out += runner.run(spec, images, config)
                    }
                    out
                }
                _uiState.update {
                    it.copy(
                        running = false,
                        results = results,
                        status = "Done (${results.size} model(s))"
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        running = false,
                        error = t.message ?: t::class.java.simpleName,
                        status = "Failed"
                    )
                }
            }
        }
    }

    fun exportResults() {
        val results = _uiState.value.results
        if (results.isEmpty()) {
            _uiState.update { it.copy(error = "No results to export") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (csv, _) = ResultsExporter.export(getApplication(), results)
                _uiState.update {
                    it.copy(exportPath = csv.absolutePath, status = "Exported to ${csv.name}")
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(error = t.message ?: "Export failed") }
            }
        }
    }

    fun latestExportFile(): File? =
        _uiState.value.exportPath?.let { File(it) }?.takeIf { it.isFile }

    override fun onCleared() {
        job?.cancel()
        inferenceDispatcher.close()
        inferenceExecutor.shutdown()
        super.onCleared()
    }
}
