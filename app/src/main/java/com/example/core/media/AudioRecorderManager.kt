package com.example.core.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID

class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var activeOutputFile: File? = null

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): Result<File> {
        return try {
            stopInternal(deleteFile = true)
            val dir = File(context.filesDir, "recordings").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "voiceover_${UUID.randomUUID()}.m4a")
            val instance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            instance.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = instance
            activeOutputFile = outFile
            Result.success(outFile)
        } catch (e: Exception) {
            stopInternal(deleteFile = true)
            Result.failure(e)
        }
    }

    fun stopRecording(): Uri? {
        val file = activeOutputFile
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            activeOutputFile = null
            file?.takeIf { it.exists() && it.length() > 0L }?.let { Uri.fromFile(it) }
        } catch (_: Exception) {
            stopInternal(deleteFile = true)
            null
        }
    }

    fun currentAmplitudeNormalized(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.05f
        }
    }

    fun release() {
        stopInternal(deleteFile = false)
    }

    private fun stopInternal(deleteFile: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        if (deleteFile) {
            activeOutputFile?.delete()
        }
        activeOutputFile = null
    }
}
