/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.hanan_bhatti.cobalt.util.MediaProjectionCache

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var screenRecorder: MediaRecorder? = null
    private var muxerRecorder: com.hanan_bhatti.cobalt.media.ScreenAudioMuxerRecorder? = null
    private var screenRecordFile: java.io.File? = null
    private var isScreenRecording = false
    private var handlerThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private val timeoutHandler = Handler(android.os.Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.hanan_bhatti.cobalt.util.AppLanguageManager.wrapContext(newBase))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        handlerThread = HandlerThread("ScreenCaptureThread").apply { start() }
        backgroundHandler = Handler(handlerThread!!.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP_SCREEN_RECORD) {
            backgroundHandler?.post { stopScreenRecordingAndNotify() } ?: stopScreenRecordingAndNotify()
            return START_NOT_STICKY
        }

        var resultCode = intent?.getIntExtra("result_code", 0) ?: 0
        var resultData = intent?.let {
            androidx.core.content.IntentCompat.getParcelableExtra(it, "result_data", Intent::class.java)
        }

        if (resultCode == 0 || resultData == null) {
            // Retrieve from persistent token cache
            resultCode = MediaProjectionCache.resultCode
            resultData = MediaProjectionCache.resultData
        } else {
            // Cache the newly granted token
            MediaProjectionCache.resultCode = resultCode
            MediaProjectionCache.resultData = resultData
        }

        if (resultCode != 0 && resultData != null) {
            val notification = buildNotification()
            val recordMic = intent?.getBooleanExtra(EXTRA_RECORD_MIC, false) == true
            val recordSystem = intent?.getBooleanExtra(EXTRA_RECORD_SYSTEM_AUDIO, false) == true
            val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                var fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                if (action == ACTION_START_SCREEN_RECORD && recordMic && hasMicPerm) {
                    fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            if (action == ACTION_START_SCREEN_RECORD) {
                backgroundHandler?.post { startScreenRecording(resultCode, resultData, recordMic, recordSystem) }
                    ?: startScreenRecording(resultCode, resultData, recordMic, recordSystem)
            } else {
                captureScreen(resultCode, resultData, saveToFile = (action == ACTION_CAPTURE_SCREENSHOT))
            }
        } else {
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun captureScreen(resultCode: Int, resultData: Intent, saveToFile: Boolean = false) {
        val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        
        try {
            // Use active MediaProjection if alive, otherwise create a new one from cached token
            var activeProj = MediaProjectionCache.activeMediaProjection
            if (activeProj == null) {
                activeProj = mediaProjectionManager.getMediaProjection(resultCode, resultData)
                MediaProjectionCache.activeMediaProjection = activeProj
            }
            mediaProjection = activeProj

            // Register callback required by Android 14+ (SDK 34+) to avoid IllegalStateException
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                try {
                    mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            super.onStop()
                            MediaProjectionCache.activeMediaProjection = null
                            cleanup()
                        }
                    }, Handler(android.os.Looper.getMainLooper()))
                } catch (e: Exception) {
                    // Ignore registration if already registered or failed
                }
            }

            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "ScreenCaptureVirtualDisplay",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader!!.surface,
                null,
                backgroundHandler
            )

            var frameCaptured = false
            timeoutRunnable = Runnable {
                if (!frameCaptured) {
                    frameCaptured = true
                    if (saveToFile) {
                        sendBroadcast(Intent(ACTION_SCREENSHOT_FAILED).setPackage(packageName))
                    } else {
                        callback?.onError(getString(R.string.toast_ocr_capture_activity_screen_capture_timed_out_try_again))
                    }
                    cleanup()
                    stopSelf()
                }
            }
            timeoutHandler.postDelayed(timeoutRunnable!!, CAPTURE_TIMEOUT_MS)

            imageReader!!.setOnImageAvailableListener({ reader ->
                if (frameCaptured) return@setOnImageAvailableListener
                val image = reader.acquireLatestImage()
                if (image != null) {
                    frameCaptured = true
                    timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width

                    val bitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.copyPixelsFromBuffer(buffer)
                    image.close()

                    val cleanBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, height)
                    
                    capturedBitmap = cleanBitmap
                    if (saveToFile) {
                        try {
                            val dir = java.io.File(filesDir, "captured_screenshots").apply { mkdirs() }
                            val outFile = java.io.File(dir, "shot_${System.currentTimeMillis()}.png")
                            java.io.FileOutputStream(outFile).use { out ->
                                cleanBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                            }
                            sendBroadcast(
                                Intent(ACTION_SCREENSHOT_READY)
                                    .setPackage(packageName)
                                    .putExtra(EXTRA_FILE_PATH, outFile.absolutePath)
                            )
                        } catch (_: Exception) {
                        }
                    } else {
                        callback?.onBitmapCaptured(cleanBitmap)
                    }

                    cleanup()
                    stopSelf()
                }
            }, backgroundHandler)

        } catch (e: Exception) {
            timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
            com.hanan_bhatti.cobalt.util.SafeLogger.e("ScreenCaptureService", "Screen capture failed", e)
            if (saveToFile) {
                sendBroadcast(Intent(ACTION_SCREENSHOT_FAILED).setPackage(packageName))
            } else {
                callback?.onError(getString(R.string.capture_screen_capture_failed))
            }
            cleanup()
            stopSelf()
        }
    }

    private fun resolveRecordingSize(rawWidth: Int, rawHeight: Int): Pair<Int, Int> {
        val caps = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .firstOrNull { it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) } }
                ?.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                ?.videoCapabilities
        } catch (_: Exception) {
            null
        }
        val alignW = (caps?.widthAlignment ?: 16).coerceAtLeast(16)
        val alignH = (caps?.heightAlignment ?: 16).coerceAtLeast(16)
        val maxW = (caps?.supportedWidths?.upper ?: 1920).coerceAtMost(1920)
        val maxH = (caps?.supportedHeights?.upper ?: 1920).coerceAtMost(1920)

        var scale = minOf(1f, maxW.toFloat() / rawWidth.coerceAtLeast(1), maxH.toFloat() / rawHeight.coerceAtLeast(1))
        // Also cap long edge to 1280 when no hardware encoder cap is stricter, for reliable MediaRecorder performance.
        val longEdge = maxOf(rawWidth, rawHeight)
        if (longEdge * scale > 1280f) {
            scale = minOf(scale, 1280f / longEdge)
        }
        for (attempt in 0 until 6) {
            val w = (((rawWidth * scale).toInt() / alignW) * alignW).coerceAtLeast(alignW)
            val h = (((rawHeight * scale).toInt() / alignH) * alignH).coerceAtLeast(alignH)
            if (caps == null || caps.isSizeSupported(w, h)) {
                return w to h
            }
            scale *= 0.75f
        }
        return ((720 / alignW) * alignW).coerceAtLeast(alignW) to ((1280 / alignH) * alignH).coerceAtLeast(alignH)
    }

    private fun startScreenRecording(
        resultCode: Int,
        resultData: Intent,
        recordMic: Boolean = false,
        recordSystemAudio: Boolean = false
    ) {
        if (isScreenRecording) return
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val metrics = resources.displayMetrics
        val (width, height) = resolveRecordingSize(metrics.widthPixels, metrics.heightPixels)
        val density = metrics.densityDpi

        val dir = java.io.File(filesDir, "captured_videos").apply { mkdirs() }
        val file = java.io.File(dir, "rec_${System.currentTimeMillis()}.mp4")
        screenRecordFile = file

        val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val useMic = recordMic && hasMicPerm
        val useSystem = recordSystemAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        try {
            var activeProj = MediaProjectionCache.activeMediaProjection
            if (activeProj == null) {
                activeProj = mpm.getMediaProjection(resultCode, resultData)
                MediaProjectionCache.activeMediaProjection = activeProj
            }
            mediaProjection = activeProj
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() {
                        super.onStop()
                        if (isScreenRecording) {
                            backgroundHandler?.post { stopScreenRecordingAndNotify() } ?: stopScreenRecordingAndNotify()
                        }
                    }
                }, backgroundHandler)
            }

            if (useSystem && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mediaProjection != null) {
                val muxer = com.hanan_bhatti.cobalt.media.ScreenAudioMuxerRecorder(
                    mediaProjection = mediaProjection!!,
                    width = width,
                    height = height,
                    outputFile = file,
                    includeMic = useMic
                )
                val surface = muxer.prepare()
                virtualDisplay = mediaProjection?.createVirtualDisplay(
                    "CobaltScreenRecord",
                    width,
                    height,
                    density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    surface,
                    null,
                    backgroundHandler
                )
                muxer.start()
                muxerRecorder = muxer
            } else {
                val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(this)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                mr.apply {
                    if (useMic) setAudioSource(MediaRecorder.AudioSource.MIC)
                    setVideoSource(MediaRecorder.VideoSource.SURFACE)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    if (useMic) {
                        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        setAudioSamplingRate(44_100)
                        setAudioEncodingBitRate(128_000)
                    }
                    setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                    setVideoSize(width, height)
                    setVideoFrameRate(30)
                    setVideoEncodingBitRate(4_000_000)
                    setOutputFile(file.absolutePath)
                    prepare()
                }
                virtualDisplay = mediaProjection?.createVirtualDisplay(
                    "CobaltScreenRecord",
                    width,
                    height,
                    density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    mr.surface,
                    null,
                    backgroundHandler
                )
                mr.start()
                screenRecorder = mr
            }
            isScreenRecording = true
            sendBroadcast(Intent(ACTION_SCREEN_RECORD_STARTED).setPackage(packageName))
        } catch (e: Exception) {
            com.hanan_bhatti.cobalt.util.SafeLogger.e("ScreenCaptureService", "Screen record failed", e)
            sendBroadcast(Intent(ACTION_SCREEN_RECORD_FAILED).setPackage(packageName))
            stopScreenRecordingAndNotify()
        }
    }

    private fun stopScreenRecordingAndNotify() {
        isScreenRecording = false
        try {
            muxerRecorder?.stop()
        } catch (_: Exception) {
        }
        muxerRecorder = null
        try {
            screenRecorder?.stop()
        } catch (_: Exception) {
        }
        try {
            screenRecorder?.reset()
            screenRecorder?.release()
        } catch (_: Exception) {
        }
        screenRecorder = null
        val saved = screenRecordFile?.takeIf { it.exists() && it.length() > 0L }
        screenRecordFile = null
        cleanup()
        if (saved != null) {
            sendBroadcast(
                Intent(ACTION_SCREEN_RECORD_FINISHED)
                    .setPackage(packageName)
                    .putExtra(EXTRA_FILE_PATH, saved.absolutePath)
            )
        }
        stopSelf()
    }

    private fun cleanup() {
        try {
            virtualDisplay?.release()
            virtualDisplay = null
            imageReader?.close()
            imageReader = null
            
            // Cleanly stop mediaProjection to prevent leaks and release system resources on Android 14
            mediaProjection?.stop()
            mediaProjection = null
            MediaProjectionCache.activeMediaProjection = null
            MediaProjectionCache.resultData = null
        } catch (e: Exception) {
            // Ignore
        }
    }

    override fun onDestroy() {
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
        cleanup()
        handlerThread?.quitSafely()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_capture_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_capture_active))
            .setContentText(getString(R.string.notification_capture_body))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    interface CaptureCallback {
        fun onBitmapCaptured(bitmap: Bitmap)
        fun onError(error: String)
    }

    companion object {
        private const val NOTIFICATION_ID = 9284
        private const val CHANNEL_ID = "screen_capture_service_channel"
        private const val CAPTURE_TIMEOUT_MS = 4000L

        const val ACTION_CAPTURE_SCREENSHOT = "com.hanan_bhatti.cobalt.ACTION_CAPTURE_SCREENSHOT"
        const val ACTION_START_SCREEN_RECORD = "com.hanan_bhatti.cobalt.ACTION_START_SCREEN_RECORD"
        const val ACTION_STOP_SCREEN_RECORD = "com.hanan_bhatti.cobalt.ACTION_STOP_SCREEN_RECORD"
        const val ACTION_SCREENSHOT_READY = "com.hanan_bhatti.cobalt.ACTION_SCREENSHOT_READY"
        const val ACTION_SCREENSHOT_FAILED = "com.hanan_bhatti.cobalt.ACTION_SCREENSHOT_FAILED"
        const val ACTION_SCREEN_RECORD_STARTED = "com.hanan_bhatti.cobalt.ACTION_SCREEN_RECORD_STARTED"
        const val ACTION_SCREEN_RECORD_FINISHED = "com.hanan_bhatti.cobalt.ACTION_SCREEN_RECORD_FINISHED"
        const val ACTION_SCREEN_RECORD_FAILED = "com.hanan_bhatti.cobalt.ACTION_SCREEN_RECORD_FAILED"
        const val EXTRA_FILE_PATH = "extra_file_path"
        const val EXTRA_RECORD_MIC = "extra_record_mic"
        const val EXTRA_RECORD_SYSTEM_AUDIO = "extra_record_system_audio"

        var capturedBitmap: Bitmap? = null
        var callback: CaptureCallback? = null
    }
}
