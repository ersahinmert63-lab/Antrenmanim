package com.antrenmanim.app.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint

/**
 * Taranmış PDF sayfalarında OCR doğruluğunu artırmak için:
 * - Gri tonlama + kontrast yükseltme
 * - Gerektiğinde döndürme (90° / 180° / 270°)
 */
object OcrImagePreprocessor {

    fun enhanceContrast(source: Bitmap, contrast: Float = 1.45f, brightness: Float = -24f): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1) Gri tonlama
        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }

        // 2) Kontrast & parlaklık
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, brightness,
                0f, contrast, 0f, 0f, brightness,
                0f, 0f, contrast, 0f, brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )
        grayMatrix.postConcat(contrastMatrix)
        paint.colorFilter = ColorMatrixColorFilter(grayMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    fun rotate(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
