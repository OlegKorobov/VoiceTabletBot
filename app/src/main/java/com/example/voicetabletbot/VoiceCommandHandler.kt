package com.example.voicetabletbot

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.util.Log

class VoiceCommandHandler(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var flashlightOn = false

    fun handle(text: String) {
        val lower = text.lowercase().trim()
        Log.d("VoiceBot", "Обработка: $lower")

        when {
            lower.contains("ютуб") || lower.contains("youtube") -> openApp("com.google.android.youtube")
            lower.contains("браузер") || lower.contains("chrome") -> openApp("com.android.chrome")
            lower.contains("камера") -> openApp("com.android.camera2")
            lower.contains("настройки") -> context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            lower.contains("звонок") || lower.contains("телефон") -> context.startActivity(Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            lower.contains("галерея") || lower.contains("фото") -> context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                type = "image/*"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })

            lower.contains("громче") || lower.contains("громкость вверх") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
            lower.contains("тише") || lower.contains("громкость вниз") -> {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            }

            lower.contains("домой") -> context.startActivity(Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            lower.contains("назад") -> {
                // Требует AccessibilityService, здесь заглушка
                Log.d("VoiceBot", "Назад")
            }
            lower.contains("заблокируй") || lower.contains("выключи экран") -> {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                @Suppress("DEPRECATION")
                powerManager.goToSleep(1000)
            }

            lower.contains("фонарик") && (lower.contains("вкл") || lower.contains("включи")) -> toggleFlashlight(true)
            lower.contains("фонарик") && (lower.contains("выкл") || lower.contains("выключи")) -> toggleFlashlight(false)

            lower.contains("стоп") || lower.contains("выключи бота") -> {
                context.stopService(Intent(context, VoiceService::class.java))
            }
        }
    }

    private fun openApp(packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            Log.d("VoiceBot", "Приложение не найдено: $packageName")
        }
    }

    private fun toggleFlashlight(on: Boolean) {
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
            cameraManager.setTorchMode(cameraId, on)
            flashlightOn = on
        } catch (e: Exception) {
            Log.e("VoiceBot", "Ошибка фонарика: ${e.message}")
        }
    }
}
