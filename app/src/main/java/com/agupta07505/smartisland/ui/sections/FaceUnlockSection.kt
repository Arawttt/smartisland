/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.glass.Card
import com.agupta07505.smartisland.util.FaceUnlockLog
import com.agupta07505.smartisland.util.FaceUnlockLogEvent
import com.agupta07505.smartisland.util.FaceUnlockMode
import com.agupta07505.smartisland.util.ShizukuManager
import com.agupta07505.smartisland.util.UnlockType
import com.agupta07505.smartisland.util.UnlockTypeTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FaceUnlockSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capturing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var captureText by remember { mutableStateOf<String?>(null) }
    val mode = FaceUnlockMode.fromId(settings.faceUnlockMode)
    val lastUnlock by UnlockTypeTracker.last.collectAsState()

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val text = captureText
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
                }.getOrDefault(false)
            }
            Toast.makeText(context, if (ok) "داده ثبت شد" else "ذخیره ناموفق بود", Toast.LENGTH_LONG).show()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "باز کردن با Face ID",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "چه چیزی بعد از اسکن تیک می‌زند. «فقط باز کردن با چهره» گزارش سیستم را از طریق Shizuku می‌خواند و به " +
                    "خط موفقیت باز کردن چهره در گوشی به‌همراه خود باز شدن نیاز دارد. بدون Shizuku فقط «هر باز کردنی» کار می‌کند.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = lastUnlock?.let {
                    "آخرین باز کردن دیده‌شده در گزارش: ${it.type.label}, " +
                        java.text.DateFormat.getTimeInstance().format(java.util.Date(it.atMillis))
                } ?: "آخرین باز کردن دیده‌شده در گزارش: هیچ‌کدام (به Shizuku و روشن بودن رویداد Face ID نیاز دارد).",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == FaceUnlockMode.FaceOnly,
                    onClick = { scope.launch { repository.setFaceUnlockMode(FaceUnlockMode.FaceOnly.id) } },
                    label = { Text("فقط باز کردن با چهره") }
                )
                FilterChip(
                    selected = mode == FaceUnlockMode.Any,
                    onClick = { scope.launch { repository.setFaceUnlockMode(FaceUnlockMode.Any.id) } },
                    label = { Text("هر باز کردنی") }
                )
            }
            Text(
                text = "ثبت گزارش باز کردن با چهره",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "۱. روی شروع بزنید. ۲. گوشی را قفل کنید، بیدارش کنید و با چهره بازش کنید (یک بار هم با انگشت یا پین). " +
                    "برای ثبت باز کردن یک برنامه، یک برنامه قفل‌شده را باز کنید و با چهره بازش کنید. " +
                    "۳. برگردید و روی توقف بزنید، سپس فایل را ذخیره و ارسال کنید.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!capturing) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            if (!ShizukuManager.hasPermission()) {
                                status = "Shizuku در حال اجرا نیست یا به DiazLand اجازه داده نشده است."
                                return@Button
                            }
                            busy = true
                            scope.launch {
                                val result = ShizukuManager.runShellForOutput(
                                    "log -t ${FaceUnlockLog.CAPTURE_TAG} ${FaceUnlockLog.CAPTURE_MARKER_TEXT}"
                                )
                                busy = false
                                if (result.isSuccess) {
                                    capturing = true
                                    captureText = null
                                    status = "در حال ثبت. حالا با چهره باز کنید و برگردید."
                                } else {
                                    status = "شروع نشد: ${result.exceptionOrNull()?.localizedMessage ?: "خطای شل"}"
                                }
                            }
                        }
                    ) { Text("شروع") }
                } else {
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                val result = ShizukuManager.runShellForOutput("logcat -d -v threadtime -b main,system -t 30000")
                                busy = false
                                capturing = false
                                val dump = result.getOrNull()
                                if (dump == null) {
                                    status = "خواندن گزارش ناموفق بود: ${result.exceptionOrNull()?.localizedMessage ?: "خطای شل"}"
                                    return@launch
                                }
                                val lines = FaceUnlockLog.extractCapture(dump)
                                val found = FaceUnlockLog.summarize(lines)
                                val unlocks = FaceUnlockLog.summarizeUnlocks(lines)
                                val unlockSummary = UnlockType.entries.joinToString(" ") {
                                    "${it.name.lowercase()}=${unlocks[it] ?: 0}"
                                }
                                captureText = buildString {
                                    appendLine("Smart Island face unlock capture")
                                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                                    appendLine("Build: ${Build.DISPLAY}")
                                    appendLine(
                                        "Detected: start=${found[FaceUnlockLogEvent.Start] ?: 0} " +
                                            "success=${found[FaceUnlockLogEvent.Success] ?: 0} " +
                                            "failure=${found[FaceUnlockLogEvent.Failure] ?: 0} " +
                                            "ended=${found[FaceUnlockLogEvent.End] ?: 0}"
                                    )
                                    appendLine("Unlock types: $unlockSummary")
                                    appendLine("Lines: ${lines.size} (lines the detector recognised end with <<< what it found)")
                                    appendLine()
                                    lines.forEach { line ->
                                        val note = FaceUnlockLog.annotation(line)
                                        appendLine(if (note == null) line else "$line   <<< $note")
                                    }
                                }
                                status = "Captured ${lines.size} lines. Face: " +
                                    "start ${found[FaceUnlockLogEvent.Start] ?: 0}, success ${found[FaceUnlockLogEvent.Success] ?: 0}, " +
                                    "failure ${found[FaceUnlockLogEvent.Failure] ?: 0}, ended ${found[FaceUnlockLogEvent.End] ?: 0}. " +
                                    "Unlocks: $unlockSummary."
                            }
                        }
                    ) { Text("توقف") }
                }
                OutlinedButton(
                    enabled = captureText != null && !capturing,
                    onClick = { saveLauncher.launch("smartisland_face_unlock_capture.txt") }
                ) { Text("ذخیره داده") }
            }
            status?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun FaceStyleChips(selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == "square_tick",
            onClick = { onSelect("square_tick") },
            label = { Text("بازشده") }
        )
        FilterChip(
            selected = selected != "cutout" && selected != "square_tick",
            onClick = { onSelect("square") },
            label = { Text("ترکیبی") }
        )
        FilterChip(
            selected = selected == "cutout",
            onClick = { onSelect("cutout") },
            label = { Text("بریدگی") }
        )
    }
}
