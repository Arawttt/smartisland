/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.glass.Card
import kotlinx.coroutines.launch

@Composable
fun FaceIdSettingsSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val scope = rememberCoroutineScope()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "سبک انیمیشن صفحه قفل",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FaceStyleChips(
                selected = settings.faceIdStyle,
                onSelect = { style -> scope.launch { repository.setFaceIdStyle(style) } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "انیمیشن اثر انگشت",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = settings.fingerprintAnimationEnabled,
                    onCheckedChange = { value -> scope.launch { repository.setFingerprintAnimationEnabled(value) } }
                )
            }
            Text(
                text = "اسکن اثر انگشت را وقتی گوشی یا قفل یک برنامه با انگشت باز می‌شود پخش می‌کند. " +
                    "خاموش: باز کردن با اثر انگشت، اسکن چهره را بدون آن پایان می‌دهد.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Face ID برنامه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = settings.appFaceIdEnabled,
                    onCheckedChange = { value -> scope.launch { repository.setAppFaceIdEnabled(value) } }
                )
            }
            Text(
                text = "همان اسکن را وقتی قفل یک برنامه (قفل برنامه گوشی) با چهره شما باز می‌شود و گوشی از قبل " +
                    "باز است پخش می‌کند. از گزارش سیستم خوانده می‌شود، پس به Shizuku نیاز دارد. به کلید Face ID صفحه قفل وابسته نیست.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (settings.appFaceIdEnabled) {
                Text(
                    text = "سبک انیمیشن برنامه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FaceStyleChips(
                    selected = settings.appFaceIdStyle,
                    onSelect = { style -> scope.launch { repository.setAppFaceIdStyle(style) } }
                )
            }
        }
    }
}
