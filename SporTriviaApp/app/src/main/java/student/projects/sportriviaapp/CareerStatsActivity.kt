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
import android.widget.ProgressBar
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


class CareerStatsActivity : AppCompatActivity() {

    private lateinit var tvCorrectAnswers: TextView
    private lateinit var tvWrongAnswers: TextView
    private lateinit var tvHintsUsed: TextView
    private lateinit var tvRandomAnswers: TextView
    private lateinit var tvHighestStreak: TextView
    private lateinit var tvRank: TextView
    private lateinit var tvProgressLevel: TextView
    private lateinit var progressionBar: ProgressBar
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvTotalPoints: TextView
    private lateinit var tvPlayerProfile: ImageView

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.career_stats)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutCareerStats)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }


        tvCorrectAnswers = findViewById(R.id.txtCorrectAnswers)
        tvWrongAnswers = findViewById(R.id.txtWrongAnswers)
        tvHintsUsed = findViewById(R.id.txtHintsUsed)
        tvRandomAnswers = findViewById(R.id.txtRandomAnswers)
        tvHighestStreak = findViewById(R.id.txtHighestStreak)
        tvRank = findViewById(R.id.txtRank)
        tvProgressLevel = findViewById(R.id.txtProgressLevel)
        progressionBar = findViewById(R.id.progressionBar)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvTotalPoints = findViewById(R.id.txtTotalPoints)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)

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
                Log.d("CareerStatsActivity", "No Google Account Found")
            }
        }

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchCareerStats()
            fetchUserProfile()
            loadTotalScore()
        }
    }

    private fun fetchCareerStats() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show()
            return
        }

        firestore.collection("users").document(uid).get().addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val displayName = doc.getString("displayName") ?: "Player"
                    val photoUrl = doc.getString("photoUrl")
                    val totalPoints = doc.getLong("totalScore") ?: 0
                    val highestStreak = doc.getLong("highestStreak") ?: 0
                    val correctAnswers = doc.getLong("correctAnswers") ?: 0
                    val wrongAnswers = doc.getLong("wrongAnswers") ?: 0
                    val hintsUsed = doc.getLong("hintsUsed") ?: 0
                    val randomAnswers = doc.getLong("randomAnswers") ?: 0

                    tvPlayerName.text = displayName
                    Glide.with(this).load(photoUrl ?: R.drawable.ic_profile)
                        .placeholder(R.drawable.ic_profile).circleCrop().into(tvPlayerProfile)

                    tvCorrectAnswers.text = "$correctAnswers"
                    tvWrongAnswers.text = "$wrongAnswers"
                    tvHintsUsed.text = "$hintsUsed"
                    tvRandomAnswers.text = "$randomAnswers"
                    tvHighestStreak.text = "$highestStreak"
                    tvTotalPoints.text = "$totalPoints"

                    val rank = (totalPoints / 500 + 1)
                    val level = (totalPoints / 250 + 1)
                    val pointsIntoLevel = (totalPoints % 250).toInt()
                    val progressPercent = (pointsIntoLevel * 100) / 250

                    tvRank.text = "$rank"
                    tvProgressLevel.text = "$level"
                    progressionBar.progress = progressPercent
                } else {
                    Toast.makeText(this, "No career data found", Toast.LENGTH_SHORT).show()
                }
            }.addOnFailureListener {
                Toast.makeText(this, "Failed to load stats", Toast.LENGTH_SHORT).show()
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
        fetchCareerStats()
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
