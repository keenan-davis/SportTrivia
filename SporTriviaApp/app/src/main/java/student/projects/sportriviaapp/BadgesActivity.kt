package student.projects.sportriviaapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class BadgesActivity : AppCompatActivity() {
    private lateinit var rankBadge1: ImageView
    private lateinit var rankBadge2: ImageView
    private lateinit var pointsBadge1: ImageView
    private lateinit var pointsBadge2: ImageView
    private lateinit var levelBadge1: ImageView
    private lateinit var levelBadge2: ImageView
    private lateinit var streakBadge1: ImageView
    private lateinit var streakBadge2: ImageView
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvPlayerProfile: ImageView

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.badges)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutBadges)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)

        rankBadge1 = findViewById(R.id.rankBadge1)
        rankBadge2 = findViewById(R.id.rankBadge2)
        pointsBadge1 = findViewById(R.id.pointsBadge1)
        pointsBadge2 = findViewById(R.id.pointsBadge2)
        levelBadge1 = findViewById(R.id.levelBadge1)
        levelBadge2 = findViewById(R.id.levelBadge2)
        streakBadge1 = findViewById(R.id.streakBadge1)
        streakBadge2 = findViewById(R.id.streakBadge2)

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            tvPlayerProfile.setImageResource(R.drawable.ic_profile)
        } else {

            val account: GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)
            if (account != null) {
                val name = account.displayName ?: "Player"
                val photoUri: Uri? = account.photoUrl
                tvPlayerName.text = name

                if (photoUri != null) {
                    Glide.with(this).load(photoUri).placeholder(R.drawable.ic_profile).circleCrop()
                        .into(tvPlayerProfile)
                }
            } else {
                Log.d("BadgesActivity", "No Google account found")
            }
        }

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            loadBadges()
            loadTotalScore()
            fetchUserProfile()
        }
    }

    //Getting badges with user data
    private fun loadBadges() {
        val uid = auth.currentUser?.uid ?: return

        firestore.collection("users").document(uid).get().addOnSuccessListener { document ->
            if (document != null && document.exists()) {
                val totalScore = document.getLong("totalScore") ?: 0
                val rank = totalScore / 500 + 1
                val level = totalScore / 250 + 1
                val highestStreak = document.getLong("highestStreak") ?: 0

                rankBadge1.setImageResource(if (rank >= 5) R.drawable.ic_rank_1 else R.drawable.ic_lock)
                rankBadge2.setImageResource(if (rank >= 10) R.drawable.ic_rank_2 else R.drawable.ic_lock)
                pointsBadge1.setImageResource(if (totalScore >= 500) R.drawable.ic_points_1 else R.drawable.ic_lock)
                pointsBadge2.setImageResource(if (totalScore >= 1000) R.drawable.ic_points_2 else R.drawable.ic_lock)
                levelBadge1.setImageResource(if (level >= 5) R.drawable.ic_level_1 else R.drawable.ic_lock)
                levelBadge2.setImageResource(if (level >= 10) R.drawable.ic_level_2 else R.drawable.ic_lock)
                if (highestStreak >= 5) {
                    val streakBadge1Lock = findViewById<ImageView>(R.id.streakBadge1Locked)
                    streakBadge1Lock.visibility = View.GONE
                    val streakBadge1View = findViewById<ImageView>(R.id.streakBadge1)
                    streakBadge1View.visibility = View.VISIBLE
                } else {
                    val streakBadge1Lock = findViewById<ImageView>(R.id.streakBadge1Locked)
                    streakBadge1Lock.visibility = View.VISIBLE
                    val streakBadge1View = findViewById<ImageView>(R.id.streakBadge1)
                    streakBadge1View.visibility = View.GONE
                }
                if (highestStreak >= 10) {
                    val streakBadge2Lock = findViewById<ImageView>(R.id.streakBadge2Locked)
                    streakBadge2Lock.visibility = View.GONE
                    val streakBadge2View = findViewById<ImageView>(R.id.streakBadge2)
                    streakBadge2View.visibility = View.VISIBLE
                } else {
                    val streakBadge2Lock = findViewById<ImageView>(R.id.streakBadge2Locked)
                    streakBadge2Lock.visibility = View.VISIBLE
                    val streakBadge2View = findViewById<ImageView>(R.id.streakBadge2)
                    streakBadge2View.visibility = View.GONE
                }
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load badges", Toast.LENGTH_SHORT).show()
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
                    .placeholder(R.drawable.ic_profile).circleCrop().into(tvPlayerProfile)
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
    }

    fun onBackButtonClick(view: View) {
        finish()
    }

    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }
}