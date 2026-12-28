package dev.naison.crossfin.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.countWithoutSpecials
import dev.naison.crossfin.core.homeRowIds
import dev.naison.crossfin.core.homeRows
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.detail.DetailCalls
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerTitle
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.toCard
import dev.naison.crossfin.ui.update.UpdateNews
import dev.naison.crossfin.ui.update.Updates
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.OptionalBinding
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A carousel slide. [film] or [show]: the meta line. [start]: where a film stopped. [open]: the
 * screen More opens, with what the slide knows.
 */
data class Slide(
    val id: String,
    val title: String,
    val film: FilmFacts?,
    val show: ShowSlideFacts?,
    val overview: String?,
    val image: String?,
    /** The title as a picture (HandNew5); null: the title is text. */
    val logo: String?,
    val kind: ItemKind,
    val start: Duration,
    val open: Screen,
)

/** "2026 · 2 h 52 min · Adventure": the parts the server gave. */
data class FilmFacts(val year: Int?, val runtime: Duration?, val genre: String?)

/**
 * "2011–2018 · 7 seasons · Comedy", "2019– · 2 seasons · Drama" for a show still [running] (board
 * HoShowSlide). [seasons]: null while they load or when they failed; specials are not counted.
 */
data class ShowSlideFacts(
    val startYear: Int?,
    val endYear: Int?,
    val running: Boolean,
    val seasons: Int?,
    val genre: String?,
)

/**
 * A "Continue watching" card: an episode ("S1 E2") or a film (its year). [progress]: null for a
 * next episode. [open]: its detail screen, which OK opens when "Play “Continue watching” titles
 * directly" is off. [episodeName]: for the title of its action window. [watched]: marked watched,
 * as an episode of a rewatch is. [showId]: an episode's show.
 */
data class ContinueEntry(
    val id: String,
    val title: String,
    val season: Int?,
    val episode: Int?,
    val year: Int?,
    val image: String?,
    val kind: ImageKind,
    val progress: Float?,
    val start: Duration,
    val open: Screen? = null,
    val episodeName: String? = null,
    val watched: Boolean = false,
    val showId: String? = null,
)

/**
 * A "Recently added" row: posters, a season or an episode being drawn as its show. [items] null:
 * loading.
 */
data class LatestRow(val library: Library, val items: List<ItemCard>?)

/**
 * What Home shows once its libraries are known. [slides], [continueWatching] and the rows' items
 * are null while they load; a part that failed is empty, as when the server has nothing for it.
 * [slides] is empty with "Carousel" off. [order]: the rows shown, by [HomeRow] id, in the order of
 * "Rows and their order".
 */
data class HomeContent(
    val libraries: List<Library>,
    val slides: List<Slide>?,
    val continueWatching: List<ContinueEntry>?,
    val rows: List<LatestRow>,
    val order: List<String> = homeRowIds(libraries),
)

sealed interface HomeToast {
    data object CantPlayEpisode : HomeToast

    data class Watch(val toast: WatchToast) : HomeToast

    /** HoUpdated, HoUpdateReady. */
    data class Update(val news: UpdateNews) : HomeToast
}

/**
 * [content] null: the libraries load (board HoLoad). [unreachable]: board ShErr1. [slide]: the
 * carousel slide shown; [carouselMoves]: it changes once it has shown [SLIDE_TIME], counted while
 * it moves (the dot timer of AnHeroNorm); [slideShown]: the time it has shown so far, when it last
 * started to move or stopped. [askExit]: the "Leave the app?" window (board ExitAsk). [holding]:
 * the "Continue watching" entry whose action window is open. [carousel]: the setting "Carousel",
 * for the loading state. [userName]: the user signed in, for the user button (board SwA1).
 */
data class HomeUiState(
    val content: HomeContent? = null,
    val carousel: Boolean = true,
    val unreachable: Boolean = false,
    val slide: Int = 0,
    val carouselMoves: Boolean = false,
    val slideShown: Duration = Duration.ZERO,
    val askExit: Boolean = false,
    val holding: ContinueEntry? = null,
    val toast: HomeToast? = null,
    val userName: String? = null,
)

