package com.biskyt.myplexplayer.ui.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.state.rememberPresentationState
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.container
import com.biskyt.myplexplayer.core.player.OverlayState
import com.biskyt.myplexplayer.core.player.RemoteKey
import com.biskyt.myplexplayer.core.player.isMedia
import com.biskyt.myplexplayer.core.player.passedOnByPanels
import com.biskyt.myplexplayer.data.PicturePlace
import com.biskyt.myplexplayer.data.Settings
import com.biskyt.myplexplayer.data.programmeTitle
import com.biskyt.myplexplayer.player.MatchFrameRate
import com.biskyt.myplexplayer.player.PlaybackError
import com.biskyt.myplexplayer.player.displayAddress
import com.biskyt.myplexplayer.ui.LocalNavigator
import com.biskyt.myplexplayer.ui.Screen
import com.biskyt.myplexplayer.ui.appViewModel
import com.biskyt.myplexplayer.ui.common.AppIcons
import com.biskyt.myplexplayer.ui.common.ChannelLogo
import com.biskyt.myplexplayer.ui.common.Clock
import com.biskyt.myplexplayer.ui.common.FlashLabel
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.ItemActionsPanel
import com.biskyt.myplexplayer.ui.common.LocalOverVideo
import com.biskyt.myplexplayer.ui.common.LocalTouch
import com.biskyt.myplexplayer.ui.common.Muted
import com.biskyt.myplexplayer.ui.common.PillButton
import com.biskyt.myplexplayer.ui.common.ProgrammeAbout
import com.biskyt.myplexplayer.ui.common.ProgressLine
import com.biskyt.myplexplayer.ui.common.StatusLook
import com.biskyt.myplexplayer.ui.common.TvCard
import com.biskyt.myplexplayer.ui.common.Vpn
import com.biskyt.myplexplayer.ui.common.VpnStatus
import com.biskyt.myplexplayer.ui.common.digit
import com.biskyt.myplexplayer.ui.common.formatRuntime
import com.biskyt.myplexplayer.ui.common.formatTime
import com.biskyt.myplexplayer.ui.common.ignoreHeldSelect
import com.biskyt.myplexplayer.ui.common.isChannelDown
import com.biskyt.myplexplayer.ui.common.isChannelUp
import com.biskyt.myplexplayer.ui.common.onAnyTouch
import com.biskyt.myplexplayer.ui.common.onPlainTap
import com.biskyt.myplexplayer.ui.common.rememberFirstFocus
import com.biskyt.myplexplayer.ui.common.rememberMinuteClock
import com.biskyt.myplexplayer.ui.common.rememberVpn
import com.biskyt.myplexplayer.ui.phone.PhoneLiveControls
import com.biskyt.myplexplayer.ui.phone.phoneVideoTaps
import com.biskyt.myplexplayer.ui.theme.LocalAccent
import com.biskyt.myplexplayer.ui.theme.LocalFormFactor
import com.biskyt.myplexplayer.ui.theme.Palette

@Composable
fun PlayerScreen(screen: Screen.Player) {
    val appContext = LocalContext.current.applicationContext
    val vm = appViewModel { PlayerViewModel(it, appContext, screen) }
    vm.nowNext.PauseWhenHidden()
    PlayerFrame(
        vm,
        controls = { buttons, root -> LiveControls(vm, buttons, root) },
        extras = {
            if (vm.numberEntry.typed.isNotEmpty()) FlashLabel(vm.numberEntry.typed, Modifier.align(Alignment.TopEnd))
            // MyPlexPlayer's own: with the controls, whether this channel is recording (Plex's DVR). On a phone, under
            // the controls' top row.
            if (vm.overlay == OverlayState.CONTROLS) {
                val top = if (LocalFormFactor.current.isTv) 27.dp else 64.dp
                RecordingBadge(vm.channel, Modifier.align(Alignment.TopCenter).padding(top = top))
            }
        }
    )
    if (vm.overlay == OverlayState.GUIDE) GuidePanel(vm)
    if (vm.startChoice && vm.sheet == null && vm.overlay != OverlayState.GUIDE && vm.error == null) StartChoice(vm)
}

