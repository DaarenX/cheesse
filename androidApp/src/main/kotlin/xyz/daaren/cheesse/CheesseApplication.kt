package xyz.daaren.cheesse

import android.app.Application

class CheesseApplication : Application() {
    /** Survives the activity, which Android recreates when the device is rotated. */
    val dependencies by lazy { androidDependencies(this) }
}
