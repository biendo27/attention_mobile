package dev.attention

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable

// The iPhone host owns system appearance. The back arrow returns to the parent sheet.
@Composable
internal actual fun SheetWindow(dark: Boolean, back: (() -> Unit)?) = Unit

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun sheetProperties(dark: Boolean, secure: Boolean) = ModalBottomSheetProperties()
