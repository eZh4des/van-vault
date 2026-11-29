package com.vanvault.android.ui.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.vanvault.android.domain.model.CatalogSpecParser
import com.vanvault.android.domain.model.InvoiceLineItem
import com.vanvault.android.domain.model.Money
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

/**
 * Datos de entrada para renderizar localmente una factura tipo tirilla POS en PDF ($0 costo).
 */
data class PosInvoicePdfData(
    val invoiceNumber: String,
    val issuedAtMillis: Long = System.currentTimeMillis(),
    val requestTypeLabel: String = "",
    val technicianName: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val clientPhone: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val items: List<InvoiceLineItem> = emptyList(),
    val laborCostCop: Long = 0L,
    val totalCop: Long = 0L,
    val notes: String = ""
)

/**
 * Generador local ($0) de facturas térmicas estilo POS en formato PDF utilizando
 * exclusivamente [PdfDocument] de Android y [FileProvider] para envío por correo.
 */
object PosInvoicePdfGenerator {

    /**
     * Espaciado tipográfico horizontal óptimo (tracking en unidades `em`) para impresión y PDF
     * en fuentes sans-serif pequeñas (+0.02em a +0.04em): evita que los trazos gruesos en negrita
     * se peguen o confundan sin verse estirados.
     */
    internal const val BOLD_SMALL_TRACKING_EM = 0.035f
    internal const val BOLD_HEADER_TRACKING_EM = 0.03f
    internal const val BODY_TRACKING_EM = 0.015f
    internal const val MONO_TRACKING_EM = 0.01f

    private const val PAGE_WIDTH_PT = 320
    private const val MIN_PAGE_HEIGHT_PT = 360
    private const val MARGIN_H = 18f
    private const val MARGIN_TOP = 20f
    private const val MARGIN_BOTTOM = 22f
    private const val CONTENT_WIDTH = PAGE_WIDTH_PT - MARGIN_H * 2f
    private const val INVOICES_CACHE_DIR = "invoices"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"
    private val COLOMBIA_LOCALE = Locale("es", "CO")
    private val COLOMBIA_TIMEZONE = TimeZone.getTimeZone("America/Bogota")
    private val SANITIZE_REGEX = Regex("[^A-Za-z0-9_-]")

    private sealed interface LayoutBlock {
        val height: Float

        data class CenteredText(
            val lines: List<String>,
            val paint: Paint,
            val lineHeight: Float,
            val extraBottomSpace: Float = 0f
        ) : LayoutBlock {
            override val height: Float get() = lines.size * lineHeight + extraBottomSpace
        }

        data class LeftText(
            val lines: List<String>,
            val paint: Paint,
            val lineHeight: Float,
            val extraBottomSpace: Float = 0f
        ) : LayoutBlock {
            override val height: Float get() = lines.size * lineHeight + extraBottomSpace
        }

        data class KeyValueRow(
            val leftText: String,
            val rightText: String,
            val leftPaint: Paint,
            val rightPaint: Paint,
            val lineHeight: Float,
            val extraBottomSpace: Float = 0f
        ) : LayoutBlock {
            override val height: Float get() = lineHeight + extraBottomSpace
        }

        data class Divider(
            val dashed: Boolean,
            override val height: Float = 12f
        ) : LayoutBlock

        data class Spacer(override val height: Float) : LayoutBlock
    }

    /**
     * Genera el archivo PDF POS en `cacheDir/invoices/vanvault_factura_{id}.pdf`.
     */
    fun generatePdf(context: Context, data: PosInvoicePdfData): Result<File> = runCatching {
        val paints = ReceiptPaints()
        val blocks = buildLayoutBlocks(data, paints)
        val computedHeight = ceil(MARGIN_TOP + blocks.sumOf { it.height.toDouble() }.toFloat() + MARGIN_BOTTOM)
            .toInt()
            .coerceAtLeast(MIN_PAGE_HEIGHT_PT)

        val invoicesDir = File(context.cacheDir, INVOICES_CACHE_DIR).apply { mkdirs() }
        val sanitizedId = SANITIZE_REGEX.replace(data.invoiceNumber.trim(), "_")
            .trim('_')
            .ifBlank { data.issuedAtMillis.toString() }
        val outFile = File(invoicesDir, "vanvault_factura_${sanitizedId}.pdf")

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, computedHeight, 1).create()
            val page = document.startPage(pageInfo)
            renderBlocks(page.canvas, blocks, paints, computedHeight)
            document.finishPage(page)

