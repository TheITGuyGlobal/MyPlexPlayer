package com.biskyt.myplexplayer.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.MainActivity
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.data.ChannelFilter
import com.biskyt.myplexplayer.data.LauncherTarget
import com.biskyt.myplexplayer.data.Settings
import com.biskyt.myplexplayer.data.VodShow
import com.biskyt.myplexplayer.data.VodSort
import com.biskyt.myplexplayer.data.VodView
import com.biskyt.myplexplayer.data.db.CAT_MOVIE
import com.biskyt.myplexplayer.data.db.CAT_SERIES
import com.biskyt.myplexplayer.data.db.VOD_EPISODE
import com.biskyt.myplexplayer.data.db.VOD_MOVIE
import com.biskyt.myplexplayer.ui.common.Ambience
import com.biskyt.myplexplayer.ui.common.AmbientBackground
import com.biskyt.myplexplayer.ui.common.BarsAndCutout
import com.biskyt.myplexplayer.ui.common.LeaveLiveTvWithoutIt
import com.biskyt.myplexplayer.ui.common.LocalAmbience
import com.biskyt.myplexplayer.ui.common.LocalBarsHidden
import com.biskyt.myplexplayer.ui.common.LocalTopBarInset
import com.biskyt.myplexplayer.ui.common.LocalTouch
import com.biskyt.myplexplayer.ui.common.LocalUpdateStatus
import com.biskyt.myplexplayer.ui.common.NoticeToast
import com.biskyt.myplexplayer.ui.common.RecordingToasts
import com.biskyt.myplexplayer.ui.common.Tab
import com.biskyt.myplexplayer.ui.common.TabScaffoldGap
import com.biskyt.myplexplayer.ui.common.TopBar
import com.biskyt.myplexplayer.ui.common.UpdateOverlay
import com.biskyt.myplexplayer.ui.common.barsHiddenOn
import com.biskyt.myplexplayer.ui.common.onGuideKey
import com.biskyt.myplexplayer.ui.common.vodDetails
import com.biskyt.myplexplayer.ui.dvr.DvrScreen
import com.biskyt.myplexplayer.ui.home.HomeScreen
import com.biskyt.myplexplayer.ui.live.LiveScreen
import com.biskyt.myplexplayer.ui.phone.PhoneRailWidth
import com.biskyt.myplexplayer.ui.phone.PhoneTabBarHeight
import com.biskyt.myplexplayer.ui.player.PlayerScreen
import com.biskyt.myplexplayer.ui.player.VodPlayerScreen
import com.biskyt.myplexplayer.ui.search.SearchScreen
import com.biskyt.myplexplayer.ui.settings.AboutScreen
import com.biskyt.myplexplayer.ui.settings.AppearanceScreen
import com.biskyt.myplexplayer.ui.settings.BackupScreen
import com.biskyt.myplexplayer.ui.settings.CategoriesScreen
import com.biskyt.myplexplayer.ui.settings.LicencesScreen
import com.biskyt.myplexplayer.ui.settings.MiscSettingsScreen
import com.biskyt.myplexplayer.ui.settings.PlaybackSettingsScreen
import com.biskyt.myplexplayer.ui.settings.PlaylistsScreen
import com.biskyt.myplexplayer.ui.settings.PlexSignInScreen
import com.biskyt.myplexplayer.ui.settings.SettingsScreen
import com.biskyt.myplexplayer.ui.settings.TmdbKeyPanel
import com.biskyt.myplexplayer.ui.settings.WelcomeScreen
import com.biskyt.myplexplayer.ui.theme.FormFactor
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.MyPlexTheme
import com.biskyt.myplexplayer.ui.theme.Palette
import com.biskyt.myplexplayer.ui.theme.TvCanvas
import com.biskyt.myplexplayer.ui.theme.bd
import com.biskyt.myplexplayer.ui.theme.looksLikeTv
import com.biskyt.myplexplayer.ui.vod.MoreLikeScreen
import com.biskyt.myplexplayer.ui.vod.MovieDetailsScreen
import com.biskyt.myplexplayer.ui.vod.PersonScreen
import com.biskyt.myplexplayer.ui.vod.SeriesDetailsScreen
import com.biskyt.myplexplayer.ui.vod.TmdbTitleScreen
import com.biskyt.myplexplayer.ui.vod.VodBrowseScreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AppRoot() {
    val container = LocalContext.current.container
    // A crash last time: shown first, before anything that might crash again runs (see CrashLog).
    val crash = remember { container.crashLog.read() }
    val root = viewModel<RootViewModel>()
    if (crash != null && !root.crashSeen) {
        MyPlexTheme {
            CrashScreen(crash) { updating ->
                container.crashLog.clear()
                root.safeStart = !updating
                root.crashSeen = true
            }
        }
        return
    }
    val settings by container.settings.settings.collectAsState(initial = null)
    val s = settings
    if (s == null) {
        Box(Modifier.fillMaxSize().background(Palette.background))
        return
    }
    // Only the first settings value decides the start screen; later changes (e.g. last channel) mustn't recompose the app.
    val initial = remember { s }
    MyPlexTheme(accentArgb = s.accent, largeText = s.largeText, layout = s.layout) {
        LaunchedEffect(Unit) {
            if (root.navigator == null) root.navigator = firstScreen(container, initial, root.safeStart)
        }
        val nav = root.navigator ?: run {
            Box(Modifier.fillMaxSize().background(Palette.background))
            return@MyPlexTheme
        }
        // A backup file opened with MyPlexPlayer from another app: Backup & restore offers to restore it.
        LaunchedEffect(nav) {
            container.openedFile.filterNotNull().collect { if (nav.current.screen != Screen.Backup) nav.push(Screen.Backup) }
        }
        // A card on the TV's home screen: its film, episode or channel plays over Home, or its page or list opens, if it
        // still may (see LauncherSync).
        LaunchedEffect(nav) { container.launcherTarget.filterNotNull().collect { openFromLauncher(container, nav, it) } }
        // A screen that the launcher's options of a card chose (see ItemOptionsActivity): as the card's own.
        LaunchedEffect(nav) {
            container.launcherScreen.filterNotNull().collect {
                container.launcherScreen.value = null
                showPlaylist(container, it.playlistId)
                nav.openCard(it.screen)
            }
        }
        // Another app asks for the TV guide or Search (see MainActivity): it opens over Home, as the remote's Guide button
        // or the bar's search button does there.
        LaunchedEffect(nav) { container.openEntry.filterNotNull().collect { openEntryForApp(container, nav, it) } }
        val activity = LocalActivity.current
        // Closing what a card on the TV's home screen opened goes back there (see openFromLauncher). The app stays in
        // memory, as when the TV's Home button is pressed.
        DisposableEffect(nav, activity) {
            nav.onLeave = { activity?.moveTaskToBack(true) }
            onDispose { nav.onLeave = null }
        }
        BackHandler {
            // From Home: closes the app, and takes it off the recent apps too. Back from Home means "close".
            if (!nav.back()) activity?.finishAndRemoveTask()
        }
        val hasPlaylist = s.activePlaylistId != 0L
        // The browsing screens' background follows the card with focus (see AmbientBackground).
        val ambience = remember { Ambience() }
        // A real TV, whatever layout is chosen (one look: it asks the system).
        val realTv = remember(activity) { activity?.looksLikeTv() == true }
        val barsHidden = systemBarsHidden(nav.current.screen, s.fullScreen, realTv)
        // The background fills the screen, also behind the system bars where they show.
        Box(Modifier.fillMaxSize().background(Palette.background)) {
            AmbientBackground(ambience, s.backdropLevel, shown = nav.current.screen.hasAmbience)
            Box(
                Modifier.fillMaxSize()
                    // Clear of a phone's camera cutout (TVs have none), and of its system bars where they show: by the
                    // app's own choice, not as they come and go, so that the player is not drawn inset as they hide.
                    .windowInsetsPadding(if (barsHidden) WindowInsets.displayCutout else BarsAndCutout)
                    .guideButton(nav, hasPlaylist, container.liveTvShown)
            ) {
                PhoneOrientation(nav.current.screen, realTv)
                // The background updates: an outline in the top bar, or a line at the bottom on a phone (see UpdateStatus).
                val updates = container.updateStatus
                LaunchedEffect(updates) { updates.follow(container.sync.state) }
                CompositionLocalProvider(LocalBarsHidden provides barsHidden, LocalUpdateStatus provides updates) {
                    NavHost(nav) { screen ->
                        // Only the screens that show the background tell it which card has focus: Home's cards do not.
                        CompositionLocalProvider(LocalAmbience provides ambience.takeIf { screen.hasAmbience }) {
                            ScreenContent(screen, hasPlaylist)
                        }
                    }
                    // Over any screen, the player too: an option that needs TMDB, chosen without a key (see tmdbOption).
                    val askTmdbKey by container.askTmdbKey.collectAsState()
                    if (askTmdbKey) TmdbKeyPanel(s.tmdbKey, needed = true) { container.askTmdbKey.value = false }
                }
                val toasts = toastPadding(LocalFormFactor.current, nav.current.screen)
                UpdateOverlay(updates, nav, cardPadding = PaddingValues(top = UPDATE_CARD_TOP, end = UPDATE_CARD_END), linePadding = toasts)
                // On a touch layout, above the update line (see UpdateOverlay).
                val noticeLift = if (LocalFormFactor.current.isTv) 0.dp else NOTICE_LIFT
                NoticeToast(nav, Modifier.align(Alignment.BottomStart).padding(toasts).padding(bottom = noticeLift))
                RecordingToasts()
            }
        }
        LeaveLiveTvWithoutIt(nav)
    }
}

