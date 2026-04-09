package com.example.tinytone

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class ExerciseDetailActivity : AppCompatActivity() {

    private lateinit var waveformView: WaveformView
    private lateinit var btnStartStop: Button
    private lateinit var tvStatus: TextView
    private lateinit var tvResult: TextView
    private lateinit var tvSentence: TextView

    private var isRecording = false
    private var exerciseType = "soft"
    private val amplitudeList = mutableListOf<Float>()
    private val pcmBuffer = mutableListOf<Short>()  // raw samples for pitch
    private var audioRecord: AudioRecord? = null

    // Sentences for each exercise type
    private val softSentences = listOf(
        "The tiny kitten sleeps softly",
        "Whisper a secret to a friend",
        "The baby is sleeping quietly",
        "Speak gently like the wind",
        "The mouse tiptoed silently"
    )

    private val loudSentences = listOf(
        "The lion roars loudly!",
        "Cheer for your team!",
        "Call out to your friend!",
        "Shout with all your might!",
        "The thunder booms loudly!"
    )

    private val pitchSentences = listOf(
        "Start low then go HIGH!",
        "The rocket goes up up UP!",
        "From the valley to the mountain!",
        "Begin slow then rise to the top!",
        "The bird flies higher and higher!"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise_detail)

        exerciseType = intent.getStringExtra("TYPE") ?: "soft"
        val emoji       = intent.getStringExtra("EMOJI") ?: "🔇"
        val title       = intent.getStringExtra("TITLE") ?: "Exercise"
        val instruction = intent.getStringExtra("INSTRUCTION") ?: ""

        waveformView = findViewById(R.id.exerciseWaveform)
        btnStartStop = findViewById(R.id.btnStartStop)
        tvStatus     = findViewById(R.id.tvStatus)
        tvResult     = findViewById(R.id.tvResult)
        tvSentence   = findViewById(R.id.tvSentence)

        findViewById<TextView>(R.id.tvExerciseEmoji).text   = emoji
        findViewById<TextView>(R.id.tvExerciseTitle).text   = title
        findViewById<TextView>(R.id.tvInstruction).text     = instruction

        // Show a random sentence for this exercise type
        showRandomSentence()

        btnStartStop.setOnClickListener {
            if (!isRecording) {
                if (checkPermission()) startRecording()
            } else {
                stopRecording()
            }
        }
    }

    private fun showRandomSentence() {
        val sentence = when (exerciseType) {
            "soft"  -> softSentences.random()
            "loud"  -> loudSentences.random()
            "pitch" -> pitchSentences.random()
            else    -> "Say something!"
        }
        tvSentence.text = "\"$sentence\""
    }

    private fun checkPermission(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.RECORD_AUDIO), 100
            )
            return false
        }
        return true
    }

    private fun startRecording() {
        amplitudeList.clear()
        pcmBuffer.clear()
        isRecording = true
        btnStartStop.text = "STOP ⏹"
        btnStartStop.setBackgroundColor(android.graphics.Color.RED)
        tvStatus.text = "🎤 Listening..."
        tvResult.text = ""
        waveformView.clear()

        val sampleRate = 16000
        val bufSize = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) return

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, sampleRate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize
        )
        audioRecord!!.startRecording()

        Thread {
            val buffer = ShortArray(bufSize)
            while (isRecording) {
                val read = audioRecord!!.read(buffer, 0, bufSize)
                if (read > 0) {
                    var sum = 0.0
                    for (i in 0 until read) {
                        sum += (buffer[i] * buffer[i]).toDouble()
                        pcmBuffer.add(buffer[i])
                    }
                    val amp = Math.sqrt(sum / read).toFloat()
                    amplitudeList.add(amp)
                    runOnUiThread { waveformView.addAmplitude(amp) }
                }
            }
            audioRecord!!.stop()
            audioRecord!!.release()
            audioRecord = null
        }.start()
    }

    private fun stopRecording() {
        isRecording = false
        btnStartStop.text = "START 🎤"
        btnStartStop.setBackgroundColor(android.graphics.Color.parseColor("#4CAF50"))
        tvStatus.text = "Analysing..."

        // Wait for audioRecord thread to finish releasing mic
        Thread {
            while (audioRecord != null) Thread.sleep(50)
            runOnUiThread {
                val avg = if (amplitudeList.isEmpty()) 0f else amplitudeList.average().toFloat()
                evaluateExercise(avg)
                showRandomSentence()
            }
        }.start()
    }

    private fun evaluateExercise(avgAmplitude: Float) {
        val passed: Boolean
        val message: String

        when (exerciseType) {
            "soft" -> {
                passed = avgAmplitude in 20f..400f
                message = when {
                    avgAmplitude < 20f  -> "❌ Too quiet! Try speaking a little!"
                    passed              -> "✅ Great! You spoke softly! 🌟"
                    else                -> "❌ Too loud! Try speaking more softly!"
                }
            }
            "loud" -> {
                passed = avgAmplitude > 400f
                message = if (passed)
                    "✅ Amazing! Great loud voice! 🌟"
                else
                    "❌ Louder! Use your big voice!"
            }
            "pitch" -> {
                // Zero-crossing rate: counts sign changes per second — higher = higher pitch
                val sampleRate = 16000
                val samples = pcmBuffer
                var crossings = 0
                for (i in 1 until samples.size) {
                    if ((samples[i - 1] >= 0) != (samples[i] >= 0)) crossings++
                }
                val durationSec = samples.size.toFloat() / sampleRate
                val zcr = if (durationSec > 0) crossings / durationSec else 0f

                // ZCR for voiced speech: ~50–300 crossings/sec
                // Pitch variation: compare first-half ZCR vs second-half ZCR
                val half = samples.size / 2
                var zcr1 = 0; var zcr2 = 0
                for (i in 1 until half) if ((samples[i-1] >= 0) != (samples[i] >= 0)) zcr1++
                for (i in half + 1 until samples.size) if ((samples[i-1] >= 0) != (samples[i] >= 0)) zcr2++

                val variation = Math.abs(zcr2 - zcr1).toFloat() / (half.toFloat() / sampleRate)
                passed = variation > 30f && avgAmplitude > 30f
                message = if (passed)
                    "✅ Great pitch variation! 🎵🌟"
                else
                    "❌ Try going from a low to a high voice!"
            }
            else -> { passed = false; message = "Try again!" }
        }

        tvStatus.text = if (passed) "Well Done! 🎉" else "Try Again! 💪"
        tvResult.text = message
        tvResult.setTextColor(
            if (passed) android.graphics.Color.parseColor("#4CAF50")
            else android.graphics.Color.parseColor("#F44336")
        )
    }
}