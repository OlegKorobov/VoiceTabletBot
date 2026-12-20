package com.example.voicetabletbot

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class UserAppCommand(val phrase: String, val packageName: String)

fun normalizeCommandPhrase(phrase: String): String = phrase
    .lowercase(Locale.ROOT)
    .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()

object UserAppCommandStore {
    private const val PREFERENCES = "user_app_commands"
    private const val COMMANDS_KEY = "commands"

    fun load(context: Context): List<UserAppCommand> {
        val json = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(COMMANDS_KEY, "[]") ?: "[]"
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val phrase = item.optString("phrase").takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val packageName = item.optString("packageName").takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            UserAppCommand(phrase, packageName)
        }
    }

    fun save(context: Context, phrase: String, packageName: String): Boolean {
        val commands = load(context).filterNot {
            normalizeCommandPhrase(it.phrase) == normalizeCommandPhrase(phrase)
        } + UserAppCommand(phrase, packageName)
        val array = JSONArray()
        commands.forEach { command ->
            array.put(JSONObject().put("phrase", command.phrase).put("packageName", command.packageName))
        }
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(COMMANDS_KEY, array.toString())
            .commit()
    }
}
