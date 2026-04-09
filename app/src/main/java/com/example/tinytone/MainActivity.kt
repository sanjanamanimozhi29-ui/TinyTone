package com.example.tinytone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.*

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    // UI
    private lateinit var tts: TextToSpeech
    private lateinit var waveformView: WaveformView
    private lateinit var btnListen: Button
    private lateinit var btnRecord: Button
    private lateinit var tvTargetWord: TextView
    private lateinit var tvScore: TextView

    // Database
    private lateinit var db: AppDatabase
    private lateinit var wordDao: WordDao
    private lateinit var badgeDao: BadgeDao

    // Speech Recognition
    private lateinit var speechRecognizer: SpeechRecognizer
    private var spokenText = ""

    // State
    private var isRecording = false
    private var stars = 0
    private var recordingStartTime = 0L
    private var currentTargetWord = ""
    private var lastAccuracy = 0
    private var consecutiveStars = 0
    private var sessionStars = 0
    private var totalWordsPracticed = 0
    private val amplitudeList = mutableListOf<Float>()
    private var audioRecord: AudioRecord? = null
    private var audioThread: Thread? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Bind views
        waveformView = findViewById(R.id.waveformView)
        btnListen    = findViewById(R.id.btnListen)
        btnRecord    = findViewById(R.id.btnRecord)
        tvTargetWord = findViewById(R.id.tvTargetWord)
        tvScore      = findViewById(R.id.tvScore)

        // TTS
        tts = TextToSpeech(this, this)

        // Load saved data
        val prefs = getSharedPreferences("TinyTone", MODE_PRIVATE)
        stars               = prefs.getInt("total_stars", 0)
        totalWordsPracticed = prefs.getInt("total_words", 0)
        consecutiveStars    = prefs.getInt("consecutive_stars", 0)
        tvScore.text = "Stars: ⭐ $stars"

        // Init database
        db       = AppDatabase.getDatabase(this)
        wordDao  = db.wordDao()
        badgeDao = db.badgeDao()

        // Seed data and load first word
        lifecycleScope.launch {
            if (wordDao.getWordCount() == 0) seedDatabase()
            BadgeManager.checkAndAward(
                badgeDao, stars, consecutiveStars,
                lastAccuracy, totalWordsPracticed, sessionStars
            )
            setRandomWord()
        }

        // Setup speech recognizer
        setupSpeechRecognizer()

        // Button listeners
        btnListen.setOnClickListener {
            tts.speak(currentTargetWord, TextToSpeech.QUEUE_FLUSH, null, "")
        }

        btnRecord.setOnClickListener {
            if (!isRecording) {
                if (checkPermission()) startAudioFlow()
            } else {
                stopRecording()
            }
        }
    }

    private fun setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                spokenText = matches?.firstOrNull() ?: ""
                // Process result here — mic is now free
                processResult()
            }
            override fun onError(error: Int) {
                spokenText = ""
                processResult()
            }
            override fun onReadyForSpeech(params: Bundle?)         {}
            override fun onBeginningOfSpeech()                     {}
            override fun onRmsChanged(rmsdB: Float)                {}
            override fun onBufferReceived(buffer: ByteArray?)      {}
            override fun onEndOfSpeech()                           {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?)  {}
        })
    }

    private fun startSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer.startListening(intent)
    }

    private suspend fun seedDatabase() {
        val words = listOf(
            "APPLE", "BANANA", "CHERRY", "DRAGON", "EAGLE",
            "FROG", "GRAPES", "HAPPY", "HELLO", "ORANGE",
            "SUN", "MOON", "STAR", "TREE", "BIRD"
        ).map { WordEntity(word = it) }
        wordDao.insertAll(words)
    }

    private fun setRandomWord() {
        lifecycleScope.launch {
            val word = wordDao.getRandomWord()
            runOnUiThread {
                currentTargetWord = word?.word ?: "HELLO"
                tvTargetWord.text = currentTargetWord
                waveformView.clear()
            }
        }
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

    private fun startAudioFlow() {
        amplitudeList.clear()
        spokenText = ""
        recordingStartTime = System.currentTimeMillis()
        isRecording = true
        btnRecord.text = "STOP ⏹"
        btnRecord.setBackgroundColor(android.graphics.Color.RED)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) return

        val sampleRate = 16000
        val bufferSize = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )

        // Use VOICE_RECOGNITION source — optimised for speech
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, sampleRate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize
        )
        audioRecord!!.startRecording()

        audioThread = Thread {
            val buffer = ShortArray(bufferSize)
            while (isRecording) {
                val read = audioRecord!!.read(buffer, 0, bufferSize)
                if (read > 0) {
                    var sum = 0.0
                    for (i in 0 until read) sum += (buffer[i] * buffer[i]).toDouble()
                    val amp = Math.sqrt(sum / read).toFloat()
                    amplitudeList.add(amp)
                    runOnUiThread { waveformView.addAmplitude(amp) }
                }
            }
            audioRecord!!.stop()
            audioRecord!!.release()
            audioRecord = null
            // Start speech recognition AFTER AudioRecord releases the mic
            runOnUiThread { startSpeechRecognition() }
        }
        audioThread!!.start()
    }

    private fun stopRecording() {
        isRecording = false
        btnRecord.text = "SPEAK 🎤"
        btnRecord.setBackgroundColor(android.graphics.Color.parseColor("#FF7043"))
        // audioThread will release mic then trigger startSpeechRecognition()
    }

    private fun processResult() {
        val duration = System.currentTimeMillis() - recordingStartTime
        val result = VoiceAnalyzer.analyze(
            amplitudeList, emptyList(), duration, currentTargetWord, spokenText
        )

        lastAccuracy = result.accuracyPercent
        totalWordsPracticed++
        if (!result.starEarned) consecutiveStars = 0

        ResultDialog(this, result) {
            if (result.starEarned) awardStar()
            else saveProgress()
            setRandomWord()
        }.show()
    }

    private fun awardStar() {
        stars++
        consecutiveStars++
        sessionStars++
        tvScore.text = "Stars: ⭐ $stars"
        saveProgress()

        lifecycleScope.launch {
            BadgeManager.checkAndAward(
                badgeDao, stars, consecutiveStars,
                lastAccuracy, totalWordsPracticed, sessionStars
            )
        }
    }

    private fun saveProgress() {
        val prefs = getSharedPreferences("TinyTone", MODE_PRIVATE)
        prefs.edit()
            .putInt("total_stars", stars)
            .putInt("total_words", totalWordsPracticed)
            .putInt("consecutive_stars", consecutiveStars)
            .apply()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts.language = Locale.US
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        if (::speechRecognizer.isInitialized) speechRecognizer.destroy()
        super.onDestroy()
    }
}