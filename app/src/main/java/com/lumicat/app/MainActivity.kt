package com.lumicat.app

import android.Manifest
import android.content.Intent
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
import com.google.android.play.core.review.ReviewManagerFactory
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.lumicat.app.data.Preferences
import com.lumicat.app.ui.LumiScreen
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Preferences
    private var cameraGranted by mutableStateOf(false)
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { cameraGranted = it }
    private var originalBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Preferences(this)
        originalBrightness = window.attributes.screenBrightness
        cameraGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!cameraGranted) permission.launch(Manifest.permission.CAMERA)
        lifecycleScope.launch { prefs.flow.collect { p -> if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != p.language) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(p.language)) } }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        setContent { LumiScreen(activity=this, prefs=prefs, cameraGranted=cameraGranted, setBrightness={ v -> val lp=window.attributes; lp.screenBrightness=v.coerceIn(0.05f,1f); window.attributes=lp }) }
    }
    fun restoreBrightness() { val lp=window.attributes; lp.screenBrightness=originalBrightness; window.attributes=lp }
    override fun onDestroy() { restoreBrightness(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); super.onDestroy() }
    fun email() { val i=Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:pointtech91@gmail.com?subject="+Uri.encode("lumiCat feedback"))); runCatching { startActivity(i) } }
    fun rateApp() {
        val manager = ReviewManagerFactory.create(this)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful) manager.launchReviewFlow(this, request.result).addOnFailureListener { openStore() }
            else openStore()
        }
    }
    fun openStore() { val uri=Uri.parse("market://details?id=$packageName"); runCatching { startActivity(Intent(Intent.ACTION_VIEW,uri)) }.onFailure { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))) } }
}
