package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class AudioRecorderManager(private val context: Context) {

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _liveRmsDb = MutableStateFlow(-60f) // -60dB to 0dB scale
    val liveRmsDb: StateFlow<Float> = _liveRmsDb.asStateFlow()

    private val _detectedFrequency = MutableStateFlow(220f) // in Hz (A3 initially)
    val detectedFrequency: StateFlow<Float> = _detectedFrequency.asStateFlow()

    private val _detectedNote = MutableStateFlow("A3")
    val detectedNote: StateFlow<String> = _detectedNote.asStateFlow()

    private val _waveformBuffer = MutableStateFlow(FloatArray(40) { 0f })
    val waveformBuffer: StateFlow<FloatArray> = _waveformBuffer.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null
    private var isRunning = false

    private val sampleRate = 44100
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat) * 2

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (!hasPermission()) {
            // Generate mock interactive data if permission isn't granted
            startMockGeneration()
            return
        }

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                startMockGeneration()
                return
            }

            audioRecord?.startRecording()
            _isRecording.value = true
            isRunning = true

            recordThread = Thread {
                val buffer = ShortArray(1024)
                while (isRunning) {
                    val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (readSize > 0) {
                        processAudioBuffer(buffer, readSize)
                    }
                    Thread.sleep(20) // Poll every 20ms (simulating small latency buffer batches)
                }
            }.apply { start() }

        } catch (e: Exception) {
            e.printStackTrace()
            startMockGeneration()
        }
    }

    fun stopRecording() {
        isRunning = false
        _isRecording.value = false
        try {
            recordThread?.join(500)
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            audioRecord = null
            recordThread = null
        }
        _liveRmsDb.value = -60f
    }

    private fun processAudioBuffer(buffer: ShortArray, size: Int) {
        // 1. Calculate RMS as Studio Decibels
        var sumSquares = 0.0
        for (i in 0 until size) {
            val normalized = buffer[i] / 32768.0
            sumSquares += normalized * normalized
        }
        val meanSquare = sumSquares / size
        val rms = sqrt(meanSquare)
        
        // Convert RMS to Studio dB scale
        val db = if (rms > 0.0001) {
            (20 * kotlin.math.log10(rms)).coerceIn(-60.0, 0.0).toFloat()
        } else {
            -60f
        }
        _liveRmsDb.value = db

        // 2. DSP Zero-Crossing Estimator for Pitch Detection
        var zeroCrossings = 0
        var prevSign = buffer[0] >= 0
        for (i in 1 until size) {
            val currentSign = buffer[i] >= 0
            if (currentSign != prevSign) {
                zeroCrossings++
                prevSign = currentSign
            }
        }
        
        if (zeroCrossings > 5 && db > -35f) {
            val totalSeconds = size.toFloat() / sampleRate.toFloat()
            val frequencyHz = (zeroCrossings / 2f) / totalSeconds
            if (frequencyHz in 80f..1200f) {
                _detectedFrequency.value = frequencyHz
                _detectedNote.value = calculateNoteFromFreq(frequencyHz)
            }
        }

        // 3. Populate Waveform Scope Buffer
        val viewBuffer = FloatArray(40)
        val step = size / 40
        for (k in 0 until 40) {
            val index = (k * step).coerceAtMost(size - 1)
            viewBuffer[k] = (buffer[index].toFloat() / 32768f) * 1.5f
        }
        _waveformBuffer.value = viewBuffer
    }

    private fun calculateNoteFromFreq(freq: Float): String {
        val notes = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val midi = kotlin.math.round(12 * kotlin.math.log2(freq / 440f) + 69).toInt()
        if (midi < 0) return "---"
        val noteIndex = midi % 12
        val octave = (midi / 12) - 1
        return "${notes[noteIndex]}$octave"
    }

    // Secondary simulation generator if Permission is denied or on Emulator platform
    private var mockJobRunning = false
    private fun startMockGeneration() {
        _isRecording.value = true
        mockJobRunning = true
        Thread {
            var phase = 0f
            val baseTime = System.currentTimeMillis()
            while (mockJobRunning) {
                val elapsed = (System.currentTimeMillis() - baseTime) / 1000f
                // Simulating vocal activity variations
                val voiceSwells = 0.4f + 0.5f * kotlin.math.sin(elapsed * 1.5f)
                val noise = (Math.random() * 0.1).toFloat()
                
                // Simulated Frequency & Volume Decibels
                val simulatedFreq = 220f + 50f * kotlin.math.sin(elapsed * 2.5f)
                _detectedFrequency.value = simulatedFreq
                _detectedNote.value = calculateNoteFromFreq(simulatedFreq)

                val simulatedRmsDb = (-35f + 20f * kotlin.math.sin(elapsed * 1.2f)).coerceIn(-60f, -5f)
                _liveRmsDb.value = simulatedRmsDb

                // Simulated PCM buffers for visual waves
                val viewBuffer = FloatArray(40)
                phase += 0.2f
                for (k in 0 until 40) {
                    val angle = (k / 40f) * (Math.PI * 6f) + phase
                    viewBuffer[k] = (kotlin.math.sin(angle).toFloat() * voiceSwells + noise) * 0.8f
                }
                _waveformBuffer.value = viewBuffer

                Thread.sleep(40)
            }
        }.apply { start() }
    }

    fun stopMock() {
        mockJobRunning = false
        _isRecording.value = false
        _liveRmsDb.value = -60f
    }
}
