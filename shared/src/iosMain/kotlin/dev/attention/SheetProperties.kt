package dev.attention

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties

@OptIn(ExperimentalMaterial3Api::class)
internal actual fun sheetProperties(dark: Boolean, secure: Boolean) = ModalBottomSheetProperties()
