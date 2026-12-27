package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.initial
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_signed_in
import dev.naison.crossfin.ui.resources.sign_another_account
import dev.naison.crossfin.ui.resources.sign_in
import dev.naison.crossfin.ui.resources.sign_users_none
import dev.naison.crossfin.ui.resources.sign_users_text
import dev.naison.crossfin.ui.resources.sign_users_title
import org.jetbrains.compose.resources.stringResource

/**
 * "Who's watching?" (boards SignUsers, SignUsersNone). A user opens the password form, or a saved
 * account at once; "Another account" and "Sign in" open the username and password form. While the
 * list loads, only the title shows. Opened from the app (board SwB1), the user signed in has
 * "Signed in" under the name and the first focus.
 */
@Composable
fun UsersScreen(
    serverName: String,
    state: UsersUiState,
    onUser: (UserTile) -> Unit,
    onAnotherAccount: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    focus: FocusMemory = rememberFocusMemory(),
) {
    if (state is UsersUiState.Unreachable) return ServerError(onRetry, onBack)
    val users = (state as? UsersUiState.Loaded)?.users
    val text =
        when {
            users == null -> null
            users.isEmpty() -> stringResource(Res.string.sign_users_none, serverName)
            else -> stringResource(Res.string.sign_users_text, serverName)
        }
    TileScreen(stringResource(Res.string.sign_users_title), text, onBack) {
        if (users == null) return@TileScreen
        items(users, key = { it.user.id }) { tile ->
            val name = tile.user.name
            Tile(
                TileContent.Item(letter = initial(name)),
                name,
                { onUser(tile) },
                Modifier.focusMemory(focus, tile.user.id),
                status = if (tile.current) stringResource(Res.string.settings_signed_in) else null,
            )
        }
        item(key = ANOTHER_ACCOUNT) {
            val content =
                if (users.isEmpty()) TileContent.Action(Icons.Plus, 64, whiteWhenFocused = true)
                else TileContent.Action(Icons.Plus, 72)
            val name =
                stringResource(
                    if (users.isEmpty()) Res.string.sign_in else Res.string.sign_another_account,
                )
            Tile(content, name, onAnotherAccount, Modifier.focusMemory(focus, ANOTHER_ACCOUNT))
        }
    }
    LaunchedEffect(users) {
        if (users == null) return@LaunchedEffect
        // First the user focused last, else the first tile, which is the user signed in.
        if (!focus.focus()) focus.focus(users.firstOrNull()?.user?.id ?: ANOTHER_ACCOUNT)
    }
}

private const val ANOTHER_ACCOUNT = "another-account"
