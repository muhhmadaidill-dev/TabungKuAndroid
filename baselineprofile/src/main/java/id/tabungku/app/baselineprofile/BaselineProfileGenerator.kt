package id.tabungku.app.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startupAndMainNavigation() = baselineProfileRule.collect(
        packageName = "id.tabungku.app",
        profileBlock = {
            uiAutomator {
                startApp("id.tabungku.app")
                device.wait(Until.hasObject(By.text("TabungKu")), 10_000)

                // Capture the main list's initial rendering and scrolling.
                device.swipe(500, 1_600, 500, 600, 12)
                device.swipe(500, 600, 500, 1_600, 12)

                // Exercise the primary destinations used in normal sessions.
                listOf("Target", "Riwayat", "Setelan", "Beranda").forEach { destination ->
                    val tab = device.wait(Until.findObject(By.text(destination)), 5_000)
                    tab?.click()
                    device.waitForIdle()
                    device.swipe(500, 1_600, 500, 700, 8)
                }
            }
        }
    )
}