/** What the user can do on Home. Default bodies do nothing, for screenshots. */
interface HomeActions {
    fun openLibrary(library: Library) {}

    fun openSearch() {}

    fun openSettings() {}

    fun switchUser() {}

    fun play(slide: Slide) {}

    fun more(slide: Slide) {}

    fun previousSlide() {}

    fun nextSlide() {}

    fun onCarouselFocus(focused: Boolean) {}

    fun onCarouselOnScreen(onScreen: Boolean) {}

    fun play(entry: ContinueEntry) {}

    fun hold(entry: ContinueEntry) {}

    /** A tap on the title of a "Continue watching" card: opens its show or film. */
    fun openTitle(entry: ContinueEntry) {}

    fun apply(entry: ContinueEntry, action: EpisodeAction) {}

    fun open(entry: ItemCard) {}

    fun retry() {}

    fun back() {}

    fun leave() {}

    fun toastShown() {}
}

/**
 * Home. The libraries first: their failure is the full-screen error. Then the carousel, "Continue
 * watching" and each "Recently added" row, all at once, each shown as it arrives; only the parts
 * that Settings › Home screen shows are asked. Coming back to Home ([onShown]) after a watch state
 * changed in the app ([WatchChanges]), or after a change in Settings › Home screen that needs other
 * data, asks those parts again, without the loading state; else nothing is asked. A change on the
 * server ([refresh]) asks everything again the same way, the libraries included. The order of the
 * rows, a row hidden and the carousel turned off apply at once. The carousel moves on once a slide
 * has shown [SLIDE_TIME] while Home and the carousel are on screen and the focus is not on the
 * hero: a pause keeps the time shown, measured on [clock]. Off screen (the page scrolled to a lower
 * row) it waits: a change there would load and crossfade pictures no one sees, and the carousel
 * would draw frames.
 */
