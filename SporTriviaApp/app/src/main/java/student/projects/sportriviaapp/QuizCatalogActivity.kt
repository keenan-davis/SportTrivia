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
import androidx.activity.result.contract.ActivityResultContracts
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
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream

class QuizCatalogActivity : AppCompatActivity() {
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: SportsAdapter

    private lateinit var btnAll: Button
    private lateinit var btnEuropean: Button
    private lateinit var btnAmerican: Button
    private lateinit var btnMotorsport: Button
    private lateinit var btnMisc: Button

    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerProfile: ImageView
    private lateinit var tvPlayerPoints: TextView

    private var photoUrl: String? = null

    //Firebase
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    private val sports = listOf(
        SportModel("Football", "European"),
        SportModel("Tennis", "European"),

        SportModel("Basketball", "American"),
        SportModel("Baseball", "American"),

        SportModel("F1", "Motorsport"),
        SportModel("MotoGP", "Motorsport"),
        SportModel("Endurance Racing", "Motorsport"),

        SportModel("Cricket", "Misc"),
        SportModel("Golf", "Misc"),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.quiz_catalog)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutQuizCatalog)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        recyclerView = findViewById(R.id.recyclerViewSports)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = SportsAdapter(sports) { sport ->
            openSportDetails(sport)
        }

        recyclerView.adapter = adapter

        btnAll = findViewById(R.id.btnAll)
        btnEuropean = findViewById(R.id.btnEuropean)
        btnAmerican = findViewById(R.id.btnAmerican)
        btnMotorsport = findViewById(R.id.btnMotorsport)
        btnMisc = findViewById(R.id.btnMisc)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)
        tvPlayerPoints = findViewById(R.id.playerPoints)

        btnAll.setOnClickListener { setSelectedFilter(btnAll); adapter.updateList(sports) }
        btnEuropean.setOnClickListener { setSelectedFilter(btnEuropean); filter("European") }
        btnAmerican.setOnClickListener { setSelectedFilter(btnAmerican); filter("American") }
        btnMotorsport.setOnClickListener { setSelectedFilter(btnMotorsport); filter("Motorsport") }
        btnMisc.setOnClickListener { setSelectedFilter(btnMisc); filter("Misc") }

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            tvPlayerProfile.setImageResource(R.drawable.ic_profile)
        } else {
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
                Log.d("QuizCatalogActivity", "No Google account found")
            }
        }

        tvPlayerProfile.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.putExtra("name", tvPlayerName.text.toString())
            intent.putExtra("photoUrl", photoUrl)
            startActivity(intent)
        }

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
        }

        askNotificationPermission()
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

    private fun filter(category: String) {
        val filtered = sports.filter { it.category == category }
        adapter.updateList(filtered)
    }

    private fun setSelectedFilter(selected: Button) {
        val allButtons = listOf(btnAll, btnEuropean, btnAmerican, btnMotorsport, btnMisc)

        allButtons.forEach { btn ->
            btn.setBackgroundResource(R.drawable.filter_button_default)
            btn.setTextColor(getColor(R.color.filter_text_default))
        }

        selected.setBackgroundResource(R.drawable.filter_button_selected)
        selected.setTextColor(getColor(R.color.filter_text_selected))
    }

    private fun openSportDetails(sport: SportModel) {
        val intent = Intent(this, SportDetailsActivity::class.java)
        intent.putExtra("SPORT_NAME", sport.name)
        startActivity(intent)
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