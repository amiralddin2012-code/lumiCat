package com.lumicat.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("lumicat_settings")
data class AppPrefs(
    val language:String="system",
    val mirror:Boolean=true,
    val grid:Boolean=false,
    val quality:String="1080",
    val maxRecordSeconds:Int=0,
    val captureMode:String="button",
    val timerMode:String="off",
    val timerSeconds:Int=5,
    val themeMode:String="dark",
    val aspectRatio:String="9:16",
    val iconTone:String="current"
)
class Preferences(private val context:Context) {
    private object K {
        val lang= stringPreferencesKey("language"); val mirror= booleanPreferencesKey("mirror"); val grid=booleanPreferencesKey("grid")
        val quality=stringPreferencesKey("quality"); val max= intPreferencesKey("max_record_seconds"); val captureMode=stringPreferencesKey("capture_mode")
        val timerMode=stringPreferencesKey("timer_mode"); val timerSeconds=intPreferencesKey("timer_seconds")
        val themeMode=stringPreferencesKey("theme_mode"); val aspectRatio=stringPreferencesKey("aspect_ratio"); val iconTone=stringPreferencesKey("icon_tone")
    }
    val flow=context.dataStore.data.map {
        AppPrefs(
            it[K.lang] ?: "system", it[K.mirror] ?: true, it[K.grid] ?: false,
            it[K.quality] ?: "1080", it[K.max] ?: 0, it[K.captureMode] ?: "button",
            it[K.timerMode] ?: "off", it[K.timerSeconds] ?: 5,
            it[K.themeMode] ?: "dark", it[K.aspectRatio] ?: "9:16", it[K.iconTone] ?: "current"
        )
    }
    suspend fun language(v:String)=context.dataStore.edit { it[K.lang]=v }
    suspend fun mirror(v:Boolean)=context.dataStore.edit { it[K.mirror]=v }
    suspend fun grid(v:Boolean)=context.dataStore.edit { it[K.grid]=v }
    suspend fun quality(v:String)=context.dataStore.edit { it[K.quality]=v }
    suspend fun maxSeconds(v:Int)=context.dataStore.edit { it[K.max]=if(v==0) 0 else v.coerceIn(15,600) }
    suspend fun captureMode(v:String)=context.dataStore.edit { it[K.captureMode]=if(v=="swipe") "swipe" else "button" }
    suspend fun timerMode(v:String)=context.dataStore.edit { it[K.timerMode]=if(v in listOf("off","photo","video","both")) v else "off" }
    suspend fun timerSeconds(v:Int)=context.dataStore.edit { it[K.timerSeconds]=v.coerceIn(3,10) }
    suspend fun themeMode(v:String)=context.dataStore.edit { it[K.themeMode]=if(v in listOf("dark","light","system")) v else "dark" }
    suspend fun aspectRatio(v:String)=context.dataStore.edit { it[K.aspectRatio]=if(v in listOf("9:16","16:9","1:1","4:3","4:5","5:4","3:4","2:3","3:2")) v else "9:16" }
    suspend fun iconTone(v:String)=context.dataStore.edit { it[K.iconTone]=if(v in listOf("current","glass","metallic","neon","modern")) v else "current" }
}
