package com.example.tinytone

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MenuActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        // Load and show stars
        val prefs = getSharedPreferences("TinyTone", MODE_PRIVATE)
        val stars = prefs.getInt("total_stars", 0)
        findViewById<TextView>(R.id.tvMenuStars).text = "⭐ $stars Stars"

        // Word Practice
        findViewById<LinearLayout>(R.id.cardPractice).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }

        // Badges
        findViewById<LinearLayout>(R.id.cardBadges).setOnClickListener {
            val intent = Intent(this, ProgressActivity::class.java)
            intent.putExtra("TAB", "badges")
            startActivity(intent)
        }

        // Progress
        findViewById<LinearLayout>(R.id.cardProgress).setOnClickListener {
            val intent = Intent(this, ProgressActivity::class.java)
            intent.putExtra("TAB", "progress")
            startActivity(intent)
        }

        // Exercises
        findViewById<LinearLayout>(R.id.cardSettings).setOnClickListener {
            startActivity(Intent(this, ExercisesActivity::class.java))
        }
    }

    // Refresh stars when coming back from practice
    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("TinyTone", MODE_PRIVATE)
        val stars = prefs.getInt("total_stars", 0)
        findViewById<TextView>(R.id.tvMenuStars).text = "⭐ $stars Stars"
    }
}