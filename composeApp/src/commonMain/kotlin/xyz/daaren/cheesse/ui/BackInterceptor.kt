package xyz.daaren.cheesse.ui

import cafe.adriel.voyager.core.screen.Screen

/** A screen that decides whether the back gesture of the system may leave it. */
interface BackInterceptor : Screen {
    /** Returns false if the screen has to stay open. */
    fun allowsBack(): Boolean
}
