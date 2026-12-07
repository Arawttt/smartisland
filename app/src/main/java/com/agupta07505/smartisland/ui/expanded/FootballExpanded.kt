/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The live football scoreboard card (with its goal celebration) added on top of the upstream app.
 */

package com.agupta07505.smartisland.ui.expanded

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.FootballScore
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.ui.IslandText as Text
import com.agupta07505.smartisland.ui.bounceClick

/**
 * The scoreboard: both clubs with their badges, the score, where the match stands, and a short celebration when a
 * followed club has just scored. The card is only ever posted by [com.agupta07505.smartisland.util.FootballScoresMonitor].
 */
@Composable
fun FootballExpanded(
    notification: IslandNotification?,
    bottomPadding: Dp,
    onOpenNotification: () -> Unit = {},
    onCollapse: () -> Unit = {},
    settings: SmartIslandSettings = SmartIslandSettings.Default
) {
    val football = notification?.football
    val palette = LocalIslandPalette.current
    val homeColor = Color(football?.homeColor ?: 0xFF2563EBL)
    val awayColor = Color(football?.awayColor ?: 0xFFDC2626L)
    val celebrating = !football?.goalFlash.isNullOrBlank()
    // The island's own page needs the stats of whatever match it is showing, so it asks the monitor directly.
    LaunchedEffect(notification?.key, football?.eventId) {
        val eventId = football?.eventId
        if (!eventId.isNullOrBlank()) {
            com.agupta07505.smartisland.util.FootballDemoTrigger.requestStats(eventId)
        }
    }

    val pulse = rememberInfiniteTransition(label = "goalCelebration")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "goalPulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // DiazLand: a match in a league we draw a board for gets that competition's own broadcast board above
        // the club row — the Champions League, the Premier League or La Liga.
        val leagueBoard = if (football != null) leagueBoardStyle(football.leagueId) else LeagueBoardStyle.None
        if (football != null && settings.footballChampionsStyle && leagueBoard != LeagueBoardStyle.None) {
            FootballLeagueBoard(
                football = football,
                style = leagueBoard,
                homeCrest = notification?.icon,
                awayCrest = notification?.largeIcon,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = football?.leagueName.orEmpty().ifBlank { notification?.appName.orEmpty() },
                color = palette.textTertiary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (football?.isLive == true) Color(0xFF22C55E) else palette.textMuted)
                )
                Text(
                    text = football?.clockLabel().orEmpty(),
                    color = if (football?.isLive == true) Color(0xFF22C55E) else palette.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClubBadge(crest = notification?.icon, abbr = football?.homeAbbr.orEmpty(), color = homeColor)
                Column {
                    Text(
                        text = football?.homeName.orEmpty(),
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = "میزبان", color = palette.textMuted, fontSize = 10.sp)
                }
            }

            Text(
                text = football?.scoreLine() ?: "۰ - ۰",
                color = palette.text,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    val scale = if (celebrating) pulseScale else 1f
                    scaleX = scale
                    scaleY = scale
                }
            )

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = football?.awayName.orEmpty(),
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = "مهمان", color = palette.textMuted, fontSize = 10.sp)
                }
                ClubBadge(crest = notification?.largeIcon, abbr = football?.awayAbbr.orEmpty(), color = awayColor)
            }
        }

        MinuteBar(ratio = football?.minuteRatio() ?: 0f, homeColor = homeColor, awayColor = awayColor)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = football?.statusLine().orEmpty(),
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(palette.pick(Color(0xFF222222), Color(0xFFD9D8DB)))
                    .bounceClick { onCollapse() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "بستن",
                    tint = palette.text,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (football != null && football.hasGoalCard) {
            // The scorer's picture, his name, the minute and the celebration, in one block.
            FootballGoalCard(football = football, animationStyle = settings.footballAnimation)
        } else if (celebrating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(homeColor.copy(alpha = 0.24f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = football?.goalFlash.orEmpty(),
                    color = palette.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (football != null && football.hasStats) {
            MatchStatsBlock(football = football, homeColor = homeColor, awayColor = awayColor)
        }

        if (football != null && football.timeline.isNotEmpty()) {
            TimelineBlock(football = football, homeColor = homeColor, awayColor = awayColor)
        }
    }
}

/** Possession, shots and corners, drawn as two-sided bars in the clubs' colours. */
@Composable
private fun MatchStatsBlock(football: FootballScore, homeColor: Color, awayColor: Color) {
    val palette = LocalIslandPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.pick(Color(0xFF141414), Color(0xFFE4E2E6)))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "آمار بازی", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        StatRow(label = "مالکیت", home = "${FootballScore.persianDigits(football.homePossession.toString())}٪",
            away = "${FootballScore.persianDigits(football.awayPossession.toString())}٪",
            ratio = football.homePossession.toFloat() / (football.homePossession + football.awayPossession).coerceAtLeast(1),
            homeColor = homeColor, awayColor = awayColor)
        StatRow(label = "شوت", home = FootballScore.persianDigits(football.homeShots.toString()),
            away = FootballScore.persianDigits(football.awayShots.toString()),
            ratio = football.homeShots.toFloat() / (football.homeShots + football.awayShots).coerceAtLeast(1),
            homeColor = homeColor, awayColor = awayColor)
        if (football.homeOnTarget + football.awayOnTarget > 0) {
            StatRow(label = "شوت در چارچوب", home = FootballScore.persianDigits(football.homeOnTarget.toString()),
                away = FootballScore.persianDigits(football.awayOnTarget.toString()),
                ratio = football.homeOnTarget.toFloat() / (football.homeOnTarget + football.awayOnTarget).coerceAtLeast(1),
                homeColor = homeColor, awayColor = awayColor)
        }
        StatRow(label = "کرنر", home = FootballScore.persianDigits(football.homeCorners.toString()),
            away = FootballScore.persianDigits(football.awayCorners.toString()),
            ratio = football.homeCorners.toFloat() / (football.homeCorners + football.awayCorners).coerceAtLeast(1),
            homeColor = homeColor, awayColor = awayColor)
    }
}