/**
 * The first screen, decided once: set-up if there is no playlist yet, else Home (or the last channel), updating the
 * playlist if it's due. [safeStart] (after a crash): neither the update nor the last channel, in case that's what crashed.
 */
private suspend fun firstScreen(container: AppContainer, s: Settings, safeStart: Boolean): Navigator {
    val playlist = container.playlists.get(s.activePlaylistId)
        ?: container.playlists.allIds().firstOrNull()?.let { container.playlists.get(it) }
        // (The last server can be removed, and the app closed before all its data went.)
        ?: return Navigator(Screen.Welcome).also { if (!safeStart) container.clearPlaylistRemains() }
    val nav = Navigator(Screen.Home)
    if (playlist.id != s.activePlaylistId) container.settings.update { it.copy(activePlaylistId = playlist.id) }
    if (safeStart) return nav
    container.clearPlaylistRemains()
    when {
        playlist.isStale() -> container.sync.refresh(playlist.id)
        // Movies and series not loaded yet (e.g. just updated from a version without them).
        !container.vod.hasTitles(playlist.id) -> container.sync.refreshVod(playlist.id)
    }
    // Not when opened with a backup file, from a card on the TV's home screen, or for the TV guide or Search: that's what
    // to show (see MainActivity).
    val opened = container.openedFile.value != null ||
        container.launcherTarget.value != null ||
        container.launcherScreen.value != null ||
        container.openEntry.value != null
    if (s.startOnLastChannel &&
        !opened &&
        s.lastChannelId != 0L &&
        container.channels.get(playlist.id, s.lastChannelId) != null
    ) {
        nav.push(Screen.Player(playlist.id, s.lastChannelId, ChannelFilter.All))
    }
    return nav
}