/** A channel that records now: watch it live (focused, and what Back keeps) or from the start of the recording. */
@Composable
private fun StartChoice(vm: PlayerViewModel) {
    val actions = listOf(
        ItemAction.Run(stringResource(R.string.dvr_watch_live), run = vm::watchLive),
        ItemAction.Run(stringResource(R.string.dvr_watch_from_start), run = vm::watchFromStart)
    )
    ItemActionsPanel(vm.channel?.name.orEmpty(), actions, onDismiss = vm::watchLive)
}

/**
 * The video with everything common to live and on-demand playback: keys, the loading and error states, flash
 * messages, side sheets, and stopping when the app is left. [controls] draws the overlay shown on OK.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerFrame(
    vm: PlaybackViewModel,
    controls: @Composable (buttons: FocusRequester, root: FocusRequester) -> Unit,
    extras: @Composable BoxScope.() -> Unit = {}
) {
    val nav = LocalNavigator.current
    val root = remember { FocusRequester() }
    val buttons = remember { FocusRequester() }
    var videoFocused by remember { mutableStateOf(false) }
    val acted = remember { arrayOfNulls<Key>(1) }
    // A State, read only where it is used (the clock's row, the picture's layout), so that a settings write does not
    // recompose the frame.
    val container = LocalContext.current.container
    val settings = remember { container.settings.settings }.collectAsState(initial = null)
    // A phone or an unfolded foldable (the owner, 2026-11-25): its own controls, with their own Back, clock and taps.
    val tv = LocalFormFactor.current.isTv

    if (vm.exit) {
        LaunchedEffect(Unit) { nav.pop() }
        return
    }
    BackHandler { vm.back() }
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        view.keepScreenOn = true
        // Leaving the app (Home button) stops playback instead of streaming in the background.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> vm.onAppHidden()
                Lifecycle.Event.ON_START -> vm.onAppShown()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            view.keepScreenOn = false
            // Another screen opened over the player (e.g. from the More menu): stop as when leaving the app. Coming
            // back adds the observer again, and its ON_START starts playback again.
            if (!vm.exit && !vm.released) vm.onAppHidden()
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(root)
            .onFocusChanged { videoFocused = it.isFocused }
            .wakeKeys(vm)
            // A fresh press is a press of its own, even if the last one's release went to another window (a panel),
            // or a button took it.
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) acted[0] = null
                false
            }
            .onKeyEvent { e -> playerKey(e, vm, buttons, videoFocused, acted) }
            .focusable()
            // Touch: any touch keeps the controls up; a tap on the video itself shows or hides them.
            .onAnyTouch {
                vm.wake()
                if (vm.overlay == OverlayState.CONTROLS) vm.showControls(keepOverlay = true)
            }
            .videoTaps(vm, tv)
    ) {
        vm.engine?.let { engine ->
            val presentation = rememberPresentationState(engine.player)
            val top = { !tv && settings.value?.picturePlace == PicturePlace.TOP }
            PlayerSurface(
                player = engine.player,
                surfaceType = SURFACE_TYPE_SURFACE_VIEW,
                modifier = Modifier.picture(vm.picture, presentation.videoSizeDp, top = top)
            )
            // Over the picture's area, so picture subtitles land where the stream puts them; within the screen, so a
            // zoomed picture doesn't push them off it. Under a picture at the top of a phone, text goes in the black space.
            Subtitles(engine.player) { below ->
                Modifier.picture(vm.picture, presentation.videoSizeDp, onScreen = true, below = below, top = top)
            }
        }
        // On a phone, under the play button in the middle of the controls.
        WaitingLabel(vm, Modifier.align(Alignment.Center).then(if (tv) Modifier else Modifier.padding(top = 140.dp)))
        vm.error?.let { ErrorBox(it, vm) }
        if (vm.overlay == OverlayState.CONTROLS) ControlsOverlay(vm, tv, videoFocused, settings) { controls(buttons, root) }
        // On a phone, under the controls' top row (its Back and title), where the Recording badge goes too.
        vm.message?.let { FlashLabel(it, Modifier.align(Alignment.TopCenter).padding(top = if (tv) 0.dp else FLASH_PHONE_TOP)) }
        extras()
        // Over everything, and a tap on it only lights the screen again.
        if (vm.dimmed) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = DIM_ALPHA)).onPlainTap {})
    }
    vm.sheet?.let { PlayerSheet(it, vm) }
    FocusFollowsOverlay(vm, root)
    MatchFrameRate(vm.engine?.player) { settings.value?.matchFrameRate == true }
}

/**
 * Taps on the video: on a TV with touch, a tap shows or hides the controls; on a phone, a double tap skips too (see
 * phoneVideoTaps).
 */
