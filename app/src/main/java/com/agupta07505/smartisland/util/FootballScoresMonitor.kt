/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Live football cards (keyless ESPN scores, goal cards with the scorer's picture) added on top of the upstream app.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.FootballScore
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import java.util.ArrayDeque
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The football settings the poller needs, read fresh on every round so a toggle takes effect at once. */
data class FootballMonitorConfig(
    val enabled: Boolean = true,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val cardSeconds: Int = 8,
    val favouriteTeamId: String = FootballDataApi.DEFAULT_FAVOURITE,
    val cardsAndSubs: Boolean = true,
    val notifyOutside: Boolean = true,
    val notifyOnlyFavourite: Boolean = false
)

/** The app's settings, in the small shape the monitor asks for. */
fun SmartIslandSettings.footballMonitorConfig(): FootballMonitorConfig = FootballMonitorConfig(
    enabled = footballScoresEnabled,
    sound = footballGoalSound,
    vibrate = footballVibrate,
    cardSeconds = footballCardSeconds.coerceIn(3, 30),
    favouriteTeamId = FootballDataApi.club(footballFavouriteTeam)?.id ?: FootballDataApi.DEFAULT_FAVOURITE,
    cardsAndSubs = footballCardsAndSubs,
    notifyOutside = footballNotifyOutside,
    notifyOnlyFavourite = footballNotifyOnlyFavourite
)

/**
 * Keeps one live football card on the island for the four clubs this build follows.
 *
 * ESPN's site API needs no key and no account, so the whole thing runs on the phone: poll while a followed match is
 * being played, keep the scoreboard card updated, and when a club scores put a card up with the scorer's name, his
 * minute and his picture. Goals that arrive together are queued and shown one after the other. Nothing is polled (and
 * no card is left behind) when none of the followed clubs is playing.
 */
class FootballScoresMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: INotificationRepository,
    private val config: () -> FootballMonitorConfig
) {
    private var job: Job? = null
    /** The hand-posted demo card, so a poll landing mid-show does not trample it. */
    private var demoJob: Job? = null
    private var postedCardKey: String? = null
    private var postedEventId: String? = null
    private var lastHomeScore = -1
    private var lastAwayScore = -1
    private var userDismissed = false
    private val seenGoals = HashSet<String>()
    private val seenEvents = HashSet<String>()
    private val queue = ArrayDeque<Card>()
    private var activeCard: Card? = null
    private var activeCardAt = 0L
    private var lastFeedbackAt = 0L
    private var stats: FootballDataApi.Stats? = null
    private var timeline: List<FootballScore.TimelineLine> = emptyList()
    private var statsEventId = ""
    private var statsFetchedAt = 0L
    private val crestCache = HashMap<String, Bitmap?>()
    private var lastMatch: FootballDataApi.Match? = null
    private val photoCache = HashMap<String, Bitmap?>()
    private var demoMode = false

    /** The island's own pages ask for the full stats of the match they are showing. */
    fun requestStats(eventId: String) {
        val match = lastMatch ?: return
        if (match.eventId != eventId) return
        scope.launch {
            runSuspendCatchingLogged(TAG, "Football stats request failed") {
                statsFetchedAt = 0L
                refreshSummary(match, config())
                val key = KEY_PREFIX + match.eventId
                if (postedCardKey == key) {
                    val refreshed = buildCard(match, key, config())
                    repository.updateNotification(key) { current -> current.copy(football = refreshed.football) }
                }
            }
        }
    }

    fun start() {
        FootballDemoTrigger.installStats { eventId -> requestStats(eventId) }
        if (job?.isActive == true) return
        job = scope.launch {
            runSuspendCatchingLogged(TAG, "Football loop failed") { loop() }
        }
    }

    fun stop() {
        FootballDemoTrigger.installStats(null)
        job?.cancel()
        job = null
        demoJob?.cancel()
        demoJob = null
        demoMode = false
        clearCard()
    }

    private suspend fun loop() {
        while (true) {
            // Leave a hand-posted demo card alone while it is on screen.
            if (demoJob?.isActive == true) {
                delay(2_000L)
                continue
            }
            demoMode = false
            val settings = config()
            val sleepMs = try {
                if (!settings.enabled) {
                    clearCard()
                    IDLE_POLL_MS
                } else {
                    val match = pickMatch(settings)
                    if (match == null) {
                        clearCard()
                        IDLE_POLL_MS
                    } else {
                        publish(match, settings)
                        nextSleep(settings)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                AppLogRecorder.w(TAG, "Football poll failed: ${error.message}")
                RETRY_POLL_MS
            }
            delay(sleepMs)
        }
    }

    /** The match to draw: the favourite club's when it is playing, otherwise the first followed one. */
    private suspend fun pickMatch(settings: FootballMonitorConfig): FootballDataApi.Match? {
        val matches = FootballDataApi.liveMatches(FOLLOWED_IDS, settings.favouriteTeamId)
        if (matches.isEmpty()) return null
        return matches.firstOrNull { it.followedSide(settings.favouriteTeamId)?.id == settings.favouriteTeamId }
            ?: matches.first()
    }

    /** Sleep until the next score check, or earlier when a queued goal card has had its turn. */
    private fun nextSleep(settings: FootballMonitorConfig): Long {
        if (queue.isNotEmpty() && activeCard != null) {
            val remaining = settings.cardSeconds * 1_000L - (System.currentTimeMillis() - activeCardAt)
            if (remaining > 500L) return remaining.coerceAtMost(LIVE_POLL_MS)
        }
        return LIVE_POLL_MS
    }

    /** Puts the live card on the island, updating it in place, and pops it open when a goal has just gone in. */
    private suspend fun publish(match: FootballDataApi.Match, settings: FootballMonitorConfig) {
        val key = KEY_PREFIX + match.eventId
        val isNewMatch = postedEventId != match.eventId
        if (isNewMatch) {
            // A match we have just started watching: its goals are history, not news.
            queue.clear()
            activeCard = null
            seenGoals.clear()
            seenEvents.clear()
            seenGoals += match.events.filter { it.isGoal }.map { it.signature }
            seenEvents += match.events.filter { !it.isGoal }.map { it.signature }
            stats = null
            timeline = emptyList()
            statsEventId = ""
            statsFetchedAt = 0L
            userDismissed = false
        } else {
            for (event in match.events) {
                if (event.isGoal) {
                    if (seenGoals.add(event.signature)) queue += cardOf(event, match)
                } else if (settings.cardsAndSubs && seenEvents.add(event.signature)) {
                    queue += cardOf(event, match)
                }
            }
        }
        lastMatch = match
        postedEventId = match.eventId
        lastHomeScore = match.home.score
        lastAwayScore = match.away.score
        // Favourite club first: the goal the user actually wants is never behind a card of another club.
        val ordered = queue.sortedByDescending { it.teamId == settings.favouriteTeamId }
        queue.clear()
        ordered.forEach { queue += it }

        val showingNewCard = beginNextCardIfDue(settings)
        refreshSummary(match, settings)
        val card = activeCard
        if (card != null && card.isGoal) enrichCard(card, match, settings)

        val onScreen = repository.notifications.value.any { it.key == key }
        // It was on the island, it is gone and we did not remove it: the user swiped the card away.
        if (postedCardKey == key && !onScreen && !showingNewCard) userDismissed = true
        if (userDismissed && activeCard == null) return
        // No point drawing on a dark screen; the card is posted as soon as the phone is picked up again.
        if (!isInteractive()) return

        val fresh = buildCard(match, key, settings)
        if (showingNewCard || !onScreen) {
            // Their repository only auto-expands a brand-new card, so a goal re-posts it to get the pop-up.
            repository.removeNotification(key)
            repository.postNotification(fresh, autoExpand = true)
        } else {
            repository.updateNotification(key) { current ->
                current.copy(
                    title = fresh.title,
                    text = fresh.text,
                    icon = fresh.icon ?: current.icon,
                    largeIcon = fresh.largeIcon ?: current.largeIcon,
                    progress = fresh.progress,
                    progressMax = fresh.progressMax,
                    football = fresh.football
                )
            }
        }
        postedCardKey = key
    }

    /** Moves to the next queued card when it is due, and returns true when a new one just went up. */
    private suspend fun beginNextCardIfDue(settings: FootballMonitorConfig): Boolean {
        val now = System.currentTimeMillis()
        if (activeCard != null && now - activeCardAt >= settings.cardSeconds * 1_000L) activeCard = null
        if (activeCard != null || queue.isEmpty()) return false
        val next = queue.removeFirst()
        activeCard = next
        activeCardAt = now
        userDismissed = false
        if (next.isGoal) {
            if (now - lastFeedbackAt > 3_000L) {
                lastFeedbackAt = now
                playGoalFeedback(settings)
            }
            if (settings.notifyOutside && (!settings.notifyOnlyFavourite || next.teamId == settings.favouriteTeamId)) {
                val score = FootballScore(
                    eventId = next.eventId,
                    leagueId = next.league,
                    homeName = "",
                    awayName = "",
                    homeColor = next.clubColor,
                    awayColor = next.clubColor,
                    goalPlayerLatin = next.playerLatin,
                    goalPlayerPersian = next.playerPersian,
                    goalPlayerNumber = next.jersey,
                    goalMinuteText = next.minuteText,
                    goalKindLabel = next.kindLabel,
                    goalAssistPersian = next.assistPersian,
                    goalIsHome = next.isHome,
                    goalHeadline = next.headline,
                    goalAtMillis = now,
                    goalPhoto = next.photo
                )
                val named = score.copy(
                    homeName = if (next.isHome) next.clubName else next.opponentName,
                    awayName = if (next.isHome) next.opponentName else next.clubName
                )
                FootballGoalNotifier.notifyGoal(context, named)
            }
        }
        return true
    }

    /** Fills in the assist and the match stats, once per goal and then at most every couple of minutes. */
    private suspend fun refreshSummary(match: FootballDataApi.Match, settings: FootballMonitorConfig) {
        val now = System.currentTimeMillis()
        val stale = statsEventId != match.eventId || now - statsFetchedAt > STATS_REFRESH_MS
        if (!stale) return
        val summary = FootballDataApi.summary(match.eventId, match.league) ?: return
        stats = summary.stats
        timeline = summary.timeline.map { item ->
            FootballScore.TimelineLine(
                minuteText = item.minuteText,
                label = item.label,
                player = item.playerPersian,
                isHome = item.isHome
            )
        }
        statsEventId = match.eventId
        statsFetchedAt = now
        val card = activeCard ?: return
        if (card.assistPersian.isBlank()) {
            val richer = summary.events.firstOrNull { it.signature == card.signature }
            val assist = richer?.assistPersian.orEmpty()
            if (assist.isNotBlank()) activeCard = card.copy(assistPersian = assist)
        }
    }

    /** Downloads the scorer's picture when the card does not carry one yet. */
    private suspend fun enrichCard(card: Card, match: FootballDataApi.Match, settings: FootballMonitorConfig) {
        if (card.photo != null || card.playerLatin.isBlank()) return
        val cached = synchronized(photoCache) { photoCache[card.playerLatin] }
        if (cached != null) {
            activeCard = card.copy(photo = cached)
            return
        }
        val url = FootballDataApi.photoUrl(card.playerLatin, card.playerId, card.jersey, match.eventId, match.league)
            ?: return
        val bitmap = FootballDataApi.image(url) ?: return
        synchronized(photoCache) { photoCache[card.playerLatin] = bitmap }
        val current = activeCard ?: return
        if (current.signature == card.signature) activeCard = current.copy(photo = bitmap)
    }

    /** A queued card, out of a scoreboard event of a live match. */
    private fun cardOf(event: FootballDataApi.MatchEvent, match: FootballDataApi.Match): Card {
        val club = FootballDataApi.club(event.teamId)
        val side = if (event.isHome) match.home else match.away
        val opponent = if (event.isHome) match.away else match.home
        return Card(
            signature = event.signature,
            eventId = match.eventId,
            league = match.league,
            teamId = event.teamId,
            clubName = club?.persian ?: side.persian,
            clubLatin = club?.latin ?: side.latin,
            opponentName = opponent.persian,
            clubColor = club?.color ?: side.color,
            playerLatin = event.playerLatin,
            playerPersian = event.playerPersian,
            playerId = event.playerId,
            jersey = event.jersey,
            minuteText = event.minuteText,
            isHome = event.isHome,
            kind = event.kind,
            headline = event.headline,
            kindLabel = event.kindLabel,
            assistPersian = event.assistPersian,
            photo = null
        )
    }

    private suspend fun buildCard(match: FootballDataApi.Match, key: String, settings: FootballMonitorConfig): IslandNotification {
        val homeCrest = crest(match.home.logo)
        val awayCrest = crest(match.away.logo)
        val card = activeCard?.takeIf { it.eventId == match.eventId }
        val celebrating = card != null
        val football = FootballScore(
            eventId = match.eventId,
            leagueName = match.leagueLabel,
            leagueId = match.league,
            championsLeague = match.championsLeague,
            homeName = match.home.persian,
            awayName = match.away.persian,
            homeAbbr = match.home.abbr,
            awayAbbr = match.away.abbr,
            homeScore = match.home.score,
            awayScore = match.away.score,
            homeColor = match.home.color,
            awayColor = match.away.color,
            minute = match.minute,
            minuteText = match.minuteText,
            statusText = match.statusText,
            isLive = match.live,
            goalFlash = if (celebrating && card != null) card.headline else "",
            goalPlayerLatin = card?.playerLatin.orEmpty(),
            goalPlayerPersian = card?.playerPersian.orEmpty(),
            goalPlayerNumber = card?.jersey.orEmpty(),
            goalMinuteText = card?.minuteText.orEmpty(),
            goalKindLabel = card?.kindLabel.orEmpty(),
            goalAssistPersian = card?.assistPersian.orEmpty(),
            goalIsHome = card?.isHome ?: true,
            goalHeadline = card?.headline.orEmpty(),
            goalQueueCount = queue.size,
            goalAtMillis = if (celebrating) activeCardAt else 0L,
            goalPhoto = card?.photo,
            eventFlash = if (card != null && !card.isGoal) card.kindLabel else "",
            homePossession = stats?.homePossession ?: 0,
            awayPossession = stats?.awayPossession ?: 0,
            homeShots = stats?.homeShots ?: 0,
            awayShots = stats?.awayShots ?: 0,
            homeOnTarget = stats?.homeOnTarget ?: 0,
            awayOnTarget = stats?.awayOnTarget ?: 0,
            homeCorners = stats?.homeCorners ?: 0,
            awayCorners = stats?.awayCorners ?: 0,
            timeline = timeline
        )
        val headline = when {
            celebrating && card != null -> "${card.headline} ${card.playerPersian}".trim()
            else -> ""
        }
        return IslandNotification(
            key = key,
            packageName = PACKAGE,
            appName = match.leagueLabel,
            title = football.scoreLine(),
            text = if (headline.isNotBlank()) headline else football.statusLine(),
            timeMillis = System.currentTimeMillis(),
            icon = homeCrest,
            largeIcon = awayCrest,
            category = "sports",
            progress = match.minute,
            progressMax = 90,
            mode = IslandMode.LiveActivity,
            football = football
        )
    }

    private fun clearCard() {
        postedCardKey?.let { repository.removeNotification(it) }
        postedCardKey = null
        postedEventId = null
        lastHomeScore = -1
        lastAwayScore = -1
        userDismissed = false
        queue.clear()
        activeCard = null
        activeCardAt = 0L
        seenGoals.clear()
        seenEvents.clear()
        stats = null
        timeline = emptyList()
        statsEventId = ""
    }

    private fun isInteractive(): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return power.isInteractive
    }

    private suspend fun crest(url: String): Bitmap? {
        if (url.isBlank()) return null
        synchronized(crestCache) {
            if (crestCache.containsKey(url)) return crestCache[url]
        }
        val bitmap = withContext(Dispatchers.IO) { FootballDataApi.image(url, crest = true) }
        synchronized(crestCache) { crestCache[url] = bitmap }
        return bitmap
    }

    /** A buzz and a short beep, the way a score alert should feel; never louder than a notification. */
    private fun playGoalFeedback(settings: FootballMonitorConfig) {
        if (settings.vibrate) {
            runCatchingLogged(TAG, "Goal vibration failed") {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (vibrator != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createWaveform(GOAL_PATTERN, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(600L)
                    }
                }
            }
        }
        if (!settings.sound) return
        runCatchingLogged(TAG, "Goal tone failed") {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            Handler(Looper.getMainLooper()).postDelayed({ runCatchingLogged(TAG, "Tone release failed") { tone.release() } }, 1_200L)
        }
    }

    // ---------- demos the app's own pages fire ----------

    /**
     * Puts a sample match on the island so the football card can be seen without waiting for a real kick-off: it goes
     * up at 1-1, a few seconds later the goal goes in and the real card path runs (picture, animation, buzz), then the
     * card clears itself.
     */
    fun postDemo() {
        if (demoJob?.isActive == true) return
        val match = demoMatch(FootballDataApi.DEFAULT_FAVOURITE) ?: return
        demoJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Football demo failed") {
                demoMode = true
                queue.clear()
                activeCard = null
                val opening = match.copy(
                    home = match.home.copy(score = 1),
                    away = match.away.copy(score = 1)
                )
                postDemoCard(opening, null, config())
                delay(DEMO_GOAL_MS)
                val star = DEMO_STARS[opening.home.id] ?: DEMO_STARS[FootballDataApi.DEFAULT_FAVOURITE] ?: return@runSuspendCatchingLogged
                val goal = demoCard(opening, star, "23", FootballDataApi.Kind.Goal)
                postDemoCard(opening.copy(home = opening.home.copy(score = 2)), goal, config())
                delay(DEMO_HOLD_MS)
                if (demoMode) {
                    demoMode = false
                    clearCard()
                }
            }
        }
    }

    /** Shows one goal card for a chosen club and player; the demo page uses it for every animation style. */
    fun postDemoGoal(clubId: String, playerLatin: String, league: String = "") {
        val match = demoMatch(clubId, league) ?: return
        val star = playerLatin.takeIf { it.isNotBlank() } ?: DEMO_STARS[clubId].orEmpty()
        if (star.isBlank()) return
        fireDemoCard(match, demoCard(match, star, randomMinute(), FootballDataApi.Kind.Goal))
    }

    /** Shows a yellow card, a red card or a substitution card, the way a live match would. */
    fun postDemoEvent(clubId: String, kind: FootballDataApi.Kind) {
        val match = demoMatch(clubId) ?: return
        val star = DEMO_STARS[clubId].orEmpty()
        if (star.isBlank()) return
        val label = when (kind) {
            FootballDataApi.Kind.Red -> "کارت قرمز"
            FootballDataApi.Kind.Substitution -> "تعویض"
            else -> "کارت زرد"
        }
        fireDemoCard(match, demoCard(match, star, randomMinute(), kind, label))
    }

    private fun randomMinute(): String = (12 + (Math.random() * 70).toInt()).toString()

    private fun fireDemoCard(match: FootballDataApi.Match, card: Card) {
        if (demoJob?.isActive == true) return
        demoJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Football demo card failed") {
                demoMode = true
                queue.clear()
                postDemoCard(match, card, config())
                delay(config().cardSeconds * 1_000L + 6_000L)
                if (demoMode) {
                    demoMode = false
                    clearCard()
                }
            }
        }
    }

    private suspend fun postDemoCard(match: FootballDataApi.Match, card: Card?, settings: FootballMonitorConfig) {
        if (card != null) {
            var enriched = card
            if (card.isGoal) {
                val url = FootballDataApi.photoUrl(card.playerLatin, card.playerId, card.jersey, match.eventId, match.league)
                val bitmap = url?.let { FootballDataApi.image(it) }
                if (bitmap != null) enriched = card.copy(photo = bitmap)
            }
            activeCard = enriched
            activeCardAt = System.currentTimeMillis()
            if (enriched.isGoal) playGoalFeedback(settings)
        } else {
            activeCard = null
        }
        postedEventId = null
        userDismissed = false
        stats = null
        timeline = emptyList()
        actOnCard(match, settings)
    }

    /** Posts (or refreshes) the island card for a demo match, without going through the poll loop. */
    private suspend fun actOnCard(match: FootballDataApi.Match, settings: FootballMonitorConfig) {
        if (!isInteractive()) return
        val key = KEY_PREFIX + match.eventId
        val card = buildCard(match, key, settings)
        repository.removeNotification(key)
        repository.postNotification(card, autoExpand = true)
        postedCardKey = key
    }

    private fun demoCard(
        match: FootballDataApi.Match,
        playerLatin: String,
        minute: String,
        kind: FootballDataApi.Kind,
        label: String = ""
    ): Card {
        val clubId = if (match.home.followed) match.home.id else match.away.id
        val isHome = match.home.id == clubId
        val side = if (isHome) match.home else match.away
        val club = FootballDataApi.club(clubId)
        val playerId = DEMO_PLAYER_IDS[FootballNames.normalize(playerLatin)].orEmpty()
        return Card(
            signature = "demo:${match.eventId}:$kind:$minute:$playerLatin",
            eventId = match.eventId,
            league = match.league,
            teamId = clubId,
            clubName = club?.persian ?: side.persian,
            clubLatin = club?.latin ?: side.latin,
            opponentName = if (isHome) match.away.persian else match.home.persian,
            clubColor = club?.color ?: side.color,
            playerLatin = playerLatin,
            playerPersian = FootballNames.display(playerLatin),
            playerId = playerId,
            jersey = DEMO_PLAYER_JERSEYS[FootballNames.normalize(playerLatin)].orEmpty(),
            minuteText = minute,
            isHome = isHome,
            kind = kind,
            headline = when (kind) {
                FootballDataApi.Kind.Penalty -> "⚽ گل از روی نقطهٔ پنالتی!"
                FootballDataApi.Kind.OwnGoal -> "⚽ گل به‌خودی!"
                FootballDataApi.Kind.Red -> "🟥 کارت قرمز"
                FootballDataApi.Kind.Yellow -> "🟨 کارت زرد"
                FootballDataApi.Kind.Substitution -> "🔁 تعویض"
                else -> "⚽ گل!"
            },
            kindLabel = label.ifBlank {
                when (kind) {
                    FootballDataApi.Kind.Red -> "کارت قرمز"
                    FootballDataApi.Kind.Yellow -> "کارت زرد"
                    FootballDataApi.Kind.Substitution -> "تعویض"
                    FootballDataApi.Kind.Penalty -> "پنالتی"
                    else -> ""
                }
            },
            assistPersian = if (kind == FootballDataApi.Kind.Goal) DEMO_ASSISTS[FootballNames.normalize(playerLatin)].orEmpty() else "",
            photo = null
        )
    }

    /**
     * A made-up but realistic match for one of the followed clubs, used by the demo buttons. The favourite is at home
     * and the rival comes from the same league for a domestic board, or from another league for a European night, so
     * the card draws that competition's own board and plays its goal animation.
     */
    private fun demoMatch(clubId: String, league: String = ""): FootballDataApi.Match? {
        val club = FootballDataApi.club(clubId) ?: FootballDataApi.club(FootballDataApi.DEFAULT_FAVOURITE) ?: return null
        val board = league.ifBlank { club.league }
        val rival = if (board == FootballDataApi.CHAMPIONS_LEAGUE) {
            FootballDataApi.CLUBS.firstOrNull { it.id != club.id && it.league != club.league }
                ?: FootballDataApi.CLUBS.firstOrNull { it.id != club.id }
        } else {
            FootballDataApi.CLUBS.firstOrNull { it.id != club.id && it.league == board }
                ?: FootballDataApi.CLUBS.firstOrNull { it.id != club.id && it.league != club.league }
                ?: FootballDataApi.CLUBS.firstOrNull { it.id != club.id }
        } ?: return null
        val home = FootballDataApi.Side(club.id, club.latin, club.persian, club.abbr, 2, club.color, club.logo, true, true)
        val away = FootballDataApi.Side(rival.id, rival.latin, rival.persian, rival.abbr, 1, rival.color, rival.logo, false, true)
        return FootballDataApi.Match(
            eventId = "sample-diazland-${club.id}",
            league = board,
            leagueLabel = FootballDataApi.leagueLabel(board),
            home = home,
            away = away,
            minute = 67,
            minuteText = "67",
            statusText = "در جریان",
            live = true,
            kickoffMillis = System.currentTimeMillis() - 67 * 60_000L,
            events = emptyList()
        )
    }

    /** A queued card: one goal, card or substitution, everything the card needs to draw itself. */
    private data class Card(
        val signature: String,
        val eventId: String,
        val league: String,
        val teamId: String,
        val clubName: String,
        val clubLatin: String,
        val opponentName: String,
        val clubColor: Long,
        val playerLatin: String,
        val playerPersian: String,
        val playerId: String,
        val jersey: String,
        val minuteText: String,
        val isHome: Boolean,
        val kind: FootballDataApi.Kind,
        val headline: String,
        val kindLabel: String,
        val assistPersian: String,
        val photo: Bitmap?
    ) {
        val isGoal: Boolean
            get() = kind == FootballDataApi.Kind.Goal || kind == FootballDataApi.Kind.Header ||
                kind == FootballDataApi.Kind.FreeKick || kind == FootballDataApi.Kind.Penalty ||
                kind == FootballDataApi.Kind.OwnGoal
    }

    companion object {
        private const val TAG = "FootballScoresMonitor"

        /** The marker the football cards carry as their package name: SystemUI, the same convention the island's own
         *  estimated transfer and connectivity cards use, so every package lookup on the card resolves. */
        const val PACKAGE = "com.android.systemui"

        private const val KEY_PREFIX = "football_"
        private const val LIVE_POLL_MS = 20_000L
        private const val IDLE_POLL_MS = 10 * 60_000L
        private const val RETRY_POLL_MS = 2 * 60_000L
        private const val STATS_REFRESH_MS = 300_000L

        private val GOAL_PATTERN = longArrayOf(0L, 140L, 90L, 140L, 90L, 260L)

        /** How long the first sample card sits at 1-1 before the demo goal, and how long the celebration stays up. */
        private const val DEMO_GOAL_MS = 5_000L
        private const val DEMO_HOLD_MS = 22_000L

        private val FOLLOWED_IDS = FootballDataApi.CLUBS.map { it.id }.toSet()

        /** One star per followed club, so a demo card always has a real face on it. */
        private val DEMO_STARS = mapOf(
            "86" to "Kylian Mbappé",
            "83" to "Lamine Yamal",
            "363" to "Cole Palmer",
            "382" to "Erling Haaland",
            "359" to "Bukayo Saka",
            "362" to "Ollie Watkins",
            "364" to "Mohamed Salah",
            "1068" to "Julián Álvarez",
            "131" to "Florian Wirtz",
            "132" to "Harry Kane",
            "124" to "Serhou Guirassy",
            "110" to "Lautaro Martínez",
            "166" to "Jonathan David",
            "160" to "Ousmane Dembélé",
            "1929" to "Vangelis Pavlidis",
            "142" to "Santiago Giménez",
            "148" to "Ricardo Pepi",
            "570" to "Hans Vanaken"
        )

        private val DEMO_PLAYER_IDS = mapOf(
            "kylian mbappe" to "231388",
            "lamine yamal" to "362150",
            "cole palmer" to "296395",
            "erling haaland" to "253989"
        )

        private val DEMO_PLAYER_JERSEYS = mapOf(
            "kylian mbappe" to "10",
            "lamine yamal" to "10",
            "cole palmer" to "10",
            "erling haaland" to "9",
            "bukayo saka" to "7",
            "ollie watkins" to "11",
            "mohamed salah" to "11",
            "julian alvarez" to "19",
            "florian wirtz" to "10",
            "harry kane" to "9",
            "serhou guirassy" to "9",
            "lautaro martinez" to "10",
            "jonathan david" to "9",
            "ousmane dembele" to "10",
            "vangelis pavlidis" to "9",
            "santiago gimenez" to "9",
            "ricardo pepi" to "9",
            "hans vanaken" to "20"
        )

        private val DEMO_ASSISTS = mapOf(
            "kylian mbappe" to "وینیسیوس جونیور",
            "lamine yamal" to "رافینیا",
            "cole palmer" to "انزو فرناندز",
            "erling haaland" to "فودن",
            "bukayo saka" to "مارتین اودگارد",
            "mohamed salah" to "الکسیس مک‌آلیستر",
            "harry kane" to "جمال موسیالا",
            "florian wirtz" to "جرمی فریمپونگ",
            "lautaro martinez" to "هاکان چالهان‌اوغلو",
            "ousmane dembele" to "ویتینیا"
        )
    }
}

