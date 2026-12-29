
package com.tariq.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var statusText: TextView
    private lateinit var apiKeyInput: EditText

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            if (permissions[Manifest.permission.RECORD_AUDIO] == true) {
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

        val heading = TextView(this).apply {
            text = "Jarvis AI"
            textSize = 28f
        }

        apiKeyInput = EditText(this).apply {
            hint = "Enter your FreeModel API Key"
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val saveButton = Button(this).apply {
            text = "Save API Key"
            setOnClickListener {
                val key = apiKeyInput.text.toString().trim()

                if (key.isBlank()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Please enter your API key",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    try {
                        ApiKeyStore.save(this@MainActivity, key)
                        apiKeyInput.text.clear()
                        statusText.text = "API Key saved securely"
                        Toast.makeText(
                            this@MainActivity,
                            "API Key saved!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        statusText.text = "Could not save API key"
                    }
                }
            }
        }

        statusText = TextView(this).apply {
            text = if (ApiKeyStore.get(this@MainActivity) != null) {
                "API Key is saved"
            } else {
                "API Key not saved yet"
            }
            textSize = 16f
        }

        val startButton = Button(this).apply {
            text = "Start Hey Jarvis"
            setOnClickListener {
                checkPermissions()
            }
        }

        layout.addView(heading)
        layout.addView(apiKeyInput)
        layout.addView(saveButton)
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
