package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import org.jetbrains.skia.EncodedImageFormat
import sk.ai.net.samples.kmp.mnist.demo.screens.HomeScreen
import sk.ai.net.samples.kmp.mnist.demo.screens.SettingsScreen
import sk.ai.net.samples.kmp.mnist.demo.screens.TrainingScreen
import sk.ai.net.samples.kmp.mnist.demo.training.MnistTrainingViewModel
import sk.ainet.clean.data.image.GrayScale28To28Image
import sk.ainet.ui.theme.SKaiNETTheme
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Draws every screen of the app without a window and without a display, wired as the real app is.
 * A screen that throws while it is composed fails here. The pictures are written to
 * `build/screens/`, so a change to a screen can be looked at.
 */
class ScreensRenderTest {

    @BeforeTest
    fun wire() = configureMnistDemo()

    private fun render(name: String, frames: Int = 3, content: @Composable () -> Unit): File {
        val file = File("build/screens/$name.png").apply { parentFile.mkdirs() }
        ImageComposeScene(width = 1000, height = 800, density = Density(1f)) { SKaiNETTheme { content() } }.use { scene ->
            var image = scene.render()
            repeat(frames) { frame ->
                // Lets effects that the first frame started, such as loading the model, finish.
                Thread.sleep(300)
                SwingUtilities.invokeAndWait { }
                image = scene.render((frame + 1) * 500_000_000L)
            }
            val pixels = org.jetbrains.skia.Bitmap.makeFromImage(image)
            val colors = buildSet { for (y in 0 until 800 step 40) for (x in 0 until 1000 step 40) add(pixels.getColor(x, y)) }
            assertTrue(colors.size > 1, "$name is one flat colour: nothing was drawn")
            file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        return file
    }

    @Test
    fun the_whole_app_starts_on_its_home_screen() {
        render("app") { App() }
    }

    @Test
    fun every_screen_draws() {
        render("home") { HomeScreen(onGetStarted = {}) }
        render("drawing", frames = 10) { DrawingScreen() }
        render("training") { TrainingScreen(MnistTrainingViewModel()) }
        render("settings") { SettingsScreen() }
    }

    /** The path the Draw screen takes: the two use cases, with the shipped weights of both models. */
    @Test
    fun the_drawing_view_model_loads_a_model_and_classifies() {
        val viewModel = DrawingScreenViewModel()
        viewModel.loadModel()
        val deadline = System.currentTimeMillis() + 30_000
        while (!viewModel.isModelLoaded && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            SwingUtilities.invokeAndWait { }
        }
        assertTrue(viewModel.isModelLoaded, "model not loaded: ${viewModel.classificationResult}")

        // A vertical stroke in the middle of the image.
        val one = GrayScale28To28Image().apply { for (y in 4..23) for (x in 13..14) setPixel(x, y, 1f) }
        viewModel.classify(one)
        while (viewModel.classificationResult == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            SwingUtilities.invokeAndWait { }
        }
        assertEquals("Predicted digit: 1", viewModel.classificationResult)
    }
}