@AssistedInject
class HomeViewModel(
    private val home: HomeRepository,
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val settings: SettingsRepository,
    private val watchChanges: WatchChanges,
    private val playerStops: PlayerStops,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val exit: () -> Unit,
    @Assisted private val chooseUser: () -> Unit,
    @OptionalBinding private val clock: TimeSource = TimeSource.Monotonic,
    @Assisted private val updates: Updates?,
    @Assisted known: HomeSettings?,
) : ViewModel(), HomeActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            exit: () -> Unit,
            chooseUser: () -> Unit,
            updates: Updates?,
            known: HomeSettings?,
        ): HomeViewModel
    }

    private val _state =
        MutableStateFlow(
            HomeUiState(
                carousel = known?.carousel ?: true,
                userName = accounts.currentAccount.value?.user?.name,
            ),
        )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val calls =
        DetailCalls(viewModelScope, details, accounts, watchChanges, navigate, replace)
    private var loading: Job? = null
    private var playing: Job? = null
    private var timer: Job? = null

    /** Time the current slide has shown while the carousel moved, before [movingSince]. */
    private var slideShown = Duration.ZERO
    private var movingSince: TimeMark? = null
    private var visible = false
    private var carouselFocused = false
    private var carouselOnScreen = true

    /** [watchChanges.count] when the parts were last asked. */
    private var watchAsked = 0

    /**
     * Settings › Home screen; null until read. The app gives it [known] when it has read it
     * already.
     */
    private var layout: HomeSettings? = known

    /** A change in Settings › Home screen needs the parts asked again. */
    private var layoutChanged = false

    init {
        viewModelScope.launch { settings.home.collect(::onLayout) }
        load()
        // The app's update news: taken once the toast shows on screen, dropped if Settings dealt
        // with it first.
        if (updates != null) {
            viewModelScope.launch {
                updates.state
                    .map { it.news }
                    .distinctUntilChanged()
                    .collect { news ->
                        _state.update {
                            when {
                                news != null -> it.copy(toast = HomeToast.Update(news))
                                it.toast is HomeToast.Update -> it.copy(toast = null)
                                else -> it
                            }
                        }
                    }
            }
        }
    }

    private fun load() {
        loading?.cancel()
        _state.update { it.copy(content = null, unreachable = false) }
        watchAsked = watchChanges.count
        loading = viewModelScope.launch {
            val libraries =
                when (val answer = home.libraries()) {
                    is Outcome.Success -> answer.value
                    is Outcome.Failure -> return@launch failed(answer.error, showError = true)
                }
            val layout = layout ?: settings.home.first()
            val content =
                HomeContent(
                    libraries,
                    if (layout.carousel) null else emptyList(),
                    null,
                    libraries.map { LatestRow(it, null) },
                    layout.order(libraries),
                )
            _state.update { it.copy(content = content, slide = 0) }
            loadParts(libraries, layout, reload = false)
        }
    }

    private fun HomeSettings.order(libraries: List<Library>) =
        homeRows(homeRowIds(libraries)).filter { it.shown }.map { it.id }

    /**
     * Settings › Home screen changed. The rows and the carousel follow at once; a carousel turned
     * on waits for its slides. What needs other data is asked when Home shows again.
     */
    private fun onLayout(new: HomeSettings) {
        val old = layout
        layout = new
        val libraries = _state.value.content?.libraries
        if (old != null && libraries != null) {
            layoutChanged =
                layoutChanged ||
                    (new.carousel && !old.carousel) ||
                    new.keepInContinueWatching != old.keepInContinueWatching ||
                    new.hideWatchedInRecentlyAdded != old.hideWatchedInRecentlyAdded ||
                    (new.order(libraries) - old.order(libraries).toSet()).isNotEmpty()
        }
        _state.update { state ->
            val content =
                state.content?.let { content ->
                    val slides =
                        when {
                            !new.carousel -> emptyList()
                            old?.carousel == false -> null
                            else -> content.slides
                        }
                    content.copy(slides = slides, order = new.order(content.libraries))
                }
            state.copy(
                content = content,
                carousel = new.carousel,
                slide = if (content?.slides == state.content?.slides) state.slide else 0,
            )
        }
        updateTimer()
    }

    /** Home is on screen again, or for the first time. */
    fun onShown() {
        visible = true
        updateTimer()
        val libraries = _state.value.content?.libraries ?: return
        val layout = layout ?: return
        if (loading?.isActive == true || (watchAsked == watchChanges.count && !layoutChanged))
            return
        watchAsked = watchChanges.count
        layoutChanged = false
        loading = viewModelScope.launch {
            playerStops.sent()
            loadParts(libraries, layout, reload = true)
        }
    }

    /**
     * The server's content changed: asked again after the load running, if any, whose answers may
     * be from before.
     */
    fun refresh() {
        val before = loading
        loading = viewModelScope.launch {
            before?.join()
            if (_state.value.content == null) return@launch
            playerStops.sent()
            val answer = home.libraries()
            val layout = layout ?: return@launch
            watchAsked = watchChanges.count
            layoutChanged = false
            if (answer is Outcome.Success)
                _state.update { state ->
                    val content = state.content ?: return@update state
                    val rows = content.rows.associateBy { it.library.id }
                    state.copy(
                        content =
                            content.copy(
                                libraries = answer.value,
                                rows = answer.value.map { LatestRow(it, rows[it.id]?.items) },
                                order = layout.order(answer.value),
                            ),
                    )
                }
            loadParts(_state.value.content?.libraries ?: return@launch, layout, reload = true)
        }
    }

    /**
     * Asks the carousel, "Continue watching" and the rows that [layout] shows, at once; each part
     * shows when it arrives. A part that fails is left out ([reload]: the screen keeps what it
     * shows, if it shows it); a sign in the server ended opens the password form, once.
     */
    private suspend fun loadParts(libraries: List<Library>, layout: HomeSettings, reload: Boolean) =
        coroutineScope {
            var ended = false
            fun <T> part(answer: Outcome<T>, shown: Boolean, show: (T?) -> Unit) {
                when (answer) {
                    is Outcome.Success -> show(answer.value)
                    is Outcome.Failure -> {
                        if (!ended && signInAgainIfEnded(answer.error, accounts, replace))
                            ended = true
                        if (!reload || !shown) show(null)
                    }
                }
            }
            val order = layout.order(libraries)
            if (layout.carousel)
                launch {
                    part(home.featured(libraries), _state.value.content?.slides != null) { featured
                        ->
                        // Turned off while it was asked.
                        if (this@HomeViewModel.layout?.carousel == false) return@part
                        _state.update {
                            // A reload keeps the season counts it had until they are asked again.
                            val before =
                                it.content?.slides.orEmpty().associate { s ->
                                    s.id to s.show?.seasons
                                }
                            val slides =
                                featured.orEmpty().map { title ->
                                    val slide = title.toSlide()
                                    slide.copy(show = slide.show?.copy(seasons = before[slide.id]))
                                }
                            val slide =
                                if (reload && slides.isNotEmpty()) it.slide % slides.size else 0
                            it.copy(content = it.content?.copy(slides = slides), slide = slide)
                        }
                        updateTimer()
                        featured
                            .orEmpty()
                            .filter { it.item.kind == ItemKind.Show }
                            .forEach { title -> launch { countSeasons(title.item.id) } }
                    }
                }
            if (HomeRow.CONTINUE_WATCHING in order)
                launch {
                    part(
                        home.continueWatching(layout.keepInContinueWatching),
                        _state.value.content?.continueWatching != null,
                    ) { items ->
                        val entries = items.orEmpty().map { it.toContinueEntry() }
                        _state.update {
                            it.copy(content = it.content?.copy(continueWatching = entries))
                        }
                    }
                }
            libraries
                .filter { HomeRow.recentlyAdded(it.id) in order }
                .forEach { library ->
                    launch {
                        val shown =
                            _state.value.content?.rows?.any {
                                it.library.id == library.id && it.items != null
                            } == true
                        part(home.latest(library.id, layout.hideWatchedInRecentlyAdded), shown) {
                            items ->
                            val cards =
                                items.orEmpty().map {
                                    it.toCard(images, watchChanges.count, asShow = true)
                                }
                            _state.update { state ->
                                val content = state.content ?: return@update state
                                state.copy(
                                    content =
                                        content.copy(
                                            rows =
                                                content.rows.map {
                                                    if (it.library.id == library.id)
                                                        it.copy(items = cards)
                                                    else it
                                                },
                                        ),
                                )
                            }
                        }
                    }
                }
        }

    /**
     * The number of seasons of a show slide: asked after the carousel shows; without it, the line
     * has no count. A sign in the server ended is seen by the parts asked at the same time.
     */
    private suspend fun countSeasons(showId: String) {
        val seasons =
            when (val answer = details.seasons(showId)) {
                is Outcome.Success -> answer.value
                is Outcome.Failure -> return
            }
        _state.update { state ->
            val content = state.content ?: return@update state
            val slides =
                content.slides?.map { slide ->
                    if (slide.id == showId)
                        slide.copy(
                            show = slide.show?.copy(seasons = seasons.countWithoutSpecials()),
                        )
                    else slide
                }
            state.copy(content = content.copy(slides = slides))
        }
    }

    fun onHidden() {
        visible = false
        updateTimer()
    }

    override fun retry() = load()

    override fun openLibrary(library: Library) =
        navigate(Screen.Library(library.id, _state.value.content?.libraries.orEmpty()))

    override fun openSearch() = navigate(Screen.Search(_state.value.content?.libraries.orEmpty()))

    override fun openSettings() = navigate(Screen.Settings)

    override fun switchUser() = chooseUser()

    override fun more(slide: Slide) = navigate(slide.open)

    /**
     * OK on a "Continue watching" card: plays it, or opens its detail screen ("Play “Continue
     * watching” titles directly").
     */
    override fun play(entry: ContinueEntry) {
        if (layout?.playContinueWatchingDirectly == false && entry.open != null)
            return navigate(entry.open)
        play(entry, entry.start)
    }

    private fun play(entry: ContinueEntry, start: Duration) {
        val film = entry.kind == ImageKind.Film
        val title =
            PlayerTitle(
                entry.title,
                season = entry.season,
                number = entry.episode,
                year = entry.year.takeIf { film },
            )
        navigate(
            Screen.Player(
                entry.id,
                start,
                PlayerOpening(title, film, backdrop = entry.image, showId = entry.showId),
            ),
        )
    }

    override fun hold(entry: ContinueEntry) = showWindow(entry)

    override fun openTitle(entry: ContinueEntry) {
        entry.open?.let(navigate)
    }

    private fun showWindow(entry: ContinueEntry?) {
        _state.update { it.copy(holding = entry) }
        updateTimer()
    }

    /**
     * A line of the action window. A watched mark shows on the card at once; once the server has
     * it, Home is asked again: the entry leaves the row or gives its place to the show's next
     * episode.
     */
    override fun apply(entry: ContinueEntry, action: EpisodeAction) {
        showWindow(null)
        when (action) {
            EpisodeAction.Resume,
            EpisodeAction.Play -> play(entry, entry.start)
            EpisodeAction.StartOver -> play(entry, Duration.ZERO)
            EpisodeAction.MarkWatched,
            EpisodeAction.MarkUnwatched ->
                calls.setWatched(
                    entry.id,
                    action == EpisodeAction.MarkWatched,
                    entry.watched,
                    entry.start,
                    { watched, position ->
                        val progress = entry.progress.takeIf { position > Duration.ZERO }
                        changeEntry(entry.id) {
                            it.copy(watched = watched, start = position, progress = progress)
                        }
                    },
                    { toast -> _state.update { it.copy(toast = HomeToast.Watch(toast)) } },
                    ::refresh,
                )
        }
    }

    private fun changeEntry(id: String, change: (ContinueEntry) -> ContinueEntry) =
        _state.update { state ->
            val content = state.content ?: return@update state
            state.copy(
                content =
                    content.copy(
                        continueWatching =
                            content.continueWatching?.map { if (it.id == id) change(it) else it },
                    ),
            )
        }

    override fun open(entry: ItemCard) {
        entry.open?.let(navigate)
    }

    /**
     * A film plays from where it stopped; a show plays its start episode (see
     * [dev.naison.crossfin.core.Show.startEpisode]).
     */
    override fun play(slide: Slide) {
        if (slide.kind != ItemKind.Show) {
            val opening =
                PlayerOpening(
                    PlayerTitle(slide.title, year = slide.film?.year),
                    film = slide.kind == ItemKind.Film,
                    backdrop = slide.image,
                )
            return navigate(Screen.Player(slide.id, slide.start, opening))
        }
        if (playing?.isActive == true) return
        playing = viewModelScope.launch {
            val episode =
                when (val answer = details.show(slide.id)) {
                    is Outcome.Success -> answer.value.startEpisode
                    is Outcome.Failure ->
                        if (signInAgainIfEnded(answer.error, accounts, replace)) return@launch
                        else null
                }
            if (episode == null) _state.update { it.copy(toast = HomeToast.CantPlayEpisode) }
            else
                navigate(
                    Screen.Player(
                        episode.id,
                        episode.watch.position,
                        PlayerOpening(
                            PlayerTitle(
                                slide.title,
                                episode.name,
                                episode.seasonNumber,
                                episode.number,
                            ),
                            film = false,
                            backdrop = slide.image,
                            showId = slide.id,
                        ),
                    ),
                )
        }
    }

    override fun previousSlide() = moveSlide(-1)

    override fun nextSlide() = moveSlide(1)

    override fun onCarouselFocus(focused: Boolean) {
        carouselFocused = focused
        updateTimer()
    }

    override fun onCarouselOnScreen(onScreen: Boolean) {
        carouselOnScreen = onScreen
        updateTimer()
    }

    /**
     * Back: "Leave the app?", or leaves at once with "Ask before leaving the app" off. Back again
     * closes the window, as it does the action window.
     */
    override fun back() {
        if (_state.value.holding != null) return showWindow(null)
        if (!_state.value.askExit && layout?.askBeforeLeaving == false) return exit()
        _state.update { it.copy(askExit = !it.askExit) }
        updateTimer()
    }

    override fun leave() = exit()

    override fun toastShown() {
        if (_state.value.toast is HomeToast.Update) updates?.newsShown()
        _state.update { it.copy(toast = null) }
    }

    private fun moveSlide(step: Int) {
        val count = _state.value.content?.slides?.size ?: 0
        if (count == 0) return
        timer?.cancel()
        timer = null
        movingSince = null
        slideShown = Duration.ZERO
        _state.update {
            it.copy(slide = (it.slide + step + count) % count, slideShown = Duration.ZERO)
        }
        updateTimer()
    }

    private fun updateTimer() {
        val run =
            visible &&
                carouselOnScreen &&
                !carouselFocused &&
                !_state.value.askExit &&
                _state.value.holding == null &&
                (_state.value.content?.slides?.size ?: 0) > 1
        if (!run) {
            movingSince?.let { slideShown += it.elapsedNow() }
            movingSince = null
            timer?.cancel()
            timer = null
        } else if (timer == null) {
            movingSince = clock.markNow()
            timer = viewModelScope.launch {
                delay((SLIDE_TIME - slideShown).coerceAtLeast(Duration.ZERO))
                timer = null
                moveSlide(1)
            }
        }
        _state.update { it.copy(carouselMoves = run, slideShown = slideShown) }
    }

    private fun failed(error: DataError, showError: Boolean) {
        if (!signInAgainIfEnded(error, accounts, replace) && showError) {
            _state.update { it.copy(unreachable = true) }
        }
    }

    private fun FeaturedTitle.toSlide() =
        Slide(
            id = item.id,
            title = item.name,
            film =
                if (item.kind == ItemKind.Show) null
                else FilmFacts(item.year, item.runtime, genres.firstOrNull()),
            show =
                if (item.kind == ItemKind.Show)
                    ShowSlideFacts(item.year, item.endYear, running, null, genres.firstOrNull())
                else null,
            overview = overview,
            image = images.url(item.backdropImage, ImageSize.Backdrop),
            logo = images.url(logo, ImageSize.Logo),
            kind = item.kind,
            start = item.watch.position,
            open =
                if (item.kind == ItemKind.Show) Screen.Show(item.id, known = item)
                else Screen.Film(item.id, item, overview, watchChanges.count),
        )

    private fun Item.toContinueEntry(): ContinueEntry {
        val episode = kind == ItemKind.Episode
        val position = watch.position
        val length = runtime
        return ContinueEntry(
            id = id,
            title = if (episode) showName ?: name else name,
            season = if (episode) seasonNumber else null,
            episode = if (episode) episodeNumber else null,
            year = if (episode) null else year,
            // Landscape cards: an episode's own picture is a still; a film's is a poster, so its
            // backdrop or thumb.
            image =
                images.url(
                    if (episode) primaryImage ?: thumbImage else backdropImage ?: thumbImage,
                    ImageSize.Still,
                ),
            kind = if (episode) ImageKind.Episode else ImageKind.Film,
            // Without a runtime the share played is unknown: no bar.
            progress =
                if (position > Duration.ZERO && length != null && length > Duration.ZERO)
                    (position / length).toFloat()
                else null,
            start = position,
            open = toCard(images, watchChanges.count).open,
            episodeName = if (episode) name else null,
            watched = watch.watched,
            showId = if (episode) showId else null,
        )
    }
}

/** Time each carousel slide shows. */
val SLIDE_TIME = 10.seconds
