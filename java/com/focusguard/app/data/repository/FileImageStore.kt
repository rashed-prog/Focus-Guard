package com.focusguard.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.focusguard.app.domain.repository.ImageStore
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Copies picked images into app-private storage (no storage permission, nothing leaves the phone). */
class FileImageStore(private val context: Context) : ImageStore {

    private val dir = File(context.filesDir, "role_models")

    override suspend fun import(uri: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val source = Uri.parse(uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
            val bitmap = context.contentResolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@runCatching null
            dir.mkdirs()
            val target = File(dir, "${UUID.randomUUID()}.jpg")
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bitmap.recycle()
            target.absolutePath
        }.getOrNull()
    }

    override fun delete(path: String?) {
        if (path == null) return
        val file = File(path)
        // Only ever delete inside our own directory.
        if (file.parentFile == dir) file.delete()
    }

    override fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun sampleSize(width: Int, height: Int, target: Int = 512): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= target && h / 2 >= target) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}
