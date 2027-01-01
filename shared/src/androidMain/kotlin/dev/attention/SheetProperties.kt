package dev.attention

import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
internal actual fun SheetBack(back: () -> Unit) {
    BackHandler(onBack = back)
}

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun sheetProperties(dark: Boolean, secure: Boolean) = ModalBottomSheetProperties(
    isAppearanceLightStatusBars = !dark,
    isAppearanceLightNavigationBars = !dark,
    securePolicy = if (secure) SecureFlagPolicy.SecureOn else SecureFlagPolicy.SecureOff,
)
