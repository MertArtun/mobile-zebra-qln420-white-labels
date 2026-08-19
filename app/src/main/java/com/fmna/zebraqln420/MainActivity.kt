package com.fmna.zebraqln420

import android.Manifest
import android.app.AlertDialog
import android.app.Dialog
import android.bluetooth.BluetoothAdapter
import android.content.ClipboardManager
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
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private val api = ApiClient()
    private lateinit var sessions: SessionStore
    private lateinit var printer: BluetoothPrinterManager
    private var session: UserSession? = null
    private var currentModule = MobileModules.addPackage
    private var currentPage = 0
    private var currentSearch = ""
    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var statusView: TextView
    private var pendingPhotoTarget: String? = null
    private var pendingPhotoButton: Button? = null
    private val intakePhotos = mutableMapOf<String, String>()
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

    private val photoPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pendingPhotoTarget
        val button = pendingPhotoButton
        if (uri != null && target != null) {
            runCatching { imageUriToDataUrl(uri) }
                .onSuccess { data -> intakePhotos[target] = data; button?.text = "✓ Fotoğraf seçildi"; button?.setTextColor(Color.rgb(4,120,87)) }
                .onFailure { toast("Fotoğraf okunamadı: ${it.message}") }
        }
        pendingPhotoTarget = null
        pendingPhotoButton = null
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            val action = afterPrinterPermission
            afterPrinterPermission = null
            if (action != null) action() else showPrinterScreen()
        }
        else toast("Bluetooth izni olmadan yazıcıya bağlanılamaz.")
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { showPrinterScreen() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setWindowAnimations(0)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.attributes = window.attributes.apply { alpha = 1f }
        sessions = SessionStore(this)
        printer = BluetoothPrinterManager(this)
        root = FrameLayout(this)
        setContentView(root)
        session = sessions.load()
        if (session == null) showLogin() else {
            api.token = session!!.token
            showWorkspace()
        }
    }

    private fun showLogin() {
        root.removeAllViews()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(34), dp(20), dp(28))
            setBackgroundColor(BRAND_950)
        }
        val brandRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brandRow.addView(TextView(this).apply {
            text = "F+"
            gravity = Gravity.CENTER
            textSize = 23f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(BRAND_600, BRAND_400, 16)
        }, LinearLayout.LayoutParams(dp(68), dp(68)))
        brandRow.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
            addView(TextView(this@MainActivity).apply { text = "FMNA"; textSize = 34f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) })
            addView(TextView(this@MainActivity).apply { text = "ENTERPRISE PORTAL"; textSize = 10f; letterSpacing = .18f; setTextColor(BRAND_200) })
        })
        page.addView(brandRow, matchWrap(dp(76)))
        page.addView(TextView(this).apply {
            text = "Professional Warehouse\nManagement"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(18), 0, dp(10))
        })
        page.addView(TextView(this).apply {
            text = "Amazon dropshipping operasyonlarınızı yönetin, paketleri takip edin ve lojistik iş akışınızı optimize edin."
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
        loginCard.addView(TextView(this).apply { text = "Welcome Back"; textSize = 25f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(23), 0, dp(3)) })
        loginCard.addView(TextView(this).apply { text = "Sign in to your warehouse account"; textSize = 13f; setTextColor(MUTED); setPadding(0, 0, 0, dp(18)) })
        val email = field("E-posta", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS).apply {
            setText(getSharedPreferences("fmna_mobile_session", MODE_PRIVATE).getString("last_email", ""))
        }
        val password = field("Şifre", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val error = TextView(this).apply { setTextColor(Color.rgb(190, 35, 35)); setPadding(0, dp(10), 0, 0) }
        val login = primaryButton("Giriş Yap")
        val submit = {
            val mail = email.text.toString().trim()
            val pass = password.text.toString()
            if (mail.isBlank() || pass.isBlank()) error.text = "E-posta ve şifre zorunludur."
            else {
                login.isEnabled = false
                login.text = "Bağlanıyor…"
                error.text = ""
                api.login(mail, pass) { result ->
                    login.isEnabled = true
                    login.text = "Giriş Yap"
                    result.onSuccess {
                        session = it
                        api.token = it.token
                        sessions.save(it)
                        getSharedPreferences("fmna_mobile_session", MODE_PRIVATE).edit().putString("last_email", mail).apply()
                        showWorkspace()
                    }.onFailure { failure -> error.text = failure.message ?: "Giriş yapılamadı." }
                }
            }
        }
        password.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        login.setOnClickListener { submit() }
        loginCard.addView(label("Email Address"))
        loginCard.addView(email, matchWrap(dp(52)))
        loginCard.addView(label("Password"))
        loginCard.addView(password, matchWrap(dp(52)))
        val passwordTools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        listOf("ı", "ğ", "ü", "ş", "ö", "ç").forEach { character ->
            passwordTools.addView(Button(this).apply {
                text = character
                textSize = 15f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                setOnClickListener {
                    val start = password.selectionStart.coerceAtLeast(0)
                    password.text.insert(start, character)
                    password.requestFocus()
                }
            }, LinearLayout.LayoutParams(dp(42), dp(40)).apply { marginEnd = dp(4) })
        }
        passwordTools.addView(Button(this).apply {
            text = "Yapıştır"
            textSize = 11f
            isAllCaps = false
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val pasted = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString().orEmpty()
                if (pasted.isBlank()) toast("Android panosunda metin bulunamadı.")
                else {
                    val start = password.selectionStart.coerceAtLeast(0)
                    password.text.insert(start, pasted)
                    password.requestFocus()
                }
            }
        }, LinearLayout.LayoutParams(0, dp(40), 1f))
        loginCard.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(passwordTools)
        }, matchWrap(dp(50)))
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

    private fun showWorkspace() {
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
        appBar.addView(menu, LinearLayout.LayoutParams(dp(48), dp(48)))
        appBar.addView(titleView, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) })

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
        shell.addView(statusView, matchWrap())
        shell.addView(contentScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(shell)
        openModule(MobileModules.addPackage)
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
        logo.addView(TextView(this).apply { text = "F+"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD); background = rounded(BRAND_600, BRAND_400, 13) }, LinearLayout.LayoutParams(dp(48), dp(48)))
        logo.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,0,0)
            addView(TextView(this@MainActivity).apply { text="FMNA"; textSize=21f; setTextColor(TEXT); setTypeface(typeface,Typeface.BOLD) })
            addView(TextView(this@MainActivity).apply { text="ENTERPRISE"; textSize=9f; letterSpacing=.15f; setTextColor(MUTED) })
        }, LinearLayout.LayoutParams(0, dp(54), 1f))
        logo.addView(Button(this).apply { text="×"; textSize=24f; background=rounded(Color.TRANSPARENT); setOnClickListener { dialog.dismiss() } }, LinearLayout.LayoutParams(dp(46),dp(46)))
        drawer.addView(logo)
        drawer.addView(TextView(this).apply { text="MAIN MENU"; textSize=11f; letterSpacing=.12f; setTextColor(MUTED); setTypeface(typeface,Typeface.BOLD); setPadding(dp(6),dp(28),0,dp(10)) })
        val menuScrollContent = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        visibleModules().forEach { module ->
            val active = module.id == currentModule.id
            menuScrollContent.addView(TextView(this).apply {
                text = "${moduleIcon(module.id)}    ${module.title}"
                textSize = 15f; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(16),0,dp(12),0)
                setTextColor(if(active) TEXT else Color.rgb(82,82,91)); setTypeface(typeface, if(active) Typeface.BOLD else Typeface.NORMAL)
                background = rounded(if(active) Color.WHITE else Color.TRANSPARENT, if(active) Color.rgb(228,228,231) else Color.TRANSPARENT, 16)
                elevation = if(active) dp(2).toFloat() else 0f
                setOnClickListener { dialog.dismiss(); openModule(module) }
            }, matchWrap(dp(56)).apply { bottomMargin=dp(5) })
        }
        drawer.addView(ScrollView(this).apply { addView(menuScrollContent) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,0,1f))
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
    }

    private fun userInitials(): String = (session?.name?.ifBlank { session?.email } ?: "FM").split(" ", "@").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    private fun moduleIcon(id: String) = when(id) { "dashboard"->"▦"; "laredo","san-antonio"->"▣"; "inventory","monterrey"->"⌂"; "tasks","actions"->"☑"; "returns","monterrey-return"->"↶"; "printer"->"▤"; "custom-cost"->"$"; "box-exclusion"->"⊘"; "shipments"->"➜"; else->"•" }

    private fun visibleModules(): List<MobileModule> {
        return MobileModules.all
    }

    private fun openModule(module: MobileModule) {
        currentModule = module
        currentPage = 0
        currentSearch = ""
        titleView.text = module.title
        when (module.id) {
            "dashboard" -> showDashboard()
            "printer" -> ensurePrinterPermission()
            "san-antonio" -> showInboundPackageForm()
            "laredo" -> showLaredoInventory()
            else -> showDataModule(module)
        }
    }

    private fun showInboundPackageForm() {
        content.removeAllViews(); intakePhotos.clear(); status("Yeni paket girişi")
        content.addView(LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(17),dp(18),dp(17));background=rounded(Color.WHITE,Color.rgb(228,228,231),18)
            addView(TextView(this@MainActivity).apply{text="▣  PAKET EKLE";textSize=11f;setTextColor(Color.rgb(29,78,216));setTypeface(typeface,Typeface.BOLD)})
            addView(TextView(this@MainActivity).apply{text="San Antonio Paket Girişi";textSize=22f;setTextColor(TEXT);setTypeface(typeface,Typeface.BOLD);setPadding(0,dp(8),0,dp(4))})
            addView(TextView(this@MainActivity).apply{text="Depoya ulaşan paketin ölçülerini, takip bilgisini ve fotoğraflarını kaydedin.";textSize=13f;setTextColor(MUTED)})
        },matchWrap().apply{bottomMargin=dp(12)})

        val depot = Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Depo seçin *","A — Arthuro","L — Laredo","R — Return","W — Monterrey Warehouse")) }
        val labelPhoto=photoButton("Etiket Fotoğrafı *","labelPhoto")
        val packagePhoto=photoButton("Paket Fotoğrafı *","packagePhoto")
        val damagePhoto=photoButton("Hasar Fotoğrafı (opsiyonel)","damagePhoto")
        content.addView(formCard("FOTOĞRAFLAR VE DEPO","Zorunlu fotoğrafları yükleyip paketin gideceği depoyu seçin.").apply {
            addView(label("Depo *"));addView(depot,matchWrap(dp(52)));addView(space(8));addView(labelPhoto,matchWrap(dp(52)));addView(space(8));addView(packagePhoto,matchWrap(dp(52)));addView(space(8));addView(damagePhoto,matchWrap(dp(52)))
        },matchWrap().apply{bottomMargin=dp(12)})

        val tracking=field("1Z12345... (opsiyonel)",InputType.TYPE_CLASS_TEXT)
        val orderId=field("FS000000 (opsiyonel)",InputType.TYPE_CLASS_TEXT).apply { filters=arrayOf(android.text.InputFilter.LengthFilter(8)) }
        content.addView(formCard("PAKET DETAYLARI","Inbound takip numarası ve müşteri FS kodu.").apply {
            addView(label("Inbound Tracking"));addView(tracking,matchWrap(dp(52)));addView(label("FS Kodu"));addView(orderId,matchWrap(dp(52)))
        },matchWrap().apply{bottomMargin=dp(12)})

        val units=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Metrik — cm / kg","Imperial — in / lb")) }
        val length=numberField("Uzunluk *");val width=numberField("Genişlik *");val height=numberField("Yükseklik *");val weight=numberField("Ağırlık *")
        val desiValue=TextView(this).apply{text="0.00 DESI";textSize=22f;setTextColor(BRAND_600);setTypeface(typeface,Typeface.BOLD);setPadding(0,dp(12),0,0)}
        val metricsWatcher=object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){val l=length.text.toString().toDoubleOrNull()?:0.0;val w=width.text.toString().toDoubleOrNull()?:0.0;val h=height.text.toString().toDoubleOrNull()?:0.0;val divisor=if(units.selectedItemPosition==0)5000.0 else 139.0;desiValue.text=String.format(java.util.Locale.US,"%.2f DESI",if(l*w*h>0)l*w*h/divisor else 0.0)};override fun afterTextChanged(s:Editable?) {}}
        listOf(length,width,height).forEach{it.addTextChangedListener(metricsWatcher)}
        units.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long){metricsWatcher.onTextChanged(null,0,0,0)};override fun onNothingSelected(parent:android.widget.AdapterView<*>?){}}
        content.addView(formCard("ÖLÇÜLER VE AĞIRLIK","Paketi ölçüp değerleri seçilen birime göre girin.").apply {
            addView(label("Birim Sistemi"));addView(units,matchWrap(dp(52)));addView(label("Uzunluk"));addView(length,matchWrap(dp(52)));addView(label("Genişlik"));addView(width,matchWrap(dp(52)));addView(label("Yükseklik"));addView(height,matchWrap(dp(52)));addView(label("Ağırlık"));addView(weight,matchWrap(dp(52)));addView(label("Hacimsel Ağırlık"));addView(desiValue)
        },matchWrap().apply{bottomMargin=dp(12)})

        val notes=EditText(this).apply{hint="Paketle ilgili ek notlar…";minLines=3;gravity=Gravity.TOP;setPadding(dp(14),dp(12),dp(14),dp(12));background=rounded(Color.rgb(250,250,250),Color.rgb(212,212,216),12);setTextColor(TEXT);setHintTextColor(MUTED)}
        content.addView(formCard("NOTLAR","Operasyon ekibi için gerekli açıklamaları ekleyin.").apply{addView(notes,matchWrap(dp(110)))},matchWrap().apply{bottomMargin=dp(12)})

        val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        val reset=secondaryButton("Sıfırla") { showInboundPackageForm() }
        val submit=primaryButton("Paketi Kaydet")
        actions.addView(reset,LinearLayout.LayoutParams(0,dp(54),1f).apply{marginEnd=dp(5)});actions.addView(submit,LinearLayout.LayoutParams(0,dp(54),1f).apply{marginStart=dp(5)})
        content.addView(actions)
        submit.setOnClickListener {
            val depotCode=listOf("","A","L","R","W").getOrElse(depot.selectedItemPosition){""}
            val numeric=listOf(length,width,height,weight).map{it.text.toString().toDoubleOrNull()}
            val fs=orderId.text.toString().trim().uppercase()
            val validation=when {
                depotCode.isBlank()->"Lütfen depo seçin."
                numeric.any{it==null||it<=0.0}->"Uzunluk, genişlik, yükseklik ve ağırlık zorunludur."
                fs.isNotBlank()&&!Regex("^FS\\d{6}$").matches(fs)->"FS kodu FS + 6 rakam biçiminde olmalıdır."
                intakePhotos["labelPhoto"].isNullOrBlank()->"Etiket fotoğrafı zorunludur."
                intakePhotos["packagePhoto"].isNullOrBlank()->"Paket fotoğrafı zorunludur."
                else->null
            }
            if(validation!=null){toast(validation);status(validation);return@setOnClickListener}
            val metric=units.selectedItemPosition==0
            val body=if(depotCode=="W") JSONObject().apply {
                put("creationDate",java.time.Instant.now().toString());put("inboundTracking",tracking.text.toString().trim());put("length",numeric[0]);put("width",numeric[1]);put("height",numeric[2]);put("weight",numeric[3]);put("dimensionUnit",if(metric)"cm" else "in");put("weightUnit",if(metric)"kg" else "lb");put("image1",intakePhotos["labelPhoto"]);put("image2",intakePhotos["packagePhoto"]);put("image3",intakePhotos["damagePhoto"]?:JSONObject.NULL);put("addUser",session?.email);put("message",notes.text.toString().trim())
            } else JSONObject().apply {
                if(fs.isNotBlank())put("orderId",fs);put("sideA",numeric[0]);put("sideB",numeric[1]);put("sideC",numeric[2]);put("weight",numeric[3]);put("image1","");put("image2",intakePhotos["labelPhoto"]);put("image3",intakePhotos["packagePhoto"]);put("image4",intakePhotos["damagePhoto"]?:"");put("inboundTracking",tracking.text.toString().trim());put("notes",notes.text.toString().trim());put("warehouseType",depotCode);put("dimensionsType",if(metric)"Kg" else "In")
            }
            submit.isEnabled=false;submit.text="Kaydediliyor…";status("Paket kaydediliyor…")
            val trackingValue = tracking.text.toString().trim()
            val desi = (numeric[0]!! * numeric[1]!! * numeric[2]!!) / if (metric) 5000.0 else 139.0
            api.request(if(depotCode=="W")"/MonterreyWareHouse/addwithemail" else "/LaredoWarehouse/addpackagewarehouse","POST",body) { result ->
                submit.isEnabled = true
                submit.text = "Paketi Kaydet"
                result.onSuccess { response ->
                    val boxId = extractCreatedBoxId(response)
                    if (boxId.isBlank()) {
                        showError(IllegalStateException("Paket kaydedildi ancak API cevabında Box ID bulunamadı."))
                        return@onSuccess
                    }
                    showInboundPackageForm()
                    status("Paket başarıyla kaydedildi")
                    showQrPrintModal(boxId, desi, trackingValue)
                }.onFailure(::showError)
            }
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

    private fun showQrPrintModal(boxId: String, desi: Double, inboundTracking: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            afterPrinterPermission = { showQrPrintModal(boxId, desi, inboundTracking) }
            permissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
            return
        }
        val qrBitmap = QrCodeGenerator.create(boxId, 768)
        val dialog = Dialog(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(22), dp(22), dp(18))
            background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 20)
        }
        card.addView(TextView(this).apply {
            text = "Paket QR Kodu"
            textSize = 22f
            setTextColor(TEXT)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }, matchWrap())
        card.addView(TextView(this).apply {
            text = "Etiketi yazdırmak için QR kodunu kullanın."
            textSize = 13f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(14))
        }, matchWrap())
        card.addView(ImageView(this).apply {
            setImageBitmap(qrBitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
        }, LinearLayout.LayoutParams(dp(270), dp(270)))
        card.addView(TextView(this).apply {
            text = boxId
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

        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val deviceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                if (devices.isEmpty()) listOf("Eşleştirilmiş Zebra yazıcı yok") else devices.map { "${it.name} • ${it.address}" }
            )
        }
        card.addView(label("Yazıcı"), matchWrap())
        card.addView(deviceSpinner, matchWrap(dp(50)))

        val zebraButton = primaryButton("Zebra ile Yazdır")
        zebraButton.setOnClickListener {
            val printAction = {
                val device = devices.getOrNull(deviceSpinner.selectedItemPosition)
                if (device == null) {
                    toast("Önce Android Bluetooth ayarlarından Zebra yazıcıyı eşleştirin.")
                } else {
                    zebraButton.isEnabled = false
                    zebraButton.text = "Yazıcıya bağlanıyor…"
                    val send = {
                        printer.print(ZplLabelBuilder.qrLabel(boxId)) { printed ->
                            zebraButton.isEnabled = true
                            zebraButton.text = "Zebra ile Yazdır"
                            printed.onSuccess { toast("QR etiketi Zebra yazıcıya gönderildi") }.onFailure(::showError)
                        }
                    }
                    if (printer.connectedAddress == device.address) send()
                    else printer.connect(device) { connected ->
                        connected.onSuccess { send() }.onFailure {
                            zebraButton.isEnabled = true
                            zebraButton.text = "Zebra ile Yazdır"
                            showError(it)
                        }
                    }
                }
            }
            printAction()
        }
        card.addView(zebraButton, matchWrap(dp(52)).apply { topMargin = dp(10) })
        card.addView(secondaryButton("Sistem Yazdır") {
            val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(
                "FMNA-$boxId-QR",
                QrPrintDocumentAdapter(this, boxId, qrBitmap),
                PrintAttributes.Builder().setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build()
            )
        }, matchWrap(dp(50)).apply { topMargin = dp(8) })
        card.addView(secondaryButton("Kapat") { dialog.dismiss() }, matchWrap(dp(50)).apply { topMargin = dp(8) })

        dialog.setContentView(ScrollView(this).apply { addView(card) })
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = .55f }
            setLayout((resources.displayMetrics.widthPixels * .94f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun formCard(title:String,subtitle:String)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(15),dp(16),dp(16));background=rounded(Color.WHITE,Color.rgb(228,228,231),16);addView(TextView(this@MainActivity).apply{text=title;textSize=11f;letterSpacing=.1f;setTextColor(MUTED);setTypeface(typeface,Typeface.BOLD)});addView(TextView(this@MainActivity).apply{text=subtitle;textSize=12f;setTextColor(MUTED);setPadding(0,dp(3),0,dp(10))})}
    private fun numberField(hintValue:String)=field(hintValue,InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
    private fun photoButton(title:String,target:String)=secondaryButton("＋  $title") { pendingPhotoTarget=target;pendingPhotoButton=null }.apply{setOnClickListener{pendingPhotoTarget=target;pendingPhotoButton=this;photoPickerLauncher.launch("image/*")}}

    private fun imageUriToDataUrl(uri:android.net.Uri):String {
        val bitmap=contentResolver.openInputStream(uri).use{BitmapFactory.decodeStream(it)}?:throw IllegalArgumentException("Geçersiz görsel")
        val max=1280;val ratio=minOf(1.0,max.toDouble()/maxOf(bitmap.width,bitmap.height));val resized=if(ratio<1.0)Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt(),(bitmap.height*ratio).toInt(),true) else bitmap
        val bytes=ByteArrayOutputStream();resized.compress(Bitmap.CompressFormat.JPEG,75,bytes);if(resized!==bitmap)resized.recycle();bitmap.recycle();return "data:image/jpeg;base64,"+Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)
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
        status("Laredo Warehouse yükleniyor…")

        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val headerTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "Laredo Warehouse"; textSize = 22f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD)
            })
        }
        val resultSummary = TextView(this).apply { text = "Sonuçlar yükleniyor…"; textSize = 13f; setTextColor(MUTED) }
        heading.addView(resultSummary)
        headerTop.addView(heading, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val bulkButton = primaryButton("Bulk Label").apply { textSize = 12f }
        headerTop.addView(bulkButton, LinearLayout.LayoutParams(dp(105), dp(42)))
        header.addView(headerTop)
        val startLabelButton = primaryButton("Start Label Process").apply {
            textSize = 12f
            background = rounded(Color.rgb(79, 70, 229), Color.rgb(99, 102, 241), 14)
        }
        header.addView(startLabelButton, LinearLayout.LayoutParams(dp(165), dp(42)).apply { topMargin = dp(8) })
        content.addView(header, matchWrap().apply { bottomMargin = dp(10) })

        val searchInput = field("Search (FS, email, ASIN, tracking) — comma for multiple", InputType.TYPE_CLASS_TEXT).apply {
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val searchButton = primaryButton("Search")
        content.addView(searchInput, matchWrap(dp(52)))
        content.addView(searchButton, matchWrap(dp(48)).apply { topMargin = dp(7) })

        val carrierValues = mutableListOf("All")
        val carrier = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, carrierValues) }
        val legacyStatusValues = listOf("All Statuses", "Delivered", "In Transit", "Delivered + In Transit")
        val legacyStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, legacyStatusValues) }
        val cargoValues = listOf("Tümü", "Statüsü Yok", "En espera", "No identificado", "Cancelado", "Return Amazon")
        val cargoStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cargoValues) }
        val almacenValues = listOf("Tümü", "Statüsü Yok", "En espera", "No identificado", "Cancelado", "Return Amazon", "Etiqueta DHL")
        val almacenStatus = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, almacenValues) }
        val dateValues = listOf("All", "Today", "This week", "This month", "This quarter")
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
        addFilterRow("Carrier", carrier)
        addFilterRow("Status", legacyStatus)
        addFilterRow("Laredo Status", cargoStatus)
        addFilterRow("Almacén Status", almacenStatus)

        val depotA = CheckBox(this).apply { text = "A"; isChecked = true }
        val depotL = CheckBox(this).apply { text = "L"; isChecked = true }
        val depotUnknown = CheckBox(this).apply { text = "?"; isChecked = true }
        val depotRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(depotA, LinearLayout.LayoutParams(0, dp(42), 1f)); addView(depotL, LinearLayout.LayoutParams(0, dp(42), 1f)); addView(depotUnknown, LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        addFilterRow("Depot", depotRow)
        addFilterRow("Dup", duplicate)
        addFilterRow("CREATED", dateFilter)
        // Laredo mobile ekranında gelişmiş filtre bloğu bilerek gösterilmiyor.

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
                text = "Tümünü sil"; textSize = 11f; gravity = Gravity.CENTER; setTextColor(PRIMARY)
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
            carrier.selectedItem?.toString()?.takeIf { it != "All" }?.let { params += "carrier=${ApiClient.encode(it)}" }
            when (legacyStatus.selectedItemPosition) {
                1 -> params += "cargoStatusIds=14"
                2 -> params += "cargoStatusIds=16"
                3 -> params += "cargoStatusIds=14%2C16"
            }
            cargoStatus.selectedItem?.toString()?.takeIf { it != "Tümü" }?.let { params += "cargoStatus=${ApiClient.encode(if (it == "Statüsü Yok") "null" else it)}" }
            almacenStatus.selectedItem?.toString()?.takeIf { it != "Tümü" }?.let { params += "almacenStatus=${ApiClient.encode(if (it == "Statüsü Yok") "null" else it)}" }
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
                text = "Select All (${rows.length()})"; textSize = 14f; setTypeface(typeface, Typeface.BOLD)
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
                    addView(TextView(this@MainActivity).apply { text = item.optStringAny("productTitle", "sku").ifBlank { "Veri yok" }; textSize = 11f; setTextColor(MUTED); maxLines = 1 })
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
            }
        }

        load = {
            listContainer.removeAllViews(); listContainer.addView(progress())
            status("Laredo Warehouse yükleniyor…")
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
                    pageLabel.text = "Page ${pageIndex + 1}/$totalPages"
                    previous.isEnabled = pageIndex > 0; next.isEnabled = pageIndex + 1 < totalPages
                    resultSummary.text = "Showing ${rows.length()} of $total results"
                    status("${rows.length()} / $total kayıt")
                    showRows(rows)
                }.onFailure { showError(it); listContainer.removeAllViews(); listContainer.addView(emptyState(it.message ?: "Veri alınamadı.")) }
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
                carrierValues.clear(); carrierValues.add("All"); carrierValues.addAll(names)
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
            text = "Start Label Process"; textSize = 19f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD)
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
                    toast("QR içinde geçerli Box ID bulunamadı.")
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
        val progressDialog = AlertDialog.Builder(this).setTitle("Etiket hazırlanıyor").setMessage("Box $boxId için etiket aranıyor…").setCancelable(false).create()
        progressDialog.show()
        api.get("/LaredoWarehouse/get-label-by-boxid?boxId=$boxId&createMissingLabelTask=true") { result ->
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
                    AlertDialog.Builder(this).setTitle("Etiket bulunamadı")
                        .setMessage(if (task != null) "Bu paket için eksik etiket görevi oluşturuldu veya mevcut görev yeniden açıldı." else "Box $boxId için yazdırılabilir etiket bulunamadı.")
                        .setPositiveButton("Tamam", null).show()
                    return@onSuccess
                }
                val carrier = if (isReturn) printLabel?.optStringAny("returnLabelCarrierName", "ReturnLabelCarrierName") else warehouse.optStringAny("carrierName", "shipmentCompanyName", "trackingDescription")
                showBluetoothLabelPrintDialog(
                    LabelJob(
                        boxId = boxId.toString(), url = url, carrier = carrier,
                        pageIndex = if (isReturn) 0 else carrierPageIndex(carrier), stampBoxId = !isReturn,
                        warehouseId = warehouse.optInt("id").takeIf { it > 0 }, orderId = warehouse.optStringAny("orderId", "OrderId")
                    )
                )
            }.onFailure(::showError)
        }
    }

    private fun showBulkLabelDialog(currentRows: JSONArray) {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(18)); background = rounded(Color.WHITE, Color.rgb(226, 232, 240), 18) }
        panel.addView(TextView(this).apply { text = "Bulk Label"; textSize = 21f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD) })
        panel.addView(TextView(this).apply { text = "Her satıra bir Box ID girin. Tekrarlanan ID'ler otomatik atlanır."; textSize = 13f; setTextColor(MUTED); setPadding(0, dp(5), 0, dp(12)) })
        val input = EditText(this).apply {
            hint = "75544\n75547\n75552"; minLines = 6; gravity = Gravity.TOP; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(13), dp(12), dp(13), dp(12)); background = rounded(Color.WHITE, Color.rgb(203, 213, 225), 12); setTextColor(TEXT); setHintTextColor(MUTED)
            val selectedBoxIds = (0 until currentRows.length()).mapNotNull { currentRows.optJSONObject(it) }.filter { selectedLaredoIds.contains(it.optInt("id")) }.map { it.optStringAny("boxId", "BoxId") }.filter { it.isNotBlank() }
            if (selectedBoxIds.isNotEmpty()) setText(selectedBoxIds.joinToString("\n"))
        }
        val parseInfo = TextView(this).apply { text = "0 geçerli Box ID"; textSize = 12f; setTextColor(MUTED); setPadding(0, dp(8), 0, dp(8)) }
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
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { val p = parsed(); parseInfo.text = "${p.first.size} geçerli Box ID${if (p.second.isNotEmpty()) "  •  ${p.second.size} geçersiz satır" else ""}" }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        panel.addView(input, matchWrap(dp(170))); panel.addView(parseInfo)
        val submit = primaryButton("Tüm Etiketleri Getir")
        submit.setOnClickListener {
            val ids = parsed().first
            if (ids.isEmpty()) { toast("En az bir geçerli Box ID girin."); return@setOnClickListener }
            submit.isEnabled = false; submit.text = "Etiketler getiriliyor…"
            api.postArray("/LaredoWarehouse/bulk-get-labels-by-boxids", JSONArray(ids)) { result ->
                submit.isEnabled = true; submit.text = "Tüm Etiketleri Getir"
                result.onSuccess { root ->
                    val rows = root.findArray()
                    val jobs = mutableListOf<LabelJob>(); val errors = mutableListOf<String>()
                    for (i in 0 until rows.length()) {
                        val item = rows.optJSONObject(i) ?: continue
                        val id = item.optStringAny("boxId", "BoxId")
                        val url = item.optStringAny("label", "Label", "labelUrl", "LabelUrl")
                        val error = item.optStringAny("error", "Error")
                        val carrier = item.optStringAny("carrierName", "carrier", "selectedCarrier", "shipmentCompanyName", "trackingDescription")
                        if (url.isNotBlank() && error.isBlank()) jobs += LabelJob(id, url, carrier, carrierPageIndex(carrier)) else errors += "$id — ${error.ifBlank { "Etiket bulunamadı" }}"
                    }
                    dialog.dismiss(); showBulkLabelResults(jobs, errors)
                }.onFailure(::showError)
            }
        }
        panel.addView(submit, matchWrap(dp(52)))
        panel.addView(secondaryButton("Temizle") { input.setText("") }, matchWrap(dp(48)).apply { topMargin = dp(7) })
        panel.addView(secondaryButton("Kapat") { dialog.dismiss() }, matchWrap(dp(48)).apply { topMargin = dp(7) })
        dialog.setContentView(ScrollView(this).apply { addView(panel) }); dialog.show()
        dialog.window?.apply { setBackgroundDrawableResource(android.R.color.transparent); setLayout((resources.displayMetrics.widthPixels * .94f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT) }
        parseInfo.text = "${parsed().first.size} geçerli Box ID"
    }

    private fun showBulkLabelResults(jobs: List<LabelJob>, errors: List<String>) {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
        panel.addView(TextView(this).apply { text = "✓ ${jobs.size} başarılı   ✕ ${errors.size} başarısız"; textSize = 15f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, dp(10)) })
        jobs.forEach { job -> panel.addView(TextView(this).apply { text = "✓ ${job.boxId}"; textSize = 13f; setTextColor(Color.rgb(4, 120, 87)); setPadding(0, dp(5), 0, dp(5)) }) }
        errors.forEach { error -> panel.addView(TextView(this).apply { text = "✕ $error"; textSize = 12f; setTextColor(Color.rgb(185, 28, 28)); setPadding(0, dp(5), 0, dp(5)) }) }
        AlertDialog.Builder(this).setTitle("Bulk Label Sonuçları").setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton("Başarılıları Zebra ile Yazdır") { _, _ -> if (jobs.isNotEmpty()) showPrinterPickerForJobs(jobs) }
            .setNegativeButton("Kapat", null).show()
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

    private fun showBluetoothLabelPrintDialog(job: LabelJob) = ensureBluetoothThen {
        val loading = AlertDialog.Builder(this).setTitle("Etiket hazırlanıyor").setMessage("PDF Zebra ZPL formatına dönüştürülüyor…").setCancelable(false).create()
        loading.show()
        api.download(job.url) { downloaded ->
            downloaded.onSuccess { binary ->
                labelExecutor.execute {
                    val rendered = runCatching { LabelRasterizer.render(this, binary.bytes, binary.contentType, job.boxId, job.pageIndex, job.stampBoxId) }
                    runOnUiThread {
                        loading.dismiss()
                        rendered.onSuccess { bitmap -> showReadyLabelDialog(job, bitmap) }.onFailure(::showError)
                    }
                }
            }.onFailure { loading.dismiss(); showError(it) }
        }
    }

    private fun showReadyLabelDialog(job: LabelJob, bitmap: Bitmap) {
        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        panel.addView(ImageView(this).apply { setImageBitmap(bitmap); scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(Color.WHITE) }, matchWrap(dp(330)))
        panel.addView(TextView(this).apply { text = "Box ID: ${job.boxId}"; textSize = 16f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) })
        val spinner = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, if (devices.isEmpty()) listOf("Eşleştirilmiş Zebra yok") else devices.map { "${it.name} • ${it.address}" }) }
        val copies = field("Kopya", InputType.TYPE_CLASS_NUMBER).apply { setText("1") }
        panel.addView(label("Zebra yazıcı")); panel.addView(spinner, matchWrap(dp(50))); panel.addView(label("Kopya")); panel.addView(copies, matchWrap(dp(50)))
        val dialog = AlertDialog.Builder(this).setTitle("Etiket Yazdır").setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton("Zebra ile Yazdır", null).setNegativeButton("Kapat", null).create()
        dialog.setOnDismissListener { if (!bitmap.isRecycled) bitmap.recycle() }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val device = devices.getOrNull(spinner.selectedItemPosition)
                if (device == null) { toast("Önce Zebra QLn420'yi Android Bluetooth ayarlarından eşleştirin."); return@setOnClickListener }
                val count = copies.text.toString().toIntOrNull()?.coerceIn(1, 20) ?: 1
                val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE); button.isEnabled = false; button.text = "Gönderiliyor…"
                val send = {
                    labelExecutor.execute {
                        val zpl = ZplLabelBuilder.rasterLabel(bitmap, count)
                        runOnUiThread {
                            printer.print(zpl) { result ->
                                button.isEnabled = true; button.text = "Zebra ile Yazdır"
                                result.onSuccess { toast("Etiket Zebra'ya ZPL olarak gönderildi"); markLabelPrinted(job); dialog.dismiss() }.onFailure(::showError)
                            }
                        }
                    }
                }
                if (printer.connectedAddress == device.address) send() else printer.connect(device) { it.onSuccess { send() }.onFailure { error -> button.isEnabled = true; button.text = "Zebra ile Yazdır"; showError(error) } }
            }
        }
        dialog.show()
    }

    private fun markLabelPrinted(job: LabelJob) {
        val id = job.warehouseId ?: return
        val body = JSONObject().put("expectedOrderId", job.orderId.orEmpty()).put("expectedShippingLabel", job.url)
        api.request("/LaredoWarehouse/increment-label-printed?id=$id", "POST", body) { }
    }

    private fun showPrinterPickerForJobs(jobs: List<LabelJob>) = ensureBluetoothThen {
        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val spinner = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, if (devices.isEmpty()) listOf("Eşleştirilmiş Zebra yok") else devices.map { "${it.name} • ${it.address}" }) }
        AlertDialog.Builder(this).setTitle("${jobs.size} etiketi Zebra'ya yazdır").setView(spinner)
            .setPositiveButton("Yazdır") { _, _ ->
                val device = devices.getOrNull(spinner.selectedItemPosition)
                if (device == null) toast("Önce Zebra yazıcıyı eşleştirin.")
                else {
                    val start = { printLabelJobsSequentially(jobs, 0) }
                    if (printer.connectedAddress == device.address) start() else printer.connect(device) { it.onSuccess { start() }.onFailure(::showError) }
                }
            }.setNegativeButton("Kapat", null).show()
    }

    private fun printLabelJobsSequentially(jobs: List<LabelJob>, index: Int) {
        if (index >= jobs.size) { status("${jobs.size} etiket Zebra'ya gönderildi"); toast("Bulk yazdırma tamamlandı"); return }
        val job = jobs[index]
        status("Zebra yazdırılıyor: ${index + 1}/${jobs.size} • Box ${job.boxId}")
        api.download(job.url) { downloaded ->
            downloaded.onSuccess { binary ->
                labelExecutor.execute {
                    val prepared = runCatching {
                        val bitmap = LabelRasterizer.render(this, binary.bytes, binary.contentType, job.boxId, job.pageIndex, job.stampBoxId)
                        val zpl = ZplLabelBuilder.rasterLabel(bitmap); bitmap.recycle(); zpl
                    }
                    runOnUiThread {
                        prepared.onSuccess { zpl -> printer.print(zpl) { sent -> sent.onSuccess { markLabelPrinted(job); printLabelJobsSequentially(jobs, index + 1) }.onFailure(::showError) } }.onFailure(::showError)
                    }
                }
            }.onFailure(::showError)
        }
    }

    private fun showDataModule(module: MobileModule) {
        content.removeAllViews()
        content.addView(sectionTitle(module.title))
        val search = field("Barkod okutun veya arama yazın", InputType.TYPE_CLASS_TEXT).apply {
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
        status("${module.title} yükleniyor…")
        content.addView(progress())
        val base = if (currentSearch.isNotBlank() && module.searchEndpoint != null) module.searchEndpoint.invoke(currentSearch, currentPage)
        else module.endpoint.orEmpty().replace("pageIndex=0", "pageIndex=$currentPage")
        api.get(base) { result ->
            if (currentModule.id != module.id) return@get
            while (content.childCount > 3) content.removeViewAt(3)
            result.onSuccess { root ->
                val rows = root.findArray()
                status("${rows.length()} kayıt • Sayfa ${currentPage + 1}")
                if (rows.length() == 0) content.addView(emptyState(if (currentSearch.isBlank()) "Kayıt bulunamadı." else "‘$currentSearch’ için sonuç yok."))
                for (index in 0 until rows.length()) {
                    val item = rows.optJSONObject(index) ?: continue
                    content.addView(jsonCard(item, module))
                }
                val pager = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, dp(12)) }
                pager.addView(secondaryButton("‹ Önceki") { if (currentPage > 0) { currentPage--; loadModuleRows(module, search) } }, LinearLayout.LayoutParams(0, dp(46), 1f))
                pager.addView(spaceHorizontal(8))
                pager.addView(primaryButton("Sonraki ›").apply { setOnClickListener { currentPage++; loadModuleRows(module, search) } }, LinearLayout.LayoutParams(0, dp(46), 1f))
                content.addView(pager)
            }.onFailure { showError(it); content.addView(emptyState(it.message ?: "Veri alınamadı.")) }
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
            .setPositiveButton("Etiket Yazdır") { _, _ ->
                val box = item.optStringAny("boxId", "fmnaCode", "orderId", "id")
                val tracking = item.optStringAny("inboundTracking", "inboundTrackingUsToMonterrey", "trackingNumber", "outboundTracking")
                if (box.isBlank()) toast("Bu kayıtta yazdırılacak Box ID bulunamadı.")
                else showQrPrintModal(box, 0.0, tracking)
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun ensurePrinterPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
        } else showPrinterScreen()
    }

    private fun showPrinterScreen(box: String = "", tracking: String = "", customer: String = "") {
        currentModule = MobileModules.printer
        titleView.text = "Zebra Yazıcı"
        content.removeAllViews()
        content.addView(sectionTitle("Bluetooth Zebra QLN420"))
        if (!printer.isAvailable()) { content.addView(emptyState("Bu Android cihazda Bluetooth bulunmuyor.")); return }
        if (!printer.isEnabled()) {
            content.addView(emptyState("Bluetooth kapalı."))
            content.addView(primaryButton("Bluetooth'u Aç").apply { setOnClickListener { enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } })
            return
        }
        val devices = runCatching { printer.pairedDevices() }.getOrElse { emptyList() }
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, devices.map { "${it.name} • ${it.address}" })
        }
        content.addView(label("Eşleştirilmiş cihaz")); content.addView(spinner, matchWrap(dp(52)))
        val connection = TextView(this).apply { text = if (printer.connectedAddress == null) "Bağlı değil" else "Bağlı: ${printer.connectedAddress}"; setTextColor(MUTED); setPadding(0, dp(8), 0, dp(8)) }
        content.addView(connection)
        val connectionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        connectionRow.addView(primaryButton("Bağlan").apply {
            setOnClickListener {
                val device = devices.getOrNull(spinner.selectedItemPosition)
                if (device == null) toast("Önce Android Bluetooth ayarlarından QLN420 ile eşleştirin.")
                else { isEnabled = false; printer.connect(device) { result -> isEnabled = true; result.onSuccess { connection.text = "Bağlı: ${device.name}"; status("Yazıcı bağlantısı kuruldu") }.onFailure { showError(it) } } }
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        connectionRow.addView(spaceHorizontal(8))
        connectionRow.addView(secondaryButton("Bağlantıyı Kes") { printer.disconnect(); connection.text = "Bağlı değil" }, LinearLayout.LayoutParams(0, dp(48), 1f))
        content.addView(connectionRow)
        content.addView(sectionTitle("Etiket Bilgileri"))
        val boxInput = field("Kutu / FMNA kodu", InputType.TYPE_CLASS_TEXT).apply { setText(box) }
        val trackingInput = field("Tracking numarası", InputType.TYPE_CLASS_TEXT).apply { setText(tracking) }
        val customerInput = field("Müşteri", InputType.TYPE_CLASS_TEXT).apply { setText(customer) }
        val copies = field("Kopya adedi", InputType.TYPE_CLASS_NUMBER).apply { setText("1") }
        listOf(boxInput, trackingInput, customerInput, copies).forEach { content.addView(it, matchWrap(dp(52))); content.addView(space(8)) }
        content.addView(primaryButton("Etiketi Yazdır").apply {
            setOnClickListener {
                val zpl = ZplLabelBuilder.warehouseLabel(boxInput.text.toString(), trackingInput.text.toString(), customerInput.text.toString(), copies.text.toString().toIntOrNull() ?: 1)
                isEnabled = false
                printer.print(zpl) { result -> isEnabled = true; result.onSuccess { status("Etiket QLN420'ye gönderildi"); toast("Yazdırma başarılı") }.onFailure { showError(it) } }
            }
        }, matchWrap(dp(54)))
        content.addView(space(8))
        content.addView(secondaryButton("Test Etiketi") {
            printer.print(ZplLabelBuilder.testLabel(devices.getOrNull(spinner.selectedItemPosition)?.name ?: "Zebra")) { it.onSuccess { toast("Test etiketi gönderildi") }.onFailure(::showError) }
        }, matchWrap(dp(50)))
        if (devices.isEmpty()) content.addView(emptyState("Eşleştirilmiş cihaz yok. QLN420'yi Android Bluetooth ayarlarından bir kez eşleştirin."))
    }

    private fun confirmLogout() = AlertDialog.Builder(this).setTitle("Çıkış yapılsın mı?").setMessage("Yerel oturum bilgisi silinecek.")
        .setPositiveButton("Çıkış") { _, _ -> printer.disconnect(); sessions.clear(); session = null; api.token = null; showLogin() }
        .setNegativeButton("Vazgeç", null).show()

    private fun showError(error: Throwable) {
        if (error is ApiException && error.status == 401) {
            sessions.clear(); session = null; api.token = null
            AlertDialog.Builder(this).setTitle("Oturum sona erdi").setMessage("Lütfen yeniden giriş yapın.").setPositiveButton("Tamam") { _, _ -> showLogin() }.show()
        } else { status("Hata: ${error.message ?: "İşlem tamamlanamadı"}"); toast(error.message ?: "İşlem tamamlanamadı") }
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
    private fun sectionTitle(textValue: String) = TextView(this).apply { text = textValue; textSize = 20f; setTextColor(TEXT); setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(8), 0, dp(10)) }
    private fun primaryButton(textValue: String) = Button(this).apply { text = textValue; isAllCaps = false; setTextColor(Color.WHITE); background = rounded(PRIMARY) }
    private fun secondaryButton(textValue: String, action: () -> Unit) = Button(this).apply { text = textValue; isAllCaps = false; setTextColor(PRIMARY); background = rounded(Color.WHITE, Color.rgb(180, 198, 220)); setOnClickListener { action() } }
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

    override fun onDestroy() { printer.disconnect(); super.onDestroy() }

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
