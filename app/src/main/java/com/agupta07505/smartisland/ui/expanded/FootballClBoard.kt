/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * The Champions League broadcast board and its goal animation, added on top of the upstream app.
 */

package com.agupta07505.smartisland.ui.expanded

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.model.FootballScore
import com.agupta07505.smartisland.ui.IslandText as Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The Champions League palette, the one the broadcast graphic uses. */
private val CL_NAVY = Color(0xFF020056)
private val CL_DEEP = Color(0xFF06127A)
private val CL_BLOCK = Color(0xFF1111AA)
private val CL_BANNER_START = Color(0xFF0D1B86)
private val CL_BANNER_END = Color(0xFF1133E9)
private val CL_CYAN = Color(0xFF00AEEF)

/** The whole goal animation is as long as the broadcast one: 161 frames of 30ms. */
private const val CL_TOTAL_MS = 4_830L

/**
 * Where the animation stands, sampled from the moment the goal card went up.
 *
 * The broadcast graphic plays it in four beats: a coloured sweep across the bar, the banner opening with the crest, the
 * five letters of GOAL! typing themselves in, then the banner closing and the score bumping to the new result.
 */
private data class ClPhase(
    val celebrating: Boolean,
    val open: Float,
    val letters: Int,
    val shine: Float,
    val sweep: Float,
    val bump: Float
)

private fun clPhase(elapsed: Long, hasGoal: Boolean): ClPhase {
    if (!hasGoal) return ClPhase(celebrating = false, open = 0f, letters = 0, shine = 0f, sweep = 0f, bump = 0f)
    val t = elapsed.coerceIn(0L, CL_TOTAL_MS)
    val open = when {
        t < 260L -> 0f
        t < 900L -> smooth((t - 260L) / 640f)
        t < 2_700L -> 1f
        t < 3_000L -> 1f - smooth((t - 2_700L) / 300f)
        else -> 0f
    }
    val letters = ((t - 900L) / 140L).toInt().coerceIn(0, 5)
    val shine = ((t - 900L).toFloat() / 900f).coerceIn(0f, 1f)
    val sweep = (t / 260f).coerceIn(0f, 1f)
    val bump = if (t < 3_000L) 0f else (1f - (t - 3_000L) / 700f).coerceIn(0f, 1f)
    return ClPhase(celebrating = true, open = open, letters = letters, shine = shine, sweep = sweep, bump = bump)
}

private fun smooth(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * The Champions League scoreboard: the dark-blue bug with the starball, the clock, the club stripe and the three-letter
 * block, and — when a club has just scored — the broadcast goal banner with that club's crest, GOAL! and the cyan line.
 *
 * The crests are the ones the card already carries (the home club's and the away club's), so no extra download happens.
 */
@Composable
internal fun FootballClBoard(
    football: FootballScore,
    homeCrest: Bitmap?,
    awayCrest: Bitmap?,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val goalAt = football.goalAtMillis
    val hasGoal = goalAt > 0L
    LaunchedEffect(goalAt) {
        if (goalAt <= 0L) return@LaunchedEffect
        while (System.currentTimeMillis() - goalAt <= CL_TOTAL_MS) {
            now = System.currentTimeMillis()
            delay(33L)
        }
        now = System.currentTimeMillis()
    }
    val elapsed = if (hasGoal) (now - goalAt).coerceAtLeast(0L) else CL_TOTAL_MS
    val phase = clPhase(elapsed, hasGoal)

    // A broadcast bug reads left to right even in a Persian-only build, so the board pins its own direction.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ClBoardBody(football, homeCrest, awayCrest, phase, modifier)
    }
}

