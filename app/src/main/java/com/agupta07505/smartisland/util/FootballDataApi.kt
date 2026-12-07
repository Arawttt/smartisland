/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (live score card, goal celebration, player cards, club pages) © DiazLand.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.agupta07505.smartisland.model.FootballScore

/**
 * Everything the football side of the app reads from the internet, in one place: ESPN's keyless site API for scores,
 * goal details, match stats and club pages, plus a player-photo lookup that is cached on disk.
 *
 * Nothing here needs a key or an account, and every call is written to fail soft: a missing field, a blocked host or a
 * timeout leaves the card with one line less, never with an empty screen.
 */
object FootballDataApi {

    private const val TAG = "FootballDataApi"
    private const val USER_AGENT = "SmartIsland/1.0 (Android)"
    private const val TIMEOUT_MS = 8_000
    private const val IMAGE_MAX_PX = 320
    private const val CREST_MAX_PX = 144

    /**
     * The clubs this build follows: the four the app shipped with, plus the rest of the Champions League field, so
     * the Champions board can follow any side in the competition.
     */
    data class Club(
        val id: String,
        val league: String,
        val latin: String,
        val persian: String,
        val abbr: String,
        val color: Long,
        val logo: String
    )

    val CLUBS: List<Club> = listOf(
        Club("86", "esp.1", "Real Madrid", "رئال مادرید", "RMA", 0xFFFEBE10L, "https://a.espncdn.com/i/teamlogos/soccer/500/86.png"),
        Club("83", "esp.1", "Barcelona", "بارسلونا", "BAR", 0xFFA50044L, "https://a.espncdn.com/i/teamlogos/soccer/500/83.png"),
        Club("363", "eng.1", "Chelsea", "چلسی", "CHE", 0xFF034694L, "https://a.espncdn.com/i/teamlogos/soccer/500/363.png"),
        Club("382", "eng.1", "Manchester City", "منچستر سیتی", "MCI", 0xFF6CABDDL, "https://a.espncdn.com/i/teamlogos/soccer/500/382.png"),
        // The rest of the Champions League field, so a European night can be followed club by club.
        Club("359", "eng.1", "Arsenal", "آرسنال", "ARS", 0xFFE20520L, "https://a.espncdn.com/i/teamlogos/soccer/500/359.png"),
        Club("362", "eng.1", "Aston Villa", "استون ویلا", "AVL", 0xFF660E36L, "https://a.espncdn.com/i/teamlogos/soccer/500/362.png"),
        Club("364", "eng.1", "Liverpool", "لیورپول", "LIV", 0xFFD11317L, "https://a.espncdn.com/i/teamlogos/soccer/500/364.png"),
        Club("1068", "esp.1", "Atlético Madrid", "اتلتیکو مادرید", "ATM", 0xFFCA3624L, "https://a.espncdn.com/i/teamlogos/soccer/500/1068.png"),
        Club("131", "ger.1", "Bayer Leverkusen", "بایر لورکوزن", "LEV", 0xFFDA0308L, "https://a.espncdn.com/i/teamlogos/soccer/500/131.png"),
        Club("132", "ger.1", "Bayern Munich", "بایرن مونیخ", "BAY", 0xFFDC052DL, "https://a.espncdn.com/i/teamlogos/soccer/500/132.png"),
        Club("124", "ger.1", "Borussia Dortmund", "دورتموند", "BVB", 0xFFFFEE00L, "https://a.espncdn.com/i/teamlogos/soccer/500/124.png"),
        Club("110", "ita.1", "Internazionale", "اینتر میلان", "INT", 0xFF00239CL, "https://a.espncdn.com/i/teamlogos/soccer/500/110.png"),
        Club("166", "fra.1", "Lille", "لیل", "LIL", 0xFFC2051BL, "https://a.espncdn.com/i/teamlogos/soccer/500/166.png"),
        Club("160", "fra.1", "Paris Saint-Germain", "پاری سن ژرمن", "PSG", 0xFF011F68L, "https://a.espncdn.com/i/teamlogos/soccer/500/160.png"),
        Club("1929", "por.1", "Benfica", "بنفیکا", "BEN", 0xFFCA281DL, "https://a.espncdn.com/i/teamlogos/soccer/500/1929.png"),
        Club("142", "ned.1", "Feyenoord Rotterdam", "فاینورد", "FEY", 0xFFEF2F24L, "https://a.espncdn.com/i/teamlogos/soccer/500/142.png"),
        Club("148", "ned.1", "PSV Eindhoven", "پیاس‌وی آیندهوون", "PSV", 0xFFEF2F24L, "https://a.espncdn.com/i/teamlogos/soccer/500/148.png"),
        Club("570", "bel.1", "Club Brugge", "کلوب بروژ", "BRU", 0xFF0081FFL, "https://a.espncdn.com/i/teamlogos/soccer/500/570.png")
    )

