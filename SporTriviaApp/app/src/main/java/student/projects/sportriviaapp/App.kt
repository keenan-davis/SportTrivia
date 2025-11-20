//References:
//Notications: Android Studio Developers. (2025). Create a notification. https://developer.android.com/develop/ui/views/notifications/build-notification. [Accessed 15 November 2025].

package student.projects.sportriviaapp

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresPermission

class App : Application() {
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onCreate() {
        super.onCreate()
        NotiTracker.startListening(this)
        createGlobalNotificationChannel(this)
    }

    private fun createGlobalNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "global_notifications",
                "Global Notifications",
                NotificationManager.IMPORTANCE_HIGH
            )
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

}
