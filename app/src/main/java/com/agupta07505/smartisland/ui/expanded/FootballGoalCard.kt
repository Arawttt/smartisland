/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (goal card, celebrations, player pictures) © DiazLand.
 */

package com.agupta07505.smartisland.ui.expanded

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.model.FootballScore
import com.agupta07505.smartisland.ui.IslandText as Text
import kotlin.math.PI
import kotlin.math.sin

/** The five celebration animations the settings page offers, in the order the picker lists them. */
internal val CELEBRATION_ANIMATIONS: List<String> = listOf(
    "توپ وارد دروازه",
    "کانفتی و شادی",
    "خط سرعت دور بازیکن",
    "موج رنگ تیم",
    "فلش استادیوم"
)

/**
 * The goal card: the scorer's picture, his name in Persian, the minute, the club and the score, over the colour of the
 * club that scored, with one of five celebrations running behind it.
 */
@Composable
internal fun FootballGoalCard(
    football: FootballScore,
    animationStyle: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalIslandPalette.current
    val clubColor = Color(football.scoringColor())
    val name = football.goalPlayerPersian.ifBlank { football.goalPlayerLatin }
    val entry = rememberEntryProgress(football.goalAtMillis)
    val typed = rememberTypedName(name, football.goalAtMillis)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entry
                val scale = 0.94f + 0.06f * entry
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        clubColor.copy(alpha = 0.46f),
                        clubColor.copy(alpha = 0.16f)
                    )
                )
            )
    ) {
        CelebrationLayer(
            style = animationStyle,
            clubColor = clubColor,
            modifier = Modifier.matchParentSize()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FootballGoalAvatar(football = football, size = 58.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = typed,
                    color = palette.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = football.goalContextLine(),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (football.goalKindLabel.isNotBlank()) {
                        GoalChip(text = football.goalKindLabel, color = clubColor, palette = palette)
                    }
                    if (football.goalAssistPersian.isNotBlank()) {
                        GoalChip(text = "پاس گل: ${football.goalAssistPersian}", color = palette.textMuted, palette = palette)
                    }
                    if (football.goalQueueCount > 0) {
                        GoalChip(
                            text = "و ${FootballScore.persianDigits(football.goalQueueCount.toString())} کارت دیگه",
                            color = palette.textMuted,
                            palette = palette
                        )
                    }
                }
            }
            Text(
                text = football.scoreLine(),
                color = palette.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** The scorer's picture: his photo when we have one, otherwise his number on the club's colour. */
@Composable
internal fun FootballGoalAvatar(
    football: FootballScore,
    size: Dp,
    animatedRing: Boolean = true
) {
    val clubColor = Color(football.scoringColor())
    val photo = football.goalPhoto
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (animatedRing) {
            val transition = rememberInfiniteTransition(label = "goalRing")
            val sweep by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(1_400, easing = LinearEasing), RepeatMode.Restart),
                label = "goalRingSweep"
            )
            Canvas(modifier = Modifier.matchParentSize()) {
                val stroke = 3.dp.toPx()
                drawCircle(
                    color = clubColor.copy(alpha = 0.35f),
                    radius = size.toPx() / 2f - stroke,
                    style = Stroke(width = stroke)
                )
                rotate(degrees = sweep) {
                    drawArc(
                        color = clubColor,
                        startAngle = 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.toPx() - stroke, size.toPx() - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(size - 8.dp)
                .clip(CircleShape)
                .background(clubColor.copy(alpha = 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) {
                Image(
                    bitmap = photo.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(size - 8.dp)
                        .clip(CircleShape)
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = football.goalPlayerNumber.ifBlank { "⚽" },
                        color = Color.White,
                        fontSize = if (size > 40.dp) 20.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (size > 40.dp) {
                        Text(
                            text = football.homeAbbr.ifBlank { football.awayAbbr },
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalChip(text: String, color: Color, palette: IslandPalette) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.20f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** The celebration running behind the card: five styles, picked in the settings. */
@Composable
private fun CelebrationLayer(style: Int, clubColor: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "goalCelebration")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart),
        label = "goalCelebrationProgress"
    )
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val gold = Color(0xFFFFD24A)
        when (style) {
            // 1) A ball flying into the goal: the net on the right, the ball arcing towards it.
            0 -> {
                val postColor = Color.White.copy(alpha = 0.35f)
                val goalWidth = (width * 0.34f).coerceAtLeast(48f)
                val goalLeft = width - goalWidth
                val goalTop = height * 0.22f
                val goalHeight = height * 0.62f
                drawRect(
                    color = postColor,
                    topLeft = Offset(goalLeft, goalTop),
                    size = Size(goalWidth, goalHeight),
                    style = Stroke(width = 2.dp.toPx())
                )
                for (index in 1..3) {
                    val x = goalLeft + goalWidth * index / 4f
                    drawLine(
                        color = postColor.copy(alpha = 0.22f),
                        start = Offset(x, goalTop),
                        end = Offset(x, goalTop + goalHeight),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                for (index in 1..2) {
                    val y = goalTop + goalHeight * index / 3f
                    drawLine(
                        color = postColor.copy(alpha = 0.22f),
                        start = Offset(goalLeft, y),
                        end = Offset(goalLeft + goalWidth, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                val travel = progress.coerceIn(0f, 1f)
                val ballX = width * 0.06f + (goalLeft + goalWidth * 0.45f - width * 0.06f) * travel
                val ballY = height * 0.72f - sin(travel * PI.toFloat()) * height * 0.42f
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 5.dp.toPx(), center = Offset(ballX, ballY))
                drawCircle(color = gold.copy(alpha = 0.9f), radius = 2.dp.toPx(), center = Offset(ballX, ballY))
            }
            // 2) Confetti: small rectangles raining down in the club's colours.
            1 -> {
                val colors = listOf(gold, Color.White, clubColor, gold.copy(alpha = 0.7f))
                for (index in 0 until 18) {
                    val seed = (index * 37) % 100 / 100f
                    val x = (seed * width + progress * 12f * (index % 3 - 1)) % width
                    val y = ((progress + index * 0.07f) % 1f) * (height + 10f) - 10f
                    val side = 3f + (index % 3)
                    rotate(degrees = progress * 360f + index * 24f, pivot = Offset(x, y)) {
                        drawRect(
                            color = colors[index % colors.size].copy(alpha = 0.75f),
                            topLeft = Offset(x, y),
                            size = Size(side, side * 1.6f)
                        )
                    }
                }
            }
            // 3) Speed lines sweeping behind the picture.
            2 -> {
                for (index in 0 until 7) {
                    val y = height * (index + 1) / 8f
                    val offset = ((progress + index * 0.13f) % 1f)
                    val length = width * 0.30f
                    val start = width * offset - length
                    drawLine(
                        color = if (index % 2 == 0) clubColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.30f),
                        start = Offset(start, y),
                        end = Offset(start + length, y),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            // 4) A wave of the club's colour rolling across the card.
            3 -> {
                for (band in 0 until 3) {
                    val path = Path()
                    val phase = progress * 2f * PI.toFloat() + band * 0.9f
                    path.moveTo(0f, height / 2f)
                    var x = 0f
                    while (x <= width) {
                        val y = height / 2f + sin(x / width * 2f * PI.toFloat() + phase) * height * 0.26f
                        path.lineTo(x, y)
                        x += width / 24f
                    }
                    drawPath(
                        path = path,
                        color = if (band == 0) Color.White.copy(alpha = 0.22f) else clubColor.copy(alpha = 0.28f),
                        style = Stroke(width = (2 - band * 0.4f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            // 5) Stadium flashes: rings bursting out from the picture.
            else -> {
                for (ring in 0 until 3) {
                    val local = ((progress + ring * 0.33f) % 1f)
                    val radius = size.height * 0.5f + local * size.width * 0.7f
                    drawCircle(
                        color = if (ring == 0) gold.copy(alpha = (1f - local) * 0.42f) else Color.White.copy(alpha = (1f - local) * 0.22f),
                        radius = radius,
                        center = Offset(size.height * 0.5f, size.height / 2f),
                        style = Stroke(width = (2.5f - ring * 0.5f).dp.toPx())
                    )
                }
            }
        }
    }
}

/** Fades the card in when it goes up. */
@Composable
private fun rememberEntryProgress(goalAtMillis: Long): Float {
    var progress by remember(goalAtMillis) { mutableFloatStateOf(if (goalAtMillis <= 0L) 1f else 0f) }
    LaunchedEffect(goalAtMillis) {
        if (goalAtMillis <= 0L) {
            progress = 1f
            return@LaunchedEffect
        }
        val elapsed = (System.currentTimeMillis() - goalAtMillis).coerceAtLeast(0L)
        if (elapsed >= 420L) {
            progress = 1f
            return@LaunchedEffect
        }
        progress = elapsed / 420f
        animate(
            initialValue = progress,
            targetValue = 1f,
            animationSpec = tween((420L - elapsed).toInt().coerceAtLeast(1), easing = FastOutSlowInEasing)
        ) { value, _ -> progress = value }
    }
    return progress
}

/** Types the scorer's name out, the way a score alert should read. */
@Composable
private fun rememberTypedName(name: String, goalAtMillis: Long): String {
    var progress by remember(goalAtMillis, name) { mutableFloatStateOf(if (goalAtMillis <= 0L) 1f else 0f) }
    LaunchedEffect(goalAtMillis, name) {
        if (goalAtMillis <= 0L || name.isEmpty()) {
            progress = 1f
            return@LaunchedEffect
        }
        val elapsed = (System.currentTimeMillis() - goalAtMillis).coerceAtLeast(0L)
        if (elapsed >= 900L) {
            progress = 1f
            return@LaunchedEffect
        }
        progress = elapsed / 900f
        animate(
            initialValue = progress,
            targetValue = 1f,
            animationSpec = tween((900L - elapsed).toInt().coerceAtLeast(1), easing = LinearEasing)
        ) { value, _ -> progress = value }
    }
    if (progress >= 1f) return name
    val visible = (name.length * progress).toInt().coerceIn(0, name.length)
    return name.take(visible)
}

/** The same name in Latin, for pages that have the room to show both. */
internal fun scorerSubtitle(football: FootballScore): String {
    val latin = football.goalPlayerLatin
    val persian = football.goalPlayerPersian
    return when {
        latin.isBlank() -> ""
        persian.isBlank() || persian == latin -> ""
        else -> latin
    }
}