@Composable
private fun Modifier.videoTaps(vm: PlaybackViewModel, tv: Boolean): Modifier = if (tv) onPlainTap(vm::tapVideo) else phoneVideoTaps(vm)

/**
 * The [controls] over the video. On a TV, the clock and status at the top right too, and on a TV with touch a Back
 * button. A phone's controls draw their own Back, clock and status, from [settings].
 */
@Composable
private fun BoxScope.ControlsOverlay(
    vm: PlaybackViewModel,
    tv: Boolean,
    videoFocused: Boolean,
    settings: State<Settings?>,
    controls: @Composable () -> Unit
) {
    if (!tv) {
        CompositionLocalProvider(LocalPlayerSettings provides settings, content = controls)
        return
    }
    // With the video focused (Up from the buttons), left and right skip: the bar shows its handle (no remote: none).
    CompositionLocalProvider(LocalBarSelected provides (videoFocused && !LocalTouch.current), content = controls)
    ClockAndStatus(settings, Modifier.align(Alignment.TopEnd).padding(top = 27.dp, end = 56.dp))
    // A touch screen has no remote with a Back button in reach: this goes back to the list.
    if (LocalTouch.current) {
        RoundButton(
            AppIcons.Back,
            stringResource(R.string.player_back),
            modifier = Modifier.align(Alignment.TopStart).padding(24.dp),
            onClick = vm::stop
        )
    }
}

/** The settings, for the phone's controls (their skip times, status and clock): read from the player's one collector. */
internal val LocalPlayerSettings = staticCompositionLocalOf<State<Settings?>> { mutableStateOf(null) }

/**
 * "Loading…" while a stream loads; "Tuning…" while a channel is tuned (until its picture starts); "Reconnecting…" while
 * one that failed opens again, over its last picture.
 */
@Composable
private fun WaitingLabel(vm: PlaybackViewModel, modifier: Modifier) {
    if ((vm.buffering || vm.tuning || vm.reconnecting) && vm.error == null) {
        val label = when {
            vm.tuning -> R.string.player_tuning
            vm.reconnecting -> R.string.player_reconnecting
            else -> R.string.common_loading
        }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.titleLarge,
            modifier = modifier
        )
    }
}

/**
 * The time over the video while the controls show, and before it, as the top bar shows it: with the setting "Warn if
 * VPN is not connected", whether a VPN is connected (the owner, 2026-11-12).
 */
@Composable
internal fun ClockAndStatus(settings: State<Settings?>, modifier: Modifier = Modifier, phone: Boolean = false) {
    // Watched only while it shows, as in the top bar (VpnMonitor, ExternalIp).
    ClockRow(rememberVpn(settings.value), modifier, phone)
}

/**
 * The clock's panel: the status smaller and dimmer than the time, so the time stands out, with a thin line between
 * them (the owner, 2026-11-13). On a [phone], with no panel or line: they sit in the controls' top row.
 */
@Composable
internal fun ClockRow(vpn: Vpn?, modifier: Modifier = Modifier, phone: Boolean = false) {
    val panel = modifier.clip(RoundedCornerShape(9.dp)).background(PanelShade).padding(horizontal = 14.dp, vertical = 6.dp)
    Row(
        if (phone) modifier else panel,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (phone) 10.dp else 12.dp)
    ) {
        vpn?.let {
            VpnStatus(it, StatusLook.Player)
            if (!phone) Box(Modifier.width(1.dp).height(24.dp).background(Palette.text.copy(alpha = DIVIDER_ALPHA)))
        }
        if (phone) {
            Clock(Modifier, LocalTextStyle.current.merge(PhoneClock), Palette.text)
        } else {
            Clock(Modifier, MaterialTheme.typography.headlineSmall, Palette.text)
        }
    }
}

