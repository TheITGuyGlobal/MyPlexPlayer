# CLAUDE.md: working on MyPlexPlayer

MyPlexPlayer is an Android TV client for the owner's own Plex Media Server that also runs on phones and tablets by
touch. It's written in Kotlin with Compose for TV, Media3/ExoPlayer and Room.
- Modules: `app` (Android) and `core` (pure Kotlin: source clients, parsers, key mapping).
- The repo is `TheITGuyGlobal/MyPlexPlayer` on GitHub. It moved from `biskyt/MyPlexPlayer` (2026-12-14). GitHub
  redirects the old name, but not the old GitHub Pages address (`biskyt.github.io/MyPlexPlayer`), which now gives 404.
- **It started as a copy of MyTVPlayer** (`TheITGuyGlobal/MyTVPlayer`, an IPTV player), imported with its history at
  `caad9d7` (1.2.1). The two apps are developed separately and are expected to drift apart. A fix worth having in
  both is ported by hand (`git cherry-pick` from a fetch of MyTVPlayer usually applies, since it follows the package
  rename); never merge MyTVPlayer's `main` wholesale. Ported so far: everything up to MyTVPlayer 1.2.4 (`a54a2ad`, in 0.3.0; 1.2.3 `884939f` in 0.2.1),
  its Play upload workflow (`dc5d194`, in 0.2.1), its clearer secondary text (MyTVPlayer 1.2.6, `900d6ae`, in 0.3.3),
  the dimmed paused screen (1.2.7, `29c9c71`, in 0.3.7) and its fixes (1.2.8, `40609e4`, in 0.4.0), the episode
  list's marks (1.3.0, `b4c1bc3`, in 0.4.3) and one list of the keys panels pass on (1.3.1, `c4074e5`, in 0.4.4), held buttons not carrying on into a panel
  (1.3.2, `73c1631`, in 0.5.0), the player not closing when shown before it's loaded (1.3.3, `1387654`, in 0.5.1), its tests' NIO warm-up
  (`8d20dcc`, in 0.5.1), the categories type switch (1.3.4, `299fc0b`, in 0.6.1),
  the TV guide as one focus stop with its own highlight (1.4.1 `4815775` and 1.5.0 `2773574`, in 0.11.0; catch-up
  left out), and the player's clock, time left and Options to More (1.7.0, `6279932`, in 0.14.0) and its fixes (1.7.1, `44805ab`, in 0.14.1), the description in the player's own sheet (1.8.0, `3a43c5d`, in
  0.15.0, in place of 0.13.0's own panel) and Back hiding the controls, with no sleep timer (1.8.1, `ba6b051`, in 0.15.0), and the next episode's card on
  Carry on watching (1.8.2, `099c88b`, by hand in 0.16.0: the next one's row isn't reported to Plex), the menu bar on film and
  series pages (1.8.3, `c456681`, in 0.16.1), and on every screen but playback and set-up (1.8.4, `1b8f228`, in
  0.16.2; its `45f431f` fixes a test MyPlexPlayer hasn't; a title's art also goes behind the bar here, which
  MyTVPlayer 1.8.5 copied), 1.8.5's opened backup file and `Navigator.open` KDoc (`3016f93`, by hand in 0.16.3), and the play button in the
  middle of the player's controls (1.8.6, `fee0749`, in 0.16.4). In 0.17.0, by hand: from 1.8.9 (`c18cb42`), the
  empty file error and the address on the error screen (a Plex token hidden), and only the buffer line of its Stream
  info (MyPlexPlayer's Playback info shows the rest), not its http/https buttons (no address to type here); from
  1.8.10 (`ecf5468`), Up and Down leaving a text box (`9456942`) and the focus back on a search result (`a17787f`),
  not its category line (a Plex title is in one library). In 0.17.1: 1.8.11 (`66ed289`, the server named once and
  Back from Home leaving the recent apps). In 0.17.4: 1.8.12 (`d3c96e4`, the guide fitted to the screen; its
  catch-up parts left out). In 0.19.1: 1.8.13 (`897971c`, "Episode description" with the date first
  shown, from Plex's `originallyAvailableAt`; its Xtream dates left out). In 0.20.0: 1.8.16 (`e899cac`, "Warn if VPN is not connected", moved to the main Settings list by 1.8.17 `0c83ec8` in 0.20.1), and from
  1.8.14 (`1a9dcc7`) only the server in use refreshed (a switch stops the old one's work) and the focus on the card now
  in a removed Carry on card's place (by hand, through `returnTo`: Home already opened on the top row's first card).
  1.8.15 (`c8933a5`, Xtream category languages) doesn't apply. The plain-english skill (`7de1099`) is copied as it
  is. 1.8.7 (`fc738a8`) and 1.8.8 (`9cb696c`) change the XMLTV guide's reading and channel matching, which
  MyPlexPlayer removed in 0.6.0: they don't apply.
  - In 1.2.0: 1.13.0's film and series pages and top bar (`7d01e58`, see **Details pages**; its Xtream title
    cleaning left out). 1.13.1's parental PIN fix (`9a36dba`) doesn't apply. 1.13.2's top bar focus fill, smaller board text, scrolling
    category names, first focus once a visit and Settings' return focus (`46579f1`; its guide sources test left out), with 1.13.3's
    fix (`549ba2e`: first focus again whenever shown; once a visit only for the first rows of settings lists).
  - In 1.3.0: 1.14.0 (`56a28ce`, `52ee1fd`): the accent fill for menus and settings, board text at the app's
    size, the plot's More… (here "Read more", as the film page has More… for its options), focus back on the item
    used on every screen, the tabs open on a title and Right from Continue to the first unplayed episode. Left out:
    its guide sources and parental hunks (no such screens here) and `DetailButton`'s icon height (no icons here).
  - In 1.3.1: 1.14.1 (`45333c6`): the ring on a filled choice in use, and titles that load late not taking focus.
  - In 1.3.2: 1.14.2 (`e3bfeb5`): the player closes at the end of every film and episode; here, skipping an
    episode's final credits closes it too.
  - In 1.4.0: 1.15.0 (`a3e5465`): every side panel in the shared board style (`ui/common/BoardPanel.kt`, kept as
    MyTVPlayer has it). Here, the Plex-only panels use it too: Cast and crew, About and Technical info, the full
    biography, the recording options and every `ItemActionsPanel` (now a `BoardActionsPanel`). Left out: its PIN pad
    and Add a guide (no such screens here) and its AppUiTest check.
  - In 1.4.1: 1.15.1 (`6307ce8`): closing a player panel leaves focus on the button that opened it; the public
    `BoardOptionText` and `BoardHelpText` (PlexBoardPanel's copy deleted).
  - In 1.4.2: 1.15.2 (`bd71720`, `f28d3cc`): Back to a list on a real TV gives focus back to the item used last
    (`ReturnFocus` in `ui/common/Focus.kt`, and the check in SmokeTest), the TV guide's highlight filled with the
    accent, `assertColourAcross`, and the row named "Continue watching". Left out: its guide matching parts
    (`GuideScreens.kt`, `EpgRepository.readOnNow`, `GuideMatchingUiTest`: no guide matching here since 0.6.0).
  - In 1.4.4: 1.15.3 (`da52328`): channel up and down (and Page Up and Page Down) move a page in the Live TV
    channel list, the TV guide and the Movies and TV Shows grids (`ui/common/PageKeys.kt`, `PageKeysUiTest`,
    `PageTargetTest`). Here, the grid's `PageFocus` is kept for each `VodView`. Left out: its `PlayerBackUiTest` fix
    (MyPlexPlayer had the same wait already) and its `VodBrowseScreen.kt` hunk (this grid differs, so it is wired by
    hand). The episode list, DVR, search and the person's page do not have it yet.
  - In 1.5.0: 1.15.4 (`8b6d61e`): the remote's Play or Play/Pause from paused also closes the player controls (the
    button on screen keeps them). 1.15.5 (`2459e8b`): each navigator numbers its entries from a random start (an old
    run's saved state no longer matches), `settleFor` in Focus.kt and `NavHostRestartUiTest`. Its HomeScreen `TopFocus`
    and `HomeOpenFocusUiTest` left out: here Home's own `used` and `OnBackToFront` do the same (with a test of the same
    name).
  - In 1.5.1: 1.15.6 (`85ef323`): NavHost lets go of the saved state of entries no longer on the stack (an old run's
    too), in place of `Navigator.dropped`. Its Home row part left out: here Home makes its rows again (`rowsMade`) when
    the app comes back to the front, so every row starts at its first card. Also 1.15.7 (`81a37b8`): the player's
    buttons filled only while focused, and the error 416 text. Left out: its `CatchupPlayerScreen.kt` hunk (no
    catch-up here) and `PillButton`'s `compact` (not here). The skip pill (`SkipPillButton`) keeps its accent fill:
    it cannot take focus.
  - In 1.5.2: 1.15.8 (`7605fd8`): the VPN status next to the player's clock (`rememberVpn`, `VpnLook`,
    `ClockAndVpn`), `testutil/FakeNetwork.kt` and `PlayerVpnUiTest` (on FakePlex here).
  - In 1.5.3, by hand: from 1.16.0 (`d5d107e`, `d5e96b5`), `StatusLook` (was `VpnLook`) with one `Status` drawing,
    the player's smaller status, `ClockRow` with its divider, and SmokeTest's `screen()` on a failed wait. Left out:
    its proxy warning (`ProxyStatus`, `ProxyMonitor`, `warnProxy`) and proxy port parts (no proxy here).
  - In 1.5.4: 1.16.1 (`381b209`): Space plays and pauses and X stops on the player, a held play/pause or stop acts
    once (`onceKeys`), and `PlayerKeyboardUiTest` (on FakePlex here).
  - In 1.5.5: from 1.17.1 (`1832782`), the accent fill with focus on every button (`PillButton`, `DetailButton` and
    `SeasonPill` are `TvCard`s, `PillSurface` deleted; `onLongClick` kept here) and page keys in `CategoryColumn`. Its
    `PageKeysUiTest` case is a direct test of the column here (Live TV has one category for each server). Left out:
    its Guide sources moves (no guide sources here).
  - In 1.5.6: from 1.17.2 (`8885d5d`), `core/net/ServerReply.kt` as it is and `withReply` in CoreText.kt. Here it is
    `PlexException.reply` (a `SERVER_ERROR` from `PlexHttp.execute`), with a Plex token repeated in the reply hidden
    (`withoutToken`). Its Xtream and M3U parts don't apply.
  - In 1.5.7, by hand: 1.17.3 (`de3409d`): back from a Continue watching card whose card goes from the row within 5 s
    (a film watched to its end), Home's first card takes focus (`PlayedCardEffect`, with `vm.inputs` in place of
    `TopFocus.inputs`). Here an episode's card already keeps focus as its series' card moves on (`returnTo` is by
    `cardKey`); `HomeCarryOnUiTest` has both cases.
  - In 1.6.0: 1.18.0 (`5e5438a5`, `7e42c086`): Continue watching in the TV's Play Next row and the favourite channels
    as a preview channel ("Show on the TV's home screen", off by default, TVs only). `launcher/` is copied as it is.
    Here `LauncherSync` reads Home's own `observeCarryOn` and `observeFavourites` (no parental controls), and orders the
    cards by `carryOnAt`. A Plex picture's address holds the server's token: it stays in the app's own storage, and
    the launcher gets only a hashed key (`LauncherImages`). A card for another server switches to it, with its update
    if it is stale, else a look at its play state. Left out: its parental parts and `sync.switchTo` (not here). Also
    1.18.1 (`a893e23`, `509bd41`): no channel row when there are no favourite channels, as on a server with no Live TV
    (the owner's "No Live TV, no Live TV tabs"), and the JVM tests' app writes no launcher rows (`launcherWriter()`).
  - In 1.6.1: 1.18.2 (`a1fe060`): Settings clears the channel to show only if no newer one was made
    (`compareAndSet`), and its LauncherSyncTest case. Its `LauncherSync.write` left out: `publish(rows, still)` here
    does the same.
  - In 1.7.0: 1.19.0 (`d5f09bf`, `ef56c2e`): the launcher's rows are a list (`LauncherChannel` with a `key`, `RowCard`
    with its kind, `Published`), and Settings asks the TV to show each new row. Here every Home row is a row of its own
    (the owner, 2026-11-15: "each row should be presented as a channel"), in Home's order: recently added series and
    films, favourite series and films, then favourite channels (key `favourite-channels`, not 1.6.x's `favourites`, so
    that row is made again after the others: a launcher lists an app's rows in the order they were made).
  - In 1.7.1: 1.19.0's `.TvGuide` entry (the owner, 2026-11-15: offer the same option). Another app opens the TV guide
    over Home. If the server has no Live TV (`liveTvShown`), Home opens.
  - In 1.7.2: 1.19.1 (`dd20dd7`): closing what a launcher card opened (or the guide another app opened) goes back to
    the launcher (`Navigator.launcherEntry`, `onLeave`, AppRoot's `openCard`), and the cards are written when playback
    stops (`VodRepository`'s `onStopped`, `LauncherSync.playbackStopped`; the same cards are not written twice). Here
    the hook runs after the local save of a stop (not after Plex answers), and after a forget, a mark as watched or
    unwatched, and a delete. Its catch-up test case is a player that replaces itself here. `askToShow` reads the TV
    provider off the main thread.
  - In 1.8.0: 1.20.0 (`38249d5`): the card focus glow (`ui/common/FocusGlow.kt` as it is, from MyTVLauncher;
    `TvCard(glow = true)`, `glowRoom`, `glowRoomPadding` and `raiseOnFocus`) on Home's rows, Search, and the films and
    series grid (here `GridCard`), and here also the person's page's poster rows, `BoardOption`'s `icon`, every description in `ScheduleList`, and `LauncherSync`'s
    debounced write reading its cards again under the lock. Left out: its channel options' More info, renamed options
    and heart, and `currentGuideText` (MyTVPlayer's only).
  - In 1.8.1: 1.21.0 (`442b2cc`): `PosterTile` (only the poster glows; the text goes under it), `FocusGlow.kt`'s
    fixes from this app's review (GLOW_ROOM 24 dp, `onReset` draws again), and the light tile behind dark channel logos
    (core's `ui/LogoLook.kt`, app's `ui/common/LogoDark.kt`). Here `PosterTile` also takes a `width`, for the person's
    page's 140 dp posters, and the films and series grid's own `GridCard` is a `PosterTile` too (MyTVPlayer is asked to
    add `width`, so that the file is the same again). Left out: its shared `ChannelOptionsPanel`.
  - In 1.9.0: 1.22.0 (`29d8a08`): `PosterTile`'s fixes (the same file again), and a launcher's request to refresh the
    home rows (`data/HomeRowsReceiver.kt`, off unless the rows are on; `HomeRowsWorker`, no schedule, at most once in
    3 minutes). Here the worker makes the quick look the app makes while it is open (`SyncManager.refreshPlayState`
    with `whileOpen`, which now returns the sync it starts, so that the worker waits for new titles), in place of
    MyTVPlayer's Drive sync. It never starts the full sync: its 8-day guide is slow on the owner's server.
  - In 1.9.1: 1.22.1 (`0ec08de`): every audio decoder asked for all channels before API 32 (`AllAudioChannels`), the
    sound label from the audio output's config, the "Decode AAC in the app" test setting and the AAC check in Settings ›
    Playback. Here `decodedName` is top-level beside `encodedName`, and Playback info's track line uses it too. Also
    1.22.2 (`5519698`, this app's review): the output follows the current AudioTrack, `encodingName`, and HDMI only.
  - In 1.9.2: 1.22.3 (`b8dea2f`): the "Send AAC unchanged" test setting (`AacUnchanged`, Android 10 and later), in
    place of "Decode AAC in the app" (its saved value deleted), and the small points of this app's review. Also the first 1.22.4
    (`5c11642`, this app's review of 1.22.3): the sample rate in the cache key, a refused direct track decoded instead,
    and the row shown only with passthrough on.
  - In 1.9.3: 1.22.4 (`58b6d65`): "Send AAC unchanged" and the AAC check removed again (the owner's TV played the
    direct AAC track too slowly, refused IEC 61937 from apps, and the soundbar does not decode AAC over HDMI). Its saved
    values are deleted at the next save. Its VpnBadgeUiTest fix was here already.
  - In 1.9.4, by hand: from 1.23.0 (`0af169e`), a resumed title saved (and reported to Plex) only after 30 s of play
    (`saving` in VodPlayerViewModel; here it also covers a next episode's card, which counted at once before).
  - In 1.10.0: 1.23.0's "Send surround sound as Dolby Digital" (`0af169e`: `DolbyDigitalSink`, `Ac3Encoder`) with
    1.23.1's shared library (`b38b3fb`): `native/ac3enc/` and `jniLibs/*/libac3enc.so` are copied as they are. Its
    `JNI_OnLoad` registers the functions for MyTVPlayer's or this app's `Ac3Encoder`, so one build serves both apps:
    a change to `ac3enc.c` is made and rebuilt in MyTVPlayer first. `proguard-rules.pro` keeps this app's class.
  - In 1.10.1: 1.23.2 (`6ef269f`): the Dolby Digital setting encodes only AAC (`AacSourceRenderer`), the padded
    block at a stream change, the encoder delay in frame times, and the encoder library loaded off the main thread.
  - In 1.11.0: from 1.24.0 (`a0ca525`, `5f32bb8`, `78f2e8a`) and 1.25.1 (`6dd48fe`), only "More like this" (the
    owner, 2026-11-17): core `tmdb/` and `net/PhoneForm.kt` as they are (`TmdbClient` with this app's imports),
    `PosterRows.kt`, Settings › TMDB, `SimilarRepository` with `PlaylistMatcher`, `MoreLikeScreen` and
    `TmdbTitleScreen` ("Find in your library"). The TMDB id comes from the title's `Guid[]` (`VodDetails.tmdbId`); a
    person page's "Also appears in" card asks Discover for it when pressed (`PlexAccount.tmdbId`). Left out: TMDB's
    cast, links, scores, episode descriptions and person page (Plex has them), and the 1.25.0 Drive backup. Also
    `PhoneForm` and the key page's counts from 1.26.0 and 1.26.1 (`047e6ef`: 32 connections, kept open); not 1.26.0's
    series status lines.
  - In 1.12.0: 1.26.2 (`07fb628`): "Find “<original title>”" on the TMDB page, the key panel's last check forgotten when it
    opens, and the Nearby devices hint on the phone key page. Also 1.26.0's (`f350164`) series status lines
    (`SeriesStatusLines.kt`, from `seriesStatusOf(discover, tmdb)`), the TMDB page's seasons and episodes, 1.24.0's
    missing episode descriptions and pictures from TMDB (only where the server's are blank), and a TMDB trailer only for a
    title with no server trailer. The owner's rulings (2026-11-17): the season count is the whole show's, then the
    server's ("6 series (3 available)"); the next episode's date comes from Discover, with TMDB's code (S2E9) when there
    is a key, and no spike.
  - In 1.13.0: 1.27.0 (`855e8a1`) and 1.27.1 (`d755835`): TMDB trailers for the TV's country (`region`, `TmdbVideo`),
    "Other trailers" (`TrailersPanel`), `quietFocus()`, the TMDB page's `SeasonPill` and Try again, JSON decoded on IO,
    and `PhoneForm` without its counts. Here, "Play trailer" and "Other trailers" list the server's own trailers and
    teasers first (`PlexItem.trailers`, from `includeExtras=1` on the details request; played in the app), then
    TMDB's with a key.
  - In 1.13.1: from 1.28.0 (`8a8323c`), the fixes from this app's review of 1.27.x: TMDB's best trailer on YouTube or
    Vimeo (`TmdbTitle.trailer` is a `TmdbVideo`; `rememberVideoOpener` deleted), an unnamed teaser called "Teaser",
    one IO switch for each TMDB request, Try again moving the remote up to the seasons, `quietFocus` as a
    `Modifier.Node`. Left out: its guide refresh (7 days, `isOutOfDate`): the guide here is Plex's.
  - In 1.13.2: from 1.29.0 (`b5e0daa`), this app's third review: `ErrorRetry`'s `focusAfter` (the TMDB page's season
    pill), the public `trailerActions` (here also in `OtherTrailersPanel`), `QuietFocusNode` keeping its outline; and
    the play bar's time up to date as the controls open (`onControlsShown`). Left out: its guide import (`ReadAhead`,
    `ProgrammeWriter`, `GuideTimes`: no XMLTV here) and its catch-up player.
  - In 1.14.0: from 1.30.0 (`0329a55`, `5e339fa`; merge `f0f2eb9`): Home's rows stop at their ends (`sidewaysOnly`,
    `titledRow(stopAtEnds)`; here every Home row), focus on the one in a removed favourite's place (`afterRemoval`;
    here the grid notes its place with `hasFocus`, as its card's modifier is on a wrapper, and reads `focusGone` per
    card), the heart on every favourite option (`favouriteAction`, `favouriteIcon`, `AppIcons.HeartOutline`; also in
    `BoardActionsPanel` and the channel options), the glow in place of the white ring (`FocusStroke` deleted), "Go to
    series", `tryFocus`, `QuietFocusNode`'s outline cache, `showWhileLoading` and `skipUnavailable` (unused here), and
    the IP lookup's fallbacks. Its Stream info lines: here only the download speed is new in Playback info (it already
    had the decoder, dropped frames and HDR). Its `TitleExtras.kt` is this app's own: Home's Continue watching and
    favourite cards read the server's details (`titleExtras`) and reuse the title pages' panels (Cast and crew, About,
    a film's Technical info, Other trailers, the episode's description); TMDB only for its trailers and More like this.
    The player's More adds About and More like this. The owner, 2026-11-22: the player's More keeps both "About this
    movie" (the film page) and "About this film" (the panel); its Cast is now "Cast and crew" (the film's or the
    episode's own directors and writers, from the item played), and keeps this app's person behaviour (the video
    pauses, and Back plays on with the panel open on the same person). The player reads only the film's details (an
    episode's are the series' that its episode list came with) and asks TMDB nothing until More like this opens. A
    finished episode's Continue watching card describes the episode that Play plays (`carryOnEpisode`). Left out: catch-up (`CatchupFill`,
    `e6f7c19`'s catch-up parts), the guide keeping past programmes, guide sources wording, the proxy parts
    (`ProxyCheck.Unchecked`, `ProxyMonitor`), the parallel VOD sync and downloads (`Downloads.kt`, `DownloadNames`).
  - In 1.14.1: from 1.32.0 (`880e263`; merge `09d846f`): the IP lookup's `Answered` (`IpLookupLimited` only when no
    service was out of reach) with its closed-port test, `LiveViewModel.leaving` noting nothing in guide mode and
    `showGuide` forgetting a removal (its test on FakePlex), the glow room at the top of `CategoryColumn` and Search,
    and `PlaybackViewModel`'s live `scrub` check and `focusOnBar` (unused here). Left out: the live play bar's scrub,
    handle and `scrubTo` in `PlayerScreen` (they need MyTVPlayer's live `scrubBounds` and `playFrom`, which give the
    time in the guide; here live TV seeks in the player's own position, with no catch-up), its catch-up parts and
    downloads (none here). 1.31.0 (`8374c8a`, past catch-up programmes in the player's channel guide) doesn't apply:
    no catch-up here, and the schedule here starts with the programme on now.
  - In 1.15.0: from 1.33.0 (`b685987`, `b29f5a9`; merge `a198721`): core `StallWatch` as it is, the engine's watch
    every 2 s (`ERROR_CODE_FROZEN`), live that played tries again with no limit (`retryDelayMs`, `reconnect()`,
    "Reconnecting…"), the network callback, the key mapper from `Settings()` defaults, and the review notes. Here
    `reconnect()` keeps a recording watched from its start (`keepsWindowStart`) where it was, and a tune's first
    picture has 60 s (`TUNE_WAIT_MS`, see **Plex Live TV**). `PlayerScreen`'s `WaitingLabel` also shows
    "Tuning…". Left out: `ChannelGuide`, `GuidePlayer` and catch-up's own retries (no catch-up or zap list change here).
    Also 1.33.1 (merge `98d338d`: `StallWatch`'s `pictureMoved`, a reset on a seek) and 1.33.2 (merge `85026ce`):
    `isPassing` (only a failure that passes goes on with no limit; a 4xx such as an ended Plex session fails to the
    error), `cancelRetry()` in `stop()` and `onAppHidden()`, `stopWatchingNetwork()`, `PlaybackEngine.live` with
    `REBUFFER_MS`, `play(firstPictureMs = FIRST_PICTURE_MS)` (here a tune's first play passes `TUNE_WAIT_MS`),
    `RetryBudget.take()` counting past its limit, and HomeFavouritesUiTest's rows compared by `IndexForKey`. StallWatch,
    its test and the engine's stall watch are as MyTVPlayer has them.
    Also 1.34.1's playback parts (merge `5403671`): `PlaybackEngine.seekTo` (removed again by 1.34.4; a viewer's seek starts the watch again;
    `playFrom` and every film and episode seek here use it; a reconnect's seek does not), `ON_DEMAND_REBUFFER_MS` (60 s),
    `keepsTrying` and `GIVE_UP_MS` (5 min with no picture, then the error with Try again), no behind-window branch (here
    the delayed `reconnect(behind = true)` keeps `reopenLive`'s rule), no retry after Back or Home, and the network
    callback only while the player shows (`watchNetwork`). 1.34.0's `ChannelPlayerViewModel` refactor left out for now.
    Also 1.34.2 (merge `81e5c3b`): a stream's read waits 60 s (here the engine's `READ_TIMEOUT_MS`, as this app's player
    uses Media3's own HTTP source, not an OkHttp client: it covers a film's wait and a tune's 60 s first picture),
    `failingSince` cleared only where the retries reset, `started` set as soon as the player is ready, a film's or an
    episode's first picture given `ON_DEMAND_REBUFFER_MS` (also on the direct-stream switch), StallWatch's `still()`
    and `watchNetwork` with no connectivity service. This app's own fix: the network's return keeps the failure's
    `behind` (a field), so that `reopenLive` keeps a recording watched from its start in the stream.
    Also 1.34.3 (merge `f5b5820`): `PlaybackEngine.reopen()` (the stall watch starts again; a reconnect, Try again and
    the return from Home use it), `StallWatch.watchPicture` (only live TV's still picture is a freeze),
    `PLAYED_A_WHILE_MS` (5 s of play clears `failingSince`, not after a freeze) and a live reconnect that moves only
    after a fall behind the live window. Here `reopenLive` moves to the window's start in place of the live point for a
    recording watched from its start; MyTVPlayer's `behindLive` is this app's `behind`.
    Also 1.34.4 (merge `071c5b7`): StallWatch's `stillLimit()` (a first picture held with its time still is FROZEN
    after `startMs`) and `onMoving` (a picture back clears `failingSince`; `PLAYED_A_WHILE_MS` removed), the check only
    while the player wants to play and is BUFFERING or READY (`keepChecking`, `checking`), the reset on every seek
    (`DISCONTINUITY_REASON_SEEK`; `engine.seekTo` removed), `retryAsHls` watched from its start, `play(rebufferMs)` with
    both waits from `live`, the network's return only once VALIDATED, `SERVER_ERRORS` and PlayerVpnUiTest's race fix.
    Here a tuned session also waits `TUNE_WAIT_MS` for more data (`rebufferMs`, `PlaybackEngine.rebufferMs` for
    its test). Its season folders for downloads (`DownloadNames`) don't apply: no downloads here.
    Also 1.34.5 (merge `50fb077`): core's `NetworkReturn` (a retry on the network's return only when it changes from not
    working to working, cleared in `stopWatchingNetwork`), StallWatch's `noteMoving()` (a slide that changes now and then
    clears `failingSince` while its time moves), the malformed playlist and segment codes in `PASSING`, the engine's
    `stopChecking()` and plain `onMoving`, the shared `rebufferMs` getter and PlayerVpnUiTest's single report. StallWatch
    and NetworkReturn are as MyTVPlayer has them.
    Also 1.34.6 (merge `8eca470`): `FailureRun` in RetryBudget.kt (the retries, `failingSince` and whether the stream
    moved; the retries reset after `STEADY_MS` only if it moved), a viewer's pause clearing the failure run
    (`failures.paused()`), StallWatch's `isVideo` and `newStream()` (a live picture that froze after a reopen is
    FROZEN after `startMs` while its time moves; a radio slide is not), and `FailureRunTest`.
    Also 1.34.7 (merge `abbfe8b`): `PlaybackEngine.reopen(firstPictureMs)`, `cancelRetry()` in `fail()`, one "too slowly
    to play" text for every stall, and StallWatch's `liveVideo`. Here a reopen of a tuned session that showed no picture
    yet waits for the rest of the tune's minute, and at least `FIRST_PICTURE_MS` (the shared `unplayedReopenMs` hook, from
    `hasPlayed`, so "Watch from start" and a fall behind the live window are covered too). A channel that never locks
    gets its error in about 2 minutes, not 4.
  - In 1.15.1: 1.34.8 (`69ec32c`; merge `6674dbb`): `ON_DEMAND_REBUFFER_MS` is 20 s (this app does not use Plex
    transcoding, so a server that sends nothing for 20 s gets a new try), `reopen(firstPictureMs)` for that reopen only
    (`firstPictureMs` getter), and `PlaybackRecoveryUiTest` (here on FakePlex's `silentFiles`; its live TS to HLS case
    left out: Plex Live TV is HLS here). Here `READ_TIMEOUT_MS` stays `HTTP_READ_TIMEOUT_MS` (60 s, a tune's wait): the
    stall watch gives a silent film its new try at 20 s. The direct-stream switch keeps 60 s (`DIRECT_STREAM_WAIT_MS`):
    the server repackages the file as it goes. FakePlex's file switches are one `files` (`FileReply`).
  - In 1.16.0: 1.35.0 (`049ddc5`; merge `8a6fa5e`): core TMDB's episode score, people and `episodeCredits()` as they
    are, `ItemActionRow`, `menuTitle()`, `episodeAndShowActions()`, `episodeCastAction()` and the episode's own Cast and
    crew. The owner, 2026-11-24, in place of the 2026-11-22 ruling: the player's More matches MyTVPlayer's (This
    episode, The show, no trailers, the series page's description panel, no `Sheet.DESCRIPTION`), with this app's
    Playback info, and Plex data before TMDB's. So an episode's scores and people come from its full item on the server
    (`EpisodeFacts`, `PlexPlayback.facts`), and TMDB fills only the parts the server leaves empty (`episodeExtras`). A
    TMDB person has no server id, so their page does not open. The series page and the player build the description
    with one call (`TmdbRepository.describe`). The player asks TMDB for it only when its More first opens, after the
    details' read. `VodRepository.episodeFacts` keeps each episode's facts, so its full item is read once.
  - In 1.16.1: from 1.35.1 (`ec357ce`, `9d8e388`; merge `a75c967`): the "Playback" heading over the player's own
    options, CI on pull requests only (the release saves the Robolectric cache), git's default branch set before each
    checkout, `AAC_MAX_OUTPUT_CHANNELS`, core's `countryName()` (CategoryLanguageDetector and CoreText) and AGP 8.13.2.
    Left out: `Languages.locale()` (nothing here calls `Locale(code)`) and its episode description parts (here every
    screen already uses `TmdbRepository.describe`).
  - In 1.16.2: 1.35.2 (`41392a0`; merge `3d231c7`): Kotlin 2.3.21, KSP 2.3.14, kotlinx-serialization 1.11.0, ktlint plugin
    14.2.0 and Kover 0.9.11 (Gradle stays 8.14.3: AGP 8.x does not work on Gradle 9.6+), and the licences list. Here
    `PlexIdNumber.serialize` opts in to `encodeNull`. Left out: its player description hunk (here the panel reads the
    current value as it draws) and its Kotlin 2.3 fixes in MyTVPlayer-only files.
  - In 1.16.3: 1.35.3 (`f7f868c`; merge `7d66335`): every channel logo on the light tile (`LogoDark` and core's
    `LogoLook` deleted, `ChannelLogoTileUiTest` on FakePlex), and the Misc settings page (`Screen.MiscSettings`,
    `AskToShowLauncherRows`, `MiscSettingsUiTest`). Here Misc holds only "Show on the TV's home screen" and the VPN
    warning: no radio, downloads or proxy here.
  - In 1.16.4, by hand: 1.35.4 (`803214d`; merge `aa760c1`): no About for films (the owner, 2026-11-24, in place of
    the 2026-11-22 ruling: "Match MyTVPlayer"; its date added, collections, producers, studio and countries go too),
    the film page's release date and "Original title: …" (here from the server's `originallyAvailableAt` and
    `originalTitle`), the plot one line shorter under that line, and Cast and crew's 72 photos and larger text
    (`CastPanelUiTest`). A show keeps About this show.
  - In 1.17.0: 1.36.0 (`4274d50`; merge `2d5812e`): every channel logo trimmed and fitted (`ui/common/LogoTile.kt`:
    `LogoTrim`, `LogoFit`), a black logo made white (core's `LogoLook` back, as MyTVPlayer has it), the dark
    see-through `LOGO_TILE`, the background that follows the card with focus (`ui/common/Ambient.kt` as it is), the
    Background brightness setting (`backdropLevel`, core `BackdropLevel`) and `assertColourAcross`'s `tolerance`. The
    owner, 2026-11-24: the background shows only where a screen has no picture of its own. So `hasAmbience` in
    AppRoot.kt is Live TV, Movies, TV Shows, DVR and Search, and only these screens get `LocalAmbience` (a DVR row
    gives its channel's logo). Left out: Home (it keeps the focused title's own art, `Backdrop.kt`), so its
    `CarryOnCard` hunk, and Catch-up (none here). `AmbientUiTest` is on FakePlex, with a check that Home has none.
  - In 1.18.0, step 1 of 3 (the owner, 2026-11-25: one release, built in several PRs): from 1.37.0 (`b02b7e1`, PR
    182), the phone and tablet layouts' shared parts. `ui/theme/FormFactor.kt` (TV, PHONE, UNFOLDED from 600 dp;
    `autoFindsTv`, `TvCanvas`), the Layout setting in Misc (`LayoutMode`, key `layout`; a restore keeps this device's),
    `PhoneOrientation` and `Screen.hasPhoneLayout` in AppRoot.kt, `ui/phone/` (`PhoneScaffold`, `PhoneParts.kt`,
    `PhoneSheet`, `PhonePlayerControls`), `PlayBar.kt`, `nowLine`, `PlotPanel`, `CategoryOptionsHost` and `moveAction`
    null on touch. The phone views are built on this app's own view models: `PhoneHome` has Home's rows in Home's
    order (no title art behind it: a touch moves no focus), `PhoneBrowse` has the Category, Filter and Sort pills over
    the grid, `PhoneLive` marks a channel that records, and the players keep the skip pill, Watch from start and
    About this programme. The tab bar has DVR (`AppIcons.Record`). Restored film and series categories count 0.
    TestApp and PlainApp set `autoFindsTv = { true }`; the phone tests (`ui/phone/`) are on FakePlex. Left out: its
    catch-up, radio, proxy and parental parts (none here). Step 2 (done): the film and series pages
    (`ui/phone/PhoneFilm.kt`, `PhoneSeries.kt`; MovieDetails and SeriesDetails in `hasPhoneLayout`), on this app's own
    view models, with `TvSeriesPage`, `filmFacts`, `resumeLabel`, `seriesFacts`, `continueText`, `partWatched` and
    `episodeLength` shared with the TV pages. The header shows the title's art at full strength through
    `backdropRequest`. The film page has the scores and age badge (`PhoneBadges`), the picture and sound labels and the
    cast row (a tap opens the person's page); Play trailer, Other trailers, More like this, the links and Delete stay
    in More. The series page has Discover's status lines, the season chips, the episodes with their marks and progress
    (a long press opens "This episode" and "The show", with auto-delete), and Delete the series when it has none.
    On a touch layout, `BoardLinksRow` puts its label over the links, and the links and the film's labels wrap
    (`WrapRow`). Its review fixes: the corner messages clear only a screen with a tab bar (`hasTabBar`), a series with
    no episodes asks before its delete on a TV too (`ConfirmPanel`), and Back on a page with nothing under it goes to
    Home (`Navigator.back`, also AppRoot's Back). `PhoneDetailPagesTest` and `PhoneDeleteUiTest` are on FakePlex
    (`BoardTitles`). Step 3 is done, so all three steps are in:
    - DVR is drawn in PhoneScaffold (`hasTabBar`). Each row is a touch card. A tap does what OK does. A long press
      does what holding OK does, and opens the row's options as a sheet. Every TV section, mark and option stays. A
      row's channel logo sets the ambient background, as on the other tabs.
    - Cancel this recording and Stop recording the series ask first, on a TV too. This applies in the DVR tab and in
      every programme's recording options (`RecordOptions`: the guide, the channel options, the player and Search).
      Both use `cancelRecordingAction` and `stopSeriesAction` (`ui/common/RecordingQuestions.kt`).
    - The person's page is `ui/phone/PhonePerson.kt`. It has Back, the photo, the name, the line, the biography cut to
      3 lines, the poster rows and All credits. Full biography shows only when the biography is cut. Its sheet gives no
      paragraph the focus on a touch layout.
    - `PhoneDvrAndPersonTest` is on FakePlex.
    - Since 1.21.0, every screen has a touch layout (Settings, its pages, sign-in and set-up since 1.19.0).
    - Step 1's review fixes, for MyTVPlayer too: the sheet ignores a held OK (`ignoreHeldButtons`), the phone's live
      controls keep Back with no channel, the corner messages clear the tab bar and rail (`toastPadding`), a flash
      message sits under the top row, the time left uses `common_time_left`, and a TV (`findsTv`) is not offered the
      touch layout.
  - In 1.19.0: 1.38.0 (`bbbb4d1`; merge `58ac1e0`), the touch layouts for Settings and the pages under it.
    - `ui/settings/SettingsLayout.kt` is copied as it is: `SettingsColumn`, `SettingsTitle`, `SettingsHeader`,
      `ButtonRow`, `FormRow`, `CardWithButtons`, `backToPrevious`, `PreviousPage` and `touchLines`.
    - The shared parts are as MyTVPlayer has them. `Screen.isSettings` in Navigation.kt lists every screen, and
      `hasPhoneLayout` includes it. `PhoneBackButton` is in PhoneParts.kt. `Modifier.touchHeight` is in Touch.kt
      (`PillButton` and the board rows use it).
    - On a touch layout, `SidePanel` is a `PhoneSheet`, and the sheet moves up above the keyboard (`imePadding`).
      `rememberFirstFocus` and `restoreFocusIf` do nothing there.
    - The pages: the main Settings list, Playback, Appearance (the accents two to a row on a phone), Misc, Categories
      (one list on touch: a tap on a country opens its categories under it), Playlists (the server list: on a phone, a
      server's Update now and Remove go under its card), Plex sign-in, Welcome, Backup, TMDB, About, Licences and
      Support.
    - Plex sign-in (`Screen.PlexSignIn`) is this app's own. On a touch screen, the page scrolls and has no QR code.
      On first launch, it has no back arrow, as it took Welcome's place.
    - The owner, 2026-11-25: link and backup texts say "this device", not "this TV". Sign-in on a touch screen has
      no QR code. Settings › Playlists is Settings › Servers, with Plex wording (no IPTV accounts or playlists).
    - The TMDB panel has no phone key page on a touch screen: the key is typed or pasted in its box.
    - On a TV, nothing changes, pixel for pixel.
    - `PhoneSettingsUiTest` and `PhoneSettingsScreenshotTest` are on FakePlex, with this app's pages.
    - Left out: Guide sources and Guide matching (removed in 0.6.0), and `PlaylistEditScreen`'s parts
      (`EditButtons`, `FormRow` in the form): a Plex server has nothing to type in.
    - Also from MyTVPlayer origin/main: the film page's Trailer button and the phone series page's Trailer tile (see
      **Details pages**).
    - Also 1.38.1 (`3ca857c`; merge `739b915`), core's part only. `VodTitles.clean(name, series)` takes off what a
      provider adds in brackets after a name, in one pass. `VodTitles.key` uses the series rules. `TmdbTitle.title` is
      TMDB's own title, and `TmdbClient.match` cleans a series' name with the series rules. Left out: its download
      names and `M3uVod.FILING` (no downloads or M3U here).
  - In 1.20.0: 1.39.0 (`f45f3b6`; merge `fd3d7fb`) and 1.39.1 (`0991355`; merge `3593b6d`).
    - A Continue watching card's options (the owner, 2026-11-25) are Resume, Remove from Continue watching, and About
      this movie or Go to series. Then they show what the title's More… shows (`filmMore`, `episodeMore` in HomeScreen).
    - A film gets Watched, its favourite, the server's details' options and Delete.
    - An episode gets its own options (with Delete), then the show's (`episodeAndShowActions`). The owner, 2026-11-25:
      the card has no Delete the series and no "Delete watched episodes". Here the episode is the one that
      Play plays (`carryOnEpisode`, the 1.14.0 ruling), not always the card's own.
    - `ui/vod/VodItemActions.kt` is this app's own: `filmOwnActions` (Watched, favourite, the title's options, Delete)
      and `episodeOwnActions` (description, Cast and crew, Watched, Delete). The film and series pages use them too.
    - A mark that the server does not take posts a notice (`vod_watched_not_saved`, from `VodRepository.setWatched`,
      so every screen shows it), in place of MyTVPlayer's Toast. `EpisodeCastPanel` (PlexDetailsParts.kt) is the
      episode's own Cast and crew on Home and on the series page. `TitleOptions` takes the options as `more`.
    - On a phone, the film and series pages have the tab bar (`PhoneTabFrame`, `hasTabBar`). The header tries the
      server's art, then TMDB's (`PhoneArt`). With none, the poster comes up under Back once the reads are done.
    - `LocalDeviceFormFactor` and `showsQrCodes()` (FormFactor.kt, as MyTVPlayer has them) replace 1.19.0's
      `LocalFormFactor.current.isTv` checks for the QR codes. So a TvCanvas page on a phone shows none either: the link
      panel, sign-in, the TMDB key panel and the crash page ("Open the report").
    - Left out: Download (no downloads here), `downloadMovie`, `downloadEpisode`, `episodeOf` and `setEpisodeWatched`
      (`VodRepository.setWatched` does it here), `TitleInfo.settled` (no `TitleInfo` here), Google's sign-in code and
      the sync texts. The "this device" texts and the TMDB key panel's scroll were here already (1.19.0).
  - In 1.21.0: 1.40.0 (`cfc6689`; merge `d575abb`), the touch layouts for every screen left (the owner, 2026-11-26).
    - `hasPhoneLayout` is true for every screen. Search, a person's page, More like this and a TMDB title's page have
      the tab bar (`hasTabBar`). The TV guide's phone layout (`PhoneGuide`) has none: it opens on top of the list.
    - `PhoneSearch` has the TV's results in this app's order (series, films, channels, then TV programmes), with the
      programmes' recording marks. A long press opens the TV's options (`ResultOptions`), with Record for a programme.
    - `PhoneGuide` shares the TV grid's rows (`rememberGuideRows`, and `rememberRecordings(refresh = true)`). A tap plays the
      channel. A long press opens the programme's options, with the recording ones. Each programme set to record has
      its mark.
    - `PhoneTmdb.kt` has `PhoneMoreLike` and `PhoneTmdbTitle`. A person's page stays this app's `PhonePerson.kt`,
      now under its tab.
    - Left out: catch-up (`PhoneCatchup`), the Google sign-in fixes (`GoogleAuth`, Copy the code) and its parental parts.
  - In 1.21.1: 1.40.1 (`eb2a225`; merge `899335a`), with this app's review fixes of 1.40.0.
    - "About this programme" is the first entry of the live player's More menu (the owner, 2026-11-26), not a button
      on the controls. Here the phone's live controls lose their About button too. Then come "Watch from start" or
      "Watch live", then the favourite.
    - `blocks()`, `GuideBlock` and `drawnCell` in GuideGrid.kt: the TV and phone guides draw an overlap without moving
      the later programmes (`GuideBlocksTest`). Here each block keeps its recording mark. Also 1.40.2 (`2d5bdea`, from
      this app's review): `cellAt` falls back to the programme that ends last (it is drawn), and a tap while a scroll
      runs to the edge does not move the window.
    - `NewListToTop` in PhoneLive.kt (a new list starts at the top, also after an empty one), and Earlier and Later
      that go on from the running scroll's target.
  - In 1.21.2: 1.41.1 (`b5918d7`; merge `0dd4820`). Back on a panel goes back to the panel that opened it, with the
    option used focused again (the owner, 2026-11-26).
    - Taken as MyTVPlayer has them: `OptionPlace` and `focusedAt` (ItemActions.kt), `FocusedAtTest`, and
      `testutil/PanelBack.kt`. `BoardPanel` gives its content no `LocalReturnFocus`.
    - The player: `Sheet(fromMore)`, `moreUsed`, `openMore()` and `sheetBack()`. More's list opens on the option to
      focus (`moreRow`). Here About this programme and Playback info (`Sheet.INFO`) go back to More.
    - `VodPlayerViewModel.panelBack()` also closes the player's Cast and crew (`cast`), which this app shows on its own.
      A person's page from it still keeps the panel open on that person.
    - `ItemActionsPanel` and this app's `BoardActionsPanel` take `used`. The film page (`moreUsed`), the series page
      (`optionsUsed`, `back()`) and Home's `TitleOptions` use it. Technical info goes back to More… too.
    - The series page already keeps each episode's description and credits (`described`). So its options draw
      complete when they show again, with no `rememberEpisodeCredits` cache.
    - This app's own, from its review: Back on a delete or recording question (`ItemAction.Confirmed`) goes back to
      the options, on that option (`BoardActionsPanel` keeps the option used when its caller does not). A trailer
      chosen in Other trailers closes every panel (`close` in `BoardActionsPanel` and `OtherTrailersPanel`, `dismiss`
      in `TitlePanels`): back from it, the page has none open. About this programme goes back to More when the
      programme ends (`sheetBack()`).
    - Sent to MyTVPlayer, then fixed in 1.21.3 (shared code): `focusedAt`'s label fall-back took the first of two
      options with the same label, and the first focus moved to a row when an option came in above it later.
    - Left out: the parental parts (the PIN panels): no parental controls here. Channel info: none here.
  - In 1.21.3: 1.41.2 (`dee86e7`; merge `8fa9bb1`), MyTVPlayer's answer to this app's review of 1.41.1.
    - Taken as MyTVPlayer has them: `OptionPlace` with the labels next to the option (`before`, `after`),
      `optionPlace(labels, i)`, `focusedAt`, `FocusedAtTest`, and `waitForFocus` in `testutil/PanelBack.kt`.
    - `focusedAt` finds the option by its label and its neighbours, then by the entry between the same neighbours (a
      rename), then by its place.
    - The panel follows one option, `on`: the option used, then the option the user moves to. Here this is in
      `BoardActionsPanel` (PlexBoardPanel.kt), which draws every `ItemActionsPanel`.
    - A `Confirmed` option also sets `on` when it is chosen, so "Keep it" and Back on its question go back to it. `on`
      replaces 1.21.2's own `place`.
    - Every place that notes the option used makes it with `optionPlace` (also the player's `moreUsed`).
    - This app's own, from its review: the first focus on a stand-in row (while the option used is not read yet) does
      not replace that option (`standIn`), so its row takes the focus when it comes in. Sent to MyTVPlayer. 1.21.4
      replaced `standIn` and `on` with MyTVPlayer's `FollowedOption`.
    - `ItemActionsPanelUiTest` is MyTVPlayer's, with this app's own case for a question. `ProgrammeInfoUiTest` has its
      new case on FakePlex (`guideShiftMin`). Its `PlayerViewModel` change was here already (1.21.2).
  - In 1.21.4: 1.41.3 (`d097954`; merge `65dcd0b`), MyTVPlayer's answer to this app's review of 1.41.2.
    - Taken as MyTVPlayer has it: `FollowedOption` in ItemActions.kt (here `internal`, for PlexBoardPanel.kt),
      `renamed()` and `FOCUS_TRIES`.
    - Each row has its own `FocusRequester`. When the options change, `FollowedOption.focus` gives the focus to the
      row of the option followed. Only the user's own focus moves change that option (`moving`).
    - With no option used, the panel follows its first option. A rename is taken only for an option that was in the
      panel (`seen`).
    - Here this is in `BoardActionsPanel` (PlexBoardPanel.kt). `FollowedOption` and the requesters are kept outside
      the panel's content, because the question takes the place of the options.
    - A `Confirmed` option sets the option followed when it is chosen (also by a tap), and clears `at`. So back from
      its question, its row takes the focus again.
    - It replaces 1.21.3's `on` and this app's `standIn`: `moving` covers the stand-in row.
    - PlayerSheets.kt: More's labels include the Playback heading (`pictureAt`, `infoAt`, `moreRow(option)`).
    - `ItemActionsPanelUiTest` has MyTVPlayer's new cases, this app's own cases, and a question chosen with the remote.
    - Sent to MyTVPlayer from this app's review, not changed here (shared code): `focus` can skip its request when the
      focused row at `at` was replaced by a row of another kind; focus in the `more` slot or a later link pill does not
      move `at`; the player's More does not follow a moved option yet.
  - In 1.22.0: 1.42.0 (`cbdcf50`, `20c8a45`, `57f41c6`, `98c8430`; merge `5d0ecdb`) and 1.43.0 (`e372e17`,
    `9946834`; merge `5dced61`).
    - minSdk 25 (Android 7.1), for Fire TV with Fire OS 6: core library desugaring (`desugar_jdk_libs`), Animal
      Sniffer's `coreLib2` signature, and the plain `mipmap/ic_launcher.xml` for Android before 8.0.
    - `TvLauncher.HOME_ROWS`: before Android 8.0, `publish` and `clear` do nothing, and Settings and Misc hide "Show on
      the TV's home screen" (`hasHomeRows`). `LauncherProviderTest` has its Android 7.1 case.
    - The emulator runs add Android TV 7.1, and `start-emulator.sh` also takes `sys.boot_completed` as booted and
      prints a clean log on a time-out. Here the script keeps its device profile argument and its download retries.
    - On a touch screen, the system bars show on every screen except playback. "Full screen" in Appearance (key
      `full_screen`, off by default, not restored from a backup) hides them everywhere. Taken as MyTVPlayer has it:
      `setSystemBarsHidden`, `systemBarsHidden`, `LocalBarsHidden`, `barsHiddenOn`, `BarsAndCutout`, `PanelWindow`
      and `SystemBarsTest`. Here `NoticeToast` shares `SyncToast`'s corner box, so it loses its own navigation bar
      padding too, and both crash screens (TV and touch) keep clear of the bars.
    - `OptionFocus` and `rememberOptionFocus` (ItemActions.kt) replace `FollowedOption`, with `optionLabels`,
      `OptionFocusUiTest` (rows of links and a list off screen) and `press` in UiWait.kt. A row of links keeps the
      link the user was on (`BoardLinksRow`'s `focusOn` and `onLinkFocused`, here in PlexBoardPanel.kt, also on the
      phone's wrapped links). The player's More uses it with this app's Playback heading, Picture and Playback info
      rows (`pictureAt`, `infoAt`), and `reveal` brings the option on screen first.
    - `BoardActionsPanel` keeps its `OptionFocus` outside the panel's content, as the question takes the options'
      place. A `Confirmed` option chosen calls `OptionFocus.asking` (this app's own), so Back or "Keep it" on its
      question focuses it again, also after a tap. Since 1.23.0, the shared `OptionFocus.choose` replaces `asking`.
    - This app's own, from its review: the `more` slot is in a Column that notes its focus. A new or renamed option
      then does not take the focus back from it (Search's recording options). The system bars stay hidden with the
      TV's layout on a touch screen (its canvas is as wide as the window), and "Full screen" shows only where it
      works. Both sent to MyTVPlayer, with LiveScreen's `restoreFocusPending` cleared on any key (not changed here).
      MyTVPlayer 1.43.1 has all three, and 1.23.0 takes them.
    - LiveScreen: a key in the categories clears `restoreFocusPending`, as MyTVPlayer has it.
    - Left out: core's `Base64s.kt` (core here does not use `java.util.Base64`), the Google Drive and Xtream catch-up
      parts, and `HideCategoryUiTest`'s new case (this app has no Hide category: one Live TV category for each
      server). 1.42.0's SmokeTest fix (`521ede6`) was here already (1.21.3).
  - In 1.23.0: 1.43.1 (`7d80a45`; merge `5794a11`) and 1.43.2 (`6552f34`; merge `eccc0ff`), MyTVPlayer's answer to
    this app's review of 1.42.0 and 1.43.0.
    - Taken as MyTVPlayer has it: `rememberOptionFocus(used)` and `OptionFocus.Follow(labels, reveal)` are apart, and
      the public `OptionFocus.choose(labels, i)` makes `Follow` run again. `focus` is private. `followedRow` finds the
      option again only for new labels, and only the followed row reads the link. ItemActions.kt is MyTVPlayer's again,
      apart from this app's `Cycle`, `Confirmed`, `ConfirmQuestion` and `BoardActionsPanel` parts. `OptionFocusUiTest`
      has its new case for a tap.
    - `BoardActionsPanel` (PlexBoardPanel.kt) keeps `rememberOptionFocus` outside the panel's content and calls
      `Follow` in the options' place. A `Confirmed` option chosen calls `choose` (in place of this app's `asking`).
      While the focus is in the `more` slot, the panel does not call `Follow`, so a new or renamed option does not
      take the focus from it.
    - AppRoot asks `looksLikeTv()` once (`realTv`), for `systemBarsHidden` and `PhoneOrientation`.
      `barsHiddenOn(playback, fullScreen, tvLayout)` replaces this app's own `LocalFormFactor` check, and
      `SystemBarsTest` covers it. "Full screen" reads `LocalDeviceFormFactor`. Misc asks `hasHomeRows()` once.
    - LiveScreen: only a KeyDown in the categories clears `restoreFocusPending`.
    - PlayerSheets keeps this app's Playback heading, Picture and Playback info rows (`pictureAt`, `infoAt`).
    - 1.43.2: `keepDebugSymbols` for the four native libraries in `app/build.gradle.kts`. Its HomeScreen line is
      not the same code here: the episode's description had no safe call already.
    - This app's own build warnings are fixed too: `@param:StringRes` (as MyTVPlayer has it), unnecessary safe
      calls in HomeScreen and MovieDetailsScreen, and one `Json` in `RepositoriesTest`. The card queries select `NULL`
      for `VodCard`'s grid-only fields (`CARD_EXTRAS` in Daos.kt), so that Room maps each column.
    - FakePlex answers an image that a test did not give with 404, as a server does. Its empty picture made
      Robolectric print "Failed to create image decoder" (TopBarScreensUiTest's film art).
    - This app's own (the owner, 2026-11-29): every sync waits for the address check, "Test connection" in
      Settings › Servers, and the address kind ("Local" or "Remote") on each server's row. See **The server's
      address**.
  - In 1.24.0: 1.43.3 (`e2b9924`; merge `f698b75`).
    - Taken as MyTVPlayer has them: `LocalPhonePanel` (Board.kt) and `unfoldedLeftWidth` (PhoneFilm.kt).
    - PhoneSheet provides `LocalPhonePanel`. Here the panel's sizes use `textFactor`.
    - Also: the season button for one season, the episode description that scrolls on a touch screen, and
      `Follow(labels, active, reveal)`, with their tests.
    - `SingleSeasonUiTest` is on FakePlex, whose show has one season. The upright screenshot is in
      `PhoneDetailPagesTest`.
    - `BoardActionsPanel` calls `Follow(labels, active = !inMore)`. Before, its own check did not call `Follow`.
  - In 1.24.1: 1.44.0 (`cdad3a7`; merge `53b3b95`): `player/BufferBytes.kt` and `BufferBytesTest` as they are,
    `PlaybackEngine.loadControl`'s byte limit from them, and 5 s ahead after a pause to load. The manifest had
    `largeHeap="false"` already. Left out: its phone tests' qualifiers with "+" (this app's phone tests check the US
    texts, such as "Season 1").
  - In 1.24.2, by hand: 1.45.0 (`e60836a`; merge `c202efe`): `player/DownloadRate.kt` and `DownloadRateTest` as they
    are, the engine's `setTransferListener(downloadRate)` and its `start()` in `play()`, and the speed now and on
    average in Playback info ("not known yet" until known). The Playback info sheet starts the count and stops it in a
    `finally` (the owner, 2026-12-01: counted only while the panel is open; `PlaybackInfoUiTest`). This app's own: the
    "File" line, the file's size and average bit rate from Plex (`PlexPlayback.media`), in the app's language.
  - In 1.25.0: from 1.48.0 (`5dc2e1d`), only one programme on now when a guide's programmes overlap (`onNow` in
    Format.kt, `OnNowTest`; here also in `PhoneGuide` and `NowNextLoader`). From 1.49.0 (`cfa8401`; merge `06fcfca`):
    - Taken as MyTVPlayer has them: `SpareMemory.kt` (used by `BufferBytes`), `player/FrameRateMatch.kt`,
      `ChooseModeTest` and `MatchFrameRateTest`. "Match frame rate" in Settings › Playback (key `match_frame_rate`, off
      by default). `MatchFrameRate` in `PlayerFrame`.
    - Playback info's Screen line: `ScreenInfo` is in PlaybackInfo.kt here (MyTVPlayer's StreamInfo.kt), and the
      INFO sheet passes it to `info(screen)`.
    - The baseline profile: the `:baselineprofile` module, `benchmark.yml` (by hand only) and
      `app/src/release/generated/baselineProfiles/baseline-prof.txt`. Here the journeys sign in to `PlexTvStandIn`
      (in the benchmark's process), with the real Plex Media Server that `start-plex.sh` starts on the runner. The
      benchmark builds' own app class, `BenchmarkApp` (`app/src/benchmark`, set in `finalizeDsl`), sends plex.tv's
      requests to that stand-in: release and debug builds do not have it. Left out: its guide scroll benchmark and
      channel change times (no Live TV on that server), and its catch-up, playlist and Room callback parts.
  - In 1.25.1: from 1.51.0 (`6f138bb`; merge `9f0fda7`), only the frame-rate fix: `FrameRateMatch.kt` and
    `MatchFrameRateTest` as MyTVPlayer has them (a rate change's AUDIO_BECOMING_NOISY pause is undone: `askedAt`,
    `pausedBySwitch`). Left out: its `ServerSlots`, `UpdateStats` and Last update page. 1.49.1 (merge `03f0867`, guide
    downloads at the same time) does not apply: Plex gives the guide here. 1.50.0 (merge `2777efd`) waits for the
    owner: only its toast with each part of an update (`SyncState.Together`, `syncTexts`, `VodCount`) would apply.
  - In 1.26.0: 1.53.0 (merge `82ffd81`), the update status in place of the corner message (the owner, 2026-12-04).
    - Taken as MyTVPlayer has them: `data/UpdatePriority.kt`, `UpdatePriorityTest`, the TopBar's `PlaylistSwitcher`,
      and `PlaybackEngine`'s `openCount`, `started` and `updatesWait` with their tests.
    - `ui/common/UpdateStatus.kt` is MyTVPlayer's, with this app's parts: `UpdatePart` is CHANNELS ("Channels and
      guide") and VOD ("Movies and series"). No part shows how far along it is: Plex's sync does not say.
    - `SyncState.Together` is this app's own: `refreshSource` shows both parts while both run. While a player is
      open, the movies and series update first, then the channels (`SyncOrderTest`).
    - The wait after a stream starts is core's `BeforeRequests` (PlexHttp.kt): each request of an update waits first.
      There is no `ServerSlots` here. `SyncManager`'s `updateWork` gives an update both this and `UpdatePriority`.
    - `NoticeToast` stays in the corner (`ui/common/NoticeToast.kt`, was SyncToast.kt), with `toastPadding`.
    - Left out: its guide parts (`GuideStep`, `ReadAhead`'s `onThread`, the remap import): the guide here is Plex's.
  - In 1.26.1: 1.53.1 (merge `238d22b`) and 1.53.2 (merge `421a235`), MyTVPlayer's answer to this app's review of
    1.53.0, and the update outline (the owner found the ring too small).
    - Taken as MyTVPlayer has them: `updatesWait` checks each second whether a player is still open, the phone's
      update sheet closes for playback, `UpdateOutline` around the whole server switcher (`BarItem(padded = false)`)
      and `UpdateOutlineUiTest`. The outline's arcs fill only when a part is done: Plex's sync does not say how far
      along it is.
    - Left out: 1.53.2's count race in `VodRepository.sync`. The Plex sync has no two-list counts.
  - In 1.27.0: from 1.56.0 (`5f44d54`; merge `7e8352d`). The owner, 2026-12-08: the Plex options stay as they are.
    - Only the TMDB-only options always show: Play trailer and Other trailers (TMDB's, on the title pages) and More
      like this. Without a TMDB key, each opens the TMDB key panel (`tmdbOption`, `AppContainer.askTmdbKey`,
      `TmdbKeyPanel(needed = true)` in AppRoot). With a key and no TMDB data, each is greyed out
      (`ItemAction.Run(enabled = false)`, `BoardOption(enabled)`).
    - Cast and crew, About, Technical info, the links and the episode's own Cast and crew come from Plex first, so they
      show as before.
    - `AppContainer.tmdbOn` (`TmdbRepository.on`, null until the settings are read) is the one flag that the pages,
      Home's cards, the person's page and the player read. `titleActions` takes it with `askKey`, and gates More like
      this itself. A key added from the panel makes the open page or player read TMDB again (`onTmdbKeyAdded`). The
      series page notes a season as asked of TMDB only with a key, so a key added later fills its episodes.
    - Taken as MyTVPlayer has them: the TMDB key panel's text (16 sp on a phone, it always scrolls, Save closes it
      when TMDB accepts the key), `Muted(plain)`, `waitForEnabled` and the phone header with the title over the poster
      (`BUTTON_ROOM`).
    - The player's More has no trailers, as before (`titleActions(trailers = false)`). Left out: the guide matcher's
      call signs (no guide matching here).
  - In 1.27.1: 1.56.1 (`974e2f8`; merge `462604f`). The launcher's pictures come from the app's Coil disk cache
    (`LauncherImages`, `LauncherCards.kt` as MyTVPlayer has them). A picture that is not there is downloaded once by
    the app's loader (`container.http`), into that cache. `launcherImage` is deleted. The owner asked for one download
    path and one cache, after this app's posters showed only placeholders on the launcher until a restart.
  - In 1.27.2: 1.56.2 (`bdcc460`; merge `f7d230e`), from this app's review of 1.56.1. `LauncherImages` removes a
    cached answer that is not a picture (an error page) once it is older than `RETRY_MS` (1 hour), so the picture
    downloads again.
  - In 1.27.3: 1.56.3 (`b1996e1`; merge `42b4250`). A cached error page dated in the future (the TV's clock was put
    back) is also removed, so the picture downloads again. `LauncherImages.kt` is as MyTVPlayer has it.
  - In 1.28.0: 1.58.0 (`083a071`; merge `2dadb06`). A launcher (MyTVLauncher) shows a Play Next card's Continue
    watching options (the owner, 2026-12-10).
    - Taken as MyTVPlayer has them: `ItemOptionsActivity` (action `<applicationId>.action.ITEM_OPTIONS`, extra `key`,
      `Theme.MyPlexPlayer.Options`), `ui/home/LauncherOptions.kt`, `AppContainer.launcherScreen`,
      `LauncherSync.carryOn`, `cardKey` and `cardTarget`. The key is the same here: `playlistId:kind:itemId`.
    - AppRoot opens the chosen screen with `openCard`. `showPlaylist` keeps this app's look at the play state (not
      `sync.switchTo`).
    - `CarryOnOptions` needs nothing of Home's: it does its server work in the app's scope (`AppContainer.answer`).
      `HomeViewModel`'s `forget`, `setWatched`, `deleteMovie` and `deleteEpisode` are deleted.
    - Its Toast fixes do not apply: these options post notices here. `ItemOptionsUiTest` is on FakePlex.
  - In 1.29.0: 1.59.0 (`b26b2a4`; merge `ea0d453`). The launcher's options also open for a favourite channel's card,
    and for a film's or series' card, without Move (the owner, 2026-12-10).
    - Taken as MyTVPlayer has them: `LauncherSync.optionsTarget` (in place of `carryOn`; only a card of the server in
      use), `channelKey`, `pageKey`, `launcherTile`, `VodRepository.favouriteCard` with its two queries, `TileOptions`'
      `movable`, a channel card on Favourites counted as a favourite until the favourites are read, and HomeViewModel's
      changes on the app's scope.
    - This app's own: the recently added rows' cards have the same keys as the favourite rows' cards. So a film or
      series that is not a favourite gets a recently added card's options (`HomeTile.New`, from `VodRepository.card`).
    - Left out: its `hide` (no Hide here) and TestApp's `awaitStopped` (`stopAppWork` here waits for the app's work).
  - In 1.29.2: 1.60.0 (`f3c8715`; merge `691b035`), at the owner's request (2026-12-12). Another app (MyTVLauncher)
    opens Search through the `.Search` entry (action `<applicationId>.action.SEARCH`), as it opens the TV guide.
    - Taken as MyTVPlayer has them: `MainActivity.entryScreen` and `ENTRIES` (in place of `asksForGuide`),
      `AppContainer.openEntry` (in place of `openGuide`), the public `GUIDE` in AppRoot.kt and `LauncherOpenUiTest`'s
      `entryOpens`.
    - This app's own: `openEntryForApp` (was `openGuideForApp`) still opens Home in place of the guide when the server
      has no Live TV.
  - In 1.30.0: from 1.61.0 (merge `960976f`), the rating on film and series posters (the owner, 2026-12-13).
    - Taken as MyTVPlayer has them: `RatingBadge` and `ratingText` (Components.kt; `starRating` deleted),
      `FavouriteBadge`'s `BoxScope` content, `VodCard.rating` (the card queries and `gridQuery` select it) and
      `PhonePoster`'s `rating`.
    - This app's own: the rating is the server's default one (the owner: "Plex usually gives a default rating, as well
      as per provider ratings. Only the default is needed for the posters"). The sync saves the title's own
      `audienceRating`, else its `rating` (`PlexSources.defaultRating`), not a score by source. The films grid shows a
      film's progress in place of its rating.
    - Left out: its `validRating` (the details pages here show the details' rating only when the server lists no
      scores) and its IPTV category parts.
  - In 1.30.2: 1.62.3 (`518e8cd`), the audio track chosen by the device's language, then the best quality that the
    device can play (the owner, 2026-12-16). `AudioTrackSelector`, core's `AudioPolicy` and their tests are as
    MyTVPlayer has them.
  - In 1.31.0: from 1.63.0 (`cfa8563`; merge `807d5f1`), the season's options: holding OK or Menu on a season's
    button (`SeasonPill(onLongClick)`), or a long press on its chip on a phone, offers "Mark season as watched" and
    "Mark season as unwatched" (`SeriesPanel.SeasonOptions`). Here the mark is Plex's: one `/:/scrobble` or `/:/unscrobble` of
    the season's own key (`SeasonInfo.key`, from each episode's `parentRatingKey`), then the series' state comes back.
    A season with no key has no options. Left out: its `markEpisodesWatched` and `forgetEpisodes` (local rows only), and its Xtream category parts.
  - In 1.31.1: from 1.64.5 (merge `2c2cddb`), only the favourite channels' `CROSS JOIN` from the favourites
    (`CHANNEL_FAVOURITES` in Daos.kt): SQLite 3.53 read every channel first, Robolectric's 3.32 did not. `QueryPlansTest`
    checks the query's form and its plan, and that `byNumber` uses the index on the number. Left out: `+hidden` in
    `byNumber` (its plan is right here), the catch-up lists and `searchProgrammes` (each Plex channel has its own guide
    key, so each programme is read once), and 1.64.6's guide writes (owner's choice, 2026-12-23).
  - In 1.32.0: Search from 1.65.0 (`64a07d0`; merge `152fc89`) and 1.66.2 (`789cd76`). The closest names first
    (`CHANNEL_CLOSENESS`, `TITLE_CLOSENESS` in Daos.kt; a typed channel number's channel first), the typed words in
    order (`searchArg`), 30 of each kind with "More results" (`SearchKind`, `SearchLimits`, `SearchRepository.more`,
    `MoreResults`, `titledRow(after)`), and the full channel name on Search's cards (`ChannelCard(category)`,
    `FoundName`). Here a Plex server's one Live TV category has no name, so Search passes a blank category and
    `FoundName` leaves out its line. The phone's cards take `fullName` (MyTVPlayer keys it on `detail`, which this
    app's card has not). `SearchOrderTest` and `ChannelNameLinesUiTest`'s Search cases are on this app's data. Left out:
    1.65.0's grid sort and Categories scroll bars (the next release), and its category name codes and languages (IPTV).
  - In 1.33.0: the rest of 1.65.0 that applies. The grids' Sort has "Highest rated" and "Lowest rated" (`VodSort`
    `RATING_HIGH`, `RATING_LOW` in `gridQuery`; the lowest first leaves out the titles with no rating, and equal ratings
    are in Title order), and Settings › Categories' lists have scroll bars (`ui/common/ScrollBar.kt` and
    `ScrollBarTest` as MyTVPlayer has them). Left out: its database version 21 indexes and `sortedCards` (for 200,000
    films; a Plex library has thousands, and this app's Title and Year orders sort in SQL already) and its "default"
    order's name (here Newest stays).
  - In 1.34.0: 1.66.0 (`814f28d`; merge `ee2ddff`), "Play trailers with" in Settings › Misc (`TrailerApp`, key
    `trailer_app`, kept by a restore). `ui/common/TrailerApps.kt` and `TrailerAppsTest` are as MyTVPlayer has them,
    and `rememberTrailerOpener` reads the setting before the press. Only TMDB's YouTube trailers go to the app chosen:
    a server's own trailers play in this app.
  - In 1.35.0: 1.66.7's Move (`a0f8749`): Move starts at once, and each step shows at once, also while an update holds
    the database. `ui/common/MoveFavourite.kt` is as MyTVPlayer has it (`FavouriteMover` with `MovedOrders`, one in
    `AppContainer.movedOrders`; `arranged()` in `titledRow` and Home's channel row), apart from this app's `save()`:
    it sends a channel move to Plex (`Favourites.moveEnded`), and when Plex refuses it, `putBack` stores the first order
    through `MovedOrders` (`putBack`), after the move's own writes, unless a later move changed the order since. Only
    Home's rows show a step at once: Live TV's Favourites and the grids are paged lists, as in MyTVPlayer. `MoveFavouritesUiTest` has its three cases on this app's
    channels, and one for Plex's refusal. Left out: its copy of favourites' pictures (`PlaylistCopy`: none here) and
    QueryPlansTest's new helpers (this app's test already checks each query's text).
  - In 1.35.1: the shared parts of 1.66.8 (`e11c594`), 1.67.0 (`6f2dc0a`) and 1.67.1 (`81079ec`; merge `1f768f2`).
    - A removed server goes at once (`PlaylistRepository.remove`). Its channels, categories, guide matches, films,
      series and guide are deleted in the background in pieces (`clearRemains`, `PlaylistDao.deleteSome…`,
      `deletedWithRows`, `EpgDao.clearSomeProgrammes`, `AppContainer.clearPlaylistRemains`), also at the app's next
      start (`firstScreen`). The backup and the list of guides leave out what a removed server left (`HAS_PLAYLIST`,
      `SOURCES_OF_DELETED` in Daos.kt). A server's id is never used again: Room's `autoGenerate` is AUTOINCREMENT.
      `DeletePlaylistTest` is on FakePlex, with a second server, and `QueryPlansTest` checks `deletedWithRows`' plan.
    - `PlaybackViewModel.flash(text, ms)`, `hasPlayed` as `internal var`, and `PlaybackEngine.renderersForTests`, as
      MyTVPlayer has them. `testutil/SinkRenderers.kt` and `FakeTs.kt` are copied as they are. FakePlex's
      `FileReply.Playable` serves a minute of `fakeTs`, and `FilmPlaysTest` plays a film with it.
    - Left out: catch-up's parts (`DirectRanges.kt`, core's `TsTimes`, `PlaybackEngine.play(fileTimes, fromByte)`,
      `byteAt`, `rangesServed`, the catch-up player), "Resume from last played" and its sync (`ChannelPlayerViewModel`
      is not here), `PlayerViewModel.startOver()` (no catch-up's Start over here), and the episode table's delete (no
      episode table here). 1.66.8's Search length check was here already (1.32.0).
  - In 1.35.2: from 1.67.3 (`dd265b1`; merge `3aad604`), where MyTVPlayer took this app's file labels (the owner,
    2026-12-24). `LabelRow` is in the shared `DetailsParts.kt` as MyTVPlayer has it (PlexDetailsParts.kt's copy deleted).
    The TV film page gives the plot one line fewer when large text, the cast and the labels all show (`tight`):
    `FilmLabelsUiTest` found the buttons 4 dp below the cast's heading here. 1.67.2's episode size in `episodeLength`
    was taken back by 1.67.3, and its section titles and category codes are IPTV only.
  - In 1.36.0: 1.67.4 (`471c1ee`; merge `c2518cf`), a series' counts as labels (the owner, 2026-12-27, in place of the
    2026-11-17 ruling "6 series (3 available)").
    - `ui/vod/SeriesCounts.kt` is as MyTVPlayer has it (one name differs: `R.plurals.vod_season_count`). It draws from
      plain numbers: `ShowCounts`, `SeasonCounts`, `UnwatchedDot`, `UnwatchedBadge`, `counted`.
    - This app counts in its own way (`SeriesStatusLines.kt`). The whole show's totals are Discover's, then TMDB's
      (`SeriesStatusInfo`). A season's total is TMDB's (Discover has none). The seasons and episodes that the app has
      are the server's.
    - What is not watched is the server's own word, not this device's play positions: `PlexSources.seriesState` gives
      `SeriesUnwatched` (the show's leafCount less viewedLeafCount, and each season's from its episodes' `viewCount`)
      through `VodRepository.observeUnwatched`. So an episode started again after it was watched stays watched, as in
      Plex. Until the page reads it, the poster has the count saved with the show (`showUnwatched`) and the season
      buttons have none.
    - A show with only its specials on the server has no counts (the totals alone would say that it has them all).
    - The facts line has only the show's year, genres and rating (`seriesFacts(show, d)`). `seasonCountText` and
      `vod_seasons_available` are deleted. The poster still shows the open season's poster.
    - UK English says "series" for a season, so `vod_season_word`, `vod_seasons_word` and `vod_seasons_of` have entries
      in `values-en-rUS` and `values-en-rGB`.
    - `SeriesCountsUiTest` is on FakePlex. `said` and `waitForLabels` (UiWait.kt) read a row's labels.
  - In 1.38.0: the shared parts of 1.69.2 to 1.71.1.
    - From 1.70.1 (`08a1896`; merge `bf38440`), "Picture position" on a phone or a tablet, as MyTVPlayer has it. See
      **Picture position** below. `Picture.kt` and its tests are the same.
    - 1.71.1 (`7998064`; merge `9227447`), in place of 1.69.2's: `KeepInView` in `MoveFavourite.kt`. While a favourite
      moves, its list scrolls as for the card with focus (`LocalBringIntoViewSpec`: about a third of the way along on a
      TV), so the next place shows. The file keeps this app's own `save()` and `putBack`.
    - From 1.71.0 (`8890a71`), only core's `StallWatch.kt` and its test, so that the file stays the same. The engine
      here does not count its requests (`Sample.requests` stays 0), so nothing changes: a wait here is 60 s at most,
      less than its 90 s for all requests. The count is for providers that answer "503" after 10 s.
    - Left out: 1.69.2's list of playlists after a delete, 1.69.3's address of the free guide, 1.70.0's user agent
      setting and 1.71.0's catch-up times (IPTV only).
  - In 1.39.0: from 1.70.0 (`6cea34a`), the phone player has no "Next episode" button, as on a TV (the owner,
    2026-12-30). "Episodes" opens the series page.
    - Also 1.72.0 (`94cd61b`; merge `fd743d8`): a card's options are the same on every screen (the owner, 2026-12-30).
      See **A card's options** below. `VodOptions.kt` and `FindProgramme.kt` are this app's own (its options have the
      Plex parts). `vodActions` is deleted. Left out: Download, and its `rememberTmdb` (none here).
  - In 1.40.0: 1.73.0 (`b6f2dc3`; merge `ebd5f39`): the options menu on the posters of "More like this" and of a person's
    page, when the server has the title (`PickedTitle`, `VodCard.picked`, `TitleCard(onLongClick)`). This app's own: a
    title deleted there leaves "In your library", or is only TMDB's suggestion again (`deletedTitles`),
    and its own page under them closes (`awaitDeleted`). Left out: the
    show's favourite option on an episode's Continue watching card (here already).
  - 1.64.0 to 1.64.3 (the playlist's phone page) do not apply. Their changes to the shared core `net/PhoneForm.kt`
    (`PhoneField`, `PhoneInput`, `PhoneChoice`), `ui/common/PhoneEntry.kt` and the renamed `settings_phone_*` strings
    are not taken (the owner, 2026-12-22: "leave PhoneForm as it is"). So `PhoneForm.kt` here is MyTVPlayer's from
    before 1.64.0, with its one-value form for the TMDB key page. 1.64.1's `PhoneDetailFrameUiTest` fix is here.
  - 1.57.0 (short channel names, `ShortChannelNames`) does not apply. Each server has one Live TV category, and Plex
    names the channels, so no category name starts a channel's name.
  - 1.54.0 (merge `adc7ac3`, skip forward in paused live TV) does not apply. Plex Live TV is HLS here, and the play
    bar already seeks within its window, also forward to live after a pause. 1.55.0 (merge `33bb8fe`, "downloading"
    in the update status) does not apply either: a Plex update has no single list download.
  - 1.41.0 (`7c1c214`; merge `9d45cfe`) does not apply. This app has no channel More info or Channel info, one Live TV
    category for each server, and no `ChannelOptionsPanel`.
  - 1.67.5 (merge `5f07871`), 1.67.6 (merge `2dfe8e5`), 1.68.0 (merge `f6bb081`), 1.69.0 (merge `a3779b1`) and 1.69.1
    (merge `bbef114`) do not apply: Xtream seasons, catch-up, the playlists' sync between TVs and proxies. 1.69.0's
    update at a switch only when it is due (12 hours) was here already (`isStale`).
  - Since 1.8.17: 1.8.19's check of core against the app's minSdk (`ed35402`, Animal Sniffer; its Xtream date fix
    doesn't apply). 1.8.18, 1.8.20, 1.9.x (parental controls), 1.10.x and 1.12.0 (sync between TVs through Google
    Drive: Plex keeps play state itself) and 1.11.0's proxy per playlist don't apply. 1.11.0's external IP next to the
    VPN badge is in 1.1.1 (`becbc56`, without its Drive sync part).
- **Where a change is made first** (the owner, 2026-10-25): a feature or fix both apps need (the player, remote keys,
  menus, the guide's screens) is made in MyTVPlayer first, then cherry-picked here, so the shared code stays the same
  and ports apply cleanly. Plex-only work (sign-in, servers, play state, Live TV, DVR) is made here only.
  - New phone and tablet layouts are made in MyTVPlayer first, then ported here (the owner, 2026-11-25). Since
    1.21.0, every screen has one.
  - Home's rows, the menu's order and search results' order differ from MyTVPlayer on purpose (Live TV last, 0.5.0):
    a port touching HomeScreen, TopBar's `Tab` or SearchScreen's results expects conflicts there.
  - The TV guide goes 8 days ahead here (`GUIDE_DAYS` in `data/PlaylistRepository.kt`, 0.17.3: as far as Plex's own
    guide; its sync reads it too), 3 in MyTVPlayer: a port touching GuideGrid's `nextWindow` expects a conflict there.
- **The move to Plex is under way:** the plan, step by step, is in `ROADMAP.md`. M3U and the free playlist went in
  0.2.2, Catch-up in 0.4.2 (DVR replaces it), and Xtream, added guides and guide matching in 0.6.0: every source is a
  Plex server. The database still has a few things named for playlists and providers (`playlist`, `providerEpgId`,
  `channel_epg_mapping`), kept to leave the schema and MyTVPlayer's shared code as they are.

See also:
- `RELEASING.md`: signing and how releases work.
- `ROADMAP.md`: what's planned.
- `CHANGELOG.md`: what changed in each version.

## Standing instructions from the owner
- **Write in plain English.** Use the `plain-english` skill (`.claude/skills/plain-english/SKILL.md`) for all
  documentation, code comments that explain behaviour, commit messages, PR descriptions and release notes.
- **Run `/simplify` and `/code-review` before every commit.**
  - Apply their findings, or note why one is skipped.
  - Never commit first and review afterwards.
  - Spikes (`spikes/`) don't need them (the owner, 2026-10-30: only the main app is reviewed).
- **No test APKs unless asked.** CI builds no APK on pushes; APKs are built only for release tags and by the Test build
  workflow below. Build a debug APK only when the owner asks for one.
  - To give the owner a test APK (the owner, 2026-12-01), push the test code to the working branch and start the **Test
    build** workflow (`test-build.yml`, input `note`) on that branch: `gh api -X POST
    repos/TheITGuyGlobal/MyPlexPlayer/actions/workflows/test-build.yml/dispatches -f ref=<branch> -f inputs[note]=<why>`. It
    replaces the pre-release `test-build`, so the link the Fire TV's Downloader app takes stays the same:
    `https://github.com/TheITGuyGlobal/MyPlexPlayer/releases/download/test-build/MyPlexPlayer-test.apk`. The workflow
    builds with `-PtestBuild=<version code>` (`app/build.gradle.kts`), so the APK installs next to the released app as
    "MyPlexPlayer test", and a newer one installs over an older one. Its backup file is the released app's own file. Test-only code never goes to `main`: restart the branch from `origin/main` afterwards.
- **Steer clear of any reference to, or hint of, piracy.** This applies to code, docs, store text, changelog and commit messages.
- **Keep overhead and risk low.** Prefer small, well-tested changes, and don't widen a release on your own initiative.
- **Flaky tests must be root-caused and fixed.**
  - Don't re-run CI hoping for green.
  - Never skip, disable or quarantine a test.
  - Don't just raise timeouts.
- **Long waits (CI, test loops, agents) go in the background**, so the conversation isn't blocked.
- **Answer the owner's questions straight away** (the owner, 2026-10-25): when they ask something, pause the work,
  answer first, then carry on. Leaving a question waiting behind other work reads as ignoring them.
- **Release every merged app change** (the owner, 2026-10-25: "always build until I say otherwise"): once an app PR
  is merged, start `release.yml` (step 8) and give the owner the release link.
  - A large feature that comes in steps is released once, when all its steps are merged (the owner, 2026-10-31,
    for DVR). It has one version number: the first step's PR bumps the version, and each later step adds to that
    version's changelog section, with no new number.
- **When the owner says "don't release until X", don't merge or release** until they confirm.
- **Amazon Appstore: never change a submission without the owner's approval** (the owner, 2026-12-03). Never delete an
  APK, an edit or a submission, and never add a new APK file or a new submission, unless the owner approves it first.
  If the Amazon upload cannot replace the APK or cannot submit, stop and tell the owner. Amazon's review is slow and
  needs many emails with its support.
  - **Send each release to Amazon too** (the owner, 2026-12-27: "always release to Amazon in the same way as you did last
    time"): once the GitHub release is out, start `amazon-upload.yml` on `main` with input `tag`, which replaces the APK
    and submits it. This is the approval for that way only. If the run stops (for example, the last submission is still
    in review), change nothing at Amazon and tell the owner.
- **Only the app's own text is translated**: see **Languages** below.
- **Release notes are English only**, on GitHub and in Play's "What's new" (translated Play notes: not worth the work).
- **Release notes are short** (the owner, 2026-10-27, again 2026-11-14): a bullet list, one brief sentence per change
  (about 12 words at most), no bold lead-ins, explanations or "so that" clauses.
  - Write each sentence by the `plain-english` skill (the owner, 2026-11-15): active voice, simple words.
  - If a new feature is off by default, add one sentence that says where to turn it on.

## Process for each change or release
1. Make the change with tests. Check that a new test fails without the fix.
2. Run the checks and the related tests locally. CI runs the full set (the owner, 2026-12-28), and a pull request is
   merged only when it is green.
   - `./gradlew ktlintCheck detekt lintDebug`
   - The tests of the code that changed, and of the code that uses it: `./gradlew :app:testDebugUnitTest --tests
     '*LauncherSyncTest*'` (one `--tests` for each class). For a change in core, also `./gradlew :core:test`.
   - Run the full set here (`./gradlew :core:test :app:testDebugUnitTest`) for a change to code that most screens or
     tests share (the player, the database, FakePlex), a large port from MyTVPlayer, and a library or build tool upgrade.
   - `./gradlew ktlintFormat` fixes most style issues. Rerun `ktlintCheck` afterwards, because the format task itself exits non-zero when it changed something.
3. Run `/simplify`, then `/code-review`, then apply their fixes.
4. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`, for every PR that changes the app, released or
   not (except a later step of a feature released once, see the standing instructions): the patch number for fixes and small changes, the minor for a notable feature (1.1.0: languages).
5. Add a `## x.y.z` section at the top of `CHANGELOG.md`, written for people using the app.
   - A release's notes are its section plus those of any unreleased versions since the last release
     (`.github/scripts/release-notes.sh`). For Play's "What's new" (500 characters), `play-notes.py` keeps the whole
     bullets that fit in about 420 and adds a link to the full notes, so put the change users notice most first.
   - Fix a published GitHub release's notes with the **Release notes** workflow (`release-notes.yml`, input `tag`),
     which rewrites them from CHANGELOG.md without rebuilding. It doesn't touch Play: change Play's notes in Play
     Console.
6. Commit with the session's attribution trailers, then push to the working branch and open a PR to `main`.
7. When CI and the emulator runs (if the PR has them; see below) are green, merge the PR (merge commit).
   - CI runs on pull requests only (or by hand): a merge to `main` would repeat what its PR checked (the owner,
     2026-11-24). A push to a branch without a PR runs nothing, so open the PR to get CI.
   - CI has two jobs that run at the same time (2026-12-28, as MyTVPlayer; one after the other, they took about 15
     minutes): `checks` (`ktlintCheck detekt lintDebug`) and `tests` (`:core:test :app:recordRoborazziDebug`: the unit
     tests, recording screenshots to `app/screenshots/`; don't commit those unless meant to). The emulator runs are on PRs (or started by hand), and skipped when every
     changed file is one that can't reach the app: `.md`, `docs/`, `store/`, JVM tests and screenshots, or the other
     workflows and their scripts (the list is `paths-ignore` in `emulator.yml`).
8. Releases are built only for a tag, never for a plain merge to `main`. For now the owner wants one after every
   merged app change (see the standing instructions): start `release.yml`
   for `v<versionName>` on `main`. It signs and publishes the GitHub release with the APK and SHA256SUMS.
   - **It does not run the checks and tests again** (the owner, 2026-11-24): the pull request's CI ran them. Its first
     step ("Pull request CI passed") refuses a commit that is not a pull request's merge, a pull request whose last
     commit was behind `main` when it was merged, and one whose CI's `checks` or `tests` (or any other check) did not pass. So
     merge `main` into a pull request that is behind, and let CI pass, before the merge. With no cached Robolectric
     images, the release runs one small test for each SDK level in the cache key (28 and 34), only to fetch
     them for the cache that pull requests read. A test with a new SDK level needs a test of it in that step too.
   - **From a Claude session, run the workflow by hand:** tag pushes from a cloud session have failed with HTTP 403
     (with either repo name as the remote), while pushes to the working branch work. Use the GitHub MCP tool
     `actions_run_trigger` with method `run_workflow`, `workflow_id` `release.yml` and ref `main`. It tags
     `v<versionName>` itself.
   - **Check first** that the version bump is merged to `main`. The workflow itself refuses a run from another branch,
     or one for a version that already has a release, or (started by hand) a tag: a tag left by a failed run must be
     deleted first.
   - From a normal checkout, pushing the tag also works: `git tag v1.0.2 && git push origin v1.0.2`.
   - A change with no app changes (CI, tests, docs) is merged without a version bump, changelog entry or release.
   - The signed Play bundle (`.aab`) goes to Play's closed testing track, and is a run artifact called
     `MyPlexPlayer-<version>-play-bundle`, kept 90 days.
   - If only the Play upload failed (the GitHub release is out), run `play-upload.yml` on `main` with input `tag`
     (e.g. `v0.2.1`): it uploads that release's bundle again. Don't re-run the release.
   - Versions `0.x` (or dev-key signed builds) are pre-releases. `1.x` and later are full releases.
9. Confirm the release exists (`get_release_by_tag`), then give the owner the release link and the `.aab` artifact link
   (`actions_list` with method `list_workflow_run_artifacts` and the release run's id). For when testers see it, see
   RELEASING.md › Google Play.

## Working from a Claude Code cloud session
- **GitHub tools:** use owner `TheITGuyGlobal`, repo `MyPlexPlayer`.
- **CI results:** for each PR, call `subscribe_pr_activity` (repo `MyPlexPlayer`) so its CI results wake the session.
  - Each run (CI, the emulators) reports on its own: check them all with `pull_request_read` (`get_check_runs`).
  - Keep one `send_later` check as a safety net (CI and the emulator runs take about 5 minutes). Use it alone for runs
    outside a PR (a release, about 6 minutes; release notes) or if another agent already watches the PR.
- `merge_pull_request`'s `expectedHeadSha` needs the full 40-character SHA.
- Work on the session's designated branch. Once its PR is merged, restart the branch from `origin/main` for any
  follow-up (`git checkout -B <branch> origin/main`); never stack new work on merged history.
- The local `main` can be stale: compare with `origin/main` after `git fetch origin main`.

## Languages (since 1.1.0)
- The app's languages are `AppText.languages`, with UK English the default in `values/`. Strings are split by area
  (`strings_<area>.xml`).
  - Every new string needs es, pt-BR and fr translations. If the US wording differs, it also needs entries in
    `values-en-rUS` and `values-en-rGB` (see the comment there).
  - A new language needs a `values-<qualifier>` folder, an entry in `AppText.languages` and one in
    `androidResources.localeFilters` in `app/build.gradle.kts`. Otherwise release builds drop its strings;
    `EnglishStringsTest` checks this.
- **Text the app defines** comes from string resources: `stringResource` in composables, `appString` / `appPlural`
  (AppText.kt) elsewhere.
- **Text from users, playlists and guides is shown as it is:** playlist, guide, channel and category names, titles.
- **Saved data stays language-neutral.** The app saves blank values, ids or codes and names them when shown:
  `programmeTitle`, `categoryLabel` / `.label`, `GuideError.text`, `groupLabel` (in `data/CoreText.kt`) and the episode
  and season names. Never save app words (an English "Other" or "No title" was saved before 1.1.0). `SavedTextTest`
  covers this.
- **Check that translated text fits** with the store screenshots in a language:
  `./gradlew :app:recordRoborazziDebug --tests '*StoreAssetsTest*' -PstoreAssets -PstoreLanguage=<tag>` writes them to
  `app/build/store-assets/<tag>/`. Without `-PstoreLanguage` it rewrites the committed store listing assets
  in `store/`: for that, use the command in `store/README.md`.

## Gotchas learned the hard way
- **Android regex is ICU, not Java.** A bare `}` in a regex passes on the JVM (where Robolectric runs) but crashes on devices. That crashed M3U setup in 0.9.5. `RegexPortabilityTest` (one in core, one in app, sharing core's `RegexPortability` test fixture) checks every `Regex(...)` literal. Escape braces.
- **`core` is checked against the app's minSdk by Animal Sniffer, not by lint.** Lint does not check API levels in a
  plain JVM module. So a Java API newer than minSdk compiles and passes the JVM tests, then crashes older devices
  (`LocalDate.EPOCH` needs Android 14; issue 94). `:core:animalsnifferMain` checks core's classes against the
  `gummy-bears-api-<minSdk>` signature (its `coreLib2` form, which adds what desugaring gives), and `:core:test` runs
  it. `minSdk` is in `gradle/libs.versions.toml`, for the app and the check. The check does not cover core's libraries
  (OkHttp, coroutines, serialization).
- **minSdk is 25 (Android 7.1), for Fire TV with Fire OS 6** (1.22.0, from MyTVPlayer 1.42.0). `java.time` comes from
  core library desugaring (`desugar_jdk_libs`), as Android has it only from 8.0. `java.util.Base64` is not desugared:
  use Kotlin's `kotlin.io.encoding.Base64`. Lint and Animal Sniffer report other APIs that are too new.
- **Robolectric UI tests:**
  - **Compose rules:** use `createUiComposeRule()` / `createUiComposeRule<Activity>()` from `testutil/ComposeRules.kt`, not `createComposeRule()`.
    - The plain rule runs effects on an unconfined dispatcher. Room flows collected with `collectAsState` then resume on Room's `arch_disk_io` threads and race the main thread's recomposition, so updates get lost now and then.
    - That was the cause of long-running flakes (a tab or category not showing). The real app is unaffected.
    - The emulator's `SmokeTest` uses it too (1.21.3): `ComposeRules.kt` is in `app/src/sharedTest`, which both test
      source sets compile, and detekt scans. With the plain rule, a coroutine that returned from `Dispatchers.IO`
      recomposed on that IO thread. Google TV 16 then sometimes failed ("The current thread must have a looper!", or a
      broken slot table). An outer rule's `after()` stops the queue consumer once the activity is closed.
  - Clear each test's `Navigator` (its ViewModelStores) at teardown with the `Navigators` rule
    (`@get:Rule(order = Navigators.ORDER)`, in testutil/Navigators.kt): otherwise ViewModels and ExoPlayers from earlier
    tests keep running into later ones.
  - `TestApp.onTerminate` runs the main looper down before Robolectric resets it: Compose's `AndroidUiDispatcher.Main`
    is a process-wide lazy, and if Robolectric drops its posted run it never posts again, so every later test's paged
    lists (`collectAsLazyPagingItems`) stay empty. That made failures depend on which test ran before.
  - `createUiComposeRule` reads kotlinx-coroutines-test's private `dispatchEvents` by reflection (no public hook in
    1.10.2; an IdlingResource isn't consulted by performScrollToNode, which then loops until out of memory). A
    coroutines upgrade that renames it fails every UI test at once.
  - **Waits:** go through `waitAdvancingClock(stepMs)` in `testutil/UiWait.kt`, because the main looper is paused. Use step 0 to run due work, and a step greater than 0 when delayed work (debounces, timeouts) must happen.
  - **Settings start from defaults:** the settings DataStore is process-wide, so `TestApp` and `PlainApp` reset it when
    each test ends. A test sets only what differs from the defaults (in its `setUp`).
  - **Pictures do not pass from test to test:** `TestApp.onTerminate` resets Coil's process-wide loader last (as
    MyTVPlayer does). Its cache keeps a picture by the server's address and port, and a later FakePlex can get the port
    of an earlier one.
  - **A slow server in a test:** hold FakePlex's reply (`sectionsHeld`, `guideHeld`, `metadataHeld`) and let it go when
    the test is ready, in place of a delay in milliseconds. `FakePlex.close()` lets held replies go, and it throws a
    fault of the fake itself. Such a fault gave the app no answer before, and one test waited 60 s for it.
  - **A greyed-out option in a test:** an option can be greyed out until the server or TMDB answers, and a click on it
    does nothing. Use the shared `click(text)` (testutil/DetailPages.kt), which waits until the option can be used.
  - **A panel is its own window:** `SidePanel` dialogs are separate windows. Send keys to the right root (`onAllNodes(isRoot())`).
  - **Thread dumps on timeout:** `otherThreads()` in UiWait.kt dumps the other threads when a wait times out.
  - **Images on two threads at once abort the test JVM** (exit 134, "JniConstants … Class not found: java/nio/…"):
    Robolectric's native graphics set themselves up unsafely. `TestApp` and `PlainApp` call `lookUpNioClasses()`
    (testutil/NativeGraphics.kt) first, so a new test application class must call it too.
- **What keeps CI fast** (the owner, 2026-12-28; MyTVPlayer's changes and its measurements):
  - The app's tests run in 3 JVMs on 4 cores (`maxParallelForks`).
  - No coverage reports: Kover is removed, as nobody read them.
  - Lint does not read the test code (`ignoreTestSources`; ktlint still checks all of it, and detekt the JVM tests),
    and a release build does not run lint again (`checkReleaseBuilds = false`: the pull request ran `lintDebug`).
  - A test of code that only reads `Build.VERSION.SDK_INT` sets that number (`AllAudioChannelsTest`), in place of
    starting another Android.
  - MyTVPlayer's merge of repeated tests (its PR 268) is left out (the owner, 2026-12-28): it saves only seconds, and
    merged tests can check less.
- **Detekt limits:**
  - `AppUiTest` is near `LargeClass` (600 lines), so put new UI tests in their own class.
  - Composables near the complexity limit: `CategoryColumn`, `GuideGrid`, `AppRoot`.
- **Performance tests assert allocations, not CPU time:** CPU time grows with other test JVMs running alongside, as
  in CI and release (see `ProgrammeKindTest`).
- **Reproducing a flaky test:** Gradle's build cache replays test results. Use `--no-build-cache` with
  `:core:cleanTest :app:cleanTestDebugUnitTest`, and run core and app tests together, as release does.
  - App tests run in three JVMs on four cores (`maxParallelForks` in `app/build.gradle.kts`), so which classes ran before
    a test in its JVM can differ from run to run. Process-wide state (settings, `AndroidUiDispatcher.Main`) is per JVM.
- **Touch:** tv-material `Surface` only answers D-pad OK. Taps are wired through `LocalTouch` and `Modifier.onTap` / `onPlainTap` / `onAnyTouch` in `ui/common/Touch.kt`.
- **Never run `pkill -f <pattern>`** where the pattern also appears in your own command line, because it kills your own shell. Kill background loops by PID.
- **Network from the sandbox and from GitHub runners:** archive.org isn't reachable from either, so the app can't be tested against it from here. Wikimedia is reachable.
- **Android TV stand-in pickers:** some TVs (e.g. the owner's, on Android TV 10) ship stand-in "pickers" that only say "no application can handle this request".
  - The backup screen opens a picker directly only if it's Android's own (`…documentsui`). Otherwise it offers the installed file managers.
  - MyPlexPlayer also accepts backup files via Open with / Share (JSON).
- **Plex play state** (0.3.0, `data/PlexProgress.kt`): the `watch_progress` rows mirror the server.
  - The server wins, except over a row marked `pending` (played here, not yet reported). Pending rows are sent again
    at the start of each sync, before the library is listed. A refusal (4xx) isn't retried.
  - "Continue watching" is the server's Continue Watching, ordered by `carryOnAt` (`updatedAt` means only "last
    watched"). Taking a title off Continue Watching keeps its resume point, so "has a point" isn't "on the row".
  - Plex times are whole seconds: two plays in the same second don't order (see `PlexServerTest`'s `nextSecond`).
  - Back in the app (`MainActivity.onStart`, 0.3.8), `SyncManager.refreshPlayState` brings what played elsewhere
    without a sync: titles played since the last look (`viewedSince`, relative seconds with their unit, "-90s", so the
    clocks need not agree. A bare "-90" matches every title: docs/plex-api.md row 31),
    those that left Continue Watching since (marked unwatched elsewhere, `lastViewedAt` is cleared, so no filter finds
    them: films by id, episodes with their series) and Continue Watching. Skipped when a sync is due.
  - The same look also asks for titles added since (the owner, 2026-11-11, 1.5.1: Home's recently added rows kept up
    to date from the server, not only at a sync): films added and shows with an episode added (`PlexClient.addedSince`,
    `addedAt>>` and `episode.addedAt>>`, relative seconds, docs/plex-api.md row 31). When one is not here yet, the
    films and series sync runs (`SyncManager.refreshVod`), so the new title gets its place in the server's order (the
    owner: a new title must not wait for a later sync to get its place).
  - No such sync starts while a player is open (the owner, 2026-11-11). The player view models count the open players
    (`SyncManager.playerOpened` and `playerClosed`). When the last player closes, a look runs. That look brings what
    was played, and it starts the sync for any new titles.
  - A series already here with a new episode gets its counts and Home's order of the newest series again
    (`VodRepository.addNew`), with no sync.
  - The look runs when the app comes to the front, and every 15 minutes while it stays open
    (`MainActivity.LOOK_AGAIN_MS`).
- **The server's address** (the owner, 2026-11-29, 1.22.1): `PlexAccount.connection` tries every address at once,
  but never Plex's relay (not asked for, and filtered out). A local (home) address that answers wins (`LOCAL_TIMEOUT_MS`,
  2 s). A remote (outside) address is used only when no local address answers (`CONNECT_TIMEOUT_MS`).
  - The address is found again once for each server each time the app starts, not on a return to the front: a TV
    moves only when it is off (the owner, 2026-11-29). A phone that moves while the app stays in memory keeps its old
    address until the app starts again. A check that did not finish runs again at the next call (see below).
    The app's first look (`SyncManager.refreshPlayState`, from `MainActivity.onStart`) calls
    `PlexSources.checkAddressOnce`, which calls `reconnect` within 10 s: home first, also when the saved
    outside address still answers. Only the address, its token and its kind are saved (`setAddress`), and only when
    they changed.
    With no sign-in or no plex.tv, the old address stays. No network-change listener. A sync that was running at the
    old address can still save pictures there: the next full sync puts them right.
  - Saved pictures hold the server's address (and its token). A new address (`reconnect`, `addServers`) moves them in
    the same transaction (`movePictures`): movie posters and art, series covers and art, Continue watching's pictures
    and channel logos. Only an address's start changes. The launcher's pictures follow from those rows. A new saved
    picture column needs its own query there. Limits: the token in each picture stays as it was (a full sync writes
    them again), and pictures already in memory (cast photos, Discover's) keep the old address until the app restarts.
  - Every sync waits for the check first (1.23.0, the owner, 2026-11-29: away from home, a sync that started before
    the check used the old address). `SyncManager` gets `PlexSources.checkAddressOnce` as `checkAddress`. Its
    `checkFirst` calls it for the source in use before `refreshNow` (also `refreshAllNow` and `refresh`),
    `refreshVod` and the look (`refreshPlayState`, also from `HomeRowsWorker`) take the sync lock. So the first check
    (up to 10 s of network) never holds that lock, and the work reads the source after the check. One lock for each
    source (`addressLocks`): a second caller waits for the check that runs.
  - A check is noted as done (`addressChecked`) only when `checkAddress` gives true and the app was shown when the
    check started (`PlexSources.appShown`, set in `MainActivity.onStart`). `checkAddress` gives true only when
    `reconnect` found the server and saved or confirmed its address. So these run again at the next call: a failure,
    a time-out, no sign-in, a check cut short (the app sent to the back), and a check for `RefreshWorker` or
    `HomeRowsWorker` while the app's process runs in the background (the worker's sync still uses the address it
    found). A backup restore forgets every check (`forgetAddressChecks`). `AddressCheckTest` covers this.
  - The kind of the saved address (`playlist.addressKind`, database version 18: `LOCAL` or `REMOTE`, null when not
    checked yet) is saved with the address (`setAddress`, `addServers`, both through `PlaylistEntity.at`). It comes
    from `PlexAccount.connection` (1.23.0 deleted `connect`, which only tests used). It is not in a backup
    (`@Transient`). Settings › Servers shows it on the server's row: "Local", "Remote" or "Not checked yet"
    (`addressKindLabel`).
  - "Test connection" on each server's row in Settings › Servers asks plex.tv for the server's addresses and tries
    each as `connection` does (`PlexAccount.probe`, `PlexSources.testConnection`). The panel (`ConnectionTestPanel.kt`,
    a `BoardPanel`, a sheet on a phone) lists each address with no token: its kind ("Local", "Remote" or "Relay (not
    used)") and what happened. The outcomes are core's `PlexProbe.Outcome`: answered in N ms, another server
    answered, no answer in time, refused, name not found (DNS), secure connection failed, or another failure with its
    exception's class name or HTTP status. `probeFailure` names a reply by `PlexException.reason` (the HTTP status),
    and a failure with no reply by the first known exception in the whole cause chain. `connection` and `probe` share
    `addresses` (the same order; the relays split off before each address is taken once) and `tryAddress`, so both
    give the same answer. Each address's row is information,
    not a button (`quietFocus`). When plex.tv fails, the panel shows the failure's `userMessage`, with no address or
    token (another exception: only its class name).
- **Plex Live TV** (0.4.0, `data/PlexLive.kt`): channels sync with the server (`PlaylistRepository.syncChannels`), each
  with a stable id from its key (`plexChannelId`, so favourites stay) and the key in `providerEpgId`. The guide is
  saved as the server's own guide source (`EpgRepository.savePlexGuide`, url `plex:<id>`), with why it last failed,
  if it did, shown on the server's row in Settings › Servers. A channel is tuned once (`PlexLive`), its tuner let go before the next tune and on leaving; a
  server that refuses Live TV (a friend's) just has no channels.
  - **Reconnect never tunes again** (1.15.0): the stall watch, `reconnect()` and the network callback never tune. A
    stall or failure calls `reconnect()`, which only does `prepare()` again on the same session's address (with no
    `seekToDefaultPosition` for "Watch from start", see `reopenLive`). Only these paths tune (each through `tuneTo`,
    which lets the old tuner go first): the player as it opens, Try again after an error (`retry()`), the return from
    the background (`resume()`), a channel change (`zap`, the guide's `watchGuideChannel`) and number entry. The stall
    watch gives a tune's first picture `TUNE_WAIT_MS`, which is the HTTP read time-out (`HTTP_READ_TIMEOUT_MS` in
    AppContainer.kt); then it opens the same session again too. A reopen of a session that has not played waits for the
    rest of that minute, and at least `FIRST_PICTURE_MS`. No retry asks for another stream: no transcode. A
    session that the server ended (a 404 from its address) is not a failure that passes (`isPassing`): after the
    usual tries it fails to the error, and only Try again tunes again. A failure that passes gets the error too after
    `GIVE_UP_MS` with no picture. `LiveStallTest` checks these.
  - **Favourite channels are Plex's** (the owner, 0.9.0: "no point storing it locally"): read from Plex's guide
    service (`PlexAccount.favouriteChannels`) at each sync, they replace this server's favourites here, in Plex's
    order (`PlaylistRepository.syncFavourites`). Adding or removing one (`ChannelRepository.setFavourite`), or the
    end of a move (`Favourites.moveEnded`, not each step), saves the account's whole list back
    (`PlexSources.setFavouriteChannel` / `orderFavouriteChannels`): each favourite as Plex sent it (raw JSON, so
    nothing Plex added is lost), a JSON array. Changes and the sync's copy take turns (`PlexSources.withFavourites`).
    When Plex doesn't take a change, nothing changes here and `Notices` says so. The favourite table is only the copy
    screens read.
- **Sync order** (the owner, 2026-11-08, 1.4.3): `SyncManager.refreshSource` updates the channels and guide and the
  films and series at the same time. Home's Continue watching and recently added rows must not wait for the guide,
  which is slow on the owner's server. If one part fails, the other part continues to its end. Then the channels'
  failure is reported, else the films'. `SyncOrderTest` holds the guide (`FakePlex.guideHeld`) to check this.
  While a player is open, the films and series go first, then the channels (the owner, 2026-12-04, 1.26.0).
- **Skip intro and credits** (0.8.0): markers come only with `includeMarkers=1` (`PlexClient.item(…, markers = true)`,
  asked for by playback only). When a pill shows and when a skip is due is core's `skipPill` (ROADMAP's rules); an
  automatic skip happens only when playback played on into it, so seeking into an intro offers the pill instead.
  An automatic skip always comes `autoSkipWaitSec` after the marker's start, whatever the countdown (the owner,
  2026-12-28, 1.37.0: "Wait before a skip" in Settings › Playback, 0 to 10 s, 3 at first, for intros and credits, as the
  markers are not always accurate). The row shows only while an automatic skip is on.
  OK skips through `skipKeys` in VodPlayerScreen, kept out of the player code shared with MyTVPlayer.
- **Deleting** (0.10.0, docs/plex-api.md row 19): whether a server allows it is one server setting
  (`allowMediaDeletion` in `/`), asked once per source and again after each sync; a show's "Delete episodes after
  playing" is read with `includePreferences=1` (its `/prefs` lists nothing) and saved with a PUT to `/prefs`, once the
  remote rests on a choice (`AutoDeleteChoice`). Delete always asks first (`ItemAction.Confirmed`). A series' last episode deleted
  takes the series with it on the server (404 after it, docs/plex-api.md row 27), so the app then drops its own copy
  (`VodRepository.forgetSeries`); a whole series is deleted with one `DELETE` of the show (0.18.0).
- **Watching a recording** (docs/plex-api.md row 28): a recording in progress is in no library. Its channel plays
  as Live TV does, and the one tune joins the recording's session (no other tuner). The tune's answer has the capture
  buffer (`PlexCaptureBuffer`, core). When the picture starts, the player offers "Watch live" and "Watch from start"
  only if the channel records now and the buffer holds more than 60 s (`offersStart`). More offers "Watch from start"
  too, and "Watch live" once from the start. "From start" plays the same session again with `offset` (the buffer's
  start, 0), and "Watch live" with none: never a second tune (`PlexLive.restream`). A finished recording is a `complete` grab with `linkedKey`, and plays as a library item.
- **People** (S13, docs/plex-api.md row 29): the server's `/library/people/{id}/media` gives a person's titles
  there. Discover (`PlexAccount.person` and `credits`, the account token) gives the biography and credits. Discover
  sends all the credits in one reply and ignores paging. A credit's `ratingKey` is the id at the end of a server
  title's `guid` (`plexGuidId`).
- **Changing a setting's default:** `SettingsRepository.update` (and a backup) saves every setting, so a default
  already released is saved as if chosen. A new default needs a new preference key and `@SerialName`, as credits'
  automatic skip got in 0.8.1.
- **Dolby Vision with HDR10+** (0.3.2): the owner's TV (a MediaTek chip) shows HDR10, not Dolby Vision, while a Dolby Vision
  decoder also gets HDR10+ (found with `spikes/dv-diagnostics`, kept for other TVs). So a Dolby Vision decoder gets no
  HDR10+ while the screen shows Dolby Vision (`player/DolbyVisionCodec.kt`, with `core`'s `Hdr10PlusOff`): its SEI
  NALs are retyped in place to an unused type, not cut out. Other decoders, and other screens, keep HDR10+.
- **User-Agent:** every stream and download sends `MyPlexPlayer/<version> (+https://github.com/TheITGuyGlobal/MyPlexPlayer)`.

## The owner's setup
- **Owner's devices:** they test on a TV running Android TV 10 and an Android phone. The phone needs the touch UI.
- **Their Plex server** has Plex Pass and a tuner (Live TV and DVR). It is on their home network and can't be reached
  from a cloud session or CI: anything that needs it (sign-in, Live TV, DVR captures) is a script the owner runs.
- **Plex API references:** [Plexopedia](https://www.plexopedia.com/plex-media-server/api/) first (the owner's
  preferred source), then Plex's official OpenAPI spec at https://developer.plex.tv/pms/. Plexopedia has no Live TV,
  DVR or EPG pages. [Plezy](https://github.com/edde746/plezy) (GPL-3.0, Plex and Jellyfin) shows working Live TV,
  DVR, sign-in and playback calls. Check every endpoint against them, and prove assumptions with a spike
  (`spikes/plex_spike.py`) before building on them; the results live in `docs/plex-api.md`.
- **A real Plex server in CI and in the sandbox:** `.github/scripts/start-plex.sh <dir>` starts an unclaimed PMS (from
  Plex's .deb; Docker Hub rate-limits) with a generated film and series in about 20 s. PMS ignores play progress in
  a title's first minute, hence the 10-minute clips. It can't do sign-in, Live TV or DVR. Its clips are made with a
  static ffmpeg from GitHub (`.github/scripts/install-ffmpeg.sh`), not apt: the runners' Ubuntu mirror has stalled
  long enough to time the job out.

## Product decisions from the owner
These are built in already (or planned, for the Plex ones). Keep them when changing the areas they cover.
- **Plex, not IPTV:** Plex sign-in (PIN, entered at plex.tv/link) and Plex servers replace Xtream and M3U playlists.
  There is no free playlist and no way to add other guides: the TV guide comes from the Plex server.
- **One account, several servers:** each server is a source in the top bar's switcher. Plex Home users come later.
- **Yellow accent by default** (Plex-style `#E5A00D`); the other accent presets stay.
- **Icon:** the yellow accent with a bold, rounded chevron of our own. Never Plex's own logo shape, and the app never
  claims to be made or endorsed by Plex ("for Plex" wording only).
- **Never transcode** (a very important requirement): the owner's server is a low-powered machine, where transcoding
  never worked. Files are direct played; when the player can't read a file's container, it is direct streamed
  (repackaged, video and audio copied: `PlexClient.directStream`, which checks the server's decision says `copy`
  for every stream). Anything else is refused with a message, never sent for re-encoding. Live TV is direct
  streamed the same way. Don't use Plex's platform profiles (Android re-encodes past 1080p or stereo AAC).
- **Tuning a channel is slow** on the owner's server: Plex answers the tune before the tuner has locked (see
  docs/plex-api.md). Show "Tuning…" until the picture starts, let the player wait for the live stream to fill,
  and never retry a tune that timed out (a second tune can take a second tuner).
- **Live TV goes last:** on Home and in search results. In the menu, DVR is last, after Live TV (the owner, 2026-10-31).
- **No Live TV, no Live TV tabs** (the owner, 2026-11-11, 1.5.0): with a server that has no Live TV (or refuses it),
  the Live TV and DVR tabs, the Guide button, Home's "add channels" hint and Settings' Live TV categories are hidden.
  The signal is the Live TV category that `syncChannels` keeps (`PlaylistRepository.observeHasLiveTv`; not known before
  the first sync: shown), as `AppContainer.liveTvShown`. The tab list comes from `ui/common/PlexTabs.kt`: TopBar.kt's
  one change from MyTVPlayer's is `shownTabs()` in place of `Tab.entries`.
- **DVR replaces Catch-up.** Record series defaults to new airings only (the owner, 2026-10-31). DVR comes before the
  series page redesign.
- **Home rows:** Continue watching, recently added series, recently added movies, favourite series, favourite movies,
  favourite Live TV channels. Empty rows are hidden.
  - The recently added rows show no watched film and no series with all its episodes watched (the owner,
    2026-11-11, 1.4.5). A part-watched film stays. The series' count is `series.unwatched` (Plex's `leafCount` minus
    `viewedLeafCount`). Each TV library ranks 100 series (`NEWEST_SERIES`), so that the row stays full.
- **Updates give way to playback** (the owner, 2026-12-04, from MyTVPlayer 1.53.0):
  - An update's work runs at thread priority 5 (`UpdatePriority`), not 10: from 10, Android moves a thread to the
    background group, which is slower even on an idle TV.
  - Each of an update's requests waits until 15 seconds after a stream starts, while a player is open
    (`PlaybackEngine.updatesWait`, through core's `BeforeRequests`). `TestApp` turns this off
    (`AppContainer.updatesWait`): the wait's clock is not the tests' clock.
- **Update status** (the owner, 2026-12-04, in place of the corner message; `ui/common/UpdateStatus.kt`):
  - On a TV, an outline around the whole server switcher (1.26.1): an arc for each part, a tick on the initial when
    done, red after a failure until the card is seen. The switcher's width never changes.
  - With focus on the switcher, a card under it shows each part that runs. Focus stays on the switcher.
  - On a phone, a line at the bottom opens the same details on a sheet.
  - It never takes focus, never moves the layout, and is hidden during playback. A run that starts during playback
    does not flash.
- **Home's background** (0.19.0): the picture of the film or series whose card has the remote (an episode's is its
  series'), as on its page (35%, `Backdrop`), once the remote rests there for half a second; none for channels. It is
  the page's own size (`artUrl`, saved at each sync), so the server sizes each picture once. Every title's art loads
  through `ui/common/Backdrop.kt` (`backdropRequest`), kept by its server, Plex's path and size, not the token (`backdropCacheKey`),
  so the app keeps one copy of each picture.
  - The background that follows the card with focus (`Ambient.kt`, 1.17.0) is never on Home, the title pages or the
    player: only on screens with no picture of their own (the owner, 2026-11-24; `hasAmbience` in AppRoot.kt).
- **Favourites** for channels, films and series stay as in MyTVPlayer.
- **Memory** (the owner, 2026-11-30): "I don't want MyTVPlayer to use more memory than it needs to, to ensure it
  doesn't slow the device down. But it can use more if there is plenty available." The same applies here
  (`player/BufferBytes.kt`, 1.24.1).
- **Audio passthrough** (Dolby Atmos and other surround formats go to the soundbar or TV) is on by default, with a
  setting to turn it off.
- **Subtitles** default to forced subtitles only, in the system language. Settings choose the default language or
  turn subtitles off.
- **Options that do not move** (the owner, 2026-12-10, in place of the 2026-12-08 ruling for the Plex options): every
  options panel has all its items from its first frame. An item that needs the app's own database (a favourite, a
  watched mark, a programme's description) is read before the panel shows. An item that needs the server or TMDB is
  shown greyed out until it answers, and stays greyed out when there is nothing (no cast, no links, Delete on a server
  that does not allow it). See `greyedOption` (VodItemActions.kt), `titleActions`, `TitleOptions(ready)`,
  `TitleExtrasRead` and `OptionsInPlaceUiTest`.
- **A card's options are the same on every screen** (1.39.0, the owner, 2026-12-30, from MyTVPlayer 1.72.0):
  - A film or series: `VodOptions` (`ui/vod/VodOptions.kt`), on Home's favourites and recently added rows, in the grids,
    in Search, on "More like this" and a person's page, and for the launcher. It has the page's More… options, with Watched and Delete. A place adds only Move. A
    new option for a card goes there, not in a screen. The title pages' More… have their own lists: add it there too.
  - A Continue watching card keeps its own options (`CarryOnOptions`), with no Delete the series (the owner, 2026-11-25).
  - A TV programme: `ChannelOptionsPanel` (`ui/live/ChannelOptionsSheet.kt`), in the TV guide and Search. Live TV adds
    its own: the switch of view, Move and Hide.
  - `VodOptionsUiTest` compares the options of one title on each screen.
- **Movies and TV Shows grids** (0.10.0): Category, Filter and Sort pills above the grid (no category column). The
  remote's routes off the top row are the owner's rule, tested in `GridRoutesUiTest`: up goes to the pills only from a
  poster under them, otherwise to the menu; right off the row's end goes to the pills only from a short row.
- **Details pages** (1.2.0, from the approved mockups at https://claude.ai/artifact/RruBkF5y3sz1DJ7u9Lyy8j): the shared
  layout is MyTVPlayer 1.13.0's (`7d01e58`: `ui/theme/Board.kt` sizes in board px, `ui/vod/DetailsParts.kt`, the text
  top bar); the Plex extras are in `ui/vod/PlexDetailsParts.kt`, `TitleInfoPanels.kt` and `ui/common/PlexBoardPanel.kt`.
  - Every side panel uses the shared parts in `ui/common/BoardPanel.kt` (the owner, 2026-11-06: MyTVPlayer 1.15.0), so
    that no panel sets its own style. Keep that file as MyTVPlayer has it. Plex-only panel parts (`BoardActionsPanel`,
    `BoardCycle`, `BoardLinksRow`) go in `PlexBoardPanel.kt`.
  - Film: the scores, the age badge, "Directed by · Written by", the picture and sound labels above Resume, Restart and
    More…, and a cast strip. More… (also hold OK, or Menu) holds watched, favourite, Cast and crew, About this film,
    Technical info (read from Plex's metadata, named as Playback info names them), the links and Delete.
  - Series: an episode's More… opens the options of "This episode" and "The show", as holding OK does.
  - Trailers (1.5.0, docs/plex-api.md row 30): "Play trailer" in a film's More… and under "The show", only when the
    title has `primaryExtraKey`. `Screen.VodPlayer(trailer = id)` direct plays the extra's file from the start, and
    saves and reports nothing (it is not the title itself).
  - The owner, 2026-11-25: the film page has a Trailer button, as in MyTVPlayer (TV and phone), and the phone series
    page a Trailer tile. A phone's Home has no title art, and the phone header art is at full strength, as in
    MyTVPlayer.
    - The button plays what "Play trailer" plays: the server's trailer first, else TMDB's best (`trailerButton` in
      PlexDetailsParts.kt). It shows only when there is a trailer. Holding OK on it opens More….
    - "Play trailer" and "Other trailers" stay in More… too. The TV series page has no Trailer button.
  - Keep `Board.kt`, `BoardPanel.kt`, `DetailsParts.kt` and `TopBar.kt` as MyTVPlayer has them, so ports apply; put Plex-only parts in
    the Plex files above.
- **Cast member's page** (1.4.0, board "Cast member's page"): OK on a cast photo, or on a row of Cast and crew (the
  player's too: its Cast is Cast and crew since 1.14.0, the owner, 2026-11-22), opens `Screen.Person` (pushed, never replaced). A person with no server `id` does not open.
  - It shows the photo, name, a line (kinds of work, birth, the part in the title it came from) and the biography
    (3 lines, with "Full biography"). Then "In your library", "Also appears in" and "All credits". A part with no data
    is left out.
  - From the player, the video pauses (reported to Plex as paused). Back plays on from the same place, with the Cast
    and crew panel open on the same person. The film and series pages' Cast and crew also opens again on the same person.
  - A new player closes any player left under the pages above it (`Navigator.push`, the owner, 2026-11-06): one video
    at a time. Back from the new video goes through the pages to the screen under the old player.
  - The board is 1280 wide, so its sizes are dp there, not `.bd`. Nothing is saved to Room: Discover's answers are
    kept in memory (`PersonRepository`).
- **MyTVPlayer's metadata and display, from Plex first** (the owner, 2026-11-17): port every metadata and display
  improvement MyTVPlayer makes, so that the two apps look almost the same. Take the data from the Plex server first,
  then Plex Discover, and TMDB (as MyTVPlayer does) only where neither has it. Where one service has data that the
  other does not, keep the feature in the app that has the data: do not remove it to make the two apps the same.
  Where a MyTVPlayer display directly conflicts with MyPlexPlayer's own, ask the owner for a ruling first.
  - "More like this" (MyTVPlayer 1.24.0 and 1.25.1) comes from TMDB, with the user's own key (Settings › TMDB, off by
    default). Discover has no equivalent (S15, docs/plex-api.md row 32). The TMDB id comes from the title's Plex
    `Guid[]` (`tmdb://…`), not a search by name.
  - MyTVPlayer's Google Drive backup (1.25.0) is not ported: Plex keeps the important data, and Plex sign-in is
    simple. The benefit is less than the work to register the app for Drive.
- **Never show Plex's free streaming service** (the owner, 2026-11-17): no title, row or suggestion from Plex's own
  catalogue of free films and channels (`tv.plex.provider.vod` and similar). Getting away from it is one of the main
  reasons for this app. Discover's "Titles You Might Like on Plex" hub is that catalogue.
- **Picture position** (1.38.0, the owner, 2026-12-29, from MyTVPlayer 1.70.1; `PicturePlace`): on a phone or a tablet,
  Settings › Playback puts a picture lower than the screen in the middle (the default) or at the top edge, with all the
  black space under it. A setting of each device: a restore keeps it. Text subtitles at the picture's bottom then go
  under it where there is room (`canGoBelow`). Subtitles that are pictures, or placed higher, stay in the picture.
- **Back stops playback.** There's no picture-in-picture.
- **Text fields are built for a TV remote:**
  - Server addresses get no autocorrect or capitals.
  - Passwords are shown, not hidden.
  - The keyboard's Next moves to the next field.
- **Options menu:** holding OK opens it, and so does the remote's Info/Menu button. Releasing OK must not also start
  playback.
- **Backup:**
  - Backup is one plain JSON file with a fixed name, overwritten each time, and no encryption or schedule.
  - Permissions are asked for only when backing up or restoring.
  - A backup holds the Plex sign-in (`Backup.plexToken`, 1.23.1, the owner, 2026-11-30): a restore sets up a device with
    no sign-in. A device that has its own sign-in keeps it. With none after the restore (an older backup), the app asks
    for one. A token that plex.tv refuses is forgotten (`PlexSources.listed`).
- **Licences** aren't a reason to avoid the best library.

## Open items (as of 0.3.0)
- **Release signing:** the owner added the `MYPLEX_*` keystore secrets on 2026-10-25, so releases from 0.3.0 on are
  signed with the release key (check the release run's "signed with" line). The first one won't install over the
  earlier development-key builds: the owner uninstalls once (backing up first; play state is on the Plex server).
  Releases stay pre-releases while the version is 0.x.
- **Google Play and Amazon** (1.0.0, 2026-11-01): the listings are set up by the owner, or a browser agent for them,
  from the guide linked in RELEASING.md and the text and files in `store/`. Play upload is set up (the owner,
  2026-11-06): the `PLAY_SERVICE_ACCOUNT_JSON` organisation secret holds MyTVPlayer's service account, which has "Release apps to
  testing tracks" for this app. Each release uploads to Play's closed testing; 1.3.1 was the first, with
  `play-upload.yml`. Production is promoted by hand in Play Console. Amazon updates go with the Amazon upload workflow (`amazon-upload.yml`, see RELEASING.md), started after each release. After a change to the app's look, make the store
  screenshots again (see `store/README.md`), look at each one, merge them, and start the **Play listing** workflow
  (`play-listing.yml`, 2026-12-30, as MyTVPlayer) on `main`. User-facing text never says "provider":
  a Plex server is the user's own (the owner, 2026-11-01).
- **Emulator smoke tests** on CI for pull requests (`.github/workflows/emulator.yml`: Android TV 7.1, Android TV 9 and Google TV 16).
  Tests live in `app/src/androidTest`; every build type adds an x86/x86_64 ABI only with `-PemulatorAbi=<arch>`.
  `.github/scripts/start-emulator.sh` boots the emulator itself: Google TV 16 drops off adb for a second or two after
  boot, which the usual runner action doesn't wait out.
