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
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.ImageView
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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class LeaderboardActivity : AppCompatActivity() {
    private lateinit var recyclerLeaderboard: RecyclerView
    private lateinit var adapter: LeaderboardAdapter
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerRank: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvPlayerLDPoints: TextView
    private lateinit var tvPlayerProfile: ImageView

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.leaderboard)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutLeaderboard)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        recyclerLeaderboard = findViewById(R.id.recyclerLeaderboard)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerRank = findViewById(R.id.playerRank)
        tvPlayerLDPoints = findViewById(R.id.playerLDPoints)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)
        recyclerLeaderboard.layoutManager = LinearLayoutManager(this)
        adapter = LeaderboardAdapter(emptyList())
        recyclerLeaderboard.adapter = adapter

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

                Glide.with(tvPlayerProfile.context).load(photoUri ?: R.drawable.ic_profile)
                    .placeholder(R.drawable.ic_profile).circleCrop().into(tvPlayerProfile)
            } else {
                Log.d("LeaderboardActivity", "No Google account found")
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val intent = Intent(this@LeaderboardActivity, HomeActivity::class.java)
                startActivity(intent)
                finish()
            }
        })

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchLeaderboard()
            fetchUserProfile()
            loadTotalScore()
        }
        createNotificationChannel()
        setupBottomNavigation()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "leaderboards", "Leaderboards", NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun setupBottomNavigation() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationBar)
        bottomNav.selectedItemId = R.id.nav_leaderboards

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
                    true
                }

                R.id.nav_settings -> {
                    if (this !is SettingsActivity) {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                        finish()
                    }
                    true
                }

                R.id.nav_profile -> {
                    if (this !is ProfileActivity) {
                        startActivity(Intent(this, ProfileActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                        finish()
                    }
                    true
                }

                else -> false
            }
        }
    }


    private fun fetchLeaderboard() {
        firestore.collection("users")
            .orderBy("totalScore", com.google.firebase.firestore.Query.Direction.DESCENDING).get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.isEmpty) {
                    val players = mutableListOf<LeaderboardPlayer>()
                    var rank = 1
                    for (document in snapshot.documents) {
                        val name = document.getString("displayName") ?: document.getString("email")
                        ?: "Player"
                        val points = document.getLong("totalScore") ?: 0
                        players.add(LeaderboardPlayer(name, points, rank))
                        rank++
                    }
                    adapter = LeaderboardAdapter(players)
                    recyclerLeaderboard.adapter = adapter

                    updateCurrentPlayerRank(players)
                }
            }.addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load leaderboard. Ensure you are online. If error persists, contact the SporTriva Support Team", Toast.LENGTH_SHORT)
                    .show()
            }
    }

    private fun updateCurrentPlayerRank(players: List<LeaderboardPlayer>) {
        val currentUid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(currentUid).get().addOnSuccessListener { doc ->
            if (doc.exists()) {
                val totalScore = doc.getLong("totalScore") ?: 0

                val rank = (totalScore / 500 + 1)
                tvPlayerLDPoints.text = "$totalScore"
                tvPlayerRank.text = "$rank"
            }
        }
    }

    //Fetch user data from friebase
    private fun fetchUserProfile() {
        val user = auth.currentUser ?: return
        val uid = user.uid

        val userDocRef = firestore.collection("users").document(uid)
        userDocRef.get().addOnSuccessListener { document ->
            if (document != null && document.exists()) {
                val displayName = document.getString("displayName") ?: user.displayName ?: "Player"
                val photoBase64 = document.getString("photoBase64")

                tvPlayerName.text = displayName

                val photoUriToLoad =
                    if (!photoBase64.isNullOrEmpty() && !photoBase64.startsWith("http")) {
                        base64ToUri(photoBase64)
                    } else {
                        user.photoUrl
                    }

                if (!isFinishing && !isDestroyed) {
                    Glide.with(this)
                        .load(photoUriToLoad ?: R.drawable.ic_profile)
                        .placeholder(R.drawable.ic_profile).circleCrop().into(tvPlayerProfile)
                }
            }
        }.addOnFailureListener {
            Log.e("LeaderboardActivity", "Failed to fetch user profile", it)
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
                tvPlayerLDPoints.text = "$totalScore"
                val rank = (totalScore / 500 + 1)
                tvPlayerRank.text = "$rank"
            } else {
                tvPlayerLDPoints.text = "0"
                tvPlayerRank.text = "1"
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load score", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        fetchLeaderboard()
        fetchUserProfile()
        loadTotalScore()
        findViewById<BottomNavigationView>(R.id.bottomNavigationBar)?.selectedItemId =
            R.id.nav_leaderboards
    }

    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }
}