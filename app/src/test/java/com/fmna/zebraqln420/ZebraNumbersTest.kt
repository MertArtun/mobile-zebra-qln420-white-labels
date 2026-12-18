package com.fmna.zebraqln420

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.*
import org.junit.Test

class ZebraNumbersTest {
    private val first = "AA:BB:CC:DD:01:02"
    private val second = "11:22:33:44:01:02"

    @Test fun identityUsesTheFullAddressEvenWhenNamesAndSuffixesMatch() {
        val directory = mapOf(first to 2, second to 1)
        assertEquals("Zebra 1", ZebraNumbers.displayName(directory, second, "QLn420"))
        assertEquals("Zebra 2", ZebraNumbers.displayName(directory, first.lowercase(), "QLn420"))
        assertEquals("QLn420", ZebraNumbers.displayName(directory, "00:22:33:44:01:02", "QLn420"))
    }

    @Test fun localReassignmentOverridesBothConflictingNumbersAndAddresses() {
        val imported = mapOf(first to 1, second to 2, "AA:BB:CC:DD:EE:FF" to 3)
        assertEquals(mapOf(first to 2, "AA:BB:CC:DD:EE:FF" to 3),
            ZebraNumbers.combine(mapOf(first to 2), imported))
    }

    @Test fun rejectsPackageQrConflictsAndIncompleteLists() {
        for (invalid in listOf("123456", "", "FMNA-ZEBRA:1:", "FMNA-ZEBRA:1:00AABBCCDD0102",
            "FMNA-ZEBRA:1:01AABBCCDD0102:01112233440102", "FMNA-ZEBRA:1:01AABBCCDD0102:02AABBCCDD0102",
            "FMNA-ZEBRA:1:01AABBCCDD0102:0211223344010", "FMNA-ZEBRA:1:01AABBCCDD010X")) {
            assertNull(invalid, ZebraNumbers.decode(invalid))
        }
    }

    @Test fun theEntireFleetFitsInOneScannableQr() {
        val numbers = (1..99).associateBy { "01:23:45:67:89:" + it.toString().padStart(2, '0') }
        val size = 960
        val matrix = QRCodeWriter().encode(ZebraNumbers.encode(numbers), BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.MARGIN to 4, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8"))
        val pixels = IntArray(size * size) { if (matrix[it % size, it / size]) 0xff000000.toInt() else -1 }
        val scan = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels))))
        assertEquals(numbers, ZebraNumbers.decode(scan.text))
    }
}
