/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (club pages: next match, recent results, squad) © DiazLand.
 */
package com.agupta07505.smartisland.ui.sections

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.util.FootballDataApi
import com.agupta07505.smartisland.util.FootballNames
import kotlinx.coroutines.launch

/**
 * The four clubs this build follows: pick one and its own page opens with the next match, the recent results and the
 * squad. The favourite club — the one the island gives pride of place — is set from that page.
 */
@Composable
fun FootballTeamsSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    var openClubId by remember { mutableStateOf<String?>(null) }
    val favouriteId = settings.footballFavouriteTeam
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "تیم‌ها",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "تیم‌های لیگ قهرمانان اروپا. روی هر تیم بزن تا صفحهٔ خودش باز شود: بازی بعدی، نتیجه‌های اخیر و فهرست بازیکنان. تیمی که ستاره‌دار است، تیم محبوب توست و جزیره اول از همه بازی او را نشان می‌دهد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
                for (row in FootballDataApi.CLUBS.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (club in row) {
                            ClubTile(
                                club = club,
                                isFavourite = club.id == favouriteId,
                                modifier = Modifier.weight(1f),
                                onClick = { openClubId = if (openClubId == club.id) null else club.id }
                            )
                        }
                        if (row.size == 1) Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        val openClub = openClubId?.let { FootballDataApi.club(it) }
        if (openClub != null) {
            ClubPage(
                club = openClub,
                isFavourite = openClub.id == favouriteId,
                onBack = { openClubId = null },
                onMakeFavourite = { scope.launch { repository.setFootballFavouriteTeam(openClub.id) } }
            )
        } else {
            Text(
                text = "هنوز تیمی انتخاب نکرده‌ای. روی یکی از تیم‌های بالا بزن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One of the four clubs in the chooser. */
@Composable
private fun ClubTile(
    club: FootballDataApi.Club,
    isFavourite: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var crest by remember(club.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(club.id) {
        crest = FootballDataApi.image(club.logo, crest = true)
    }
    val clubColor = Color(club.color)
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = clubColor.copy(alpha = 0.12f)),
        border = BorderStroke(
            width = if (isFavourite) 2.dp else 1.dp,
            color = if (isFavourite) clubColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(clubColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = crest
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Text(
                        text = club.abbr,
                        color = clubColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = club.persian,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isFavourite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = clubColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = FootballDataApi.leagueLabel(club.league),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/** A club's own page. */
@Composable
private fun ClubPage(
    club: FootballDataApi.Club,
    isFavourite: Boolean,
    onBack: () -> Unit,
    onMakeFavourite: () -> Unit
) {
    var page by remember(club.id) { mutableStateOf<FootballDataApi.TeamPage?>(null) }
    var crest by remember(club.id) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(club.id) { mutableStateOf(true) }
    var photos by remember(club.id) { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    LaunchedEffect(club.id) {
        loading = true
        page = null
        photos = emptyMap()
        crest = FootballDataApi.image(club.logo, crest = true)
        val loaded = FootballDataApi.teamPage(club)
        page = loaded
        loading = false
        if (loaded != null) {
            val pictures = HashMap<String, Bitmap>()
            for (player in loaded.squad.take(14)) {
                val url = FootballDataApi.photoUrl(player.latin, player.id, player.jersey, "", club.league) ?: continue
                val bitmap = FootballDataApi.image(url) ?: continue
                pictures[player.id] = bitmap
            }
            photos = pictures
        }
    }

    val clubColor = Color(club.color)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, clubColor.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val bitmap = crest
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(clubColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Text(club.abbr, color = clubColor, fontWeight = FontWeight.Bold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = club.persian,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = FootballDataApi.leagueLabel(club.league),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(text = "تیم‌ها", fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
                }
            }

            if (loading) {
                Text(
                    text = "دارم اطلاعات ${club.persian} را می‌گیرم…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (page == null) {
                Text(
                    text = "اطلاعات این تیم الان نیامد. اتصال را چک کن و یک بار دیگر روی تیم بزن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val teamPage = page!!
                if (teamPage.standing.isNotBlank() || teamPage.record.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (teamPage.standing.isNotBlank()) {
                            InfoPill(title = "جایگاه", value = teamPage.standing, color = clubColor)
                        }
                        if (teamPage.record.isNotBlank()) {
                            InfoPill(title = "رکورد", value = teamPage.record, color = clubColor)
                        }
                    }
                }

                Text(
                    text = "بازی بعدی",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val next = teamPage.next
                if (next == null) {
                    Text(
                        text = "بازی بعدی‌ای در برنامه نیست.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FixtureRow(fixture = next, clubColor = clubColor, upcoming = true)
                }

                if (teamPage.results.isNotEmpty()) {
                    Text(
                        text = "نتیجه‌های اخیر",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    for (result in teamPage.results) {
                        FixtureRow(fixture = result, clubColor = clubColor, upcoming = false)
                    }
                }

                if (teamPage.squad.isNotEmpty()) {
                    Text(
                        text = "بازیکنان",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    for (player in teamPage.squad) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(clubColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bitmap = photos[player.id]
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Text(
                                        text = FootballScoreDigits.persian(player.jersey.ifBlank { "-" }),
                                        color = clubColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.persian,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                val latin = FootballNames.display(player.latin)
                                if (latin != player.latin) {
                                    Text(
                                        text = player.latin,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = playerLabel(player.position),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isFavourite) {
                Text(
                    text = "تیم محبوب تو همین است؛ جزیره اول از همه بازی او را می‌آورد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = clubColor,
                    fontWeight = FontWeight.Medium
                )
            } else {
                OutlinedButton(onClick = onMakeFavourite, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(text = "تیم محبوب من", fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** One match line: who, when, and the score once it is played. */
@Composable
private fun FixtureRow(
    fixture: FootballDataApi.Fixture,
    clubColor: Color,
    upcoming: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(clubColor.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (fixture.isHome) "میزبان" else "مهمان",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fixture.opponentPersian,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = if (upcoming) FootballDataApi.kickoffLabel(fixture.dateMillis) else fixture.state,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (fixture.scoreLine.isNotBlank()) {
            Text(
                text = fixture.scoreLine,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun InfoPill(title: String, value: String, color: Color) {
    Box(
        modifier = Modifier
            .width(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/** ESPN spells positions in English; the pages show them in Persian. */
private fun playerLabel(position: String): String = when (position.lowercase()) {
    "g", "goalkeeper" -> "دروازه‌بان"
    "d", "defender" -> "مدافع"
    "m", "midfielder" -> "هافبک"
    "f", "forward", "attacker" -> "مهاجم"
    else -> position
}

/** Latin digits as Persian ones, for the numbers this page prints on its own. */
private object FootballScoreDigits {
    private val PERSIAN = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun persian(value: String): String = buildString(value.length) {
        for (character in value) {
            if (character in '0'..'9') append(PERSIAN[character - '0']) else append(character)
        }
    }
}
