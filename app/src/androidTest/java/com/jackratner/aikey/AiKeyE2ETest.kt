package com.jackratner.aikey

import android.app.UiAutomation
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.accessibility.AccessibilityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val AI_KEY_ACTION = "com.motorola.action.CQA_TEST_SYSTEM_KEY"
private const val SETTINGS_PKG = "com.android.settings"
private const val TIMEOUT_MS = 10_000L

@RunWith(AndroidJUnit4::class)
class AiKeyE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        // otherwise UiAutomation suppresses the app's own accessibility service
        Configurator.getInstance().uiAutomationFlags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        device = UiDevice.getInstance(instrumentation)
        enableService()
        FoldState.entries.forEach { state -> (1..3).forEach { Prefs.setAction(context, state, it, null) } }
        Prefs.setWindowMs(context, 1_000)
        device.pressHome()
        device.waitForIdle()
    }

    @After
    fun tearDown() {
        device.pressHome()
    }

    @Test
    fun mainScreenRenders() {
        context.startActivity(
            context.packageManager.getLaunchIntentForPackage(context.packageName)!!
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        assertTrue(device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), TIMEOUT_MS))
    }

    @Test
    fun singleTapLaunchesMappedApp() {
        Prefs.setAction(context, FoldState.OPEN, 1, SETTINGS_PKG)
        pressAiKey(1)
        assertTrue(device.wait(Until.hasObject(By.pkg(SETTINGS_PKG).depth(0)), TIMEOUT_MS))
    }

    @Test
    fun doubleTapLaunchesItsOwnMapping() {
        Prefs.setAction(context, FoldState.OPEN, 1, SETTINGS_PKG)
        Prefs.setAction(context, FoldState.OPEN, 2, context.packageName)
        pressAiKey(2)
        assertTrue(device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), TIMEOUT_MS))
        assertFalse(device.hasObject(By.pkg(SETTINGS_PKG).depth(0)))
    }

    @Test
    fun unmappedGestureDoesNothing() {
        Prefs.setAction(context, FoldState.OPEN, 1, SETTINGS_PKG)
        pressAiKey(3)
        assertFalse(device.wait(Until.hasObject(By.pkg(SETTINGS_PKG).depth(0)), 3_000))
    }

    private fun pressAiKey(times: Int) {
        repeat(times) {
            context.sendBroadcast(Intent(AI_KEY_ACTION))
            Thread.sleep(100)
        }
    }

    private fun enableService() {
        val component = ComponentName(context, AiKeyAccessibilityService::class.java)
        val id = component.flattenToString()
        shell("settings put secure enabled_accessibility_services $id")
        shell("settings put secure accessibility_enabled 1")
        val manager = context.getSystemService(AccessibilityManager::class.java)
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (manager.getEnabledAccessibilityServiceList(-1).none { ComponentName.unflattenFromString(it.id) == component }) {
            check(System.currentTimeMillis() < deadline) {
                "accessibility service $id never enabled; enabled: " +
                    manager.getEnabledAccessibilityServiceList(-1).map { it.id } +
                    ", setting: " + shell("settings get secure enabled_accessibility_services").trim()
            }
            Thread.sleep(200)
        }
        // let onServiceConnected register the AI key receiver
        Thread.sleep(1_000)
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
                .executeShellCommand(command)
        ).use { it.bufferedReader().readText() }
}
