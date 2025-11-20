//References:
//Image icons from: ICONFINDER. (2025). https://www.iconfinder.com/. [Accessed 2025 October 6].
//Bumptech. (2025). Glide: Loading Images from URLs. GitHub Repository. https://github.com/bumptech/glide. [Accessed 2025 October 5].
//Firebase. (2025). Cloud Firestore Documentation: Get and Read Data. https://firebase.google.com/docs/firestore/query-data/get-data. [Accessed 2025 October 5].
//Google Developers. (2025). Sign In with Google for Android. https://developer.android.com/identity/sign-in/credential-manager-siwg [Accessed 2025 October 5].
//Google Firebase. (2025). Firebase Authentication Documentation.  https://firebase.google.com/docs/auth. [Accessed 2025 October 5].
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


class AchievementsActivity : AppCompatActivity() {

    private lateinit var achievement1: ImageView
    private lateinit var achievement2: ImageView
    private lateinit var achievement3: ImageView
    private lateinit var achievement4: ImageView
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvPlayerProfile: ImageView


    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.achievements)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutAchievements)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        isOffline = sharedPref.getBoolean("isOffline", false)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)
        achievement1 = findViewById(R.id.achievement1)
        achievement2 = findViewById(R.id.achievement2)
        achievement3 = findViewById(R.id.achievement3)
        achievement4 = findViewById(R.id.achievement4)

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
                Log.d("AchievementsActivity", "No Google Account Found")
            }
        }
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            loadAchievements()
            fetchUserProfile()
            loadTotalScore()
        }
    }

    //Getting achievements with firebase data
    private fun loadAchievements() {
        val uid = auth.currentUser?.uid ?: return

        firestore.collection("users").document(uid).get().addOnSuccessListener { document ->
            if (document != null && document.exists()) {

                val totalScore = document.getLong("totalScore") ?: 0
                val gamesPlayed = document.getLong("gamesPlayed") ?: 0
                val highestStreak = document.getLong("highestStreak") ?: 0
                val highestSingleGameScore = document.getLong("highestSingleGameScore") ?: 0

                //Achievement visuals
                achievement1.setImageResource(
                    if (totalScore >= 1000) R.drawable.ic_higher_score else R.drawable.ic_lock
                )
                achievement2.setImageResource(
                    if (gamesPlayed >= 10) R.drawable.ic_games_played else R.drawable.ic_lock
                )
                achievement3.setImageResource(
                    if (highestStreak >= 10) R.drawable.ic_high_streak else R.drawable.ic_lock
                )
                achievement4.setImageResource(
                    if (highestSingleGameScore >= 500) R.drawable.ic_high_score else R.drawable.ic_lock
                )
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load achievements", Toast.LENGTH_SHORT).show()
        }
    }

    //Get user data from firebase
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

    //load score from firebase to app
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