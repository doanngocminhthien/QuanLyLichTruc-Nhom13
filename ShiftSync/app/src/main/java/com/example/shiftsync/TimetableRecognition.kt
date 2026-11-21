package com.example.shiftsync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal suspend fun loadTimetableImage(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val size = info.size
            val scale = 2400f / maxOf(size.width, size.height)
            if (scale < 1f) {
                decoder.setTargetSize((size.width * scale).roundToInt().coerceAtLeast(1), (size.height * scale).roundToInt().coerceAtLeast(1))
            }
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > 2400) sample *= 2
        options.inSampleSize = sample
        options.inJustDecodeBounds = false
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Cannot decode timetable image")
        val exif = runCatching {
            resolver.openInputStream(uri)?.use(::ExifInterface)
        }.getOrNull()
        val rotation = exif?.rotationDegrees ?: 0
        val mirrored = exif?.isFlipped == true
        if (rotation == 0 && !mirrored) decoded else {
            val matrix = Matrix().apply {
                if (mirrored) setScale(-1f, 1f)
                postRotate(rotation.toFloat())
            }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }
    }
    bitmap
}

internal suspend fun recognizeTimetable(bitmap: Bitmap): Set<TimetableCell>? = withContext(Dispatchers.Default) {
    val scale = (2400f / maxOf(bitmap.width, bitmap.height)).coerceIn(1f, 2.5f)
    val input = if (scale > 1.05f) {
        Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true)
    } else bitmap
    val words = recognizeWords(input)
    UitTimetable.read(words, input.width, input.height) { x, y ->
        val pixel = input.getPixel(x, y)
        ((pixel shr 16 and 255) * 299 + (pixel shr 8 and 255) * 587 + (pixel and 255) * 114) / 1000
    }
}

private suspend fun recognizeWords(input: Bitmap): List<TimetableWord> = suspendCancellableCoroutine { continuation ->
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    recognizer.process(InputImage.fromBitmap(input, 0)).addOnCompleteListener { task ->
        try {
            val result = runCatching {
                task.result.textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
                    line.boundingBox?.let { TimetableWord(line.text, it.centerX(), it.centerY()) }
                }
            }
            continuation.resumeWith(result)
        } finally {
            recognizer.close()
        }
    }
}
