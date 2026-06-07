package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.*
import com.example.network.*
import com.squareup.moshi.JsonAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DawViewModel(application: Application) : AndroidViewModel(application) {

    val audioRecorder = AudioRecorderManager(application)

    // --- DAW General States ---
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _bpm = MutableStateFlow(128)
    val bpm: StateFlow<Int> = _bpm.asStateFlow()

    private val _playTimeSec = MutableStateFlow(0f)
    val playTimeSec: StateFlow<Float> = _playTimeSec.asStateFlow()

    private val _currentBar = MutableStateFlow("1.1.00")
    val currentBar: StateFlow<String> = _currentBar.asStateFlow()

    // --- Multi-track Volume/Mute/Solo States ---
    val trackVocalVol = MutableStateFlow(0.8f)
    val trackVocalMuted = MutableStateFlow(false)
    val trackVocalSolo = MutableStateFlow(false)

    val trackBeatVol = MutableStateFlow(0.7f)
    val trackBeatMuted = MutableStateFlow(false)
    val trackBeatSolo = MutableStateFlow(false)

    val trackBackingVol = MutableStateFlow(0.5f)
    val trackBackingMuted = MutableStateFlow(false)
    val trackBackingSolo = MutableStateFlow(false)

    // --- Dynamic Effects Configuration Flow ---
    private val _autotune = MutableStateFlow(AutoTuneConfig())
    val autotune: StateFlow<AutoTuneConfig> = _autotune.asStateFlow()

    private val _reverb = MutableStateFlow(ReverbConfig())
    val reverb: StateFlow<ReverbConfig> = _reverb.asStateFlow()

    private val _delay = MutableStateFlow(DelayConfig())
    val delay: StateFlow<DelayConfig> = _delay.asStateFlow()

    private val _compressor = MutableStateFlow(CompressorConfig())
    val compressor: StateFlow<CompressorConfig> = _compressor.asStateFlow()

    // --- AI Natacha Assistant States ---
    private val _promptInput = MutableStateFlow("")
    val promptInput: StateFlow<String> = _promptInput.asStateFlow()

    private val _isAiGenerating = MutableStateFlow(false)
    val isAiGenerating: StateFlow<Boolean> = _isAiGenerating.asStateFlow()

    private val _lastAiResponseRaw = MutableStateFlow("")
    val lastAiResponseRaw: StateFlow<String> = _lastAiResponseRaw.asStateFlow()

    private val _aiLogs = MutableStateFlow<List<String>>(
        listOf(
            "NATACHA v2.4 initialized.",
            "PCM buffer length: 256 samples [Low latency].",
            "DSP system ready.",
            "Mettez un casque audio pour un monitoring direct."
        )
    )
    val aiLogs: StateFlow<List<String>> = _aiLogs.asStateFlow()

    private val _showPresetJsonModal = MutableStateFlow(false)
    val showPresetJsonModal: StateFlow<Boolean> = _showPresetJsonModal.asStateFlow()

    // Active tracking list for waveform of other tracks
    private val _beatWaveform = MutableStateFlow(FloatArray(40) { 0f })
    val beatWaveform: StateFlow<FloatArray> = _beatWaveform.asStateFlow()

    private val _backingWaveform = MutableStateFlow(FloatArray(40) { 0f })
    val backingWaveform: StateFlow<FloatArray> = _backingWaveform.asStateFlow()

    init {
        // Run simulated scrolling instrumental waveforms on a loop
        viewModelScope.launch {
            var phase = 0f
            while (true) {
                if (_isPlaying.value || audioRecorder.isRecording.value) {
                    phase += 0.3f
                    _playTimeSec.value += 0.05f
                    updateTimingString(_playTimeSec.value)
                }

                val beatArr = FloatArray(40)
                val backArr = FloatArray(40)
                
                for (i in 0 until 40) {
                    // Beat synthetic transient spikes (Drums peaks)
                    val sampleIdx = (i + phase.toInt()) % 10
                    val beatPulse = if (sampleIdx == 0 || sampleIdx == 4) 0.9f else 0.15f
                    val variance = (Math.random() * 0.1).toFloat()
                    beatArr[i] = (beatPulse + variance) * trackBeatVol.value * (if (trackBeatMuted.value) 0f else 1f)

                    // Backing synth waves
                    backArr[i] = (kotlin.math.sin((i / 5f) + phase).toFloat() * 0.4f + 0.2f) * 
                                  trackBackingVol.value * (if (trackBackingMuted.value) 0f else 1f)
                }
                _beatWaveform.value = beatArr
                _backingWaveform.value = backArr
                delay(50)
            }
        }
    }

    private fun updateTimingString(totalSeconds: Float) {
        val totalMs = (totalSeconds * 1000).toLong()
        val bars = (totalMs / 2000) + 1
        val beats = ((totalMs % 2000) / 500) + 1
        val ticks = ((totalMs % 500) / 5)
        _currentBar.value = "$bars.$beats.${String.format("%02d", ticks)}"
    }

    fun setPrompt(text: String) {
        _promptInput.value = text
    }

    // Explicit DSP tuning hooks
    fun updateAutotune(config: AutoTuneConfig) { _autotune.value = config }
    fun updateReverb(config: ReverbConfig) { _reverb.value = config }
    fun updateDelay(config: DelayConfig) { _delay.value = config }
    fun updateCompressor(config: CompressorConfig) { _compressor.value = config }

    fun togglePlay() {
        if (_isPlaying.value) {
            _isPlaying.value = false
            if (audioRecorder.isRecording.value) {
                audioRecorder.stopRecording()
                audioRecorder.stopMock()
            }
        } else {
            _isPlaying.value = true
        }
    }

    fun toggleRecording() {
        if (audioRecorder.isRecording.value) {
            audioRecorder.stopRecording()
            audioRecorder.stopMock()
            _isPlaying.value = false
        } else {
            _isPlaying.value = false
            audioRecorder.startRecording()
        }
    }

    fun updateBpm(value: Int) {
        _bpm.value = value
    }

    fun addLog(msg: String) {
        _aiLogs.value = _aiLogs.value.takeLast(32) + ">> $msg"
    }

    fun toggleJsonModal() {
        _showPresetJsonModal.value = !_showPresetJsonModal.value
    }

    // Preset applicator from structured JSON representation
    fun applyPresetJson(jsonStr: String): Boolean {
        try {
            val cleanJson = extractJsonFromString(jsonStr)
            val adapter: JsonAdapter<NatachaPreset> = RetrofitClient.moshiParser.adapter(NatachaPreset::class.java)
            val preset = adapter.fromJson(cleanJson) ?: return false

            _autotune.value = preset.autotune
            _reverb.value = preset.reverb
            _delay.value = preset.delay
            _compressor.value = preset.compressor

            _lastAiResponseRaw.value = cleanJson
            addLog("PRESET APPLIQUÉ avec succès.")
            addLog("AutoTune: ${if(preset.autotune.enabled) "ON clef ${preset.autotune.key} (${preset.autotune.speed_ms}ms)" else "OFF"}")
            addLog("Reverb: ${if(preset.reverb.enabled) "ON size ${preset.reverb.room_size}" else "OFF"}")
            addLog("Delay: ${if(preset.delay.enabled) "ON feedback ${preset.delay.feedback}" else "OFF"}")
            addLog("Compressor: ${if(preset.compressor.enabled) "ON threshold ${preset.compressor.threshold_db}dB" else "OFF"}")
            
            preset.explanation?.let { addLog("Natacha: \"$it\"") }
            return true
        } catch (e: Exception) {
            addLog("Erreur parsing preset: ${e.message}")
            return false
        }
    }

    private fun extractJsonFromString(text: String): String {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start != -1 && end != -1 && end > start) {
            return text.substring(start, end + 1)
        }
        return text
    }

    // Native preset builder with local audio engineering presets when offline
    fun applyLocalPreset(type: String) {
        val preset = when (type.lowercase()) {
            "trap" -> NatachaPreset(
                autotune = AutoTuneConfig(enabled = true, key = "D", scale = "minor", speed_ms = 0.5f, humanize = 0.1f),
                reverb = ReverbConfig(enabled = true, room_size = 0.75f, damping = 0.4f, width = 0.9f, wet = 0.5f),
                delay = DelayConfig(enabled = true, time_ms = 250, feedback = 0.4f, ping_pong = true, wet = 0.35f),
                compressor = CompressorConfig(enabled = true, threshold_db = -18.0f, ratio = 4.0f, attack_ms = 10f, release_ms = 150f),
                explanation = "Vocal ultra-corrigé métallique Trap avec feedback stéréo compressé."
            )
            "studio" -> NatachaPreset(
                autotune = AutoTuneConfig(enabled = true, key = "A", scale = "major", speed_ms = 35.0f, humanize = 0.8f),
                reverb = ReverbConfig(enabled = true, room_size = 0.4f, damping = 0.15f, width = 0.5f, wet = 0.25f),
                delay = DelayConfig(enabled = false),
                compressor = CompressorConfig(enabled = true, threshold_db = -24.0f, ratio = 3.5f, attack_ms = 25f, release_ms = 220f, makeup_gain_db = 6.0f),
                explanation = "Vocal chaud et intime de studio d'or. Retune speed transparente, compression active et reverb aérienne modérée."
            )
            "cathedrale" -> NatachaPreset(
                autotune = AutoTuneConfig(enabled = false),
                reverb = ReverbConfig(enabled = true, room_size = 0.95f, damping = 0.5f, width = 1.0f, wet = 0.75f),
                delay = DelayConfig(enabled = true, time_ms = 600, feedback = 0.65f, ping_pong = true, wet = 0.5f),
                compressor = CompressorConfig(enabled = true, threshold_db = -12.0f, ratio = 2.0f, attack_ms = 40f),
                explanation = "Acoustique de cathédrale gothique. Revers Feedback dense de 95%, Delay ping-pong long, compression douce."
            )
            "brut" -> NatachaPreset(
                autotune = AutoTuneConfig(enabled = false),
                reverb = ReverbConfig(enabled = false),
                delay = DelayConfig(enabled = false),
                compressor = CompressorConfig(enabled = false),
                explanation = "Bypass de l'ensemble du rack DSP. Signal d'entrée brut non altéré."
            )
            else -> return
        }
        val cleanJson = RetrofitClient.moshiParser.adapter(NatachaPreset::class.java).toJson(preset)
        applyPresetJson(cleanJson)
    }

    // Call the Gemini content solver
    fun queryNatachaAI() {
        val prompt = _promptInput.value.trim()
        if (prompt.isEmpty()) return

        _isAiGenerating.value = true
        addLog("NATACHA analyse la vibration : \"$prompt\"...")

        viewModelScope.launch {
            val key = BuildConfig.GEMINI_API_KEY
            if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                // FALLBACK MODE
                addLog("Avis: Clé API indisponible. Activation des algorithmes DSP locaux.")
                delay(1200) // Simuler réflexion pour sensation organique
                val success = when {
                    prompt.contains("trap", ignoreCase = true) || prompt.contains("robot", ignoreCase = true) || prompt.contains("corrig", ignoreCase = true) -> {
                        applyLocalPreset("trap")
                        true
                    }
                    prompt.contains("chaud", ignoreCase = true) || prompt.contains("studio", ignoreCase = true) || prompt.contains("vocal", ignoreCase = true) -> {
                        applyLocalPreset("studio")
                        true
                    }
                    prompt.contains("cathedrale", ignoreCase = true) || prompt.contains("spatial", ignoreCase = true) || prompt.contains("echo", ignoreCase = true) || prompt.contains("reverb", ignoreCase = true) -> {
                        applyLocalPreset("cathedrale")
                        true
                    }
                    else -> {
                        applyLocalPreset("studio")
                        addLog("Natacha: Requête libre non-standard. Application d'un Preset Studio Polyvalent.")
                        true
                    }
                }
                _isAiGenerating.value = false
                if (success) {
                    _promptInput.value = ""
                }
                return@launch
            }

            try {
                // Construct structured prompt forcing JSON response
                val systemInstruction = "Tu es NATACHA, ingénieure du son d'élite IA. " +
                        "Traduis la requête de l'utilisateur (vibe audio, envie de voix) en un preset JSON strict de Studio Mobile. " +
                        "Tu DOIS retourner UNIQUEMENT le JSON avec exactement ces clés (toutes requises, avec types exacts): " +
                        "\"command\" (valeur: \"APPLY_PRESET\"), " +
                        "\"autotune\" (clés: enabled (boolean), key (string: ex \"C\", \"D#\", \"Ab\"), scale (string: \"major\" ou \"minor\"), speed_ms (float 0.0-100.0), humanize (float 0.0-1.0)), " +
                        "\"reverb\" (clés: enabled (boolean), room_size (float 0.0-1.0), damping (float 0.0-1.0), width (float 0.0-1.0), wet (float 0.0-1.0)), " +
                        "\"delay\" (clés: enabled (boolean), time_ms (int 50-1000), feedback (float 0.0-0.95), ping_pong (boolean), wet (float 0.0-1.0)), " +
                        "\"compressor\" (clés: enabled (boolean), threshold_db (float -40.0 à 0.0), ratio (float 1.0 à 20.0), attack_ms (float 0.1-100.0), release_ms (float 10.0-1000.0), makeup_gain_db (float 0.0-12.0)), " +
                        "\"explanation\" (string: Ton explication d'expert audio de ce choix en une phrase en français).\n" +
                        "Exemple de retour: {\"command\":\"APPLY_PRESET\",\"autotune\":{\"enabled\":true,\"key\":\"F\",\"scale\":\"minor\",\"speed_ms\":0.5,\"humanize\":0.05},\"reverb\":{\"enabled\":true,\"room_size\":0.7,\"damping\":0.2,\"width\":0.9,\"wet\":0.5},\"delay\":{\"enabled\":true,\"time_ms\":320,\"feedback\":0.5,\"ping_pong\":true,\"wet\":0.3},\"compressor\":{\"enabled\":true,\"threshold_db\":-18.0,\"ratio\":4.0,\"attack_ms\":10.0,\"release_ms\":150.0,\"makeup_gain_db\":4.0},\"explanation\":\"Voix trap tranchante et cristalline en Fa mineur.\"}"

                val request = GenerateContentRequest(
                    contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                    generationConfig = GenerationConfig(responseMimeType = "application/json", temperature = 0.4f),
                    systemInstruction = Content(parts = listOf(Part(text = systemInstruction)))
                )

                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.service.generateContent(key, request)
                }

                val aiText = response.candidates?.getOrNull(0)?.content?.parts?.getOrNull(0)?.text ?: ""
                
                if (aiText.isNotEmpty()) {
                    val applied = applyPresetJson(aiText)
                    if (applied) {
                        _promptInput.value = ""
                    } else {
                        addLog("Échec de l'application de la réponse.")
                    }
                } else {
                    addLog("Natacha est restée silencieuse.")
                }

            } catch (e: Exception) {
                addLog("Erreur connexion : ${e.message}. Pivot local automatique.")
                applyLocalPreset("studio")
            } finally {
                _isAiGenerating.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopRecording()
        audioRecorder.stopMock()
    }
}