/** The phone's clock: 15, extra bold. */
private val PhoneClock = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)

private const val DIVIDER_ALPHA = 0.25f

/** A flash message's room above it on a phone: with its own 40, it starts 64 down, as the Recording badge does. */
private val FLASH_PHONE_TOP = 24.dp

/** How dark the paused screen goes when it dims. */
private const val DIM_ALPHA = 0.85f

private val volumeKeys = setOf(Key.VolumeUp, Key.VolumeDown, Key.VolumeMute)

/**
 * Every key pressed on the player puts off dimming the paused screen. On a dimmed screen, the whole press (down to up,
 * so its release doesn't press a button either) only lights it again; the media and volume buttons also do their
 * job, so play plays straight away.
 */
@Composable
private fun Modifier.wakeKeys(vm: PlaybackViewModel): Modifier {
    val swallowing = remember { arrayOfNulls<Key>(1) }
    return onPreviewKeyEvent { e ->
        // A fresh press is a press of its own, even if the last swallowed one's release went to another window.
        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) swallowing[0] = null
        when {
            e.key == swallowing[0] -> { // its release, or held
                if (e.type == KeyEventType.KeyUp) swallowing[0] = null
                true
            }
            e.type != KeyEventType.KeyDown -> false
            vm.dimmed && remoteKey(e.key)?.isMedia != true && e.key !in volumeKeys -> {
                swallowing[0] = e.key
                vm.wake()
                true
            }
            else -> {
                vm.wake()
                false
            }
        }
    }
}

/** Focus goes back to the video when nothing's over it (play/pause is the controls' own: see [ControlsBar]). */
@Composable
private fun FocusFollowsOverlay(vm: PlaybackViewModel, root: FocusRequester) {
    // Not as a panel closes: focus is still where it was before it opened (see ControlsBar).
    LaunchedEffect(vm.overlay, vm.controlsFocus) {
        val toButtons = vm.overlay == OverlayState.CONTROLS && vm.controlsFocus != PlaybackViewModel.ControlsFocus.VIDEO
        if (vm.sheet == null && vm.overlay != OverlayState.GUIDE && !toButtons) runCatching { root.requestFocus() }
    }
}

/**
 * A remote key on its way out of the controls: while a control button has focus the D-pad and OK belong to it; every
 * other key (channel, digits, media) still works. The release of a press the player acted on ([acted]) is the
 * player's too, else the TV acts on it (the Options button's, with focus moved to More, would open the TV's menu).
 */
private fun playerKey(e: KeyEvent, vm: PlaybackViewModel, buttons: FocusRequester, videoFocused: Boolean, acted: Array<Key?>): Boolean =
    when {
        // Back is the player's whole press, acting once on release as the system's Back does (held, it doesn't stop
        // playback too): left to Compose, its press would first move focus out of the buttons, to the bar.
        e.key == Key.Back -> true.also { if (e.type == KeyEventType.KeyUp) vm.back() }
        e.type == KeyEventType.KeyUp -> (e.key == acted[0]).also { acted[0] = null }
        e.type != KeyEventType.KeyDown -> false
        // A key with Ctrl, Alt or Meta is a keyboard shortcut, not a player key: Ctrl+X does not stop playback.
        e.isCtrlPressed || e.isAltPressed || e.isMetaPressed -> false
        else -> (videoFocused || e.key !in buttonKeys) && handleKey(e, vm, buttons).also { if (it) acted[0] = e.key }
    }

/** Remote keys on the video: left/right skip (and scrub, held), down with controls showing moves into the buttons. */
private fun handleKey(e: KeyEvent, vm: PlaybackViewModel, buttons: FocusRequester): Boolean {
    if (vm.overlay == OverlayState.CONTROLS && e.key == Key.DirectionDown && !vm.upDownZaps) {
        return runCatching { buttons.requestFocus() }.isSuccess
    }
    val key = remoteKey(e.key)
    if (key != null) return vm.onKey(key, repeat = e.nativeKeyEvent.repeatCount)
    val digit = e.key.digit() ?: return false
    return vm.onKey(RemoteKey.DIGIT, digit)
}

