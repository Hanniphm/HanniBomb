package dev.hannibomb.app.ui.games

import androidx.compose.runtime.Composable
import dev.hannibomb.app.viewmodel.UiViewModel
import dev.hannibomb.shared.model.GameProfile

@Composable
fun GamesPane(
    viewModel: UiViewModel,
    onEditGame: (GameProfile) -> Unit,
) {
    GamesScreen(
        viewModel = viewModel,
        onEditGame = onEditGame,
    )
}
