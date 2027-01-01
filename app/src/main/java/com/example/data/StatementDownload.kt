package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.OutputStream
import java.util.UUID

/** Only the random ticket is kept in saved state. The image is private, outside FileProvider. */
internal object StatementDownload {
    private const val MAX_AGE = 60 * 60 * 1000L

    private fun directory(context: Context) = File(context.cacheDir, "pending-statements")
    private fun file(context: Context, ticket: String) =
        File(directory(context), "${UUID.fromString(ticket)}.png")

    fun encode(bitmap: Bitmap, out: OutputStream) {
        check(!bitmap.isRecycled && bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        out.flush()
    }

    fun prepare(context: Context, bitmap: Bitmap): String {
        val dir = directory(context)
        check(dir.isDirectory || dir.mkdirs())
        val cutoff = System.currentTimeMillis() - MAX_AGE
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        val ticket = UUID.randomUUID().toString()
        val source = file(context, ticket)
        try {
            source.outputStream().buffered().use { encode(bitmap, it) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.path, bounds)
            check(bounds.outWidth == bitmap.width && bounds.outHeight == bitmap.height)
            return ticket
        } catch (error: Throwable) {
            source.delete()
            throw error
        }
    }

    fun copyTo(context: Context, ticket: String, destination: Uri) {
        val source = file(context, ticket)
        val length = source.length()
        check(length > 0)
        source.inputStream().use { input ->
            val stream = checkNotNull(context.contentResolver.openOutputStream(destination, "wt"))
            stream.buffered().use { output ->
                check(input.copyTo(output) == length)
                output.flush()
            }
        }
    }

    fun discard(context: Context, ticket: String) {
        file(context, ticket).delete()
    }
}
