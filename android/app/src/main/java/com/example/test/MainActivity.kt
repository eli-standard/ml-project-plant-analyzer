package com.example.test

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.test.ui.BenchmarkScreen
import com.example.test.ui.theme.TestTheme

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
                        onGpuChange = viewModel::setUseGpu,
                        onRun = viewModel::runBenchmark,
                        onExport = viewModel::exportResults,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
