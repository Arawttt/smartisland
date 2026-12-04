/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Live football scoreboards (with a goal celebration) added on top of the upstream app.
 */

package com.agupta07505.smartisland.model

/**
 * Live football data carried by a card the app posts itself (see `util/FootballScoresMonitor`).
 *
 * The plain notification fields (title, text, icon, progress) are not enough for a real scoreboard, so everything the
 * football card draws lives here. Every other card in the app leaves this null.
 */
data class FootballScore(
    val eventId: String = "",
    val leagueName: String = "",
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
    val goalFlash: String = ""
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
