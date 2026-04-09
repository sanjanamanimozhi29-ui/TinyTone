package com.example.tinytone

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView

class ExercisesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercises)

        findViewById<androidx.appcompat.widget.AppCompatImageButton>(R.id.btnBack)
            .setOnClickListener { finish() }

        // Soft Speaking
        findViewById<CardView>(R.id.cardSoft).setOnClickListener {
            openExercise("soft", "🔇", "Speak Softly", "Talk as quietly as you can!")
        }

        // Loud Speaking
        findViewById<CardView>(R.id.cardLoud).setOnClickListener {
            openExercise("loud", "📢", "Speak Loudly", "Talk as loud as you can!")
        }

        // Pitch Variation
        findViewById<CardView>(R.id.cardPitch).setOnClickListener {
            openExercise("pitch", "🎵", "Pitch Variation", "Go from low to high voice!")
        }
    }

    private fun openExercise(type: String, emoji: String, title: String, instruction: String) {
        val intent = Intent(this, ExerciseDetailActivity::class.java).apply {
            putExtra("TYPE", type)
            putExtra("EMOJI", emoji)
            putExtra("TITLE", title)
            putExtra("INSTRUCTION", instruction)
        }
        startActivity(intent)
    }
}