    const val DEFAULT_FAVOURITE = "86"

    /** The league slugs ESPN serves the fixtures under: the app follows these and each has its own board. */
    const val LALIGA = "esp.1"
    const val PREMIER_LEAGUE = "eng.1"
    const val CHAMPIONS_LEAGUE = "uefa.champions"

    fun isChampions(league: String): Boolean = league == CHAMPIONS_LEAGUE

    fun club(id: String): Club? = CLUBS.firstOrNull { it.id == id }

    fun clubByLatin(name: String): Club? =
        CLUBS.firstOrNull { FootballNames.normalize(it.latin) == FootballNames.normalize(name) }

    // ---------- models ----------

    /** One of the two clubs in a match, with everything the card draws. */
    data class Side(
        val id: String,
        val latin: String,
        val persian: String,
        val abbr: String,
        val score: Int,
        val color: Long,
        val logo: String,
        val isHome: Boolean,
        val followed: Boolean
    )

    enum class Kind { Goal, Header, FreeKick, Penalty, OwnGoal, Yellow, Red, Substitution, Other }

    /** A goal, a card or a substitution as the feed reports it. */
    data class MatchEvent(
        val signature: String,
        val kind: Kind,
        val minuteText: String,
        val teamId: String,
        val isHome: Boolean,
        val playerLatin: String,
        val playerId: String,
        val jersey: String,
        val assistLatin: String,
        val assistPersian: String
    ) {
        val playerPersian: String get() = FootballNames.display(playerLatin)

        /** True for the events the card celebrates with a photo and an animation. */
        val isGoal: Boolean
            get() = kind == Kind.Goal || kind == Kind.Header || kind == Kind.FreeKick ||
                kind == Kind.Penalty || kind == Kind.OwnGoal

        /** «گل بهخودی» / «پنالتی» / «ضربهٔ ایستگاهی» / «ضربهٔ سر» — blank for a plain goal. */
        val kindLabel: String
            get() = when (kind) {
                Kind.Penalty -> "پنالتی"
                Kind.OwnGoal -> "گل بهخودی"
                Kind.FreeKick -> "ضربهٔ ایستگاهی"
                Kind.Header -> "ضربهٔ سر"
                Kind.Yellow -> "کارت زرد"
                Kind.Red -> "کارت قرمز"
                Kind.Substitution -> "تعویض"
                else -> ""
            }

        /** «⚽ گل!» and friends, the one line the collapsed pill and the banner show. */
        val headline: String
            get() = when (kind) {
                Kind.Penalty -> "⚽ گل از روی نقطهٔ پنالتی!"
                Kind.OwnGoal -> "⚽ گل بهخودی!"
                else -> "⚽ گل!"
            }
    }

    /** Possession, shots, shots on target and corners for both clubs. */
    data class Stats(
        val homePossession: Int,
        val awayPossession: Int,
        val homeShots: Int,
        val awayShots: Int,
        val homeOnTarget: Int,
        val awayOnTarget: Int,
        val homeCorners: Int,
        val awayCorners: Int
    ) {
        val usable: Boolean
            get() = homePossession > 0 || awayPossession > 0 || homeShots > 0 || awayShots > 0
    }

    /** One line of the match timeline the expanded card lists. */
    data class TimelineItem(
        val minuteText: String,
        val kind: Kind,
        val playerPersian: String,
        val isHome: Boolean,
        val label: String
    )

    /** A match of a followed club, live or not. */
    data class Match(
        val eventId: String,
        val league: String,
        val leagueLabel: String,
        val home: Side,
        val away: Side,
        val minute: Int,
        val minuteText: String,
        val statusText: String,
        val live: Boolean,
        val kickoffMillis: Long,
        val events: List<MatchEvent>
    ) {
        /** True for a Champions League tie: the card then draws the competition's own board. */
        val championsLeague: Boolean get() = league == CHAMPIONS_LEAGUE

        /** The side that is the followed club: the favourite when it plays, otherwise the first followed one. */
        fun followedSide(favouriteId: String): Side? = when {
            home.followed && home.id == favouriteId -> home
            away.followed && away.id == favouriteId -> away
            home.followed -> home
            away.followed -> away
            else -> null
        }
    }

