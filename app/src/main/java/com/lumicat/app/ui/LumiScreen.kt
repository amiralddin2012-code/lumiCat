package com.lumicat.app.ui

import android.view.ViewGroup
import android.widget.Toast
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumicat.app.MainActivity
import com.lumicat.app.camera.CameraEngine
import com.lumicat.app.data.Preferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private data class LightPreset(val name:String, val color:Color)
private val presets = listOf(
    LightPreset("Skin", Color(0xFFE9C9FF)), LightPreset("Cool", Color(0xFFE7F7FF)),
    LightPreset("Pink", Color(0xFFFFB8CC)), LightPreset("Neutral", Color(0xFFFFFDF5)),
    LightPreset("Warm", Color(0xFFFFD89B)), LightPreset("Blue", Color(0xFFB8E4FF)),
    LightPreset("Violet", Color(0xFFD8B6FF)), LightPreset("Sunset", Color(0xFFFFB27D))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LumiScreen(activity: MainActivity, prefs: Preferences, cameraGranted:Boolean, microphoneGranted:Boolean, setBrightness:(Float)->Unit) {
    val context= LocalContext.current
    val owner= LocalLifecycleOwner.current
    val scope= rememberCoroutineScope()
    val pref by prefs.flow.collectAsState(initial=com.lumicat.app.data.AppPrefs())
    var light by remember { mutableStateOf(presets[4].color) }
    var hue by remember { mutableFloatStateOf(28f) }
    var saturation by remember { mutableFloatStateOf(.38f) }
    var brightness by remember { mutableFloatStateOf(1f) }
    var showColors by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var countdown by remember { mutableIntStateOf(0) }

    fun captureWithOptionalTimer(video:Boolean) {
        if (countdown > 0) return
        scope.launch {
            val applies = when (pref.timerMode) { "photo" -> !video; "video" -> video; "both" -> true; else -> false }
            if (applies) {
                for (n in pref.timerSeconds downTo 1) { countdown=n; delay(1000) }
                countdown=0
            }
            if (video) {
                engine.startVideo(audioEnabled=microphoneGranted) { ok,msg ->
                    if (ok && msg==context.getString(com.lumicat.app.R.string.recording_status)) recording=true
                    if (msg!=null && msg!=context.getString(com.lumicat.app.R.string.recording_status)) Toast.makeText(context,msg,Toast.LENGTH_SHORT).show()
                }
            } else engine.takePhoto { _,msg -> Toast.makeText(context,msg ?: context.getString(com.lumicat.app.R.string.photo_saved),Toast.LENGTH_SHORT).show() }
        }
    }
    var pressProgress by remember { mutableFloatStateOf(0f) }
    var previewRef by remember { mutableStateOf<Preview?>(null) }
    val engine= remember { CameraEngine(context, owner) }

    LaunchedEffect(Unit) { setBrightness(1f) }
    LaunchedEffect(cameraGranted, previewRef, pref.quality) {
        val p=previewRef
        if (cameraGranted && p!=null) engine.bind(p,pref.quality) { ok,msg -> cameraReady=ok; cameraError=msg }
    }
    LaunchedEffect(recording) {
        if(recording) { seconds=0; while(recording && seconds < pref.maxRecordSeconds) { delay(1000); seconds++ }; if(recording) { engine.stopVideo(); recording=false } }
    }
    DisposableEffect(Unit) { onDispose { engine.stopVideo(); activity.restoreBrightness() } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sw=maxWidth; val sh=maxHeight
        val previewW=sqrt(.07f * sw.value * sh.value * 9f / 16f).dp
        val previewH=previewW*16f/9f
        // The light fill and gesture detector share the same surface.
        Box(Modifier.fillMaxSize().background(light).pointerInput(showColors,showSettings,recording,pref.captureMode) {
            if (!showColors && !showSettings) {
                var startedAt=0L
                var startPoint=Offset.Zero
                var total=Offset.Zero
                detectDragGestures(
                    onDragStart={ startPoint=it; startedAt=System.currentTimeMillis(); total=Offset.Zero },
                    onDragEnd={
                        val elapsed=System.currentTimeMillis()-startedAt
                        when {
                            pref.captureMode=="swipe" && kotlin.math.abs(total.x)>90f -> {
                                if (recording) { engine.stopVideo(); recording=false }
                                else if (total.x<0f) {
                                    engine.takePhoto { _,msg -> Toast.makeText(context,msg ?: context.getString(com.lumicat.app.R.string.photo_saved),Toast.LENGTH_SHORT).show() }
                                } else {
                                    engine.startVideo(audioEnabled=microphoneGranted) { ok,msg -> if(ok && msg==context.getString(com.lumicat.app.R.string.recording_status)) recording=true; if(msg!=null && msg!=context.getString(com.lumicat.app.R.string.recording_status)) Toast.makeText(context,msg,Toast.LENGTH_SHORT).show() }
                                }
                            }
                            startPoint.y > size.height*0.72f && total.y < -90f -> showColors=true
                            startPoint.y < size.height*0.22f && total.y > 90f -> showSettings=true
                        }
                    },
                    onDrag={ change,amount -> total += amount; change.consume() }
                )
            }
        })
        // Camera preview: computed to occupy 7% of available screen area, 9:16 portrait.
        Box(Modifier.align(Alignment.TopCenter).padding(top=58.dp).size(previewW,previewH).clip(RoundedCornerShape(16.dp)).border(1.dp,Color.White.copy(.8f),RoundedCornerShape(16.dp))) {
            AndroidView(factory={ ctx -> PreviewView(ctx).apply { layoutParams=ViewGroup.LayoutParams(-1,-1); scaleType=PreviewView.ScaleType.FILL_CENTER; implementationMode=PreviewView.ImplementationMode.COMPATIBLE; previewRef=Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) } } }, modifier=Modifier.fillMaxSize(), update={ view ->
                if(previewRef==null) previewRef=Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                view.scaleX=if(pref.mirror && engine.isFront()) -1f else 1f
            })
            if(pref.grid) Canvas(Modifier.fillMaxSize()) { val c=Color.White.copy(.6f); drawLine(c,Offset(size.width/3,0f),Offset(size.width/3,size.height),1.dp.toPx()); drawLine(c,Offset(size.width*2/3,0f),Offset(size.width*2/3,size.height),1.dp.toPx()); drawLine(c,Offset(0f,size.height/3),Offset(size.width,size.height/3),1.dp.toPx()); drawLine(c,Offset(0f,size.height*2/3),Offset(size.width,size.height*2/3),1.dp.toPx()) }
            if(!cameraReady) Box(Modifier.fillMaxSize().background(Color.Black.copy(.35f)),Alignment.Center) { if(cameraGranted) CircularProgressIndicator(color=Color.White,strokeWidth=2.dp,modifier=Modifier.size(24.dp)) else Icon(Icons.Default.NoPhotography,null,tint=Color.White) }
            Box(Modifier.fillMaxSize().clickable { previewRef?.let { engine.toggleCamera(it,pref.quality) { ok,msg -> cameraReady=ok; cameraError=msg } } })
        }
        // The shutter is visible only in button mode; swipe mode uses horizontal gestures instead.
        if(pref.captureMode=="button") {
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=18.dp).size(62.dp).clip(CircleShape).background(Color.White.copy(.92f)).border(2.dp,Color(0xFF9B55E8),CircleShape).pointerInput(recording) {
                detectTapGestures(onTap={ if(recording){engine.stopVideo();recording=false}else captureWithOptionalTimer(false) },onLongPress={ if(!recording) captureWithOptionalTimer(true) })
            },Alignment.Center) { Icon(if(recording) Icons.Default.Stop else Icons.Default.CameraAlt,null,tint=Color(0xFF30203C)) }
        }
        if(countdown>0) Text(countdown.toString(),Modifier.align(Alignment.Center).background(Color.Black.copy(.55f),CircleShape).padding(24.dp),color=Color.White,fontSize=48.sp,fontWeight=FontWeight.Bold)\n        if(recording) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=88.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(Color.Red,CircleShape)); Spacer(Modifier.width(5.dp)); Text("REC ${seconds}s",color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp,modifier=Modifier.background(Color.Black.copy(.55f),RoundedCornerShape(8.dp)).padding(horizontal=7.dp, vertical=3.dp)) }
        if(cameraError!=null) Text(cameraError!!,Modifier.align(Alignment.TopCenter).padding(12.dp).background(Color.Black.copy(.55f),RoundedCornerShape(10.dp)).padding(8.dp),color=Color.White,fontSize=12.sp)
        IconButton(onClick={showSettings=true},modifier=Modifier.align(Alignment.TopEnd).padding(10.dp).background(Color.Black.copy(.12f),CircleShape)) { Icon(Icons.Default.Tune,null,tint=Color.DarkGray) }
        if(showSettings) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.28f)).clickable { showSettings=false })
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFFF9F5FF)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(stringResource(com.lumicat.app.R.string.settings),fontWeight=FontWeight.Bold,fontSize=19.sp)
                var langMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={langMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.language)} · ${pref.language}") }; DropdownMenu(expanded=langMenu,onDismissRequest={langMenu=false}) { listOf("ar" to "العربية","en" to "English","es" to "Español","fr" to "Français","de" to "Deutsch","zh-CN" to "简体中文").forEach { (code,label)-> DropdownMenuItem(text={Text(label)},onClick={langMenu=false; AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code)); scope.launch { prefs.language(code) }} ) } } }
                Divider()
                Text(stringResource(com.lumicat.app.R.string.timer_settings),fontWeight=FontWeight.SemiBold)
                var timerMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={timerMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.timer_mode)} · ${when(pref.timerMode) { "photo" -> stringResource(com.lumicat.app.R.string.timer_photo); "video" -> stringResource(com.lumicat.app.R.string.timer_video); "both" -> stringResource(com.lumicat.app.R.string.timer_both); else -> stringResource(com.lumicat.app.R.string.timer_off) }}") }; DropdownMenu(expanded=timerMenu,onDismissRequest={timerMenu=false}) { listOf("off" to com.lumicat.app.R.string.timer_off,"photo" to com.lumicat.app.R.string.timer_photo,"video" to com.lumicat.app.R.string.timer_video,"both" to com.lumicat.app.R.string.timer_both).forEach { (mode,label) -> DropdownMenuItem(text={Text(stringResource(label))},onClick={timerMenu=false;scope.launch{prefs.timerMode(mode)}}) } } }
                var timerDurationMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={timerDurationMenu=true},Modifier.fillMaxWidth(),enabled=pref.timerMode!="off") { Text("${stringResource(com.lumicat.app.R.string.timer_duration)} · ${pref.timerSeconds}s") }; DropdownMenu(expanded=timerDurationMenu,onDismissRequest={timerDurationMenu=false}) { (3..10).forEach { n -> DropdownMenuItem(text={Text("${n}s")},onClick={timerDurationMenu=false;scope.launch{prefs.timerSeconds(n)}}) } } }
                Text(stringResource(com.lumicat.app.R.string.timer_hint),fontSize=11.sp,color=Color.Gray)
                Text(stringResource(com.lumicat.app.R.string.capture_method),fontWeight=FontWeight.SemiBold)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick={scope.launch{prefs.captureMode("button")}},modifier=Modifier.weight(1f),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(pref.captureMode=="button") Color(0xFFE9D9FF) else Color.Transparent)) { Text(stringResource(com.lumicat.app.R.string.capture_buttons)) }
                    OutlinedButton(onClick={scope.launch{prefs.captureMode("swipe")}},modifier=Modifier.weight(1f),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(pref.captureMode=="swipe") Color(0xFFE9D9FF) else Color.Transparent)) { Text(stringResource(com.lumicat.app.R.string.capture_swipe)) }
                }
                Text(stringResource(com.lumicat.app.R.string.capture_mode_help),fontSize=11.sp,color=Color.Gray)
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.mirror_camera),Modifier.weight(1f)); Switch(pref.mirror,{ scope.launch { prefs.mirror(it) } }) }
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.grid),Modifier.weight(1f)); Switch(pref.grid,{ scope.launch { prefs.grid(it) } }) }
                var qMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={qMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.video_quality)} · ${pref.quality}p") }; DropdownMenu(expanded=qMenu,onDismissRequest={qMenu=false}) { listOf("720","1080","4K").forEach { DropdownMenuItem(text={Text(it)},onClick={qMenu=false;scope.launch{prefs.quality(it)}}) } } }
                var durationMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={durationMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.auto_stop)} · ${pref.maxRecordSeconds}s") }; DropdownMenu(expanded=durationMenu,onDismissRequest={durationMenu=false}) { listOf(30,60,90,120,180,300).forEach { sec -> DropdownMenuItem(text={Text("${sec}s")},onClick={durationMenu=false;scope.launch{prefs.maxSeconds(sec)}}) } } }
                OutlinedButton(onClick={showHelp=true;showSettings=false},Modifier.fillMaxWidth()) { Icon(Icons.Default.HelpOutline,null); Spacer(Modifier.width(8.dp)); Text(stringResource(com.lumicat.app.R.string.how_to_shoot)) }
                OutlinedButton(onClick={showAbout=true;showSettings=false},Modifier.fillMaxWidth()) { Icon(Icons.Default.Info,null); Spacer(Modifier.width(8.dp)); Text("${stringResource(com.lumicat.app.R.string.about)} · 1.1.0") }
                Button(onClick={activity.donate()},Modifier.fillMaxWidth()) { Icon(Icons.Default.Favorite,null); Spacer(Modifier.width(8.dp)); Text(stringResource(com.lumicat.app.R.string.donate)) }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Button(onClick={activity.rateApp()},Modifier.weight(1f)) { Text(stringResource(com.lumicat.app.R.string.rate_app)) }; OutlinedButton(onClick={activity.email()},Modifier.weight(1f)) { Text(stringResource(com.lumicat.app.R.string.contact)) } }
                TextButton(onClick={showSettings=false},Modifier.align(Alignment.End)) { Text(stringResource(com.lumicat.app.R.string.close)) }
            }
        }
        if(showColors) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.18f)).clickable { showColors=false })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().clip(RoundedCornerShape(topStart=24.dp,topEnd=24.dp)).background(Color(0xFFF9F5FF)).clickable(enabled=false) {}.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.light_studio),fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f)); IconButton(onClick={showColors=false}) { Icon(Icons.Default.Close,null) } }
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) { presets.forEach { p -> Column(Modifier.weight(1f).clickable { light=p.color; val hsv=FloatArray(3); android.graphics.Color.colorToHSV(p.color.toArgb(),hsv); hue=hsv[0]; saturation=hsv[1] },horizontalAlignment=Alignment.CenterHorizontally) { Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(p.color).border(if(light==p.color) 2.dp else 0.dp,Color(0xFF8C55D8),RoundedCornerShape(9.dp))); Text(stringResource(when(p.name) { "Skin" -> com.lumicat.app.R.string.preset_skin; "Cool" -> com.lumicat.app.R.string.preset_cool; "Pink" -> com.lumicat.app.R.string.preset_pink; "Neutral" -> com.lumicat.app.R.string.preset_neutral; "Warm" -> com.lumicat.app.R.string.preset_warm; "Blue" -> com.lumicat.app.R.string.preset_blue; "Violet" -> com.lumicat.app.R.string.preset_violet; else -> com.lumicat.app.R.string.preset_sunset }),fontSize=9.sp,maxLines=1) } } }
                Text(stringResource(com.lumicat.app.R.string.hue),fontSize=12.sp); Slider(value=hue,onValueChange={hue=it;light=Color.hsv(hue,saturation,brightness)},valueRange=0f..360f)
                Text(stringResource(com.lumicat.app.R.string.saturation),fontSize=12.sp); Slider(value=saturation,onValueChange={saturation=it;light=Color.hsv(hue,saturation,brightness)},valueRange=0f..1f)
                Text(stringResource(com.lumicat.app.R.string.brightness),fontSize=12.sp); Slider(value=brightness,onValueChange={brightness=it;light=Color.hsv(hue,saturation,brightness).copy(alpha=1f);setBrightness(it)},valueRange=.1f..1f)
                Text(stringResource(com.lumicat.app.R.string.swipe_down_close),fontSize=11.sp,color=Color.Gray,modifier=Modifier.align(Alignment.CenterHorizontally))
            }
        }
        if(showHelp) AlertDialog(onDismissRequest={showHelp=false},confirmButton={TextButton(onClick={showHelp=false}){Text(stringResource(com.lumicat.app.R.string.close))}},title={Text(stringResource(com.lumicat.app.R.string.how_to_shoot))},text={Text(stringResource(com.lumicat.app.R.string.help_text))})
        if(showAbout) AlertDialog(onDismissRequest={showAbout=false},confirmButton={TextButton(onClick={showAbout=false}){Text(stringResource(com.lumicat.app.R.string.close))}},title={Text(stringResource(com.lumicat.app.R.string.about))},text={Text(stringResource(com.lumicat.app.R.string.about_text,"1.1.0",2))})
    }
}
