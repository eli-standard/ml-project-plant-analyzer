package com.example.test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.test.benchmark.BenchmarkConfig
import com.example.test.benchmark.BenchmarkResult
import com.example.test.benchmark.BenchmarkRunner
import com.example.test.export.ResultsExporter
import com.example.test.ml.EvalImageStore
import com.example.test.ml.ImageSourceKind
import com.example.test.ml.ModelCatalog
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
    val models: List<com.example.test.ml.ModelSpec> = ModelCatalog.models,
    val selectedModelIds: Set<String> = ModelCatalog.models.map { it.id }.toSet(),
    val warmupRuns: Int = 10,
    val timedRuns: Int = 50,
    /** 0 = use every image in each class folder */
    val maxImagesPerClass: Int = 50,
    val useGpu: Boolean = false,
    val imageSourceLabel: String = "Checking…",
    val plantEvalPath: String = "",
    val imageCount: Int = 0,
    val labeledImageCount: Int = 0,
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

    private val _uiState = MutableStateFlow(
        BenchmarkUiState(plantEvalPath = runner.plantEvalPath())
    )
    val uiState: StateFlow<BenchmarkUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    init {
        refreshImageInventory()
    }

    fun refreshImageInventory() {
        val maxPerClass = _uiState.value.maxImagesPerClass
        val inventory = runner.listEvalImages(maxPerClass)
        val sourceLabel = when (inventory.source) {
            ImageSourceKind.DEVICE_PLANTEVAL -> "Device PlantEval"
            ImageSourceKind.ASSETS -> "Bundled assets (fallback)"
        }
        _uiState.update {
            it.copy(
                imageSourceLabel = sourceLabel,
                plantEvalPath = runner.plantEvalPath(),
                imageCount = inventory.images.size,
                labeledImageCount = inventory.images.count { img -> img.trueLabel != null },
                error = null
            )
        }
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

    fun setMaxImagesPerClass(value: Int) {
        _uiState.update { it.copy(maxImagesPerClass = value.coerceIn(0, 500)) }
        refreshImageInventory()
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
                val maxPerClass = _uiState.value.maxImagesPerClass
                val results = withContext(inferenceDispatcher) {
                    val inventory = runner.listEvalImages(maxPerClass)
                    require(inventory.images.isNotEmpty()) {
                        "No eval images found.\n" +
                            "Push PlantEval to:\n${EvalImageStore.plantEvalDir(getApplication())}\n" +
                            "or keep bundled assets/test_images."
                    }
                    val out = mutableListOf<BenchmarkResult>()
                    val accelerator = if (_uiState.value.useGpu) Accelerator.GPU else Accelerator.CPU
                    val config = BenchmarkConfig(
                        warmupRuns = _uiState.value.warmupRuns,
                        timedRuns = _uiState.value.timedRuns,
                        accelerator = accelerator,
                        maxImagesPerClass = maxPerClass
                    )
                    for (spec in ModelCatalog.models.filter { it.id in selected }) {
                        _uiState.update {
                            it.copy(
                                status = "Benchmarking ${spec.displayName}…",
                                imageSourceLabel = when (inventory.source) {
                                    ImageSourceKind.DEVICE_PLANTEVAL -> "Device PlantEval"
                                    ImageSourceKind.ASSETS -> "Bundled assets (fallback)"
                                },
                                imageCount = inventory.images.size,
                                labeledImageCount = inventory.images.count { img -> img.trueLabel != null }
                            )
                        }
                        // Decode lazily inside runner (do not preload all tensors).
                        out += runner.run(spec, inventory.images, config, inventory.source)
                        System.gc()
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

    fun exportResults(onReadyToShare: ((File) -> Unit)? = null) {
        val results = _uiState.value.results
        if (results.isEmpty()) {
            _uiState.update { it.copy(error = "No results to export") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (csv, _) = ResultsExporter.export(getApplication(), results)
                _uiState.update {
                    it.copy(
                        exportPath = csv.absolutePath,
                        status = "Exported ${csv.name}. Use Share or adb pull from benchmarks/."
                    )
                }
                onReadyToShare?.let { cb ->
                    launch(Dispatchers.Main) { cb(csv) }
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
