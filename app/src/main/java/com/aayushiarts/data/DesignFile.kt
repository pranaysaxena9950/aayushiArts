package com.aayushiarts.data

import android.content.Context
import android.net.Uri
import android.os.Parcelable
import android.provider.OpenableColumns
import kotlinx.parcelize.Parcelize

/** A design the customer uploaded. The shop opens [url]. */
@Parcelize
data class DesignFile(val name: String, val url: String) : Parcelable

/** A file chosen on the phone, not uploaded yet. [size] is in bytes, or -1 when the phone does not say. */
data class PickedFile(val uri: Uri, val name: String, val size: Long) {
    companion object {
        fun of(context: Context, uri: Uri): PickedFile {
            context.contentResolver.query(uri, null, null, null, null)?.use { row ->
                if (row.moveToFirst()) {
                    val name = row.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val size = row.getColumnIndex(OpenableColumns.SIZE)
                    return PickedFile(
                        uri,
                        if (name >= 0) row.getString(name).orEmpty() else "",
                        if (size >= 0 && !row.isNull(size)) row.getLong(size) else -1,
                    )
                }
            }
            return PickedFile(uri, uri.lastPathSegment.orEmpty(), -1)
        }
    }
}

/** The same limits are in storage.rules. */
object DesignRules {
    const val MAX_FILES = 5
    const val MAX_MB = 50
    private val TYPES = setOf("cdr", "pdf", "ai", "eps", "psd", "svg", "png", "jpg", "jpeg", "zip")

    private fun type(name: String) = name.substringAfterLast('.', "").lowercase()

    /** Why this file can't be uploaded, or null when it can. */
    fun problem(name: String, size: Long): String? = when {
        type(name) !in TYPES -> "We can’t print from this type of file. Use CDR, PDF, AI, PSD, PNG or JPG."
        size == 0L -> "This file is empty."
        size > MAX_MB * 1024L * 1024L -> "This file is bigger than $MAX_MB MB."
        else -> null
    }

    /** A name that is safe in a web address. The type stays, in small letters. */
    fun storedName(name: String): String {
        val start = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').take(60)
        return start.ifEmpty { "design" } + "." + type(name)
    }
}

sealed interface UploadEvent {
    data class Progress(val percent: Int) : UploadEvent
    data class Done(val file: DesignFile) : UploadEvent
}
