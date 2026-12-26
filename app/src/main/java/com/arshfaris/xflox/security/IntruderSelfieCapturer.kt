package com.arshfaris.xflox.security

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

data class IntruderCaptureResult(
    val savedUri: String,
    val locationLabel: String
)

object IntruderSelfieCapturer {

    private fun isEmulatorDevice(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.US)
        val model = Build.MODEL.orEmpty().lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.US)
        val product = Build.PRODUCT.orEmpty().lowercase(Locale.US)
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("emulator") ||
            model.contains("android sdk") ||
            model.contains("sdk_gphone") ||
            manufacturer.contains("genymotion") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator")
    }

    suspend fun captureFrontSelfie(
        context: Context,
        lifecycleOwner: LifecycleOwner
    ): Result<IntruderCaptureResult> {
        val permissionGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!permissionGranted) {
            return Result.failure(SecurityException("Camera permission missing"))
        }
        if (isEmulatorDevice()) {
            return Result.failure(IllegalStateException("Camera unavailable on emulator"))
        }

        val executor = ContextCompat.getMainExecutor(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "XFLOX_SECURITY_$stamp.jpg"

        return withTimeoutOrNull(4500L) {
            suspendCancellableCoroutine { continuation ->
                val providerFuture = ProcessCameraProvider.getInstance(context)
                var providerRef: ProcessCameraProvider? = null
                continuation.invokeOnCancellation {
                    runCatching { providerRef?.unbindAll() }
                }

                providerFuture.addListener({
                    if (!continuation.isActive) return@addListener
                    val provider = runCatching { providerFuture.get() }.getOrElse { err ->
                        if (continuation.isActive) continuation.resume(Result.failure(err))
                        return@addListener
                    }
                    providerRef = provider

                    val captureUseCase = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                        .build()

                    try {
                        provider.unbindAll()
                        val lens = when {
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            else -> {
                                if (continuation.isActive) {
                                    continuation.resume(Result.failure(IllegalStateException("No camera hardware available")))
                                }
                                return@addListener
                            }
                        }
                        provider.bindToLifecycle(lifecycleOwner, lens, captureUseCase)

                        val target = buildOutputOptions(context, fileName)
                        captureUseCase.takePicture(
                            target.first,
                            executor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                                    runCatching { provider.unbindAll() }
                                    val uriText = results.savedUri?.toString().orEmpty()
                                    if (continuation.isActive) {
                                        continuation.resume(
                                            Result.success(
                                                IntruderCaptureResult(
                                                    savedUri = uriText,
                                                    locationLabel = target.second
                                                )
                                            )
                                        )
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    runCatching { provider.unbindAll() }
                                    if (continuation.isActive) {
                                        continuation.resume(Result.failure(exception))
                                    }
                                }
                            }
                        )
                    } catch (err: Exception) {
                        runCatching { provider.unbindAll() }
                        if (continuation.isActive) continuation.resume(Result.failure(err))
                    }
                }, executor)
            }
        } ?: Result.failure(IllegalStateException("Camera capture timed out"))
    }

    private fun buildOutputOptions(
        context: Context,
        fileName: String
    ): Pair<ImageCapture.OutputFileOptions, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val metadata = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Xflox_Security"
                )
            }
            val options = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                metadata
            ).build()
            return options to "Pictures/Xflox_Security/$fileName"
        }

        val folder = File(
            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
            "Xflox_Security"
        ).apply { mkdirs() }
        val photoFile = File(folder, fileName)
        return ImageCapture.OutputFileOptions.Builder(photoFile).build() to photoFile.absolutePath
    }
}
