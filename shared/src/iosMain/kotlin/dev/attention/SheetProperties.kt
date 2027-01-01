package dev.attention

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable

// The iPhone sheet provides a visible back arrow. Swiping down dismisses the whole sheet.
@Composable
internal actual fun SheetBack(back: () -> Unit) = Unit

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun sheetProperties(dark: Boolean, secure: Boolean) = ModalBottomSheetProperties()
