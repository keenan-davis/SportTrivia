package student.projects.sportriviaapp

import android.Manifest
import android.content.Context
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object NotiTracker {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var listenerRegistered = false

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun startListening(context: Context) {
        if (listenerRegistered) return

        val uid = auth.currentUser?.uid ?: return

        listenerRegistered = true

        firestore.collection("users").document(uid).addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
            val prefs =
                context.getSharedPreferences("global_notifications", Context.MODE_PRIVATE)

            val totalScore = snapshot.getLong("totalScore") ?: 0
            val gamesPlayed = snapshot.getLong("gamesPlayed") ?: 0
            val highestSingleGameScore = snapshot.getLong("highestSingleGameScore") ?: 0
            val highestStreak = snapshot.getLong("highestStreak") ?: 0
            val lastLevel = prefs.getLong("last_level", 1)
            val lastRank = prefs.getLong("last_rank", 1)

            val level = (totalScore / 250 + 1)
            val rank = (totalScore / 500 + 1)

            if (level > lastLevel) {
                sendLevelUpNotification(context, level)
                prefs.edit().putLong("last_level", level).apply()
            }

            if (rank > lastRank) {
                sendRankUpNotification(context, rank)
                prefs.edit().putLong("last_rank", level).apply()
            }

            if (totalScore >= 1000 && !prefs.getBoolean("ach_total_1000", false)) {
                sendAchievementNotifiction(
                    context,
                    "Achievement Unlocked!",
                    "You scored 1000 points!"
                )
                prefs.edit().putBoolean("ach_total_1000", true).apply()
            }

            if (gamesPlayed >= 10 && !prefs.getBoolean("ach_10_games", false)) {
                sendAchievementNotifiction(
                    context,
                    "Achievement Unlocked!",
                    "You have played 10 games!"
                )
                prefs.edit().putBoolean("ach_10_games", true).apply()
            }

            if (highestStreak >= 10 && !prefs.getBoolean("ach_streak_10", false)) {
                sendAchievementNotifiction(
                    context,
                    "Achievement Unlocked!",
                    "You reached a 10-streak!"
                )
                prefs.edit().putBoolean("ach_streak_10", true).apply()
            }

            if (highestSingleGameScore >= 500 && !prefs.getBoolean("ach_highgame_500", false)) {
                sendAchievementNotifiction(
                    context,
                    "Achievement Unlocked!",
                    "500 points in one game!"
                )
                prefs.edit().putBoolean("ach_highgame_500", true).apply()
            }

            if (rank >= 5 && !prefs.getBoolean("rank_5", false)) {
                sendBadgeNotification(context, "Rank Badge!", "You've reached Rank 5!")
                prefs.edit().putBoolean("rank_5", true).apply()
            }
            if (rank >= 10 && !prefs.getBoolean("rank_10", false)) {
                sendBadgeNotification(context, "Rank Badge!", "You've reached Rank 10!")
                prefs.edit().putBoolean("rank_10", true).apply()
            }

            if (totalScore >= 500 && !prefs.getBoolean("points_500", false)) {
                sendBadgeNotification(context, "Points Badge!", "You scored 500 total points!")
                prefs.edit().putBoolean("points_500", true).apply()
            }
            if (totalScore >= 1000 && !prefs.getBoolean("points_1000", false)) {
                sendBadgeNotification(context, "Points Badge!", "You scored 1000 total points!")
                prefs.edit().putBoolean("points_1000", true).apply()
            }

            if (level >= 5 && !prefs.getBoolean("level_5", false)) {
                sendBadgeNotification(context, "Level Badge!", "You've reached Level 5!")
                prefs.edit().putBoolean("level_5", true).apply()
            }
            if (level >= 10 && !prefs.getBoolean("level_10", false)) {
                sendBadgeNotification(context, "Level Badge!", "You've reached Level 10!")
                prefs.edit().putBoolean("level_10", true).apply()
            }

            if (highestStreak >= 5 && !prefs.getBoolean("streak_5", false)) {
                sendBadgeNotification(context, "Streak Badge!", "You've reached a 5-game streak!")
                prefs.edit().putBoolean("streak_5", true).apply()
            }
            if (highestStreak >= 10 && !prefs.getBoolean("streak_10", false)) {
                sendBadgeNotification(context, "Streak Badge!", "You've reached a 10-game streak!")
                prefs.edit().putBoolean("streak_10", true).apply()
            }
        }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun sendLevelUpNotification(context: Context, level: Long) {
        val builder =
            NotificationCompat.Builder(context, "career_stats").setSmallIcon(R.drawable.ic_logo)
                .setContentTitle("Level Up!")
                .setContentText("Congratulations! You Leveled up to Level $level! 🎉")
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)

        NotificationManagerCompat.from(context)
            .notify(System.currentTimeMillis().toInt(), builder.build())
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun sendRankUpNotification(context: Context, rank: Long) {
        val builder =
            NotificationCompat.Builder(context, "career_stats").setSmallIcon(R.drawable.ic_logo)
                .setContentTitle("Rank Up!")
                .setContentText("Congratulations! You Ranked up to Rank $rank! 🎉")
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)

        NotificationManagerCompat.from(context)
            .notify(System.currentTimeMillis().toInt(), builder.build())
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun sendAchievementNotifiction(context: Context, title: String, message: String) {
        val builder =
            NotificationCompat.Builder(context, "achievements").setSmallIcon(R.drawable.ic_logo)
                .setContentTitle(title).setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)

        NotificationManagerCompat.from(context)
            .notify(System.currentTimeMillis().toInt(), builder.build())
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun sendBadgeNotification(context: Context, title: String, message: String) {
        val builder = NotificationCompat.Builder(context, "badges")
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        NotificationManagerCompat.from(context)
            .notify(System.currentTimeMillis().toInt(), builder.build())
    }
}