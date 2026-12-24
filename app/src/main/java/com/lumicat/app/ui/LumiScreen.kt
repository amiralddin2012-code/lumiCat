package com.lumicat.app.ui

import android.view.ViewGroup
import android.widget.Toast
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.ui.res.painterResource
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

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
    val darkUi = when(pref.themeMode) { "dark" -> true; "light" -> false; else -> androidx.compose.foundation.isSystemInDarkTheme() }
    var light by remember { mutableStateOf(presets[4].color) }
    var hue by remember { mutableFloatStateOf(28f) }
    var saturation by remember { mutableFloatStateOf(.38f) }
    var brightness by remember { mutableFloatStateOf(1f) }
    var showColors by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showVideoSettings by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var countdown by remember { mutableIntStateOf(0) }
    var captureStatus by remember { mutableStateOf<String?>(null) }
    var captureInProgress by remember { mutableStateOf(false) }
    var showDonation by remember { mutableStateOf(true) }
    var showOutputButton by remember { mutableStateOf(false) }
    var previewOffset by remember { mutableStateOf(Offset.Zero) }
    var outputKind by remember { mutableStateOf("image") }
    var aspectMenu by remember { mutableStateOf(false) }
    var themeMenu by remember { mutableStateOf(false) }
    var iconMenu by remember { mutableStateOf(false) }
    val engine= remember { CameraEngine(context, owner) }
    val latestPreviewOffset by rememberUpdatedState(previewOffset)

    fun captureWithOptionalTimer(video:Boolean) {
        if (captureInProgress || countdown > 0 || recording) return
        captureInProgress = true
        showOutputButton = false
        scope.launch {
            try {
                val applies = when (pref.timerMode) { "photo" -> !video; "video" -> video; "both" -> true; else -> false }
                if (applies) {
                    for (n in pref.timerSeconds downTo 1) { countdown=n; delay(1000) }
                    countdown=0
                }
                if (video) {
                    captureStatus = context.getString(com.lumicat.app.R.string.video_starting)
                    engine.startVideo(audioEnabled=microphoneGranted) { ok,msg ->
                        if (ok && msg==context.getString(com.lumicat.app.R.string.recording_status)) {
                            recording=true
                            showOutputButton=false
                            captureStatus=context.getString(com.lumicat.app.R.string.recording_status)
                        }
                        if (msg!=null && msg!=context.getString(com.lumicat.app.R.string.recording_status)) {
                            if(ok) { showOutputButton=true; outputKind="video" }
                            captureStatus=msg
                            Toast.makeText(context,msg,Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    captureStatus=context.getString(com.lumicat.app.R.string.photo_capturing)
                    engine.takePhoto { ok,msg ->
                        if(ok) { showOutputButton=true; outputKind="image" }
                        captureStatus=msg ?: context.getString(com.lumicat.app.R.string.photo_saved)
                        Toast.makeText(context,captureStatus,Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                countdown=0
                captureInProgress=false
            }
        }
    }
    var pressProgress by remember { mutableFloatStateOf(0f) }
    var previewRef by remember { mutableStateOf<Preview?>(null) }

    LaunchedEffect(Unit) { setBrightness(1f); delay(7000); showDonation=false }
    LaunchedEffect(cameraGranted, previewRef, pref.quality, pref.aspectRatio) {
        val p=previewRef
        if (cameraGranted && p!=null) engine.bind(p,pref.quality,pref.aspectRatio) { ok,msg -> cameraReady=ok; cameraError=msg }
    }
    LaunchedEffect(recording, pref.maxRecordSeconds) {
        if (recording) {
            seconds = 0
            while (recording) {
                delay(1000)
                if (recording) {
                    seconds++
                    if (pref.maxRecordSeconds > 0 && seconds >= pref.maxRecordSeconds) {
                        engine.stopVideo()
                        recording = false
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { engine.stopVideo(); activity.restoreBrightness() } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sw=maxWidth; val sh=maxHeight
        val ratio=when(pref.aspectRatio){"16:9"->16f/9f;"1:1"->1f;"4:5"->4f/5f;"5:4"->5f/4f;"3:4"->3f/4f;"2:3"->2f/3f;"3:2"->3f/2f;"4:3"->4f/3f;else->9f/16f}
        val previewW=sqrt(.07f * sw.value * sh.value * ratio).dp
        val previewH=previewW/ratio
        // One parent-level pointer handler owns swipe actions and floating-preview dragging.
        // Initial pass observes touches before nested preview/click modifiers can consume them.
        Box(Modifier.fillMaxSize().background(light).pointerInput(showColors,showSettings,showVideoSettings,recording,pref.captureMode) {
            if (!showColors && !showSettings && !showVideoSettings) {
                awaitEachGesture {
                    val down=awaitFirstDown(requireUnconsumed=false, pass=PointerEventPass.Initial)
                    val startPoint=down.position
                    var lastPoint=startPoint
                    var total=Offset.Zero
                    var moved=false
                    var released=false
                    val w=size.width.toFloat()
                    val h=size.height.toFloat()
                    val startOffset=latestPreviewOffset
                    val pw=previewW.toPx()
                    val ph=previewH.toPx()
                    val previewLeft=(w-pw)/2f+startOffset.x
                    val previewTop=58.dp.toPx()+startOffset.y
                    val onPreview=startPoint.x in previewLeft..(previewLeft+pw) &&
                        startPoint.y in previewTop..(previewTop+ph)
                    val edgePanelCandidate=pref.captureMode=="swipe" &&
                        startPoint.x>=w*.78f && startPoint.y<=h*.70f
                    var previewDragged=false
                    while(!released) {
                        val event=awaitPointerEvent(PointerEventPass.Initial)
                        val change=event.changes.firstOrNull { it.id==down.id } ?: break
                        val delta=change.position-lastPoint
                        if(delta!=Offset.Zero) {
                            total+=delta
                            lastPoint=change.position
                            if(kotlin.math.abs(total.x)+kotlin.math.abs(total.y)>12f) moved=true
                            if(moved) change.consume()
                            if(onPreview && moved && !edgePanelCandidate) {
                                val maxX=(w-pw)/2f
                                val minY=(-58).dp.toPx()
                                val maxY=(h-ph-58.dp.toPx()).coerceAtLeast(minY)
                                previewOffset=Offset(
                                    (latestPreviewOffset.x+delta.x).coerceIn(-maxX,maxX),
                                    (latestPreviewOffset.y+delta.y).coerceIn(minY,maxY)
                                )
                                previewDragged=true
                            } else if(onPreview && moved && edgePanelCandidate &&
                                !(total.x < -35f && kotlin.math.abs(total.x)>kotlin.math.abs(total.y)*1.25f)) {
                                val maxX=(w-pw)/2f
                                val minY=(-58).dp.toPx()
                                val maxY=(h-ph-58.dp.toPx()).coerceAtLeast(minY)
                                previewOffset=Offset(
                                    (startOffset.x+total.x).coerceIn(-maxX,maxX),
                                    (startOffset.y+total.y).coerceIn(minY,maxY)
                                )
                                previewDragged=true
                            }
                        }
                        released=!change.pressed
                    }
                    val endPoint=startPoint+total
                    // Gesture zones are deliberately separated: capture near the lower
                    // screen, video controls in the upper-right middle, and settings at top-center.
                    // Broad swipe capture area: from mid-screen down to just above
                    // the Android navigation/gesture area. Keep a small side margin.
                    val captureBand = startPoint.y >= h*.34f &&
                        startPoint.y <= h*.92f &&
                        startPoint.x in (w*.04f)..(w*.96f)
                    val centerX=startPoint.x in (w*.04f)..(w*.96f)
                    val upperMiddle=startPoint.x in (w*.68f)..(w*.90f) &&
                        startPoint.y in (h*.18f)..(h*.62f)
                    val horizontal = kotlin.math.abs(total.x)>kotlin.math.abs(total.y)*1.20f
                    val horizontalLeft=total.x < -55f && horizontal
                    val horizontalRight=total.x > 55f && horizontal
                    val opensVideoPanel=upperMiddle && horizontalLeft &&
                        endPoint.x>=w*.20f && endPoint.y in (h*.12f)..(h*.72f)
                    val opensColorPanel=startPoint.y>=h*.72f && centerX &&
                        total.y < -55f && kotlin.math.abs(total.y)>kotlin.math.abs(total.x)*1.20f
                    val opensSettingsPanel=startPoint.y<=h*.18f &&
                        startPoint.x in (w*.18f)..(w*.82f) &&
                        total.y>55f && kotlin.math.abs(total.y)>kotlin.math.abs(total.x)*1.20f
                    val captureSwipe = moved && pref.captureMode=="swipe" &&
                        captureBand && centerX && (horizontalLeft || horizontalRight)
                    // Capture swipes take priority over floating-preview dragging.
                    // Vertical/short gestures on the preview still move or tap the preview.
                    if(onPreview && !(opensVideoPanel && pref.captureMode=="swipe") && !captureSwipe) {
                        when {
                            !moved -> previewRef?.let { engine.toggleCamera(it,pref.quality,pref.aspectRatio) { ok,msg -> cameraReady=ok; cameraError=msg } }
                            !previewDragged -> {
                                val maxX=(w-pw)/2f
                                val minY=(-58).dp.toPx()
                                val maxY=(h-ph-58.dp.toPx()).coerceAtLeast(minY)
                                previewOffset=Offset((startOffset.x+total.x).coerceIn(-maxX,maxX),(startOffset.y+total.y).coerceIn(minY,maxY))
                            }
                        }
                    } else if(moved && pref.captureMode=="swipe") {
                        when {
                            opensVideoPanel -> showVideoSettings=true
                            opensColorPanel -> showColors=true
                            opensSettingsPanel -> showSettings=true
                            recording && captureBand && (horizontalLeft || horizontalRight) -> {
                                engine.stopVideo()
                                recording=false
                                captureStatus=context.getString(com.lumicat.app.R.string.video_stopping)
                            }
                            !recording && captureBand && centerX && horizontalLeft ->
                                captureWithOptionalTimer(false)
                            !recording && captureBand && centerX && horizontalRight ->
                                captureWithOptionalTimer(true)
                        }
                    }
                }
            }
        })
        // Camera preview: computed to occupy 7% of available screen area, 9:16 portrait.
        Box(Modifier.align(Alignment.TopCenter).padding(top=58.dp).absoluteOffset { androidx.compose.ui.unit.IntOffset(previewOffset.x.roundToInt(),previewOffset.y.roundToInt()) }.size(previewW,previewH).clip(RoundedCornerShape(16.dp)).border(2.dp,Color.White.copy(.85f),RoundedCornerShape(16.dp))) {
            AndroidView(factory={ ctx -> PreviewView(ctx).apply { layoutParams=ViewGroup.LayoutParams(-1,-1); scaleType=PreviewView.ScaleType.FILL_CENTER; implementationMode=PreviewView.ImplementationMode.COMPATIBLE; previewRef=Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) } } }, modifier=Modifier.fillMaxSize(), update={ view ->
                if(previewRef==null) previewRef=Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                view.scaleX=if(pref.mirror && engine.isFront()) -1f else 1f
            })
            if(pref.grid) Canvas(Modifier.fillMaxSize()) { val c=Color.White.copy(.6f); drawLine(c,Offset(size.width/3,0f),Offset(size.width/3,size.height),1.dp.toPx()); drawLine(c,Offset(size.width*2/3,0f),Offset(size.width*2/3,size.height),1.dp.toPx()); drawLine(c,Offset(0f,size.height/3),Offset(size.width,size.height/3),1.dp.toPx()); drawLine(c,Offset(0f,size.height*2/3),Offset(size.width,size.height*2/3),1.dp.toPx()) }
            if(!cameraReady) Box(Modifier.fillMaxSize().background(Color.Black.copy(.35f)),Alignment.Center) { if(cameraGranted) CircularProgressIndicator(color=Color.White,strokeWidth=2.dp,modifier=Modifier.size(24.dp)) else Icon(Icons.Default.NoPhotography,null,tint=Color.White) }
            Box(Modifier.fillMaxSize())
        }
        // The shutter is visible only in button mode; swipe mode uses horizontal gestures instead.
        if(pref.captureMode=="button") {
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=18.dp).size(76.dp).pointerInput(recording) {
                detectTapGestures(onTap={ if(recording){engine.stopVideo();recording=false;captureStatus=context.getString(com.lumicat.app.R.string.video_stopping)}else captureWithOptionalTimer(false) },onLongPress={ if(!recording) captureWithOptionalTimer(true) })
            },Alignment.Center) {
                Image(painter=painterResource(com.lumicat.app.R.drawable.lumicat_icon_neon),contentDescription=stringResource(com.lumicat.app.R.string.app_name),modifier=Modifier.fillMaxSize())
                if(recording) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(12.dp).background(Color.Red,CircleShape).border(1.dp,Color.White,CircleShape))
            }
        }
        if(countdown>0) Text(countdown.toString(),Modifier.align(Alignment.Center).background(Color.Black.copy(.55f),CircleShape).padding(24.dp),color=Color.White,fontSize=48.sp,fontWeight=FontWeight.Bold)
        if(captureStatus!=null) {
            LaunchedEffect(captureStatus, recording) {
                val shown=captureStatus
                delay(2200)
                if(captureStatus==shown) captureStatus=null
            }
            Text(captureStatus!!,Modifier.align(Alignment.TopCenter).padding(top=58.dp).background(Color.Black.copy(.78f),RoundedCornerShape(14.dp)).border(1.dp,Color.White.copy(.25f),RoundedCornerShape(14.dp)).padding(horizontal=16.dp,vertical=10.dp),color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
        }
        if(recording) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom=88.dp),verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(Color.Red,CircleShape)); Spacer(Modifier.width(5.dp)); Text(stringResource(com.lumicat.app.R.string.recording_elapsed,seconds),color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp,modifier=Modifier.background(Color.Black.copy(.55f),RoundedCornerShape(8.dp)).padding(horizontal=7.dp, vertical=3.dp)) }
        if(cameraError!=null) Text(cameraError!!,Modifier.align(Alignment.TopCenter).padding(12.dp).background(Color.Black.copy(.55f),RoundedCornerShape(10.dp)).padding(8.dp),color=Color.White,fontSize=12.sp)
        if(pref.captureMode!="swipe") Column(Modifier.align(Alignment.TopEnd).padding(top=10.dp,end=10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
            IconButton(onClick={showSettings=true},modifier=Modifier.background(Color.Black.copy(.12f),CircleShape)) { Icon(Icons.Default.Tune,null,tint=Color.DarkGray) }
            IconButton(onClick={activity.donate()},modifier=Modifier.size(42.dp).background(Color(0xFF6B3F2A).copy(alpha=.88f),CircleShape)) {
                Text("☕",fontSize=21.sp)
            }
        }
        if(showVideoSettings) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.30f)).clickable { showVideoSettings=false })
            Column(Modifier.align(Alignment.TopEnd).padding(top=12.dp,end=10.dp).fillMaxWidth(.88f).heightIn(max=sh*.78f).clip(RoundedCornerShape(20.dp)).background(if(darkUi) Color(0xFF171323) else Color(0xFFF9F5FF)).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(stringResource(com.lumicat.app.R.string.video_controls_title),fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f))
                    IconButton(onClick={showVideoSettings=false}) { Icon(Icons.Default.Close,null) }
                }
                var quickQualityMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={quickQualityMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.video_quality)} · ${pref.quality}p") }
                    DropdownMenu(expanded=quickQualityMenu,onDismissRequest={quickQualityMenu=false}) { listOf("720","1080","4K").forEach { value -> DropdownMenuItem(text={Text(value)},onClick={quickQualityMenu=false;scope.launch{prefs.quality(value)}}) } }
                }
                var quickAspectMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={quickAspectMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.video_aspect_ratio)} · ${pref.aspectRatio}") }
                    DropdownMenu(expanded=quickAspectMenu,onDismissRequest={quickAspectMenu=false}) { listOf("9:16","16:9","1:1","4:3","4:5","5:4","3:4","2:3","3:2").forEach { value -> DropdownMenuItem(text={Text(value)},onClick={quickAspectMenu=false;scope.launch{prefs.aspectRatio(value)}}) } }
                }
                Text(stringResource(com.lumicat.app.R.string.timer_settings),fontWeight=FontWeight.SemiBold)
                var quickTimerMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={quickTimerMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.timer_mode)} · ${pref.timerMode}") }
                    DropdownMenu(expanded=quickTimerMenu,onDismissRequest={quickTimerMenu=false}) { listOf("off","photo","video","both").forEach { value -> DropdownMenuItem(text={Text(when(value){"off"->context.getString(com.lumicat.app.R.string.timer_off);"photo"->context.getString(com.lumicat.app.R.string.timer_photo);"video"->context.getString(com.lumicat.app.R.string.timer_video);else->context.getString(com.lumicat.app.R.string.timer_both)})},onClick={quickTimerMenu=false;scope.launch{prefs.timerMode(value)}}) } }
                }
                var quickDelayMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={quickDelayMenu=true},Modifier.fillMaxWidth(),enabled=pref.timerMode!="off") { Text("${stringResource(com.lumicat.app.R.string.timer_duration)} · ${pref.timerSeconds}s") }
                    DropdownMenu(expanded=quickDelayMenu,onDismissRequest={quickDelayMenu=false}) { (3..10).forEach { value -> DropdownMenuItem(text={Text("${value}s")},onClick={quickDelayMenu=false;scope.launch{prefs.timerSeconds(value)}}) } }
                }
                var quickStopMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick={quickStopMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.auto_stop)} · ${if(pref.maxRecordSeconds==0) context.getString(com.lumicat.app.R.string.timer_off) else if(pref.maxRecordSeconds<60) "${pref.maxRecordSeconds}s" else "${pref.maxRecordSeconds/60} min"}") }
                    DropdownMenu(expanded=quickStopMenu,onDismissRequest={quickStopMenu=false}) { listOf(0,15,30,50,60,120,180,240,300,360,420,480,540,600).forEach { value -> DropdownMenuItem(text={Text(when(value){0->context.getString(com.lumicat.app.R.string.timer_off);15->"15s";30->"30s";50->"50s";60->context.getString(com.lumicat.app.R.string.one_minute);else->"${value/60} ${context.getString(com.lumicat.app.R.string.minutes_unit)}"})},onClick={quickStopMenu=false;scope.launch{prefs.maxSeconds(value)}}) } }
                }
            }
        }
        if(showSettings) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.28f)).clickable { showSettings=false })
            CompositionLocalProvider(LocalContentColor provides if(darkUi) Color.White else Color(0xFF251B31)) {
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp).heightIn(max=sh-20.dp).clip(RoundedCornerShape(22.dp)).background(if(darkUi) Color(0xFF171323) else Color(0xFFF9F5FF)).verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(stringResource(com.lumicat.app.R.string.settings),fontWeight=FontWeight.Bold,fontSize=19.sp)
                var langMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={langMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.language)} · ${when(pref.language) { "ar" -> stringResource(com.lumicat.app.R.string.lang_ar); "en" -> stringResource(com.lumicat.app.R.string.lang_en); "es" -> stringResource(com.lumicat.app.R.string.lang_es); "fr" -> stringResource(com.lumicat.app.R.string.lang_fr); "de" -> stringResource(com.lumicat.app.R.string.lang_de); "zh-CN" -> stringResource(com.lumicat.app.R.string.lang_zh); else -> stringResource(com.lumicat.app.R.string.lang_system) }}") }; DropdownMenu(expanded=langMenu,onDismissRequest={langMenu=false}) { listOf("system" to com.lumicat.app.R.string.lang_system,"ar" to com.lumicat.app.R.string.lang_ar,"en" to com.lumicat.app.R.string.lang_en,"es" to com.lumicat.app.R.string.lang_es,"fr" to com.lumicat.app.R.string.lang_fr,"de" to com.lumicat.app.R.string.lang_de,"zh-CN" to com.lumicat.app.R.string.lang_zh).forEach { (code,label)-> DropdownMenuItem(text={Text(stringResource(label))},onClick={langMenu=false; scope.launch { prefs.language(code); AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if(code=="system") "" else code)) }} ) } } }
                Divider()
                Text(stringResource(com.lumicat.app.R.string.appearance),fontWeight=FontWeight.SemiBold,color=if(darkUi) Color.White else Color.Unspecified)
                Box { OutlinedButton(onClick={themeMenu=true},Modifier.fillMaxWidth()) { Text(when(pref.themeMode){"light"->"☀️ ${stringResource(com.lumicat.app.R.string.theme_light)}";"system"->"⚙️ ${stringResource(com.lumicat.app.R.string.theme_system)}";else->"🌙 ${stringResource(com.lumicat.app.R.string.theme_dark)}"}) }; DropdownMenu(expanded=themeMenu,onDismissRequest={themeMenu=false}) { listOf("dark" to "🌙 ${context.getString(com.lumicat.app.R.string.theme_dark)}","light" to "☀️ ${context.getString(com.lumicat.app.R.string.theme_light)}","system" to "⚙️ ${context.getString(com.lumicat.app.R.string.theme_system)}").forEach { (v,label)->DropdownMenuItem(text={Text(label)},onClick={themeMenu=false;scope.launch{prefs.themeMode(v)}}) } } }
                Text(stringResource(com.lumicat.app.R.string.icon_color),fontWeight=FontWeight.SemiBold,color=if(pref.themeMode=="dark") Color.White else Color.Unspecified)
                Box { OutlinedButton(onClick={iconMenu=true},Modifier.fillMaxWidth()) { Text("🎨 ${stringResource(when(pref.iconTone) { "glass" -> com.lumicat.app.R.string.icon_glass; "metallic" -> com.lumicat.app.R.string.icon_metallic; "neon" -> com.lumicat.app.R.string.icon_neon; "modern" -> com.lumicat.app.R.string.icon_modern; else -> com.lumicat.app.R.string.icon_current })}") }; DropdownMenu(expanded=iconMenu,onDismissRequest={iconMenu=false}) { listOf("current","glass","metallic","neon","modern").forEach { v->DropdownMenuItem(text={Text(stringResource(when(v) { "glass" -> com.lumicat.app.R.string.icon_glass; "metallic" -> com.lumicat.app.R.string.icon_metallic; "neon" -> com.lumicat.app.R.string.icon_neon; "modern" -> com.lumicat.app.R.string.icon_modern; else -> com.lumicat.app.R.string.icon_current }))},onClick={iconMenu=false;scope.launch{prefs.iconTone(v)};activity.setLauncherIcon(v)}) } } }
                Text(stringResource(com.lumicat.app.R.string.timer_settings),fontWeight=FontWeight.SemiBold)
                var timerMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={timerMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.timer_mode)} · ${when(pref.timerMode) { "photo" -> stringResource(com.lumicat.app.R.string.timer_photo); "video" -> stringResource(com.lumicat.app.R.string.timer_video); "both" -> stringResource(com.lumicat.app.R.string.timer_both); else -> stringResource(com.lumicat.app.R.string.timer_off) }}") }; DropdownMenu(expanded=timerMenu,onDismissRequest={timerMenu=false}) { listOf("off" to com.lumicat.app.R.string.timer_off,"photo" to com.lumicat.app.R.string.timer_photo,"video" to com.lumicat.app.R.string.timer_video,"both" to com.lumicat.app.R.string.timer_both).forEach { (mode,label) -> DropdownMenuItem(text={Text(stringResource(label))},onClick={timerMenu=false;scope.launch{prefs.timerMode(mode)}}) } } }
                var timerDurationMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={timerDurationMenu=true},Modifier.fillMaxWidth(),enabled=pref.timerMode!="off") { Text("${stringResource(com.lumicat.app.R.string.timer_duration)} · ${pref.timerSeconds}s") }; DropdownMenu(expanded=timerDurationMenu,onDismissRequest={timerDurationMenu=false}) { (3..10).forEach { n -> DropdownMenuItem(text={Text("${n}s")},onClick={timerDurationMenu=false;scope.launch{prefs.timerSeconds(n)}}) } } }
                Text(stringResource(com.lumicat.app.R.string.timer_hint),fontSize=11.sp,color=Color.Gray)
                var durationMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={durationMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.auto_stop)} · ${if(pref.maxRecordSeconds==0) stringResource(com.lumicat.app.R.string.timer_off) else if(pref.maxRecordSeconds<60) "${pref.maxRecordSeconds} ${context.getString(com.lumicat.app.R.string.seconds_unit)}" else if(pref.maxRecordSeconds==60) context.getString(com.lumicat.app.R.string.one_minute) else "${pref.maxRecordSeconds/60} ${context.getString(com.lumicat.app.R.string.minutes_unit)}"}") }; DropdownMenu(expanded=durationMenu,onDismissRequest={durationMenu=false}) { listOf(0,15,30,50,60,120,180,240,300,360,420,480,540,600).forEach { sec ->
                    val label=when(sec) { 0->context.getString(com.lumicat.app.R.string.timer_off); 15->"15 ${context.getString(com.lumicat.app.R.string.seconds_unit)}"; 30->"30 ${context.getString(com.lumicat.app.R.string.seconds_unit)}"; 50->"50 ${context.getString(com.lumicat.app.R.string.seconds_unit)}"; 60->context.getString(com.lumicat.app.R.string.one_minute); else->"${sec/60} ${context.getString(com.lumicat.app.R.string.minutes_unit)}" }
                    DropdownMenuItem(text={Text(label)},onClick={durationMenu=false;scope.launch{prefs.maxSeconds(sec)}})
                } } }
                Text(stringResource(com.lumicat.app.R.string.capture_method),fontWeight=FontWeight.SemiBold)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick={scope.launch{prefs.captureMode("button")}},modifier=Modifier.weight(1f),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(pref.captureMode=="button") Color(0xFFE9D9FF) else Color.Transparent)) { Text(stringResource(com.lumicat.app.R.string.capture_buttons)) }
                    OutlinedButton(onClick={scope.launch{prefs.captureMode("swipe")}},modifier=Modifier.weight(1f),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(pref.captureMode=="swipe") Color(0xFFE9D9FF) else Color.Transparent)) { Text(stringResource(com.lumicat.app.R.string.capture_swipe)) }
                }
                Text(stringResource(com.lumicat.app.R.string.capture_mode_help),fontSize=11.sp,color=Color.Gray)
                Text(stringResource(com.lumicat.app.R.string.camera_settings),fontWeight=FontWeight.SemiBold)
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.mirror_camera),Modifier.weight(1f)); Switch(pref.mirror,{ scope.launch { prefs.mirror(it) } }) }
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.grid),Modifier.weight(1f)); Switch(pref.grid,{ scope.launch { prefs.grid(it) } }) }
                Text(stringResource(com.lumicat.app.R.string.video_settings),fontWeight=FontWeight.SemiBold)
                var qMenu by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick={qMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.video_quality)} · ${pref.quality}p") }; DropdownMenu(expanded=qMenu,onDismissRequest={qMenu=false}) { listOf("720","1080","4K").forEach { DropdownMenuItem(text={Text(it)},onClick={qMenu=false;scope.launch{prefs.quality(it)}}) } } }
                Box { OutlinedButton(onClick={aspectMenu=true},Modifier.fillMaxWidth()) { Text("${stringResource(com.lumicat.app.R.string.video_aspect_ratio)} · ${pref.aspectRatio}") }; DropdownMenu(expanded=aspectMenu,onDismissRequest={aspectMenu=false}) { listOf("9:16","16:9","1:1","4:3","4:5","5:4","3:4","2:3","3:2").forEach { v->DropdownMenuItem(text={Text(v)},onClick={aspectMenu=false;scope.launch{prefs.aspectRatio(v)}}) } } }
                Text(stringResource(com.lumicat.app.R.string.drag_preview_hint),fontSize=11.sp,color=Color.Gray)
                OutlinedButton(onClick={showHelp=true;showSettings=false},Modifier.fillMaxWidth()) { Icon(Icons.Default.HelpOutline,null); Spacer(Modifier.width(8.dp)); Text(stringResource(com.lumicat.app.R.string.how_to_shoot)) }
                OutlinedButton(onClick={showAbout=true;showSettings=false},Modifier.fillMaxWidth()) { Icon(Icons.Default.Info,null); Spacer(Modifier.width(8.dp)); Text("${stringResource(com.lumicat.app.R.string.about)} · ${activity.appVersionName()}") }
                
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Button(onClick={activity.rateApp()},Modifier.weight(1f)) { Text(stringResource(com.lumicat.app.R.string.rate_app)) }; OutlinedButton(onClick={activity.email()},Modifier.weight(1f)) { Text(stringResource(com.lumicat.app.R.string.contact)) } }
                TextButton(onClick={showSettings=false},Modifier.align(Alignment.End)) { Text(stringResource(com.lumicat.app.R.string.close)) }
            }
            }
        }
        if(showColors) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(.18f)).clickable { showColors=false })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().clip(RoundedCornerShape(topStart=24.dp,topEnd=24.dp)).background(Color(0xFFF9F5FF)).clickable(enabled=false) {}.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) { Text(stringResource(com.lumicat.app.R.string.light_studio),fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f)); IconButton(onClick={showColors=false}) { Icon(Icons.Default.Close,null) } }
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) { presets.forEach { p -> Column(Modifier.weight(1f).clickable { light=p.color; val hsv=FloatArray(3); android.graphics.Color.colorToHSV(p.color.toArgb(),hsv); hue=hsv[0]; saturation=hsv[1] },horizontalAlignment=Alignment.CenterHorizontally) { Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(p.color).border(if(light==p.color) 2.dp else 0.dp,Color(0xFF8C55D8),RoundedCornerShape(9.dp))); Text(stringResource(when(p.name) { "Skin" -> com.lumicat.app.R.string.preset_skin; "Cool" -> com.lumicat.app.R.string.preset_cool; "Pink" -> com.lumicat.app.R.string.preset_pink; "Neutral" -> com.lumicat.app.R.string.preset_neutral; "Warm" -> com.lumicat.app.R.string.preset_warm; "Blue" -> com.lumicat.app.R.string.preset_blue; "Violet" -> com.lumicat.app.R.string.preset_violet; else -> com.lumicat.app.R.string.preset_sunset }),fontSize=9.sp,maxLines=1) } } }
                Text(stringResource(com.lumicat.app.R.string.professional_color_wheel),fontWeight=FontWeight.SemiBold)
                HueWheel(hue=hue,saturation=saturation,onChange={h,s->hue=h;saturation=s;light=Color.hsv(hue,saturation,brightness)})
                Text(stringResource(com.lumicat.app.R.string.hue),fontSize=12.sp); Slider(value=hue,onValueChange={hue=it;light=Color.hsv(hue,saturation,brightness)},valueRange=0f..360f)
                Text(stringResource(com.lumicat.app.R.string.saturation),fontSize=12.sp); Slider(value=saturation,onValueChange={saturation=it;light=Color.hsv(hue,saturation,brightness)},valueRange=0f..1f)
                Text(stringResource(com.lumicat.app.R.string.brightness),fontSize=12.sp); Slider(value=brightness,onValueChange={brightness=it;light=Color.hsv(hue,saturation,brightness).copy(alpha=1f);setBrightness(it)},valueRange=.1f..1f)
                Button(onClick={activity.donate()},Modifier.fillMaxWidth()) { Icon(Icons.Default.Favorite,null); Spacer(Modifier.width(8.dp)); Text(stringResource(com.lumicat.app.R.string.buy_coffee)) }
                Text(stringResource(com.lumicat.app.R.string.swipe_down_close),fontSize=11.sp,color=Color.Gray,modifier=Modifier.align(Alignment.CenterHorizontally))
            }
        }
        if(showOutputButton && !recording && !captureInProgress) Button(onClick={showOutputButton=false;activity.openOutput(outputKind)},modifier=Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end=14.dp,bottom=94.dp)) { Icon(Icons.Default.FolderOpen,null); Spacer(Modifier.width(6.dp)); Text(stringResource(com.lumicat.app.R.string.output_folder)) }
        if(showDonation) Box(Modifier.fillMaxSize().background(Color(0xF5100B20)),Alignment.Center) { Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp),modifier=Modifier.padding(28.dp)) { Image(painter=painterResource(com.lumicat.app.R.drawable.lumicat_icon_neon),contentDescription="lumiCat icon",modifier=Modifier.size(112.dp)); Text("lumiCat",fontSize=30.sp,fontWeight=FontWeight.ExtraBold,color=Color.White); Text(stringResource(com.lumicat.app.R.string.made_with_love),color=Color.White); Text("pointtech91@gmail.com",color=Color(0xFFB9A8D8)); Button(onClick={activity.donate()}) { Text(stringResource(com.lumicat.app.R.string.buy_coffee),fontWeight=FontWeight.Bold) }; Text(stringResource(com.lumicat.app.R.string.donation_thanks),color=Color.White.copy(.8f)); Text(stringResource(com.lumicat.app.R.string.camera_starting),color=Color.White.copy(.65f),fontSize=12.sp) } }
        if(showHelp) AlertDialog(onDismissRequest={showHelp=false},confirmButton={TextButton(onClick={showHelp=false}){Text(stringResource(com.lumicat.app.R.string.close))}},title={Text(stringResource(com.lumicat.app.R.string.how_to_shoot))},text={Text(stringResource(com.lumicat.app.R.string.help_text))})
        if(showAbout) AlertDialog(
            onDismissRequest={showAbout=false},
            confirmButton={TextButton(onClick={showAbout=false}){Text(stringResource(com.lumicat.app.R.string.close))}},
            title={Text(stringResource(com.lumicat.app.R.string.app_name),fontWeight=FontWeight.Bold)},
            text={
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp),modifier=Modifier.fillMaxWidth()) {
                    Image(painter=painterResource(com.lumicat.app.R.drawable.lumicat_icon_neon),contentDescription=stringResource(com.lumicat.app.R.string.app_name),modifier=Modifier.size(92.dp))
                    Text(stringResource(com.lumicat.app.R.string.about_version,activity.appVersionName(),activity.appBuildNumber()),fontWeight=FontWeight.SemiBold)
                    Text(stringResource(com.lumicat.app.R.string.about_rights),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    TextButton(onClick={activity.email()}) { Text("pointtech91@gmail.com") }
                }
            }
        )
    }
}


