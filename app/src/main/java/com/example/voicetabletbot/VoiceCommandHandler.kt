package com.example.voicetabletbot

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.provider.AlarmClock
import android.provider.ContactsContract

class VoiceCommandHandler(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun handle(text: String) {
        val normalized = normalizeCommandPhrase(text)
        Log.d("VoiceBot", "Обработка: $normalized")

        val customCommand = UserAppCommandStore.load(context)
            .sortedByDescending { it.phrase.length }
            .firstOrNull { normalized.contains(normalizeCommandPhrase(it.phrase)) }
        if (customCommand != null) {
            openApp(customCommand.packageName)
            return
        }

        val command = VoiceCommandCatalog.allCommands
            .sortedByDescending { it.phrase.length }
            .firstOrNull { normalized.contains(it.phrase) }

        when (command?.action) {
            VoiceAction.YOUTUBE -> openApp("com.google.android.youtube")
            VoiceAction.BROWSER -> openApp("com.android.chrome", "com.android.browser")
            VoiceAction.CAMERA -> {
                if (!openApp("com.android.camera2", "com.google.android.GoogleCamera")) {
                    launchIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
                }
            }
            VoiceAction.SETTINGS -> launchIntent(Intent(Settings.ACTION_SETTINGS))
            VoiceAction.PHONE -> launchIntent(Intent(Intent.ACTION_DIAL))
            VoiceAction.GALLERY -> launchIntent(Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" })
            VoiceAction.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            VoiceAction.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            VoiceAction.HOME -> launchIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            VoiceAction.BACK -> Log.d("VoiceBot", "Для команды «назад» требуется AccessibilityService")
            VoiceAction.LOCK -> lockScreen()
            VoiceAction.FLASHLIGHT_ON -> toggleFlashlight(true)
            VoiceAction.FLASHLIGHT_OFF -> toggleFlashlight(false)
            VoiceAction.MAPS -> launchCategory(Intent.CATEGORY_APP_MAPS)
            VoiceAction.CALENDAR -> launchCategory(Intent.CATEGORY_APP_CALENDAR)
            VoiceAction.CALCULATOR -> openApp("com.google.android.calculator", "com.android.calculator2")
            VoiceAction.MUSIC -> launchCategory(Intent.CATEGORY_APP_MUSIC)
            VoiceAction.MESSAGES -> launchCategory(Intent.CATEGORY_APP_MESSAGING)
            VoiceAction.CONTACTS -> launchIntent(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
            VoiceAction.ALARMS -> launchIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            VoiceAction.STOP -> context.stopService(Intent(context, VoiceService::class.java))
            null -> {
                Log.d("VoiceBot", "Команда не найдена: $normalized")
            }
        }
    }

    private fun adjustVolume(direction: Int) {
        repeat(2) {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
        }
    }

    private fun openApp(vararg packageNames: String): Boolean {
        val intent = packageNames.firstNotNullOfOrNull {
            context.packageManager.getLaunchIntentForPackage(it)
        }
        return if (intent != null) {
            launchIntent(intent)
        } else {
            Log.d("VoiceBot", "Приложение не найдено: ${packageNames.joinToString()}")
            false
        }
    }

    private fun launchCategory(category: String) {
        launchIntent(Intent(Intent.ACTION_MAIN).addCategory(category))
    }

    private fun launchIntent(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: android.content.ActivityNotFoundException) {
            Log.e("VoiceBot", "Не найдено приложение для команды", e)
            false
        }
    }

    private fun lockScreen() {
        Log.w("VoiceBot", "Блокировка экрана требует прав администратора устройства")
    }

    private fun toggleFlashlight(on: Boolean) {
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
            cameraManager.setTorchMode(cameraId, on)
        } catch (e: Exception) {
            Log.e("VoiceBot", "Ошибка фонарика: ${e.message}")
        }
    }
}
