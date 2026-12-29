
package com.tariq.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var statusText: TextView

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions: Map<String, Boolean> ->

            val audioGranted =
                permissions[Manifest.permission.RECORD_AUDIO] == true

            if (audioGranted) {
                startJarvis()
            } else {
                statusText.text = "Microphone permission required"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
        }

        statusText = TextView(this).apply {
            text = "Jarvis AI is ready"
            textSize = 22f
        }

        val startButton = Button(this).apply {
            text = "Start Hey Jarvis"
            setOnClickListener {
                checkPermissions()
            }
        }

        layout.addView(statusText)
        layout.addView(startButton)

        setContentView(layout)
    }

    private fun checkPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO
        )

        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(
                this, it
            ) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startJarvis()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startJarvis() {
        val intent = Intent(this, WakeWordService::class.java)

        try {
            ContextCompat.startForegroundService(this, intent)
            statusText.text = "Jarvis is starting..."
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Could not start Jarvis: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
