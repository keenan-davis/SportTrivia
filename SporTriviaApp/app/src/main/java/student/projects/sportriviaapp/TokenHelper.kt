package student.projects.sportriviaapp

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object TokenHelper {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    fun saveTokenToFirestore(context: Context, token: String) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Log.d("TokenHelper", "No user signed in; cannot save fcm token")
            return
        }

        val data = mapOf("fcmToken" to token)
        firestore.collection("users")
            .document(uid)
            .set(data, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener { Log.d("TokenHelper", "FCM token saved") }
            .addOnFailureListener { e -> Log.e("TokenHelper", "Failed to save token", e) }
    }
}
