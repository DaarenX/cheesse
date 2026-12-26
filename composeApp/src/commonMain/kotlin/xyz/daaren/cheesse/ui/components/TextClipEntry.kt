package xyz.daaren.cheesse.ui.components

import androidx.compose.ui.platform.ClipEntry

/** What the clipboard needs to hold plain [text], which is different on every platform. */
expect fun textClipEntry(text: String): ClipEntry
