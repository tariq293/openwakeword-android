
package com.tariq.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import com.openwakeword.OpenWakeWord
import java.util.Locale

class WakeWordService : Service() {

    private var detector: OpenWakeWord? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    private val handler = Handler(Looper.getMainLooper())

    private var ttsReady = false
    private var pendingAnswer: String? = null

    companion object {
        private const val CHANNEL_ID = "jarvis_wake_channel"
        private const val NOTIFICATION_ID = 101
        private const val TAG = "JarvisService"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("en", "IN"))
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED

                if (ttsReady) {
                    pendingAnswer?.let {
                        pendingAnswer = null
                        speakAnswer(it)
                    }
                }
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        try {
            val notification = buildNotification(
                "Jarvis is listening for Hey Jarvis..."
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            startWakeWord()

        } catch (e: Exception) {
            Log.e(TAG, "Service start failed", e)
            stopSelf()
        }

        return START_STICKY
    }

    private fun startWakeWord() {
        if (detector == null) {
            detector = OpenWakeWord.Builder(this)
                .setModel(OpenWakeWord.BuiltInModel.HEY_JARVIS)
                .setThreshold(0.5f)
                .build()
        }

        detector?.start {
            handler.post {
                Log.d(TAG, "Hey Jarvis detected!")

                detector?.stop()

                updateNotification(
                    "Hey Jarvis detected! Speak your command..."
                )

                startCommandListening()
            }
        }
    }

    private fun startCommandListening() {

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Speech recognition unavailable")
            resumeWakeWord()
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    updateNotification("I'm listening. Speak now...")
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    updateNotification("Thinking... Jarvis AI is working")
                }

                override fun onError(error: Int) {
                    Log.e(TAG, "Speech error: $error")
                    updateNotification("Didn't catch that. Say Hey Jarvis again.")
                    resumeWakeWord()
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val command = matches?.firstOrNull()

                    if (command.isNullOrBlank()) {
                        updateNotification("No command detected. Try again.")
                        resumeWakeWord()
                        return
                    }

                    updateNotification("You said: $command")

                    AiClient.ask(applicationContext, command) { answer ->
                        handler.post {
                            Log.d(TAG, "AI answer: $answer")
                            speakAnswer(answer)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }

        speechRecognizer?.startListening(intent)
    }

    private fun speakAnswer(answer: String) {
        updateNotification("Jarvis: $answer")

        if (!ttsReady) {
            pendingAnswer = answer
            return
        }

        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    handler.post {
                        resumeWakeWord()
                    }
                }

                override fun onError(utteranceId: String?) {
                    handler.post {
                        resumeWakeWord()
                    }
                }
            }
        )

        val result = tts?.speak(
            answer,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "jarvis_reply"
        )

        if (result == TextToSpeech.ERROR) {
            resumeWakeWord()
        }
    }

    private fun resumeWakeWord() {
        speechRecognizer?.destroy()
        speechRecognizer = null

        handler.postDelayed({
            try {
                updateNotification("Jarvis is listening for Hey Jarvis...")
                startWakeWord()
            } catch (e: Exception) {
                Log.e(TAG, "Wake word restart failed", e)
            }
        }, 2000)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Jarvis Wake Word",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis AI")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            buildNotification(message)
        )
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)

        detector?.stop()
        detector?.release()
        detector = null

        speechRecognizer?.destroy()
        speechRecognizer = null

        tts?.stop()
        tts?.shutdown()
        tts = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
