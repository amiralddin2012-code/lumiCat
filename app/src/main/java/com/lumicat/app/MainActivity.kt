package com.lumicat.app

import android.Manifest
import android.content.Intent
import android.content.ComponentName
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.lumicat.app.data.Preferences
import com.lumicat.app.ui.LumiScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Preferences
    private var cameraGranted by mutableStateOf(false)
    private var microphoneGranted by mutableStateOf(false)
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        cameraGranted = results[Manifest.permission.CAMERA] == true || ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        microphoneGranted = results[Manifest.permission.RECORD_AUDIO] == true || ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    private var originalBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Preferences(this)
        originalBrightness = window.attributes.screenBrightness
        cameraGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        microphoneGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!cameraGranted || !microphoneGranted) permission.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        // Apply the saved language before Compose is created. On a fresh install,
        // follow the device language when supported; otherwise use English.
        val saved = runBlocking { prefs.flow.first() }
        setLauncherIcon(saved.iconTone)
        // Keep the app linked to the device locale when System is selected.
        // Android falls back to the default (English) resources for unsupported locales.
        val selectedLanguage = if (saved.language == "system") "" else {
            saved.language.substringBefore('-').lowercase(Locale.ROOT).let {
                if (it in setOf("ar", "en", "es", "fr", "de", "zh")) if (it == "zh") "zh-CN" else it else "en"
            }
        }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(selectedLanguage))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        setContent { LumiScreen(activity=this, prefs=prefs, cameraGranted=cameraGranted, microphoneGranted=microphoneGranted, setBrightness={ v -> val lp=window.attributes; lp.screenBrightness=v.coerceIn(0.05f,1f); window.attributes=lp }) }
    }
    fun restoreBrightness() { val lp=window.attributes; lp.screenBrightness=originalBrightness; window.attributes=lp }
    fun appVersionName(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.0"
    fun appBuildNumber(): Long = packageManager.getPackageInfo(packageName, 0).longVersionCode
    override fun onDestroy() { restoreBrightness(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); super.onDestroy() }
    fun email() { val i=Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:pointtech91@gmail.com?subject="+Uri.encode("lumiCat feedback"))); runCatching { startActivity(i) } }
    fun donate() { val i=Intent(Intent.ACTION_VIEW, Uri.parse("https://www.buymeacoffee.com/")); runCatching { startActivity(i) } }
    fun openOutput(kind:String) {
        val uri=if(kind=="video") MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri, if(kind=="video") "video/*" else "image/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }.onFailure { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("content://media/external/"))) } }
    }
    fun setLauncherIcon(tone:String) {
        val aliases=mapOf("current" to "IconCurrent","glass" to "IconGlass","metallic" to "IconMetallic","neon" to "IconNeon","modern" to "IconModern")
        val pm=packageManager
        val selected = if (tone in aliases) tone else "current"
        aliases.forEach { (key,cls) ->
            val component=ComponentName(this, "com.lumicat.app.$cls")
            pm.setComponentEnabledSetting(component, if(key==selected) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
    // A visible store listing is more reliable than the quota-limited in-app review prompt.
    fun rateApp() { openStore() }
    fun openStore() { val uri=Uri.parse("market://details?id=$packageName"); runCatching { startActivity(Intent(Intent.ACTION_VIEW,uri)) }.onFailure { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))) } }
}
