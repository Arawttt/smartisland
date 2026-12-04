/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Live football cards (keyless ESPN scores + goal celebration) added on top of the upstream app.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.agupta07505.smartisland.model.FootballScore
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps one live football card on the island for the clubs this build follows.
 *
 * ESPN's site API needs no key and no account, so the whole thing runs on the phone: poll while a followed match is
 * being played, keep the scoreboard card updated, and celebrate when one of the clubs scores. Nothing is polled (and
 * no card is left behind) when none of the followed clubs is playing.
 */
class FootballScoresMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: INotificationRepository,
    private val enabled: () -> Boolean,
    private val soundEnabled: () -> Boolean = { true }
) {
    private var job: Job? = null
    /** The hand-posted sample card, so the demo is not trampled by a poll landing mid-show. */
    private var demoJob: Job? = null
    private var postedEventId: String? = null
    private var postedCardKey: String? = null
    private var lastHomeScore = -1
    private var lastAwayScore = -1
    private var userDismissed = false
    private var goalText = ""
    private var goalAt = 0L
    private val crestCache = HashMap<String, Bitmap?>()

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            runSuspendCatchingLogged(TAG, "Football loop failed") { loop() }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        clearCard()
    }

    private suspend fun loop() {
        while (true) {
            // Leave a hand-posted sample card alone while it is on screen.
            if (demoJob?.isActive == true) {
                delay(2_000L)
                continue
            }
            val sleepMs = try {
                if (!enabled()) {
                    clearCard()
                    IDLE_POLL_MS
                } else {
                    val match = fetchFollowedMatch()
                    if (match == null || !match.live) {
                        clearCard()
                        IDLE_POLL_MS
                    } else {
                        publish(match)
                        LIVE_POLL_MS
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

    /** Puts the live card on the island, updating it in place, and pops it open when a goal has just gone in. */
    private suspend fun publish(match: Match) {
        val key = KEY_PREFIX + match.eventId
        val isNewMatch = postedEventId != match.eventId
        val scored = !isNewMatch && lastHomeScore >= 0 &&
            (match.homeScore > lastHomeScore || match.awayScore > lastAwayScore)
        if (scored) {
            goalText = goalHeadline(match)
            goalAt = System.currentTimeMillis()
            userDismissed = false
            playGoalFeedback()
        }
        postedEventId = match.eventId
        lastHomeScore = match.homeScore
        lastAwayScore = match.awayScore

        val onScreen = repository.notifications.value.any { it.key == key }
        // It was on the island, it is gone and we did not remove it: the user swiped the card away.
        if (postedCardKey == key && !onScreen) userDismissed = true
        if (userDismissed && !scored) return
        // No point drawing on a dark screen; the card is posted as soon as the phone is picked up again (a goal stays
        // inside the celebration window, so it still gets its show).
        if (!isInteractive()) return

        val celebrating = goalText.isNotBlank() && System.currentTimeMillis() - goalAt <= CELEBRATION_MS
        val card = buildCard(match, key, celebrating)
        if (scored) {
            // Their repository only auto-expands a brand-new card, so a goal re-posts it to get the pop-up.
            repository.removeNotification(key)
            repository.postNotification(card, autoExpand = true)
        } else if (onScreen) {
            repository.updateNotification(key) { current ->
                current.copy(
                    title = card.title,
                    text = card.text,
                    icon = card.icon ?: current.icon,
                    largeIcon = card.largeIcon ?: current.largeIcon,
                    progress = card.progress,
                    progressMax = card.progressMax,
                    football = card.football
                )
            }
        } else {
            repository.postNotification(card, autoExpand = true)
        }
        postedCardKey = key
    }

    /**
     * Puts a sample match on the island so the football card can be seen without waiting for a real kick-off: it goes
     * up at 1-1, a few seconds later the goal goes in and the real celebration path runs (banner, pulse, buzz), then
     * the card clears itself. Runs the same [publish] path a live match does, so the demo shows the real behaviour.
     */
    fun postDemo() {
        if (demoJob?.isActive == true) return
        demoJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Football demo failed") {
                publish(DEMO_MATCH.copy(homeScore = 1, awayScore = 1))
                delay(DEMO_GOAL_MS)
                publish(DEMO_MATCH)
                delay(DEMO_HOLD_MS)
                if (postedEventId == DEMO_MATCH.eventId) clearCard()
            }
        }
    }

    private suspend fun buildCard(match: Match, key: String, celebrating: Boolean): IslandNotification {
        val homeCrest = crest(match.homeLogo)
        val awayCrest = crest(match.awayLogo)
        val football = FootballScore(
            eventId = match.eventId,
            leagueName = match.leagueName,
            homeName = match.homeName,
            awayName = match.awayName,
            homeAbbr = match.homeAbbr,
            awayAbbr = match.awayAbbr,
            homeScore = match.homeScore,
            awayScore = match.awayScore,
            homeColor = match.homeColor,
            awayColor = match.awayColor,
            minute = match.minute,
            minuteText = match.minuteText,
            statusText = match.statusText,
            isLive = match.live,
            goalFlash = if (celebrating) goalText else ""
        )
        return IslandNotification(
            key = key,
            packageName = PACKAGE,
            appName = match.leagueName,
            title = football.scoreLine(),
            text = football.statusLine(),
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
        goalText = ""
        goalAt = 0L
    }

    private fun isInteractive(): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return power.isInteractive
    }

    // ---------- scores ----------

    /** The first followed match that is being played right now, or null when none of them is. */
    private suspend fun fetchFollowedMatch(): Match? = withContext(Dispatchers.IO) {
        var live: Match? = null
        for (league in LEAGUES) {
            val body = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard") ?: continue
            val events = runCatchingLogged(TAG, "Scoreboard parse failed") {
                JSONObject(body).optJSONArray("events")
            } ?: continue
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                val match = parseEvent(event, league) ?: continue
                if (match.live) {
                    live = match
                    break
                }
            }
            if (live != null) break
        }
        live
    }

    private fun parseEvent(event: JSONObject, league: String): Match? {
        val competition = event.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val competitors: JSONArray = competition.optJSONArray("competitors") ?: return null
        var home: JSONObject? = null
        var away: JSONObject? = null
        for (index in 0 until competitors.length()) {
            val competitor = competitors.optJSONObject(index) ?: continue
            when (competitor.optString("homeAway")) {
                "home" -> home = competitor
                "away" -> away = competitor
            }
        }
        val homeSide = home ?: return null
        val awaySide = away ?: return null
        val homeTeam = homeSide.optJSONObject("team") ?: return null
        val awayTeam = awaySide.optJSONObject("team") ?: return null
        val homeId = homeTeam.optString("id")
        val awayId = awayTeam.optString("id")
        if (homeId !in FOLLOWED_IDS && awayId !in FOLLOWED_IDS) return null

        val status = competition.optJSONObject("status")
        val type = status?.optJSONObject("type")
        val state = type?.optString("state").orEmpty()
        val detail = type?.optString("detail").orEmpty()
        val clock = status?.optString("displayClock").orEmpty()
        val live = state == "in"

        return Match(
            eventId = event.optString("id"),
            leagueName = leagueLabel(league),
            homeName = clubName(homeId, homeTeam.optString("displayName")),
            awayName = clubName(awayId, awayTeam.optString("displayName")),
            homeAbbr = homeTeam.optString("abbreviation"),
            awayAbbr = awayTeam.optString("abbreviation"),
            homeScore = homeSide.optString("score").toIntOrNull() ?: 0,
            awayScore = awaySide.optString("score").toIntOrNull() ?: 0,
            homeColor = teamColor(homeTeam.optString("color")),
            awayColor = teamColor(awayTeam.optString("color")),
            homeLogo = homeTeam.optString("logo"),
            awayLogo = awayTeam.optString("logo"),
            minute = clock.takeWhile { it.isDigit() }.toIntOrNull() ?: 0,
            minuteText = clock.replace("'", "").trim(),
            statusText = statusLabel(live, state, detail),
            live = live
        )
    }

    private fun goalHeadline(match: Match): String {
        val scorer = when {
            match.homeScore > lastHomeScore -> match.homeName
            match.awayScore > lastAwayScore -> match.awayName
            else -> ""
        }
        return if (scorer.isNotBlank()) "⚽ گل! $scorer" else "⚽ گل!"
    }

    private fun statusLabel(live: Boolean, state: String, detail: String): String = when {
        live -> detail.ifBlank { "در جریان" }
        state == "post" -> "پایان بازی"
        detail.isNotBlank() -> detail
        else -> "در انتظار شروع"
    }

    private fun leagueLabel(league: String): String = when (league) {
        "esp.1" -> "لالیگا"
        "eng.1" -> "لیگ برتر انگلیس"
        else -> league
    }

    private fun clubName(teamId: String, fallback: String): String = CLUB_NAMES[teamId] ?: fallback

    private fun teamColor(hex: String): Long {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return 0xFF2563EBL
        return cleaned.toLongOrNull(16)?.let { 0xFF000000L or it } ?: 0xFF2563EBL
    }

    // ---------- http ----------

    private fun httpGet(url: String): String? = runCatchingLogged(TAG, "Football request failed") {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (connection.responseCode !in 200..299) return@runCatchingLogged null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun crest(url: String): Bitmap? {
        if (url.isBlank()) return null
        synchronized(crestCache) {
            if (crestCache.containsKey(url)) return crestCache[url]
        }
        val bitmap = withContext(Dispatchers.IO) { downloadCrest(url) }
        synchronized(crestCache) { crestCache[url] = bitmap }
        return bitmap
    }

    private fun downloadCrest(url: String): Bitmap? = runCatchingLogged(TAG, "Crest download failed") {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val decoded = connection.inputStream.use { BitmapFactory.decodeStream(it) } ?: return@runCatchingLogged null
            if (decoded.width <= CREST_MAX_PX) {
                decoded
            } else {
                val height = (CREST_MAX_PX.toFloat() * decoded.height / decoded.width).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, CREST_MAX_PX, height, true)
            }
        } finally {
            connection.disconnect()
        }
    }

    /** A buzz and a short beep, the way a score alert should feel; never louder than a notification. */
    private fun playGoalFeedback() {
        if (!soundEnabled()) return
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
        runCatchingLogged(TAG, "Goal tone failed") {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            Handler(Looper.getMainLooper()).postDelayed({ runCatchingLogged(TAG, "Tone release failed") { tone.release() } }, 1_200L)
        }
    }

    private data class Match(
        val eventId: String,
        val leagueName: String,
        val homeName: String,
        val awayName: String,
        val homeAbbr: String,
        val awayAbbr: String,
        val homeScore: Int,
        val awayScore: Int,
        val homeColor: Long,
        val awayColor: Long,
        val homeLogo: String,
        val awayLogo: String,
        val minute: Int,
        val minuteText: String,
        val statusText: String,
        val live: Boolean
    )

    companion object {
        private const val TAG = "FootballScoresMonitor"

        /** The marker the football cards carry as their package name: SystemUI, the same convention the island's own
         *  estimated transfer and connectivity cards use, so every package lookup on the card resolves. */
        const val PACKAGE = "com.android.systemui"

        private const val KEY_PREFIX = "football_"
        private const val USER_AGENT = "SmartIsland/1.0 (Android)"
        private const val CREST_MAX_PX = 144

        private const val LIVE_POLL_MS = 25_000L
        private const val IDLE_POLL_MS = 10 * 60_000L
        private const val RETRY_POLL_MS = 2 * 60_000L
        private const val CELEBRATION_MS = 20_000L

        private val GOAL_PATTERN = longArrayOf(0L, 140L, 90L, 140L, 90L, 260L)

        /** How long the sample card sits at 1-1 before the demo goal, and how long the celebration stays up. */
        private const val DEMO_GOAL_MS = 5_000L
        private const val DEMO_HOLD_MS = 22_000L

        /** The scoreboard the settings page shows as a sample: the same colours, crests and layout a live match gets. */
        private val DEMO_MATCH = Match(
            eventId = "sample-diazland",
            leagueName = "لالیگا",
            homeName = "رئال مادرید",
            awayName = "بارسلونا",
            homeAbbr = "RMA",
            awayAbbr = "BAR",
            homeScore = 2,
            awayScore = 1,
            homeColor = 0xFFFEBE10,
            awayColor = 0xFFA50044,
            homeLogo = "https://a.espncdn.com/i/teamlogos/soccer/500/86.png",
            awayLogo = "https://a.espncdn.com/i/teamlogos/soccer/500/83.png",
            minute = 67,
            minuteText = "67",
            statusText = "در جریان",
            live = true
        )

        /** La Liga and the Premier League cover the followed clubs. */
        private val LEAGUES = listOf("esp.1", "eng.1")

        private val FOLLOWED_IDS = setOf("86", "83", "363", "382")

        private val CLUB_NAMES = mapOf(
            "86" to "رئال مادرید",
            "83" to "بارسلونا",
            "363" to "چلسی",
            "382" to "منچستر سیتی"
        )
    }
}

/**
 * Bridge between the settings page and the running overlay: the service installs its handler while it is alive, so the
 * football page can hand-post the sample card without going through the notification pipeline.
 */
object FootballDemoTrigger {
    @Volatile
    private var handler: (() -> Unit)? = null

    fun install(handler: (() -> Unit)?) {
        this.handler = handler
    }

    /** Returns false when the island service is not running, so the caller can tell the user to switch it on. */
    fun fire(): Boolean {
        val current = handler ?: return false
        current()
        return true
    }
}
