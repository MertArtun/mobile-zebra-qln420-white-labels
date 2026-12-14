package com.fmna.zebraqln420

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.TextView
import java.util.UUID
import kotlin.concurrent.thread

internal class RollReportSender(
    private val context: Context,
    private val language: String,
    private val delivery: TextView,
    private val busy: (Boolean) -> Unit,
    private val reportText: () -> String
) {
    private val diagnosticsPreferences = context.getSharedPreferences("fmna_printer_diagnostics", Context.MODE_PRIVATE)
    private fun text(en: String, es: String, tr: String) = UiText.localized(language, en, es, tr)

    fun start() {
        if (diagnosticsPreferences.getBoolean("paired", false)) sendReport(null) else requestPairingCode()
    }

    private fun requestPairingCode() {
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(10))
            hint = text("10 digits", "10 dígitos", "10 haneli kod")
        }
        val dialog = AlertDialog.Builder(context)
            .setTitle(text("Pair phone", "Vincular teléfono", "Telefonu eşleştir"))
            .setMessage(text("Enter the code from the ROLL inbox. It expires in 10 minutes.",
                "Introduce el código del buzón ROLL. Caduca en 10 minutos.",
                "ROLL rapor kutusundaki kodu girin. Kod 10 dakika geçerlidir."))
            .setView(input)
            .setNegativeButton(text("Cancel", "Cancelar", "İptal"), null)
            .setPositiveButton(text("Send", "Enviar", "Gönder"), null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val code = input.text.toString()
            if (code.matches(Regex("[0-9]{10}"))) {
                dialog.dismiss()
                sendReport(code)
            } else input.error = input.hint
        }
    }

    private fun sendReport(code: String?) {
        val report = reportText()
        if (report.isBlank()) return
        val token = diagnosticsPreferences.getString("sender", null) ?: UUID.randomUUID().toString().replace("-", "").also {
            diagnosticsPreferences.edit().putString("sender", it).apply()
        }
        busy(true)
        delivery.text = text("Sending…", "Enviando…", "Gönderiliyor…")
        thread(name = "roll-report") {
            val result = runCatching { RollReports.send(report, token, code) }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy(false)
                delivery.text = result.fold({ receipt ->
                    diagnosticsPreferences.edit().putBoolean("paired", true).apply()
                    text("Report sent", "Informe enviado", "Rapor gönderildi") + " · " + receipt
                }, { error ->
                    if (error is RollReports.PairingRequired) {
                        diagnosticsPreferences.edit().putBoolean("paired", false).apply()
                        text("Request a new code and try again.", "Pide un código nuevo y vuelve a intentarlo.",
                            "Yeni bir eşleştirme kodu alıp tekrar deneyin.")
                    } else text("Delivery not confirmed. Check your connection and retry.",
                        "Envío sin confirmar. Comprueba tu conexión y vuelve a intentarlo.",
                        "Gönderim doğrulanamadı. Bağlantıyı kontrol edip tekrar deneyin.")
                })
            }
        }
    }
}