@Composable
private fun HueWheel(hue:Float,saturation:Float,onChange:(Float,Float)->Unit) {
    Canvas(Modifier.size(190.dp).pointerInput(Unit) {
        fun update(p:Offset) {
            val cx=size.width/2f; val cy=size.height/2f
            val dx=p.x-cx; val dy=p.y-cy
            var h=Math.toDegrees(atan2(dy.toDouble(),dx.toDouble())).toFloat()+90f
            if(h<0f) h+=360f
            val radius=kotlin.math.sqrt(dx*dx+dy*dy)
            val sat=(radius/(size.width*.46f)).coerceIn(.05f,1f)
            onChange(h,sat)
        }
        detectDragGestures(onDragStart={update(it)},onDrag={change,_->update(change.position);change.consume()})
    }) {
        val stroke=22.dp.toPx()
        for(i in 0 until 72) drawArc(Color.hsv(i*5f,1f,1f),i*5f-90f,5.5f,false,style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        val angle=Math.toRadians((hue-90f).toDouble())
        val radius=size.width*.38f
        val point=Offset(size.width/2f+cos(angle).toFloat()*radius,size.height/2f+sin(angle).toFloat()*radius)
        drawCircle(Color.White,stroke*.68f,point)
        drawCircle(Color.hsv(hue,saturation,1f),stroke*.48f,point)
        drawCircle(Color.hsv(hue,saturation,1f),size.width*.20f)
    }
}
