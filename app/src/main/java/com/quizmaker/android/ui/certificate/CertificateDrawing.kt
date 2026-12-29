package com.quizmaker.android.ui.certificate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas

const val CERTIFICATE_WIDTH = 842f
const val CERTIFICATE_HEIGHT = 595f

data class CertificateRenderData(
    val title: String,
    val bodyText: String,
    val companyName: String,
    val signerName: String,
    val signerRole: String,
    val recipientName: String,
    val issueDateLabel: String,
    val issueDateText: String,
    // Same account branding every PdfExporter's PdfLetterhead already draws on reports (see
    // PdfBrandingProvider) — null/blank fields just don't draw their line, same "all optional"
    // spirit as PdfBranding.NONE. Certificates previously showed [companyName] alone with no
    // address/contact info anywhere, even for accounts that already have it saved for reports.
    val address: String? = null,
    val phone: String? = null,
    val website: String? = null
)

fun drawCertificate(
    template: String,
    context: Context,
    canvas: Canvas,
    width: Float,
    height: Float,
    data: CertificateRenderData,
    logoBitmap: Bitmap?,
    signatureBitmap: Bitmap?
) {
    drawWebCertificate(template, context, canvas, width, height, data, logoBitmap, signatureBitmap)
}
