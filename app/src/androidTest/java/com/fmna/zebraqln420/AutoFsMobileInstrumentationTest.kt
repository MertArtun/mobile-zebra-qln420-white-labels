@file:Suppress("DEPRECATION")

package com.fmna.zebraqln420

import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.test.InstrumentationTestCase
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.ScrollView
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModelProvider
import org.json.JSONObject
import java.io.File

/** Fake session/results only: these tests never call create, photo upload, label download or print. */
class AutoFsMobileInstrumentationTest : InstrumentationTestCase() {
    private lateinit var activity: MainActivity
    private val token = "local-instrumentation-fixture-not-a-real-token"

    override fun setUp() {
        super.setUp()
        val context = instrumentation.targetContext
        check(context.packageName.endsWith(".autofstest")) { "Run with -PautoFsTest=true; never use the installed production app." }
        context.getSharedPreferences("fmna_preferences", 0).edit().clear().putString("language", "en").commit()
        SessionStore(context).save(UserSession(token, "fixture@example.invalid", "Local Test", "admin", "2099-01-01T00:00:00Z"))
        activity = instrumentation.startActivitySync(Intent().setClassName(context.packageName, MainActivity::class.java.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        instrumentation.waitForIdleSync()
    }

    override fun tearDown() {
        if (::activity.isInitialized) onMain { activity.finish() }
        instrumentation.waitForIdleSync()
        SessionStore(instrumentation.targetContext).clear()
        super.tearDown()
    }

    fun testAddPackageOpensAutoFsAndHidesLegacyMenuEntry() {
        onMain {
            assertEquals(MobileModules.autoFsPackage, field(activity, "currentModule"))
            assertEquals("Add Package", (field(activity, "titleView") as TextView).text.toString())
            assertNotNull(field(activity, "autoFsOrderField"))
            assertTrue(texts(activity.window.decorView).any { it.contains("READ AI") })
            assertTrue(texts(activity.window.decorView).any { it.contains("Read photo again") })
            @Suppress("UNCHECKED_CAST")
            val visible = MainActivity::class.java.getDeclaredMethod("visibleModules")
                .apply { isAccessible = true }.invoke(activity) as List<MobileModule>
            assertFalse(visible.contains(MobileModules.addPackage))
            assertEquals(listOf(MobileModules.autoFsPackage, MobileModules.laredoInventory, MobileModules.printer), visible)
            assertFalse(texts(activity.window.decorView).any { it.contains("Oto FS") })
        }
        capture("add-package.png")
        captureForm("add-package-full.png")
        val expectedFields = listOf("FS884516", "12", "23", "34", "5", "Draft notes")
        onMain {
            val oldDraft = android.os.Bundle().apply {
                putStringArrayList("fields", ArrayList(listOf("OLD-TRACKING") + expectedFields))
            }
            MainActivity::class.java.getDeclaredMethod("restoreIntakeForm", android.os.Bundle::class.java)
                .apply { isAccessible = true }.invoke(activity, oldDraft)
            assertEquals(expectedFields, formInputs().map { it.text.toString() })
        }
        recreateActivity()
        onMain {
            assertEquals(MobileModules.autoFsPackage, field(activity, "currentModule"))
            assertNotNull(field(activity, "autoFsOrderField"))
            assertEquals("Add Package", (field(activity, "titleView") as TextView).text.toString())
            assertEquals(expectedFields, formInputs().map { it.text.toString() })
        }
    }

    fun testDepotChoiceSurvivesResetReceiptAndFreshLaunch() {
        onMain { assertSelectedDepot(null) }
        listOf("A", "L", "R").forEach { code ->
            onMain {
                depotView(code).performClick()
                assertSelectedDepot(code)
                (field(activity, "intakeResetButton") as View).performClick()
                assertSelectedDepot(code)
                if (code == "L") {
                    seedReceipt(model())
                    receiptDialog().dismiss()
                    assertSelectedDepot(code)
                }
            }
            relaunchActivity()
            onMain {
                assertSelectedDepot(code)
                assertEquals(View.VISIBLE, saveButton().visibility)
            }
            if (code == "L") captureForm("add-package-depot-l.png")
        }
        onMain {
            depotView("W").performClick()
            assertTrue((field(activity, "warehouseIntakeDialog") as Dialog).isShowing)
            (field(activity, "warehouseIntakeDialog") as Dialog).dismiss()
        }
        relaunchActivity()
        onMain {
            assertSelectedDepot("W")
            assertEquals(View.GONE, saveButton().visibility)
            assertNull(field(activity, "warehouseIntakeDialog"))
            depotView("A").performClick()
            assertSelectedDepot("A")
            assertEquals(View.VISIBLE, saveButton().visibility)
        }
        relaunchActivity()
        onMain { assertSelectedDepot("A") }
    }

    private fun depotView(code: String): View = (field(activity, "content") as View).findViewWithTag(code)
    private fun assertSelectedDepot(expected: String?) {
        listOf("A", "L", "R", "W").forEach { code -> assertEquals(code == expected, depotView(code).isSelected) }
    }
    private fun relaunchActivity() {
        onMain { activity.finish() }
        instrumentation.waitForIdleSync()
        activity = instrumentation.startActivitySync(Intent().setClassName(instrumentation.targetContext.packageName, MainActivity::class.java.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        instrumentation.waitForIdleSync()
    }

    private fun formInputs(): List<EditText> {
        fun inputs(view: View): List<EditText> =
            if (view is EditText) listOf(view)
            else if (view is ViewGroup) (0 until view.childCount).flatMap { inputs(view.getChildAt(it)) }
            else emptyList()
        return inputs(field(activity, "content") as View)
    }

    fun testAutoFsSaveButtonSpinsThroughLabelCheckAndUnlocksAfterReceipt() {
        onMain {
            openAutoFs()
            val vm = model()
            val guard = field(vm, "saveGuard") as AutoFsSaveGuard
            assertTrue(guard.begin())
            mutable(vm).value = AutoFsIntakeState(savePhase = "saving")
            assertSaveButton(loading = true, enabled = false)
            repeat(100) {
                saveButton().performClick()
                assertFalse(vm.save(JSONObject(), token))
            }
            scrollToSave()
        }
        capture("auto-fs-save-loading.png")
        recreateActivity()
        onMain {
            val vm = model()
            val guard = field(vm, "saveGuard") as AutoFsSaveGuard
            assertSaveButton(loading = true, enabled = false)
            guard.created()
            mutable(vm).value = vm.state.value!!.copy(savePhase = "checking_label")
            assertSaveButton(loading = true, enabled = false)
            assertEquals("Checking label…", saveButton().text.toString())
            guard.complete()
            mutable(vm).value = vm.state.value!!.copy(savePhase = "completed")
            assertSaveButton(loading = false, enabled = false)
            vm.consumeSaveResult()
            assertSaveButton(loading = false, enabled = true)
        }
    }

    private fun saveButton() = field(activity, "intakeSaveButton") as LoadingButton
    private fun assertSaveButton(loading: Boolean, enabled: Boolean) {
        assertEquals(enabled, saveButton().isEnabled)
        assertEquals(loading, saveButton().compoundDrawablesRelative[0] != null)
        assertEquals(loading, (field(saveButton(), "animation") as android.animation.ValueAnimator).isStarted)
        assertEquals(enabled, (field(activity, "intakeResetButton") as View).isEnabled)
    }
    private fun scrollToSave() {
        var parent = saveButton().parent
        while (parent != null) {
            if (parent is ScrollView) { parent.scrollTo(0, parent.getChildAt(0).height); return }
            parent = parent.parent
        }
    }
    private fun recreateActivity() {
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        onMain { activity.recreate() }
        val recreated = instrumentation.waitForMonitorWithTimeout(monitor, 15_000) as? MainActivity
        instrumentation.removeMonitor(monitor)
        assertNotNull("Activity must recreate", recreated)
        activity = recreated!!
        instrumentation.waitForIdleSync()
    }

    fun testVerifiedAutofillManualDeletionAndStaleResultsThroughActualForm() {
        onMain {
            openAutoFs()
            val vm = model()
            val policy = field(vm, "policy") as AutoFsOrderPolicy
            val input = field(activity, "autoFsOrderField") as EditText
            val original = policy.changePhoto()
            completeRead(vm, policy, original, detected())
            assertEquals("FS884516", input.text.toString())
            assertTrue(vm.state.value!!.applied)

            val second = policy.changePhoto()
            input.setText("FS999999")
            input.setText("")
            completeRead(vm, policy, second, detected())
            assertEquals("", input.text.toString())
            assertEquals("manual", vm.state.value!!.blockedReason)

            val stale = policy.changePhoto()
            val fresh = policy.changePhoto()
            assertFalse(completeRead(vm, policy, stale, detected("FS999999")))
            assertEquals("", input.text.toString())
            assertTrue(completeRead(vm, policy, fresh, detected()))
            assertEquals("FS884516", input.text.toString())
        }
    }

    fun testSavedQrReceiptSurvivesRecreationAndClearsOnlyWhenClosed() {
        lateinit var originalModel: AutoFsIntakeViewModel
        onMain {
            openAutoFs()
            originalModel = model()
            seedReceipt(originalModel)
            assertEquals("completed", originalModel.state.value!!.savePhase)
            assertTrue(receiptDialog().isShowing)
            assertTrue(texts(receiptDialog().window!!.decorView).contains("991234"))
            assertTrue(originalModel.claimPreviewOpened())
            assertFalse(originalModel.claimPreviewOpened())
        }
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        onMain { activity.recreate() }
        val recreated = instrumentation.waitForMonitorWithTimeout(monitor, 15_000) as? MainActivity
        instrumentation.removeMonitor(monitor)
        assertNotNull("Activity must recreate", recreated)
        activity = recreated!!
        instrumentation.waitForIdleSync()
        capture("auto-fs-saved-qr-after-rotation.png")
        onMain {
            assertSame(originalModel, model())
            assertEquals("completed", model().state.value!!.savePhase)
            assertEquals("991234", model().state.value!!.receipt!!.boxId)
            assertTrue(receiptDialog().isShowing)
            assertTrue(texts(receiptDialog().window!!.decorView).contains("991234"))
            assertFalse("Same receipt must not increment preview-opened twice", model().claimPreviewOpened())
            receiptDialog().dismiss()
        }
        instrumentation.waitForIdleSync()
        onMain {
            assertEquals("idle", model().state.value!!.savePhase)
            assertNull(model().state.value!!.receipt)
            assertFalse(model().claimPreviewOpened())
            assertEquals("", (field(activity, "autoFsOrderField") as EditText).text.toString())
            seedReceipt(model())
            assertTrue("A new receipt gets a new opened claim", model().claimPreviewOpened())
            receiptDialog().dismiss()
        }
    }

    private fun seedReceipt(vm: AutoFsIntakeViewModel) {
        val guard = field(vm, "saveGuard") as AutoFsSaveGuard
        assertTrue(guard.begin()); guard.created(); guard.complete()
        val payload = JSONObject().put("sideA", 1).put("sideB", 2).put("sideC", 3)
            .put("dimensionsType", "Kg").put("inboundTracking", "LOCAL-TEST-ONLY")
        val receipt = AutoFsSaveReceipt(payload, "991234", AutoFsIdentity(17, 991234, "FS884516"), null, "Local fixture: QR fallback")
        mutable(vm).value = AutoFsIntakeState(orderId = "FS884516", savePhase = "completed", receipt = receipt)
    }

    private fun completeRead(vm: AutoFsIntakeViewModel, policy: AutoFsOrderPolicy,
        operation: AutoFsOrderPolicy.Operation, result: AutoFsPhotoResult): Boolean {
        if (!policy.accept(operation, result, false)) return false
        mutable(vm).value = vm.state.value!!.copy(orderId = policy.orderId, photoPhase = "ready", photoResult = result,
            applied = policy.applied, blockedReason = policy.blockedReason)
        return true
    }

    private fun detected(code: String = "FS884516") = AutoFsPhotoResult("detected", listOf(code),
        AutoFsVerification(true, "matched", "YIGITCAN", "Yiğitcan Test"))
    private fun model() = ViewModelProvider(activity)[AutoFsIntakeViewModel::class.java]
    private fun receiptDialog() = field(activity, "autoFsResultDialog") as Dialog
    @Suppress("UNCHECKED_CAST")
    private fun mutable(vm: AutoFsIntakeViewModel) = field(vm, "mutable") as MutableLiveData<AutoFsIntakeState>
    private fun openAutoFs() = open(MobileModules.autoFsPackage)
    private fun open(module: MobileModule) {
        MainActivity::class.java.getDeclaredMethod("openModule", MobileModule::class.java).apply { isAccessible = true }.invoke(activity, module)
    }
    private fun field(instance: Any, name: String): Any? = instance.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(instance)
    private fun texts(view: View): List<String> = buildList {
        if (view is TextView) add(view.text.toString())
        if (view is ViewGroup) repeat(view.childCount) { addAll(texts(view.getChildAt(it))) }
    }
    private fun onMain(action: () -> Unit) {
        var failure: Throwable? = null
        instrumentation.runOnMainSync { try { action() } catch (error: Throwable) { failure = error } }
        failure?.let { throw it }
    }
    private fun captureForm(name: String) {
        instrumentation.waitForIdleSync()
        onMain {
            val form = field(activity, "content") as View
            val bitmap = Bitmap.createBitmap(form.width, form.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.rgb(248, 250, 252))
                form.draw(canvas)
                val directory = instrumentation.targetContext.getExternalFilesDir("test-evidence")!!
                directory.mkdirs()
                File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally { bitmap.recycle() }
        }
    }

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        if (name.endsWith("save-loading.png")) {
            onMain { scrollToSave() }
            // Let the navigation warning toast leave the Save button visible in evidence.
            Thread.sleep(2500)
            instrumentation.waitForIdleSync()
        }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        try {
            val directory = instrumentation.targetContext.getExternalFilesDir("test-evidence")!!
            directory.mkdirs()
            File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally { bitmap.recycle() }
    }
}
