/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Live football scoreboards (with a goal celebration and player cards) added on top of the upstream app.
 */

package com.agupta07505.smartisland.model

import android.graphics.Bitmap

/**
 * Live football data carried by a card the app posts itself (see `util/FootballScoresMonitor`).
 *
 * The plain notification fields (title, text, icon, progress) are not enough for a real scoreboard, so everything the
 * football card draws lives here. Every other card in the app leaves this null.
 */
data class FootballScore(
    val eventId: String = "",
    val leagueName: String = "",
    /** The source's league slug ("eng.1", "esp.1", "uefa.champions"), so the card picks the right board. */
    val leagueId: String = "",
    val homeName: String = "",
    val awayName: String = "",
    val homeAbbr: String = "",
    val awayAbbr: String = "",
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val homeColor: Long = 0xFF2563EBL,
    val awayColor: Long = 0xFFDC2626L,
    /** Minutes played (0 when the match has not started), used for the progress ring and bar. */
    val minute: Int = 0,
    /** Live clock as the source reports it, e.g. "67" or "90+5". */
    val minuteText: String = "",
    /** One line of state: kick-off time, "نیمهٔ اول", "پایان" ... */
    val statusText: String = "",
    val isLive: Boolean = false,
    /** Non-blank for a few seconds after a followed club scores: what the card celebrates. */
    val goalFlash: String = "",

    // ---- the goal card: who scored, when and how ----

    /** The scorer as the feed spells him, e.g. "Kylian Mbappé"; blank when nothing is being celebrated. */
    val goalPlayerLatin: String = "",
    /** The same name in Persian when we know it, otherwise the Latin one. */
    val goalPlayerPersian: String = "",
    /** Shirt number, used by the fallback badge when no picture is available. */
    val goalPlayerNumber: String = "",
    /** The minute of the goal, e.g. "67". */
    val goalMinuteText: String = "",
    /** «پنالتی», «گل بهخودی», «ضربهٔ سر» — blank for a plain goal. */
    val goalKindLabel: String = "",
    /** The assist, in Persian, when the feed names one. */
    val goalAssistPersian: String = "",
    /** True when the club that scored is the home side, so the card can tint itself. */
    val goalIsHome: Boolean = true,
    /** «⚽ گل!» or the card/subs headline for a non-goal event. */
    val goalHeadline: String = "",
    /** How many more goal cards are waiting behind this one. */
    val goalQueueCount: Int = 0,
    /** When the card went up; the entry animation and the typing effect read it. */
    val goalAtMillis: Long = 0L,
    /** The scorer's picture: a cut-out photo when the free player database has one, otherwise his shirt. */
    val goalPhoto: Bitmap? = null,
    /** Non-blank when a yellow card, a red card or a substitution just happened. */
    val eventFlash: String = "",

    // ---- match stats and timeline, for the tall version of the card ----

    val homePossession: Int = 0,
    val awayPossession: Int = 0,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val homeOnTarget: Int = 0,
    val awayOnTarget: Int = 0,
    val homeCorners: Int = 0,
    val awayCorners: Int = 0,
    val timeline: List<TimelineLine> = emptyList(),

    /** True for a Champions League tie: the expanded card then draws the competition's own broadcast board. */
    val championsLeague: Boolean = false
) {
    /** "۲ - ۱" */
    fun scoreLine(): String = persianDigits("$homeScore - $awayScore")

    /** The minute in Persian digits, or the status line when the match is not running. */
    fun clockLabel(): String = when {
        isLive && minuteText.isNotBlank() -> persianDigits(minuteText)
        statusText.isNotBlank() -> statusText
        isLive -> "در جریان"
        else -> "پایان"
    }

    /** Where the match stands, in one short line for the card's footer. */
    fun statusLine(): String = when {
        isLive -> if (minuteText.isNotBlank()) "دقیقهٔ ${persianDigits(minuteText)}" else "در جریان"
        statusText.isNotBlank() -> statusText
        else -> "پایان بازی"
    }

    /** Live matches fill the ring by the minute played. */
    fun minuteRatio(): Float {
        if (!isLive) return 0.15f
        return (minute.coerceIn(0, 90).toFloat() / 90f).coerceIn(0.15f, 1f)
    }

    /** True while a goal card should be drawn instead of the plain scoreboard. */
    val hasGoalCard: Boolean
        get() = goalPlayerPersian.isNotBlank() || goalPlayerLatin.isNotBlank()

    /** True for a few seconds after a goal, while the celebration animation runs. */
    fun celebrating(nowMillis: Long, windowMillis: Long = 20_000L): Boolean =
        goalAtMillis > 0L && nowMillis - goalAtMillis <= windowMillis && hasGoalCard

    /** The colour of the club that scored, so the goal card can tint itself. */
    fun scoringColor(): Long = if (goalIsHome) homeColor else awayColor

    /** The name of the club that scored. */
    fun scoringClub(): String = if (goalIsHome) homeName else awayName

    /** «رئال مادرید — دقیقهٔ ۶۷» */
    fun goalContextLine(): String = buildString {
        val club = scoringClub()
        if (club.isNotBlank()) append(club)
        if (goalMinuteText.isNotBlank()) {
            if (isNotEmpty()) append(" — ")
            append("دقیقهٔ ${persianDigits(goalMinuteText)}")
        }
    }

    /** Stats are only drawn when the feed sent something usable. */
    val hasStats: Boolean
        get() = homePossession + awayPossession > 0 || homeShots + awayShots > 0 || homeCorners + awayCorners > 0

    /** One line of the match timeline. */
    data class TimelineLine(
        val minuteText: String,
        val label: String,
        val player: String,
        val isHome: Boolean
    ) {
        fun text(): String = buildString {
            if (minuteText.isNotBlank()) append("${persianDigits(minuteText)}′ ")
            if (label.isNotBlank()) append("$label ")
            append(player)
        }.trim()
    }

    companion object {
        private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

        /** Latin digits as Persian ones, so scores read the way the rest of the card does. */
        fun persianDigits(value: String): String = buildString(value.length) {
            for (character in value) {
                if (character in '0'..'9') append(PERSIAN_DIGITS[character - '0']) else append(character)
            }
        }
    }
}
