package dev.noloquideus.nothingplayer.desktop
import androidx.compose.runtime.*
import org.json.JSONObject
val LocalDesktopLanguage=staticCompositionLocalOf{"EN"}
private val translations by lazy{
    val document=runCatching{JSONObject(DesktopRuntime::class.java.getResourceAsStream("/ui_ru.json")!!.bufferedReader(Charsets.UTF_8).use{it.readText()})}.getOrNull()
    if(document==null)emptyMap()else document.keys().asSequence().associateWith{document.getString(it)}
}
private val folded by lazy{translations.entries.associate{it.key.lowercase(java.util.Locale.ROOT) to it.value}}
@Composable fun t(value:String)=if(LocalDesktopLanguage.current=="RU")translations[value]?:folded[value.lowercase(java.util.Locale.ROOT)]?:value else value
