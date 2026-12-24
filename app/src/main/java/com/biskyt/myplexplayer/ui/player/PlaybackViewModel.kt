package com.biskyt.myplexplayer.ui.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import com.biskyt.myplexplayer.AppContainer
import com.biskyt.myplexplayer.R
import com.biskyt.myplexplayer.appString
import com.biskyt.myplexplayer.core.player.KeyActionMapper
import com.biskyt.myplexplayer.core.player.NetworkReturn
import com.biskyt.myplexplayer.core.player.OverlayState
import com.biskyt.myplexplayer.core.player.PlayerAction
import com.biskyt.myplexplayer.core.player.RemoteKey
import com.biskyt.myplexplayer.core.player.scrubTarget
import com.biskyt.myplexplayer.core.plex.PlexMediaInfo
import com.biskyt.myplexplayer.data.Settings
import com.biskyt.myplexplayer.data.db.ChannelProgramme
import com.biskyt.myplexplayer.player.PlaybackEngine
import com.biskyt.myplexplayer.player.PlaybackError
import com.biskyt.myplexplayer.player.explainFailure
import com.biskyt.myplexplayer.player.isPassing
import com.biskyt.myplexplayer.ui.common.ItemAction
import com.biskyt.myplexplayer.ui.common.OptionPlace
import com.biskyt.myplexplayer.ui.common.formatDuration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What every player screen shares, live TV or on demand: the engine, the overlay and side sheets, remote keys,
 * skipping, retries and stopping when the app goes to the background.
 */
abstract class PlaybackViewModel(protected val c: AppContainer, private val appContext: Context) : ViewModel() {
    var engine by mutableStateOf<PlaybackEngine?>(null)
        private set
    var overlay by mutableStateOf(OverlayState.CONTROLS)
        protected set
    var isPlaying by mutableStateOf(true)
        private set
    var buffering by mutableStateOf(true)
        private set
    var error by mutableStateOf<PlaybackError?>(null)
        private set

    /** A channel being tuned (a Plex tuner is slow to lock): "Tuning…" shows until the picture starts. */
    var tuning by mutableStateOf(false)
        protected set

    /**
     * Shows the error [message] ([failureMessage] when there is none to tell), and why it happened ([reason]). For a stream
     * that failed, [url] is its address: the error shows it, and the reason names its server.
     */
    protected fun fail(message: String? = null, reason: String? = null, url: String? = null) {
        cancelRetry() // a try still waiting would open the stream again over the error (MyPlexPlayer's review)
        error = PlaybackError(message ?: appString(failureMessage), reason, url)
        tuning = false
        wake() // an error isn't left under the dimming
    }
    var message by mutableStateOf<String?>(null)
        private set
    var tracks by mutableStateOf(Tracks.EMPTY)
        private set
    var audioLabel by mutableStateOf("")
        private set
    var picture by mutableStateOf(PictureMode.FIT)

    /** Which side sheet is open over the video (null = none). */
    var sheet by mutableStateOf<Sheet?>(null)

    /** The More menu's option used last: back from the panel it opened, More has it focused again. */
    var moreUsed by mutableStateOf<OptionPlace?>(null)

    /** Opens the More menu afresh, on its first option. */
    fun openMore() {
        moreUsed = null
        sheet = Sheet.MORE
    }

    /** Back on a sheet: one that More opened goes back to More (the owner, 2026-11-26: as every panel does); others close. */
    fun sheetBack() {
        sheet = if (sheet?.fromMore == true) Sheet.MORE else null
    }

    /** The programme the About sheet tells of (live TV's, on now). */
    open val about: ChannelProgramme? get() = null

    /** Set when playback should end and the screen close. */
    var exit by mutableStateOf(false)
        private set

    /** The side sheets; [fromMore]: opened from More, so Back goes back to it. */
    enum class Sheet(val fromMore: Boolean = false) {
        AUDIO,
        SUBTITLES,
        MORE,
        ABOUT(fromMore = true),
        INFO(fromMore = true)
    }

