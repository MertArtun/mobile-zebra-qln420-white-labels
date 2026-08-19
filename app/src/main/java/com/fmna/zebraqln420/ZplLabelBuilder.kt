package com.fmna.zebraqln420

object ZplLabelBuilder {
    fun rasterLabel(bitmap: android.graphics.Bitmap, copies: Int = 1): String {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = (width + 7) / 8
        val data = ByteArray(bytesPerRow * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                val luminance = (android.graphics.Color.red(pixel) * 299 + android.graphics.Color.green(pixel) * 587 + android.graphics.Color.blue(pixel) * 114) / 1000
                if (luminance < 170) {
                    val index = y * bytesPerRow + x / 8
                    data[index] = (data[index].toInt() or (0x80 shr (x % 8))).toByte()
                }
            }
        }
        val hex = buildString(data.size * 2) {
            data.forEach { append(String.format(java.util.Locale.US, "%02X", it.toInt() and 0xff)) }
        }
        return "^XA\r\n^PW$width\r\n^LL$height\r\n^FO0,0^GFA,${data.size},${data.size},$bytesPerRow,$hex^FS\r\n^PQ${copies.coerceIn(1, 20)}\r\n^XZ\r\n"
    }

    fun qrLabel(boxId: String, copies: Int = 1): String {
        val safeBox = boxId.replace("^", " ").replace("~", " ").take(80)
        return """
            ^XA
            ^CI28
            ^PW812
            ^LL620
            ^LH0,0
            ^FO208,35^BQN,2,10^FDLA,$safeBox^FS
            ^FO35,475^A0N,76,76^FB742,1,0,C^FD$safeBox^FS
            ^PQ${copies.coerceIn(1, 20)}
            ^XZ
        """.trimIndent().replace("\n", "\r\n")
    }

    fun warehouseLabel(boxId: String, tracking: String, customer: String, copies: Int = 1): String {
        fun clean(value: String) = value.replace("^", " ").replace("~", " ").take(80)
        val safeBox = clean(boxId.ifBlank { "FMNA" })
        val safeTracking = clean(tracking)
        val safeCustomer = clean(customer)
        return """
            ^XA
            ^CI28
            ^PW812
            ^LL520
            ^LH0,0
            ^FO35,30^A0N,34,34^FDFMNA PLUS WAREHOUSE^FS
            ^FO35,80^GB742,2,2^FS
            ^FO35,110^A0N,30,30^FDKutu / FMNA Kodu^FS
            ^FO35,150^A0N,52,52^FD$safeBox^FS
            ^FO35,225^BY3,2,105^BCN,105,Y,N,N^FD$safeBox^FS
            ^FO35,365^A0N,24,24^FDMusteri: $safeCustomer^FS
            ^FO35,405^A0N,22,22^FDTracking: $safeTracking^FS
            ^PQ${copies.coerceIn(1, 20)}
            ^XZ
        """.trimIndent().replace("\n", "\r\n")
    }

    fun testLabel(printerName: String): String = warehouseLabel("QLN420-TEST", "BLUETOOTH-OK", printerName)
}