private fun remoteKey(key: Key): RemoteKey? = when (key) {
    Key.DirectionLeft -> RemoteKey.LEFT
    Key.DirectionRight -> RemoteKey.RIGHT
    Key.DirectionUp -> RemoteKey.UP
    Key.DirectionDown -> RemoteKey.DOWN
    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> RemoteKey.OK
    Key.Info -> RemoteKey.INFO
    // A keyboard's Space and X work as the media buttons do (the owner, 2026-11-13). They also work in a panel and on
    // a dimmed screen.
    Key.MediaPlayPause, Key.Spacebar -> RemoteKey.PLAY_PAUSE
    Key.MediaPlay -> RemoteKey.PLAY
    Key.MediaPause -> RemoteKey.PAUSE
    Key.MediaStop, Key.X -> RemoteKey.STOP
    Key.MediaRewind -> RemoteKey.REWIND
    Key.MediaFastForward -> RemoteKey.FAST_FORWARD
    Key.Guide -> RemoteKey.GUIDE
    Key.Menu -> RemoteKey.MENU
    else -> when {
        key.isChannelUp() -> RemoteKey.CHANNEL_UP
        key.isChannelDown() -> RemoteKey.CHANNEL_DOWN
        else -> null
    }
}

/**
 * The remote's buttons inside a panel over the video (a window of its own, so they'd never reach the player) that it
 * passes on to the player ([passedOnByPanels]): the media buttons, Guide and Menu, which open their panel in this one's
 * place or close it. A button the player doesn't act on when pressed is left to the TV (Guide on a film: the TV's
 * own), the whole press; one it acts on is kept, the whole press, ahead of the panel's own buttons.
 */
@Composable
internal fun Modifier.panelKeys(vm: PlaybackViewModel): Modifier {
    // The buttons held now that are kept, decided as each is pressed (what it does may change what the player acts on,
    // e.g. close this panel). The rest of a press that opened this panel never gets here (see ignoreHeldButtons).
    val kept = remember { mutableSetOf<Key>() }
    return onAnyTouch(vm::wake).onPreviewKeyEvent { e ->
        if (e.type == KeyEventType.KeyDown) vm.wake() // any key or touch puts off dimming the paused screen
        val key = remoteKey(e.key)?.takeIf { it.passedOnByPanels } ?: return@onPreviewKeyEvent false
        val repeat = e.nativeKeyEvent.repeatCount
        if (e.type == KeyEventType.KeyDown && repeat == 0) if (vm.actsOn(key)) kept += e.key else kept -= e.key
        if (e.key !in kept) return@onPreviewKeyEvent false
        if (e.type == KeyEventType.KeyDown) vm.onKey(key, repeat = repeat) else kept -= e.key
        true
    }
}

