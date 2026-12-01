package com.fmna.zebraqln420

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.print.PrintManager
import android.util.Base64
import android.webkit.*
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.Executors

/** The exact bundled warehouse UI, with a native Bluetooth printer transport. */
class WarehouseActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var printer: BluetoothPrinterManager
    private val renderExecutor = Executors.newSingleThreadExecutor()
    private var pendingBluetooth: (() -> Unit)? = null
    private var pendingBluetoothDenied: (() -> Unit)? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var cameraRequest: PermissionRequest? = null
    private var printBusy = false
    private var destroyed = false
    private val printWindows = mutableSetOf<WebView>()

    private val bluetoothPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val action = pendingBluetooth
        val denied = pendingBluetoothDenied
        pendingBluetooth = null
        pendingBluetoothDenied = null
        if (result.values.all { it }) action?.invoke() else denied?.invoke()
    }
    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraRequest?.let { if (granted) it.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) else it.deny() }
        cameraRequest = null
    }
    private val chooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        printer = BluetoothPrinterManager(this)
        web = WebView(this)
        web.setBackgroundColor(Color.rgb(250, 250, 250))
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        setContentView(web)
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            AlertDialog.Builder(this).setTitle("Android System WebView")
                .setMessage("Uygulamayı kullanmak için Android System WebView uygulamasını güncelleyin.")
                .setPositiveButton("Kapat") { _, _ -> finish() }.setCancelable(false).show()
            return
        }
        WebViewCompat.addWebMessageListener(web, "FmnaBluetooth", setOf(ORIGIN)) { _, message, source, isMainFrame, reply ->
            if (isMainFrame && trusted(source)) handleMessage(message.data.orEmpty(), reply)
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (!trusted(request.url)) return null
                return localAsset(request.url.path.orEmpty(), request.isForMainFrame)
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (trusted(request.url)) return false
                if (request.isForMainFrame) openExternal(request.url)
                return true
            }
            override fun onPageFinished(view: WebView, url: String) {
                CookieManager.getInstance().flush()
                if (trusted(Uri.parse(url))) view.evaluateJavascript(
                    "window.print=function(){window.FmnaBluetooth.postMessage(JSON.stringify({id:'system-print',method:'systemPrint'}));};", null
                )
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                try { chooser.launch(params.createIntent()) }
                catch (_: Exception) { callback.onReceiveValue(null); fileCallback = null }
                return true
            }
            override fun onPermissionRequest(request: PermissionRequest) {
                if (!trusted(request.origin) || !request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                    request.deny(); return
                }
                if (ContextCompat.checkSelfPermission(this@WarehouseActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                } else {
                    cameraRequest?.deny()
                    cameraRequest = request
                    cameraPermission.launch(Manifest.permission.CAMERA)
                }
            }
            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                if (cameraRequest == request) cameraRequest = null
            }
            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                if (!isUserGesture) return false
                // HTML print popups get a system-print-only bridge, never Bluetooth.
                val popup = WebView(this@WarehouseActivity)
                printWindows.add(popup)
                popup.settings.javaScriptEnabled = true
                popup.settings.allowFileAccess = false
                popup.settings.allowContentAccess = false
                popup.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                var printing = false
                fun release() { if (printWindows.remove(popup)) popup.destroy() }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addWebMessageListener(popup, "FmnaSystemPrint", setOf(ORIGIN)) { _, _, source, mainFrame, _ ->
                        if (mainFrame && trusted(source) && !printing) {
                            printing = true
                            val delegate = popup.createPrintDocumentAdapter("FMNA Label")
                            val adapter = object : android.print.PrintDocumentAdapter() {
                                override fun onStart() { delegate.onStart() }
                                override fun onLayout(old: android.print.PrintAttributes?, new: android.print.PrintAttributes?, signal: android.os.CancellationSignal?, callback: LayoutResultCallback?, extras: Bundle?) {
                                    delegate.onLayout(old, new, signal, callback, extras)
                                }
                                override fun onWrite(pages: Array<out android.print.PageRange>?, destination: android.os.ParcelFileDescriptor?, signal: android.os.CancellationSignal?, callback: WriteResultCallback?) {
                                    delegate.onWrite(pages, destination, signal, callback)
                                }
                                override fun onFinish() { delegate.onFinish(); release() }
                            }
                            (getSystemService(PRINT_SERVICE) as PrintManager).print("FMNA Label", adapter, null)
                        }
                    }
                    WebViewCompat.addDocumentStartJavaScript(popup,
                        "window.print=function(){window.FmnaSystemPrint.postMessage('print');};", setOf(ORIGIN))
                }
                popup.webChromeClient = object : WebChromeClient() {
                    override fun onCloseWindow(window: WebView) {
                        popup.postDelayed({ if (!printing) release() }, 500)
                    }
                }
                popup.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (request.url.toString() == "about:blank") return false
                        openExternal(request.url)
                        release()
                        return true
                    }
                }
                (resultMsg.obj as WebView.WebViewTransport).webView = popup
                resultMsg.sendToTarget()
                return true
            }
        }
        web.setDownloadListener { url, _, _, _, _ -> openExternal(Uri.parse(url)) }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        })
        // The app ships its own warehouse snapshot, not a redirect to the live site.
        web.loadUrl("$ORIGIN/")
    }

    private fun localAsset(path: String, mainFrame: Boolean): WebResourceResponse {
        val relative = path.removePrefix("/")
        if (relative.split('/').any { it == ".." } || relative.contains('\\')) return notFound()
        val name = if (relative.isBlank()) "index.html" else relative
        val stream = runCatching { assets.open("warehouse/$name") }.getOrElse {
            if (mainFrame && !relative.substringAfterLast('/').contains('.'))
                return WebResourceResponse("text/html", "UTF-8", assets.open("warehouse/index.html"))
            return notFound()
        }
        val mime = when (name.substringAfterLast('.').lowercase()) {
            "html" -> "text/html"; "js", "mjs" -> "application/javascript"; "css" -> "text/css"
            "json" -> "application/json"; "svg" -> "image/svg+xml"; "wasm" -> "application/wasm"
            "woff2" -> "font/woff2"; "woff" -> "font/woff"; "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"; "ico" -> "image/x-icon"; else -> "application/octet-stream"
        }
        return WebResourceResponse(mime, "UTF-8", stream)
    }

    private fun notFound() = WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
    private fun trusted(uri: Uri) = uri.scheme == "https" && uri.host == "warehouse.fmnaplus.com" && (uri.port == -1 || uri.port == 443)
    private fun openExternal(uri: Uri) {
        if (uri.scheme !in setOf("https", "http", "mailto", "tel")) return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { Toast.makeText(this, "Bağlantıyı açacak uygulama bulunamadı.", Toast.LENGTH_SHORT).show() }
    }

    private fun handleMessage(raw: String, reply: JavaScriptReplyProxy) {
        if (raw.length > 12 * 1024 * 1024) return
        val message = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val id = message.optString("id")
        if (id.isBlank() || id.length > 100) return
        fun answer(ok: Boolean, data: JSONObject? = null, error: String? = null) {
            if (destroyed) return
            val result = JSONObject().put("id", id).put("ok", ok)
            if (data != null) result.put("data", data)
            if (error != null) result.put("error", error)
            runCatching { reply.postMessage(result.toString()) }
        }
        val method = message.optString("method")
        if (method == "systemPrint") {
            (getSystemService(PRINT_SERVICE) as PrintManager).print("FMNA Warehouse", web.createPrintDocumentAdapter("FMNA"), null)
            return
        }
        if (method !in setOf("printers", "printText", "printFile")) { answer(false, error = "Bilinmeyen işlem."); return }
        val action = action@{
            if (!printer.isAvailable() || !printer.isEnabled()) {
                answer(false, error = "Bluetooth'u açıp Zebra ile eşleştirin.")
                AlertDialog.Builder(this).setMessage("Bluetooth'u açıp Zebra yazıcıyla eşleştirin.")
                    .setPositiveButton("Bluetooth ayarları") { _, _ -> startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                    .setNegativeButton("Kapat", null).show()
                return@action
            }
            val devices = runCatching { printer.pairedDevices() }.getOrElse {
                answer(false, error = it.message ?: "Bluetooth cihazları okunamadı."); return@action
            }
            fun label(device: PrinterDevice) = "${device.name} • ${device.address}"
            if (method == "printers") {
                answer(true, JSONObject().put("printers", JSONArray(devices.map(::label))))
                if (devices.isEmpty()) AlertDialog.Builder(this)
                    .setMessage("Önce Android Bluetooth ayarlarında Zebra yazıcınızı eşleştirin. Sonra yazıcı listesini yenileyin.")
                    .setPositiveButton("Eşleştir") { _, _ -> startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                    .setNegativeButton("Kapat", null).show()
                return@action
            }
            if (printBusy) { answer(false, error = "Devam eden baskının tamamlanmasını bekleyin."); return@action }
            val selected = message.optString("printer_name")
            val device = devices.firstOrNull { label(it) == selected }
            if (device == null) { answer(false, error = "Yazıcı listesinden eşleştirilmiş Zebra'yı seçin."); return@action }
            val copies = message.optInt("copies", 1)
            if (copies !in 1..20) { answer(false, error = "Kopya sayısı 1–20 olmalı."); return@action }
            printBusy = true
            renderExecutor.execute {
                val prepared = runCatching {
                    if (method == "printText") {
                        val text = message.optString("text")
                        require(text.isNotBlank() && text.length <= 2000) { "QR metni boş veya çok uzun." }
                        val bitmap = QrCodeGenerator.createLabel(text)
                        try { ZplLabelBuilder.rasterLabel(bitmap, copies) } finally { bitmap.recycle() }
                    } else {
                        val bytes = Base64.decode(message.getString("base64"), Base64.DEFAULT)
                        require(bytes.size <= 8 * 1024 * 1024) { "Dosya en fazla 8 MB olabilir." }
                        val bitmap = LabelRasterizer.render(this, bytes, message.optString("mime"), pageIndex = 0)
                        try { ZplLabelBuilder.rasterLabel(bitmap, copies) } finally { bitmap.recycle() }
                    }
                }
                runOnUiThread {
                    if (destroyed) return@runOnUiThread
                    prepared.onSuccess { zpl ->
                        printer.printTo(device, zpl) { sent ->
                            printBusy = false
                            sent.onSuccess { answer(true, JSONObject().put("success", true).put("sent", true)) }
                                .onFailure { answer(false, error = it.message ?: "Baskı gönderilemedi.") }
                        }
                    }.onFailure { printBusy = false; answer(false, error = it.message ?: "Etiket hazırlanamadı.") }
                }
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ||
             ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)) {
            if (pendingBluetooth != null) { answer(false, error = "Bluetooth izin isteğini yanıtlayın."); return }
            pendingBluetooth = action
            pendingBluetoothDenied = { answer(false, error = "Bluetooth izni gerekli.") }
            bluetoothPermissions.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
        } else action()
    }

    override fun onDestroy() {
        destroyed = true
        fileCallback?.onReceiveValue(null)
        cameraRequest?.deny()
        printer.shutdown()
        renderExecutor.shutdownNow()
        printWindows.toList().forEach { it.destroy() }
        printWindows.clear()
        web.destroy()
        super.onDestroy()
    }

    companion object { const val ORIGIN = "https://warehouse.fmnaplus.com" }
}
