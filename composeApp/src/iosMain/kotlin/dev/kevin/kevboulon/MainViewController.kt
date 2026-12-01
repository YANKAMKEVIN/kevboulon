package dev.kevin.kevboulon

import androidx.compose.ui.window.ComposeUIViewController
import dev.kevin.kevboulon.di.appModules
import dev.kevin.kevboulon.presentation.AppConfig
import dev.kevin.kit.ui.IosHaptics
import dev.kevin.kit.ui.IosSounds
import dev.kevin.kit.ui.IosStore
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatform
import platform.Foundation.NSBundle
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIViewController

/**
 * Point d'entrée iOS, appelé par la coquille SwiftUI. L'argument de lancement `-rapide` coupe les
 * animations pour les parcours automatisés.
 */
@Suppress("FunctionNaming")
fun MainViewController(): UIViewController {
    startGame()
    return ComposeUIViewController { App() }
}

private fun startGame() {
    if (KoinPlatform.getKoinOrNull() != null) return
    val args = NSProcessInfo.processInfo.arguments.map { it.toString() }
    val version =
        NSBundle.mainBundle.infoDictionary
            ?.get("CFBundleShortVersionString")
            ?.toString()
            .orEmpty()
    val services = PlatformServices(IosStore(), IosHaptics(), IosSounds(), edgeSwipeBack = true)
    startKoin { modules(appModules(services, AppConfig(fast = "-rapide" in args, version = version))) }
}