    /** Everything a summary request adds on top of the scoreboard: stats, assists, cards, subs and the timeline. */
    data class Summary(
        val stats: Stats?,
        val events: List<MatchEvent>,
        val timeline: List<TimelineItem>
    )

    /** A club's own page: record, where it stands, the next match, the last results and the squad. */
    data class Fixture(
        val eventId: String,
        val dateMillis: Long,
        val opponentLatin: String,
        val isHome: Boolean,
        val scoreLine: String,
        val state: String,
        val finished: Boolean,
        val live: Boolean
    ) {
        val opponentPersian: String get() = FootballNames.display(opponentLatin)
    }

    data class Player(
        val id: String,
        val latin: String,
        val jersey: String,
        val position: String
    ) {
        val persian: String get() = FootballNames.display(latin)
    }

    data class TeamPage(
        val club: Club,
        val record: String,
        val standing: String,
        val next: Fixture?,
        val results: List<Fixture>,
        val squad: List<Player>
    )

    // ---------- state ----------

    private var appContext: Context? = null
    private val imageCache = LruCache<String, Bitmap>(16 * 1024)
    private val photoUrlCache = HashMap<String, String>()
    private val headshotProbeCache = HashMap<String, Boolean>()
    private var photoStoreLoaded = false

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun context(): Context? = appContext

    // ---------- scores ----------

    /** Every live match of a followed club, the favourite's match first. */
    suspend fun liveMatches(followedIds: Set<String>, favouriteId: String): List<Match> = withContext(Dispatchers.IO) {
        val matches = ArrayList<Match>()
        for (league in LEAGUES) {
            val body = httpGet(scoreboardUrl(league)) ?: continue
            val events = runCatchingLogged(TAG, "Scoreboard parse failed") {
                JSONObject(body).optJSONArray("events")
            } ?: continue
            for (index in 0 until events.length()) {
                val event = events.optJSONObject(index) ?: continue
                val match = parseEvent(event, league, followedIds) ?: continue
                if (match.live) matches += match
            }
        }
        matches.sortedByDescending { it.followedSide(favouriteId)?.id == favouriteId }
    }

    /** The scoreboard of one league, used by the club pages for a quick "is it playing now" check. */
    suspend fun scoreboard(league: String): JSONObject? = withContext(Dispatchers.IO) {
        val body = httpGet(scoreboardUrl(league)) ?: return@withContext null
        runCatchingLogged(TAG, "Scoreboard parse failed") { JSONObject(body) }
    }

    /** Stats, assists, cards, substitutions and the timeline of one match. */
    suspend fun summary(eventId: String, league: String): Summary? = withContext(Dispatchers.IO) {
        val body = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId")
            ?: return@withContext null
        val root = runCatchingLogged(TAG, "Summary parse failed") { JSONObject(body) } ?: return@withContext null
        val homeId = homeTeamId(root)
        val events = parseKeyEvents(root.optJSONArray("keyEvents"), eventId, homeId)
        Summary(
            stats = parseStats(root),
            events = events,
            timeline = events.filter { it.kind != Kind.Other }
                .takeLast(TIMELINE_MAX)
                .map { TimelineItem(it.minuteText, it.kind, it.playerPersian, it.isHome, it.kindLabel) }
        )
    }

    private fun scoreboardUrl(league: String): String =
        "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard"

