package com.quizmaker.android.ui.studio

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.quizmaker.android.BuildConfig
import com.quizmaker.android.repository.fields
import com.quizmaker.android.util.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveQuizShareTest {
    @Test
    fun onlyOpenLobbiesWithShareIdsCanBeShared() {
        for (status in listOf("draft", "active", "closed", "completed")) {
            assertEquals("", joinLink(fields("status" to status, "share_id" to "demo")))
        }
        assertEquals("", joinLink(fields("status" to "waiting", "id" to "private-id")))
        assertEquals("", joinLink(fields("status" to "waiting", "share_id" to " ")))
    }

    @Test
    fun qrDecodesToTheSamePublicJoinLinkUsedForCopyAndShare() {
        val link = joinLink(fields("status" to "waiting", "share_id" to "sample-123", "id" to "private-id"))
        assertEquals("${BuildConfig.SHARE_BASE_URL}/livequiz/sample-123", link)
        val matrix = QrCodeGenerator.encode(link)
        val pixels = IntArray(matrix.width * matrix.height) {
            if (matrix[it % matrix.width, it / matrix.width]) 0 else 0xFFFFFF
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        assertEquals(link, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
    }
}
