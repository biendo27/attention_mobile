package dev.attention

import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat

@Composable
internal actual fun SheetWindow(dark: Boolean, back: (() -> Unit)?) {
    if (back != null) BackHandler(onBack = back)
    // The Material dialog reads its system bar appearance once on creation.
    // Settings can switch themes without closing that dialog.
    val view = LocalView.current
    LaunchedEffect(view, dark) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun sheetProperties(dark: Boolean, secure: Boolean) = ModalBottomSheetProperties(
    isAppearanceLightStatusBars = !dark,
    isAppearanceLightNavigationBars = !dark,
    securePolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff,
)