/**
 * Opens [screen] (the TV guide or Search) over Home for another app (see MainActivity). For the guide, if the server has
 * no Live TV, only Home opens. The app reads this from the database, because [AppContainer.liveTvShown] is true until the
 * database answers.
 */
private suspend fun openEntryForApp(container: AppContainer, nav: Navigator, screen: Screen) {
    container.openEntry.value = null
    val pid = container.settings.current().activePlaylistId
    if (container.playlists.get(pid) == null) return
    // As a card on the TV's home screen: Back goes back to the launcher.
    val opens = screen != GUIDE || guideButtonOpensGuide(Screen.Home, container.playlists.observeHasLiveTv(pid).first())
    if (opens) nav.openCard(screen) else nav.reset(Screen.Home)
}

/** Opens [t], a card on the TV's home screen, in its playlist; nothing if it may no longer open (see LauncherSync.allows). */
private suspend fun openFromLauncher(container: AppContainer, nav: Navigator, t: LauncherTarget) {
    container.launcherTarget.value = null
    if (!container.launcherSync.allows(t)) return
    showPlaylist(container, t.playlistId)
    when (t.kind) {
        // A row's own link: its list, newest first, or the favourites. The app's own screen, as before.
        LauncherTarget.FAVOURITES -> nav.reset(Screen.Live(ChannelFilter.Favourites))
        LauncherTarget.NEWEST_SERIES -> nav.reset(Screen.Series(VodView(show = VodShow.UNWATCHED, sort = VodSort.NEWEST)))
        LauncherTarget.NEWEST_MOVIES -> nav.reset(Screen.Movies(VodView(show = VodShow.UNWATCHED, sort = VodSort.NEWEST)))
        LauncherTarget.FAVOURITE_SERIES -> nav.reset(Screen.Series(VodView(show = VodShow.FAVOURITES)))
        LauncherTarget.FAVOURITE_MOVIES -> nav.reset(Screen.Movies(VodView(show = VodShow.FAVOURITES)))
        // A card: over Home, and closing it goes back to the launcher (the owner, 2026-11-15).
        LauncherTarget.CHANNEL -> nav.openCard(Screen.Player(t.playlistId, t.itemId, ChannelFilter.Favourites))
        LauncherTarget.MOVIE_PAGE -> nav.openCard(vodDetails(t.playlistId, CAT_MOVIE, t.itemId))
        LauncherTarget.SERIES_PAGE -> nav.openCard(vodDetails(t.playlistId, CAT_SERIES, t.itemId))
        VOD_MOVIE, VOD_EPISODE -> nav.openCard(Screen.VodPlayer(t.playlistId, t.itemId, t.seriesId, continueSeries = true))
    }
}