@Composable
private fun LiveControls(vm: PlayerViewModel, buttons: FocusRequester, root: FocusRequester) {
    // A phone's controls, with their Back and clock even before the channel is known (or when it is not found).
    if (!LocalFormFactor.current.isTv) return PhoneLiveControls(vm)
    val ch = vm.channel ?: return
    LaunchedEffect(ch.streamId) { vm.nowNext.request(ch.streamId) }
    val nn = vm.nowNext.entries[ch.streamId]
    val details = vm.nowDetails
    val accent = LocalAccent.current
    val now by rememberMinuteClock()
    ControlsPanel {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            ChannelLogo(ch.logoUrl, ch.name, 110.dp, 66.dp)
            Column(Modifier.weight(1f)) {
                Muted(ch.numberAndName())
                Text(
                    nn?.now?.let { programmeTitle(it.title) } ?: ch.name,
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                details?.let { ProgrammeAbout(it, maxLines = 2) }
            }
            nn?.next?.let { next ->
                Column(Modifier.width(320.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(R.string.player_up_next, formatTime(next.startMs)),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.color
                    )
                    Text(
                        programmeTitle(next.title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        nn?.now?.let { current ->
            // Whole minutes, rounded up: "1 min left" until it ends (and nothing once it has, until the guide moves on).
            val minutesLeft = (current.stopMs - now + MINUTE_MS - 1) / MINUTE_MS
            Timeline(
                formatTime(current.startMs),
                nn.progress(now),
                formatTime(current.stopMs),
                after = if (minutesLeft > 0) stringResource(R.string.common_time_left, formatRuntime((minutesLeft * 60).toInt())) else null
            )
        }
        ControlsBar(vm, buttons, root) {
            PillButton(stringResource(R.string.player_channel_guide), vm::openGuide)
        }
    }
}

private val PANEL_FADE = 80.dp

private const val MINUTE_MS = 60_000L

/**
 * Behind the controls (and the clock, and the Recording badge beside it): dark enough for text over a bright picture,
 * light enough to see it through.
 */
internal val PanelShade = Color(0xBF080A0D)

/** Whether the remote is on the progress bar (the video has focus, so left and right skip): a film's shows its handle. */
internal val LocalBarSelected = compositionLocalOf { false }

/** The shaded panel at the bottom of the video that holds the controls. */
@Composable
internal fun ControlsPanel(content: @Composable ColumnScope.() -> Unit) {
    val fadePx = with(LocalDensity.current) { PANEL_FADE.toPx() }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                .onPlainTap {} // a tap beside a button keeps the controls up, rather than hiding them
                // Fades in above the top line, then dark behind every line however tall the controls are, so the text
                // reads over a bright picture too.
                .background(Brush.verticalGradient(listOf(Color.Transparent, PanelShade), endY = fadePx))
                .padding(start = 56.dp, end = 56.dp, top = PANEL_FADE, bottom = 36.dp)
        ) {
            CompositionLocalProvider(LocalOverVideo provides true) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
            }
        }
    }
}

/** Start time, the [SeekBar], end time, and [after] it when given. */
@Composable
internal fun Timeline(
    start: String,
    fraction: Float,
    end: String,
    scrub: Float? = null,
    handle: Boolean = false,
    after: String? = null,
    onSeek: ((Float) -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Muted(start)
        SeekBar(fraction, scrub, handle, onSeek, Modifier.weight(1f))
        Muted(end)
        after?.let { Muted(it) }
    }
}

/**
 * The progress bar: while scrubbing, a marker at [scrub] (the same scale as [fraction]), else at [fraction] when
 * [handle] (the bar is selected). Touch: a tap or a drag along it ([onSeek]) picks where to play from.
 */
@Composable
internal fun SeekBar(fraction: Float, scrub: Float?, handle: Boolean, onSeek: ((Float) -> Unit)?, modifier: Modifier) {
    // A taller strip than the bar, for fingers.
    val latest by rememberUpdatedState(onSeek)
    val seek = if (onSeek == null) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            detectTapGestures { latest?.invoke(it.x / size.width) }
        }.pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ -> latest?.invoke(change.position.x / size.width) }
        }
    }
    Box(modifier.then(seek).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        ProgressLine(fraction, Modifier.fillMaxWidth(), height = 6.dp, marker = scrub ?: fraction.takeIf { handle })
    }
}

/**
 * The row of buttons under the video: [leading] on the left, play controls in the middle, tracks and more on the right.
 * Play/pause ([buttons]) takes focus as the controls come up (unless they came up for skipping).
 */