    private fun parseEvent(event: JSONObject, league: String, followedIds: Set<String>): Match? {
        val competition = event.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val competitors = competition.optJSONArray("competitors") ?: return null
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
        if (homeId !in followedIds && awayId !in followedIds) return null

        val status = competition.optJSONObject("status")
        val type = status?.optJSONObject("type")
        val state = type?.optString("state").orEmpty()
        val detail = type?.optString("detail").orEmpty()
        val clock = status?.optString("displayClock").orEmpty()
        val live = state == "in"
        val eventId = event.optString("id")

        return Match(
            eventId = eventId,
            league = league,
            leagueLabel = leagueLabel(league),
            home = side(homeId, homeTeam.optString("displayName"), homeSide.optString("score"), homeTeam.optString("color"), homeTeam.optString("logo"), true, followedIds),
            away = side(awayId, awayTeam.optString("displayName"), awaySide.optString("score"), awayTeam.optString("color"), awayTeam.optString("logo"), false, followedIds),
            minute = clock.takeWhile { it.isDigit() }.toIntOrNull() ?: 0,
            minuteText = clock.replace("'", "").trim(),
            statusText = statusLabel(live, state, detail),
            live = live,
            kickoffMillis = parseIsoMillis(event.optString("date")),
            events = parseDetails(competition.optJSONArray("details"), eventId, homeId)
        )
    }

    private fun side(
        id: String,
        latin: String,
        score: String,
        color: String,
        logoRaw: String,
        isHome: Boolean,
        followedIds: Set<String>
    ): Side {
        val known = club(id)
        val rawLogo = logoRaw.trim()
        val logo = if (rawLogo.startsWith("http")) rawLogo else known?.logo.orEmpty()
        return Side(
            id = id,
            latin = latin.ifBlank { known?.latin.orEmpty() },
            persian = known?.persian ?: FootballNames.display(latin),
            abbr = known?.abbr ?: latin.take(3).uppercase(),
            score = score.toIntOrNull() ?: 0,
            color = known?.color ?: teamColor(color),
            logo = logo,
            isHome = isHome,
            followed = id in followedIds
        )
    }

    /** The scoring plays and cards the scoreboard already carries, so a goal needs no second request. */
    private fun parseDetails(details: JSONArray?, eventId: String, homeId: String): List<MatchEvent> {
        if (details == null) return emptyList()
        val events = ArrayList<MatchEvent>()
        for (index in 0 until details.length()) {
            val detail = details.optJSONObject(index) ?: continue
            val event = eventFromDetail(detail, eventId, homeId) ?: continue
            events += event
        }
        return events
    }

    private fun eventFromDetail(detail: JSONObject, eventId: String, homeId: String): MatchEvent? {
        val type = detail.optJSONObject("type") ?: return null
        val typeText = type.optString("text")
        val scoring = detail.optBoolean("scoringPlay")
        val yellow = detail.optBoolean("yellowCard")
        val red = detail.optBoolean("redCard")
        if (!scoring && !yellow && !red) return null
        val kind = when {
            scoring && detail.optBoolean("ownGoal") -> Kind.OwnGoal
            scoring && detail.optBoolean("penaltyKick") -> Kind.Penalty
            scoring && typeText.contains("Header", ignoreCase = true) -> Kind.Header
            scoring && typeText.contains("Free", ignoreCase = true) -> Kind.FreeKick
            scoring -> Kind.Goal
            red -> Kind.Red
            else -> Kind.Yellow
        }
        val athletes = detail.optJSONArray("athletesInvolved")
        val athlete = athletes?.optJSONObject(0)
        val athleteId = athlete?.optString("id").orEmpty()
        if (athleteId.isBlank()) return null
        val teamId = detail.optJSONObject("team")?.optString("id").orEmpty()
        val minute = detail.optJSONObject("clock")?.optString("displayValue").orEmpty().replace("'", "").trim()
        return MatchEvent(
            signature = "$eventId:$kind:$minute:$athleteId",
            kind = kind,
            minuteText = minute,
            teamId = teamId,
            isHome = teamId == homeId,
            playerLatin = athlete?.optString("displayName").orEmpty(),
            playerId = athleteId,
            jersey = athlete?.optString("jersey").orEmpty(),
            assistLatin = "",
            assistPersian = ""
        )
    }

