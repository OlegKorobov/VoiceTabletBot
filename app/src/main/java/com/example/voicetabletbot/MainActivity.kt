package com.example.voicetabletbot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var addCommandButton: Button
    private lateinit var listCommandsButton: Button

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        if (audioGranted) {
            startVoiceService()
        } else {
            Toast.makeText(this, "Требуется разрешение на микрофон", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        startButton = findViewById(R.id.startButton)
        stopButton = findViewById(R.id.stopButton)
        addCommandButton = findViewById(R.id.addCommandButton)
        listCommandsButton = findViewById(R.id.listCommandsButton)

        startButton.setOnClickListener {
            checkPermissionsAndStart()
        }

        stopButton.setOnClickListener {
            stopService(Intent(this, VoiceService::class.java))
            statusText.text = "Статус: остановлен"
        }

        addCommandButton.setOnClickListener { showAddCommandDialog() }
        listCommandsButton.setOnClickListener { showCommandList() }
    }

    private fun showAddCommandDialog() {
        val input = EditText(this).apply {
            hint = "Например: открой мою почту"
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Новая команда")
            .setMessage("Введите фразу, которой будете запускать приложение.")
            .setView(input)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Выбрать приложение", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val phrase = normalizeCommandPhrase(input.text.toString())
                if (phrase.isBlank()) {
                    input.error = "Введите голосовую команду"
                    return@setOnClickListener
                }
                val isDuplicate = VoiceCommandCatalog.allCommands.any { it.phrase == phrase } ||
                    UserAppCommandStore.load(this).any {
                        normalizeCommandPhrase(it.phrase) == phrase
                    }
                if (isDuplicate) {
                    input.error = "Такая команда уже существует"
                    return@setOnClickListener
                }
                dialog.dismiss()
                showAppPicker(phrase)
            }
        }
        dialog.show()
    }

    private fun showAppPicker(phrase: String) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        if (apps.isEmpty()) {
            Toast.makeText(this, "Не найдены приложения для запуска", Toast.LENGTH_LONG).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Выберите приложение")
            .setItems(apps.map { it.second }.toTypedArray()) { _, index ->
                val (packageName, appName) = apps[index]
                if (UserAppCommandStore.save(this, phrase, packageName)) {
                    Toast.makeText(this, "Команда «$phrase» запускает $appName", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Не удалось сохранить команду", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showCommandList() {
        val builtInLines = VoiceCommandCatalog.allCommands.map { "• ${it.phrase} — ${it.action.title}" }
        val customLines = UserAppCommandStore.load(this).map { command ->
            val appName = try {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(command.packageName, 0)
                ).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                command.packageName
            }
            "• ${command.phrase} — открыть $appName (пользовательская)"
        }
        val content = TextView(this).apply {
            text = (builtInLines + customLines).joinToString("\n")
            textSize = 16f
            setTextIsSelectable(true)
            setPadding(24, 16, 24, 16)
        }
        val scrollView = ScrollView(this).apply {
            addView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        AlertDialog.Builder(this)
            .setTitle("Голосовые команды (${builtInLines.size + customLines.size})")
            .setView(scrollView)
            .setPositiveButton("Закрыть", null)
            .show()
    }

    private fun checkPermissionsAndStart() {
        val requiredPermissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startVoiceService()
        } else {
            requestPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startVoiceService() {
        val intent = Intent(this, VoiceService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        statusText.text = "Статус: слушаю..."
    }
}
