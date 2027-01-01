package xyz.daaren.cheesse.data.settings

import java.io.File

/** Where programs keep the settings of a user on the operating system [osName]. */
fun settingsDirectory(
    osName: String,
    home: String,
    environment: (String) -> String?,
): File =
    when {
        osName.startsWith("Windows") -> File(environment("APPDATA") ?: "$home/AppData/Roaming", "Cheesse")
        osName.startsWith("Mac") -> File(home, "Library/Application Support/Cheesse")
        else -> File(environment("XDG_CONFIG_HOME")?.ifBlank { null } ?: "$home/.config", "cheesse")
    }