/**
 * Server [pid], for a card on the TV's home screen: the one in use, with its update if it is due, or else a look at its
 * play state, as when the app comes to the front (see MainActivity.onStart). In the background: the card opens at once.
 */
private suspend fun showPlaylist(container: AppContainer, pid: Long) {
    if (container.settings.current().activePlaylistId != pid) {
        container.settings.update { it.copy(activePlaylistId = pid) }
        container.appScope.launch { container.sync.refreshPlayState(pid, syncIfDue = true) }
    }
}

/** [screen], opened by a card on the TV's home screen: over Home, and closing it goes back to the launcher. */
private fun Navigator.openCard(screen: Screen) {
    reset(Screen.Home)
    push(screen)
    launcherEntry = current.id
}

/**
 * The remote's Guide button opens the TV guide from anywhere a screen hasn't used it already (the channel player shows
 * the channel's schedule), when the server has Live TV ([liveTv]). Opened on top, so Back returns to whatever was
 * there, unchanged.
 */
private fun Modifier.guideButton(nav: Navigator, hasPlaylist: Boolean, liveTv: StateFlow<Boolean>) =
    onGuideKey({ hasPlaylist && guideButtonOpensGuide(nav.current.screen, liveTv.value) }) { nav.push(GUIDE) }

/** The TV guide, opened on top (Back returns to what was there), also by another app (see MainActivity). */
internal val GUIDE = Screen.Live(guide = true)

/**
 * Not while watching something (leaving would stop it), during set-up, or on the live screen (which switches between
 * list and guide itself, wherever focus is on it); nor with no Live TV ([liveTv] false).
 */
internal fun guideButtonOpensGuide(screen: Screen, liveTv: Boolean) =
    liveTv && !screen.isPlayback && !screen.isSetup && screen !is Screen.Live

/**
 * [screen], with the top bar: on every screen but playback and set-up (first launch, or anything before there is a
 * playlist, such as restoring a backup from the welcome screen).
 */
@Composable
internal fun ScreenContent(screen: Screen, hasPlaylist: Boolean = true) {
    // A phone or an unfolded foldable (the owner, 2026-11-25): a screen with a phone layout draws its own frame; any other is
    // drawn as on a TV, on the TV's canvas.
    if (!LocalFormFactor.current.isTv) {
        return if (screen.hasPhoneLayout) ScreenBody(screen) else TvCanvas { ScreenContent(screen, hasPlaylist) }
    }
    if (screen.drawsOwnTopBar) return ScreenBody(screen)
    // The screen stays in one place with or without the bar, so it keeps its state as the bar comes (a backup restored
    // during set-up adds the first playlist) or goes.
    val bar = !screen.isPlayback && !screen.isSetup && hasPlaylist
    if (bar && screen.drawsBehindTopBar) return BehindTopBar(screen.tab) { ScreenBody(screen) }
    Column(Modifier.fillMaxSize()) {
        if (bar) TopBar(screen.tab)
        Box(Modifier.weight(1f).padding(top = if (bar) TabScaffoldGap else 0.dp)) { ScreenBody(screen) }
    }
}

/**
 * The top bar over [content], which fills the screen behind it (a title's art showing through) and starts its own
 * content [LocalTopBarInset] down: the bar is measured first, for that.
 */
