package dev.hub.extensions.soundmeter

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A sound meter. It uses the microphone permission to measure sound level. */
class SoundMeterExtension : HubExtension {

    private lateinit var hub: HubContext
    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var currentDb by mutableDoubleStateOf(-60.0)
    private var peakDb by mutableDoubleStateOf(-60.0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recording = false

    private val sampleRate = 44100
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT

    override fun onCreate(ctx: HubContext) {
        hub = ctx
    }

    override fun onPause() {
        stopRecording()
    }

    override fun onResume() {
        // The screen restarts recording when permission is granted.
    }

    override fun onDestroy() {
        stopRecording()
        scope.coroutineContext[Job]?.cancel()
    }

    private fun startRecording() {
        if (recording) return
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
        if (minBuffer <= 0) return
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioFormat,
            minBuffer * 2,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }
        audioRecord = record
        recording = true
        record.startRecording()
        recordingJob = scope.launch {
            val buffer = ShortArray(minBuffer / 2.coerceAtLeast(1))
            var smoothed = -60.0
            while (isActive && recording) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = SoundMeterEngine.rms(buffer, read)
                    val db = SoundMeterEngine.dbFromRms(rms)
                    smoothed = SoundMeterEngine.smooth(smoothed, db)
                    withContext(Dispatchers.Main) {
                        currentDb = smoothed
                        peakDb = maxOf(peakDb, smoothed)
                    }
                }
            }
        }
    }

    private fun stopRecording() {
        recording = false
        recordingJob?.cancel()
        recordingJob = null
        audioRecord?.let { record ->
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
            } catch (_: Throwable) {
            }
            record.release()
        }
        audioRecord = null
    }

    @Composable
    override fun Content() {
        val colors = MaterialTheme.colorScheme
        val theme = hub.theme
        val gap = theme.spacing.medium.dp
        val pad = theme.spacing.large.dp

        var permissionGranted by remember { mutableStateOf(hub.isPermissionGranted(HubPermission.MICROPHONE)) }

        LaunchedEffect(permissionGranted) {
            if (permissionGranted) startRecording() else stopRecording()
        }
        DisposableEffect(Unit) {
            onDispose { stopRecording() }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Sound Meter",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
            )
            if (!permissionGranted) {
                Text(
                    text = "Microphone permission is needed to measure sound.",
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = {
                        hub.requestPermission(HubPermission.MICROPHONE) { granted ->
                            permissionGranted = granted
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Allow microphone")
                }
            } else {
                Text(
                    text = String.format("%.0f dBFS", currentDb),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    textAlign = TextAlign.Center,
                )
                LinearProgressIndicator(
                    progress = { SoundMeterEngine.meterFill(currentDb) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Peak: ${String.format("%.0f dBFS", peakDb)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(gap / 2))
                Button(
                    onClick = { peakDb = currentDb },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Reset peak")
                }
            }
        }
    }
}
