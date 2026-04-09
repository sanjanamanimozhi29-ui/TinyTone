package com.example.tinytone

object VoiceAnalyzer {

    data class VoiceResult(
        val averageAmplitude: Float,
        val maxAmplitude: Float,
        val durationMs: Long,
        val spokenText: String,
        val accuracyPercent: Int,
        val starEarned: Boolean,
        val volumeLabel: String,
        val pitchLabel: String
    )

    fun analyze(
        amplitudes: List<Float>,
        pitchSamples: List<Float>,
        durationMs: Long,
        targetWord: String,
        spokenText: String
    ): VoiceResult {

        val avg = if (amplitudes.isEmpty()) 0f else amplitudes.average().toFloat()
        val max = amplitudes.maxOrNull() ?: 0f

        // Accuracy based on speech recognizer result
        val accuracy = when {
            spokenText.isBlank() -> 0
            avg < 30f -> 0  // Genuine silence — no speech detected
            else -> (PronunciationHelper.similarityScore(
                targetWord, spokenText
            ) * 100).toInt()
        }

        val starEarned = accuracy >= 75 && durationMs >= 800

        val volumeLabel = when {
            avg < 30f   -> "Too Quiet 🔇"
            avg > 3000f -> "Too Loud 📢"
            else        -> "Good Volume 👍"
        }

        val avgPitch = pitchSamples.filter { it > 0 }.let {
            if (it.isEmpty()) -1f else it.average().toFloat()
        }
        val pitchLabel = when {
            avgPitch < 0    -> "Not Detected"
            avgPitch < 200f -> "Low 🎵"
            avgPitch < 400f -> "Medium 🎶"
            else            -> "High 🎼"
        }

        return VoiceResult(
            averageAmplitude = avg,
            maxAmplitude = max,
            durationMs = durationMs,
            spokenText = if (spokenText.isBlank()) "Nothing heard" else spokenText,
            accuracyPercent = accuracy,
            starEarned = starEarned,
            volumeLabel = volumeLabel,
            pitchLabel = pitchLabel
        )
    }
}