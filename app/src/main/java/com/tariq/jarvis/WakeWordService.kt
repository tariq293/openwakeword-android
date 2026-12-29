
package com.tariq.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import com.openwakeword.OpenWakeWord

class WakeWordService : Service() {

    private var detector: OpenWakeWord? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private const val CHANNEL_ID = "jarvis_wake_channel"
        private const val NOTIFICATION_ID = 101
        private const val TAG = "JarvisService"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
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

                updateNotification(
                    "Hey Jarvis detected! Speak your command..."
                )

                detector?.stop()
                startCommandListening()
            }
        }
    }

    private fun startCommandListening() {

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("Speech recognition is unavailable")
            resumeWakeWord()
            return
        }

        speechRecognizer?.destroy()

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: android.os.Bundle?) {
                    updateNotification("I'm listening. Speak now...")
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    updateNotification("Processing your command...")
                }

                override fun onError(error: Int) {
                    Log.e(TAG, "Speech error: $error")
                    updateNotification("Didn't catch that. Say Hey Jarvis again.")
                    resumeWakeWord()
                }

                override fun onResults(results: android.os.Bundle?) {
                    val matches = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val command = matches?.firstOrNull()

                    if (!command.isNullOrBlank()) {
                        Log.d(TAG, "Command: $command")
                        updateNotification("You said: $command")
                    } else {
                        updateNotification("No command detected. Try again.")
                    }

                    resumeWakeWord()
                }

                override fun onPartialResults(
                    partialResults: android.os.Bundle?
                ) {}

                override fun onEvent(
                    eventType: Int,
                    params: android.os.Bundle?
                ) {}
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

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
