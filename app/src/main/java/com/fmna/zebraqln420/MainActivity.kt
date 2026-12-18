package com.fmna.zebraqln420

import android.Manifest
import android.app.AlertDialog
import android.app.Dialog
import android.bluetooth.BluetoothAdapter
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.print.PrintAttributes
import android.print.PrintManager
import android.os.Build
import android.os.Bundle
import android.net.Uri
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.core.view.children
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val fieldTest get() = packageName.endsWith(".rolltest")
    private var uiLanguage = "en"
    private lateinit var updater: AppUpdater
    private var stopFieldUpdates: (() -> Unit)? = null
    private var fieldScreenResumed = false
    private val fieldUpdateCheck = object : Runnable {
        override fun run() {
            if (!fieldScreenResumed) return
            updater.check()
            root.postDelayed(this, 60_000L)
        }
    }
    private fun tr(source: String) = UiText.translate(source, uiLanguage)
    private fun words(en: String, es: String, tr: String = en) = UiText.localized(uiLanguage, en, es, tr)

    private fun fieldStatusRow() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.rgb(239, 246, 255))
        addView(statusView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        for ((code, name) in listOf("tr" to "Türkçe", "en" to "English", "es" to "Español")) {
            val button = secondaryButton(code.uppercase(java.util.Locale.ROOT)) {
                if (uiLanguage != code && !fieldTestBusy()) {
                    val previous = fieldPanel
                    uiLanguage = code
                    getSharedPreferences("fmna_preferences", MODE_PRIVATE).edit().putString("language", code).apply()
                    showWorkspace(MobileModules.printer)
                    if (previous != null) fieldPanel?.restoreDraft(previous)
                }
            }.apply {
                contentDescription = name
                isSelected = code == uiLanguage
                setPadding(0, 0, 0, 0)
                if (isSelected) {
                    background = rounded(PRIMARY, PRIMARY, 12)
                    setTextColor(Color.WHITE)
                }
            }
            addView(button, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(4) })
        }
    }

    private fun chooseLanguage() {
        if (intakeBusy()) return
        AlertDialog.Builder(this).setTitle("Language / Idioma")
            .setSingleChoiceItems(arrayOf("English", "Español"), if (uiLanguage == "es") 1 else 0) { dialog, index ->
                dialog.dismiss()
                val next = if (index == 1) "es" else "en"
                if (next == uiLanguage) return@setSingleChoiceItems
                fun descendants(view: View): List<View> = listOf(view) +
                    if (view is android.view.ViewGroup) (0 until view.childCount).flatMap { descendants(view.getChildAt(it)) } else emptyList()
                val oldViews = descendants(root)
                val inputs = oldViews.filterIsInstance<EditText>().map { it.text.toString() }
                val spinners = oldViews.filterIsInstance<Spinner>().map { it.selectedItemPosition }
                val depotTag = oldViews.firstOrNull { it.isSelected && it.tag in listOf("A", "L", "R", "W") }?.tag
                val photos = intakePhotos.toMap()
                val warehouseState = warehouseIntakeDialog?.saveState()
                warehouseIntakeDialog?.dismiss()
                val module = currentModule
                uiLanguage = next
                getSharedPreferences("fmna_preferences", MODE_PRIVATE).edit().putString("language", next).apply()
                restoringIntake = true
                try {
                if (session == null) showLogin() else showWorkspace(module)
                val newViews = descendants(root)
                newViews.filterIsInstance<Spinner>().zip(spinners).forEach { (view, index) -> if (index in 0 until view.count) view.setSelection(index) }
                newViews.filterIsInstance<EditText>().zip(inputs).forEach { (view, value) -> view.setText(value) }
                restoringDepotSelection = true
                try {
                    if (depotTag != null) newViews.firstOrNull { it.tag == depotTag }?.performClick()
                } finally { restoringDepotSelection = false }
                if (isIntakeModule() && session != null) {
                    if (warehouseState != null) showWarehouseIntakeDialog(warehouseState)
                    photos.forEach { (key, data) -> showIntakePhoto(key, data) }
                }
                } finally { restoringIntake = false }
                if (isAutoFsModule()) onAutoFsStateChanged(autoFsIntake.state.value ?: AutoFsIntakeState())
            }.setNegativeButton(tr("Kapat"), null).show()
    }
    private val api = ApiClient()
    private lateinit var sessions: SessionStore
    private lateinit var printer: BluetoothPrinterManager
    private var session: UserSession? = null
    private var currentModule = MobileModules.autoFsPackage
    private var currentPage = 0
    private var currentSearch = ""
    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var statusView: TextView
    private var pendingPhotoTarget: String? = null
    private var pendingCaptureName: String? = null
    private var photoDraftName: String? = null
    private var intakeStateToRestore: Bundle? = null
    private var warehouseIntakeDialog: WarehouseIntakeDialog? = null
    private val warehouseSubmission by lazy { ViewModelProvider(this)[WarehouseIntakeViewModel::class.java] }
    private val laredoSubmission by lazy { ViewModelProvider(this)[LaredoIntakeViewModel::class.java] }
    private var intakeSaveButton: LoadingButton? = null
    private var intakeResetButton: Button? = null
    private val autoFsIntake by lazy { ViewModelProvider(this)[AutoFsIntakeViewModel::class.java] }
    private var autoFsOrderField: EditText? = null
    private var autoFsRetryButton: Button? = null
    private var syncingAutoFsOrder = false
    private var restoringIntake = false
    private var autoFsDuplicateDialog: AlertDialog? = null
    private var autoFsResultShowing = false
    private var autoFsResultDialog: Dialog? = null
    private fun isIntakeModule() = currentModule.id in setOf(MobileModules.addPackage.id, MobileModules.autoFsPackage.id)
    private fun isAutoFsModule() = currentModule.id == MobileModules.autoFsPackage.id
    private fun intakeBusy() = laredoSubmission.state.value != null || autoFsIntake.state.value?.busy == true
    private var restoringDepotSelection = false
    private var destroyingActivity = false
    private val photoStorage by lazy { IntakePhotoStorage(cacheDir) }
    private val photoCaptureButtons = mutableMapOf<String, Button>()
    private val intakePhotos = mutableMapOf<String, String>()
    private val photoPreviews = mutableMapOf<String, ImageView>()
    private val photoRemoveButtons = mutableMapOf<String, Button>()
    private var afterPrinterPermission: (() -> Unit)? = null
    private val labelExecutor = Executors.newSingleThreadExecutor()
    private val selectedLaredoIds = mutableSetOf<Int>()
    private val recentLaredoSearches = mutableListOf<String>()
    private var afterCameraPermission: (() -> Unit)? = null

    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = afterCameraPermission
        afterCameraPermission = null
        if (granted) action?.invoke() else toast("Kamera izni olmadan QR kodu taranamaz.")
    }

    private val photoPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchPhotoCamera()
        else {
            clearPendingPhoto()
            toast(words("Allow camera access to take a photo.", "Permite el acceso a la cámara para tomar una foto."))
        }
    }

    private val takePhotoLauncher = registerForActivityResult(object : ActivityResultContracts.TakePicture() {
        override fun createIntent(context: Context, input: Uri): Intent = super.createIntent(context, input).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = ClipData.newRawUri("Package photo", input)
        }
    }) { captured ->
        val file = photoStorage.capture(pendingCaptureName)
        val uri = runCatching {
            if (captured && file?.isFile == true) FileProvider.getUriForFile(this, "$packageName.photos", file) else null
        }.getOrNull()
        if (captured && uri == null) toast(words("Could not read the photo. Please try again.", "No se pudo leer la foto. Inténtalo de nuevo."))
        finishPhotoSelection(uri)
    }

    private val photoPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        finishPhotoSelection(uri)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            val action = afterPrinterPermission
            afterPrinterPermission = null
            if (action != null) action() else if (!isAutoFsModule()) showPrinterScreen()
        }
        else { afterPrinterPermission = null; toast(tr("Bluetooth izni olmadan yazıcıya bağlanılamaz.")) }
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { showPrinterScreen() }

    private val numberScanner = registerForActivityResult(ScanContract()) { result ->
        if (fieldTest || session == null) return@registerForActivityResult
        val raw = result.contents ?: return@registerForActivityResult
        val directory = ZebraNumbers.decode(raw)
        if (directory == null) {
            toast(words("Scan the printer list from Zebra Setup.", "Escanea la lista de impresoras de Zebra Setup.",
                "Zebra Setup'taki yazıcı listesini tarayın."))
            return@registerForActivityResult
        }
        val preview = directory.entries.sortedBy { it.value }.joinToString("\n") { (address, number) ->
            "Zebra $number  ·  …${address.takeLast(5)}"
        }
        AlertDialog.Builder(this)
            .setTitle(words("Import printer numbers?", "¿Importar números de impresora?", "Yazıcı numaraları aktarılsın mı?"))
            .setMessage(words("Replaces the previous QR list. Numbers assigned on this phone take priority.",
                "Reemplaza la lista QR anterior. Los números asignados en este teléfono tienen prioridad.",
                "Önceki QR listesini değiştirir. Bu telefonda atanan numaralar önceliklidir.") + "\n\n" + preview)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(words("Import", "Importar", "Aktar")) { _, _ ->
                printer.importNumbers(directory)
                refreshNumberedPrinters()
                toast(words("Printer list imported. Only paired devices appear.", "Lista importada. Solo aparecen dispositivos vinculados.",
                    "Liste aktarıldı. Yalnızca eşleştirilmiş cihazlar görünür."))
            }.show()
    }

    private fun refreshNumberedPrinters() {
        if (session == null || currentModule != MobileModules.printer || !::content.isInitialized) return
        fun panel() = content.children.filterIsInstance<PrinterSettingsPanel>().firstOrNull()
        val previous = panel() ?: return
        if (previous.inProgress) return
        ensurePrinterPermission()
        panel()?.restoreDraft(previous)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedLanguage = getSharedPreferences("fmna_preferences", MODE_PRIVATE).getString("language", null)
        uiLanguage = if (fieldTest) UiText.rollLanguage(savedLanguage, "es")
            else savedLanguage ?: "en"
        updater = AppUpdater(
            this,
            source = if (fieldTest) UpdateSource.ROLL else UpdateSource.PRODUCTION,
            canPrompt = { !fieldTest || (fieldScreenResumed && hasWindowFocus() && fieldPanel?.inProgress != true && setup?.inProgress != true) }
        ) { uiLanguage }
        if (!fieldTest) updater.check()
        window.setWindowAnimations(0)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.attributes = window.attributes.apply { alpha = 1f }
        sessions = SessionStore(this)
        printer = BluetoothPrinterManager(this)
        root = FrameLayout(this)
        setContentView(root)
        if (fieldTest) {
            onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (fieldTestBusy()) return
                    if (technical || setup?.atHome == false) {
                        technical = false
                        ensurePrinterPermission()
                    } else finish()
                }
            })
            showWorkspace(MobileModules.printer)
            return
        }
        session = sessions.load()
        if (session == null) showLogin() else {
            api.token = session!!.token
            intakeStateToRestore = savedInstanceState?.getBundle("intake_form")
            if (intakeStateToRestore != null) {
                pendingPhotoTarget = savedInstanceState?.getString("photo_target")?.takeIf { it in IntakePhotoStorage.TARGETS }
                pendingCaptureName = savedInstanceState?.getString("photo_capture")
                photoDraftName = savedInstanceState?.getString("photo_draft")
            }
            restoringIntake = intakeStateToRestore != null
            showWorkspace()
            intakeStateToRestore?.let(::restoreIntakeForm)
            intakeStateToRestore = null
            restoringIntake = false
        }
        warehouseSubmission.state.observe(this, ::onWarehouseSubmissionChanged)
        laredoSubmission.state.observe(this, ::onLaredoSubmissionChanged)
        autoFsIntake.state.observe(this, ::onAutoFsStateChanged)
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (intakeBusy()) {
                    toast(words("Wait for the package result before leaving.", "Espera el resultado del paquete antes de salir."))
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
    }

    private fun showLogin() {
        warehouseIntakeDialog?.dismiss()
        clearPendingPhoto()
        photoStorage.deletePhotos(photoDraftName)
        photoDraftName = null
        intakePhotos.clear()
        root.removeAllViews()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(34), dp(20), dp(28))
            setBackgroundColor(BRAND_950)
        }
        val brandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        page.addView(secondaryButton(if (uiLanguage == "es") "ES · English" else "EN · Español") { chooseLanguage() }, matchWrap(dp(42)).apply { bottomMargin = dp(14) })
        brandRow.addView(brandLogo(), LinearLayout.LayoutParams(dp(88), dp(68)))
        brandRow.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
            addView(TextView(this@MainActivity).apply { text = "FMNA"; textSize = 34f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) })
            addView(TextView(this@MainActivity).apply { text = "ENTERPRISE PORTAL"; textSize = 10f; letterSpacing = .18f; setTextColor(BRAND_200) })
        })
        page.addView(brandRow, matchWrap(dp(76)))
        page.addView(TextView(this).apply {
            text = tr("Professional Warehouse\nManagement")
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(18), 0, dp(10))
        })
        page.addView(TextView(this).apply {
            text = tr("Amazon dropshipping operasyonlarınızı yönetin, paketleri takip edin ve lojistik iş akışınızı optimize edin.")
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(BRAND_100)
            setPadding(dp(8), 0, dp(8), dp(18))
        })
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("99.9%\nUPTIME", "24/7\nSUPPORT", "1000+\nPACKAGES/DAY").forEach { value ->
            stats.addView(TextView(this).apply {
                text = value; gravity = Gravity.CENTER; textSize = 12f; setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD); background = rounded(Color.argb(30,255,255,255), Color.argb(45,255,255,255), 14)
            }, LinearLayout.LayoutParams(0, dp(72), 1f).apply { marginEnd = dp(7) })
        }
        page.addView(stats, matchWrap(dp(72)))

        val loginCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), 0, dp(22), dp(24))
            background = rounded(Color.WHITE, Color.WHITE, 24)
            elevation = dp(16).toFloat()
        }
        loginCard.addView(View(this).apply { background = rounded(BRAND_500, BRAND_500, 8) }, matchWrap(dp(6)))
        loginCard.addView(TextView(this).apply { text = tr("Welcome Back"); textSize = 25f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(23), 0, dp(3)) })
        loginCard.addView(TextView(this).apply { text = tr("Sign in to your warehouse account"); textSize = 13f; setTextColor(MUTED); setPadding(0, 0, 0, dp(18)) })
        val email = field(tr("E-posta"), InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS).apply {
            setText(getSharedPreferences("fmna_mobile_session", MODE_PRIVATE).getString("last_email", ""))
        }
        val password = field(tr("Şifre"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val error = TextView(this).apply { setTextColor(Color.rgb(190, 35, 35)); setPadding(0, dp(10), 0, 0) }
        val login = primaryButton(tr("Giriş Yap"))
        val submit = {
            val mail = email.text.toString().trim()
            val pass = password.text.toString()
            if (mail.isBlank() || pass.isBlank()) error.text = tr("E-posta ve şifre zorunludur.")
            else {
                login.isEnabled = false
                login.text = tr("Bağlanıyor…")
                error.text = ""
                api.login(mail, pass) { result ->
                    login.isEnabled = true
                    login.text = tr("Giriş Yap")
                    result.onSuccess {
                        session = it
                        api.token = it.token
                        sessions.save(it)
                        getSharedPreferences("fmna_mobile_session", MODE_PRIVATE).edit().putString("last_email", mail).apply()
                        showWorkspace()
                    }.onFailure { failure -> error.text = failure.message ?: tr("Giriş yapılamadı.") }
                }
            }
        }
        password.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        login.setOnClickListener { submit() }
        loginCard.addView(label(tr("Email Address")))
        loginCard.addView(email, matchWrap(dp(52)))
        loginCard.addView(label(tr("Password")))
        val passwordRow = FrameLayout(this)
        password.setPadding(dp(12), 0, dp(52), 0)
        passwordRow.addView(password, FrameLayout.LayoutParams(-1, -1))
        passwordRow.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_visibility)
            contentDescription = tr("Şifreyi göster")
            setBackgroundColor(Color.TRANSPARENT)
            var visible = false
            setOnClickListener {
                val cursor = password.selectionStart.coerceAtLeast(0)
                visible = !visible
                password.transformationMethod = if (visible) null else android.text.method.PasswordTransformationMethod.getInstance()
                password.setSelection(cursor.coerceAtMost(password.length()))
                setImageResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility)
                contentDescription = if (visible) tr("Şifreyi gizle") else tr("Şifreyi göster")
            }
        }, FrameLayout.LayoutParams(dp(48), -1, Gravity.END))
        loginCard.addView(passwordRow, matchWrap(dp(52)))
        val passwordTools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        passwordTools.addView(Button(this).apply {
            text = tr("Yapıştır")
            textSize = 11f
            isAllCaps = false
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val pasted = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString().orEmpty()
                if (pasted.isBlank()) toast(tr("Android panosunda metin bulunamadı."))
                else {
                    val start = password.selectionStart.coerceAtLeast(0)
                    password.text.insert(start, pasted)
                    password.requestFocus()
                }
            }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)))
        loginCard.addView(passwordTools, matchWrap(dp(50)))
        loginCard.addView(error, matchWrap())
        loginCard.addView(space(8))
        loginCard.addView(login, matchWrap(dp(54)))
        loginCard.addView(TextView(this).apply {
            text = "© 2026 FMNA. All rights reserved."
            textSize = 11f
            setTextColor(Color.rgb(161,161,170))
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        })
        page.addView(space(24))
        page.addView(loginCard, matchWrap())
        root.addView(ScrollView(this).apply { addView(page) })
    }

    private fun showWorkspace(initialModule: MobileModule = MobileModules.autoFsPackage) {
        root.removeAllViews()
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }
        val appBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setBackgroundColor(Color.WHITE)
            elevation = dp(5).toFloat()
        }
        val menu = Button(this).apply {
            text = "☰"; textSize = 24f; setTextColor(MUTED); background = rounded(Color.WHITE, Color.TRANSPARENT, 12)
            setOnClickListener { showNavigationDrawer() }
        }
        titleView = TextView(this).apply {
            text = "FMNA+ Warehouse"
            textSize = 18f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
        }
        if (!fieldTest) appBar.addView(menu, LinearLayout.LayoutParams(dp(48), dp(48)))
        appBar.addView(titleView, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) })
        appBar.addView(secondaryButton(tr("Yazıcı")) { if (!intakeBusy() && !fieldTestBusy()) { technical = false; ensurePrinterPermission() } }, LinearLayout.LayoutParams(dp(82), dp(48)))

        statusView = TextView(this).apply {
            textSize = 12f
            setTextColor(MUTED)
            setPadding(dp(16), dp(6), dp(16), dp(6))
            setBackgroundColor(Color.rgb(239, 246, 255))
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(24))
        }
        val contentScroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        shell.addView(appBar)
        shell.addView(if (fieldTest) fieldStatusRow() else statusView, matchWrap())
        shell.addView(contentScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(shell)
        if (fieldTest) {
            currentModule = MobileModules.printer
            titleView.text = getString(applicationInfo.labelRes)
            val updateButton = secondaryButton(words("Check for updates", "Buscar actualizaciones", "Güncellemeleri kontrol et")) {
                if (!fieldTestBusy()) updater.check(manual = true)
            }
            shell.addView(updateButton, 2, matchWrap(dp(48)))
            status(updater.installedVersionName)
            stopFieldUpdates?.invoke()
            stopFieldUpdates = updater.observeStatus { update ->
                updateButton.text = when (update.state) {
                    AppUpdateState.CHECKING -> words("Checking for updates…", "Buscando actualizaciones…", "Güncellemeler kontrol ediliyor…")
                    AppUpdateState.AVAILABLE -> words("Update available", "Actualización disponible", "Güncelleme var") +
                        " · ${update.latestVersionName.orEmpty()}"
                    else -> words("Check for updates", "Buscar actualizaciones", "Güncellemeleri kontrol et")
                }
            }
            fieldPanel = null
            ensurePrinterPermission()
        } else openModule(initialModule)
    }

    private fun showNavigationDrawer() {
        val dialog = android.app.Dialog(this, android.R.style.Theme_Material_Light_NoActionBar).apply {
            window?.setBackgroundDrawableResource(android.R.color.transparent)
        }
        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(18))
            setBackgroundColor(Color.rgb(250,250,250))
        }
        val logo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        logo.addView(brandLogo(), LinearLayout.LayoutParams(dp(68), dp(52)))
        logo.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,0,0)
            addView(TextView(this@MainActivity).apply { text="FMNA"; textSize=21f; setTextColor(TEXT); setTypeface(typeface,Typeface.BOLD) })
            addView(TextView(this@MainActivity).apply { text="ENTERPRISE"; textSize=9f; letterSpacing=.15f; setTextColor(MUTED) })
        }, LinearLayout.LayoutParams(0, dp(54), 1f))
        logo.addView(Button(this).apply { text="×"; textSize=24f; background=rounded(Color.TRANSPARENT); setOnClickListener { dialog.dismiss() } }, LinearLayout.LayoutParams(dp(46),dp(46)))
        drawer.addView(logo)
        val drawerBody = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val versionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.WHITE, Color.rgb(228,228,231), 12)
        }
        versionCard.addView(TextView(this).apply {
            text = words("Version", "Versión") + " ${updater.installedVersionName} (${updater.installedVersionCode})"
            textSize = 15f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
        }, matchWrap())
        val updateStatus = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(5), 0, dp(10))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        versionCard.addView(updateStatus, matchWrap())
        val checkUpdate = secondaryButton(words("Check for updates", "Buscar actualizaciones", "Güncellemeleri kontrol et")) { updater.check(manual = true) }
            .apply { minimumHeight = dp(48) }
        versionCard.addView(checkUpdate, matchWrap())
        val stopObservingUpdates = updater.observeStatus { update ->
            updateStatus.text = when (update.state) {
                AppUpdateState.NOT_CHECKED -> words("Not checked yet", "Aún no comprobado")
                AppUpdateState.CHECKING -> words("Checking for updates…", "Buscando actualizaciones…", "Güncellemeler kontrol ediliyor…")
                AppUpdateState.CURRENT -> words("Up to date", "Actualizada")
                AppUpdateState.AVAILABLE -> words("New version available", "Nueva versión disponible") + " · ${update.latestVersionName.orEmpty()}"
                AppUpdateState.FAILED -> words("Could not check — try again", "No se pudo comprobar — reintenta")
                AppUpdateState.DEVELOPMENT -> words("Development build", "Versión de desarrollo")
            }
            updateStatus.setTextColor(when (update.state) {
                AppUpdateState.CURRENT -> Color.rgb(4, 120, 87)
                AppUpdateState.AVAILABLE -> BRAND_600
                AppUpdateState.FAILED -> Color.rgb(180, 83, 9)
                else -> MUTED
            })
            checkUpdate.isEnabled = update.state != AppUpdateState.CHECKING
        }
        dialog.setOnDismissListener { stopObservingUpdates() }
        drawerBody.addView(versionCard, matchWrap().apply { topMargin = dp(12) })
        drawerBody.addView(secondaryButton(if (uiLanguage == "es") "ES · English" else "EN · Español") { dialog.dismiss(); chooseLanguage() }, matchWrap(dp(44)).apply { topMargin = dp(14) })
        drawerBody.addView(TextView(this).apply { text=tr("MAIN MENU"); textSize=11f; letterSpacing=.12f; setTextColor(MUTED); setTypeface(typeface,Typeface.BOLD); setPadding(dp(6),dp(28),0,dp(10)) })
        val menuScrollContent = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        visibleModules().forEach { module ->
            val active = module.id == currentModule.id
            menuScrollContent.addView(TextView(this).apply {
                text = "${moduleIcon(module.id)}    ${tr(module.title)}"
                textSize = 15f; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(16),0,dp(12),0)
                setTextColor(if(active) TEXT else Color.rgb(82,82,91)); setTypeface(typeface, if(active) Typeface.BOLD else Typeface.NORMAL)
                background = rounded(if(active) Color.WHITE else Color.TRANSPARENT, if(active) Color.rgb(228,228,231) else Color.TRANSPARENT, 16)
                elevation = if(active) dp(2).toFloat() else 0f
                setOnClickListener { dialog.dismiss(); openModule(module) }
            }, matchWrap(dp(56)).apply { bottomMargin=dp(5) })
        }
        drawerBody.addView(menuScrollContent)
        drawer.addView(ScrollView(this).apply { addView(drawerBody) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,0,1f))
        drawer.addView(LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(12),dp(10),dp(8),dp(10)); background=rounded(Color.WHITE,Color.rgb(228,228,231),16)
            addView(TextView(this@MainActivity).apply { text=userInitials(); gravity=Gravity.CENTER; setTextColor(Color.WHITE); setTypeface(typeface,Typeface.BOLD); background=rounded(BRAND_600,BRAND_500,50) },LinearLayout.LayoutParams(dp(42),dp(42)))
            addView(LinearLayout(this@MainActivity).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(10),0,0,0); addView(TextView(this@MainActivity).apply{text=session?.name?.ifBlank{"Admin User"};setTextColor(TEXT);setTypeface(typeface,Typeface.BOLD)});addView(TextView(this@MainActivity).apply{text=session?.email;setTextColor(MUTED);textSize=11f}) },LinearLayout.LayoutParams(0,dp(46),1f))
            addView(Button(this@MainActivity).apply{text="↪";setTextColor(MUTED);background=rounded(Color.TRANSPARENT);setOnClickListener{dialog.dismiss();confirmLogout()}},LinearLayout.LayoutParams(dp(44),dp(44)))
        })
        dialog.setContentView(drawer)
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * .88f).toInt(), LinearLayout.LayoutParams.MATCH_PARENT)
        dialog.window?.setGravity(Gravity.START)
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * .88f).toInt(), LinearLayout.LayoutParams.MATCH_PARENT)
        dialog.window?.setGravity(Gravity.START)
        updater.check(notifyAvailable = false)
    }

    private fun userInitials(): String = (session?.name?.ifBlank { session?.email } ?: "FM").split(" ", "@").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    private fun brandLogo() = ImageView(this).apply {
        setImageResource(R.drawable.fmnaship_logo)
        contentDescription = "FMNAship"
        scaleType = ImageView.ScaleType.FIT_CENTER
        background = rounded(Color.WHITE, Color.WHITE, 12)
        clipToOutline = true
    }
    private fun moduleIcon(id: String) = when(id) { "dashboard"->"▦"; "laredo","san-antonio"->"▣"; "inventory","monterrey"->"⌂"; "tasks","actions"->"☑"; "returns","monterrey-return"->"↶"; "printer"->"▤"; "custom-cost"->"$"; "box-exclusion"->"⊘"; "shipments"->"➜"; else->"•" }

    private fun visibleModules(): List<MobileModule> {
        return MobileModules.all
    }

    private fun openModule(module: MobileModule) {
        if (!restoringIntake && intakeBusy() && module.id != currentModule.id) {
            toast(words("Wait for the package result before leaving.", "Espera el resultado del paquete antes de salir."))
            return
        }
        if (isAutoFsModule() && module.id != currentModule.id) autoFsIntake.reset()
        autoFsOrderField = null
        autoFsRetryButton = null
        currentModule = module
        currentPage = 0
        currentSearch = ""
        titleView.text = tr(module.title)
        when (module.id) {
            "dashboard" -> showDashboard()
            "printer" -> ensurePrinterPermission()
            "san-antonio" -> showInboundPackageForm()
            "auto-fs-package" -> showInboundPackageForm(autoFs = true)
            "laredo" -> showLaredoInventory()
            else -> showDataModule(module)
        }
    }

    private fun showInboundPackageForm(autoFs: Boolean = false) {
        warehouseIntakeDialog?.dismiss()
        if (intakeStateToRestore == null) {
            clearPendingPhoto()
            photoStorage.deletePhotos(photoDraftName)
            photoDraftName = null
        }
        content.removeAllViews(); intakePhotos.clear(); photoPreviews.clear(); photoRemoveButtons.clear(); photoCaptureButtons.clear(); status(tr("Yeni paket girişi"))
        content.addView(LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(17),dp(18),dp(17));background=rounded(Color.WHITE,Color.rgb(228,228,231),18)
            addView(TextView(this@MainActivity).apply{text=if(autoFs) "✦  READ AI" else tr("▣  PAKET EKLE");textSize=11f;setTextColor(Color.rgb(29,78,216));setTypeface(typeface,Typeface.BOLD)})
            addView(TextView(this@MainActivity).apply{text=if(autoFs) tr("Paket Ekle") else tr("San Antonio Paket Girişi");textSize=22f;setTextColor(TEXT);setTypeface(typeface,Typeface.BOLD);setPadding(0,dp(8),0,dp(4))})
        },matchWrap().apply{bottomMargin=dp(12)})

        val intakePreferences = getSharedPreferences("fmna_preferences", MODE_PRIVATE)
        var selectedDepot = intakePreferences.getString("intakeDepot", "")
            ?.takeIf { it in setOf("A", "L", "R", "W") }.orEmpty()
        var savePackageButton: Button? = null
        val depot = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val depotButtons = mutableListOf<Button>()
        listOf("A" to "Apodaca", "L" to "Laredo", "R" to "Return", "W" to "Warehouse").forEach { (code, name) ->
            val button = secondaryButton("$code\n$name") {
                selectedDepot = code
                if (!restoringDepotSelection) intakePreferences.edit().putString("intakeDepot", code).apply()
                savePackageButton?.visibility = if (code == "W") View.GONE else View.VISIBLE
                depotButtons.forEach { it.isSelected = it.tag == code; it.background = rounded(Color.rgb(248,250,252), Color.rgb(226,232,240), 12) }
                depotButtons.first { it.tag == code }.background = rounded(BRAND_50, BRAND_500, 12)
                if (code == "W" && !restoringDepotSelection) showWarehouseIntakeDialog()
            }.apply {
                tag = code; textSize = 11f; setPadding(dp(2), 0, dp(2), 0)
                isSelected = code == selectedDepot
                if (isSelected) background = rounded(BRAND_50, BRAND_500, 12)
            }
            depotButtons.add(button)
            depot.addView(button, LinearLayout.LayoutParams(0, dp(64), 1f).apply { marginEnd = dp(4) })
        }
        val labelPhoto=photoButton(tr("Etiket Fotoğrafı *"),"labelPhoto")
        val packagePhoto=photoButton(tr("Paket Fotoğrafı *"),"packagePhoto")
        content.addView(formCard(tr("FOTOĞRAFLAR VE DEPO")).apply {
            addView(label(tr("Depo *")));addView(depot,matchWrap(dp(64)));addView(space(12));addView(labelPhoto,matchWrap());addView(space(8));addView(packagePhoto,matchWrap())
        },matchWrap().apply{bottomMargin=dp(12)})

        val orderId=field(tr("FS000000 (opsiyonel)"),InputType.TYPE_CLASS_TEXT).apply { filters=arrayOf(android.text.InputFilter.LengthFilter(if(autoFs) 10 else 8)) }
        if (autoFs) {
            autoFsOrderField = orderId
            orderId.setText(autoFsIntake.state.value?.orderId.orEmpty())
            orderId.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (!syncingAutoFsOrder && !restoringIntake) autoFsIntake.setOrderId(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
            autoFsRetryButton = secondaryButton(words("Read photo again", "Volver a leer la foto")) {
                session?.token?.let(autoFsIntake::retryPhoto)
            }
            content.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(15), dp(16), dp(16))
                background = rounded(Color.rgb(238,242,255), Color.rgb(199,210,254), 16)
                addView(autoFsRetryButton, matchWrap(dp(46)))
            }, matchWrap().apply { bottomMargin = dp(12) })
        }
        content.addView(formCard(tr("PAKET DETAYLARI")).apply {
            addView(label(tr("FS Kodu")));addView(orderId,matchWrap(dp(52)))
        },matchWrap().apply{bottomMargin=dp(12)})

        val units=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf(tr("Metrik — cm / kg"),tr("Imperial — in / lb"))) }
        val length=numberField(tr("Uzunluk *"));val width=numberField(tr("Genişlik *"));val height=numberField(tr("Yükseklik *"));val weight=numberField(tr("Ağırlık *"))
        var previousUnit = (intakeStateToRestore?.getInt("unit")
            ?: getSharedPreferences("fmna_preferences", MODE_PRIVATE).getInt("unitIndex", 0)).coerceIn(0, 1)
        units.setSelection(previousUnit)
        units.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position != previousUnit) {
                    listOf(length, width, height).forEach { input ->
                        input.text.toString().replace(',', '.').toDoubleOrNull()?.let {
                            input.setText(String.format(java.util.Locale.US, "%.2f", if (position == 1) it / 2.54 else it * 2.54))
                        }
                    }
                    weight.text.toString().replace(',', '.').toDoubleOrNull()?.let {
                        weight.setText(String.format(java.util.Locale.US, "%.2f", if (position == 1) it / 0.453592 else it * 0.453592))
                    }
                    previousUnit = position
                    getSharedPreferences("fmna_preferences", MODE_PRIVATE).edit().putInt("unitIndex", position).apply()
                }
                listOf(length, width, height).forEachIndexed { index, input -> input.hint = listOf(tr("Uzunluk"), tr("Genişlik"), tr("Yükseklik"))[index] + if (position == 0) " (cm)" else " (in)" }
                weight.hint = if (position == 0) tr("Ağırlık (kg)") else tr("Ağırlık (lb)")
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        content.addView(formCard(tr("ÖLÇÜLER VE AĞIRLIK")).apply {
            addView(label(tr("Birim Sistemi")));addView(units,matchWrap(dp(52)));addView(label(tr("Uzunluk")));addView(length,matchWrap(dp(52)));addView(label(tr("Genişlik")));addView(width,matchWrap(dp(52)));addView(label(tr("Yükseklik")));addView(height,matchWrap(dp(52)));addView(label(tr("Ağırlık")));addView(weight,matchWrap(dp(52)))
        },matchWrap().apply{bottomMargin=dp(12)})

        val notes=EditText(this).apply{hint=tr("Paketle ilgili ek notlar…");minLines=3;gravity=Gravity.TOP;setPadding(dp(14),dp(12),dp(14),dp(12));background=rounded(Color.rgb(250,250,250),Color.rgb(212,212,216),12);setTextColor(TEXT);setHintTextColor(MUTED)}
        content.addView(formCard(tr("NOTLAR"),tr("Operasyon ekibi için gerekli açıklamaları ekleyin.")).apply{addView(notes,matchWrap(dp(110)))},matchWrap().apply{bottomMargin=dp(12)})
        val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        val reset=secondaryButton(tr("Sıfırla")) {
            if (!intakeBusy()) {
                if (autoFs) autoFsIntake.reset()
                showInboundPackageForm(autoFs)
            }
        }
        val submit=LoadingButton(this).apply {
            textSize = 14f; isAllCaps = false; stateListAnimator = null; elevation = 0f
            setTextColor(Color.WHITE); background = rounded(PRIMARY, PRIMARY, 12)
            backgroundTintList = null
        }
        intakeSaveButton = submit
        intakeResetButton = reset
        updateIntakeSaveState()
        savePackageButton = submit
        submit.visibility = if (selectedDepot == "W") View.GONE else View.VISIBLE
        actions.addView(reset,LinearLayout.LayoutParams(0,dp(54),1f).apply{marginEnd=dp(5)});actions.addView(submit,LinearLayout.LayoutParams(0,dp(54),1f).apply{marginStart=dp(5)})
        content.addView(actions)
        submit.setOnClickListener {
            if (intakeBusy()) return@setOnClickListener
            val depotCode=selectedDepot
            if (depotCode == "W") { showWarehouseIntakeDialog(); return@setOnClickListener }
            val numeric=listOf(length,width,height,weight).map{it.text.toString().replace(',', '.').toDoubleOrNull()}
            val fs=orderId.text.toString().trim().uppercase()
            val validation=when {
                depotCode.isBlank()->tr("Lütfen depo seçin.")
                numeric.any{it==null||!it.isFinite()||it<=0.0}->tr("Uzunluk, genişlik, yükseklik ve ağırlık sıfırdan büyük olmalıdır.")
                fs.isNotBlank()&&!Regex(if(autoFs) "^FS\\d{6,8}$" else "^FS\\d{6}$").matches(fs)->if(autoFs) words("FS must be followed by 6–8 digits.", "FS debe ir seguido de 6–8 dígitos.") else tr("FS kodu FS + 6 rakam biçiminde olmalıdır.")
                intakePhotos["labelPhoto"].isNullOrBlank()->tr("Etiket fotoğrafı zorunludur.")
                intakePhotos["packagePhoto"].isNullOrBlank()->tr("Paket fotoğrafı zorunludur.")
                else->null
            }
            if(validation!=null){toast(validation);status(validation);return@setOnClickListener}
            val metric=units.selectedItemPosition==0
            val body=JSONObject().apply {
                if(fs.isNotBlank())put("orderId",fs);put("sideA",numeric[0]);put("sideB",numeric[1]);put("sideC",numeric[2]);put("weight",numeric[3]);put("image1","");put("image2",intakePhotos["labelPhoto"]);put("image3",intakePhotos["packagePhoto"]);put("image4","");put("inboundTracking","");put("notes",notes.text.toString().trim());put("warehouseType",depotCode);put("dimensionsType",if(metric)"Kg" else "In")
            }
            if (autoFs) {
                session?.token?.let {
                    if (!autoFsIntake.save(body, it)) toast(words("Wait for FS reading, or enter the FS manually.", "Espera la lectura FS o introduce el FS manualmente."))
                }
                return@setOnClickListener
            }
            val desi = (numeric[0]!! * numeric[1]!! * numeric[2]!!) / if (metric) 5000.0 else 139.0
            val token = session?.token ?: return@setOnClickListener
            status(tr("Paket kaydediliyor…"))
            laredoSubmission.submit(LaredoIntakeViewModel.Request(body, desi, "", token))
        }
        if (autoFs) onAutoFsStateChanged(autoFsIntake.state.value ?: AutoFsIntakeState())
    }

    private fun updateIntakeSaveState() {
        val phase = if (isAutoFsModule()) autoFsIntake.state.value?.savePhase else null
        val busy = intakeBusy()
        val loading = laredoSubmission.state.value != null || phase in setOf("saving", "checking_label")
        val label = if (phase == "checking_label") words("Checking label…", "Verificando…")
            else tr(if (loading) "Kaydediliyor…" else "Paketi Kaydet")
        intakeSaveButton?.setLoading(loading, label)
        intakeSaveButton?.isEnabled = !busy
        intakeResetButton?.isEnabled = !busy
    }

    private fun onLaredoSubmissionChanged(receipt: SingleSubmission.Receipt<LaredoIntakeViewModel.Request, JSONObject>?) {
        updateIntakeSaveState()
        val result = receipt?.result ?: return
        if (isFinishing || isDestroyed) return
        val request = receipt.request
        laredoSubmission.acknowledge()
        if (request.token != session?.token) return
        result.onSuccess { response ->
            val boxId = extractCreatedBoxId(response)
            // A successful create must clear the form even if the receipt lacks a QR ID.
            if (currentModule.id == MobileModules.addPackage.id) showInboundPackageForm()
            status(tr("Paket başarıyla kaydedildi"))
            if (boxId.isBlank()) {
                toast(tr("Paket kaydedildi ancak API cevabında Box ID bulunamadı."))
            } else showQrPrintModal(boxId, request.desi, request.tracking)
        }.onFailure { error ->
            if (!request.force && error is ApiException && error.body?.optBoolean("duplicate") == true) {
                AlertDialog.Builder(this).setTitle(tr("Bu paket zaten kayıtlı"))
                    .setMessage(error.message + words("\nCreate another package anyway?", "\n¿Crear otro paquete de todos modos?"))
                    .setPositiveButton(tr("Yine de ekle")) { _, _ ->
                        if (request.token == session?.token) laredoSubmission.submit(request.copy(force = true))
                    }
                    .setNegativeButton(tr("Vazgeç"), null).show()
            } else showError(error)
        }
    }

    private fun onAutoFsStateChanged(state: AutoFsIntakeState) {
        if (!isAutoFsModule() || isFinishing || isDestroyed || restoringIntake || intakeStateToRestore != null) return
        if (!autoFsIntake.isForSession(session?.token.orEmpty())) return
        val input = autoFsOrderField ?: return
        if (input.text.toString() != state.orderId) {
            syncingAutoFsOrder = true
            try { input.setText(state.orderId); input.setSelection(input.length()) }
            finally { syncingAutoFsOrder = false }
        }
        formViews(content).forEach { if (it is EditText || it is Button || it is Spinner) it.isEnabled = !state.busy }
        updateIntakeSaveState()
        autoFsRetryButton?.isEnabled = !state.busy && !intakePhotos["labelPhoto"].isNullOrBlank() && state.photoPhase !in setOf("preparing", "queued", "processing")
        when (state.savePhase) {
            "saving" -> status(words("Saving package…", "Guardando paquete…"))
            "checking_label" -> status(words("Package saved. Checking Auto Label rules…", "Paquete guardado. Comprobando reglas de Auto Label…"))
            "duplicate" -> if (autoFsDuplicateDialog?.isShowing != true) {
                autoFsDuplicateDialog = AlertDialog.Builder(this).setTitle(tr("Bu paket zaten kayıtlı"))
                    .setMessage(state.saveError.orEmpty() + words("\nCreate another package anyway?", "\n¿Crear otro paquete de todos modos?"))
                    .setPositiveButton(tr("Yine de ekle")) { _, _ -> autoFsIntake.confirmDuplicate() }
                    .setNegativeButton(tr("Vazgeç")) { _, _ -> autoFsIntake.dismissDuplicate() }
                    .setOnCancelListener { autoFsIntake.dismissDuplicate() }.show()
            }
            "failed" -> {
                val error = state.saveError.orEmpty()
                autoFsIntake.consumeSaveResult()
                status(error)
                AlertDialog.Builder(this).setTitle(words("Could not save package", "No se pudo guardar el paquete"))
                    .setMessage(error).setPositiveButton(tr("Tamam"), null).show()
            }
            "completed" -> state.receipt?.let { receipt ->
                if (autoFsResultShowing) return@let
                autoFsResultShowing = true
                status(words("Package saved: Box ${receipt.boxId}", "Paquete guardado: Box ${receipt.boxId}"))
                if (receipt.boxId.isBlank()) {
                    autoFsResultDialog = AlertDialog.Builder(this).setTitle(words("Package saved", "Paquete guardado"))
                        .setMessage(words("No Box ID was returned. Check inventory before creating another package.", "No se recibió Box ID. Revisa el inventario antes de crear otro paquete."))
                        .setPositiveButton(tr("Tamam"), null).create().apply {
                            setOnDismissListener { finishAutoFsReceipt() }; show()
                        }
                } else {
                    val decision = receipt.label
                    if (decision?.outcome == "label" && decision.shippingLabel != null) {
                        prepareLabelPrintDialog(LabelJob(boxId = receipt.boxId, url = decision.shippingLabel,
                            carrier = decision.carrierName, pageIndex = carrierPageIndex(decision.carrierName),
                            warehouseId = decision.identity.id, orderId = decision.identity.orderId),
                            onClosed = ::finishAutoFsReceipt,
                            onFailed = { showAutoFsReceiptQr(receipt, words("Package saved. The shipping label could not be downloaded; use the Box ID QR.", "Paquete guardado. No se pudo descargar la etiqueta; usa el QR del Box ID.")) })
                    } else {
                        showAutoFsReceiptQr(receipt)
                    }
                }
            }
        }
    }

    private fun showAutoFsReceiptQr(receipt: AutoFsSaveReceipt, notice: String? = receipt.reason) {
        val body = receipt.payload
        val desi = body.optDouble("sideA", 0.0) * body.optDouble("sideB", 0.0) * body.optDouble("sideC", 0.0) /
            if (body.optString("dimensionsType") == "Kg") 5000.0 else 139.0
        showQrPrintModal(receipt.boxId, desi, body.optString("inboundTracking"),
            notice?.takeIf { it.isNotBlank() } ?: words("No shipping label was assigned. Use the Box ID QR.", "No se asignó etiqueta de envío. Usa el QR del Box ID."),
            onClosed = ::finishAutoFsReceipt)
    }

    private fun finishAutoFsReceipt() {
        if (destroyingActivity || isChangingConfigurations || isFinishing || isDestroyed) return
        autoFsResultShowing = false
        autoFsResultDialog = null
        autoFsIntake.consumeSaveResult()
        autoFsIntake.reset()
        showInboundPackageForm(autoFs = true)
    }

    private fun showWarehouseIntakeDialog(saved: Bundle? = null) {
        if (warehouseIntakeDialog?.isShowing == true || isFinishing || isDestroyed) return
        lateinit var form: WarehouseIntakeDialog
        form = WarehouseIntakeDialog(this, ::words, ::photoButton) { input ->
            submitWarehouseIntake(form, input)
        }
        warehouseIntakeDialog = form
        form.setOnDismissListener {
            if (warehouseIntakeDialog === form) {
                warehouseIntakeDialog = null
                if (!destroyingActivity) {
                    if (pendingPhotoTarget in WarehouseIntakeInput.PHOTO_KEYS) clearPendingPhoto()
                    WarehouseIntakeInput.PHOTO_KEYS.forEach { key ->
                        intakePhotos.remove(key)
                        photoPreviews.remove(key)?.setImageDrawable(null)
                        photoCaptureButtons.remove(key)
                        photoRemoveButtons.remove(key)
                    }
                }
            }
        }
        if (saved != null) form.restoreState(saved)
        form.setBusy(warehouseSubmission.state.value != null)
        form.show()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            onWarehouseSubmissionChanged(warehouseSubmission.state.value)
        }
    }

    private fun submitWarehouseIntake(form: WarehouseIntakeDialog, input: WarehouseIntakeInput) {
        if (warehouseIntakeDialog !== form || form.busy || warehouseSubmission.state.value != null) return
        val submittedSession = session ?: return
        val values = try {
            input.payload(intakePhotos, submittedSession.email, java.time.Instant.now().toString())
        } catch (error: WarehouseIntakeValidationException) {
            val message = if (error.field in WarehouseIntakeInput.PHOTO_KEYS) {
                words("All four photos are required.", "Las cuatro fotos son obligatorias.")
            } else if (error.field == "cargoStock") {
                words("Enter a whole number for stock, or leave it blank.", "Introduce un número entero para existencias o déjalo vacío.")
            } else {
                words("Enter a valid number, or leave it blank.", "Introduce un número válido o déjalo vacío.")
            }
            form.showValidation(error.field, message)
            toast(message)
            return
        }
        val body = JSONObject().apply { values.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) } }
        form.setBusy(true)
        warehouseSubmission.submit(input, body, submittedSession.token)
    }

    private fun onWarehouseSubmissionChanged(submission: WarehouseIntakeViewModel.Submission?) {
        if (submission?.result != null && submission.token != session?.token) {
            warehouseSubmission.acknowledge()
            return
        }
        val form = warehouseIntakeDialog ?: return
        if (!form.isShowing || isFinishing || isDestroyed) return
        if (submission == null) { form.setBusy(false); return }
        if (submission.token != session?.token) return
        form.setBusy(true)
        val result = submission.result ?: return
        warehouseSubmission.acknowledge()
        form.setBusy(false)
        result.onSuccess { boxId ->
            form.dismiss()
            status(tr("Paket başarıyla kaydedildi"))
            if (boxId.isNotBlank()) {
                showQrPrintModal(boxId, submission.input.desi(), submission.input.inboundTracking.trim())
            } else {
                toast(words("Package saved. Its ID could not be retrieved for QR printing.",
                    "Paquete guardado. No se pudo obtener su ID para imprimir el QR."))
            }
        }.onFailure { error ->
            form.showValidation("", error.message ?: words("Could not save the package.", "No se pudo guardar el paquete."))
            if (error is ApiException && error.status == 401) { form.dismiss(); showError(error) }
        }
    }

    private fun extractCreatedBoxId(response: JSONObject): String {
        val containers = buildList {
            add(response)
            response.optJSONObjectAny("data", "Data")?.let(::add)
        }
        containers.forEach { container ->
            container.optJSONObjectAny("newEntity", "NewEntity")?.let { entity ->
                entity.optStringAny("boxId", "BoxId", "id", "Id")
                    .takeIf { it.isNotBlank() }
                    ?.let { return it }
            }
            container.optStringAny("boxId", "BoxId", "id", "Id")
                .takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return ""
    }

    private fun showQrPrintModal(boxId: String, desi: Double, inboundTracking: String, notice: String? = null, onClosed: (() -> Unit)? = null) {
        if (onClosed == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            afterPrinterPermission = { showQrPrintModal(boxId, desi, inboundTracking, notice, onClosed) }
            permissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
            return
        }
        val printBoxId = PackageQrLayout.safeBoxId(boxId)
        var qrSettings = printer.settingsFor()
        var qrBitmap = QrCodeGenerator.createPackageQr(printBoxId, qrSettings)
        var qrZpl = ZplLabelBuilder.qrLabel(printBoxId, settings = qrSettings)
        val dialog = Dialog(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(22), dp(22), dp(18))
            background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 20)
        }
        card.addView(TextView(this).apply {
            text = tr("Paket QR Kodu")
            textSize = 22f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }, matchWrap())
        card.addView(TextView(this).apply {
            text = tr("Etiketi yazdırmak için QR kodunu kullanın.")
            textSize = 13f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(14))
        }, matchWrap())
        if (!notice.isNullOrBlank()) card.addView(TextView(this).apply {
            text = notice; textSize = 13f; setTextColor(Color.rgb(146,64,14))
            setPadding(dp(10),dp(10),dp(10),dp(10)); background = rounded(Color.rgb(255,251,235))
        }, matchWrap().apply { bottomMargin = dp(10) })
        val qrView = ImageView(this).apply {
            setImageBitmap(qrBitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
        }
        card.addView(qrView, LinearLayout.LayoutParams(dp(270), dp(270)))
        card.addView(TextView(this).apply {
            text = printBoxId
            textSize = 44f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(4))
        }, matchWrap())
        card.addView(TextView(this).apply {
            text = buildString {
                append(String.format(java.util.Locale.US, "DESI %.2f", desi))
                if (inboundTracking.isNotBlank()) append("  •  $inboundTracking")
            }
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(MUTED)
            setPadding(0, 0, 0, dp(12))
        }, matchWrap())

        var devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val qrProfile = profileLine(qrSettings)
        val deviceSpinner = printerSpinner(devices, { devices }) { selected ->
            val next = printer.settingsFor(selected?.address)
            qrProfile.text = next.describe(uiLanguage == "es")
            if (next != qrSettings) {
                qrSettings = next
                qrBitmap = QrCodeGenerator.createPackageQr(printBoxId, next)
                qrZpl = ZplLabelBuilder.qrLabel(printBoxId, settings = next)
                qrView.setImageBitmap(qrBitmap)
            }
        }
        card.addView(label(tr("Yazıcı")), matchWrap())
        card.addView(deviceSpinner, matchWrap(dp(50)))
        card.addView(qrProfile, matchWrap())

        val zebraButton = primaryButton(tr("Zebra ile Yazdır"))
        var qrPrinting = false
        zebraButton.setOnClickListener {
            val printAction = printAction@ {
                if (qrPrinting || !dialog.isShowing) return@printAction
                val device = selectedPrinter(deviceSpinner, devices)
                if (device == null) {
                    toast(tr("Önce Android Bluetooth ayarlarından Zebra yazıcıyı eşleştirin."))
                } else {
                    qrPrinting = true
                    zebraButton.isEnabled = false
                    deviceSpinner.isEnabled = false
                    zebraButton.text = tr("Yazıcıya bağlanıyor…")
                    val settings = printer.settingsFor(device.address)
                    val payload = if (settings == qrSettings) qrZpl else ZplLabelBuilder.qrLabel(printBoxId, settings = settings)
                    printer.printTo(device, payload, settings) { printed ->
                        qrPrinting = false
                        if (!dialog.isShowing || isFinishing || isDestroyed) return@printTo
                        zebraButton.isEnabled = true
                        deviceSpinner.isEnabled = true
                        zebraButton.text = tr("Zebra ile Yazdır")
                        printed.onSuccess { toast(tr("QR etiketi Zebra yazıcıya gönderildi")) }.onFailure(::showError)
                    }
                }
            }
            if (onClosed != null) ensureBluetoothThen {
                val available = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
                if (available != devices) {
                    devices = available
                    deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                        listOf(words("Select a Zebra printer", "Seleccione una impresora Zebra", "Zebra yazıcı seçin")) + devices.map { it.name + " · " + it.address })
                    deviceSpinner.setSelection(printer.preferredDeviceIndex(devices) + 1)
                    toast(words("Select the printer, then tap Print.", "Selecciona la impresora y pulsa Imprimir."))
                } else printAction()
            } else printAction()
        }
        card.addView(zebraButton, matchWrap(dp(52)).apply { topMargin = dp(10) })
        card.addView(secondaryButton(tr("Sistem Yazdır")) {
            val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(
                "FMNA-$boxId-QR",
                QrPrintDocumentAdapter(this, printBoxId, qrBitmap, qrSettings),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize("FMNA_LABEL", "FMNA label",
                        (qrSettings.widthDots * 1000.0 / PrinterSettings.DPI).toInt(),
                        (qrSettings.heightDots * 1000.0 / PrinterSettings.DPI).toInt()))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build()
            )
        }, matchWrap(dp(50)).apply { topMargin = dp(8) })
        card.addView(secondaryButton(tr("Kapat")) { dialog.dismiss() }, matchWrap(dp(50)).apply { topMargin = dp(8) })

        dialog.setContentView(ScrollView(this).apply { addView(card) })
        dialog.setCanceledOnTouchOutside(false)
        if (onClosed != null) { autoFsResultDialog = dialog; dialog.setOnDismissListener { onClosed() } }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = .55f }
            setLayout((resources.displayMetrics.widthPixels * .94f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun formCard(title:String,subtitle:String="")=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(15),dp(16),dp(16));background=rounded(Color.WHITE,Color.rgb(228,228,231),16);addView(TextView(this@MainActivity).apply{text=title;textSize=11f;letterSpacing=.1f;setTextColor(MUTED);setTypeface(typeface,Typeface.BOLD)});if(subtitle.isNotBlank())addView(TextView(this@MainActivity).apply{text=subtitle;textSize=12f;setTextColor(MUTED);setPadding(0,dp(3),0,dp(10))})}
    private fun numberField(hintValue:String)=field(hintValue,InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
    private fun photoButton(title: String, target: String): LinearLayout {
        val preview = ImageView(this).apply { visibility = View.GONE; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = title }
        photoPreviews[target] = preview
        val choose = secondaryButton("📷  $title") {}.apply {
            setOnClickListener { startPhotoSelection(target, camera = true) }
        }
        photoCaptureButtons[target] = choose
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = rounded(Color.rgb(248,250,252), Color.rgb(226,232,240), 12)
            addView(preview, matchWrap(dp(130)))
            addView(choose, matchWrap(dp(48)))
            addView(secondaryButton(words("Choose from gallery", "Elegir de la galería")) {
                startPhotoSelection(target, camera = false)
            }, matchWrap(dp(44)).apply { topMargin = dp(6) })
            val remove = secondaryButton(tr("Fotoğrafı kaldır")) {
                intakePhotos.remove(target); preview.setImageDrawable(null); preview.visibility = View.GONE
                photoRemoveButtons[target]?.visibility = View.GONE
                choose.text = "📷  $title"; choose.setTextColor(PRIMARY)
                if (isAutoFsModule() && target == "labelPhoto") session?.token?.let { autoFsIntake.setLabelPhoto(null, it) }
            }.apply { textSize = 11f; visibility = View.GONE }
            photoRemoveButtons[target] = remove
            addView(remove, matchWrap(dp(36)))
        }
    }

    private fun imageUriToDataUrl(uri: Uri): String =
        if (isAutoFsModule() && pendingPhotoTarget == "labelPhoto") PhotoImageEncoder.dataUrl(this, uri, maxSide = 2400, jpegQuality = 94)
        else PhotoImageEncoder.dataUrl(this, uri)

    private fun startPhotoSelection(target: String, camera: Boolean) {
        if (pendingPhotoTarget != null || target !in IntakePhotoStorage.TARGETS) return
        pendingPhotoTarget = target
        if (camera) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchPhotoCamera()
            else photoPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            runCatching { photoPickerLauncher.launch("image/*") }.onFailure {
                clearPendingPhoto()
                toast(words("Could not open the gallery.", "No se pudo abrir la galería."))
            }
        }
    }

    private fun launchPhotoCamera() {
        if (pendingPhotoTarget == null || pendingCaptureName != null) return
        runCatching {
            val file = photoStorage.createCapture()
            pendingCaptureName = file.name
            takePhotoLauncher.launch(FileProvider.getUriForFile(this, "$packageName.photos", file))
        }.onFailure {
            clearPendingPhoto()
            toast(words("Could not open the camera. You can choose a photo from the gallery.",
                "No se pudo abrir la cámara. Puedes elegir una foto de la galería."))
        }
    }

    private fun finishPhotoSelection(uri: Uri?) {
        val target = pendingPhotoTarget
        try {
            if (uri != null && target != null && session != null && isIntakeModule() && !intakeBusy() &&
                photoPreviews.containsKey(target) &&
                (target !in WarehouseIntakeInput.PHOTO_KEYS || warehouseIntakeDialog?.isShowing == true)) {
                runCatching { showIntakePhoto(target, imageUriToDataUrl(uri)) }
                    .onFailure { toast(words("Could not read the photo. Please try again.", "No se pudo leer la foto. Inténtalo de nuevo.")) }
            }
        } finally { clearPendingPhoto() }
    }

    private fun showIntakePhoto(target: String, data: String) {
        val bytes = Base64.decode(data.substringAfter(','), Base64.DEFAULT)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalArgumentException("Invalid photo")
        intakePhotos[target] = data
        photoCaptureButtons[target]?.apply {
            text = words("📷  Retake photo", "📷  Volver a tomar foto")
            setTextColor(Color.rgb(4,120,87))
        }
        photoPreviews[target]?.apply { setImageBitmap(bitmap); visibility = View.VISIBLE }
        photoRemoveButtons[target]?.visibility = View.VISIBLE
        if (isAutoFsModule() && target == "labelPhoto") session?.token?.let { autoFsIntake.setLabelPhoto(data, it) }
    }

    private fun clearPendingPhoto() {
        photoStorage.capture(pendingCaptureName)?.let { file ->
            runCatching {
                revokeUriPermission(FileProvider.getUriForFile(this, "$packageName.photos", file),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            photoStorage.deleteCapture(file.name)
        }
        pendingPhotoTarget = null
        pendingCaptureName = null
    }

    private fun formViews(view: View): List<View> = listOf(view) +
        if (view is android.view.ViewGroup) (0 until view.childCount).flatMap { formViews(view.getChildAt(it)) } else emptyList()

    private fun restoreIntakeForm(saved: Bundle) {
        restoringIntake = true
        try {
        val views = formViews(content)
        val savedFields = saved.getStringArrayList("fields").orEmpty()
        // Older drafts start with the now-removed inbound tracking field.
        val fields = if (saved.getInt("fieldsVersion", 1) < 2) savedFields.drop(1) else savedFields
        views.filterIsInstance<EditText>().zip(fields).forEach { (input, text) -> input.setText(text) }
        restoringDepotSelection = true
        try {
            saved.getString("depot")?.let { depot -> views.firstOrNull { it.tag == depot }?.performClick() }
        } finally { restoringDepotSelection = false }
        saved.getBundle("warehouse_form")?.let(::showWarehouseIntakeDialog)
        photoStorage.loadPhotos(photoDraftName).filterKeys { it != "damagePhoto" }
            .forEach { (target, data) -> runCatching { showIntakePhoto(target, data) } }
        } finally { restoringIntake = false }
        if (isAutoFsModule()) {
            if (autoFsIntake.state.value?.orderId.isNullOrEmpty() && !autoFsOrderField?.text.isNullOrEmpty())
                autoFsIntake.setOrderId(autoFsOrderField?.text.toString())
            onAutoFsStateChanged(autoFsIntake.state.value ?: AutoFsIntakeState())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::content.isInitialized && session != null && isIntakeModule()) {
            val views = formViews(content)
            val form = Bundle().apply {
                putBoolean("autoFs", isAutoFsModule())
                putInt("fieldsVersion", 2)
                putStringArrayList("fields", ArrayList(views.filterIsInstance<EditText>().map { it.text.toString() }))
                putInt("unit", views.filterIsInstance<Spinner>().firstOrNull()?.selectedItemPosition ?: 0)
                putString("depot", views.firstOrNull { it.isSelected && it.tag in listOf("A", "L", "R", "W") }?.tag as? String)
                putBundle("warehouse_form", warehouseIntakeDialog?.saveState())
            }
            runCatching { photoStorage.savePhotos(intakePhotos, photoDraftName) }
                .onSuccess { photoDraftName = it }
                .onFailure {
                    runCatching { photoStorage.deletePhotos(photoDraftName) }
                    photoDraftName = null
                }
            outState.putBundle("intake_form", form)
            outState.putString("photo_target", pendingPhotoTarget)
            outState.putString("photo_capture", pendingCaptureName)
            outState.putString("photo_draft", photoDraftName)
        }
        super.onSaveInstanceState(outState)
    }

    private fun showDashboard() {
        content.removeAllViews()
        status("Dashboard yükleniyor…")
        val heading = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        heading.addView(LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            addView(sectionTitle("Dashboard"))
            addView(TextView(this@MainActivity).apply { text="Depo operasyonlarına genel bakış";textSize=13f;setTextColor(MUTED) })
        },LinearLayout.LayoutParams(0,dp(72),1f))
        heading.addView(TextView(this).apply { text="●  CANLI";textSize=11f;gravity=Gravity.CENTER;setTextColor(Color.rgb(4,120,87));setTypeface(typeface,Typeface.BOLD);background=rounded(Color.rgb(236,253,245),Color.rgb(167,243,208),12) },LinearLayout.LayoutParams(dp(86),dp(38)))
        content.addView(heading)
        val tabs=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,dp(8),0,dp(16))}
        listOf("▣  Depo","♙  Satış Ortaklığı","◉  Operatör").forEachIndexed { index,textValue ->
            tabs.addView(TextView(this).apply{text=textValue;textSize=12f;gravity=Gravity.CENTER;setTextColor(if(index==0)TEXT else MUTED);setTypeface(typeface,if(index==0)Typeface.BOLD else Typeface.NORMAL);background=rounded(if(index==0)Color.WHITE else Color.TRANSPARENT,if(index==0)Color.rgb(228,228,231) else Color.TRANSPARENT,12)},LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,dp(42)).apply{marginEnd=dp(6);weight=1f})
        }
        content.addView(tabs)
        val totalValue=TextView(this); val delayedValue=TextView(this); val missingValue=TextView(this); val noOrderValue=TextView(this)
        val grid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        grid.addView(metricRow(metricBox("Toplam Paket",totalValue,Color.rgb(37,99,235)),metricBox("Geciken Paket",delayedValue,Color.rgb(234,88,12))))
        grid.addView(metricRow(metricBox("Eksik Etiket",missingValue,Color.rgb(147,51,234)),metricBox("Order ID Yok",noOrderValue,Color.rgb(220,38,38))))
        content.addView(grid)
        content.addView(sectionTitle("Depo Analizi"))
        val analysis=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        analysis.addView(emptyState("Taşıyıcı, durum ve destinasyon verileri hazırlanıyor…"))
        content.addView(analysis)
        api.get("/sanantoniowarehouse/getfmnaplusdashboardcounts") { result ->
            if (currentModule.id != "dashboard") return@get
            result.onSuccess { root ->
                status("Güncellendi")
                val data = root.optJSONObjectAny("data", "Data") ?: root
                totalValue.text=data.optInt("totalCount").toString();delayedValue.text=data.optInt("delayedPackagesCount").toString()
            }.onFailure { showError(it) }
        }
        api.get("/LaredoWarehouse/get-laredo-stats") { result ->
            if(currentModule.id!="dashboard")return@get
            result.onSuccess { data-> missingValue.text=data.optInt("shippingLabelEmpty").toString();noOrderValue.text=data.optInt("statusNullOrCreated").toString() }
        }
        api.get("/LaredoWarehouse/get-laredo-status-counts") { result ->
            if(currentModule.id!="dashboard")return@get
            result.onSuccess { root->
                analysis.removeAllViews();analysis.addView(analysisCard("Gönderi Durumları",root.findArray(),"statusName","count"))
                api.get("/LaredoWarehouse/get-carrier-counts-from-laredo") { carriers-> carriers.onSuccess { analysis.addView(analysisCard("En Çok Kullanılan Taşıyıcılar",it.findArray(),"carrierName","count")) } }
            }
        }
    }

    private fun showLaredoInventory() {
        content.removeAllViews()
        selectedLaredoIds.clear()
        status(tr("Laredo Warehouse yükleniyor…"))

        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val headerTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "Laredo Warehouse"; textSize = 22f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD)
            })
        }
        val resultSummary = TextView(this).apply { text = tr("Sonuçlar yükleniyor…"); textSize = 13f; setTextColor(MUTED) }
        heading.addView(resultSummary)
        headerTop.addView(heading, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val bulkButton = primaryButton(tr("Bulk Label")).apply { textSize = 12f }
        headerTop.addView(bulkButton, LinearLayout.LayoutParams(dp(105), dp(42)))
        header.addView(headerTop)
        val startLabelButton = primaryButton(tr("Start Label Process")).apply {
            textSize = 12f
            background = rounded(Color.rgb(79, 70, 229), Color.rgb(99, 102, 241), 14)
        }
        header.addView(startLabelButton, LinearLayout.LayoutParams(dp(165), dp(42)).apply { topMargin = dp(8) })
        content.addView(header, matchWrap().apply { bottomMargin = dp(10) })

        val searchInput = field(tr("Search (FS, email, ASIN, tracking) — comma for multiple"), InputType.TYPE_CLASS_TEXT).apply {
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val searchButton = primaryButton(tr("Search"))
        content.addView(searchInput, matchWrap(dp(52)))
        content.addView(searchButton, matchWrap(dp(48)).apply { topMargin = dp(7) })

        val carrierValues = mutableListOf(tr("All"))
        val carrier = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, carrierValues) }
        val legacyStatusValues = listOf(tr("All Statuses"), "Delivered", "In Transit", "Delivered + In Transit")
        val legacyStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, legacyStatusValues) }
        val cargoValues = listOf(tr("Tümü"), tr("Statüsü Yok"), "En espera", "No identificado", "Cancelado", "Return Amazon")
        val cargoStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cargoValues) }
        val almacenValues = listOf(tr("Tümü"), tr("Statüsü Yok"), "En espera", "No identificado", "Cancelado", "Return Amazon", "Etiqueta DHL")
        val almacenStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, almacenValues) }
        val dateValues = listOf(tr("All"), tr("Today"), tr("This week"), tr("This month"), tr("This quarter"))
        val dateFilter = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, dateValues) }
        val duplicate = field("2", InputType.TYPE_CLASS_NUMBER).apply { gravity = Gravity.CENTER; filters = arrayOf(android.text.InputFilter.LengthFilter(3)) }

        val filters = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(7), 0, dp(7))
        }
        fun addFilterRow(name: String, view: View) {
            filters.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(9), dp(3), dp(6), dp(3)); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 9)
                addView(TextView(this@MainActivity).apply { text = name; textSize = 12f; setTextColor(TEXT) }, LinearLayout.LayoutParams(dp(106), dp(42)))
                addView(view, LinearLayout.LayoutParams(0, dp(42), 1f))
            }, matchWrap(dp(48)).apply { bottomMargin = dp(5) })
        }
        addFilterRow(tr("Carrier"), carrier)
        addFilterRow(tr("Status"), legacyStatus)
        addFilterRow(tr("Laredo Status"), cargoStatus)
        addFilterRow(tr("Almacén Status"), almacenStatus)

        val depotA = CheckBox(this).apply { text = "A"; isChecked = true }
        val depotL = CheckBox(this).apply { text = "L"; isChecked = true }
        val depotUnknown = CheckBox(this).apply { text = "?"; isChecked = true }
        val depotRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(depotA, LinearLayout.LayoutParams(0, dp(42), 1f)); addView(depotL, LinearLayout.LayoutParams(0, dp(42), 1f)); addView(depotUnknown, LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        addFilterRow(tr("Depot"), depotRow)
        addFilterRow("Dup", duplicate)
        addFilterRow(tr("CREATED"), dateFilter)
        filters.visibility = View.GONE
        content.addView(secondaryButton(tr("Filtreler  ▾")) {
            filters.visibility = if (filters.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }, matchWrap(dp(44)).apply { topMargin = dp(8) })
        content.addView(filters, matchWrap())

        val pager = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val previous = secondaryButton("‹") { }
        val pageLabel = TextView(this).apply { text = "Page 1/1"; gravity = Gravity.CENTER; textSize = 12f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) }
        val next = secondaryButton("›") { }
        pager.addView(previous, LinearLayout.LayoutParams(dp(52), dp(42)))
        pager.addView(pageLabel, LinearLayout.LayoutParams(0, dp(42), 1f))
        pager.addView(next, LinearLayout.LayoutParams(dp(52), dp(42)))
        content.addView(pager)

        val recentCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            setPadding(dp(10), dp(9), dp(10), dp(9)); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 12)
        }
        content.addView(recentCard, matchWrap().apply { topMargin = dp(8); bottomMargin = dp(8) })
        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listContainer)

        var pageIndex = 0
        var totalPages = 1
        var currentRows = JSONArray()
        var filtersReady = false
        lateinit var load: () -> Unit

        fun refreshRecentSearches() {
            recentCard.removeAllViews()
            if (recentLaredoSearches.isEmpty()) { recentCard.visibility = View.GONE; return }
            recentCard.visibility = View.VISIBLE
            val rowTitle = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            rowTitle.addView(TextView(this).apply { text = "SON ARAMALAR"; textSize = 11f; setTextColor(MUTED); setTypeface(typeface, Typeface.BOLD) }, LinearLayout.LayoutParams(0, dp(34), 1f))
            rowTitle.addView(TextView(this).apply {
                text = tr("Tümünü sil"); textSize = 11f; gravity = Gravity.CENTER; setTextColor(PRIMARY)
                setOnClickListener { recentLaredoSearches.clear(); refreshRecentSearches() }
            }, LinearLayout.LayoutParams(dp(84), dp(34)))
            recentCard.addView(rowTitle)
            val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            recentLaredoSearches.takeLast(5).reversed().forEach { value ->
                chips.addView(secondaryButton(value) { searchInput.setText(value); pageIndex = 0; load() }.apply { textSize = 11f }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(4) })
            }
            recentCard.addView(HorizontalScrollView(this).apply { addView(chips, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42))) })
        }

        fun queryPath(): String {
            val params = mutableListOf("pageSize=50", "pageIndex=$pageIndex", "excludeFsCodes=false")
            searchInput.text.toString().trim().takeIf { it.isNotBlank() }?.let { params += "search=${ApiClient.encode(it)}" }
            carrier.selectedItem?.toString()?.takeIf { it != tr("All") }?.let { params += "carrier=${ApiClient.encode(it)}" }
            when (legacyStatus.selectedItemPosition) {
                1 -> params += "cargoStatusIds=14"
                2 -> params += "cargoStatusIds=16"
                3 -> params += "cargoStatusIds=14%2C16"
            }
            cargoStatus.selectedItem?.toString()?.takeIf { it != tr("Tümü") }?.let { params += "cargoStatus=${ApiClient.encode(if (it == tr("Statüsü Yok")) "null" else it)}" }
            almacenStatus.selectedItem?.toString()?.takeIf { it != tr("Tümü") }?.let { params += "almacenStatus=${ApiClient.encode(if (it == tr("Statüsü Yok")) "null" else it)}" }
            val depots = buildList { if (depotA.isChecked) add("A"); if (depotL.isChecked) add("L"); if (depotUnknown.isChecked) add("UNKNOWN") }
            if (depots.size in 1..2) params += "warehouseTypes=${ApiClient.encode(depots.joinToString(","))}"
            duplicate.text.toString().toIntOrNull()?.takeIf { it > 0 }?.let { params += "repeatCount=$it" }
            val zone = java.time.ZoneId.of("Europe/Istanbul")
            val now = java.time.ZonedDateTime.now(zone)
            val start = when (dateFilter.selectedItemPosition) {
                1 -> now.toLocalDate().atStartOfDay(zone)
                2 -> now.toLocalDate().with(java.time.DayOfWeek.MONDAY).atStartOfDay(zone)
                3 -> now.withDayOfMonth(1).toLocalDate().atStartOfDay(zone)
                4 -> now.withMonth(((now.monthValue - 1) / 3) * 3 + 1).withDayOfMonth(1).toLocalDate().atStartOfDay(zone)
                else -> null
            }
            start?.let { params += "createdFromUtc=${ApiClient.encode(it.toInstant().toString())}" }
            return "/LaredoWarehouse/query-v2?" + params.joinToString("&")
        }

        fun showRows(rows: JSONArray) {
            listContainer.removeAllViews()
            val selectAll = CheckBox(this).apply {
                text = words("Select All", "Seleccionar todo") + " (${rows.length()})"; textSize = 14f; setTypeface(typeface, Typeface.BOLD)
                isChecked = rows.length() > 0 && (0 until rows.length()).all { selectedLaredoIds.contains(rows.optJSONObject(it)?.optInt("id")) }
                setOnCheckedChangeListener { _, checked ->
                    for (i in 0 until rows.length()) rows.optJSONObject(i)?.optInt("id")?.let { if (checked) selectedLaredoIds.add(it) else selectedLaredoIds.remove(it) }
                    showRows(rows)
                }
            }
            listContainer.addView(selectAll, matchWrap(dp(52)))
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val id = item.optInt("id")
                val boxId = item.optStringAny("boxId", "BoxId", "dropId").ifBlank { "-" }
                val fs = item.optStringAny("orderId", "OrderId", "dropId").ifBlank { "-" }
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(12), dp(13), dp(12)); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 16)
                    setOnClickListener { showRecordDetail(item, MobileModules.laredoInventory) }
                }
                val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
                top.addView(TextView(this).apply {
                    text = "▣"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(BRAND_600); background = rounded(BRAND_50, BRAND_100, 8)
                }, LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(10) })
                top.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(this@MainActivity).apply { text = boxId; textSize = 18f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) })
                    addView(TextView(this@MainActivity).apply { text = fs; textSize = 14f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) })
                    addView(TextView(this@MainActivity).apply { text = item.optStringAny("productTitle", "sku").ifBlank { tr("Veri yok") }; textSize = 11f; setTextColor(MUTED); maxLines = 1 })
                }, LinearLayout.LayoutParams(0, dp(58), 1f))
                top.addView(CheckBox(this).apply {
                    isChecked = selectedLaredoIds.contains(id)
                    setOnCheckedChangeListener { _, checked -> if (checked) selectedLaredoIds.add(id) else selectedLaredoIds.remove(id) }
                }, LinearLayout.LayoutParams(dp(48), dp(48)))
                card.addView(top)
                card.addView(TextView(this).apply {
                    val depot = item.optStringAny("warehouseType", "WarehouseType").ifBlank { "?" }
                    val state = item.optStringAny("status", "cargoStatus", "almacenStatus").ifBlank { "Created" }
                    text = "$depot     ●  $state"; textSize = 12f; setTextColor(Color.rgb(180, 83, 9)); setPadding(0, dp(9), 0, 0)
                })
                val dims = listOf(item.optDouble("sideA", item.optDouble("length", 0.0)), item.optDouble("sideB", item.optDouble("width", 0.0)), item.optDouble("sideC", item.optDouble("height", 0.0)))
                card.addView(TextView(this).apply {
                    text = buildString {
                        item.optStringAny("asin", "ASIN").takeIf { it.isNotBlank() }?.let { append("ASIN $it\n") }
                        append(String.format(java.util.Locale.US, "%.1f × %.1f × %.1f  ·  %.1f lb", dims[0], dims[1], dims[2], item.optDouble("weightWh", item.optDouble("weight", 0.0))))
                    }
                    textSize = 12f; setTextColor(MUTED); setPadding(0, dp(8), 0, 0)
                })
                item.optStringAny("creationTimeUtc", "creationTime").takeIf { it.isNotBlank() }?.let { created ->
                    card.addView(TextView(this).apply { text = created.replace("T", " ").take(19); textSize = 11f; setTextColor(MUTED); setPadding(0, dp(6), 0, 0) })
                }
                listContainer.addView(card, matchWrap().apply { bottomMargin = dp(10) })
                card.addView(secondaryButton(tr("Etiketi Aç / Zebra ile Yazdır")) {
                    boxId.toIntOrNull()?.let { fetchStartLabel(it) } ?: toast(tr("Geçerli Box ID bulunamadı."))
                }, matchWrap(dp(44)).apply { topMargin = dp(10) })
            }
        }

        load = {
            listContainer.removeAllViews(); listContainer.addView(progress())
            status(tr("Laredo Warehouse yükleniyor…"))
            api.get(queryPath()) { result ->
                if (currentModule.id != "laredo") return@get
                result.onSuccess { root ->
                    val rows = root.findArray(); currentRows = rows
                    val nested = root.optJSONObjectAny("data", "Data")
                    val total = when {
                        root.has("totalCount") -> root.optInt("totalCount")
                        root.has("TotalCount") -> root.optInt("TotalCount")
                        nested?.has("totalCount") == true -> nested.optInt("totalCount")
                        else -> rows.length()
                    }
                    totalPages = maxOf(1, kotlin.math.ceil(total / 50.0).toInt())
                    pageIndex = pageIndex.coerceIn(0, totalPages - 1)
                    pageLabel.text = words("Page", "Página") + " ${pageIndex + 1}/$totalPages"
                    previous.isEnabled = pageIndex > 0; next.isEnabled = pageIndex + 1 < totalPages
                    resultSummary.text = words("Showing ${rows.length()} of $total results", "Mostrando ${rows.length()} de $total resultados")
                    status("${rows.length()} / $total " + words("records", "registros"))
                    showRows(rows)
                }.onFailure { showError(it); listContainer.removeAllViews(); listContainer.addView(emptyState(it.message ?: tr("Veri alınamadı."))) }
            }
        }

        fun applySearch() {
            val value = searchInput.text.toString().trim()
            if (value.isNotBlank()) {
                recentLaredoSearches.remove(value); recentLaredoSearches.add(value)
                while (recentLaredoSearches.size > 10) recentLaredoSearches.removeAt(0)
            }
            pageIndex = 0; refreshRecentSearches(); load()
        }
        searchButton.setOnClickListener { applySearch() }
        searchInput.setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_SEARCH) { applySearch(); true } else false }
        previous.setOnClickListener { if (pageIndex > 0) { pageIndex--; load() } }
        next.setOnClickListener { if (pageIndex + 1 < totalPages) { pageIndex++; load() } }
        bulkButton.setOnClickListener { showBulkLabelDialog(currentRows) }
        startLabelButton.setOnClickListener { showStartLabelProcessDialog() }

        val reloadListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) { if (filtersReady) { pageIndex = 0; load() } }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        listOf(carrier, legacyStatus, cargoStatus, almacenStatus, dateFilter).forEach { it.onItemSelectedListener = reloadListener }
        listOf(depotA, depotL, depotUnknown).forEach { box -> box.setOnCheckedChangeListener { _, _ -> if (filtersReady) { pageIndex = 0; load() } } }
        duplicate.setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_DONE) { pageIndex = 0; load(); true } else false }

        api.get("/LaredoWarehouse/get-carrier-counts-from-laredo") { result ->
            result.onSuccess { root ->
                val names = (0 until root.findArray().length()).mapNotNull { root.findArray().optJSONObject(it)?.optStringAny("carrierName", "carrier", "name") }.filter { it.isNotBlank() }.distinct()
                carrierValues.clear(); carrierValues.add(tr("All")); carrierValues.addAll(names)
                (carrier.adapter as? ArrayAdapter<*>)?.notifyDataSetChanged()
            }
        }
        refreshRecentSearches()
        filtersReady = true
        load()
    }

    private fun parseScannedBoxId(raw: String): Int? {
        val text = raw.trim()
        text.toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        if (text.startsWith("{")) {
            runCatching { JSONObject(text).optStringAny("boxId", "BoxId", "id", "Id").toIntOrNull() }
                .getOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        return Regex("(?:boxId|box|id)\\s*[:=#-]?\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
    }

    private fun showStartLabelProcessDialog() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            afterCameraPermission = { showStartLabelProcessDialog() }
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(16))
            background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 16)
        }
        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(TextView(this).apply {
            text = tr("Start Label Process"); textSize = 19f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        titleRow.addView(secondaryButton("Close") { dialog.dismiss() }.apply {
            setTextColor(Color.rgb(71, 85, 105)); textSize = 14f
        }, LinearLayout.LayoutParams(dp(72), dp(46)))
        panel.addView(titleRow)
        panel.addView(TextView(this).apply {
            text = "Scan a box with the camera. The system will fetch\nthe label and open the print screen."
            textSize = 14f; setTextColor(Color.rgb(71, 85, 105)); setPadding(0, dp(8), 0, dp(12))
        })

        val scanner = DecoratedBarcodeView(this).apply {
            setStatusText("Point camera at the package QR code")
            barcodeView.decoderFactory = com.journeyapps.barcodescanner.DefaultDecoderFactory(listOf(com.google.zxing.BarcodeFormat.QR_CODE))
            viewFinder.setLaserVisibility(false)
            background = rounded(Color.BLACK, Color.BLACK, 15)
        }
        var handled = false
        scanner.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult?) {
                if (handled) return
                val raw = result?.text.orEmpty()
                val boxId = parseScannedBoxId(raw)
                if (boxId == null) {
                    toast(tr("QR içinde geçerli Box ID bulunamadı."))
                    return
                }
                handled = true
                scanner.pause()
                dialog.dismiss()
                fetchStartLabel(boxId)
            }

            override fun possibleResultPoints(resultPoints: MutableList<com.google.zxing.ResultPoint>?) = Unit
        })
        panel.addView(scanner, matchWrap(dp(260)))
        dialog.setOnDismissListener { scanner.pause() }
        dialog.setContentView(panel)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = .55f }
            setLayout((resources.displayMetrics.widthPixels * .92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
        }
        scanner.resume()
    }

    private fun fetchStartLabel(boxId: Int) {
        val progressDialog = AlertDialog.Builder(this).setTitle(tr("Etiket hazırlanıyor")).setMessage(words("Finding label for Box $boxId…", "Buscando etiqueta para Box $boxId…")).setCancelable(false).create()
        progressDialog.show()
        api.getLabel("/LaredoWarehouse/get-label-by-boxid?boxId=$boxId&createMissingLabelTask=true") { result ->
            progressDialog.dismiss()
            result.onSuccess { root ->
                val data = root.optJSONObjectAny("data", "Data") ?: root
                val warehouse = data.optJSONObjectAny("warehouse", "Warehouse")
                val printLabel = data.optJSONObjectAny("printLabel", "PrintLabel")
                val kind = printLabel?.optStringAny("kind", "Kind").orEmpty()
                val isReturn = kind.equals("customer-return", true)
                val url = if (isReturn) {
                    printLabel?.optStringAny("downloadEndpoint", "DownloadEndpoint").orEmpty()
                        .ifBlank { "/LaredoWarehouse/customer-return-label-file?boxId=$boxId" }
                } else {
                    printLabel?.optStringAny("url", "Url").orEmpty().ifBlank {
                        warehouse?.optStringAny("shippingLabel", "ShippingLabel", "linkOfTheShippingLabel", "customerProductLabelUrl").orEmpty()
                    }
                }
                if (warehouse == null || url.isBlank()) {
                    val task = data.optJSONObjectAny("missingLabelTask", "MissingLabelTask")
                    AlertDialog.Builder(this).setTitle(tr("Etiket bulunamadı"))
                        .setMessage(if (task != null) tr("Bu paket için eksik etiket görevi oluşturuldu veya mevcut görev yeniden açıldı.") else "Box $boxId için yazdırılabilir etiket bulunamadı.")
                        .setPositiveButton(tr("Tamam"), null).show()
                    return@onSuccess
                }
                val carrier = if (isReturn) printLabel?.optStringAny("returnLabelCarrierName", "ReturnLabelCarrierName") else warehouse.optStringAny("carrierName", "shipmentCompanyName", "trackingDescription")
                showBluetoothLabelPrintDialog(
                    LabelJob(
                        boxId = boxId.toString(), url = url, carrier = carrier,
                        pageIndex = if (isReturn) 0 else carrierPageIndex(carrier),
                        warehouseId = warehouse.optInt("id", warehouse.optInt("Id")).takeIf { it > 0 },
                        orderId = warehouse.optStringAny("orderId", "OrderId"), isCustomerReturn = isReturn
                    )
                )
            }.onFailure(::showError)
        }
    }

    private fun showBulkLabelDialog(currentRows: JSONArray) {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(18)); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 18) }
        panel.addView(TextView(this).apply { text = tr("Bulk Label"); textSize = 21f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) })
        panel.addView(TextView(this).apply { text = tr("Her satıra bir Box ID girin. Tekrarlanan ID'ler otomatik atlanır."); textSize = 13f; setTextColor(MUTED); setPadding(0, dp(5), 0, dp(12)) })
        val input = EditText(this).apply {
            hint = "75544\n75547\n75552"; minLines = 6; gravity = Gravity.TOP; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(13), dp(12), dp(13), dp(12)); background = rounded(Color.WHITE, Color.rgb(203, 213, 225), 12); setTextColor(TEXT); setHintTextColor(MUTED)
            val selectedBoxIds = (0 until currentRows.length()).mapNotNull { currentRows.optJSONObject(it) }.filter { selectedLaredoIds.contains(it.optInt("id")) }.map { it.optStringAny("boxId", "BoxId") }.filter { it.isNotBlank() }
            if (selectedBoxIds.isNotEmpty()) setText(selectedBoxIds.joinToString("\n"))
        }
        val parseInfo = TextView(this).apply { text = tr("0 geçerli Box ID"); textSize = 12f; setTextColor(MUTED); setPadding(0, dp(8), 0, dp(8)) }
        fun parsed(): Pair<List<Int>, List<String>> {
            val valid = linkedSetOf<Int>(); val invalid = mutableListOf<String>()
            input.text.toString().lines().forEach { line ->
                val trimmed = line.trim(); if (trimmed.isBlank()) return@forEach
                val value = trimmed.toIntOrNull(); if (value != null && value > 0) valid.add(value) else invalid.add(trimmed)
            }
            return valid.toList() to invalid
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { val p = parsed(); parseInfo.text = words("${p.first.size} valid Box IDs • ${p.second.size} invalid lines", "${p.first.size} Box ID válidos • ${p.second.size} líneas no válidas") }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        panel.addView(input, matchWrap(dp(170))); panel.addView(parseInfo)
        val submit = primaryButton(tr("Tüm Etiketleri Getir"))
        submit.setOnClickListener {
            val ids = parsed().first
            if (ids.isEmpty()) { toast(tr("En az bir geçerli Box ID girin.")); return@setOnClickListener }
            submit.isEnabled = false; submit.text = "Etiketler getiriliyor…"
            api.postLabelArray("/LaredoWarehouse/bulk-get-labels-by-boxids", JSONArray(ids)) { result ->
                submit.isEnabled = true; submit.text = tr("Tüm Etiketleri Getir")
                result.onSuccess { root ->
                    val rows = root.findArray()
                    val jobs = mutableListOf<LabelJob>(); val errors = mutableListOf<String>()
                    for (i in 0 until rows.length()) {
                        val item = rows.optJSONObject(i) ?: continue
                        val id = item.optStringAny("boxId", "BoxId")
                        val url = item.optStringAny("label", "Label", "labelUrl", "LabelUrl")
                        val error = item.optStringAny("error", "Error")
                        val carrier = item.optStringAny("carrierName", "carrier", "selectedCarrier", "shipmentCompanyName", "trackingDescription")
                        if (url.isNotBlank() && error.isBlank()) jobs += LabelJob(id, url, carrier, carrierPageIndex(carrier)) else errors += "$id — ${error.ifBlank { tr("Etiket bulunamadı") }}"
                    }
                    dialog.dismiss(); showBulkLabelResults(jobs, errors)
                }.onFailure(::showError)
            }
        }
        panel.addView(submit, matchWrap(dp(52)))
        panel.addView(secondaryButton("Temizle") { input.setText("") }, matchWrap(dp(48)).apply { topMargin = dp(7) })
        panel.addView(secondaryButton(tr("Kapat")) { dialog.dismiss() }, matchWrap(dp(48)).apply { topMargin = dp(7) })
        dialog.setContentView(ScrollView(this).apply { addView(panel) }); dialog.show()
        dialog.window?.apply { setBackgroundDrawableResource(android.R.color.transparent); setLayout((resources.displayMetrics.widthPixels * .94f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT) }
        parseInfo.text = "${parsed().first.size} " + words("valid Box IDs", "Box ID válidos")
    }

    private fun showBulkLabelResults(jobs: List<LabelJob>, errors: List<String>) {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
        panel.addView(TextView(this).apply { text = words("✓ ${jobs.size} successful   ✕ ${errors.size} failed", "✓ ${jobs.size} correctas   ✕ ${errors.size} fallidas"); textSize = 15f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
        jobs.forEach { job -> panel.addView(TextView(this).apply { text = "✓ ${job.boxId}"; textSize = 13f; setTextColor(Color.rgb(4, 120, 87)); setPadding(0, dp(5), 0, dp(5)) }) }
        errors.forEach { error -> panel.addView(TextView(this).apply { text = "✕ $error"; textSize = 12f; setTextColor(Color.rgb(185, 28, 28)); setPadding(0, dp(5), 0, dp(5)) }) }
        AlertDialog.Builder(this).setTitle(tr("Bulk Label Sonuçları")).setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton(tr("Başarılıları Zebra ile Yazdır")) { _, _ -> if (jobs.isNotEmpty()) showPrinterPickerForJobs(jobs) }
            .setNegativeButton(tr("Kapat"), null).show()
    }

    private fun carrierPageIndex(carrier: String?): Int? {
        val key = carrier.orEmpty().lowercase().replace(Regex("[^a-z0-9]"), "")
        return when {
            key in setOf("paquetexpress", "paqueteexpress", "paquetexpres", "paquettexpress", "paquetteexpress") -> 2
            key == "dhl" || key.startsWith("dhlexpress") -> 0
            else -> null
        }
    }

    private fun ensureBluetoothThen(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            afterPrinterPermission = action
            permissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
        } else action()
    }

    private fun printerSpinner(devices: List<PrinterDevice>, devicesProvider: () -> List<PrinterDevice> = { devices }, onChanged: (PrinterDevice?) -> Unit = {}): Spinner = Spinner(this).apply {
        val preferred = printer.preferredDeviceIndex(devices)
        val prompt = when {
            devices.isEmpty() -> words("No paired Zebra printer", "No hay impresoras Zebra vinculadas", "Eşleştirilmiş Zebra yazıcı yok")
            preferred < 0 -> words("Saved printer unavailable — select a printer", "Impresora guardada no disponible — seleccione otra", "Kayıtlı yazıcı bulunamadı. Bir yazıcı seçin.")
            else -> words("Select a Zebra printer", "Seleccione una impresora Zebra", "Zebra yazıcı seçin")
        }
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
            listOf(prompt) + devices.map { "${it.name} • ${it.address}" })
        setSelection(preferred + 1)
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = devicesProvider().getOrNull(position - 1)
                selected?.let(printer::rememberSelection)
                onChanged(selected)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun selectedPrinter(spinner: Spinner, devices: List<PrinterDevice>): PrinterDevice? =
        devices.getOrNull(spinner.selectedItemPosition - 1)?.also(printer::rememberSelection)

    private fun showBluetoothLabelPrintDialog(job: LabelJob) = ensureBluetoothThen {
        if (!printer.isAvailable()) {
            toast(tr("Bu cihazda Bluetooth yazdırma kullanılamıyor. Zebra ile eşleşmiş Android telefon kullanın."))
            return@ensureBluetoothThen
        }
        if (!printer.isEnabled() || printer.pairedDevices().isEmpty()) {
            AlertDialog.Builder(this).setTitle(tr("Zebra yazıcıyı eşleştirin"))
                .setMessage(tr("Android Bluetooth ayarlarından Zebra ile eşleşin. Ardından bu etiketi tekrar açıp yazıcıyı seçin."))
                .setPositiveButton(tr("Bluetooth Ayarları")) { _, _ -> startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) }
                .setNegativeButton(tr("Kapat"), null).show()
            return@ensureBluetoothThen
        }
        prepareLabelPrintDialog(job)
    }

    /** Oto FS always offers the preview, even before a Bluetooth printer is paired. */
    private fun prepareLabelPrintDialog(job: LabelJob, onClosed: (() -> Unit)? = null, onFailed: (() -> Unit)? = null) {
        val loading = AlertDialog.Builder(this).setTitle(tr("Etiket hazırlanıyor")).setMessage(words("Downloading label…", "Descargando etiqueta…")).setCancelable(false).create()
        if (onClosed != null) autoFsResultDialog = loading
        loading.show()
        val settings = printer.settingsFor()
        api.download(job.url) { downloaded ->
            downloaded.onSuccess { binary ->
                loading.setMessage(words("Preparing print preview…", "Preparando vista previa…"))
                labelExecutor.execute {
                    val rendered = runCatching {
                        val bitmap = LabelRasterizer.render(this, binary.bytes, binary.contentType, job.pageIndex, settings.widthDots, settings.heightDots, boxId = job.boxId)
                        try { bitmap to ZplLabelBuilder.prepareRaster(bitmap) }
                        catch (error: Exception) { bitmap.recycle(); throw error }
                    }
                    runOnUiThread {
                        loading.dismiss()
                        if (isFinishing || isDestroyed) {
                            rendered.getOrNull()?.first?.recycle()
                            return@runOnUiThread
                        }
                        rendered.onSuccess { (bitmap, prepared) -> showReadyLabelDialog(job, binary, bitmap, prepared, settings, onClosed) }
                            .onFailure { if (onFailed != null) onFailed() else showError(it) }
                    }
                }
            }.onFailure { loading.dismiss(); if (onFailed != null) onFailed() else showError(it) }
        }
    }

    private fun showReadyLabelDialog(job: LabelJob, binary: BinaryResponse, bitmap: Bitmap,
        prepared: ZplRasterEncoder.PreparedRaster, initialSettings: PrinterSettings, onClosed: (() -> Unit)? = null) {
        var devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val counterEvents = labelCounterEvents(job)
        var activeBitmap = bitmap
        var activePrepared = prepared
        var preparing = false
        var printing = false
        var ready = true
        var closed = false
        var generation = 0
        lateinit var dialog: AlertDialog
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        fun previewBadge(value: String, foreground: Int, fill: Int) = TextView(this).apply {
            text = value
            textSize = 13f
            setTextColor(foreground)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = rounded(fill, radius = 10)
        }
        val metadata = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val fs = job.orderId?.trim().orEmpty().ifBlank { "FS: —" }
        metadata.addView(previewBadge(fs, Color.rgb(4, 120, 87), Color.rgb(209, 250, 229)),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) })
        metadata.addView(previewBadge("Box ID: ${job.boxId}", Color.rgb(30, 64, 175), Color.rgb(219, 234, 254)),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        panel.addView(metadata, matchWrap().apply { bottomMargin = dp(10) })
        val preview = ImageView(this).apply {
            setImageBitmap(bitmap); scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.WHITE)
            rotation = if (initialSettings.orientation == PrintOrientation.INVERTED) 180f else 0f
        }
        panel.addView(preview, matchWrap(dp(330)))
        fun updateButton() {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
                isEnabled = ready && !preparing && !printing
                text = if (preparing) tr("Etiket hazırlanıyor") else if (printing) tr("Gönderiliyor…") else tr("Zebra ile Yazdır")
            }
        }
        val labelProfile = profileLine(initialSettings)
        val spinner = printerSpinner(devices, { devices }) { device ->
            val next = printer.settingsFor(device?.address)
            labelProfile.text = next.describe(uiLanguage == "es")
            val currentGeneration = ++generation
            preview.rotation = if (next.orientation == PrintOrientation.INVERTED) 180f else 0f
            if (activeBitmap.width == next.widthDots && activeBitmap.height == next.heightDots) {
                ready = true; preparing = false; updateButton()
            } else {
                preparing = true; ready = false; updateButton()
                labelExecutor.execute {
                    val result = runCatching {
                        val nextBitmap = LabelRasterizer.render(this, binary.bytes, binary.contentType, job.pageIndex, next.widthDots, next.heightDots, boxId = job.boxId)
                        try { nextBitmap to ZplLabelBuilder.prepareRaster(nextBitmap) }
                        catch (error: Exception) { nextBitmap.recycle(); throw error }
                    }
                    runOnUiThread {
                        if (closed || isFinishing || isDestroyed || currentGeneration != generation) {
                            result.getOrNull()?.first?.recycle()
                        } else {
                            preparing = false
                            result.onSuccess { (nextBitmap, nextPrepared) ->
                                val previous = activeBitmap
                                activeBitmap = nextBitmap; activePrepared = nextPrepared; ready = true
                                preview.setImageBitmap(nextBitmap); previous.recycle()
                            }.onFailure(::showError)
                            updateButton()
                        }
                    }
                }
            }
        }
        val copies = field(tr("Kopya"), InputType.TYPE_CLASS_NUMBER).apply { setText("1") }
        panel.addView(label(tr("Zebra yazıcı"))); panel.addView(spinner, matchWrap(dp(50))); panel.addView(labelProfile, matchWrap()); panel.addView(label(tr("Kopya"))); panel.addView(copies, matchWrap(dp(50)))
        dialog = AlertDialog.Builder(this).setTitle(tr("Etiket Yazdır")).setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton(tr("Zebra ile Yazdır"), null).setNegativeButton(tr("Kapat"), null).create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener { closed = true; generation++; if (!activeBitmap.isRecycled) activeBitmap.recycle(); onClosed?.invoke() }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                fun sendToPrinter() {
                val device = selectedPrinter(spinner, devices)
                if (device == null) { toast(tr("Önce Zebra QLn420'yi Android Bluetooth ayarlarından eşleştirin.")); return }
                if (preparing || printing || !ready) return
                val settings = printer.settingsFor(device.address)
                if (activeBitmap.width != settings.widthDots || activeBitmap.height != settings.heightDots) return
                val count = copies.text.toString().toIntOrNull()?.coerceIn(1, 20) ?: 1
                printing = true; spinner.isEnabled = false; updateButton()
                printer.printTo(device, activePrepared.zpl(count), settings) { result ->
                    counterEvents.printFinished(result)
                    if (closed || isFinishing || isDestroyed) return@printTo
                    printing = false; spinner.isEnabled = true; updateButton()
                    result.onSuccess { toast(tr("Etiket Zebra'ya ZPL olarak gönderildi")) }.onFailure(::showError)
                }
                }
                if (onClosed != null) ensureBluetoothThen {
                    if (closed || isFinishing || isDestroyed) return@ensureBluetoothThen
                    val available = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
                    if (available != devices) {
                        devices = available
                        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                            listOf(words("Select a Zebra printer", "Seleccione una impresora Zebra", "Zebra yazıcı seçin")) + devices.map { it.name + " · " + it.address })
                        spinner.setSelection(printer.preferredDeviceIndex(devices) + 1)
                        toast(words("Select the printer, then tap Print.", "Selecciona la impresora y pulsa Imprimir."))
                    } else sendToPrinter()
                } else sendToPrinter()
            }
        }
        if (onClosed != null) autoFsResultDialog = dialog
        dialog.show()
        if (onClosed == null || autoFsIntake.claimPreviewOpened()) counterEvents.previewShown()
    }

    private fun labelCounterEvents(job: LabelJob) = LabelCounterEvents(job,
        post = { path, values, callback ->
            val body = values?.let { entries -> JSONObject().apply { entries.forEach { (key, value) -> put(key, value) } } }
            api.request(path, "POST", body) { result -> callback(result.map { Unit }) }
        },
        onFailure = { event, error ->
            android.util.Log.w("FmnaLabelCounter", "$event counter failed for Box ${job.boxId}", error)
            if (!isFinishing && !isDestroyed) {
                val message = if (event == LabelCounterEvents.Event.OPENED) {
                    words("Could not confirm the opened count for Box ${job.boxId}.",
                        "No se pudo confirmar el contador de aperturas de Box ${job.boxId}.")
                } else {
                    words("Label sent to Zebra; could not confirm the print count for Box ${job.boxId}.",
                        "Etiqueta enviada a Zebra; no se pudo confirmar el contador de impresión de Box ${job.boxId}.")
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        })

    private fun markLabelPrinted(job: LabelJob) {
        if (job.warehouseId == null) return // Legacy bulk results do not include confirmation metadata.
        labelCounterEvents(job).printFinished(Result.success(Unit))
    }

    private fun showPrinterPickerForJobs(jobs: List<LabelJob>) = ensureBluetoothThen {
        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val spinner = printerSpinner(devices)
        AlertDialog.Builder(this).setTitle(words("Print ${jobs.size} labels with Zebra", "Imprimir ${jobs.size} etiquetas con Zebra")).setView(spinner)
            .setPositiveButton(tr("Yazdır")) { _, _ ->
                val device = selectedPrinter(spinner, devices)
                if (device == null) toast(tr("Önce Zebra yazıcıyı eşleştirin."))
                else printLabelJobsSequentially(jobs, 0, device)
            }.setNegativeButton(tr("Kapat"), null).show()
    }

    private fun printLabelJobsSequentially(jobs: List<LabelJob>, index: Int, device: PrinterDevice,
        settings: PrinterSettings = printer.settingsFor(device.address)) {
        if (index >= jobs.size) { status(words("${jobs.size} labels sent to Zebra", "${jobs.size} etiquetas enviadas a Zebra")); toast(tr("Bulk yazdırma tamamlandı")); return }
        val job = jobs[index]
        status(words("Printing", "Imprimiendo") + ": ${index + 1}/${jobs.size} • Box ${job.boxId}")
        api.download(job.url) { downloaded ->
            downloaded.onSuccess { binary ->
                labelExecutor.execute {
                    val prepared = runCatching {
                        val bitmap = LabelRasterizer.render(this, binary.bytes, binary.contentType, job.pageIndex, settings.widthDots, settings.heightDots, boxId = job.boxId)
                        try { ZplLabelBuilder.rasterLabel(bitmap) } finally { bitmap.recycle() }
                    }
                    runOnUiThread {
                        prepared.onSuccess { zpl -> printer.printTo(device, zpl, settings) { sent -> sent.onSuccess { markLabelPrinted(job); printLabelJobsSequentially(jobs, index + 1, device, settings) }.onFailure(::showError) } }.onFailure(::showError)
                    }
                }
            }.onFailure(::showError)
        }
    }

    private fun showDataModule(module: MobileModule) {
        content.removeAllViews()
        content.addView(sectionTitle(module.title))
        val search = field(tr("Barkod okutun veya arama yazın"), InputType.TYPE_CLASS_TEXT).apply {
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, action, event ->
                if (action == EditorInfo.IME_ACTION_SEARCH || event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                    currentSearch = text.toString().trim(); currentPage = 0; loadModuleRows(module, this@apply); true
                } else false
            }
        }
        content.addView(search, matchWrap(dp(52)))
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(8)) }
        toolbar.addView(secondaryButton("Yenile") { loadModuleRows(module, search) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)))
        content.addView(toolbar)
        loadModuleRows(module, search)
    }

    private fun loadModuleRows(module: MobileModule, search: EditText) {
        while (content.childCount > 3) content.removeViewAt(3)
        status("${tr(module.title)} yükleniyor…")
        content.addView(progress())
        val base = if (currentSearch.isNotBlank() && module.searchEndpoint != null) module.searchEndpoint.invoke(currentSearch, currentPage)
        else module.endpoint.orEmpty().replace("pageIndex=0", "pageIndex=$currentPage")
        api.get(base) { result ->
            if (currentModule.id != module.id) return@get
            while (content.childCount > 3) content.removeViewAt(3)
            result.onSuccess { root ->
                val rows = root.findArray()
                status("${rows.length()} kayıt • Sayfa ${currentPage + 1}")
                if (rows.length() == 0) content.addView(emptyState(if (currentSearch.isBlank()) tr("Kayıt bulunamadı.") else "‘$currentSearch’ için sonuç yok."))
                for (index in 0 until rows.length()) {
                    val item = rows.optJSONObject(index) ?: continue
                    content.addView(jsonCard(item, module))
                }
                val pager = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, dp(12)) }
                pager.addView(secondaryButton(tr("‹ Önceki")) { if (currentPage > 0) { currentPage--; loadModuleRows(module, search) } }, LinearLayout.LayoutParams(0, dp(46), 1f))
                pager.addView(spaceHorizontal(8))
                pager.addView(primaryButton(tr("Sonraki ›")).apply { setOnClickListener { currentPage++; loadModuleRows(module, search) } }, LinearLayout.LayoutParams(0, dp(46), 1f))
                content.addView(pager)
            }.onFailure { showError(it); content.addView(emptyState(it.message ?: tr("Veri alınamadı."))) }
        }
    }

    private fun jsonCard(item: JSONObject, module: MobileModule): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = rounded(Color.WHITE, Color.rgb(222, 228, 236))
            isClickable = true
            isFocusable = true
            setOnClickListener { showRecordDetail(item, module) }
        }
        val selected = module.preferredFields.filter { item.has(it) && !item.isNull(it) }
            .ifEmpty { item.keys().asSequence().filter { key -> !item.isNull(key) && item.opt(key) !is JSONObject && item.opt(key) !is JSONArray }.take(5).toList() }
        selected.forEachIndexed { index, key ->
            card.addView(TextView(this).apply {
                text = if (index == 0) item.optString(key, "—") else "${prettyKey(key)}: ${item.optString(key, "—")}"
                textSize = if (index == 0) 17f else 13f
                setTextColor(if (index == 0) TEXT else MUTED)
                if (index == 0) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, if (index == 0) 0 else dp(3), 0, 0)
            })
        }
        return card.apply { layoutParams = matchWrap().apply { bottomMargin = dp(9) } }
    }

    private fun showRecordDetail(item: JSONObject, module: MobileModule) {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), 0) }
        item.keys().asSequence().forEach { key ->
            val value = item.opt(key)
            if (value != null && value !is JSONObject && value !is JSONArray && value != JSONObject.NULL && value.toString().isNotBlank()) {
                layout.addView(TextView(this).apply {
                    text = "${prettyKey(key)}\n$value"
                    textSize = 14f
                    setTextColor(TEXT)
                    setPadding(0, dp(8), 0, dp(8))
                })
            }
        }
        AlertDialog.Builder(this)
            .setTitle(module.title)
            .setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton(tr("Etiket Yazdır")) { _, _ ->
                val box = item.optStringAny("boxId", "fmnaCode", "orderId", "id")
                val tracking = item.optStringAny("inboundTracking", "inboundTrackingUsToMonterrey", "trackingNumber", "outboundTracking")
                if (box.isBlank()) toast(tr("Bu kayıtta yazdırılacak Box ID bulunamadı."))
                else showQrPrintModal(box, 0.0, tracking)
            }
            .setNegativeButton(tr("Kapat"), null)
            .show()
    }

    private var fieldPanel: PrinterSettingsPanel? = null

    private var technical = false
    private var setup: ZebraSetup? = null

    private fun fieldTestBusy(): Boolean {
        if (fieldPanel?.inProgress != true && setup?.inProgress != true) return false
        toast(words("Finish the current test first.", "Termina primero la prueba actual.", "Önce devam eden testi bitirin."))
        return true
    }

    private fun ensurePrinterPermission() {
        if (fieldTestBusy()) return
        val permissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            permissions.any { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }) {
            permissionLauncher.launch(permissions)
        } else showPrinterScreen()
    }

    private fun showPrinterScreen() {
        currentModule = MobileModules.printer
        if (!fieldTest) titleView.text = tr("Zebra Yazıcı")
        content.removeAllViews()
        if (fieldTest) {
            fieldPanel = null
            setup = null
            (content.parent as? ScrollView)?.scrollTo(0, 0)
            if (!technical) {
                setup = ZebraSetup(this, content, printer, uiLanguage, updater.installedVersionName,
                    ::primaryButton, ::secondaryButton) {
                    technical = true
                    showPrinterScreen()
                }.also { it.home() }
                return
            }
            content.addView(secondaryButton(words("Back to setup", "Volver al inicio", "Kuruluma dön")) {
                if (!fieldTestBusy()) { technical = false; ensurePrinterPermission() }
            }, matchWrap(dp(48)))
        }
        content.addView(sectionTitle("Bluetooth Zebra QLN420"))
        if (!fieldTest) {
            content.addView(secondaryButton(words("Scan Zebra Setup QR", "Escanear QR de Zebra Setup",
                "Zebra Setup QR kodunu tara")) {
                numberScanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setBeepEnabled(false).setPrompt(words("Scan the printer list from Zebra Setup",
                        "Escanea la lista de impresoras de Zebra Setup", "Zebra Setup yazıcı listesini tarayın")))
            }, matchWrap(dp(48)))
        }
        content.addView(secondaryButton(tr("Bluetooth Ayarları / Eşleştir")) {
            if (!fieldTestBusy()) startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
        }, matchWrap(dp(48)))
        content.addView(secondaryButton(tr("Yazıcı Listesini Yenile")) { ensurePrinterPermission() }, matchWrap(dp(48)))
        if (!printer.isAvailable()) { content.addView(emptyState(tr("Bu Android cihazda Bluetooth bulunmuyor."))); return }
        if (!printer.isEnabled()) {
            content.addView(emptyState(tr("Bluetooth kapalı.")))
            content.addView(primaryButton(tr("Bluetooth'u Aç")).apply { setOnClickListener { enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } })
            return
        }
        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        var settingsPanel: PrinterSettingsPanel? = null
        val spinner = printerSpinner(devices) { device -> settingsPanel?.bind(device) }
        content.addView(label(tr("Eşleştirilmiş cihaz"))); content.addView(spinner, matchWrap(dp(52)))
        val connection = TextView(this).apply { setTextColor(MUTED); setPadding(0, dp(8), 0, dp(8)) }
        fun refreshConnectionStatus() {
            val address = printer.connectedAddress
            connection.text = if (address == null) tr("Bağlı değil") else
                words("Connected: ", "Conectada: ", "Bağlı yazıcı: ") + (devices.firstOrNull { it.address == address }?.name ?: address)
        }
        refreshConnectionStatus()
        content.addView(connection)
        val connectionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        connectionRow.addView(primaryButton(tr("Bağlan")).apply {
            setOnClickListener {
                if (fieldTestBusy()) return@setOnClickListener
                val device = selectedPrinter(spinner, devices)
                if (device == null) toast(tr("Önce Android Bluetooth ayarlarından QLN420 ile eşleştirin."))
                else { isEnabled = false; printer.connect(device) { result -> isEnabled = true; refreshConnectionStatus(); result.onSuccess { status(tr("Yazıcı bağlantısı kuruldu")) }.onFailure { showError(it) } } }
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        connectionRow.addView(spaceHorizontal(8))
        connectionRow.addView(secondaryButton(tr("Bağlantıyı Kes")) {
            if (!fieldTestBusy()) { printer.disconnect(); connection.text = tr("Bağlı değil") }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        content.addView(connectionRow)
        settingsPanel = PrinterSettingsPanel(this, uiLanguage, printer) { busy -> spinner.isEnabled = !busy }
        if (fieldTest) fieldPanel = settingsPanel
        settingsPanel.bind(devices.getOrNull(spinner.selectedItemPosition - 1))
        content.addView(settingsPanel, matchWrap())
        content.addView(space(8))
        if (!fieldTest) content.addView(secondaryButton(tr("Test Etiketi")) {
            val device = selectedPrinter(spinner, devices)
            if (device == null) toast(tr("Önce Zebra yazıcıyı eşleştirin."))
            else {
                val settings = printer.settingsFor(device.address)
                printer.printTo(device, ZplLabelBuilder.testLabel(device.name, settings), settings) { refreshConnectionStatus(); it.onSuccess { toast(tr("Test etiketi gönderildi")) }.onFailure(::showError) }
            }
        }, matchWrap(dp(50)))
        if (devices.isEmpty()) content.addView(emptyState(tr("Eşleştirilmiş cihaz yok. QLN420'yi Android Bluetooth ayarlarından bir kez eşleştirin.")))
    }

    private fun confirmLogout() {
        if (intakeBusy()) { toast(words("Wait for the package result before leaving.", "Espera el resultado del paquete antes de salir.")); return }
        AlertDialog.Builder(this).setTitle(tr("Çıkış yapılsın mı?")).setMessage(tr("Yerel oturum bilgisi silinecek."))
            .setPositiveButton(tr("Çıkış")) { _, _ -> autoFsIntake.reset(); printer.disconnect(); sessions.clear(); session = null; api.token = null; showLogin() }
            .setNegativeButton(tr("Vazgeç"), null).show()
    }

    private fun showError(error: Throwable) {
        if (error is ApiException && error.status == 401) {
            sessions.clear(); session = null; api.token = null
            AlertDialog.Builder(this).setTitle(tr("Oturum sona erdi")).setMessage(tr("Lütfen yeniden giriş yapın.")).setPositiveButton(tr("Tamam")) { _, _ -> showLogin() }.show()
        } else { status("Hata: ${error.message ?: tr("İşlem tamamlanamadı")}"); toast(error.message ?: tr("İşlem tamamlanamadı")) }
    }

    private fun status(message: String) { if (::statusView.isInitialized) statusView.text = message }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun prettyKey(value: String) = value.replace(Regex("([a-z])([A-Z])"), "$1 $2").replaceFirstChar { it.uppercase() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap(height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height)
    private fun space(height: Int) = Space(this).apply { layoutParams = matchWrap(dp(height)) }
    private fun spaceHorizontal(width: Int) = Space(this).apply { layoutParams = LinearLayout.LayoutParams(dp(width), 1) }
    private fun rounded(fill: Int, stroke: Int = fill, radius: Int = 10) = GradientDrawable().apply { setColor(fill); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke) }
    private fun field(hintText: String, type: Int) = EditText(this).apply {
        hint = hintText
        inputType = type
        setSingleLine(true)
        isFocusable = true
        isFocusableInTouchMode = true
        showSoftInputOnFocus = true
        setPadding(dp(14), 0, dp(14), 0)
        background = rounded(Color.WHITE, Color.rgb(204, 213, 224))
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        setOnClickListener {
            requestFocus()
            post {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }
    private fun label(textValue: String) = TextView(this).apply { text = textValue; textSize = 13f; setTextColor(MUTED); setPadding(0, dp(8), 0, dp(5)) }
    private fun profileLine(settings: PrinterSettings) = TextView(this).apply { text = settings.describe(uiLanguage == "es"); textSize = 12f; setTextColor(MUTED); setPadding(0, dp(4), 0, dp(6)) }
    private fun sectionTitle(textValue: String) = TextView(this).apply { text = textValue; textSize = 20f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(8), 0, dp(10)) }
    private fun primaryButton(textValue: String) = Button(this).apply { text = textValue; textSize = 14f; isAllCaps = false; stateListAnimator = null; elevation = 0f; setTextColor(Color.WHITE); background = rounded(PRIMARY, PRIMARY, 12) }
    private fun secondaryButton(textValue: String, action: () -> Unit) = Button(this).apply { text = textValue; textSize = 13f; isAllCaps = false; stateListAnimator = null; elevation = 0f; setTextColor(PRIMARY); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 12); setOnClickListener { action() } }
    private fun progress() = ProgressBar(this).apply { layoutParams = matchWrap(dp(54)) }
    private fun emptyState(message: String) = TextView(this).apply { text = message; textSize = 15f; gravity = Gravity.CENTER; setTextColor(MUTED); setPadding(dp(18), dp(28), dp(18), dp(28)); background = rounded(Color.WHITE, Color.rgb(225, 230, 236)) }
    private fun metricCard(label: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(15), dp(18), dp(15)); background = rounded(Color.WHITE, Color.rgb(218, 226, 236))
        addView(TextView(this@MainActivity).apply { text = value; textSize = 30f; setTextColor(PRIMARY); setTypeface(typeface, Typeface.BOLD) })
        addView(TextView(this@MainActivity).apply { text = label; textSize = 14f; setTextColor(MUTED) })
        layoutParams = matchWrap().apply { bottomMargin = dp(10) }
    }
    private fun metricBox(labelText:String,valueView:TextView,accent:Int)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(14),dp(15),dp(14));background=rounded(Color.WHITE,Color.rgb(228,228,231),16);elevation=dp(2).toFloat()
        valueView.apply{text="—";textSize=27f;setTextColor(accent);setTypeface(typeface,Typeface.BOLD)};addView(valueView)
        addView(TextView(this@MainActivity).apply{text=labelText;textSize=12f;setTextColor(MUTED);setPadding(0,dp(3),0,0)})
    }
    private fun metricRow(left:View,right:View)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;addView(left,LinearLayout.LayoutParams(0,dp(96),1f).apply{marginEnd=dp(5);bottomMargin=dp(10)});addView(right,LinearLayout.LayoutParams(0,dp(96),1f).apply{marginStart=dp(5);bottomMargin=dp(10)})}
    private fun analysisCard(title:String,rows:JSONArray,labelKey:String,valueKey:String)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(14),dp(16),dp(14));background=rounded(Color.WHITE,Color.rgb(228,228,231),16);layoutParams=matchWrap().apply{bottomMargin=dp(10)}
        addView(TextView(this@MainActivity).apply{text=title;textSize=16f;setTextColor(TEXT);setTypeface(typeface,Typeface.BOLD);setPadding(0,0,0,dp(8))})
        for(i in 0 until minOf(rows.length(),6)){val row=rows.optJSONObject(i)?:continue;addView(TextView(this@MainActivity).apply{text="${row.optString(labelKey,"—")}                                      ${row.optInt(valueKey)}";textSize=13f;setTextColor(MUTED);setPadding(0,dp(6),0,dp(6))})}
    }
    private fun actionCard(title: String, subtitle: String, action: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(13), dp(16), dp(13)); background = rounded(Color.WHITE, Color.rgb(220, 228, 237)); isClickable = true; setOnClickListener { action() }
        addView(TextView(this@MainActivity).apply { text = title; textSize = 16f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) })
        addView(TextView(this@MainActivity).apply { text = subtitle; textSize = 13f; setTextColor(MUTED) })
        layoutParams = matchWrap().apply { bottomMargin = dp(8) }
    }

    override fun onResume() {
        super.onResume()
        updater.resumePendingInstall()
        if (fieldTest) {
            fieldScreenResumed = true
            root.removeCallbacks(fieldUpdateCheck)
            fieldUpdateCheck.run()
        } else {
            labelExecutor.execute {
                val assigned = ZebraNumberProvider.read(applicationContext)
                runOnUiThread {
                    if (!isDestroyed && !isFinishing && printer.updateLocalNumbers(assigned)) refreshNumberedPrinters()
                }
            }
        }
    }

    override fun onPause() {
        if (fieldTest) {
            fieldScreenResumed = false
            root.removeCallbacks(fieldUpdateCheck)
        }
        super.onPause()
    }

    override fun onDestroy() {
        destroyingActivity = true
        autoFsResultDialog?.dismiss()
        autoFsDuplicateDialog?.dismiss()
        warehouseIntakeDialog?.dismiss()
        api.detachCallbacks(); updater.close(); printer.shutdown(); labelExecutor.shutdown(); super.onDestroy()
    }

    companion object {
        private val PRIMARY = Color.rgb(79, 70, 229)
        private val BRAND_950 = Color.rgb(30, 27, 75)
        private val BRAND_600 = Color.rgb(79, 70, 229)
        private val BRAND_500 = Color.rgb(99, 102, 241)
        private val BRAND_400 = Color.rgb(129, 140, 248)
        private val BRAND_200 = Color.rgb(199, 210, 254)
        private val BRAND_100 = Color.rgb(224, 231, 255)
        private val BRAND_50 = Color.rgb(238, 242, 255)
        private val BG = Color.rgb(250, 250, 250)
        private val TEXT = Color.rgb(27, 39, 54)
        private val MUTED = Color.rgb(91, 105, 122)
        private val FULL_ACCESS_EMAILS = setOf("feritnafizagca@gmail.com", "halitmertartun@outlook.com", "malgiribrahim47@gmail.com", "boutaina.akouchi@gmail.com", "agcayunusc@gmail.com")
    }
}
