/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (live score card, club badges, goal celebration) © DiazLand.
 */
package com.agupta07505.smartisland.ui.sections

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.expanded.CELEBRATION_ANIMATIONS
import com.agupta07505.smartisland.ui.search.searchAnchor
import com.agupta07505.smartisland.util.FootballDemoTrigger
import kotlinx.coroutines.launch

/**
 * The football page: what the live scoreboard does, every switch and choice behind it, and the sample card that shows
 * the whole thing without waiting for a real kick-off. The four club pages live in [FootballTeamsSection].
 */
@Composable
fun FootballLiveSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FootballCard {
            Text(
                text = "نتیجه زنده فوتبال",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "امتیاز زندهٔ رئال مادرید، بارسلونا، چلسی و منچستر سیتی، مستقیم از ESPN — بدون کلید و بدون حساب کاربری. کارت خودش روی جزیره بالا می‌آید: در حالت بسته حلقهٔ نشان تیم و امتیاز، باز شده کارت کامل با نشان و رنگ دو تیم، و لحظهٔ گل عکس و نام گل‌زن با انیمیشن جشن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            ToggleRowItem(
                searchKey = "np.football_scores_enabled",
                title = "نتیجه زنده فوتبال",
                subtitle = "کارت امتیاز روی جزیره، فقط وقتی یکی از تیم‌های دنبال‌شده بازی دارد",
                icon = Icons.Rounded.SportsSoccer,
                checked = settings.footballScoresEnabled,
                onCheckedChange = { scope.launch { repository.setFootballScoresEnabled(it) } }
            )
            ToggleRowItem(
                searchKey = "np.football_goal_sound",
                title = "صدای جشن گل",
                subtitle = "بوق کوتاه، لحظه‌ای که گلی زده شود",
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                checked = settings.footballGoalSound,
                onCheckedChange = { scope.launch { repository.setFootballGoalSound(it) } }
            )
            ToggleRowItem(
                searchKey = "np.football_vibrate",
                title = "لرزش جشن گل",
                subtitle = "یک لرزش کوتاه همراه کارت گل",
                icon = Icons.Rounded.Vibration,
                checked = settings.footballVibrate,
                onCheckedChange = { scope.launch { repository.setFootballVibrate(it) } }
            )
        }

        FootballCard {
            Text(
                text = "کارت گل",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "گل که زده شود، روی جزیره کارتی می‌آید با عکس گل‌زن، نامش، دقیقهٔ گل، نتیجه و رنگ تیم گل‌زن. اگر دو گل پشت سر هم زده شود، یکی‌یکی و روی صف نشان داده می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            ChoiceRowItem(
                searchKey = "np.football_animation",
                title = "انیمیشن جشن",
                subtitle = "پنج حالت آماده؛ هر کدام را بزنی همان روی کارت گل اجرا می‌شود",
                icon = Icons.Rounded.Palette,
                options = CELEBRATION_ANIMATIONS,
                selectedIndex = settings.footballAnimation,
                onSelect = { scope.launch { repository.setFootballAnimation(it) } }
            )
            ChoiceRowItem(
                searchKey = "np.football_card_seconds",
                title = "مدت نمایش کارت گل",
                subtitle = "چند ثانیه روی جزیره بماند، بعد به نتیجهٔ بازی برگردد",
                icon = Icons.Rounded.Timer,
                options = listOf("۵ ثانیه", "۸ ثانیه", "۱۲ ثانیه", "۲۰ ثانیه"),
                selectedIndex = CARD_SECONDS.indexOf(settings.footballCardSeconds).coerceAtLeast(0),
                onSelect = { scope.launch { repository.setFootballCardSeconds(CARD_SECONDS[it]) } }
            )
            ToggleRowItem(
                searchKey = "np.football_cards_subs",
                title = "کارت زرد، قرمز و تعویض",
                subtitle = "این‌ها هم به‌جای کارت گل، کوتاه روی جزیره نشان داده شوند",
                icon = Icons.Rounded.SwapVert,
                checked = settings.footballCardsAndSubs,
                onCheckedChange = { scope.launch { repository.setFootballCardsAndSubs(it) } }
            )
            ToggleRowItem(
                searchKey = "np.football_champions_style",
                title = "اسکوربورد لیگ‌ها",
                subtitle = "بازی‌های لیگ قهرمانان، لیگ برتر انگلیس و لالیگا با طرح و انیمیشن گل خودِ مسابقات نشان داده شوند",
                icon = Icons.Rounded.EmojiEvents,
                checked = settings.footballChampionsStyle,
                onCheckedChange = { scope.launch { repository.setFootballChampionsStyle(it) } }
            )
        }

        FootballCard {
            Text(
                text = "اعلان بیرون اپ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "کارت گل روی جزیره می‌آید؛ اگر بخواهی همان لحظه در نوار اعلان گوشی هم می‌آید، با عکس گل‌زن. حتی وقتی اپ بسته است.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            ToggleRowItem(
                searchKey = "np.football_notify_outside",
                title = "اعلان گل در نوار اعلان",
                subtitle = "اعلان گوشی با عکس گل‌زن، بیرون از اپ",
                icon = Icons.Rounded.NotificationsActive,
                checked = settings.footballNotifyOutside,
                onCheckedChange = { scope.launch { repository.setFootballNotifyOutside(it) } }
            )
            ToggleRowItem(
                searchKey = "np.football_only_favourite",
                title = "فقط گل‌های تیم محبوب",
                subtitle = "برای سه تیم دیگر اعلان نیاید، فقط جزیره",
                icon = Icons.Rounded.Star,
                checked = settings.footballNotifyOnlyFavourite,
                onCheckedChange = { scope.launch { repository.setFootballNotifyOnlyFavourite(it) } }
            )
        }

        FootballCard {
            Text(
                text = "نمایش نمونه",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "لازم نیست منتظر بازی زنده بمانی. این دکمه یک بازی نمونه (رئال مادرید — بارسلونا) روی جزیره می‌گذارد، پنج ثانیه بعد گلش را می‌زند و جشن گل با انیمیشن انتخابی‌ات اجرا می‌شود، بعد خودش پاک می‌شود. گوشی را روشن نگه دار و به بالای صفحه نگاه کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            Button(
                onClick = {
                    val started = FootballDemoTrigger.fire()
                    Toast.makeText(
                        context,
                        if (started) "کارت نمونه روی جزیره آمد" else "اول جزیره را روشن کن، بعد دوباره بزن",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("نمایش کارت نمونه روی جزیره")
            }
            Text(
                text = "یا مستقیم یک لحظه را ببین: کارت گل با طرح و انیمیشن لیگ تیم منتخبت، یک شب لیگ قهرمانان، یا کارت زرد و تعویض. عوض کردن تیم منتخب، لیگ نمونه را هم عوض می‌کند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val started = FootballDemoTrigger.fireGoal(settings.footballFavouriteTeam, "")
                        Toast.makeText(
                            context,
                            if (started) "کارت گل نمونه آمد" else "اول جزیره را روشن کن، بعد دوباره بزن",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("گل نمونه", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val started = FootballDemoTrigger.fireGoal(
                            settings.footballFavouriteTeam,
                            "",
                            com.agupta07505.smartisland.util.FootballDataApi.CHAMPIONS_LEAGUE
                        )
                        Toast.makeText(
                            context,
                            if (started) "گل نمونه با طرح چمپیونز لیگ آمد" else "اول جزیره را روشن کن، بعد دوباره بزن",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("گل چمپیونز لیگ", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = {
                        val started = FootballDemoTrigger.fireEvent(settings.footballFavouriteTeam, "yellow")
                        Toast.makeText(
                            context,
                            if (started) "کارت زرد نمونه آمد" else "اول جزیره را روشن کن، بعد دوباره بزن",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("کارت زرد نمونه", fontSize = 12.sp)
                }
            }
        }
    }
}

private val CARD_SECONDS = listOf(5, 8, 12, 20)

/** One card of the football page, so every block looks the same. */
@Composable
private fun FootballCard(content: @Composable () -> Unit) {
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
            content()
        }
    }
}

/** A row of pickable pills: the chosen one is filled, the rest are outlined. */
@Composable
private fun ChoiceRowItem(
    searchKey: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .searchAnchor(searchKey),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 14.sp
                )
            }
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        for (row in options.indices.toList().chunked(3)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (index in row) {
                    val selected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(index) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selected) {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Rounded.SportsSoccer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                        }
                        Text(
                            text = options[index],
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                if (row.size < 3) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight((3 - row.size).toFloat()))
                }
            }
        }
    }
}
