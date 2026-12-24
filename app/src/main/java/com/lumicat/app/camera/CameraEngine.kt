package com.lumicat.app.camera

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executor

class CameraEngine(private val context: Context, private val owner: LifecycleOwner) {
    var imageCapture: ImageCapture? = null
        private set
    var videoCapture: VideoCapture<Recorder>? = null
        private set
    private var recording: Recording? = null
    private var selector = CameraSelector.DEFAULT_FRONT_CAMERA
    private val executor: Executor = ContextCompat.getMainExecutor(context)

    fun bind(preview: Preview, quality: String, aspectRatio: String = "9:16", onReady: (Boolean, String?) -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                val ratio = if (aspectRatio == "4:3") AspectRatio.RATIO_4_3 else AspectRatio.RATIO_16_9
                val capture = ImageCapture.Builder().setTargetAspectRatio(ratio).setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                val q = when (quality) { "720" -> Quality.HD; "4K" -> Quality.UHD; else -> Quality.FHD }
                val recorder = Recorder.Builder().setAspectRatio(ratio).setQualitySelector(QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))).build()
                val video = VideoCapture.withOutput(recorder)
                provider.unbindAll()
                provider.bindToLifecycle(owner, selector, preview, capture, video)
                imageCapture = capture; videoCapture = video
                onReady(true, null)
            } catch (e: Exception) { onReady(false, e.localizedMessage ?: context.getString(com.lumicat.app.R.string.camera_busy)) }
        }, executor)
    }

    fun toggleCamera(preview: Preview, quality: String, aspectRatio: String = "9:16", onReady: (Boolean, String?) -> Unit) {
        selector = if (selector == CameraSelector.DEFAULT_FRONT_CAMERA) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        bind(preview, quality, aspectRatio, onReady)
    }
    fun isFront() = selector == CameraSelector.DEFAULT_FRONT_CAMERA

    fun takePhoto(onResult: (Boolean, String?) -> Unit) {
        val capture = imageCapture ?: return onResult(false, context.getString(com.lumicat.app.R.string.camera_not_ready))
        val name = "lumiCat_${stamp()}.jpg"
        val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg"); if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/lumiCat") }
        val options = ImageCapture.OutputFileOptions.Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build()
        capture.takePicture(options, executor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) = onResult(true, context.getString(com.lumicat.app.R.string.photo_saved))
            override fun onError(exception: ImageCaptureException) = onResult(false, exception.localizedMessage)
        })
    }

    fun startVideo(audioEnabled: Boolean = false, onResult: (Boolean, String?) -> Unit) {
        val video = videoCapture ?: return onResult(false, context.getString(com.lumicat.app.R.string.camera_not_ready))
        if (recording != null) return
        val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, "lumiCat_${stamp()}.mp4"); put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4"); if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/lumiCat") }
        val options = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build()
        val pending = video.output.prepareRecording(context, options)
        if (audioEnabled) pending.withAudioEnabled()
        recording = pending.start(executor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onResult(true, context.getString(com.lumicat.app.R.string.recording_status))
                is VideoRecordEvent.Finalize -> { recording = null; onResult(!event.hasError(), if (event.hasError()) context.getString(com.lumicat.app.R.string.video_save_failed) else context.getString(com.lumicat.app.R.string.video_saved)) }
            }
        }
    }
    fun stopVideo() { recording?.stop() }
    fun isRecording() = recording != null
    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
