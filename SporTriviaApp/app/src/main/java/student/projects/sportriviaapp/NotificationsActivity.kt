package student.projects.sportriviaapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class NotificationsActivity : AppCompatActivity() {

    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var imgPlayerProfile: ImageView
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private lateinit var adapter: NotificationAdapter
    private var notificationsListener: ListenerRegistration? = null
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.notifications)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutNotifications)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        val recyclerView: RecyclerView = findViewById(R.id.recyclerNotifications)

        val items = mutableListOf<NotificationAdapter.NotificationItem>()
        adapter = NotificationAdapter(items)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        imgPlayerProfile = findViewById(R.id.imgPlayerProfile)

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            imgPlayerProfile.setImageResource(R.drawable.ic_profile)
        } else {
            val account: GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)

            if (account != null) {
                val name = account.displayName ?: "Player"
                val photoUri: Uri? = account.photoUrl

                tvPlayerName.text = name

                if (photoUri != null) {
                    Glide.with(this).load(photoUri).placeholder(R.drawable.ic_profile).circleCrop()
                        .into(imgPlayerProfile)
                }
            } else {
                Log.d("NotificationsActivity", "No Google account found")
            }
        }
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
        }

        startNotificationsListener()
    }

    private fun startNotificationsListener() {
        val uid = auth.currentUser?.uid ?: return
        val notificationsRef =
            firestore.collection("users").document(uid).collection("notifications")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(50)
        notificationsListener?.remove()

        notificationsListener = notificationsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e("NotificationsActivity", "Listener error: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot != null) {
                for (dc in snapshot.documentChanges) {
                    when (dc.type) {
                        com.google.firebase.firestore.DocumentChange.Type.ADDED -> {
                            val doc = dc.document
                            val title = doc.getString("title") ?: "Notification"
                            val body = doc.getString("body") ?: ""
                            val ts = doc.getTimestamp("timestamp")?.seconds
                                ?: System.currentTimeMillis() / 1000
                            adapter.addAtTop(NotificationAdapter.NotificationItem(title, body, ts))
                        }

                        com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                        }
                        com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                        }
                    }
                }
            }
        }
    }

    private fun fetchUserProfile() {
        val user = auth.currentUser ?: return
        val uid = user.uid

        val userDocRef = firestore.collection("users").document(uid)
        userDocRef.get().addOnSuccessListener { document ->
            if (document != null && document.exists()) {
                val displayName = document.getString("displayName") ?: user.displayName ?: ""
                val photoBase64 = document.getString("photoBase64")

                tvPlayerName.text = displayName

                val photoUriToLoad =
                    if (!photoBase64.isNullOrEmpty() && !photoBase64.startsWith("http")) {
                        base64ToUri(photoBase64)
                    } else {
                        user.photoUrl
                    }

                Glide.with(this).load(photoUriToLoad ?: R.drawable.ic_profile)
                    .placeholder(R.drawable.ic_profile).circleCrop().into(imgPlayerProfile)
            }
        }
    }

    private fun base64ToUri(base64Str: String): Uri? {
        return try {
            val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)

            val file = File(cacheDir, "temp_profile_${System.currentTimeMillis()}.jpg")
            val fos = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, fos)
            fos.flush()
            fos.close()

            androidx.core.content.FileProvider.getUriForFile(
                this, "$packageName.provider", file
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun loadTotalScore() {
        val user = auth.currentUser ?: return
        val userDoc = firestore.collection("users").document(user.uid)

        userDoc.get().addOnSuccessListener { document ->
            if (document.exists()) {
                val totalScore = document.getLong("totalScore") ?: 0
                tvPlayerPoints.text = getString(R.string.total_points, totalScore)
            } else {
                tvPlayerPoints.text = getString(R.string.total_points, 0)
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load score", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        fetchUserProfile()
        loadTotalScore()
        startNotificationsListener()
    }

    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onDestroy() {
        notificationsListener?.remove()
        super.onDestroy()
    }

    fun onBackButtonClick(view: View) {
        finish()
    }
}