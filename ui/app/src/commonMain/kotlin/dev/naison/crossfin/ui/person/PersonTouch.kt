package dev.naison.crossfin.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchHeaderTop
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.person_born
import org.jetbrains.compose.resources.stringResource

/**
 * Cast detail on a phone or a tablet (boards TbLPerson, TbPPerson): the photo, the name, the birth
 * line and the biography on 8 lines at most, then the rows of films, TV shows and episodes; the
 * page scrolls and each row scrolls sideways. While the page loads, the name and the photo the
 * opener knows show at their places.
 */
@Composable
internal fun TouchPerson(state: PersonUiState, arrival: Arrival, actions: PersonActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val margin = touchMargin(portrait)
        val person = state.person
        val loading = remember { arrayOf<PersonUiState?>(null) }
        if (person == null) loading[0] = state
        Loadable(
            arrival,
            person != null,
            Modifier.fillMaxSize(),
            placeholder = {
                Box(Modifier.padding(top = touchHeaderTop(portrait))) {
                    Header(loading[0]?.name, loading[0]?.image, margin, known = false) {
                        Placeholder(280.tdp, 12.tdp, Modifier.padding(top = 14.tdp))
                        listOf(600, 560, 600, 340).forEachIndexed { i, width ->
                            Placeholder(
                                width.tdp,
                                12.tdp,
                                Modifier.padding(top = if (i == 0) 24.tdp else 12.tdp),
                            )
                        }
                    }
                }
            },
        ) {
            if (person != null) Loaded(person, portrait, margin, arrival, actions)
        }
        TopBar(onBack = actions::back)
    }
}

@Composable
private fun Loaded(
    person: PersonDetail,
    portrait: Boolean,
    margin: Dp,
    arrival: Arrival,
    actions: PersonActions,
) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = touchHeaderTop(portrait), bottom = 24.tdp),
    ) {
        Header(person.name, person.image, margin, known = true) {
            val facts =
                listOfNotNull(
                        person.born?.let { stringResource(Res.string.person_born, dateText(it)) },
                        person.birthPlace,
                    )
                    .joinToString(" · ")
            if (facts.isNotEmpty())
                BasicText(
                    facts,
                    Modifier.padding(top = 6.tdp).arrive(arrival),
                    style = Type.DetailMeta.copy(fontSize = 16.tsp, lineHeight = 24.tsp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            if (person.overview != null)
                BasicText(
                    person.overview,
                    Modifier.padding(top = 16.tdp).arrive(arrival),
                    style = Type.DetailSummary.copy(lineHeight = 24.tsp),
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        Column(
            Modifier.padding(top = 32.tdp),
            verticalArrangement = Arrangement.spacedBy(28.tdp),
        ) {
            val focus = rememberFocusMemory()
            person.rows.forEach { (kind, credits) ->
                CreditRow(kind, credits, Modifier, arrival, actions, focus)
            }
        }
    }
}

/**
 * The photo of 200 × 300 dp, then the name (40 dp, two lines at most) and [texts] under it, 640 dp
 * wide at most. Without a [name] or, while the page loads ([known] false), without an [image]: a
 * grey block.
 */
@Composable
private fun Header(
    name: String?,
    image: String?,
    margin: Dp,
    known: Boolean,
    texts: @Composable () -> Unit,
) {
    Row(
        Modifier.padding(horizontal = margin),
        horizontalArrangement = Arrangement.spacedBy(32.tdp),
    ) {
        if (image != null || known)
            ItemImage(
                image,
                ImageKind.Person,
                Modifier.size(200.tdp, 300.tdp),
                iconSize = 70.tdp,
                shape = TouchCorners.Card,
            )
        else Box(Modifier.size(200.tdp, 300.tdp).placeholderFill(TouchCorners.Card))
        val label = stringResource(Res.string.loading)
        Column(
            Modifier.weight(1f, fill = false)
                .widthIn(max = 640.tdp)
                .then(if (known) Modifier else Modifier.semantics { contentDescription = label }),
        ) {
            if (name != null)
                BasicText(
                    name,
                    style = Type.DetailTitle.copy(fontSize = 40.tsp, lineHeight = 48.tsp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            else Placeholder(350.tdp, 38.tdp, Modifier.padding(top = 5.tdp))
            texts()
        }
    }
}
