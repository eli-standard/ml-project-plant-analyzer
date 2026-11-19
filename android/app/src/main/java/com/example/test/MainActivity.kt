package com.example.test

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.test.ui.BenchmarkScreen
import com.example.test.ui.theme.TestTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: BenchmarkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TestTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    BenchmarkScreen(
                        state = state,
                        onToggleModel = viewModel::toggleModel,
                        onWarmupChange = viewModel::setWarmupRuns,
                        onTimedChange = viewModel::setTimedRuns,
                        onMaxPerClassChange = viewModel::setMaxImagesPerClass,
                        onGpuChange = viewModel::setUseGpu,
                        onRefreshImages = viewModel::refreshImageInventory,
                        onRun = viewModel::runBenchmark,
                        onExport = {
                            viewModel.exportResults { file -> shareExport(file) }
                        },
                        onShare = {
                            viewModel.latestExportFile()?.let { shareExport(it) }
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    private fun shareExport(file: File) {
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share benchmark CSV"))
    }
}