@Composable
private fun BehindTopBar(tab: Tab?, content: @Composable () -> Unit) = SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val bar = subcompose(Slot.BAR) { TopBar(tab) }.map { it.measure(loose) }
    val inset = (bar.maxOfOrNull { it.height } ?: 0) + TabScaffoldGap.roundToPx()
    val body = subcompose(Slot.BODY) { CompositionLocalProvider(LocalTopBarInset provides inset.toDp(), content = content) }
        .map { it.measure(constraints) }
    layout(constraints.maxWidth, constraints.maxHeight) {
        body.forEach { it.place(0, 0) }
        bar.forEach { it.place(0, 0) }
    }
}

private enum class Slot { BAR, BODY }

/** The pages with a title's art behind them, which shows behind the top bar too. */
private val Screen.drawsBehindTopBar: Boolean
    get() = this is Screen.MovieDetails || this is Screen.SeriesDetails

/** The tab screens draw the top bar themselves (Live TV's number keys cover its tabs too). Every screen is listed. */
private val Screen.drawsOwnTopBar: Boolean
    get() = when (this) {
        Screen.Home, is Screen.Live, is Screen.Movies, is Screen.Series, Screen.Dvr, is Screen.Search -> true
        Screen.Welcome, is Screen.Player, is Screen.VodPlayer, is Screen.MovieDetails,
        is Screen.SeriesDetails, is Screen.Person, is Screen.MoreLike, is Screen.TmdbTitle, Screen.Settings, Screen.Playlists,
        is Screen.PlexSignIn, is Screen.Categories, Screen.PlaybackSettings, Screen.Appearance, Screen.MiscSettings,
        Screen.Backup, Screen.About, Screen.Licences -> false
    }

/**
 * The screens with a phone layout: every one (the owner, 2026-11-26). [TvCanvas] stays for a screen added without one.
 * The TV guide's has no tab bar, as it is opened on top of a list.
 */
internal val Screen.hasPhoneLayout: Boolean
    get() = hasTabBar || isPlayback || isSettings || this is Screen.Live

/**
 * The phone screens with the tab bar at the bottom (or the rail at the side, unfolded; see PhoneTabFrame): the browsing
 * screens, Search, a film's or series' page (the owner, 2026-11-25), and the pages opened from these (2026-11-26).
 */
internal val Screen.hasTabBar: Boolean
    get() = this == Screen.Home ||
        (this is Screen.Live && !guide) ||
        this is Screen.Movies ||
        this is Screen.Series ||
        this == Screen.Dvr ||
        this is Screen.Search ||
        this is Screen.MovieDetails ||
        this is Screen.SeriesDetails ||
        this is Screen.Person ||
        this is Screen.MoreLike ||
        this is Screen.TmdbTitle

/**
 * The room around the corner message (NoticeToast) and a phone's update line (see UpdateOverlay): 24 dp, and clear of a phone's tab bar at the bottom or
 * an unfolded screen's rail at the side, on the screens that have them.
 */
internal fun toastPadding(form: FormFactor, screen: Screen): PaddingValues {
    val bars = screen.hasTabBar
    return PaddingValues(
        start = TOAST_GAP + if (bars && form == FormFactor.UNFOLDED) PhoneRailWidth else 0.dp,
        end = TOAST_GAP,
        top = TOAST_GAP,
        bottom = TOAST_GAP + if (bars && form == FormFactor.PHONE) PhoneTabBarHeight else 0.dp
    )
}

private val TOAST_GAP = 24.dp

/** How far a touch layout's notice is above the bottom: over the update line. */
private val NOTICE_LIFT = 40.dp

/** The update card on a TV: under the top bar, at its end, under the server switcher (see TopBar). */
private val UPDATE_CARD_TOP = 52.bd
private val UPDATE_CARD_END = 30.bd

/**
 * Hides a touch screen's system bars while watching, and shows them on the other screens unless the user chose full
 * screen or the TV's layout (see barsHiddenOn); returns whether they are hidden. A TV has none: true, as before.
 */
@Composable
private fun systemBarsHidden(screen: Screen, fullScreen: Boolean, tv: Boolean): Boolean {
    val activity = LocalActivity.current as? MainActivity
    // A TV box ([tv]) that says it has a touch screen keeps its bars hidden, as before.
    val hidden = !LocalTouch.current || tv || barsHiddenOn(screen.isPlayback, fullScreen, LocalFormFactor.current.isTv)
    // At once (not a frame later), as the screen changes.
    SideEffect { activity?.barsHidden = hidden }
    return hidden
}

