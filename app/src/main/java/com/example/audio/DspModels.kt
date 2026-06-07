package com.example.audio

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AutoTuneConfig(
    val enabled: Boolean = true,
    val key: String = "C",
    val scale: String = "major", // "major" or "minor"
    val speed_ms: Float = 20.0f, // 0ms (robotic/Tp-pain) to 100ms (transparent)
    val humanize: Float = 0.5f // 0.0 to 1.0
)

@JsonClass(generateAdapter = true)
data class ReverbConfig(
    val enabled: Boolean = false,
    val room_size: Float = 0.5f, // 0.0 to 1.0 (Feedback path depth)
    val damping: Float = 0.3f, // 0.0 to 1.0 (HF absorption)
    val width: Float = 0.8f, // 0.0 to 1.0 (Stereo spread)
    val wet: Float = 0.4f // 0.0 to 1.0
)

@JsonClass(generateAdapter = true)
data class DelayConfig(
    val enabled: Boolean = false,
    val time_ms: Int = 300, // 50 to 1000 ms
    val feedback: Float = 0.4f, // 0.0 to 0.95 (Regeneration)
    val ping_pong: Boolean = true,
    val wet: Float = 0.3f
)

@JsonClass(generateAdapter = true)
data class CompressorConfig(
    val enabled: Boolean = true,
    val threshold_db: Float = -15.0f, // -40.0 to 0.0 dB
    val ratio: Float = 3.0f, // 1.0 to 20.0 (limiter)
    val attack_ms: Float = 15.0f, // 0.1 to 100 ms
    val release_ms: Float = 150.0f, // 10 to 1000 ms
    val makeup_gain_db: Float = 3.0f // 0.0 to 12.0 dB
)

@JsonClass(generateAdapter = true)
data class NatachaPreset(
    val command: String = "APPLY_PRESET",
    val autotune: AutoTuneConfig = AutoTuneConfig(),
    val reverb: ReverbConfig = ReverbConfig(),
    val delay: DelayConfig = DelayConfig(),
    val compressor: CompressorConfig = CompressorConfig(),
    val explanation: String? = null // AI engineer comment
)
