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
    fun setLensPreference(mode: String) {
        lensMode = when (mode) {
            CameraLensOption.MODE_STANDARD,
            CameraLensOption.MODE_ULTRAWIDE -> mode
            else -> CameraLensOption.MODE_AUTO
        }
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

    fun availableLensOptions(): List<CameraLensOption> {
        val result = mutableListOf(
            CameraLensOption(CameraLensOption.MODE_AUTO, "Auto (widest available)")
        )
        val lenses = queryBackLenses()
        for (lens in lenses) {
            val baseLabel = when (lens.mode) {
                CameraLensOption.MODE_ULTRAWIDE -> "Ultra-wide"
                else -> "Standard"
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
        if (result.size == 1) {
            result.add(CameraLensOption(CameraLensOption.MODE_STANDARD, "Standard (default)"))
        }
        return result
    }

    private fun resolveBackLens(): BackLens? {
        val lenses = queryBackLenses()
        if (lenses.isEmpty()) return null
        val preferred = when (lensMode) {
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

    suspend fun recordVideo(durationMs: Long = VIDEO_DURATION_MS): File? = suspendCancellableCoroutine { continuation ->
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
        val file = File(outputDir, "neruppu_video_${System.currentTimeMillis()}.mp4")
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
                    if (event.hasError()) {
                        Log.e("CameraManager", "VIDEO CAPTURE FAILED: ${event.error}", event.cause)
                        file.delete()
                        if (continuation.isActive) continuation.resume(null)
                    } else {
                        Log.i("CameraManager", "VIDEO SAVED: ${file.absolutePath}")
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
            currentLensMode == lensMode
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
                cameraProvider.unbindAll()
                imageAnalysis?.clearAnalyzer()
                imageAnalysis = null
                motionAnalyzer?.cleanup()
                motionAnalyzer = null
                
                val useCases = mutableListOf<androidx.camera.core.UseCase>()
                val resolvedBackLens = if (useFrontCamera) null else resolveBackLens()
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
                            Quality.SD,
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                        )
                    )
                    .build()
                videoCapture = VideoCapture.withOutput(recorder)
                useCases.add(videoCapture!!)

                val cameraSelector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    backCameraSelector(resolvedBackLens)
                }

                try {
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
                    }
                }
                
                isBound = true
                currentCameraSide = useFrontCamera
                currentLifecycleOwner = lifecycleOwner
                currentMotionAnalysisEnabled = enableMotionAnalysis
                currentSensitivity = sensitivity
                currentLensMode = lensMode
                Log.d("CameraManager", "CAMERA SYSTEM INITIALIZED BY SERVICE: Bound to $lifecycleOwner")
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
        val generation = ++cameraGeneration
        isBound = false
        currentCameraSide = null
        currentLifecycleOwner = null
        currentMotionAnalysisEnabled = null
        currentSensitivity = null
        currentLensMode = null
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
        currentMotionAnalysisEnabled = null
        currentSensitivity = null
        currentLensMode = null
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
    }
}
