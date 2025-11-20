package student.projects.sportriviaapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth

class SporTriviaFirebaseMessagingService : FirebaseMessagingService() {
    private val TAG = "FirebaseMsgService"
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New token: $token")
        val uid = auth.currentUser?.uid
        if (uid != null) {
            val data = mapOf("fcmToken" to token)
            firestore.collection("users").document(uid).update(data)
                .addOnSuccessListener { Log.d(TAG, "Token updated in user doc") }
                .addOnFailureListener { e ->
                    firestore.collection("users").document(uid).set(data)
                        .addOnSuccessListener { Log.d(TAG, "Token set in user doc") }
                        .addOnFailureListener { ex ->
                            Log.e(
                                TAG, "Failed to set token: ${ex.message}"
                            )
                        }
                }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "From: ${remoteMessage.from}")

        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "SporTrivia"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"]
        ?: "You have a new notification"

        saveNotificationToFirestore(title, body)
        sendNotification(title, body)
    }

    private fun saveNotificationToFirestore(title: String, body: String) {
        val uid = auth.currentUser?.uid
        val notif = hashMapOf(
            "title" to title,
            "body" to body,
            "timestamp" to com.google.firebase.Timestamp.now(),
            "read" to false
        )
        if (uid != null) {
            firestore.collection("users").document(uid).collection("notifications").add(notif)
                .addOnSuccessListener { Log.d(TAG, "Notification saved to Firestore") }
                .addOnFailureListener { e ->
                    Log.e(
                        TAG, "Failed to save notification: ${e.message}"
                    )
                }
        } else {
            firestore.collection("notifications_global").add(notif)
        }
    }

    private fun sendNotification(title: String, messageBody: String) {
        val channelId = "sportrivia_notifications"
        val intent = Intent(this, NotificationsActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notificationBuilder = NotificationCompat.Builder(this, channelId).setContentTitle(title)
            .setContentText(messageBody).setAutoCancel(true)
            .setSmallIcon(R.drawable.ic_notification)
            .setSound(defaultSoundUri).setContentIntent(pendingIntent)

        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "SporTrivia Notifications", NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }
}