            FileOutputStream(outFile).use { stream ->
                document.writeTo(stream)
                stream.flush()
            }
        } finally {
            document.close()
        }

        outFile
    }

    /**
     * Construye un [Intent] selector (`ACTION_SEND`) con el PDF adjunto vía [FileProvider].
     */
    fun buildEmailIntent(
        context: Context,
        pdfFile: File,
        recipientEmail: String,
        subject: String,
        body: String
    ): Intent {
        val authority = "${context.packageName}$FILE_PROVIDER_SUFFIX"
        val contentUri = FileProvider.getUriForFile(context, authority, pdfFile)
        val trimmedRecipient = recipientEmail.trim()

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(
                Intent.EXTRA_EMAIL,
                if (trimmedRecipient.isNotBlank()) arrayOf(trimmedRecipient) else emptyArray()
            )
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, contentUri)
        }
        return Intent.createChooser(sendIntent, "Enviar factura POS en PDF")
    }

    private fun buildLayoutBlocks(data: PosInvoicePdfData, paints: ReceiptPaints): List<LayoutBlock> {
        val blocks = mutableListOf<LayoutBlock>()

        // Encabezado POS
        blocks += LayoutBlock.CenteredText(
            lines = wrapText("VANVAULT — SISTEMAS DE SEGURIDAD", paints.headerBold, CONTENT_WIDTH),
            paint = paints.headerBold,
            lineHeight = 14f,
            extraBottomSpace = 2f
        )
        blocks += LayoutBlock.CenteredText(
            lines = wrapText("COMPROBANTE / FACTURA POS", paints.subHeader, CONTENT_WIDTH),
            paint = paints.subHeader,
            lineHeight = 11f,
            extraBottomSpace = 2f
        )
        blocks += LayoutBlock.Divider(dashed = true)

        // Metadatos del comprobante
        val invoiceLabel = data.invoiceNumber.trim().ifBlank { "VV-${data.issuedAtMillis}" }
        blocks += LayoutBlock.LeftText(
            lines = wrapText("Factura N.º: $invoiceLabel", paints.bodyBold, CONTENT_WIDTH),
            paint = paints.bodyBold,
            lineHeight = 11.5f
        )
        blocks += LayoutBlock.LeftText(
            lines = listOf("Fecha: ${formatDateColombia(data.issuedAtMillis)}"),
            paint = paints.body,
            lineHeight = 11.5f
        )
        if (data.requestTypeLabel.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText("Tipo: ${data.requestTypeLabel.trim()}", paints.body, CONTENT_WIDTH),
                paint = paints.body,
                lineHeight = 11.5f
            )
        }
        if (data.technicianName.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText("Técnico: ${data.technicianName.trim()}", paints.body, CONTENT_WIDTH),
                paint = paints.body,
                lineHeight = 11.5f
            )
        }
        blocks += LayoutBlock.Divider(dashed = true)

        // Datos del cliente
        val clientDisplay = data.clientName.trim().ifBlank { "Cliente VanVault" }
        blocks += LayoutBlock.LeftText(
            lines = wrapText("Cliente: $clientDisplay", paints.bodyBold, CONTENT_WIDTH),
            paint = paints.bodyBold,
            lineHeight = 11.5f
        )
        if (data.clientPhone.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText("Tel.: ${data.clientPhone.trim()}", paints.body, CONTENT_WIDTH),
                paint = paints.body,
                lineHeight = 11.5f
            )
        }
        if (data.clientEmail.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText("Correo: ${data.clientEmail.trim()}", paints.body, CONTENT_WIDTH),
                paint = paints.body,
                lineHeight = 11.5f
            )
        }
        val fullAddress = listOf(data.address.trim(), data.neighborhood.trim())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        if (fullAddress.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText("Dirección: $fullAddress", paints.body, CONTENT_WIDTH),
                paint = paints.body,
                lineHeight = 11.5f
            )
        }
        blocks += LayoutBlock.Divider(dashed = true)

        // Detalle de ítems
        blocks += LayoutBlock.KeyValueRow(
            leftText = "DETALLE / CANT.",
            rightText = "SUBTOTAL",
            leftPaint = paints.bodyBold,
            rightPaint = paints.bodyBoldRight,
            lineHeight = 12f,
            extraBottomSpace = 3f
        )

        if (data.items.isEmpty()) {
            blocks += LayoutBlock.LeftText(
                lines = listOf("Sin materiales registrados."),
                paint = paints.smallMuted,
                lineHeight = 10.5f,
                extraBottomSpace = 2f
            )
        } else {
            data.items.forEach { item ->
                val itemName = item.productName.trim().ifBlank { "Producto" }
                blocks += LayoutBlock.LeftText(
                    lines = wrapText(itemName, paints.bodyBold, CONTENT_WIDTH),
                    paint = paints.bodyBold,
                    lineHeight = 11f
                )
                val originTag = if (item.isFromInventory) "[Inventario]" else "[Externo]"
                val metaText = buildString {
                    if (item.modelOrBarcode.isNotBlank()) {
                        append(item.modelOrBarcode.trim())
                        append(" · ")
                    }
                    append(originTag)
                }
                blocks += LayoutBlock.LeftText(
                    lines = wrapText(metaText, paints.smallMuted, CONTENT_WIDTH),
                    paint = paints.smallMuted,
                    lineHeight = 10f
                )
                blocks += LayoutBlock.KeyValueRow(
                    leftText = "${item.quantity.coerceAtLeast(0)} x ${formatCop(item.unitPriceCop)}",
                    rightText = formatCop(item.lineTotalCop),
                    leftPaint = paints.mono,
                    rightPaint = paints.monoRight,
                    lineHeight = 11f,
                    extraBottomSpace = 4f
                )
            }
        }
        blocks += LayoutBlock.Divider(dashed = true)

        // Totales
        val materialsSubtotal = data.items.sumOf { it.lineTotalCop }
        val safeLabor = data.laborCostCop.coerceAtLeast(0L)
        val effectiveTotal = if (data.totalCop > 0L) {
            data.totalCop
        } else {
            materialsSubtotal + safeLabor
        }

        if (data.items.isNotEmpty()) {
            blocks += LayoutBlock.KeyValueRow(
                leftText = "Subtotal materiales",
                rightText = formatCop(materialsSubtotal),
                leftPaint = paints.body,
                rightPaint = paints.monoRight,
                lineHeight = 12f
            )
        }
        blocks += LayoutBlock.KeyValueRow(
            leftText = "Mano de obra",
            rightText = formatCop(safeLabor),
            leftPaint = paints.body,
            rightPaint = paints.monoRight,
            lineHeight = 12f
        )
        blocks += LayoutBlock.Divider(dashed = false, height = 10f)
        blocks += LayoutBlock.KeyValueRow(
            leftText = "TOTAL COP",
            rightText = formatCop(effectiveTotal),
            leftPaint = paints.totalBold,
            rightPaint = paints.totalBoldRight,
            lineHeight = 15f,
            extraBottomSpace = 2f
        )
        blocks += LayoutBlock.Divider(dashed = true)

        // Observaciones opcionales
        if (data.notes.isNotBlank()) {
            blocks += LayoutBlock.LeftText(
                lines = listOf("Observaciones:"),
                paint = paints.bodyBold,
                lineHeight = 11f
            )
            blocks += LayoutBlock.LeftText(
                lines = wrapText(data.notes.trim(), paints.smallMuted, CONTENT_WIDTH),
                paint = paints.smallMuted,
                lineHeight = 10f,
                extraBottomSpace = 2f
            )
            blocks += LayoutBlock.Divider(dashed = true)
        }

        // Garantía DVR si alguno de los ítems es DVR / XVR
        if (hasDvrItem(data.items)) {
            blocks += LayoutBlock.LeftText(
                lines = wrapText(CatalogSpecParser.DVR_WARRANTY_TITLE, paints.bodyBold, CONTENT_WIDTH),
                paint = paints.bodyBold,
                lineHeight = 11f,
                extraBottomSpace = 1f
            )
            blocks += LayoutBlock.LeftText(
                lines = wrapText(CatalogSpecParser.DVR_WARRANTY_TEXT, paints.smallMuted, CONTENT_WIDTH),
                paint = paints.smallMuted,
                lineHeight = 10f,
                extraBottomSpace = 2f
            )
            blocks += LayoutBlock.Divider(dashed = true)
        }

        // Pie de página POS
        blocks += LayoutBlock.Spacer(2f)
        blocks += LayoutBlock.CenteredText(
            lines = listOf(
                "Gracias por confiar en VanVault",
                "Factura POS generada electrónicamente"
            ),
            paint = paints.smallMuted,
            lineHeight = 10.5f
        )

        return blocks
    }

    private fun renderBlocks(
        canvas: Canvas,
        blocks: List<LayoutBlock>,
        paints: ReceiptPaints,
        pageHeight: Int
    ) {
        // Fondo blanco limpio para impresión o lectura térmica POS
        canvas.drawRect(0f, 0f, PAGE_WIDTH_PT.toFloat(), pageHeight.toFloat(), paints.background)

        var y = MARGIN_TOP
        val centerX = PAGE_WIDTH_PT / 2f
        val rightX = PAGE_WIDTH_PT - MARGIN_H

        for (block in blocks) {
            when (block) {
                is LayoutBlock.CenteredText -> {
                    val originalAlign = block.paint.textAlign
                    block.paint.textAlign = Paint.Align.CENTER
                    for (line in block.lines) {
                        y += block.lineHeight
                        canvas.drawText(line, centerX, y - 2f, block.paint)
                    }
                    block.paint.textAlign = originalAlign
                    y += block.extraBottomSpace
                }

                is LayoutBlock.LeftText -> {
                    for (line in block.lines) {
                        y += block.lineHeight
                        canvas.drawText(line, MARGIN_H, y - 2f, block.paint)
                    }
                    y += block.extraBottomSpace
                }

                is LayoutBlock.KeyValueRow -> {
                    y += block.lineHeight
                    canvas.drawText(block.leftText, MARGIN_H, y - 2f, block.leftPaint)
                    canvas.drawText(block.rightText, rightX, y - 2f, block.rightPaint)
                    y += block.extraBottomSpace
                }

                is LayoutBlock.Divider -> {
                    val lineY = y + block.height / 2f
                    val paint = if (block.dashed) paints.dashedLine else paints.solidLine
                    canvas.drawLine(MARGIN_H, lineY, rightX, lineY, paint)
                    y += block.height
                }

                is LayoutBlock.Spacer -> {
                    y += block.height
                }
            }
        }
    }

    private fun hasDvrItem(items: List<InvoiceLineItem>): Boolean =
        items.any { item ->
            val combined = "${item.productName} ${item.modelOrBarcode}".uppercase(Locale.ROOT)
            combined.contains("DVR") || combined.contains("XVR")
        }

    private fun formatCop(amountCop: Long): String =
        Money.ofCop(amountCop).toDisplayString(COLOMBIA_LOCALE)

    private fun formatDateColombia(epochMillis: Long): String {
        val formatter = SimpleDateFormat("dd/MM/yyyy hh:mm a", COLOMBIA_LOCALE).apply {
            timeZone = COLOMBIA_TIMEZONE
        }
        return formatter.format(Date(epochMillis))
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.split('\n')
        for (paragraph in paragraphs) {
            val trimmed = paragraph.trim()
            if (trimmed.isEmpty()) {
                result += ""
                continue
            }
            val words = trimmed.split(Regex("\\s+"))
            var currentLine = StringBuilder()

            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result += currentLine.toString()
                        currentLine = StringBuilder()
                    }
                    if (paint.measureText(word) <= maxWidth) {
                        currentLine.append(word)
                    } else {
                        // Rompe palabras más largas que el ancho disponible (correos/códigos)
                        var start = 0
                        while (start < word.length) {
                            val count = paint.breakText(
                                word,
                                start,
                                word.length,
                                true,
                                maxWidth,
                                null
                            ).coerceAtLeast(1)
                            val chunk = word.substring(start, start + count)
                            if (start + count < word.length) {
                                result += chunk
                            } else {
                                currentLine.append(chunk)
                            }
                            start += count
                        }
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result += currentLine.toString()
            }
        }
        return result.ifEmpty { listOf("") }
    }

    private class ReceiptPaints {
        // En PDF vectorial (Android PdfDocument/Skia), LINEAR_TEXT_FLAG + HINTING_OFF + subpixelText=false
        // evita el redondeo a píxeles que amontona glifos en negrita a tamaños pequeños.
        private fun createVectorTextPaint(
            sizePt: Float,
            colorInt: Int,
            face: Typeface,
            trackingEm: Float,
            align: Paint.Align = Paint.Align.LEFT
        ): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            color = colorInt
            textSize = sizePt
            typeface = face
            letterSpacing = trackingEm
            textAlign = align
            isSubpixelText = false
            hinting = Paint.HINTING_OFF
            isFakeBoldText = false
        }

        val background = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        val headerBold = createVectorTextPaint(
            sizePt = 11f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            trackingEm = BOLD_HEADER_TRACKING_EM
        )

        val subHeader = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.DKGRAY,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            trackingEm = BOLD_SMALL_TRACKING_EM
        )

        val body = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL),
            trackingEm = BODY_TRACKING_EM
        )

        val bodyBold = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            trackingEm = BOLD_SMALL_TRACKING_EM
        )

        val bodyBoldRight = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
            trackingEm = BOLD_SMALL_TRACKING_EM,
            align = Paint.Align.RIGHT
        )

        val smallMuted = createVectorTextPaint(
            sizePt = 7.5f,
            colorInt = Color.DKGRAY,
            face = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL),
            trackingEm = BODY_TRACKING_EM
        )

        val mono = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.BLACK,
            face = Typeface.MONOSPACE,
            trackingEm = MONO_TRACKING_EM
        )

        val monoRight = createVectorTextPaint(
            sizePt = 8.5f,
            colorInt = Color.BLACK,
            face = Typeface.MONOSPACE,
            trackingEm = MONO_TRACKING_EM,
            align = Paint.Align.RIGHT
        )

        val totalBold = createVectorTextPaint(
            sizePt = 11f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD),
            trackingEm = BOLD_HEADER_TRACKING_EM
        )

        val totalBoldRight = createVectorTextPaint(
            sizePt = 11f,
            colorInt = Color.BLACK,
            face = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD),
            trackingEm = BOLD_HEADER_TRACKING_EM,
            align = Paint.Align.RIGHT
        )

        val dashedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }

        val solidLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
        }
    }
}
