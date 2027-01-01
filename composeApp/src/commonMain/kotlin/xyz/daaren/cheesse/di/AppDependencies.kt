package xyz.daaren.cheesse.di

import org.kodein.di.DI
import org.kodein.di.bindFactory
import org.kodein.di.bindProvider
import org.kodein.di.bindSingleton
import org.kodein.di.direct
import org.kodein.di.instance
import xyz.daaren.cheesse.data.ChessServerService
import xyz.daaren.cheesse.data.ChessServerServiceImpl
import xyz.daaren.cheesse.data.GameSession
import xyz.daaren.cheesse.data.LobbyLinks
import xyz.daaren.cheesse.data.settings.InMemorySettingsRepository
import xyz.daaren.cheesse.data.settings.SettingsRepository
import xyz.daaren.cheesse.domain.chess.ChessEngineAdapter
import xyz.daaren.cheesse.domain.chess.DefaultChessEngineAdapter
import xyz.daaren.cheesse.ui.game.GameScreenModel
import xyz.daaren.cheesse.ui.game.GameScreenModelApi
import xyz.daaren.cheesse.ui.menu.HomeScreenModel
import xyz.daaren.cheesse.ui.menu.HomeScreenModelApi
import xyz.daaren.cheesse.ui.settings.SettingsViewModel
import xyz.daaren.cheesse.ui.settings.SettingsViewModelApi

/** Everything that lives as long as the process, so every platform creates exactly one. The default is for previews and tests. */
class AppDependencies(
    createSettings: () -> SettingsRepository = { InMemorySettingsRepository() },
) {
    val di =
        DI {
            bindSingleton<ChessEngineAdapter> { DefaultChessEngineAdapter() }
            bindSingleton<SettingsRepository> { createSettings() }
            bindSingleton<ChessServerService> { ChessServerServiceImpl(settings = instance()) }
            bindSingleton<LobbyLinks> { LobbyLinks() }
            bindFactory<GameSession, GameScreenModelApi> { session ->
                GameScreenModel(session, chessEngineAdapter = instance())
            }
            bindProvider<HomeScreenModelApi> { HomeScreenModel(chessServerService = instance()) }
            bindProvider<SettingsViewModelApi> { SettingsViewModel(chessServerService = instance()) }
        }

    /** Joins the lobby as soon as the player is in the menu. */
    fun openLobbyLink(link: String) = di.direct.instance<LobbyLinks>().open(link)
}
