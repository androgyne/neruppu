/*
 * Copyright (C) 2026 thamizh-root
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.havenapp.neruppu.data.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.util.SizeF
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.havenapp.neruppu.data.camera.analyzer.MotionAnalyzer
import org.havenapp.neruppu.data.camera.analyzer.ContextBatteryLevelProvider
import org.havenapp.neruppu.domain.model.CameraLensOption
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.math.atan
import kotlin.math.roundToInt

class CameraManager(private val context: Context) {

    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var motionAnalyzer: MotionAnalyzer? = null
    private var activeRecording: Recording? = null
    private var currentMotionAnalysisEnabled: Boolean? = null
    private var currentSensitivity: Int? = null
    private var cameraGeneration = 0L
    private var camera: Camera? = null
    private var currentLensMode: String? = null
    @Volatile var lensMode: String = CameraLensOption.MODE_AUTO
        private set
     
    private val mutex = Mutex()
    private val preRollCaptureMutex = Mutex()
    private val preRollScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile private var preRollRequested = false
    @Volatile private var preRollHold = false
    @Volatile private var preRollPaused = false
    private var preRollLoopJob: Job? = null
    private var preRollRecording: Recording? = null
    private var preRollActiveDeferred: CompletableDeferred<File?>? = null
    private var preRollSegmentFile: File? = null
    private var preRollSegmentStartElapsed = 0L
    @Volatile private var preRollGeneration = 0L
     
    var isBound = false
    var currentCameraSide: Boolean? = null
    var currentLifecycleOwner: LifecycleOwner? = null

    var sensitivityPref = 15f
    private var onMotionDetectedCallback: ((Double) -> Unit)? = null
    private var currentPreviewProvider: Preview.SurfaceProvider? = null
    private var previewSurfaceProvider: Preview.SurfaceProvider? = null

    

    fun getCameraProvider(callback: (ProcessCameraProvider) -> Unit) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                callback(cameraProviderFuture.get())
            } catch (e: Exception) {
                Log.e("CameraManager", "Error getting camera provider", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    suspend fun capturePhoto(): Uri? = mutex.withLock {
        val capture = imageCapture ?: run {
            Log.e("CameraManager", "Cannot capture: imageCapture is null. Camera might not be bound to service.")
            return null
        }
        
        return suspendCancellableCoroutine { continuation ->
            val name = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
                .format(System.currentTimeMillis())
            
            val outputDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val file = File(outputDir, "$name.jpg")
            val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()

            Log.d("CameraManager", "Taking picture for security event: ${file.name}")
            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        Log.i("CameraManager", "PHOTO SAVED: ${file.absolutePath}")
                        if (continuation.isActive) continuation.resume(Uri.fromFile(file))
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e("CameraManager", "CAPTURE FAILED: ${exception.message}", exception)
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            )
        }
    }

    fun getDifferenceMap(): Nothing? = null

    fun setLensPreference(mode: String) {
        lensMode = when (mode) {
            CameraLensOption.MODE_STANDARD,
            CameraLensOption.MODE_ULTRAWIDE,
            CameraLensOption.MODE_FRONT -> mode
            else -> CameraLensOption.MODE_AUTO
        }
    }

    fun setPreviewSurfaceProvider(provider: Preview.SurfaceProvider?) {
        previewSurfaceProvider = provider
    }

    private data class BackLens(
        val logicalId: String,
        val physicalId: String?,
        val mode: String,
        val focalLengthMm: Float,
        val fieldOfViewDegrees: Int?
    )

    private fun focalLengthOf(chars: CameraCharacteristics): Float? {
        return chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.filter { it > 0f }
            ?.minOrNull()
    }

    private fun fieldOfViewOf(chars: CameraCharacteristics, focalMm: Float): Int? {
        val sensorSize: SizeF = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
        val longSide = maxOf(sensorSize.width, sensorSize.height)
        if (longSide <= 0f || focalMm <= 0f) return null
        val degrees = Math.toDegrees((2.0 * atan(longSide / (2.0 * focalMm)))).toFloat()
        return degrees.roundToInt().takeIf { it in 1..179 }
    }

    private fun queryBackLenses(): List<BackLens> {
        val systemCameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager
            ?: return emptyList()
        return try {
            val ids = systemCameraManager.cameraIdList
            val backIds = ids.filter { id ->
                try {
                    systemCameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                } catch (_: Exception) {
                    false
                }
            }
            if (backIds.isEmpty()) return emptyList()

            var logicalId = backIds.first()
            var logicalChars = systemCameraManager.getCameraCharacteristics(logicalId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                for (id in backIds) {
                    val chars = systemCameraManager.getCameraCharacteristics(id)
                    if (!chars.physicalCameraIds.isNullOrEmpty()) {
                        logicalId = id
                        logicalChars = chars
                        break
                    }
                }
            }
            val logicalFocal = focalLengthOf(logicalChars) ?: return emptyList()
            val rawLenses = mutableListOf<Triple<String?, CameraCharacteristics, Float>>()
            val physicalIds: Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                logicalChars.physicalCameraIds
            } else {
                emptySet()
            }
            for (physicalId in physicalIds) {
                try {
                    val chars = systemCameraManager.getCameraCharacteristics(physicalId)
                    if (chars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
                    val focal = focalLengthOf(chars) ?: continue
                    rawLenses.add(Triple(physicalId, chars, focal))
                } catch (_: Exception) {
                }
            }
            if (rawLenses.isEmpty()) {
                rawLenses.add(Triple(null, logicalChars, logicalFocal))
            }
            val standardFocal = logicalFocal
            val byMode = LinkedHashMap<String, BackLens>()
            for ((physicalId, chars, focal) in rawLenses.sortedBy { it.third }) {
                val mode = if (focal < standardFocal * 0.75f) {
                    CameraLensOption.MODE_ULTRAWIDE
                } else {
                    CameraLensOption.MODE_STANDARD
                }
                if (byMode.containsKey(mode)) continue
                byMode[mode] = BackLens(
                    logicalId = logicalId,
                    physicalId = physicalId,
                    mode = mode,
                    focalLengthMm = focal,
                    fieldOfViewDegrees = fieldOfViewOf(chars, focal)
                )
            }
            val order = listOf(
                CameraLensOption.MODE_ULTRAWIDE,
                CameraLensOption.MODE_STANDARD
            )
            order.mapNotNull { byMode[it] }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query back camera lenses", e)
            emptyList()
        }
    }

    private fun queryFrontLens(): BackLens? {
        val systemCameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager
            ?: return null
        return try {
            val frontId = systemCameraManager.cameraIdList.firstOrNull { id ->
                runCatching {
                    systemCameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
                }.getOrDefault(false)
            } ?: return null
            val chars = systemCameraManager.getCameraCharacteristics(frontId)
            val focal = focalLengthOf(chars) ?: return null
            BackLens(
                logicalId = frontId,
                physicalId = null,
                mode = CameraLensOption.MODE_FRONT,
                focalLengthMm = focal,
                fieldOfViewDegrees = fieldOfViewOf(chars, focal)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query front camera", e)
            null
        }
    }

    fun availableLensOptions(): List<CameraLensOption> {
        val result = mutableListOf(
            CameraLensOption(CameraLensOption.MODE_AUTO, "Rear — Auto (widest available)")
        )
        val lenses = queryBackLenses()
        for (lens in lenses) {
            val baseLabel = when (lens.mode) {
                CameraLensOption.MODE_ULTRAWIDE -> "Rear — Ultra-wide"
                else -> "Rear — Standard"
            }
            val detail = lens.fieldOfViewDegrees?.let { "~$it°" }
                ?: String.format(Locale.US, "%.1f mm", lens.focalLengthMm)
            result.add(
                CameraLensOption(
                    mode = lens.mode,
                    label = "$baseLabel ($detail)",
                    focalLengthMm = lens.focalLengthMm,
                    fieldOfViewDegrees = lens.fieldOfViewDegrees
                )
            )
        }
        if (lenses.isEmpty()) {
            result.add(
                CameraLensOption(
                    mode = CameraLensOption.MODE_STANDARD,
                    label = "Rear — Standard (default)"
                )
            )
        }
        queryFrontLens()?.let { front ->
            val detail = front.fieldOfViewDegrees?.let { "~$it°" }
                ?: String.format(Locale.US, "%.1f mm", front.focalLengthMm)
            result.add(
                CameraLensOption(
                    mode = CameraLensOption.MODE_FRONT,
                    label = "Front — Selfie ($detail)",
                    focalLengthMm = front.focalLengthMm,
                    fieldOfViewDegrees = front.fieldOfViewDegrees
                )
            )
        }
        return result
    }

    private fun resolveBackLens(): BackLens? {
        val lenses = queryBackLenses()
        if (lenses.isEmpty()) return null
        val preferred = when (lensMode) {
            CameraLensOption.MODE_FRONT -> return null
            CameraLensOption.MODE_ULTRAWIDE -> lenses.firstOrNull { it.mode == CameraLensOption.MODE_ULTRAWIDE }
            CameraLensOption.MODE_STANDARD -> lenses.firstOrNull { it.mode == CameraLensOption.MODE_STANDARD }
            else -> null
        }
        return preferred ?: lenses.minByOrNull { it.focalLengthMm }
    }

    private fun backCameraSelector(lens: BackLens?): CameraSelector {
        return try {
            if (lens == null) return CameraSelector.DEFAULT_BACK_CAMERA
            Log.i(
                TAG,
                "Back camera lens preference=$lensMode -> mode=${lens.mode} " +
                    "logical=${lens.logicalId} physical=${lens.physicalId ?: "logical"} " +
                    "focal=${lens.focalLengthMm}mm fov=${lens.fieldOfViewDegrees ?: "?"}°"
            )
            val builder = CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .addCameraFilter(CameraFilter { cameraInfos ->
                    val matching = cameraInfos.filter { info ->
                        try {
                            Camera2CameraInfo.from(info).cameraId == lens.logicalId
                        } catch (_: Exception) {
                            false
                        }
                    }
                    matching.ifEmpty { cameraInfos.filter { it.lensFacing == CameraSelector.LENS_FACING_BACK } }
                })
            builder.build()
        } catch (e: Exception) {
            Log.w(TAG, "Lens selector unavailable, using default back camera", e)
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    fun setTorch(enabled: Boolean): Boolean {
        val boundCamera = camera ?: return false
        return try {
            if (!boundCamera.cameraInfo.hasFlashUnit()) return false
            boundCamera.cameraControl.enableTorch(enabled)
            true
        } catch (e: Exception) {
            Log.w("CameraManager", "Unable to toggle torch", e)
            false
        }
    }

    suspend fun recordVideo(durationMs: Long = VIDEO_DURATION_MS): File? {
        if (preRollRecording != null) {
            Log.w(TAG, "Video recording already active (pre-roll)")
            return null
        }
        val rawFile = suspendCancellableCoroutine<File?> { continuation ->
            val capture = videoCapture
            if (capture == null || !isBound) {
                Log.e("CameraManager", "Cannot record video: camera or VideoCapture not bound")
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            if (activeRecording != null) {
                Log.w("CameraManager", "Video recording already active")
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            val outputDir = File(context.filesDir, "captures").apply { mkdirs() }
            val file = File(outputDir, "neruppu_raw_${System.currentTimeMillis()}.mp4")
            val outputOptions = FileOutputOptions.Builder(file)
                .setDurationLimitMillis(durationMs)
                .build()

            val pendingRecording = try {
                capture.output.prepareRecording(context, outputOptions).apply {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        withAudioEnabled()
                    }
                }
            } catch (e: Exception) {
                Log.e("CameraManager", "Failed to prepare video recording", e)
                file.delete()
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            try {
                val recording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
                    if (event is VideoRecordEvent.Finalize) {
                        activeRecording = null
                        val durationReached = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                        if (event.hasError() && !durationReached) {
                            Log.e("CameraManager", "VIDEO CAPTURE FAILED: ${event.error}", event.cause)
                            file.delete()
                            if (continuation.isActive) continuation.resume(null)
                        } else if (!file.exists() || file.length() == 0L) {
                            Log.e("CameraManager", "VIDEO RAW FILE EMPTY: ${file.absolutePath}")
                            file.delete()
                            if (continuation.isActive) continuation.resume(null)
                        } else {
                            Log.i("CameraManager", "VIDEO RAW SAVED: ${file.absolutePath} (${file.length()} bytes)")
                            if (continuation.isActive) continuation.resume(file)
                        }
                    }
                }
                activeRecording = recording
                continuation.invokeOnCancellation {
                    Log.d("CameraManager", "Video recording cancelled")
                    try {
                        activeRecording?.close()
                    } catch (_: Exception) {
                    }
                    activeRecording = null
                    file.delete()
                }
            } catch (e: Exception) {
                Log.e("CameraManager", "Failed to start video recording", e)
                file.delete()
                if (continuation.isActive) continuation.resume(null)
            }
        } ?: return null

        val finalFile = File(rawFile.parentFile, rawFile.name.replace("neruppu_raw_", "neruppu_video_"))
        return withContext(Dispatchers.IO) {
            val transcoded = runCatching {
                HevcVideoTranscoder.transcode(rawFile, finalFile)
            }.getOrDefault(false)
            if (transcoded) {
                rawFile.delete()
                Log.i("CameraManager", "VIDEO TRANSCODED: ${finalFile.absolutePath} (${finalFile.length()} bytes)")
                finalFile
            } else {
                Log.w("CameraManager", "Video transcode failed, keeping raw capture")
                if (rawFile.renameTo(finalFile)) finalFile else rawFile
            }
        }
    }

    fun setPreRollActive(active: Boolean) {
        if (active == preRollRequested) {
            if (active) maybeStartPreRoll()
            return
        }
        preRollRequested = active
        if (active) {
            maybeStartPreRoll()
        } else {
            haltPreRoll()
        }
    }

    private fun haltPreRoll() {
        preRollGeneration++
        preRollHold = false
        preRollPaused = false
        preRollLoopJob?.cancel()
        preRollLoopJob = null
        val rec = preRollRecording
        preRollRecording = null
        try {
            rec?.stop()
        } catch (_: Exception) {
        }
        preRollActiveDeferred = null
        preRollSegmentFile?.delete()
        preRollSegmentFile = null
    }

    private fun maybeStartPreRoll() {
        if (!preRollRequested || !isBound || videoCapture == null) return
        if (preRollLoopJob?.isActive == true) return
        preRollLoopJob = preRollScope.launch {
            while (isActive && preRollRequested && isBound) {
                if (preRollPaused) {
                    delay(100)
                    continue
                }
                val capture = videoCapture ?: break
                val segmentGen = ++preRollGeneration
                val outputDir = File(context.filesDir, "captures").apply { mkdirs() }
                val file = File(outputDir, "neruppu_preroll_${System.currentTimeMillis()}.mp4")
                val deferred = CompletableDeferred<File?>()
                val started = CompletableDeferred<Unit>()
                preRollActiveDeferred = deferred
                preRollSegmentFile = file
                preRollSegmentStartElapsed = SystemClock.elapsedRealtime()
                val outputOptions = FileOutputOptions.Builder(file).build()
                val pending = try {
                    // Video-only pre-roll: leaves the microphone free for acoustic monitoring.
                    capture.output.prepareRecording(context, outputOptions)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to prepare pre-roll recording", e)
                    file.delete()
                    delay(1000)
                    continue
                }
                val recording = try {
                    pending.start(ContextCompat.getMainExecutor(context)) { event ->
                        if (segmentGen != preRollGeneration) return@start
                        when (event) {
                            is VideoRecordEvent.Start -> {
                                if (preRollSegmentFile == file) {
                                    preRollSegmentStartElapsed = SystemClock.elapsedRealtime()
                                }
                                started.complete(Unit)
                            }
                            is VideoRecordEvent.Finalize -> {
                                if (preRollRecording != null) preRollRecording = null
                                val durationReached = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                                val ok = (!event.hasError() || durationReached) && file.exists() && file.length() > 0L
                                if (!ok) file.delete()
                                deferred.complete(if (ok) file else null)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to start pre-roll recording", e)
                    file.delete()
                    delay(1000)
                    continue
                }
                preRollRecording = recording
                withTimeoutOrNull(2000) { started.await() }
                var waited = 0L
                while (isActive && !deferred.isCompleted && !preRollPaused) {
                    if (!preRollHold && waited >= PRE_ROLL_SEGMENT_MS) {
                        try {
                            recording.stop()
                        } catch (_: Exception) {
                        }
                        break
                    }
                    delay(100)
                    waited += 100
                }
                val finished = withTimeoutOrNull(4000) { deferred.await() }
                if (preRollRecording === recording) preRollRecording = null
                if (preRollActiveDeferred === deferred) preRollActiveDeferred = null
                if (segmentGen != preRollGeneration) {
                    finished?.delete()
                    break
                }
                if (finished != null && !preRollPaused && preRollRequested) {
                    // Normal rotation: only the live segment is needed.
                    finished.delete()
                }
                if (!preRollRequested || !isBound) break
            }
        }
    }

    suspend fun capturePreRollClip(
        eventElapsedMs: Long,
        preMs: Long = PRE_ROLL_MS,
        postMs: Long = VIDEO_DURATION_MS
    ): File? = preRollCaptureMutex.withLock {
        if (!preRollRequested || !isBound || videoCapture == null || preRollLoopJob?.isActive != true) {
            return@withLock recordVideo(postMs)
        }
        preRollHold = true
        val waitMs = (eventElapsedMs + postMs) - SystemClock.elapsedRealtime()
        if (waitMs > 0) delay(waitMs)
        preRollPaused = true
        val deferred = preRollActiveDeferred
        val segStart = preRollSegmentStartElapsed
        val rec = preRollRecording
        try {
            rec?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Failed stopping pre-roll segment", e)
        }
        val raw = withTimeoutOrNull(4000) { deferred?.await() } ?: run {
            val f = preRollSegmentFile
            if (f?.exists() == true && f.length() > 0L) f else null
        }
        preRollHold = false
        if (!preRollRequested || !isBound) {
            preRollPaused = false
            return@withLock null
        }
        if (raw == null) {
            Log.w(TAG, "Pre-roll segment unavailable, falling back to on-demand recording")
            val fallback = recordVideo(postMs)
            preRollPaused = false
            return@withLock fallback
        }
        val startOffsetMs = (eventElapsedMs - preMs - 250L - segStart).coerceAtLeast(0L)
        val outputDir = raw.parentFile ?: File(context.filesDir, "captures")
        val finalFile = File(outputDir, "neruppu_video_${System.currentTimeMillis()}.mp4")
        Log.i(
            TAG,
            "PRE-ROLL CLIP: raw=${raw.name} age=${SystemClock.elapsedRealtime() - segStart}ms startOffset=${startOffsetMs}ms"
        )
        val result = withContext(Dispatchers.IO) {
            val transcoded = runCatching {
                HevcVideoTranscoder.transcode(raw, finalFile, startOffsetMs)
            }.getOrDefault(false)
            if (transcoded) {
                raw.delete()
                Log.i(TAG, "VIDEO TRANSCODED (pre-roll): ${finalFile.absolutePath} (${finalFile.length()} bytes)")
                finalFile
            } else {
                Log.w(TAG, "Pre-roll transcode failed, keeping raw capture")
                val fallback = File(outputDir, "neruppu_video_${System.currentTimeMillis()}.mp4")
                if (raw.renameTo(fallback)) fallback else raw
            }
        }
        preRollActiveDeferred = null
        preRollSegmentFile = null
        preRollPaused = false
        result
    }


    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        useFrontCamera: Boolean,
        sensitivity: Int = 15,
        enableMotionAnalysis: Boolean = true,
        onMotionDetected: (Double) -> Unit
    ) {
        if (isBound &&
            currentCameraSide == useFrontCamera &&
            currentLifecycleOwner == lifecycleOwner &&
            currentMotionAnalysisEnabled == enableMotionAnalysis &&
            currentSensitivity == sensitivity &&
            currentLensMode == lensMode &&
            currentPreviewProvider === previewSurfaceProvider
        ) {
            Log.d("CameraManager", "Camera already bound to service lifecycle. Keeping active.")
            return
        }
        
        sensitivityPref = sensitivity.toFloat()
        onMotionDetectedCallback = onMotionDetected
        val generation = ++cameraGeneration

        getCameraProvider { cameraProvider ->
            if (generation != cameraGeneration) {
                Log.d("CameraManager", "Ignoring stale camera bind")
                return@getCameraProvider
            }
            try {
                if (cameraExecutor.isShutdown) {
                    cameraExecutor = Executors.newSingleThreadExecutor()
                }
                haltPreRoll()
                cameraProvider.unbindAll()
                imageAnalysis?.clearAnalyzer()
                imageAnalysis = null
                motionAnalyzer?.cleanup()
                motionAnalyzer = null
                
                val useCases = mutableListOf<androidx.camera.core.UseCase>()
                val resolvedBackLens = if (useFrontCamera || lensMode == CameraLensOption.MODE_FRONT) null else resolveBackLens()
                val physicalCameraId = resolvedBackLens?.physicalId
                    ?.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && it.isNotEmpty() && it != resolvedBackLens.logicalId }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER
                        )
                    )
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                
                val analysisResolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER
                        )
                    )
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()

                val imageCaptureBuilder = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(resolutionSelector)
                if (physicalCameraId != null) {
                    Camera2Interop.Extender(imageCaptureBuilder).setPhysicalCameraId(physicalCameraId)
                }
                imageCapture = imageCaptureBuilder.build()
                useCases.add(imageCapture!!)

                previewSurfaceProvider?.let { provider ->
                    val preview = Preview.Builder().build()
                    preview.setSurfaceProvider(provider)
                    useCases.add(preview)
                }

                if (enableMotionAnalysis) {
                    motionAnalyzer = MotionAnalyzer(
                        onMotionDetected,
                        sensitivity,
                        ContextBatteryLevelProvider(context)
                    )
                    val analysisBuilder = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setResolutionSelector(analysisResolutionSelector)
                    if (physicalCameraId != null) {
                        Camera2Interop.Extender(analysisBuilder).setPhysicalCameraId(physicalCameraId)
                    }
                    imageAnalysis = analysisBuilder.build().also {
                        it.setAnalyzer(cameraExecutor, motionAnalyzer!!)
                    }
                    useCases.add(imageAnalysis!!)
                }

                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(
                            Quality.HD,
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                        )
                    )
                    .setTargetVideoEncodingBitRate(VIDEO_TARGET_BITRATE_BPS)
                    .build()
                videoCapture = VideoCapture.withOutput(recorder)
                useCases.add(videoCapture!!)

                val cameraSelector = if (useFrontCamera || lensMode == CameraLensOption.MODE_FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    backCameraSelector(resolvedBackLens)
                }

                var bound = false
                var lastBindError: Exception? = null
                try {
                    camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        *useCases.toTypedArray()
                    )
                    bound = true
                } catch (firstBindError: Exception) {
                    lastBindError = firstBindError
                    if (videoCapture != null) {
                        Log.w("CameraManager", "Binding with VideoCapture failed, retrying without video", firstBindError)
                        useCases.removeAll { it === videoCapture }
                        videoCapture = null
                        try {
                            camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                *useCases.toTypedArray()
                            )
                            bound = true
                        } catch (withoutVideoError: Exception) {
                            lastBindError = withoutVideoError
                        }
                    }
                    if (!bound && !useFrontCamera && cameraSelector != CameraSelector.DEFAULT_BACK_CAMERA) {
                        Log.w("CameraManager", "Selected lens bind failed, retrying default back camera", lastBindError)
                        try {
                            camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                *useCases.toTypedArray()
                            )
                            bound = true
                        } catch (defaultCameraError: Exception) {
                            lastBindError = defaultCameraError
                        }
                    }
                    if (!bound) throw lastBindError ?: firstBindError
                }
                
                isBound = true
                currentCameraSide = useFrontCamera
                currentLifecycleOwner = lifecycleOwner
                currentMotionAnalysisEnabled = enableMotionAnalysis
                currentSensitivity = sensitivity
                currentLensMode = lensMode
                currentPreviewProvider = previewSurfaceProvider
                Log.d("CameraManager", "CAMERA SYSTEM INITIALIZED BY SERVICE: Bound to $lifecycleOwner")
                maybeStartPreRoll()
            } catch (exc: Exception) {
                Log.e("CameraManager", "CRITICAL: Service-side camera binding failed", exc)
                isBound = false
                currentMotionAnalysisEnabled = null
                currentSensitivity = null
                currentLensMode = null
                camera = null
            }
        }
    }


    fun unbind() {
        preRollRequested = false
        haltPreRoll()
        val generation = ++cameraGeneration
        isBound = false
        currentCameraSide = null
        currentLifecycleOwner = null
        currentMotionAnalysisEnabled = null
        currentSensitivity = null
        currentLensMode = null
        currentPreviewProvider = null
        setTorch(false)
        camera = null
        getCameraProvider { cameraProvider ->
            if (generation != cameraGeneration) {
                Log.d("CameraManager", "Ignoring stale camera unbind")
                return@getCameraProvider
            }
            try {
                activeRecording?.close()
            } catch (_: Exception) {
            }
            activeRecording = null
            cameraProvider.unbindAll()
            currentPreviewProvider = null
            imageCapture = null
            imageAnalysis?.clearAnalyzer()
            imageAnalysis = null
            videoCapture = null
            motionAnalyzer?.cleanup()
            motionAnalyzer = null
            if (!cameraExecutor.isShutdown) {
                cameraExecutor.shutdown()
            }
            Log.d("CameraManager", "Camera system released")
        }
    }

    fun release() {
        preRollRequested = false
        haltPreRoll()
        currentMotionAnalysisEnabled = null
        currentSensitivity = null
        currentLensMode = null
        currentPreviewProvider = null
        setTorch(false)
        camera = null
        try {
            activeRecording?.close()
        } catch (_: Exception) {
        }
        activeRecording = null
        if (!cameraExecutor.isShutdown) {
            cameraExecutor.shutdown()
        }
    }

    companion object {
        private const val TAG = "CameraManager"
        const val VIDEO_DURATION_MS = 10_000L
        const val PRE_ROLL_MS = 2_000L
        private const val PRE_ROLL_SEGMENT_MS = 60_000L
        const val VIDEO_TARGET_BITRATE_BPS = 1_500_000
    }
}