    /** The same events, richer, out of a summary request: assists, jersey numbers and substitutions. */
    private fun parseKeyEvents(events: JSONArray?, eventId: String, homeId: String): List<MatchEvent> {
        if (events == null) return emptyList()
        val parsed = ArrayList<MatchEvent>()
        for (index in 0 until events.length()) {
            val event = events.optJSONObject(index) ?: continue
            val type = event.optJSONObject("type") ?: continue
            val typeId = type.optString("type")
            val scoring = event.optBoolean("scoringPlay")
            val kind = when {
                scoring -> when {
                    typeId.contains("own") -> Kind.OwnGoal
                    typeId.contains("penalty") -> Kind.Penalty
                    typeId.contains("header") -> Kind.Header
                    typeId.contains("free") -> Kind.FreeKick
                    else -> Kind.Goal
                }
                typeId.contains("yellow") -> Kind.Yellow
                typeId.contains("red") -> Kind.Red
                typeId.contains("substitution") -> Kind.Substitution
                else -> Kind.Other
            }
            if (kind == Kind.Other) continue
            val participants = event.optJSONArray("participants")
            val athlete = participants?.optJSONObject(0)?.optJSONObject("athlete") ?: continue
            val athleteId = athlete.optString("id")
            if (athleteId.isBlank()) continue
            val assist = participants.optJSONObject(1)?.optJSONObject("athlete")
            val teamId = event.optJSONObject("team")?.optString("id").orEmpty()
            val minute = event.optJSONObject("clock")?.optString("displayValue").orEmpty().replace("'", "").trim()
            parsed += MatchEvent(
                signature = "$eventId:$kind:$minute:$athleteId",
                kind = kind,
                minuteText = minute,
                teamId = teamId,
                isHome = homeId.isNotBlank() && teamId == homeId,
                playerLatin = athlete.optString("displayName").ifBlank { athlete.optString("fullName") },
                playerId = athleteId,
                jersey = "",
                assistLatin = assist?.optString("displayName").orEmpty(),
                assistPersian = assist?.optString("displayName")?.let { FootballNames.display(it) }.orEmpty()
            )
        }
        return parsed
    }

    /** Which competitor is the home side of a summary, so its events can be flagged as home events. */
    private fun homeTeamId(root: JSONObject): String {
        val competitors = root.optJSONObject("header")
            ?.optJSONArray("competitions")?.optJSONObject(0)
            ?.optJSONArray("competitors")
            ?: root.optJSONObject("boxscore")?.optJSONArray("teams")
            ?: return ""
        for (index in 0 until competitors.length()) {
            val competitor = competitors.optJSONObject(index) ?: continue
            if (competitor.optString("homeAway") == "home") {
                return competitor.optJSONObject("team")?.optString("id").orEmpty()
            }
        }
        return ""
    }

    private fun parseStats(root: JSONObject): Stats? {
        val teams = root.optJSONObject("boxscore")?.optJSONArray("teams") ?: return null
        var home: JSONObject? = null
        var away: JSONObject? = null
        for (index in 0 until teams.length()) {
            val team = teams.optJSONObject(index) ?: continue
            when (team.optString("homeAway")) {
                "home" -> home = team
                "away" -> away = team
            }
        }
        val homeTeam = home ?: return null
        val awayTeam = away ?: return null
        val stats = Stats(
            homePossession = statValue(homeTeam, "possessionPct"),
            awayPossession = statValue(awayTeam, "possessionPct"),
            homeShots = statValue(homeTeam, "totalShots"),
            awayShots = statValue(awayTeam, "totalShots"),
            homeOnTarget = statValue(homeTeam, "shotsOnTarget"),
            awayOnTarget = statValue(awayTeam, "shotsOnTarget"),
            homeCorners = statValue(homeTeam, "wonCorners"),
            awayCorners = statValue(awayTeam, "wonCorners")
        )
        return if (stats.usable) stats else null
    }

    private fun statValue(team: JSONObject, name: String): Int {
        val statistics = team.optJSONArray("statistics") ?: return 0
        for (index in 0 until statistics.length()) {
            val stat = statistics.optJSONObject(index) ?: continue
            if (stat.optString("name") == name) {
                return stat.optString("displayValue").substringBefore(".").toIntOrNull() ?: 0
            }
        }
        return 0
    }

    // ---------- club pages ----------

