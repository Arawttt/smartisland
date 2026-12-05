/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The collapsed football pill (badge + score) added on top of the upstream app.
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.ui.expanded.LocalIslandPalette

/** The badge of the home club inside a ring filled up to the minute played. */
@Composable
internal fun FootballCollapsedGlyph(notification: IslandNotification?) {
    val football = notification?.football
    val goalCard = football?.takeIf { it.hasGoalCard }
    val crest = goalCard?.goalPhoto ?: notification?.icon
    val ringColor = Color(goalCard?.scoringColor() ?: football?.homeColor ?: 0xFF2563EBL)
    val progress = football?.minuteRatio() ?: 0.15f

    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val stroke = 4.8.dp.toPx()
            val diameter = size.minDimension - stroke
            val topLeft = androidx.compose.ui.geometry.Offset(stroke / 2f, stroke / 2f)
            val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
            drawArc(
                color = Color(0x4DFFFFFF),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        if (crest != null) {
            Image(
                bitmap = crest.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(if (goalCard != null) 16.dp else 13.dp)
                    .clip(CircleShape)
            )
        } else {
            IslandText(
                text = goalCard?.goalPlayerNumber?.ifBlank { null } ?: football?.homeAbbr.orEmpty().take(3),
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** The score in the collapsed pill, with the minute beside it once a club has scored and the match is running. */
@Composable
internal fun FootballCollapsedRight(notification: IslandNotification?) {
    val football = notification?.football ?: return
    val palette = LocalIslandPalette.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IslandText(
            text = football.scoreLine(),
            color = palette.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        if (football.isLive && football.minuteText.isNotBlank()) {
            IslandText(
                text = football.clockLabel(),
                color = Color(football.homeColor),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        // The little arrow: tap the island and the tall page with the full stats opens.
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "باز کردن آمار بازی",
            tint = palette.textMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}
