package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sk.ai.net.samples.kmp.mnist.demo.navigation.NavigationHost
import sk.ai.net.samples.kmp.mnist.demo.navigation.NavigationState
import sk.ai.net.samples.kmp.mnist.demo.navigation.Screen
import sk.ai.net.samples.kmp.mnist.demo.navigation.rememberNavigationState
import sk.ai.net.samples.kmp.mnist.demo.screens.HomeScreen
import sk.ai.net.samples.kmp.mnist.demo.screens.SettingsScreen
import sk.ai.net.samples.kmp.mnist.demo.screens.TrainingScreen
import sk.ai.net.samples.kmp.mnist.demo.training.MnistTrainingViewModel
import sk.ai.net.samples.kmp.mnist.demo.ui.ResponsiveLayout
import sk.ai.net.samples.kmp.mnist.demo.ui.WindowSizeClass
import sk.ai.net.samples.kmp.mnist.demo.ui.isLandscape
import sk.ainet.ui.theme.SKaiNETTheme

/** The tabs of the app, in the order they are shown. */
private val TABS = listOf(
    Screen.HOME to "Home",
    Screen.DRAWING to "Draw",
    Screen.TRAINING to "Train",
    Screen.SETTINGS to "Settings",
)

/**
 * The app: four screens behind a navigation rail on wide windows and a bottom bar on narrow ones.
 * The platform calls [configureMnistDemo] once before it shows this.
 */
@Composable
fun App() {
    SKaiNETTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            val navigation = rememberNavigationState()
            // One training view model for the whole app, so a run survives a change of tab.
            val trainingViewModel = remember { MnistTrainingViewModel() }

            ResponsiveLayout { windowSizeClass, orientation ->
                if (orientation.isLandscape() && windowSizeClass != WindowSizeClass.COMPACT) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                            ) {
                                TABS.forEach { (screen, label) ->
                                    val selected = navigation.currentScreen == screen
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigation.currentScreen = screen },
                                        label = { TabLabel(label, selected) },
                                        icon = { },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Screens(navigation, trainingViewModel)
                        }
                    }
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                TABS.forEach { (screen, label) ->
                                    val selected = navigation.currentScreen == screen
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigation.currentScreen = screen },
                                        icon = { },
                                        label = { TabLabel(label, selected) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                    )
                                }
                            }
                        }
                    ) { paddingValues ->
                        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                            Screens(navigation, trainingViewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabLabel(label: String, selected: Boolean) {
    Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
}

@Composable
private fun Screens(navigation: NavigationState, trainingViewModel: MnistTrainingViewModel) {
    NavigationHost(
        navigationState = navigation,
        homeScreen = { HomeScreen(onGetStarted = { navigation.currentScreen = Screen.DRAWING }) },
        drawingScreen = { DrawingScreen() },
        trainingScreen = { TrainingScreen(trainingViewModel) },
        settingsScreen = { SettingsScreen() },
    )
}
