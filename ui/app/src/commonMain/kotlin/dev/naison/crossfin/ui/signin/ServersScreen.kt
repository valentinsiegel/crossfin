package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.AnFind
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.sign_connect_title
import dev.naison.crossfin.ui.resources.sign_enter_address
import dev.naison.crossfin.ui.resources.sign_search_again
import dev.naison.crossfin.ui.resources.sign_servers_found
import dev.naison.crossfin.ui.resources.sign_servers_looking
import dev.naison.crossfin.ui.resources.sign_servers_none
import org.jetbrains.compose.resources.stringResource

/**
 * First sign in screen (boards SignServer, SignServerNone). No Back button: Back leaves the app.
 * While a search runs, only "Looking for servers on your network…" shows, with no choice (board
 * SignServerSearch, HandNew12).
 */
@Composable
fun ServersScreen(
    state: ServersUiState,
    onServer: (Server) -> Unit,
    onEnterAddress: () -> Unit,
    onSearchAgain: () -> Unit,
    focus: FocusMemory = rememberFocusMemory(),
) {
    val none = state.servers.isEmpty() && state.searched
    val text =
        when {
            !state.searched -> stringResource(Res.string.sign_servers_looking)
            state.servers.isNotEmpty() -> stringResource(Res.string.sign_servers_found)
            none -> stringResource(Res.string.sign_servers_none)
            else -> null
        }
    // The search ends: at Normal the choices fade in and grow, one after the other (AnFindNorm).
    val arrival = rememberArrival(state.searched)
    val choice = { i: Int ->
        Modifier.arrive(
            arrival,
            AnFind.NORMAL_CHOICE_GAP * i,
            AnFind.NORMAL_CHOICE,
            AnFind.NORMAL_CHOICE_SCALE,
            minimal = 0,
        )
    }
    val phone = LocalPhone.current
    val servers =
        state.servers.mapIndexed { i, server ->
            TileSlot(server.id) {
                val modifier = choice(i).focusMemory(focus, server.id)
                if (phone) PhoneServer(server.name, server.address, { onServer(server) }, modifier)
                else
                    Tile(
                        TileContent.Item(icon = Icons.ServerTile),
                        server.name,
                        { onServer(server) },
                        modifier,
                        detail = server.address,
                    )
            }
        }
    val address =
        ActionSlot(
            ENTER_ADDRESS,
            Icons.Plus,
            stringResource(Res.string.sign_enter_address),
            onEnterAddress,
            choice(state.servers.size).focusMemory(focus, ENTER_ADDRESS),
        )
    val again =
        ActionSlot(
            SEARCH_AGAIN,
            Icons.SearchAgain,
            stringResource(Res.string.sign_search_again),
            onSearchAgain,
            choice(state.servers.size + 1).focusMemory(focus, SEARCH_AGAIN),
        )
    TileScreen(
        stringResource(Res.string.sign_connect_title),
        text,
        onBack = null,
        waiting = !state.searched,
        grid = false,
        tiles =
            when {
                !state.searched -> emptyList()
                none -> listOf(address, again)
                else -> servers + address
            },
    )
    var serverFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.servers, none, state.searched) {
        if (!state.searched) return@LaunchedEffect
        val target = focusTarget(focus.key, state.servers.map { it.id }, none, serverFocused)
        if (target == state.servers.firstOrNull()?.id) serverFocused = true
        focus.focus(target)
    }
}

/** An action of the server screen: a tile, or a button as wide as the screen on a phone. */
private fun ActionSlot(
    key: String,
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
) =
    TileSlot(key) {
        if (LocalPhone.current)
            Button(
                text,
                onClick,
                modifier.fillMaxWidth().height(48.tdp),
                size = ButtonSize.Form,
                grey = true,
            )
        else Tile(TileContent.Action(icon, 76), text, onClick, modifier)
    }

/**
 * Element of the server screen to focus: the one focused before while it is still on screen, else
 * the first server, else "Enter an address". Board SignServer: the first server found takes the
 * focus once, if it is still on "Enter an address" ([serverFocused]: that happened already).
 */
internal fun focusTarget(
    remembered: String,
    servers: List<String>,
    none: Boolean,
    serverFocused: Boolean,
): String {
    val first = servers.firstOrNull()
    val onScreen = servers + ENTER_ADDRESS + if (none) listOf(SEARCH_AGAIN) else emptyList()
    return when {
        first != null && !serverFocused && remembered == ENTER_ADDRESS -> first
        remembered in onScreen -> remembered
        else -> first ?: ENTER_ADDRESS
    }
}

internal const val ENTER_ADDRESS = "enter-address"
internal const val SEARCH_AGAIN = "search-again"