/**
 * Bridge between the app's own pages and the running overlay: the service installs its handler while it is alive, so
 * the football pages can hand-post cards without going through the notification pipeline.
 */
object FootballDemoTrigger {
    @Volatile
    private var handler: (() -> Unit)? = null
    @Volatile
    private var goalHandler: ((String, String, String) -> Unit)? = null
    @Volatile
    private var eventHandler: ((String, String) -> Unit)? = null
    @Volatile
    private var statsHandler: ((String) -> Unit)? = null

    fun install(handler: (() -> Unit)?) {
        this.handler = handler
    }

    fun installGoal(handler: ((String, String, String) -> Unit)?) {
        this.goalHandler = handler
    }

    fun installEvent(handler: ((String, String) -> Unit)?) {
        this.eventHandler = handler
    }

    fun installStats(handler: ((String) -> Unit)?) {
        this.statsHandler = handler
    }

    /** Asks the running island for the stats of a match the user is looking at. */
    fun requestStats(eventId: String): Boolean {
        val current = statsHandler ?: return false
        current(eventId)
        return true
    }

    /** Returns false when the island service is not running, so the caller can tell the user to switch it on. */
    fun fire(): Boolean {
        val current = handler ?: return false
        current()
        return true
    }

    /** Shows a goal card for [clubId] and [playerLatin] on the island; false when the island is not running. */
    fun fireGoal(clubId: String, playerLatin: String, league: String = ""): Boolean {
        val current = goalHandler ?: return false
        current(clubId, playerLatin, league)
        return true
    }

    /** Shows a card or substitution card for [clubId]; [kind] is one of "yellow", "red", "sub". */
    fun fireEvent(clubId: String, kind: String): Boolean {
        val current = eventHandler ?: return false
        current(clubId, kind)
        return true
    }
}
