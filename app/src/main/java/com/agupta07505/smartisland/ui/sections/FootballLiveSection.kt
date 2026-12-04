/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (live score card, club badges, goal celebration) © DiazLand.
 */
package com.agupta07505.smartisland.ui.sections

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.util.FootballDemoTrigger
import kotlinx.coroutines.launch

/**
 * The football page: what the live scoreboard does, the two switches behind it and the sample card that shows the
 * whole thing without waiting for a real kick-off.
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
                    text = "نتیجه زنده فوتبال",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "امتیاز زندهٔ رئال مادرید، بارسلونا، چلسی و منچستر سیتی، مستقیم از ESPN — بدون کلید و بدون حساب کاربری. کارت خودش روی جزیره بالا می‌آید: در حالت بسته حلقهٔ نشان تیم و امتیاز، باز شده کارت کامل با نشان و رنگ دو تیم، و لحظهٔ گل پالس و بنر گل با لرزش و بوق.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
                ToggleRowItem(
                    searchKey = "np.football_scores_enabled",
                    title = "نتیجه زنده فوتبال",
                    subtitle = "کارت امتیاز روی جزیره، فقط وقتی یکی از این چهار تیم بازی دارد",
                    icon = Icons.Rounded.SportsSoccer,
                    checked = settings.footballScoresEnabled,
                    onCheckedChange = { scope.launch { repository.setFootballScoresEnabled(it) } }
                )
                ToggleRowItem(
                    searchKey = "np.football_goal_sound",
                    title = "جشن گل",
                    subtitle = "لرزش و بوق کوتاه، لحظه‌ای که گلی زده شود",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    checked = settings.footballGoalSound,
                    onCheckedChange = { scope.launch { repository.setFootballGoalSound(it) } }
                )
            }
        }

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
                    text = "نمایش نمونه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "لازم نیست منتظر بازی زنده بمانی. این دکمه یک بازی نمونه (رئال مادرید — بارسلونا) روی جزیره می‌گذارد، پنج ثانیه بعد گلش را می‌زند و جشن گل اجرا می‌شود، بعد خودش پاک می‌شود. گوشی را روشن نگه دار و به بالای صفحه نگاه کن؛ باید جزیره باز شود و کارت را ببینی.",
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
            }
        }
    }
}
