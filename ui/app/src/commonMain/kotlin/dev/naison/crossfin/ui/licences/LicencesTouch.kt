package dev.naison.crossfin.ui.licences

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.TouchTitleBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_licences
import dev.naison.crossfin.ui.resources.settings_licences_text
import org.jetbrains.compose.resources.stringResource

/**
 * The software and fonts the app is built with, on a phone or a tablet. No board: the top and the
 * panel of Settings (TbLSettings), the lines of board SetLic. A tap on a line opens its licence;
 * the list scrolls under a finger.
 */
@Composable
internal fun TouchLicences(
    projects: List<LicensedProject>,
    onOpen: (LicensedProject) -> Unit,
    onBack: () -> Unit,
) {
    TouchLicencePage(stringResource(Res.string.settings_licences), onBack) { side ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = side, end = side, bottom = 24.tdp),
            verticalArrangement = Arrangement.spacedBy(16.tdp),
        ) {
            BasicText(stringResource(Res.string.settings_licences_text), style = Type.LicenceLine)
            Column(Modifier.fillMaxWidth().clip(TouchCorners.Panel).background(Colors.TouchPanel)) {
                projects.forEachIndexed { i, project ->
                    SettingRow(
                        project.name,
                        null,
                        { onOpen(project) },
                        value = project.licence,
                        arrow = true,
                        divider = i < projects.lastIndex,
                    )
                }
            }
        }
    }
}

/**
 * The licence of [project] on a phone or a tablet. No board: the top of Settings (TbLSettings), the
 * text of board SetLicText in a panel. The text scrolls under a finger.
 */
@Composable
internal fun TouchLicence(project: LicensedProject, onBack: () -> Unit) {
    TouchLicencePage(project.name, onBack) { side ->
        Column(
            Modifier.fillMaxSize().padding(horizontal = side),
            verticalArrangement = Arrangement.spacedBy(16.tdp),
        ) {
            BasicText(project.licence, style = Type.LicenceLine, maxLines = 1)
            // Lazy: laying out the whole of a long licence at once holds up the screen change.
            LazyColumn(
                Modifier.fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 24.tdp)
                    .clip(TouchCorners.Panel)
                    .background(Colors.TouchPanel),
                contentPadding = PaddingValues(horizontal = 24.tdp, vertical = 20.tdp),
                verticalArrangement = Arrangement.spacedBy(PARAGRAPH_SPACE),
            ) {
                items(project.paragraphs) { BasicText(it, style = Type.LicenceText) }
            }
        }
    }
}

/** Back and the [title], then [content] 80 dp under the top, given the side margin. */
@Composable
private fun TouchLicencePage(
    title: String,
    onBack: () -> Unit,
    content: @Composable (side: Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        Column(Modifier.fillMaxSize()) {
            TouchTitleBar(title, portrait, onBack, Modifier.padding(bottom = 32.tdp))
            content(touchMargin(portrait))
        }
    }
}