@Composable
internal fun ControlsBar(
    vm: PlaybackViewModel,
    buttons: FocusRequester,
    root: FocusRequester,
    leading: @Composable RowScope.() -> Unit = {}
) {
    val more = remember { FocusRequester() }
    // As they come up (when what's playing is known), and on the Options button (More), also as it closes a panel. Not
    // as a panel closes otherwise: focus is still on the button that opened it, and stays there (the owner, 2026-11-06).
    LaunchedEffect(vm.controlsFocus, vm.optionsPresses) {
        if (vm.sheet != null) return@LaunchedEffect
        when (vm.controlsFocus) {
            PlaybackViewModel.ControlsFocus.PLAY_PAUSE -> runCatching { buttons.requestFocus() }
            PlaybackViewModel.ControlsFocus.MORE -> runCatching { more.requestFocus() }
            PlaybackViewModel.ControlsFocus.VIDEO -> Unit
        }
    }
    Layout(
        content = {
            ButtonRow(leading)
            // Play/pause between the skips, the middle of these: Stop goes after them, on its own.
            ButtonRow {
                RoundButton(AppIcons.Rewind, stringResource(R.string.common_skip_back)) { vm.onKey(RemoteKey.LEFT) }
                RoundButton(
                    if (vm.isPlaying) AppIcons.Pause else AppIcons.Play,
                    stringResource(if (vm.isPlaying) R.string.player_pause else R.string.common_play),
                    large = true,
                    modifier = Modifier.focusRequester(buttons)
                ) { vm.togglePlayPause() }
                RoundButton(AppIcons.Forward, stringResource(R.string.common_skip_forward)) { vm.onKey(RemoteKey.RIGHT) }
            }
            RoundButton(AppIcons.Stop, stringResource(R.string.player_stop)) { vm.stop() }
            ButtonRow {
                PillButton(stringResource(R.string.player_audio), { vm.sheet = PlaybackViewModel.Sheet.AUDIO })
                PillButton(stringResource(R.string.player_subtitles), { vm.sheet = PlaybackViewModel.Sheet.SUBTITLES })
                PillButton(stringResource(R.string.player_more), vm::openMore, Modifier.focusRequester(more))
            }
        },
        // The OK that brought the controls up is still down: its release (and repeats) mustn't press play/pause too.
        Modifier.ignoreHeldSelect().onPreviewKeyEvent { e ->
            val upDown = e.key == Key.DirectionUp || e.key == Key.DirectionDown
            when {
                e.type != KeyEventType.KeyDown -> false
                // Up and down change channel, if set to, wherever focus is.
                upDown && vm.upDownZaps -> vm.onKey(if (e.key == Key.DirectionUp) RemoteKey.UP else RemoteKey.DOWN)
                else -> {
                    // Moving between the buttons keeps the controls up.
                    vm.showControls(keepOverlay = true)
                    // Up from the buttons returns to the video, where left/right skip again.
                    e.key == Key.DirectionUp && runCatching { root.requestFocus() }.isSuccess
                }
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        val height = placeables.maxOf { it.height }
        val xs = controlsX(width, BUTTON_GAP.roundToPx(), placeables.map { it.width })
        layout(width, height) {
            // (Relative: mirrored for right-to-left languages, as the rows inside are.)
            placeables.forEachIndexed { i, p -> p.placeRelative(xs[i], (height - p.height) / 2) }
        }
    }
}

/**
 * Where the controls' four groups start across [width], from their [widths]: the left buttons, the skips around
 * play/pause, Stop, and the right buttons. Play/pause in the middle, or as near as the groups either side leave room for; with no room, one
 * after another (the last cut off at the edge, as a row is), never over each other.
 */
internal fun controlsX(width: Int, gap: Int, widths: List<Int>): IntArray {
    val (start, middle, stop) = widths
    val end = widths[3]
    val x = ((width - middle) / 2).coerceAtMost(width - end - gap - stop - gap - middle).coerceAtLeast(start + gap)
    val stopX = x + middle + gap
    return intArrayOf(0, x, stopX, maxOf(width - end, stopX + stop + gap))
}

@Composable
private fun ButtonRow(content: @Composable RowScope.() -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP), content = content)

private val BUTTON_GAP = 12.dp

/**
 * A round button with an icon ([large]: play/pause), filled with the accent colour only while it has focus, as all the
 * player's buttons are (the owner, 2026-11-11: play/pause was always filled).
 */
@Composable
private fun RoundButton(icon: ImageVector, label: String, large: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TvCard(onClick = onClick, modifier = modifier, shape = CircleShape, color = Palette.surfaceHigh, fill = true) {
        Icon(icon, label, modifier = Modifier.padding(if (large) 18.dp else 14.dp).size(24.dp))
    }
}

@Composable
private fun ErrorBox(error: PlaybackError, vm: PlaybackViewModel) {
    val retry = rememberFirstFocus(error)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.width(560.dp)
        ) {
            Text(error.message, style = MaterialTheme.typography.titleLarge)
            error.reason?.let { Muted(it, maxLines = 4) }
            // The address, so that the viewer can report it. It is not translated, and the login in it is hidden.
            error.address?.let { Muted(displayAddress(it), maxLines = 3) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(stringResource(R.string.common_retry), vm::retry, retry)
                PillButton(stringResource(R.string.player_back), vm::stop)
            }
        }
    }
}

/** Keys a focused control button handles itself. */
private val buttonKeys =
    setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown, Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
