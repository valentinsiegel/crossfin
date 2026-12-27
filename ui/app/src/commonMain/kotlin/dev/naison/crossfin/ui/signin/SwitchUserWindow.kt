package dev.naison.crossfin.ui.signin

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.MenuDivider
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.Window
import dev.naison.crossfin.ui.design.WindowHeading
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.sign_another_account
import dev.naison.crossfin.ui.resources.switch_user
import dev.naison.crossfin.ui.resources.switch_user_text
import org.jetbrains.compose.resources.stringResource

/**
 * "Switch user" on a phone or a tablet (boards SwTbL2, SwTbP2, SwC2): the [users] of the server,
 * with a check on the one signed in, then "Another account". The TV has [UsersScreen] instead.
 */
@Composable
fun SwitchUserWindow(
    serverName: String,
    users: List<UserTile>,
    onUser: (UserTile) -> Unit,
    onAnotherAccount: () -> Unit,
) =
    Window(WIDTH) {
        WindowHeading(
            stringResource(Res.string.switch_user),
            stringResource(Res.string.switch_user_text, serverName),
        )
        users.forEach { tile ->
            MenuRow(
                tile.user.name,
                { onUser(tile) },
                icon = Icons.Check.takeIf { tile.current },
                selected = tile.current,
                semibold = tile.current,
            )
        }
        MenuDivider()
        MenuRow(
            stringResource(Res.string.sign_another_account),
            onAnotherAccount,
            icon = Icons.Plus,
        )
    }

/** 456 dp, in board px of the TV. */
private const val WIDTH = 684