@Composable
private fun StatRow(
    label: String,
    home: String,
    away: String,
    ratio: Float,
    homeColor: Color,
    awayColor: Color
) {
    val palette = LocalIslandPalette.current
    val fraction = ratio.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = home, color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(text = label, color = palette.textMuted, fontSize = 10.sp)
            Text(text = away, color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(fraction.coerceAtLeast(0.02f))
                    .height(5.dp)
                    .background(homeColor)
            )
            Box(
                modifier = Modifier
                    .weight((1f - fraction).coerceAtLeast(0.02f))
                    .height(5.dp)
                    .background(awayColor.copy(alpha = 0.75f))
            )
        }
    }
}

/** The match so far: goals, cards and substitutions in order. */
@Composable
private fun TimelineBlock(football: FootballScore, homeColor: Color, awayColor: Color) {
    val palette = LocalIslandPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.pick(Color(0xFF141414), Color(0xFFE4E2E6)))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = "رخدادهای بازی", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        for (line in football.timeline) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (line.isHome) homeColor else awayColor)
                )
                Text(
                    text = line.text(),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** A club's badge in its own colour, with the three-letter code as the fallback while the badge loads. */
@Composable
private fun ClubBadge(crest: Bitmap?, abbr: String, color: Color) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        if (crest != null) {
            Image(
                bitmap = crest.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(27.dp)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = abbr.take(3),
                color = color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** The match clock as a bar: the home colour until the minute played, the away colour for what is left. */
@Composable
private fun MinuteBar(ratio: Float, homeColor: Color, awayColor: Color) {
    val fraction = ratio.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(awayColor.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(homeColor)
        )
    }
}

/** True when this card is the football one, so the island can draw the scoreboard instead of a generic card. */
val IslandNotification.isFootballCard: Boolean
    get() = football != null
