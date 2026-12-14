package de.aze.obd.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import de.aze.obd.app.ui.AzeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Erzeugt Bilder aller Bildschirme im Demo-Modus (läuft auf GitHub Actions).
 * Die Bilder landen auf dem Branch „screenshots“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun pump(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            Thread.sleep(50)
            ShadowLooper.idleMainLooper()
        }
        compose.waitForIdle()
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/screenshots/$name.png")

    private fun runAll(prefix: String) {
        val vm = AppViewModel(RuntimeEnvironment.getApplication())
        compose.setContent { AzeTheme { AppRoot(vm) } }
        pump(300)
        shot("${prefix}00_verbinden")

        vm.connectDemo()
        pump(6000)
        shot("${prefix}01_uebersicht")

        vm.readFaults()
        pump(1500)
        vm.runMisfireCheck()
        pump(1500)
        shot("${prefix}02_uebersicht_nach_schnelltest")

        vm.screen = Screen.LIVE
        pump(2500)
        shot("${prefix}03_live")

        vm.gaugeMode = true
        pump(1000)
        shot("${prefix}04_live_rundinstrumente")
        vm.gaugeMode = false

        vm.screen = Screen.FAULTS
        pump(800)
        shot("${prefix}05_fehler")

        vm.screen = Screen.ANALYSIS
        pump(800)
        shot("${prefix}06_analyse")

        vm.screen = Screen.MORE
        pump(800)
        shot("${prefix}07_mehr")
        vm.disconnect()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
    fun handy() = runAll("handy_")

    /** Ganze Übersichtsseite auf einem Bild (sehr hohes Display). */
    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1900dp-xxhdpi")
    fun uebersichtKomplett() {
        val vm = AppViewModel(RuntimeEnvironment.getApplication())
        compose.setContent { AzeTheme { AppRoot(vm) } }
        vm.connectDemo()
        pump(5000)
        vm.readFaults()
        pump(1500)
        vm.runMisfireCheck()
        pump(1500)
        shot("lang_uebersicht")
        vm.screen = Screen.FAULTS
        pump(800)
        shot("lang_fehler")
        vm.disconnect()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tablet() = runAll("tablet_")
}
