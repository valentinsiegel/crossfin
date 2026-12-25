package dev.naison.crossfin.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.ChangesRepository
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.Updater
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.library.FakeLibrary
import dev.naison.crossfin.ui.player.ExoPlayerEngine
import dev.naison.crossfin.ui.player.FakePlayback
import dev.naison.crossfin.ui.player.capabilitiesOf
import dev.naison.crossfin.ui.search.FakeSearch
import dev.naison.crossfin.ui.settings.CoilImageCache
import dev.naison.crossfin.ui.settings.FakeScreensaver
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow

/** Gives "url:<item id>" for any picture. */
object FakeImages : ImageUrls {
    override fun url(image: Image, maxWidth: Int, maxHeight: Int) = "url:${image.itemId}"
}

/** What [App] gets from a server, faked. */
class FakeRepositories(
    override val accounts: AccountRepository,
    override val home: HomeRepository = FakeHome(),
    override val details: DetailsRepository = FakeDetailsRepository(),
    override val screensaver: ScreensaverRepository = FakeScreensaver(),
) : Repositories {
    override val library = FakeLibrary(emptyList())
    override val search = FakeSearch()
    override val images = FakeImages
    override val settings = FakeSettings()
    override val playback = FakePlayback()

    /** Emit to announce a change on the server. */
    override val changes = FakeChanges()
}

/**
 * The app's coroutines for a test. The scope runs on the main thread, which the test moves with its
 * Looper; what goes to [io] or to the default dispatcher runs in place, so that the test does not
 * wait for another thread.
 */
fun testCoroutines(io: CoroutineDispatcher = Dispatchers.Unconfined) =
    AppCoroutines(CoroutineScope(Dispatchers.Main), io, Dispatchers.Unconfined)

/** The graph [App] gets: [repositories], the Android player and Coil's cache. */
fun testGraph(repositories: Repositories, updater: Updater? = null): UiGraph {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val coroutines = testCoroutines()
    val capabilities = capabilitiesOf(context, coroutines)
    return UiGraph(
        repositories,
        updater,
        "",
        { emptyList() },
        {
            ExoPlayerEngine(
                context,
                capabilities,
                repositories.playback::subtitleFile,
                coroutines,
                silent = false,
            )
        },
        CoilImageCache({ SingletonImageLoader.get(context) }, coroutines),
        coroutines,
    )
}

class FakeChanges : ChangesRepository {
    override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

val FILMS = Library("films", "Films", LibraryKind.Movies)
val SHOWS = Library("shows", "Séries", LibraryKind.Shows)

fun item(
    id: String,
    kind: ItemKind = ItemKind.Movie,
    name: String = id,
    position: Duration = Duration.ZERO,
    runtime: Duration? = 100.minutes,
    seriesId: String? = null,
    season: Int? = null,
    episode: Int? = null,
    unplayed: Int? = null,
    seasonId: String? = null,
) =
    Item(
        id = id,
        kind = kind,
        name = name,
        year = 2026,
        runtime = runtime,
        seriesId = seriesId,
        seriesName = seriesId?.let { "Show $it" },
        seasonNumber = season,
        episodeNumber = episode,
        watch =
            WatchState(
                played = false,
                position = position,
                unplayedCount = unplayed,
                lastPlayed = null,
            ),
        primaryImage = Image(id, ImageType.Primary, "t"),
        thumbImage = null,
        backdropImage = Image(id, ImageType.Backdrop, "t"),
        seasonId = seasonId,
    )

/**
 * A screen without what its opener knows, to compare where it goes: the rest of each screen is
 * kept.
 */
fun Screen.withoutKnown(): Screen =
    when (this) {
        is Screen.Film -> copy(known = null, overview = null, knownAt = 0)
        is Screen.Show -> copy(known = null)
        is Screen.Person -> copy(name = null, image = null)
        else -> this
    }