    /** Record, standing, next match, the last results and the squad of one of the four clubs. */
    suspend fun teamPage(club: Club): TeamPage? = withContext(Dispatchers.IO) {
        val info = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/${club.league}/teams/${club.id}")
            ?.let { runCatchingLogged(TAG, "Team info parse failed") { JSONObject(it).optJSONObject("team") } }
        val schedule = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/${club.league}/teams/${club.id}/schedule")
            ?.let { runCatchingLogged(TAG, "Team schedule parse failed") { JSONObject(it).optJSONArray("events") } }
            ?: JSONArray()
        val fixtures = ArrayList<Fixture>()
        for (index in 0 until schedule.length()) {
            val event = schedule.optJSONObject(index) ?: continue
            fixtures += parseFixture(event, club) ?: continue
        }
        val now = System.currentTimeMillis()
        TeamPage(
            club = club,
            record = info?.optString("record")?.ifBlank { null }?.let { recordLabel(it) }
                ?: info?.optJSONObject("record")?.optString("summary").orEmpty(),
            standing = info?.optString("standingSummary").orEmpty(),
            next = fixtures.filter { !it.finished && it.dateMillis > now - HOUR_MS }.minByOrNull { it.dateMillis },
            results = fixtures.filter { it.finished }.sortedByDescending { it.dateMillis }.take(RESULT_COUNT),
            squad = squad(club)
        )
    }

    private fun recordLabel(record: String): String {
        // ESPN sends "4-1-0" (W-D-L); the app shows it in Persian order with words.
        val parts = record.split("-")
        if (parts.size != 3) return record
        return "برد ${FootballScore.persianDigits(parts[0])}، مساوی ${FootballScore.persianDigits(parts[1])}، باخت ${FootballScore.persianDigits(parts[2])}"
    }

    private fun parseFixture(event: JSONObject, club: Club): Fixture? {
        val competition = event.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val competitors = competition.optJSONArray("competitors") ?: return null
        var own: JSONObject? = null
        var other: JSONObject? = null
        for (index in 0 until competitors.length()) {
            val competitor = competitors.optJSONObject(index) ?: continue
            val teamId = competitor.optJSONObject("team")?.optString("id").orEmpty()
            if (teamId == club.id) own = competitor else other = competitor
        }
        val ownSide = own ?: return null
        val otherSide = other ?: return null
        val otherTeam = otherSide.optJSONObject("team") ?: return null
        val status = competition.optJSONObject("status")
        val type = status?.optJSONObject("type")
        val state = type?.optString("state").orEmpty()
        val ownScore = ownSide.optString("score").toIntOrNull() ?: 0
        val otherScore = otherSide.optString("score").toIntOrNull() ?: 0
        return Fixture(
            eventId = event.optString("id"),
            dateMillis = parseIsoMillis(event.optString("date")),
            opponentLatin = otherTeam.optString("displayName"),
            isHome = ownSide.optString("homeAway") == "home",
            scoreLine = "${FootballScore.persianDigits(ownScore.toString())} - ${FootballScore.persianDigits(otherScore.toString())}",
            state = type?.optString("detail").orEmpty(),
            finished = state == "post",
            live = state == "in"
        )
    }

    /** The squad of a club: the season roster, cached on disk for a day. */
    suspend fun squad(club: Club): List<Player> {
        readSquadCache(club)?.let { return it }
        val players = withContext(Dispatchers.IO) { fetchSquad(club) }
        if (players.isNotEmpty()) writeSquadCache(club, players)
        return players
    }

    private suspend fun fetchSquad(club: Club): List<Player> = withContext(Dispatchers.IO) {
        val list = httpGet(
            "https://sports.core.api.espn.com/v2/sports/soccer/leagues/${club.league}/seasons/2026/teams/${club.id}/athletes?limit=60"
        ) ?: return@withContext emptyList()
        val items = runCatchingLogged(TAG, "Squad parse failed") {
            JSONObject(list).optJSONArray("items")
        } ?: return@withContext emptyList()
        val players = ArrayList<Player>()
        for (index in 0 until items.length()) {
            val ref = items.optJSONObject(index)?.optString("\$ref").orEmpty().replace("http://", "https://")
            if (ref.isBlank()) continue
            val athlete = httpGet(ref)?.let { runCatchingLogged(TAG, "Athlete parse failed") { JSONObject(it) } } ?: continue
            val name = athlete.optString("displayName").ifBlank { athlete.optString("fullName") }
            if (name.isBlank()) continue
            players += Player(
                id = athlete.optString("id"),
                latin = name,
                jersey = athlete.optString("jersey"),
                position = athlete.optJSONObject("position")?.optString("abbreviation").orEmpty()
            )
        }
        players.sortedBy { it.jersey.toIntOrNull() ?: 99 }
    }

    private fun squadCacheFile(club: Club): File? {
        val context = context() ?: return null
        return File(context.filesDir, "football_squad_${club.id}.json")
    }