    /**
     * What can be done with what's playing, at the top of the More menu; read while drawing it, so labels follow state
     * (e.g. "Remove from favourites"). A screen opened from it stops playback until Back, like leaving the app.
     */
    open fun menuActions(): List<ItemAction> = emptyList()

    /** The More menu's title: what is playing (a film's or an episode's name); null for "More". */
    open fun menuTitle(): String? = null

    /** The video decoder playing the stream (for Playback info). */
    var videoDecoder by mutableStateOf<String?>(null)
        private set

    /** How what's playing reaches the player, for Playback info (on-demand: as the file, or streamed by the server). */
    protected open val playsHow: String? get() = null

    /** The file playing, for Playback info's File line (Plex only). */
    protected open val media: PlexMediaInfo? get() = null

    /** The Playback info panel's lines, as playback stands now, with the [screen]'s mode. */
    fun info(screen: ScreenInfo? = null): List<String> = playbackInfo(
        tracks,
        playsHow,
        media?.let { fileLine(appContext, it.sizeBytes, it.bitrateKbps) },
        videoDecoder,
        audioLabel,
        engine?.droppedFrames(),
        engine?.downloadRate?.recentBps(),
        engine?.downloadRate?.averageBps(),
        screen?.line(),
    ) +
        listOfNotNull(engine?.player?.totalBufferedDuration?.let(::bufferLine))

    /** Before an action replaces the player with another screen (e.g. saves how far a movie got). */
    open fun beforeLeaving() = Unit

    /** True once the screen has gone for good and the player was released. */
    var released = false
        private set

    protected lateinit var settings: Settings

    // The remote works from the start, with the usual skips, until the settings are read (the owner, 2026-11-23: Back
    // and the channel buttons while a stream is still loading).
    private var mapper = mapperFor(Settings())
    private var hideJob: Job? = null
    private var dimJob: Job? = null
    private var messageJob: Job? = null

    // The retries of a stream that fails.
    private var retryJob: Job? = null
    private val failures = FailureRun(MAX_RETRIES)
    private val retries get() = failures.retries

    /**
     * Whether the last failure fell behind live TV's window: [reconnect] then moves back into it (see [reopenLive]). The
     * network's return keeps it, so that a recording watched from its start goes back into what the stream holds.
     */
    protected var behind = false
        private set

    // How long the stream has played since its last failure: once it has really played a while, failures get fresh
    // retries; one that starts and fails again straight away would otherwise retry for ever ("Loading…", blank…).
    private var playedMs = 0L
    private var playingSince = 0L

    /** Whether the stream has played at all yet. (A test's stream never plays, so a test can set it.) */
    internal var hasPlayed = false

    /** Live TV zaps with up/down and has a guide; on-demand video doesn't. */
    protected abstract val isLive: Boolean

