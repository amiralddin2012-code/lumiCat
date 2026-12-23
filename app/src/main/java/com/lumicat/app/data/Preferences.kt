package com.lumicat.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("lumicat_settings")
data class AppPrefs(val language:String="ar", val mirror:Boolean=true, val grid:Boolean=false, val quality:String="1080", val maxRecordSeconds:Int=60, val captureMode:String="button", val timerMode:String="off", val timerSeconds:Int=5)
class Preferences(private val context:Context) {
    private object K {
        val lang= stringPreferencesKey("language"); val mirror= booleanPreferencesKey("mirror"); val grid=booleanPreferencesKey("grid")
        val quality=stringPreferencesKey("quality"); val max= intPreferencesKey("max_record_seconds"); val captureMode=stringPreferencesKey("capture_mode")
        val timerMode=stringPreferencesKey("timer_mode"); val timerSeconds=intPreferencesKey("timer_seconds")
    }
    val flow=context.dataStore.data.map { AppPrefs(it[K.lang] ?: "ar", it[K.mirror] ?: true, it[K.grid] ?: false, it[K.quality] ?: "1080", it[K.max] ?: 60, it[K.captureMode] ?: "button", it[K.timerMode] ?: "off", it[K.timerSeconds] ?: 5) }
    suspend fun language(v:String)=context.dataStore.edit { it[K.lang]=v }
    suspend fun mirror(v:Boolean)=context.dataStore.edit { it[K.mirror]=v }
    suspend fun grid(v:Boolean)=context.dataStore.edit { it[K.grid]=v }
    suspend fun quality(v:String)=context.dataStore.edit { it[K.quality]=v }
    suspend fun maxSeconds(v:Int)=context.dataStore.edit { it[K.max]=v.coerceIn(10,300) }
    suspend fun captureMode(v:String)=context.dataStore.edit { it[K.captureMode]=if(v=="swipe") "swipe" else "button" }
    suspend fun timerMode(v:String)=context.dataStore.edit { it[K.timerMode]=if(v in listOf("off","photo","video","both")) v else "off" }
    suspend fun timerSeconds(v:Int)=context.dataStore.edit { it[K.timerSeconds]=v.coerceIn(3,10) }
}
