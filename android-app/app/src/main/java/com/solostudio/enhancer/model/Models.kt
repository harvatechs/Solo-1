package com.solostudio.enhancer.model

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

enum class EnhancementVariant(val assetName: String, val label: String, val subtitle: String) {
    DIRECT(
        assetName = "solo-1-direct.tflite",
        label = "Direct",
        subtitle = "Pure vocal isolation. Strips fan hum, clicks, and room echo."
    ),
    ORGANIC(
        assetName = "solo-1-organic.tflite",
        label = "Organic",
        subtitle = "Preserves natural room air, breath detail, and acoustic warmth."
    )
}

enum class MasteringProfile(val label: String, val targetLufs: Float?, val description: String) {
    INTIMATE("Intimate -16", -16.0f, "Close-mic spoken word, podcasts, and narrative voice."),
    PRESENCE("Presence -14", -14.0f, "High-presence streaming target for mobile & video."),
    CINEMA("Cinema -23", -23.0f, "Broadcast & film dialogue standard (EBU R128)."),
    CUSTOM("Custom", -16.0f, "User-defined LUFS target and true-peak ceiling."),
    DISABLED("Bypass", null, "Pass-through enhancement without LUFS gain.")
}

enum class ChannelMode(val label: String) {
    MONO("Mono Sum"),
    PRESERVE("Preserve Stereo")
}

enum class NavDestination(val label: String) {
    STUDIO("Studio"),
    PRESETS("Presets"),
    BATCH("Batch"),
    BRAND("Brand")
}

data class BrandConfig(
    val brandName: String = "Solo Studio",
    val tagline: String = "Full-Band Edge Speech Enhancement",
    val monogram: String = "Solo",
    val seedColorHex: String = "#4E3FE0",
    val themeMode: String = "light",
    val useDynamicColor: Boolean = false,
    val supportUrl: String = "https://asimovsuperintelligence.ai/docs/solo-1",
    val showModelBadge: Boolean = true,
    val modelLabel: String = "Solo-1 48kHz TFLite"
)

data class EnhancementParams(
    val variant: EnhancementVariant = EnhancementVariant.DIRECT,
    val profile: MasteringProfile = MasteringProfile.INTIMATE,
    val customLufs: Float = -16.0f,
    val truePeakDbfs: Float = -1.0f,
    val channelMode: ChannelMode = ChannelMode.MONO,
    val balanceChannelsLufs: Boolean = false
)

data class ProcessingProgress(
    val active: Boolean = false,
    val filename: String = "",
    val stage: String = "",
    val fraction: Float = 0f,
    val elapsedSec: Float = 0f
)

data class AudioSession(
    val id: String,
    val filename: String,
    val createdAtMs: Long,
    val variant: EnhancementVariant,
    val profile: MasteringProfile,
    val channelMode: ChannelMode,
    val durationSec: Float,
    val inputSampleRate: Int,
    val outputChannels: Int,
    val inputLufs: Float,
    val outputLufs: Float,
    val inputTruePeakDbfs: Float,
    val outputTruePeakDbfs: Float,
    val realtimeFactor: Float,
    val inputPeaks: List<Float>,
    val outputPeaks: List<Float>,
    val originalPath: String,
    val enhancedPath: String,
    val active: Boolean = true
)

data class BatchQueueItem(
    val id: String,
    val filename: String,
    val uriString: String,
    val status: BatchStatus = BatchStatus.QUEUED,
    val error: String? = null,
    val session: AudioSession? = null
)

enum class BatchStatus {
    QUEUED, PROCESSING, DONE, ERROR
}
