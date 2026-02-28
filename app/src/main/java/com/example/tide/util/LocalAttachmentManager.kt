package com.example.tide.util

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

class LocalAttachmentManager(context: Context) {
    private val appContext = context.applicationContext
    private val authority = "${appContext.packageName}.fileprovider"

    fun createImageCaptureUri(): Uri? {
        val file = createFile(directoryName = "images", extension = "jpg")
        return toContentUri(file)
    }

    fun createAudioRecorder(): InAppAudioRecorder {
        return InAppAudioRecorder(appContext, authority)
    }

    fun deleteIfAppManaged(uriValue: String?): Boolean {
        val parsed = uriValue?.trim()?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return false
        if (!isAppManaged(parsed)) return false
        return runCatching {
            appContext.contentResolver.delete(parsed, null, null) > 0
        }.getOrDefault(false)
    }

    private fun toContentUri(file: File): Uri? {
        return runCatching {
            FileProvider.getUriForFile(appContext, authority, file)
        }.getOrNull()
    }

    private fun isAppManaged(uri: Uri): Boolean {
        return uri.scheme == "content" && uri.authority == authority
    }

    private fun createFile(directoryName: String, extension: String): File {
        val dir = File(appContext.filesDir, "attachments/$directoryName").apply { mkdirs() }
        val filename = "tide_${System.currentTimeMillis()}.$extension"
        return File(dir, filename)
    }
}

class InAppAudioRecorder(
    context: Context,
    private val authority: String
) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun isRecording(): Boolean = recorder != null

    fun startRecording(): Boolean {
        if (recorder != null) return false
        val file = createOutputFile()
        val newRecorder = createMediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(file.absolutePath)
        }

        return runCatching {
            newRecorder.prepare()
            newRecorder.start()
            recorder = newRecorder
            outputFile = file
            true
        }.getOrElse {
            runCatching { newRecorder.reset() }
            runCatching { newRecorder.release() }
            runCatching { file.delete() }
            false
        }
    }

    fun stopRecording(): RecordedAudioNote? {
        val activeRecorder = recorder ?: return null
        val file = outputFile ?: return null

        val stopped = runCatching {
            activeRecorder.stop()
            true
        }.getOrDefault(false)

        runCatching { activeRecorder.reset() }
        runCatching { activeRecorder.release() }
        recorder = null
        outputFile = null

        if (!stopped) {
            runCatching { file.delete() }
            return null
        }

        val uri = runCatching {
            FileProvider.getUriForFile(appContext, authority, file)
        }.getOrNull() ?: return null

        return RecordedAudioNote(
            contentUri = uri,
            displayName = file.name,
            mimeType = "audio/mp4",
            sizeBytes = file.length().takeIf { it > 0 }
        )
    }

    fun release() {
        val activeRecorder = recorder ?: return
        runCatching { activeRecorder.reset() }
        runCatching { activeRecorder.release() }
        recorder = null
        outputFile = null
    }

    private fun createOutputFile(): File {
        val dir = File(appContext.filesDir, "attachments/audio").apply { mkdirs() }
        return File(dir, "tide_note_${System.currentTimeMillis()}.m4a")
    }

    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
    }
}

data class RecordedAudioNote(
    val contentUri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long?
)
