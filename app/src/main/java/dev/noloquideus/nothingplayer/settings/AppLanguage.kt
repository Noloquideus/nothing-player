package dev.noloquideus.nothingplayer.settings

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject


enum class AppLanguage { ENGLISH, RUSSIAN }


val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }


object AppLanguageStore {
    private const val PREFS = "app_language"
    private val mutable = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = mutable
    @Volatile var current: AppLanguage = AppLanguage.ENGLISH
        private set


    fun load(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("language", null)
        val language = saved?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: defaultLanguage()
        current = language
        mutable.value = language
        applyLocale(context, language)
    }


    fun set(context: Context, language: AppLanguage) {
        current = language
        mutable.value = language
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("language", language.name).apply()
        applyLocale(context, language)
    }


    private fun applyLocale(context: Context, language: AppLanguage) {
        val tag = if (language == AppLanguage.RUSSIAN) "ru" else "en"
        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
    }


    private fun defaultLanguage(): AppLanguage = if (Locale.getDefault().language == "ru") AppLanguage.RUSSIAN else AppLanguage.ENGLISH
}


object UiText {
    @Volatile private var russian: Map<String, String> = emptyMap()


    fun load(context: Context) {
        russian = runCatching {
            val json = JSONObject(context.assets.open("ui_ru.json").bufferedReader().use { it.readText() })
            buildMap {
                json.keys().forEach { key -> put(key, json.getString(key)) }
            }
        }.getOrDefault(emptyMap())
    }


    fun translate(language: AppLanguage, english: String): String {
        if (language != AppLanguage.RUSSIAN || english.isBlank()) return english
        return russian[english] ?: english
    }
}


@Composable
fun tr(english: String): String = UiText.translate(LocalAppLanguage.current, english)


fun trNow(english: String): String = UiText.translate(AppLanguageStore.current, english)
