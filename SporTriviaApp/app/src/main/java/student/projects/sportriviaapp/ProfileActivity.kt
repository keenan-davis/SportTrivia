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
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class ProfileActivity : AppCompatActivity() {
    private lateinit var tvDisplayName: TextView
    private lateinit var tvPlayerRank: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvStreak: TextView
    private lateinit var tvProgressionLevel: TextView
    private lateinit var imgProfile: ImageView
    private lateinit var progressionBar: ProgressBar

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.profile)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutProfile)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        tvDisplayName = findViewById(R.id.tvDisplayName)
        tvPlayerRank = findViewById(R.id.txt_your_rank)
        tvPlayerPoints = findViewById(R.id.txt_your_points)
        tvStreak = findViewById(R.id.txtPlayerStreak)
        tvProgressionLevel = findViewById(R.id.txt_progression_level)
        imgProfile = findViewById(R.id.imgPlayerProfile)
        progressionBar = findViewById(R.id.progression_bar)

        imgProfile.setOnClickListener {
            val intent = Intent(this, EditProfileActivity::class.java)
            startActivity(intent)
        }

        val btnBadges: Button = findViewById(R.id.btn_badges)
        btnBadges.setOnClickListener {
            startActivity(Intent(this, BadgesActivity::class.java))
        }

        val btnAchievements: Button = findViewById(R.id.btn_achievements)
        btnAchievements.setOnClickListener {
            startActivity(Intent(this, AchievementsActivity::class.java))
        }

        val btnCareerStats: Button = findViewById(R.id.btn_career_stats)
        btnCareerStats.setOnClickListener {
            startActivity(Intent(this, CareerStatsActivity::class.java))
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val intent = Intent(this@ProfileActivity, HomeActivity::class.java)
                startActivity(intent)
                finish()
            }
        })

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvDisplayName.text = "Player"
            imgProfile.setImageResource(R.drawable.ic_profile)
        }
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
            loadStreak()
            loadFirebaseUser()
        }
        createNotificationChannel()
        setupBottomNavigation()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "profile", "Profile", NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun setupBottomNavigation() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationBar)
        bottomNav.selectedItemId = R.id.nav_profile

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    if (this !is HomeActivity) {
                        startActivity(Intent(this, HomeActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
                        finish()
                    }
                    true
                }

                R.id.nav_leaderboards -> {
                    if (this !is LeaderboardActivity) {
                        startActivity(Intent(this, LeaderboardActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
                        finish()
                    }
                    true
                }

                R.id.nav_profile -> {
                    true
                }

                R.id.nav_settings -> {
                    if (this !is SettingsActivity) {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
                        finish()
                    }
                    true
                }

                else -> false
            }
        }
    }


    private fun loadFirebaseUser() {
        val user = auth.currentUser ?: return
        tvDisplayName.text = user.displayName ?: "Player"

        Glide.with(this).load(user.photoUrl ?: R.drawable.ic_profile)
            .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfile)
    }

    private fun loadStreak() {
        val userId = auth.currentUser?.uid ?: return

        firestore.collection("users").document(userId).get().addOnSuccessListener { doc ->
            val highestStreak = doc.getLong("highestStreak") ?: 0L
            tvStreak.text = "$highestStreak"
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

                tvDisplayName.text = displayName

                val photoUriToLoad =
                    if (!photoBase64.isNullOrEmpty() && !photoBase64.startsWith("http")) {
                        base64ToUri(photoBase64)
                    } else {
                        user.photoUrl
                    }

                Glide.with(this).load(photoUriToLoad ?: R.drawable.ic_profile)
                    .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfile)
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
                tvPlayerPoints.text = "$totalScore"
                val rank = (totalScore / 500 + 1)
                tvPlayerRank.text = "$rank"
                val level = (totalScore / 250 + 1)
                tvProgressionLevel.text = "Level $level"
                val pointsIntoLevel = (totalScore % 250).toInt()
                val progressPercent = (pointsIntoLevel * 100) / 250
                progressionBar.progress = progressPercent
            } else {
                tvPlayerPoints.text = "0"
                tvPlayerRank.text = "1"
                tvProgressionLevel.text = "Level 1"
                progressionBar.progress = 0
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load score", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        fetchUserProfile()
        loadTotalScore()
        loadStreak()
        loadFirebaseUser()
        findViewById<BottomNavigationView>(R.id.bottomNavigationBar)?.selectedItemId =
            R.id.nav_profile
    }

    fun onProfileClick(view: View) {
        startActivity(Intent(this, EditProfileActivity::class.java))
    }

    fun onRankClick(view: View) {
        startActivity(Intent(this, LeaderboardActivity::class.java))
    }
}