/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (live score card, goal celebration, player cards) © DiazLand.
 */

package com.agupta07505.smartisland.util

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.FootballScore

/**
 * The goal notification in the shade: the scorer's picture as a big picture, his name, the minute and the club.
 *
 * The island card only exists while the screen is on and the overlay runs, so this is the way a goal reaches someone
 * whose phone is in a pocket. It goes through the normal notification pipeline, which means the app's own notification
 * listener sees it too and can draw it on the island.
 */
object FootballGoalNotifier {

    private const val TAG = "FootballGoalNotifier"
    private const val CHANNEL_ID = "diazland_goals"
    private const val CHANNEL_NAME = "گل‌های DiazLand"
    private const val NOTIFICATION_ID = 7_841_002

    @SuppressLint("MissingPermission", "NotificationPermission")
    fun notifyGoal(context: Context, score: FootballScore) {
        val player = score.goalPlayerPersian.ifBlank { score.goalPlayerLatin }
        if (player.isBlank()) return
        // The user can refuse notifications, so nothing is posted unless the permission is actually there.
        if (!canPost(context)) return
        runCatchingLogged(TAG, "Goal notification failed") {
            ensureChannel(context)
            val title = buildString {
                append("⚽ گل!")
                if (score.scoringClub().isNotBlank()) append(" ${score.scoringClub()}")
            }
            val text = buildString {
                append(player)
                if (score.goalMinuteText.isNotBlank()) append(" — دقیقهٔ ${FootballScore.persianDigits(score.goalMinuteText)}")
                if (score.goalKindLabel.isNotBlank()) append(" (${score.goalKindLabel})")
                if (score.goalAssistPersian.isNotBlank()) append(" | پاس گل: ${score.goalAssistPersian}")
            }
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent().setClassName(context.packageName, "com.agupta07505.smartisland.MainActivity")
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_smart_island)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
            val photo = score.goalPhoto
            if (photo != null) {
                builder.setLargeIcon(photo)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(photo)
                        .bigLargeIcon(null as Bitmap?)
                        .setSummaryText(text)
                )
            } else {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(text))
            }
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        }
    }

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "اسم گل‌زن و عکسش، لحظه‌ای که توپی وارد دروازه می‌شه"
            enableVibration(false)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }
}
