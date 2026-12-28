package com.example.engine

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File

class AudioRecorderEngine(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): Result<File> {
        return try {
            stopAndRelease()
            val dir = File(context.filesDir, "recordings").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            Result.success(file)
        } catch (e: Exception) {
            stopAndRelease()
            Result.failure(e)
        }
    }

    fun sampleNormalizedAmplitude(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0.08f, 1f)
        } catch (_: Exception) {
            0.1f
        }
    }

    fun stopRecording(): Pair<Uri, Long>? {
        val file = outputFile
        outputFile = null
        val duration = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(300L)
        return try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            if (file != null && file.exists() && file.length() > 0L) {
                Uri.fromFile(file) to duration
            } else {
                null
            }
        } catch (_: Exception) {
            stopAndRelease()
            null
        }
    }

    fun stopAndRelease() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile = null
    }
}
