package com.papersnap.studio.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

/**
 * Lightweight offline AAC voice memo recorder & player stored in `filesDir/voice_memos/`.
 */
class VoiceMemoRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var activeFile: File? = null

    val isRecording: Boolean get() = recorder != null
    val isPlaying: Boolean get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun startRecording(outputDir: File): File? {
        stopPlayback()
        stopRecording(discard = true)
        outputDir.mkdirs()
        val file = File(outputDir, "memo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.m4a")
        return runCatching {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(32_000)
            r.setAudioSamplingRate(16_000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            activeFile = file
            file
        }.onFailure {
            runCatching { file.delete() }
            recorder = null
            activeFile = null
        }.getOrNull()
    }

    fun stopRecording(discard: Boolean = false): File? {
        val r = recorder ?: return null
        val file = activeFile
        recorder = null
        activeFile = null
        val ok = runCatching {
            r.stop()
            true
        }.getOrDefault(false)
        runCatching { r.release() }
        if (!ok || discard || file == null || !file.exists() || file.length() == 0L) {
            runCatching { file?.delete() }
            return null
        }
        return file
    }

    fun playFile(file: File, onComplete: () -> Unit): Boolean {
        stopRecording(discard = false)
        stopPlayback()
        if (!file.exists() || file.length() == 0L) return false
        return runCatching {
            val p = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onComplete()
                    true
                }
                prepare()
                start()
            }
            player = p
            true
        }.onFailure {
            stopPlayback()
        }.getOrDefault(false)
    }

    fun stopPlayback() {
        val p = player ?: return
        player = null
        runCatching { if (p.isPlaying) p.stop() }
        runCatching { p.release() }
    }

    fun release() {
        stopRecording(discard = true)
        stopPlayback()
    }
}
