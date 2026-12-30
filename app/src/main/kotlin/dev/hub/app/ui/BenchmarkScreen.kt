package dev.hub.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hub.app.AppContainer
import dev.hub.app.BuildConfig
import dev.hub.app.rust.RustBridge
import dev.hub.app.data.BenchmarkEngine
import dev.hub.app.performance.KotlinEffectTask
import dev.hub.app.performance.KotlinHashTask
import dev.hub.app.performance.KotlinStoreSearchTask
import dev.hub.app.performance.RustEffectTask
import dev.hub.app.performance.RustHashTask
import dev.hub.app.performance.RustStoreSearchTask
import dev.hub.app.data.BenchmarkResult
import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreSort
import dev.hub.app.ui.theme.HubCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.system.measureTimeMillis
import androidx.compose.runtime.withFrameNanos

/** A small screen that runs and shows Kotlin baseline numbers for Rust mode later. */
@Composable
fun BenchmarkScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val startupMs by container.startupDurationMs.collectAsStateWithLifecycle()
    val results = remember { mutableStateListOf<BenchmarkResult>() }
    var running by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Benchmarks", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = "Startup: ${startupMs?.let { "$it ms" } ?: "not recorded yet"}",
            style = MaterialTheme.typography.bodyLarge,
        )

        BenchmarkButton(
            title = "Frame time (120 frames)",
            enabled = !running,
            onClick = {
                running = true
                scope.launch {
                    val times = LongArray(119)
                    var previous = 0L
                    var index = 0
                    repeat(120) { frame ->
                        withFrameNanos { nanos ->
                            if (frame > 0) {
                                times[index++] = nanos - previous
                            }
                            previous = nanos
                        }
                    }
                    val stats = BenchmarkEngine.frameStats(times)
                    results.add(
                        BenchmarkResult(
                            "Frame time",
                            stats.averageMs.toLong(),
                            "${stats.frames} frames, avg ${"%.2f".format(stats.averageMs)} ms, max ${"%.2f".format(stats.maxMs)} ms, janky ${stats.jankyFrames}",
                        ),
                    )
                    running = false
                }
            },
        )

        BenchmarkButton(
            title = "Store search (10,000 entries, 100 runs)",
            enabled = !running,
            onClick = {
                running = true
                scope.launch {
                    val entries = List(10_000) { i ->
                        StoreEntry(name = "Extension $i", author = "Author ${i % 100}", repo = "owner/repo-$i", description = "description $i")
                    }
                    val ms = withContext(Dispatchers.Default) {
                        BenchmarkEngine.storeSearch(entries, "extension 500", 100, container.currentSettings.rustMode)
                    }
                    results.add(BenchmarkResult("Store search", ms, "10,000 entries, 100 runs"))
                    running = false
                }
            },
        )

        BenchmarkButton(
            title = "File hashing (8 MB, SHA-256)",
            enabled = !running,
            onClick = {
                running = true
                scope.launch {
                    val ms = withContext(Dispatchers.Default) {
                        BenchmarkEngine.hashFile(8 * 1024 * 1024, container.currentSettings.rustMode)
                    }
                    val throughput = if (ms > 0) (8192.0 / ms).let { "%.0f".format(it) } else "n/a"
                    results.add(BenchmarkResult("File hashing", ms, "8 MB, $throughput MB/s"))
                    running = false
                }
            },
        )

        BenchmarkButton(
            title = "Effect simulation (60 frames, 3 layers)",
            enabled = !running,
            onClick = {
                running = true
                scope.launch {
                    val ms = withContext(Dispatchers.Default) {
                        BenchmarkEngine.effectSimulation(60, 3, 0.7f, container.currentSettings.rustMode)
                    }
                    results.add(BenchmarkResult("Effect simulation", ms, "60 frames, 3 layers, density 0.7"))
                    running = false
                }
            },
        )

        BenchmarkButton(
            title = "Compare Kotlin and Rust (side by side)",
            enabled = !running,
            onClick = {
                running = true
                scope.launch {
                    withContext(Dispatchers.Default) {
                        val input = ByteArray(8 * 1024 * 1024)
                        val kotlinHashMs = measureTimeMillis { KotlinHashTask.sha256(input) }
                        val rustHashMs = measureTimeMillis { RustHashTask.sha256(input) }
                        results.add(BenchmarkResult("File hashing (Kotlin)", kotlinHashMs, "8 MB"))
                        results.add(BenchmarkResult("File hashing (Rust)", rustHashMs, "8 MB"))

                        val entries = List(10_000) { i ->
                            StoreEntry(name = "Extension $i", author = "Author ${i % 100}", repo = "owner/repo-$i", description = "description $i")
                        }
                        val kotlinSearchMs = measureTimeMillis { KotlinStoreSearchTask.search(entries, "extension 500", StoreSort.NAME) }
                        val rustSearchMs = measureTimeMillis { RustStoreSearchTask.search(entries, "extension 500", StoreSort.NAME) }
                        results.add(BenchmarkResult("Store search (Kotlin)", kotlinSearchMs, "10,000 entries, 1 run"))
                        results.add(BenchmarkResult("Store search (Rust)", rustSearchMs, "10,000 entries, 1 run"))

                        val kotlinEffectMs = measureTimeMillis { KotlinEffectTask.run(60, 3, 0.7f) }
                        val rustEffectMs = measureTimeMillis { RustEffectTask.run(60, 3, 0.7f) }
                        results.add(BenchmarkResult("Effect simulation (Kotlin)", kotlinEffectMs, "60 frames, 3 layers"))
                        results.add(BenchmarkResult("Effect simulation (Rust)", rustEffectMs, "60 frames, 3 layers"))
                    }
                    running = false
                }
            },
        )

        if (BuildConfig.DEBUG) {
            Text("Debug only", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "This button makes the Rust native code abort. It is not in release builds.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BenchmarkButton(
                title = "Crash Rust on purpose",
                enabled = !running,
                onClick = {
                    when {
                        !container.currentSettings.rustMode -> results.add(
                            BenchmarkResult("Rust crash", 0, "Turn Rust mode on first."),
                        )
                        !RustBridge.loaded -> results.add(
                            BenchmarkResult("Rust crash", 0, "Native library is not loaded; no crash."),
                        )
                        else -> RustBridge.crashOnPurposeForTest()
                    }
                },
            )
        }

        if (results.isNotEmpty()) {
            Text("Results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            results.forEach { result ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(result.name, fontWeight = FontWeight.Medium)
                        Text("${result.durationMs} ms", style = MaterialTheme.typography.bodyLarge)
                        if (result.detail.isNotEmpty()) {
                            Text(result.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenchmarkButton(title: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(if (enabled) title else "Running...")
    }
}
