package dev.naison.crossfin.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.statusBar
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
 * opener knows show at their places. On a phone (PhPerson2) the photo and the name are centred, one
 * under the other, and the biography has 3 lines.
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
                val phone = LocalPhone.current
                Box(Modifier.padding(top = headerTop(portrait))) {
                    Header(loading[0]?.name, loading[0]?.image, margin, known = false) {
                        Placeholder(280.tdp, 12.tdp, Modifier.padding(top = 14.tdp))
                        (if (phone) listOf(320, 300, 180) else listOf(600, 560, 600, 340))
                            .forEachIndexed { i, width ->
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
    val phone = LocalPhone.current
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = headerTop(portrait), bottom = 24.tdp),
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
                    Modifier.padding(top = if (phone) 4.tdp else 6.tdp).arrive(arrival),
                    style =
                        if (phone) Type.DetailMeta.sized(13, 18).copy(textAlign = TextAlign.Center)
                        else Type.DetailMeta.sized(16, 24),
                    maxLines = if (phone) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            if (person.overview != null)
                BasicText(
                    person.overview,
                    Modifier.padding(top = 16.tdp)
                        .then(if (phone) Modifier.fillMaxWidth() else Modifier)
                        .arrive(arrival),
                    style =
                        if (phone) Type.DetailSummary.sized(14, 20)
                        else Type.DetailSummary.copy(lineHeight = 24.tsp),
                    maxLines = if (phone) 3 else 8,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        Column(
            Modifier.padding(top = if (phone) 24.tdp else 32.tdp),
            verticalArrangement = Arrangement.spacedBy(if (phone) 22.tdp else 28.tdp),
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
    if (LocalPhone.current) return PhoneHeader(name, image, margin, known, texts)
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

/** The header of a phone: a photo of 144 × 216 dp, the name and [texts], centred (PhPerson2). */
@Composable
private fun PhoneHeader(
    name: String?,
    image: String?,
    margin: Dp,
    known: Boolean,
    texts: @Composable () -> Unit,
) {
    val label = stringResource(Res.string.loading)
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = margin)
            .then(if (known) Modifier else Modifier.semantics { contentDescription = label }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val photo = Modifier.size(144.tdp, 216.tdp)
        if (image != null || known)
            ItemImage(
                image,
                ImageKind.Person,
                photo,
                iconSize = 50.tdp,
                shape = TouchCorners.Card,
            )
        else Box(photo.placeholderFill(TouchCorners.Card))
        if (name != null)
            BasicText(
                name,
                Modifier.padding(top = 14.tdp),
                style = Type.DetailTitle.sized(26, 32).copy(textAlign = TextAlign.Center),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        else Placeholder(200.tdp, 26.tdp, Modifier.padding(top = 17.tdp))
        texts()
    }
}

/** Top of the photo; on a phone it is beside the Back button (PhPerson2). */
@Composable
private fun headerTop(portrait: Boolean): Dp =
    if (LocalPhone.current) statusBar() + 16.tdp else touchHeaderTop(portrait)
