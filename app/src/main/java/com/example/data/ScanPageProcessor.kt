package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object ScanPageProcessor {
    private const val MAX_DIM_FOR_AI = 1400

    fun createCameraCaptureFile(context: Context): File {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    suspend fun importImageUri(context: Context, uri: Uri, index: Int): ScannedPage? =
        withContext(Dispatchers.IO) {
            try {
                val dest = File(
                    File(context.cacheDir, "scans").apply { mkdirs() },
                    "page_${UUID.randomUUID()}.jpg"
                )
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val decoded = decodeScaledBitmap(input.readBytes(), 1800) ?: return@withContext null
                    FileOutputStream(dest).use { out ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    val (label, ok) = analyzeQuality(decoded)
                    decoded.recycle()
                    ScannedPage(
                        id = UUID.randomUUID().toString(),
                        uriString = Uri.fromFile(dest).toString(),
                        label = "Page $index",
                        qualityLabel = label,
                        qualityOk = ok,
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun importLocalFile(context: Context, file: File, index: Int): ScannedPage? =
        withContext(Dispatchers.IO) {
            try {
                if (!file.exists() || file.length() == 0L) return@withContext null
                val bytes = file.readBytes()
                val decoded = decodeScaledBitmap(bytes, 1800) ?: return@withContext null
                FileOutputStream(file).use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                val (label, ok) = analyzeQuality(decoded)
                decoded.recycle()
                ScannedPage(
                    id = UUID.randomUUID().toString(),
                    uriString = Uri.fromFile(file).toString(),
                    label = "Page $index",
                    qualityLabel = label,
                    qualityOk = ok,
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun importPdfUri(context: Context, uri: Uri, startIndex: Int, maxPages: Int = 6): List<ScannedPage> =
        withContext(Dispatchers.IO) {
            val outPages = mutableListOf<ScannedPage>()
            var tempPdf: File? = null
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
                tempPdf = File(scansDir, "import_${UUID.randomUUID()}.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempPdf).use { output -> input.copyTo(output) }
                }
                pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                val count = min(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    val page = renderer.openPage(i)
                    val targetW = min(1400, max(900, page.width * 2))
                    val targetH = (targetW.toFloat() / page.width.toFloat() * page.height.toFloat()).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    val dest = File(scansDir, "pdf_${UUID.randomUUID()}_p$i.jpg")
                    FileOutputStream(dest).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    val (label, ok) = analyzeQuality(bmp)
                    bmp.recycle()
                    outPages.add(
                        ScannedPage(
                            id = UUID.randomUUID().toString(),
                            uriString = Uri.fromFile(dest).toString(),
                            label = "PDF p.${startIndex + i}",
                            qualityLabel = label,
                            qualityOk = ok,
                            isPdfPage = true,
                        )
                    )
                }
            } catch (_: Exception) {
                // Return any rendered pages so far
            } finally {
                try { renderer?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
                tempPdf?.delete()
            }
            outPages
        }

    suspend fun loadTransformedBitmap(context: Context, page: ScannedPage): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(page.uriString)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                var bmp = decodeScaledBitmap(bytes, MAX_DIM_FOR_AI) ?: return@withContext null
                if (page.cropMarginPercent > 0) {
                    val m = page.cropMarginPercent.coerceIn(0, 20) / 100f
                    val left = (bmp.width * m).toInt()
                    val top = (bmp.height * m).toInt()
                    val w = (bmp.width * (1f - 2f * m)).toInt().coerceAtLeast(100)
                    val h = (bmp.height * (1f - 2f * m)).toInt().coerceAtLeast(100)
                    val cropped = Bitmap.createBitmap(bmp, left, top, w, h)
                    if (cropped !== bmp) {
                        bmp.recycle()
                        bmp = cropped
                    }
                }
                if (page.rotationDegrees % 360 != 0) {
                    val matrix = Matrix().apply { postRotate(page.rotationDegrees.toFloat()) }
                    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                    if (rotated !== bmp) {
                        bmp.recycle()
                        bmp = rotated
                    }
                }
                bmp
            } catch (_: Exception) {
                null
            }
        }

    private fun decodeScaledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val rawMax = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (rawMax / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val curMax = max(bmp.width, bmp.height)
        if (curMax <= maxDim) return bmp
        val scale = maxDim.toFloat() / curMax.toFloat()
        val resized = Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * scale).toInt().coerceAtLeast(1),
            (bmp.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (resized !== bmp) bmp.recycle()
        return resized
    }

    private fun analyzeQuality(bitmap: Bitmap): Pair<String, Boolean> {
        if (bitmap.width < 450 || bitmap.height < 450) {
            return "Low Res" to false
        }
        // Sample grid for brightness & horizontal edge contrast (sharpness heuristic)
        val stepX = max(1, bitmap.width / 64)
        val stepY = max(1, bitmap.height / 64)
        var sumLum = 0.0
        var sumEdge = 0.0
        var samples = 0
        var prevLum = -1.0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val lum = 0.299 * ((c shr 16) and 0xFF) +
                    0.587 * ((c shr 8) and 0xFF) +
                    0.114 * (c and 0xFF)
                sumLum += lum
                if (prevLum >= 0) sumEdge += abs(lum - prevLum)
                prevLum = lum
                samples++
                x += stepX
            }
            prevLum = -1.0
            y += stepY
        }
        if (samples == 0) return "Good" to true
        val avgLum = sumLum / samples
        val avgEdge = sumEdge / samples
        return when {
            avgLum < 55 -> "Low Light" to false
            avgEdge < 6.0 -> "Check Blur" to false
            else -> "Sharp & Clear" to true
        }
    }
}