@Composable
private fun ClBoardBody(
    football: FootballScore,
    homeCrest: Bitmap?,
    awayCrest: Bitmap?,
    phase: ClPhase,
    modifier: Modifier
) {
    val scoringHome = football.goalIsHome
    val clubColor = Color(football.scoringColor())
    val accent = if (phase.celebrating) clubColor else Color(football.homeColor)
    val abbr = (if (scoringHome) football.homeAbbr else football.awayAbbr)
        .ifBlank { football.homeAbbr.ifBlank { football.awayAbbr } }
    val crest = if (scoringHome) homeCrest else awayCrest
    // The broadcast board keeps the old score on screen until the banner has closed, then bumps to the new one.
    val homeScore = if (phase.celebrating && scoringHome) (football.homeScore - 1).coerceAtLeast(0) else football.homeScore
    val awayScore = if (phase.celebrating && !scoringHome) (football.awayScore - 1).coerceAtLeast(0) else football.awayScore

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CL_NAVY)
    ) {
        val bannerRoom: Dp = (maxWidth - 172.dp).coerceAtLeast(74.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                drawRect(brush = Brush.horizontalGradient(listOf(CL_NAVY, CL_DEEP, CL_NAVY)), size = size)
                for (band in 0..6) {
                    val x = width * band / 7f
                    drawLine(
                        color = Color.White.copy(alpha = 0.035f),
                        start = Offset(x, 0f),
                        end = Offset(x + height * 0.8f, height),
                        strokeWidth = 6f
                    )
                }
                if (phase.sweep > 0f && phase.sweep < 1f) {
                    drawRect(
                        color = accent.copy(alpha = 0.5f),
                        topLeft = Offset(width * (phase.sweep - 0.4f), 0f),
                        size = Size(width * 0.4f, height)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                StarballGlyph(modifier = Modifier.size(24.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = football.clockLabel().ifBlank { "—" },
                        color = CL_NAVY,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(26.dp)
                        .background(accent)
                )
                AbbrBlock(text = abbr, color = CL_BLOCK)
                Spacer(modifier = Modifier.weight(1f))
                if (phase.open < 0.6f) {
                    Row(
                        modifier = Modifier.graphicsLayer {
                            val scale = 1f + 0.4f * phase.bump
                            scaleX = scale
                            scaleY = scale
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(text = homeScore.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(17.dp)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Text(text = awayScore.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            if (phase.open > 0.02f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(bannerRoom * phase.open)
                        .height(38.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(5.dp))
                                .background(Brush.horizontalGradient(listOf(CL_BANNER_START, CL_BANNER_END))),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (crest != null) {
                                Image(
                                    bitmap = crest.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .height(28.dp)
                                )
                            }
                            Text(
                                text = "GOAL!".take(phase.letters),
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Canvas(modifier = Modifier.matchParentSize()) {
                            if (phase.shine in 0.02f..0.98f) {
                                val bandX = size.width * (phase.shine * 1.4f - 0.2f)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.28f),
                                            Color.Transparent
                                        ),
                                        startX = bandX,
                                        endX = bandX + size.width * 0.35f
                                    ),
                                    topLeft = Offset(bandX, 0f),
                                    size = Size(size.width * 0.35f, size.height)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(CL_CYAN)
                    )
                }
            }
        }
    }
}

/** The starball of the competition: a ring of stars around a star, small enough to sit in the bug. */
@Composable
private fun StarballGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        drawCircle(color = Color(0xFF0A0A3C), radius = radius, center = centre)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = radius, center = centre, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f))
        for (index in 0 until 6) {
            val angle = index * PI.toFloat() / 3f - PI.toFloat() / 2f
            val cx = centre.x + cos(angle) * radius * 0.58f
            val cy = centre.y + sin(angle) * radius * 0.58f
            drawPath(starPath(cx, cy, radius * 0.24f, radius * 0.10f), Color.White.copy(alpha = 0.9f))
        }
        drawPath(starPath(centre.x, centre.y, radius * 0.40f, radius * 0.17f), Color.White)
    }
}

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float, points: Int = 5): Path {
    val path = Path()
    val step = PI.toFloat() / points
    var angle = -PI.toFloat() / 2f
    path.moveTo(cx + outer * cos(angle), cy + outer * sin(angle))
    for (index in 1 until points * 2) {
        angle += step
        val radius = if (index % 2 == 0) outer else inner
        path.lineTo(cx + radius * cos(angle), cy + radius * sin(angle))
    }
    path.close()
    return path
}

/** The three-letter block: the club code in white on a blue plate that ends in a point, the way the bug draws it. */
@Composable
private fun AbbrBlock(text: String, color: Color) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tip = 10.dp.toPx()
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width - tip, 0f)
                lineTo(size.width, size.height / 2f)
                lineTo(size.width - tip, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, color)
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