    /** Shown when a stream keeps failing. */
    @get:StringRes protected abstract val failureMessage: Int

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // Paused, the controls stay up; playing again, they go after the usual while.
            if (!playWhenReady || overlay == OverlayState.CONTROLS) showControls(keepOverlay = true)
            // Paused by the viewer: the time with no picture stops there, so a failure after playing again has its
            // full 5 minutes (MyPlexPlayer's review, 2026-11-23).
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) failures.paused()
            wake()
        }

        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            val now = SystemClock.elapsedRealtime()
            if (playing) {
                hasPlayed = true
                tuning = false
                playingSince = now
            } else if (playingSince > 0) {
                playedMs += now - playingSince
                playingSince = 0
            }
            onPlayingChanged(playing)
        }

        override fun onPlaybackStateChanged(state: Int) {
            // Something started a stream while the app is in the background (a lookup finishing, a retry): stop it.
            // Coming back prepares it again (see onAppShown).
            if (hidden && (state == Player.STATE_BUFFERING || state == Player.STATE_READY)) {
                engine?.player?.stop()
                return
            }
            buffering = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) {
                error = null
                reconnecting = false
            }
            if (state == Player.STATE_ENDED) onEnded()
            // Paused again after a retry or a stop (which ended the countdown): the dimming counts from now. A
            // countdown already running carries on, so a stream that keeps changing state still dims.
            if (!dimmed && dimJob?.isActive != true) stayLit()
        }

        override fun onTracksChanged(t: Tracks) {
            tracks = t
            engine?.applyDefaultSubtitles(t)
            audioLabel = engine?.audioOutputLabel(t).orEmpty()
        }

        override fun onPlayerError(e: PlaybackException) {
            // A late error, after Back or Home (see cancelRetry): nothing is tried again.
            if (exit || hidden || engine == null) return
            // A failure retrying can't mend, or a stream that failed again after a retry before it ever played, may
            // play another way.
            if (playAnotherWay(e) || engine?.retryAsHls(e) == true || (!hasPlayed && retries.used > 0 && tryOtherFormat())) return
            // Streams drop out now and then; retry a few times before showing an error.
            val played = playedSinceFailure()
            playedMs = 0
            playingSince = 0
            // Live TV that has played goes on trying, as a TV does, while the feed is gone (the owner, 2026-11-23), if
            // the failure is one that passes, for a while with no picture (see keepsTrying): a session the server ended without
            // saying so (a playlist that stops) then shows an error, with Try again. One that never played (a dead
            // channel), or a refusal, gets a few tries, then says why.
            val tryAgain = failures.failed(SystemClock.elapsedRealtime(), played, isLive, hasPlayed, isPassing(e))
            if (!tryAgain) {
                reconnecting = false
                val url = engine?.currentUrl
                fail(reason = explainFailure(e, engine?.sentNothing(url) == true), url = url)
                return
            }
            // Behind the live window: the next try goes back into it (see reopenLive), after the same waits, so a stream
            // that falls behind again at once is not opened again many times a second. Anything else opens where it
            // was, so a viewer who paused live TV, or went back in it, keeps the place after a short drop-out.
            behind = e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
            if (hasPlayed) reconnecting = true
            retryJob?.cancel()
            retryJob = viewModelScope.launch {
                delay(retryDelayMs(retries.used - 1))
                reconnectIfShown()
            }
        }
    }

    /**
     * The video decoder chosen, and the sound's real format, which arrives once its output starts (after the tracks):
     * the label follows it.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private val formatListener = object : androidx.media3.exoplayer.analytics.AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            videoDecoder = decoderName
        }

        override fun onAudioInputFormatChanged(
            eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
            format: androidx.media3.common.Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            audioLabel = engine?.audioOutputLabel(playing = format).orEmpty()
        }

        // No sound any more: the label says what the track is, not the last output.
        override fun onAudioDisabled(
            eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
            decoderCounters: androidx.media3.exoplayer.DecoderCounters
        ) {
            audioLabel = engine?.audioOutputLabel().orEmpty()
        }

        // What really goes to the audio output (sent unchanged, or decoded and with how many channels).
        override fun onAudioTrackInitialized(
            eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
            audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig
        ) {
            audioLabel = engine?.audioOutputLabel(out = audioTrackConfig).orEmpty()
        }
    }

    /** Reads the settings and creates the engine; subclasses call this first when they start. */
    protected suspend fun startEngine(): PlaybackEngine {
        settings = c.settings.current()
        mapper = mapperFor(settings)
        return PlaybackEngine(appContext, settings).also {
            it.player.addListener(listener)
            it.player.addAnalyticsListener(formatListener)
            it.live = isLive
            it.onStalled = listener::onPlayerError
            // A picture came back (or with no video, the time moves): the 5 minutes with no picture start again. Play
            // time alone does not count: a frozen picture or a still time also "plays" (MyPlexPlayer's review).
            it.onMoving = failures::moving
            it.onUnsupported =
                { url -> fail(appString(R.string.player_unsupported_format), url = url.ifEmpty { null }) }
            engine = it
            if (!hidden) watchNetwork()
        }
    }

    /**
     * Opens the stream that failed again: live TV as [reopenLive] says ([behind]: it fell behind the live window),
     * anything else where it was. It is the same stream at the same address (for Plex Live TV, the same session, with
     * no new tune: a second tune can take a second tuner), never another one. The stall watch
     * starts again with it ([PlaybackEngine.reopen]). A stream that has not played yet waits [unplayedReopenMs] for its
     * first picture, if set.
     */
    protected open fun reconnect() {
        val engine = engine ?: return
        if (isLive && behind) reopenLive(engine.player)
        engine.reopen(if (hasPlayed) null else unplayedReopenMs)
    }

    /**
     * How long a reopened stream that has not played yet waits for its first picture (null: as long as its first
     * open did). A live tune that already waited long for its first picture can set a shorter wait here.
     */
    protected open val unplayedReopenMs: Long? get() = null

    /**
     * Before a live stream opens again: only one that fell behind its window ([behind]) moves, to the live point, or to
     * the start of what the stream holds if it is watched from its start ([keepsWindowStart]). Anything else stays
     * where it was.
     */
    private fun reopenLive(player: Player) {
        if (keepsWindowStart) player.seekTo(0) else player.seekToDefaultPosition()
    }

    /** Set while a stream that played is opened again after it failed: the player says so, over its last picture. */
    var reconnecting by mutableStateOf(false)
        private set

    /** Whether the network has just come back, for [networkBack]. */
    private val back = NetworkReturn<Network>()

    /**
     * The network is back (Wi-Fi again, or a cable): a stream waiting to try again tries at once. Only once Android has
     * found that the network reaches the internet, not when it first connects, and only at that change (see
     * NetworkReturn): a network that comes and goes would otherwise use up a film's few tries in seconds (MyPlexPlayer's
     * review, 2026-11-23).
     */
    private val networkBack = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) = back.lost(network)

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (!back.changed(network, capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))) return
            // On the network's thread: a look first, so that no coroutine starts when no try waits, and again on the
            // main thread, where the tries are made.
            if (retryJob?.isActive == true) viewModelScope.launch { if (retryJob?.isActive == true) retryNow() }
        }
    }

    private fun retryNow() {
        retryJob?.cancel()
        reconnectIfShown()
    }

    /** Opens the stream again, unless it was left (Back, Home). */
    private fun reconnectIfShown() {
        if (!exit && !hidden) reconnect()
    }

    /** A try still waiting is dropped (Back, Home): it would open the stream again after it was left. */
    private fun cancelRetry() {
        retryJob?.cancel()
        reconnecting = false
    }

    private fun mapperFor(s: Settings) = KeyActionMapper(s.skipBackSec * 1_000L, s.skipForwardSec * 1_000L, s.zapWithUpDown)

    /** Forgets the previous stream's failures before playing another. */
    protected fun resetForNewStream() {
        cancelScrub()
        cancelRetry()
        error = null
        failures.reset()
        playedMs = 0
        playingSince = 0
        hasPlayed = false
    }

    private fun playedSinceFailure() = playedMs + if (playingSince > 0) SystemClock.elapsedRealtime() - playingSince else 0

    protected open fun onPlayingChanged(playing: Boolean) = Unit

    /** A live stream played from the start of its window: fallen behind it, it goes to the window's start, not live. */
    protected open val keepsWindowStart: Boolean get() = false

    /** A stream that keeps failing before it ever played may be tried another way (live TV: the other format); true if so. */
    protected open fun tryOtherFormat(): Boolean = false

    /** Whether a failure [e] that retrying can't mend is handled another way (true: the failure is left to that). */
    protected open fun playAnotherWay(e: PlaybackException): Boolean = false

    /** As the player says it started or stopped playing: tests stand in for a picture the test player can't show. */
    @VisibleForTesting
    internal fun playingChanged(playing: Boolean) = listener.onIsPlayingChanged(playing)

    /** Playback reached the end of the stream. */
    @VisibleForTesting(otherwise = VisibleForTesting.PROTECTED)
    internal open fun onEnded() = Unit

    // Live TV overrides these; on demand they do nothing.
    protected open fun zap(step: Int) = Unit

    protected open fun typeDigit(digit: Int) = Unit

    open fun openGuide() = Unit

    open fun closeGuide() {
        overlay = OverlayState.NONE
    }

    /** A remote key; [repeat] counts the repeats while it's held. */
    fun onKey(key: RemoteKey, digit: Int = 0, repeat: Int = 0): Boolean {
        // A held OK, Menu or Guide does it once (its repeats would toggle the controls, the pause, a menu or the guide);
        // one the player doesn't act on is the TV's, repeats and all. A held play/pause or stop also acts once: a
        // keyboard's Space and X repeat quickly (the owner, 2026-11-13).
        if (repeat > 0 && (key in onceKeys || (key == RemoteKey.MENU || key == RemoteKey.GUIDE) && actsOn(key))) return true
        val action = actionFor(key, digit)
        // The remote's Play or Play/Pause, from paused, also puts the controls away (the owner, 2026-11-11): first, so
        // that playing does not keep them up. Not with a panel open over them, or the channel guide. The play button on
        // screen leaves them, with focus on it, to pause again.
        val plays = action == PlayerAction.Play || action == PlayerAction.TogglePlayPause
        when {
            plays && paused && overlay == OverlayState.CONTROLS && sheet == null -> hideOverlay()
            overlay != OverlayState.NONE -> showControls(keepOverlay = true)
        }
        return perform(action, repeat)
    }

    private fun perform(action: PlayerAction, repeat: Int = 0): Boolean {
        val player = engine?.player
        when (action) {
            is PlayerAction.SeekBy -> {
                // From the media buttons with a panel open: it closes, so the play bar shows where playback goes.
                sheet = null
                if (overlay == OverlayState.GUIDE) closeGuide()
                scrub(action.ms, repeat)
            }
            is PlayerAction.Zap -> zap(action.step)
            is PlayerAction.Digit -> typeDigit(action.value)
            PlayerAction.ToggleOverlay -> if (overlay == OverlayState.NONE) showControls() else hideOverlay()
            PlayerAction.PauseAndShowControls -> {
                player?.pause()
                showControls()
            }
            PlayerAction.HideOverlay -> hideOverlay()
            PlayerAction.TogglePlayPause -> player?.let { if (it.isPlaying) it.pause() else it.play() }
            PlayerAction.Play -> player?.play()
            PlayerAction.Pause -> player?.pause()
            PlayerAction.StopAndExit -> stop()
            PlayerAction.OpenGuide -> {
                // From the Guide button with a panel open: the guide takes its place.
                sheet = null
                openGuide()
            }
            PlayerAction.CloseGuide -> closeGuide()
            PlayerAction.ShowOptions -> {
                // The controls, with More picked out (OK opens it); from the channel guide or a panel (Audio,
                // Subtitles), they take its place.
                sheet = null
                if (overlay == OverlayState.GUIDE) closeGuide()
                showControls()
                controlsFocus = ControlsFocus.MORE
                optionsPresses++ // focus goes back to More, even from another button
            }
            PlayerAction.CloseMenu -> sheet = null
            PlayerAction.None -> return false
        }
        return true
    }

    /** Whether the player acts on [key] now (else it's left to the TV: Guide on a film opens the TV's own guide). */
    fun actsOn(key: RemoteKey): Boolean = actionFor(key) != PlayerAction.None

    private fun actionFor(key: RemoteKey, digit: Int = 0) = mapper.map(key, overlay, isLive, digit, menuOpen = menuOpen)

    /** More, or playback info (opened from it): Menu closes them. */
    private val menuOpen get() = sheet == Sheet.MORE || sheet == Sheet.INFO

    /** Back closes the topmost overlay, otherwise stops playback (also safe while the player is still starting). */
    fun back() {
        if (engine == null) stop() else perform(mapper.map(RemoteKey.BACK, overlay, isLive))
    }

    /** Whether the app is in the background, where nothing may stream. */
    private var hidden = false

    /** Called when the app goes to the background / comes back: nothing is left streaming in the background. */
    open fun onAppHidden() {
        hidden = true
        cancelRetry()
        stopWatchingNetwork()
        cancelScrub()
        engine?.player?.stop()
    }

    fun onAppShown() {
        hidden = false
        watchNetwork()
        resume()
    }

    /** Back in the app: plays again what was stopped. */
    protected open fun resume() {
        engine?.player?.let {
            // Nothing in it yet (what to play is still loading, as the screen's first "shown" comes straight away):
            // prepared empty, it would end at once and close the player.
            if (it.playbackState == Player.STATE_IDLE && it.mediaItemCount > 0 && !exit) {
                engine?.reopen()
                it.play()
            }
        }
    }

    open fun stop() {
        cancelScrub()
        cancelRetry()
        engine?.player?.stop()
        exit = true
        stopWatchingNetwork()
    }

    /** Whether [networkBack] is registered: only while the player is shown and not stopped. */
    private var watchingNetwork = false

    private val connectivity by lazy(LazyThreadSafetyMode.NONE) { appContext.getSystemService(ConnectivityManager::class.java) }

    private fun watchNetwork() {
        if (watchingNetwork || exit || engine == null) return
        val connectivity = connectivity ?: return
        watchingNetwork = runCatching { connectivity.registerDefaultNetworkCallback(networkBack) }.isSuccess
    }

    /** The network is no longer watched (hidden, stopped, or the screen gone). */
    private fun stopWatchingNetwork() {
        if (!watchingNetwork) return
        watchingNetwork = false
        runCatching { connectivity?.unregisterNetworkCallback(networkBack) }
        back.clear() // nothing is told while it is not watched
    }

    fun togglePlayPause() = perform(PlayerAction.TogglePlayPause)

    /** While skipping with ◀ ▶: where playback goes once the button rests (shown on the play bar), else null. */
    var scrubMs by mutableStateOf<Long?>(null)
        private set
    private var scrubJob: Job? = null

    /**
     * The span skipping moves within, and where playback is now; null where it can't skip (e.g. most live TV).
     * On demand: the whole video.
     */
    protected open fun scrubBounds(): Pair<LongRange, Long>? {
        val p = engine?.player ?: return null
        if (!p.isCurrentMediaItemSeekable) return null
        // Short of the very end, which would end it (and close a film); unknown length: unbounded.
        val end = p.duration.takeIf { it > 0 }?.let { (it - END_MARGIN_MS).coerceAtLeast(0) } ?: Long.MAX_VALUE
        return 0L..end to p.currentPosition
    }

    /** Plays from [ms] (a point within [scrubBounds]). */
    protected open fun playFrom(ms: Long) {
        engine?.player?.seekTo(ms)
    }

    /**
     * ◀ ▶: moves the point to play from by [ms] (faster while held, [repeat]), shown on the play bar; playback only
     * jumps there once the button rests, so scrubbing through a film doesn't reload the stream at every step.
     */
    private fun scrub(ms: Long, repeat: Int) {
        val (range, now) = scrubBounds() ?: return skipUnavailable(ms)
        val target = scrubTarget(scrubMs ?: now, ms, repeat, range)
        // Live TV (and catch-up) at either end of what it can skip to, such as the present: nothing that way to skip to.
        // (Live TV that cannot skip at all has no bounds, above.)
        if (isLive && scrubMs == null && target == now) return skipUnavailable(ms)
        if (overlay == OverlayState.NONE) showControls(forSkip = true)
        moveScrub(target, now)
    }

    /** ◀ ▶ where playback can't skip (most live TV): says so. Live TV with catch-up goes back in it instead. */
    protected open fun skipUnavailable(ms: Long) = flash(appString(R.string.player_skipping_unavailable))

    /** Touch: tapping or dragging along the play bar moves the point to play from to [fraction] of [span]. */
    fun scrubTo(span: LongRange, fraction: Float) {
        // Not seekable: said once, not at every step of a drag.
        val (range, now) = scrubBounds() ?: return if (message == null) flash(appString(R.string.player_skipping_unavailable)) else Unit
        showControls(keepOverlay = true)
        val target = span.first + ((span.last - span.first) * fraction.coerceIn(0f, 1f)).toLong()
        moveScrub(target.coerceIn(range), now)
    }

    private fun moveScrub(target: Long, now: Long) {
        scrubMs = target
        val offset = target - now
        flash((if (offset < 0) "−" else "+") + formatDuration(kotlin.math.abs(offset)))
        scrubJob?.cancel()
        scrubJob = viewModelScope.launch {
            delay(SCRUB_SETTLE_MS)
            scrubMs = null
            playFrom(target)
        }
    }

    /** Forgets a scrub not yet played from (another stream, starting over, leaving). */
    protected fun cancelScrub() {
        scrubJob?.cancel()
        scrubMs = null
    }

    /** Whether up and down change channel (live TV, if set to; else only the channel buttons do). */
    val upDownZaps: Boolean get() = isLive && ::settings.isInitialized && settings.zapWithUpDown

    /**
     * Where focus goes as the controls show: play/pause; More (the remote's Options button: OK then opens it); or the
     * video, when they came up for skipping (◀ ▶ keep skipping).
     */
    var controlsFocus by mutableStateOf(ControlsFocus.PLAY_PAUSE) // the controls are up as playback starts
        private set

    enum class ControlsFocus { PLAY_PAUSE, MORE, VIDEO }

    /** Focus on the play bar as the controls show, where ◀ ▶ skip (catch-up opened by skipping back on live TV). */
    protected fun focusOnBar() {
        controlsFocus = ControlsFocus.VIDEO
    }

    /** Counts the Options button's presses: each puts focus on More again. */
    var optionsPresses by mutableIntStateOf(0)
        private set

    /**
     * Whether a stream is paused (not just waiting for data), with the app in view and no error showing: the controls
     * stay up meanwhile.
     */
    private val paused: Boolean
        get() {
            val player = engine?.player ?: return false
            return !player.playWhenReady && player.playbackState != Player.STATE_IDLE && error == null && !hidden
        }

    /** Paused and left alone a while: the screen is dimmed, against burn-in on OLED screens. */
    var dimmed by mutableStateOf(false)
        private set

    /** Any button pressed or touch: lights a dimmed screen again, and puts off dimming it. */
    fun wake() {
        dimmed = false
        stayLit()
    }

    /** While paused, dims the screen once nothing has been pressed for a while. */
    private fun stayLit() {
        dimJob?.cancel()
        if (!paused) return
        dimJob = viewModelScope.launch {
            delay(DIM_AFTER_MS)
            if (!paused) return@launch // stopped meanwhile: left the app, or an error
            // The panels are windows of their own, over the dimming: they close.
            sheet = null
            if (overlay == OverlayState.GUIDE) {
                closeGuide()
                showControls()
            }
            dimmed = true
        }
    }

    /** Shows the controls (and keeps them up a while longer); [forSkip] when skipping brings them up. */
    fun showControls(keepOverlay: Boolean = false, forSkip: Boolean = false) {
        if (overlay != OverlayState.CONTROLS && (!keepOverlay || overlay == OverlayState.NONE)) {
            // The time first, so the play bar opens where playback is, not where it was when last shown.
            onControlsShown()
            overlay = OverlayState.CONTROLS
            controlsFocus = if (forSkip) ControlsFocus.VIDEO else ControlsFocus.PLAY_PAUSE
        }
        hideJob?.cancel()
        hideJob = viewModelScope.launch {
            delay(OVERLAY_TIMEOUT_MS)
            if (overlay == OverlayState.CONTROLS && sheet == null && !paused) overlay = OverlayState.NONE
        }
    }

    /** The controls are about to show: brings the time they show up to date (it is updated only while they show). */
    protected open fun onControlsShown() = Unit

    /** Touch: tapping the video shows the controls, or hides them. */
    fun tapVideo() {
        when (overlay) {
            OverlayState.NONE -> showControls()
            OverlayState.CONTROLS -> hideOverlay()
            OverlayState.GUIDE -> Unit
        }
    }

    fun hideOverlay() {
        hideJob?.cancel()
        overlay = OverlayState.NONE
    }

    /** Keeps the controls up (e.g. while the guide panel is open) until something else hides them. */
    protected fun cancelAutoHide() {
        hideJob?.cancel()
    }

    open fun retry() {
        resetForNewStream()
        engine?.reopen()
    }

    private var trackJob: Job? = null

    /**
     * Plays track [index] of [group] ([type]: audio or subtitles, called [label]), then says whether it
     * is: what's shown is what the player did, not just what was asked.
     */
    fun chooseTrack(type: Int, group: Tracks.Group, index: Int, label: String) {
        val engine = engine ?: return
        engine.selectTrack(type, group, index)
        trackJob?.cancel()
        trackJob = viewModelScope.launch {
            delay(TRACK_CHECK_MS)
            val audio = type == C.TRACK_TYPE_AUDIO
            val said = when {
                !engine.isPlaying(group, index) ->
                    if (audio) R.string.player_audio_switch_failed else R.string.player_subtitles_switch_failed
                audio -> R.string.player_audio_switched
                else -> R.string.player_subtitles_switched
            }
            flash(appString(said, label))
        }
    }

    /** Shows [text] over the video for a moment. */
    fun flash(text: String, ms: Long = FLASH_MS) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(ms)
            message = null
        }
    }

    /** Shows [text] while the stream loads, until it plays ([WAITING_MESSAGE_MS] at most): why the picture waits. */
    fun showWhileLoading(text: String) {
        message = text
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            withTimeoutOrNull(WAITING_MESSAGE_MS) { snapshotFlow { buffering }.first { !it } }
            message = null
        }
    }

    override fun onCleared() {
        released = true
        stopWatchingNetwork()
        engine?.player?.removeListener(listener)
        engine?.player?.removeAnalyticsListener(formatListener)
        engine?.release()
    }

    private companion object {
        /** How long a short message shows. */
        const val FLASH_MS = 1_500L

        /** How long a track change is given to take effect before saying how it went. */
        const val TRACK_CHECK_MS = 1_500L
        const val MAX_RETRIES = 3

        /** The longest a message about the stream loading stays (see showWhileLoading). */
        const val WAITING_MESSAGE_MS = 15_000L

        const val OVERLAY_TIMEOUT_MS = 5_000L

        /** How long the paused screen is left alone before it dims. */
        const val DIM_AFTER_MS = 120_000L

        /** How long ◀ ▶ rest before playback jumps to where they scrubbed to. */
        const val SCRUB_SETTLE_MS = 700L

        /** Scrubbing stops this far before the end of a video. */
        const val END_MARGIN_MS = 5_000L
    }
}

/** Keys that act once however long they are held (see PlaybackViewModel.onKey). */
private val onceKeys = setOf(RemoteKey.OK, RemoteKey.PLAY_PAUSE, RemoteKey.STOP)
