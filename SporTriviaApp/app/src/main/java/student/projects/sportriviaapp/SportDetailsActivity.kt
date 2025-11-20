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
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import student.projects.sportriviaapp.sportapi.RetrofitClient
import student.projects.sportriviaapp.sportapi.models.Question
import java.io.File
import java.io.FileOutputStream

class SportDetailsActivity : AppCompatActivity() {

    private lateinit var btnPlayQuiz : Button
    private lateinit var tabLayout : TabLayout
    private lateinit var viewPager : ViewPager2
    private lateinit var adapter : SportPagerAdapter
    private lateinit var changeModeButton : Button

    private lateinit var tvPlayerName : TextView
    private lateinit var tvPlayerProfile : ImageView
    private lateinit var tvSportTitle : TextView
    private lateinit var tvPlayerPoints : TextView

    private var photoUrl : String? = null
    private var currentDifficulty = "easy"
    private val difficulties = listOf("easy", "medium", "hard", "mixed")

    //Firebase
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    private var preFetchedQuestions : List<Question> = emptyList()


    override fun onCreate(savedInstanceState : Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.sport_details)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutSportDetails)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        val sportName = intent.getStringExtra("SPORT_NAME") ?: "Sport"

        btnPlayQuiz = findViewById(R.id.btnPlayQuiz)
        tabLayout = findViewById(R.id.tabLayout)
        viewPager = findViewById(R.id.viewPager)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvSportTitle = findViewById(R.id.tvSportTitle)
        changeModeButton = findViewById(R.id.buttonChangeMode)

        adapter = SportPagerAdapter(this, sportName)
        viewPager.adapter = adapter

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            tvPlayerProfile.setImageResource(R.drawable.ic_profile)
            findViewById<Button>(R.id.btnPlayQuiz).visibility = View.GONE
            findViewById<TextView>(R.id.tvGoOnline).visibility = View.VISIBLE
            findViewById<Button>(R.id.buttonChangeMode).visibility = View.GONE

        } else {
            val account : GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)
            if (account != null) {
                val name = account.displayName
                val photoUrl = account.photoUrl

                tvPlayerName.text = name ?: "Player"

                if (photoUrl != null) {
                    Glide.with(this).load(photoUrl).placeholder(R.drawable.ic_profile).circleCrop()
                        .into(tvPlayerProfile)
                }
            } else {
                Log.d("SportDetailsActivity", "No Google account found")
            }
        }

        val tabTitles = listOf(sportName + " News", sportName + " Rules")
        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = tabTitles[position]
        }.attach()

        tvSportTitle.text = sportName

        changeModeButton.setOnClickListener {
            cycleDifficulty()
        }

        btnPlayQuiz.setOnClickListener {
            openGameplay()
        }

        tvPlayerProfile.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.putExtra("name", tvPlayerName.text.toString())
            intent.putExtra("photoUrl", photoUrl)
            startActivity(intent)
        }
        updateModeIndicator()

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
            fetchQuestionsForGameplay()
        }

        askNotificationPermission()
    }

    private fun fetchQuestionsForGameplay() {
        val category = intent.getStringExtra("SPORT_NAME") ?: "Sports"
        val diffParam = if (currentDifficulty == "mixed") null else currentDifficulty

        btnPlayQuiz.isEnabled = false
        tvSportTitle.text =
            "$category Quiz - ${currentDifficulty.replaceFirstChar { it.uppercase() }}"

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = RetrofitClient.apiService.getFilteredQuestions(
                    category = category, difficulty = diffParam
                )

                val questionsList = response.questions

                withContext(Dispatchers.Main) {
                    if (questionsList.isNotEmpty()) {
                        preFetchedQuestions = questionsList
                        btnPlayQuiz.isEnabled = true
                    } else {
                        Toast.makeText(
                            this@SportDetailsActivity, "No questions available", Toast.LENGTH_LONG
                        ).show()
                        btnPlayQuiz.isEnabled = false
                    }
                }

            } catch (e : Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@SportDetailsActivity,
                        "Failed to fetch questions. Ensure you are online. If error persists, contact the SporTriva Support Team",
                        Toast.LENGTH_LONG
                    ).show()
                    btnPlayQuiz.isEnabled = false
                }
            }
        }
    }


    private fun cycleDifficulty() {
        val currentIndex = difficulties.indexOf(currentDifficulty)
        val nextIndex = (currentIndex + 1) % difficulties.size
        currentDifficulty = difficulties[nextIndex]

        Toast.makeText(
            this,
            "Difficulty: ${currentDifficulty.replaceFirstChar { it.uppercase() }}",
            Toast.LENGTH_SHORT
        ).show()

        btnPlayQuiz.isEnabled = false
        fetchQuestionsForGameplay()
        updateModeIndicator()
    }

    private fun updateModeIndicator() {
        val difficultyText = when (currentDifficulty) {
            "easy" -> "Easy"
            "medium" -> "Medium"
            "hard" -> "Hard"
            "mixed" -> "Mixed"
            else -> " Easy"
        }
        changeModeButton.text = difficultyText
    }

    private fun openGameplay() {
        if (preFetchedQuestions.isNotEmpty()) {
            val intent = Intent(this, GameplayActivity::class.java)
            val selectedSport = getIntent().getStringExtra("SPORT_NAME") ?: "Sports"
            intent.putExtra("SELECTED_SPORT", selectedSport)
            intent.putExtra("DIFFICULTY", currentDifficulty)
            intent.putParcelableArrayListExtra("QUESTION_LIST", ArrayList(preFetchedQuestions))
            startActivity(intent)
        } else {
            Toast.makeText(this, "Questions are still loading...", Toast.LENGTH_SHORT).show()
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

    private fun base64ToUri(base64Str : String) : Uri? {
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
        } catch (e : Exception) {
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

    fun onBackButtonClick(view : View) {
        finish()
    }

    fun onProfileClick(view : View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }
}