/**
 * Which way up the screen is on a touch screen (the owner, 2026-11-25): on a phone, the phone layouts upright, and the
 * player and the screens drawn as on a TV sideways; unfolded, the phone layouts turn freely and the others stay
 * sideways; the TV's layout chosen on a touch screen sideways. A real TV is left as it is.
 */
@Composable
private fun PhoneOrientation(screen: Screen, tv: Boolean) {
    val form = LocalFormFactor.current
    val activity = LocalActivity.current ?: return
    // A real TV ([tv]) is never turned, whichever layout is chosen.
    LaunchedEffect(screen, form, tv) {
        if (tv) return@LaunchedEffect
        activity.requestedOrientation = when (form) {
            // The TV's layout chosen on a touch screen: it is drawn for a landscape screen.
            FormFactor.TV -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            // Unfolded, the phone layouts turn freely; a screen drawn as on a TV stays sideways, where it fits.
            FormFactor.UNFOLDED ->
                if (screen.hasPhoneLayout) ActivityInfo.SCREEN_ORIENTATION_FULL_USER else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            FormFactor.PHONE ->
                if (screen.hasPhoneLayout && !screen.isPlayback) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
        }
    }
}

/**
 * The browsing screens with no picture of their own, which have the background that follows the card with focus (see
 * AmbientBackground). Not Home: it shows the focused title's own art (see Backdrop.kt). Not the film and series pages
 * or the player: they have their own pictures (the owner, 2026-11-24).
 */
internal val Screen.hasAmbience: Boolean
    get() = this is Screen.Live ||
        this is Screen.Movies ||
        this is Screen.Series ||
        this == Screen.Dvr ||
        this is Screen.Search

/** The tab a screen comes under in the top bar, if any. */
private val Screen.tab: Tab?
    get() = when (this) {
        is Screen.MovieDetails -> Tab.MOVIES
        is Screen.SeriesDetails -> Tab.SERIES
        is Screen.Person -> tab
        is Screen.MoreLike -> tab
        is Screen.TmdbTitle -> tab
        else -> null
    }

@Composable
private fun ScreenBody(screen: Screen) {
    when (screen) {
        Screen.Welcome -> WelcomeScreen()
        Screen.Home -> HomeScreen()
        is Screen.Live -> LiveScreen(screen.filter, screen.guide)
        is Screen.Movies -> VodBrowseScreen(CAT_MOVIE, screen.view)
        is Screen.Series -> VodBrowseScreen(CAT_SERIES, screen.view)
        Screen.Dvr -> DvrScreen()
        is Screen.MovieDetails -> MovieDetailsScreen(screen)
        is Screen.SeriesDetails -> SeriesDetailsScreen(screen)
        is Screen.Person -> PersonScreen(screen)
        is Screen.MoreLike -> MoreLikeScreen(screen)
        is Screen.TmdbTitle -> TmdbTitleScreen(screen)
        is Screen.VodPlayer -> VodPlayerScreen(screen)
        is Screen.Search -> SearchScreen(screen.query)
        is Screen.Player -> PlayerScreen(screen)
        Screen.Settings -> SettingsScreen()
        Screen.Playlists -> PlaylistsScreen()
        is Screen.PlexSignIn -> PlexSignInScreen(screen.firstRun)
        is Screen.Categories -> CategoriesScreen(screen.playlistId, screen.firstRun)
        Screen.PlaybackSettings -> PlaybackSettingsScreen()
        Screen.Appearance -> AppearanceScreen()
        Screen.MiscSettings -> MiscSettingsScreen()
        Screen.Backup -> BackupScreen()
        Screen.About -> AboutScreen()
        Screen.Licences -> LicencesScreen()
    }
}

/** Owns the back stack for the activity's lifetime and releases every screen (and the player) with it. */
class RootViewModel : ViewModel() {
    var navigator by mutableStateOf<Navigator?>(null)

    /** The last crash's report has been seen (and dealt with) this time. */
    var crashSeen by mutableStateOf(false)

    /** Chosen after a crash: start without updating the playlist or opening the last channel, in case that crashed. */
    var safeStart = false

    override fun onCleared() {
        navigator?.clear()
    }
}
