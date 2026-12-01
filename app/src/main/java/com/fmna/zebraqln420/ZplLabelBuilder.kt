package com.fmna.zebraqln420

object ZplLabelBuilder {
    fun rasterLabel(bitmap: android.graphics.Bitmap, copies: Int = 1): String = prepareRaster(bitmap).zpl(copies)

    internal fun prepareRaster(bitmap: android.graphics.Bitmap): ZplRasterEncoder.PreparedRaster {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return ZplRasterEncoder.prepare(pixels, width, height)
    }

    internal fun qrLabel(boxId: String, copies: Int = 1, settings: PrinterSettings = PrinterSettings()): String {
        val geometry = PackageQrLayout.geometry(settings.widthDots, settings.heightDots)
        val safeBox = PackageQrLayout.safeBoxId(boxId)
        val data = PackageQrLayout.packed(PackageQrLayout.matrix(safeBox, geometry.qrSize))
        val bytesPerRow = (geometry.qrSize + 7) / 8
        val graphic = ZplRasterEncoder.encodeRows(data, bytesPerRow)
        val textSize = PackageQrLayout.textSize(safeBox, geometry)
        return """
            ^XA
            ^CI28
            ^PW${geometry.width}
            ^LL${geometry.height}
            ^LH0,0
            ^LT0
            ^LS0
            ^FO${geometry.qrLeft},${geometry.qrTop}^GFA,${data.size},${data.size},$bytesPerRow,$graphic^FS
            ^FO${geometry.textLeft},${geometry.textTop}^A0N,$textSize,$textSize^FB${geometry.textWidth},1,0,C^FD$safeBox^FS
            ^PQ${copies.coerceIn(1, 20)}
            ^XZ
        """.trimIndent().replace("\n", "\r\n")
    }

    internal fun warehouseLabel(
        boxId: String,
        tracking: String,
        customer: String,
        copies: Int = 1,
        settings: PrinterSettings = PrinterSettings()
    ): String {
        fun clean(value: String) = value.replace("^", " ").replace("~", " ").take(80)
        val safeBox = clean(boxId.ifBlank { "FMNA" })
        val safeTracking = clean(tracking)
        val safeCustomer = clean(customer)
        val scale = minOf(1.0, settings.widthDots / 812.0, settings.heightDots / 520.0)
        val left = ((settings.widthDots - 812 * scale) / 2).toInt()
        fun scaled(value: Int) = (value * scale).toInt().coerceAtLeast(1)
        fun x(value: Int) = left + (value * scale).toInt()
        fun y(value: Int) = (value * scale).toInt()
        val fieldWidth = scaled(742)
        fun textSize(base: Int, value: String) = minOf(scaled(base), fieldWidth / value.length.coerceAtLeast(1)).coerceAtLeast(1)
        val title = "FMNA PLUS WAREHOUSE"
        val boxTitle = "Kutu / FMNA Kodu"
        val customerText = "Musteri: $safeCustomer"
        val trackingText = "Tracking: $safeTracking"
        return """
            ^XA
            ^CI28
            ^PW${settings.widthDots}
            ^LL${settings.heightDots}
            ^LH0,0
            ^LT0
            ^LS0
            ^FO${x(35)},${y(30)}^A0N,${textSize(34, title)},${textSize(34, title)}^FB$fieldWidth,1,0,L^FD$title^FS
            ^FO${x(35)},${y(80)}^GB$fieldWidth,${scaled(2)},${scaled(2)}^FS
            ^FO${x(35)},${y(110)}^A0N,${textSize(30, boxTitle)},${textSize(30, boxTitle)}^FB$fieldWidth,1,0,L^FD$boxTitle^FS
            ^FO${x(35)},${y(150)}^A0N,${textSize(52, safeBox)},${textSize(52, safeBox)}^FB$fieldWidth,1,0,L^FD$safeBox^FS
            ^FO${x(35)},${y(225)}^BY${scaled(3)},2,${scaled(105)}^BCN,${scaled(105)},Y,N,N^FD$safeBox^FS
            ^FO${x(35)},${y(365)}^A0N,${textSize(24, customerText)},${textSize(24, customerText)}^FB$fieldWidth,1,0,L^FD$customerText^FS
            ^FO${x(35)},${y(405)}^A0N,${textSize(22, trackingText)},${textSize(22, trackingText)}^FB$fieldWidth,1,0,L^FD$trackingText^FS
            ^PQ${copies.coerceIn(1, 20)}
            ^XZ
        """.trimIndent().replace("\n", "\r\n")
    }

    internal fun testLabel(printerName: String, settings: PrinterSettings = PrinterSettings()): String =
        warehouseLabel("QLN420-TEST", "BLUETOOTH-OK", printerName, settings = settings)
}
