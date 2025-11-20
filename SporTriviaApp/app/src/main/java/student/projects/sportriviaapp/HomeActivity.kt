//<!--Reference:-->
//<!--Animations: Android Studio Developers. (2025). Introduction to animations. https://developer.android.com/develop/ui/views/animations/overview. [Accessed 17 November 2025].-->

package student.projects.sportriviaapp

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
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import student.projects.sportriviaapp.sportapi.SportsApiService
import java.io.File
import java.io.FileOutputStream

class HomeActivity : AppCompatActivity() {

    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerProfile: ImageView
    private lateinit var tvPlayerPoints: TextView

    private var photoUrl: String? = null

    private var backPressedTime: Long = 0
    private val backPressThreshold = 2000L // 2 seconds

    //Firebase
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false
    private lateinit var apiService: SportsApiService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.home)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutHome)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        isOffline = sharedPref.getBoolean("isOffline", false)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)
        tvPlayerPoints = findViewById(R.id.playerPoints)

        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            tvPlayerProfile.setImageResource(R.drawable.ic_profile)
            findViewById<TextView>(R.id.tvGoOnline).visibility = View.GONE
        } else {
            setupOnlineUser()
        }

        tvPlayerProfile.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.putExtra("name", tvPlayerName.text.toString())
            intent.putExtra("photoUrl", photoUrl)
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnChooseQuiz).setOnClickListener {
            startActivity(Intent(this, QuizCatalogActivity::class.java))

        }

        //Bottom navigation bar
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationBar)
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

                R.id.nav_profile -> {
                    if (this !is ProfileActivity) {
                        startActivity(Intent(this, ProfileActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                        finish()
                    }
                    true
                }

                R.id.nav_leaderboards -> {
                    startActivity(Intent(this, LeaderboardActivity::class.java))
                    overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                    true
                }

                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                    true
                }

                else -> false
            }
        }


        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentTime = System.currentTimeMillis()
                if (currentTime - backPressedTime < backPressThreshold) {
                    finishAffinity()
                } else {
                    backPressedTime = currentTime
                    Toast.makeText(
                        this@HomeActivity, "Press back again to exit", Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            loadTotalScore()
            fetchUserProfile()
        }

        askNotificationPermission()
    }

    private fun setupOnlineUser() {
        //Getting user info
        val account: GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)
        if (account != null) {
            val name = account.displayName
            val photoUrl = account.photoUrl

            tvPlayerName.text = name ?: "Player"

            if (photoUrl != null) {
                Glide.with(this).load(photoUrl).placeholder(R.drawable.ic_profile).circleCrop()
                    .into(tvPlayerProfile)
            }
        } else {
            Log.d("HomeActivity", "No Google account found")
        }
    }

    //Fetching user data from firebase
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

                if (!isFinishing && !isDestroyed) {
                    Glide.with(this).load(photoUriToLoad ?: R.drawable.ic_profile)
                        .placeholder(R.drawable.ic_profile).circleCrop().into(tvPlayerProfile)
                }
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

    //fetching user data from firebase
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

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                Log.d("FCM", "Notifications permission granted")
            } else {
                Log.d("FCM", "Notifications permission denied")
            }
        }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun fetchAllSports() {
        lifecycleScope.launch {
            try {
                val sports = apiService.getAllSports()
                sports.forEach {
                    Log.d("API", "Sport: ${it.name}, News: ${it.newsEndpoint}")
                }
            } catch (e: Exception) {
                Log.e("API", "Error fetching sports: ${e.message}")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isOffline) {
            fetchUserProfile()
            loadTotalScore()
        }
        findViewById<BottomNavigationView>(R.id.bottomNavigationBar)?.selectedItemId = R.id.nav_home
    }

    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }
}