package com.example.tinytone

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class ResultDialog(
    context: Context,
    private val result: VoiceAnalyzer.VoiceResult,
    private val onNext: () -> Unit
) : Dialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_result)

        // Make dialog corners rounded
        window?.setBackgroundDrawableResource(android.R.color.transparent)

        val tvAccuracy     = findViewById<TextView>(R.id.tvAccuracyPercent)
        val accuracyBar    = findViewById<ProgressBar>(R.id.accuracyBar)
        val tvResultMsg    = findViewById<TextView>(R.id.tvResultMessage)
        val tvStarMsg      = findViewById<TextView>(R.id.tvStarMessage)
        val btnAnalysis    = findViewById<Button>(R.id.btnAnalysis)
        val analysisPanel  = findViewById<LinearLayout>(R.id.analysisPanel)
        val tvHeard        = findViewById<TextView>(R.id.tvHeard)
        val tvVolume       = findViewById<TextView>(R.id.tvVolume)
        val tvPitch        = findViewById<TextView>(R.id.tvPitch)
        val tvDuration     = findViewById<TextView>(R.id.tvDuration)
        val btnNext        = findViewById<Button>(R.id.btnNext)

        // Animate accuracy bar
        accuracyBar.progress = 0
        tvAccuracy.text = "0%"

        // Animate from 0 to actual accuracy
        val target = result.accuracyPercent
        val handler = android.os.Handler()
        var current = 0
        val runnable = object : Runnable {
            override fun run() {
                if (current <= target) {
                    accuracyBar.progress = current
                    tvAccuracy.text = "$current%"
                    // Color changes based on accuracy
                    accuracyBar.progressTintList = android.content.res.ColorStateList.valueOf(
                        when {
                            current >= 75 -> Color.parseColor("#4CAF50") // Green
                            current >= 50 -> Color.parseColor("#FFC107") // Yellow
                            else          -> Color.parseColor("#F44336") // Red
                        }
                    )
                    current++
                    handler.postDelayed(this, 15)
                }
            }
        }
        handler.post(runnable)

        // Result message
        tvResultMsg.text = "You're ${result.accuracyPercent}% correct!"

        // Star message
        if (result.starEarned) {
            tvStarMsg.text = "⭐ Star Earned!"
            tvStarMsg.setTextColor(Color.parseColor("#FBC02D"))
        } else {
            tvStarMsg.text = "💪 Keep Practicing!"
            tvStarMsg.setTextColor(Color.parseColor("#EF5350"))
        }

        // Analysis panel toggle
        btnAnalysis.setOnClickListener {
            if (analysisPanel.visibility == View.GONE) {
                analysisPanel.visibility = View.VISIBLE
                btnAnalysis.text = "🔼 Hide Analysis"
            } else {
                analysisPanel.visibility = View.GONE
                btnAnalysis.text = "🔍 See Analysis"
            }
        }

        // Fill analysis details
        tvHeard.text    = "🗣 Heard: \"${result.spokenText}\""
        tvVolume.text   = "🔊 Volume: ${result.volumeLabel}"
        tvPitch.text    = "🎵 Pitch: ${result.pitchLabel}"
        tvDuration.text = "⏱ Duration: ${"%.1f".format(result.durationMs / 1000.0)}s"

        // Next button
        btnNext.setOnClickListener {
            dismiss()
            onNext()
        }
    }
}