package xyz.daaren.cheesse.ui.components

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry

actual fun textClipEntry(text: String): ClipEntry = ClipEntry(ClipData.newPlainText("Cheesse", text))