    private fun readSquadCache(club: Club): List<Player>? {
        val file = squadCacheFile(club) ?: return null
        if (!file.exists() || System.currentTimeMillis() - file.lastModified() > SQUAD_TTL_MS) return null
        return runCatchingLogged(TAG, "Squad cache read failed") {
            val array = JSONArray(file.readText())
            val players = ArrayList<Player>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                players += Player(
                    id = item.optString("id"),
                    latin = item.optString("latin"),
                    jersey = item.optString("jersey"),
                    position = item.optString("position")
                )
            }
            players.ifEmpty { null }
        }
    }

    private fun writeSquadCache(club: Club, players: List<Player>) {
        val file = squadCacheFile(club) ?: return
        runCatchingLogged(TAG, "Squad cache write failed") {
            val array = JSONArray()
            for (player in players) {
                array.put(
                    JSONObject()
                        .put("id", player.id)
                        .put("latin", player.latin)
                        .put("jersey", player.jersey)
                        .put("position", player.position)
                )
            }
            file.writeText(array.toString())
        }
    }

    // ---------- player photos ----------

    /**
     * The best picture available for a player: a real cut-out photo when the free player database knows him, his own
     * shirt from the match feed when it does not, and nothing at all when both fail (the card then draws the club crest
     * with his number).
     */
    suspend fun photoUrl(
        latinName: String,
        playerId: String,
        jersey: String,
        eventId: String,
        league: String
    ): String? {
        if (latinName.isBlank()) return null
        val key = FootballNames.normalize(latinName)
        synchronized(photoUrlCache) { photoUrlCache[key]?.let { return it } }
        loadPhotoStore()
        val stored = synchronized(photoUrlCache) { photoUrlCache[key] }
        if (stored != null) return stored.ifBlank { null }

        var url = sportsdbCutout(latinName)
        if (url == null && playerId.isNotBlank() && headshotAvailable(playerId)) {
            url = "https://a.espncdn.com/i/headshots/soccer/players/full/$playerId.png"
        }
        if (url == null && playerId.isNotBlank() && eventId.isNotBlank() && league.isNotBlank()) {
            url = "https://stitcher.espn.com/sports/soccer/leagues/$league/events/$eventId/athletes/$playerId/jersey.png?darkMode=true"
        }
        synchronized(photoUrlCache) {
            photoUrlCache[key] = url.orEmpty()
        }
        savePhotoStore()
        return url
    }

    private suspend fun sportsdbCutout(latinName: String): String? = withContext(Dispatchers.IO) {
        val query = latinName.replace(" ", "%20")
        val body = httpGet("https://www.thesportsdb.com/api/v1/json/123/searchplayers.php?p=$query")
            ?: return@withContext null
        val player = runCatchingLogged(TAG, "Player search parse failed") {
            JSONObject(body).optJSONArray("player")?.optJSONObject(0)
        } ?: return@withContext null
        player.optString("strCutout").ifBlank { null }
            ?: player.optString("strThumb").ifBlank { null }
    }

    private suspend fun headshotAvailable(playerId: String): Boolean {
        synchronized(headshotProbeCache) { headshotProbeCache[playerId]?.let { return it } }
        val ok = withContext(Dispatchers.IO) {
            runCatchingLogged(TAG, "Headshot probe failed") {
                val connection = (URL("https://a.espncdn.com/i/headshots/soccer/players/full/$playerId.png").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    requestMethod = "HEAD"
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                try {
                    connection.responseCode in 200..299
                } finally {
                    connection.disconnect()
                }
            } ?: false
        }
        synchronized(headshotProbeCache) { headshotProbeCache[playerId] = ok }
        return ok
    }

    private fun photoStoreFile(): File? = context()?.let { File(it.filesDir, "football_players.json") }

    private fun loadPhotoStore() {
        synchronized(photoUrlCache) {
            if (photoStoreLoaded) return
            photoStoreLoaded = true
        }
        val file = photoStoreFile() ?: return
        if (!file.exists()) return
        runCatchingLogged(TAG, "Photo store read failed") {
            val root = JSONObject(file.readText())
            for (key in root.keys()) {
                val value = root.optString(key)
                synchronized(photoUrlCache) { photoUrlCache[key] = value }
            }
        }
    }

    private fun savePhotoStore() {
        val file = photoStoreFile() ?: return
        synchronized(photoUrlCache) {
            if (photoUrlCache.isEmpty()) return
            runCatchingLogged(TAG, "Photo store write failed") {
                val root = JSONObject()
                for ((key, value) in photoUrlCache) root.put(key, value)
                file.writeText(root.toString())
            }
        }
    }

    /** Downloads an image, keeping it in memory and on disk so the second goal of the night is instant. */
    suspend fun image(url: String, crest: Boolean = false): Bitmap? {
        if (url.isBlank()) return null
        imageCache.get(url)?.let { return it }
        val maxPx = if (crest) CREST_MAX_PX else IMAGE_MAX_PX
        val context = context()
        val file = context?.let { File(File(it.cacheDir, "football_img").apply { mkdirs() }, fileName(url)) }
        val cached = withContext(Dispatchers.IO) {
            if (file != null && file.exists() && file.length() > 0L) {
                runCatchingLogged(TAG, "Image cache read failed") { BitmapFactory.decodeFile(file.absolutePath) }
            } else {
                null
            }
        }
        if (cached != null) {
            val scaled = scale(cached, maxPx)
            imageCache.put(url, scaled)
            return scaled
        }
        val bitmap = withContext(Dispatchers.IO) { downloadImage(url, maxPx) } ?: return null
        imageCache.put(url, bitmap)
        if (file != null) {
            withContext(Dispatchers.IO) {
                runCatchingLogged(TAG, "Image cache write failed") {
                    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
        return bitmap
    }

    private fun scale(bitmap: Bitmap, maxPx: Int): Bitmap {
        if (bitmap.width <= maxPx) return bitmap
        val height = (maxPx.toFloat() * bitmap.height / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, maxPx, height, true)
    }

    private fun downloadImage(url: String, maxPx: Int): Bitmap? = runCatchingLogged(TAG, "Image download failed") {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (connection.responseCode !in 200..299) return@runCatchingLogged null
            val decoded = connection.inputStream.use { BitmapFactory.decodeStream(it) } ?: return@runCatchingLogged null
            scale(decoded, maxPx)
        } finally {
            connection.disconnect()
        }
    }

    /** How many pictures are on disk, for the "پاک کردن عکسهای ذخیرهشده" utility. */
    fun cachedImageCount(): Int {
        val context = context() ?: return 0
        return File(context.cacheDir, "football_img").listFiles()?.size ?: 0
    }

    fun clearImageCache() {
        val context = context() ?: return
        imageCache.evictAll()
        runCatchingLogged(TAG, "Image cache clear failed") {
            File(context.cacheDir, "football_img").listFiles()?.forEach { it.delete() }
        }
    }

    private fun fileName(url: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) } + ".img"
    }

    // ---------- helpers ----------

    suspend fun httpGetAsync(url: String): String? = withContext(Dispatchers.IO) { httpGet(url) }

    private fun httpGet(url: String): String? = runCatchingLogged(TAG, "Football request failed") {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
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

    fun leagueLabel(league: String): String = when (league) {
        LALIGA -> "لالیگا"
        PREMIER_LEAGUE -> "لیگ برتر انگلیس"
        CHAMPIONS_LEAGUE -> "لیگ قهرمانان اروپا"
        else -> league
    }

    private fun statusLabel(live: Boolean, state: String, detail: String): String = when {
        live -> detail.ifBlank { "در جریان" }
        state == "post" -> "پایان بازی"
        detail.isNotBlank() -> detail
        else -> "در انتظار شروع"
    }

    private fun teamColor(hex: String): Long {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return 0xFF2563EBL
        return cleaned.toLongOrNull(16)?.let { 0xFF000000L or it } ?: 0xFF2563EBL
    }

    private fun parseIsoMillis(value: String): Long = runCatchingLogged(TAG, "Date parse failed") {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mmXXX", Locale.US).parse(value)?.time
            ?: SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(value)?.time
            ?: SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(value)?.time
            ?: 0L
    } ?: 0L

    fun kickoffLabel(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("d MMMM، HH:mm", Locale("fa"))
        return FootballScore.persianDigits(formatter.format(Date(millis)))
    }

    private val LEAGUES = listOf(LALIGA, PREMIER_LEAGUE, CHAMPIONS_LEAGUE)
    private const val TIMELINE_MAX = 6
    private const val RESULT_COUNT = 5
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val SQUAD_TTL_MS = 24 * 60 * 60 * 1000L
}
