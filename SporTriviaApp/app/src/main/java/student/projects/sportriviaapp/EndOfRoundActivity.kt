//References:
//GeeksForGeeks. (23 July 2025). How to Take Screenshot Programmatically in Android. https://www.geeksforgeeks.org/android/how-to-take-screenshot-programmatically-in-android/. [Accessed 5 October 2025].

package student.projects.sportriviaapp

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
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import student.projects.sportriviaapp.sportapi.models.Question
import java.io.File
import java.io.FileOutputStream

@Suppress("DEPRECATION")
class EndOfRoundActivity : AppCompatActivity() {
    private lateinit var tvCorrectAnswers : TextView
    private lateinit var tvSportName : TextView
    private lateinit var btnShowAnswers : Button
    private lateinit var btnPlayAgain : Button
    private lateinit var btnNextQuiz : Button
    private lateinit var btnShareResults : Button
    private lateinit var containerMain : LinearLayout
    private lateinit var tvPlayerName : TextView
    private lateinit var tvPlayerPoints : TextView
    private lateinit var imgPlayerProfile : ImageView
    private lateinit var tvStreak : TextView
    private lateinit var tvTimeLeft : TextView


    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    private var finalScore : Int = 0
    private var totalQuestions : Int = 0
    private var difficulty : String = ""
    private var isOffline = false

    private var allQuestionsWithAnswers : List<Pair<String, String>> = listOf()
    private var questionList : ArrayList<Question> = arrayListOf()


    override fun onCreate(savedInstanceState : Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.end_of_round)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.containerMain)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        bindViews()

        //Get data from GameplayActivity
        finalScore = intent.getIntExtra("FINAL_SCORE", 0)
        totalQuestions = intent.getIntExtra("TOTAL_QUESTIONS", 0)
        difficulty = intent.getStringExtra("DIFFICULTY") ?: "easy"
        val timeLeftInMillis = intent.getLongExtra("TIME_LEFT", 0L)
        allQuestionsWithAnswers =
            intent.getSerializableExtra("ALL_ANSWERS") as? ArrayList<Pair<String, String>>
                ?: arrayListOf()
        questionList = intent.getParcelableArrayListExtra("QUESTION_LIST") ?: arrayListOf()

        if (questionList.isEmpty()) {
            Toast.makeText(this, "No questions available to play.", Toast.LENGTH_LONG).show()
        }

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvPlayerName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            imgPlayerProfile.setImageResource(R.drawable.ic_profile)
        } else {
            val account : GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)

            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
            FirebaseFirestore.getInstance().collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    val highestStreak = doc.getLong("highestStreak") ?: 0L
                    tvStreak.text = "$highestStreak"
                }
            if (account != null) {
                val name = account.displayName ?: "Player"
                val photoUri : Uri? = account.photoUrl

                tvPlayerName.text = name

                if (photoUri != null) {
                    Glide.with(this).load(photoUri).placeholder(R.drawable.ic_profile).circleCrop()
                        .into(imgPlayerProfile)
                }
            } else {
                Log.d("EndOfRoundActivity", "No Google account found")
            }
        }


        val seconds = (timeLeftInMillis / 1000) % 60

        tvTimeLeft.text = String.format("%02d s", seconds)
        //Results
        tvCorrectAnswers.text = "$finalScore / $totalQuestions"
        val difficultyDisplay = when (difficulty) {
            "easy" -> "Easy"
            "medium" -> "Medium"
            "hard" -> "Hard"
            "mixed" -> "Mixed"
            else -> difficulty.replaceFirstChar { it.uppercase() }
        }

        val category = intent.getStringExtra("SELECTED_SPORT") ?: "Sports"
        tvSportName.text = "$category Quiz Completed on $difficultyDisplay!"

        //Show Answers
        btnShowAnswers.setOnClickListener {
            val answersText =
                allQuestionsWithAnswers.joinToString("\n\n") { "Question: ${it.first}\nAnswer: ${it.second}" }
            val intent = Intent(this, ShowAnswersActivity::class.java)
            intent.putExtra("ANSWERS_TEXT", answersText)
            startActivity(intent)
        }

        //Play the same quiz again
        btnPlayAgain.setOnClickListener {
            val playAgainIntent = Intent(this, GameplayActivity::class.java)
            playAgainIntent.putExtra("SELECTED_SPORT", category)
            playAgainIntent.putExtra("DIFFICULTY", difficulty)
            playAgainIntent.putParcelableArrayListExtra("QUESTION_LIST", questionList)
            startActivity(playAgainIntent)
            finish()
        }


        //Back to HomeActivity
        btnNextQuiz.setOnClickListener {
            startActivity(Intent(this, QuizCatalogActivity::class.java))
            finish()
        }

        //Share results (screenshot)
        btnShareResults.setOnClickListener {
            shareResultsScreenshot()
        }


        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
        }
        createNotificationChannel()
        showPerformanceMessage()
    }

    private fun bindViews() {
        tvCorrectAnswers = findViewById(R.id.tvCorrectAnswers)
        tvSportName = findViewById(R.id.tvSportName)
        btnShowAnswers = findViewById(R.id.btnShowAnswers)
        btnPlayAgain = findViewById(R.id.btnPlayAgain)
        btnNextQuiz = findViewById(R.id.btnNextQuiz)
        btnShareResults = findViewById(R.id.btnShareResults)
        containerMain = findViewById(R.id.containerMain)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        imgPlayerProfile = findViewById(R.id.imgPlayerProfile)
        tvStreak = findViewById(R.id.txtPlayerStreak)
        tvTimeLeft = findViewById(R.id.tvTimeLeft)
    }

    private fun showPerformanceMessage() {
        val percentage = (finalScore.toDouble() / totalQuestions.toDouble()) * 100

        val message = when (difficulty) {
            "easy" -> when {
                percentage >= 90 -> "Easy peazy!"
                percentage >= 70 -> "Great job!  Solid performance!"
                percentage >= 50 -> "Not bad! You did good."
                else -> "Nice try!  You'll get it next time!"
            }

            "medium" -> when {
                percentage >= 80 -> "Excellent!  Medium mode conquered!"
                percentage >= 60 -> "Well done!  Good challenge!"
                percentage >= 40 -> "Good attempt!  Medium is tough!"
                else -> "Brave effort! Medium is challenging!"
            }

            "hard" -> when {
                percentage >= 70 -> "That was impressive!  That wasn't so hard, right?"
                percentage >= 50 -> "That was fancy.  You're pretty good."
                percentage >= 30 -> "Not bad!  Hard mode is tough, but so are you!"
                else -> "You did your best.  Hard mode is challenging."
            }

            else -> when {
                percentage >= 100 -> "In mixed conditions, you are simply the greatest!"
                percentage >= 80 -> "Amazing!  You are a champion!"
                percentage >= 60 -> "Great work!  Versatile player!"
                percentage >= 40 -> "Good variety!  Mixed bag handled!"
                else -> "Nice attempt!  Mixed challenges faced!"
            }
        }

        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "end_of_round", "EndOfRound", NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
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

    private fun shareResultsScreenshot() {
        try {
            val category = intent.getStringExtra("SELECTED_SPORT") ?: "Sports"

            val bitmap = getScreenshotFromView(containerMain)
            if (bitmap != null) {
                val file = File(cacheDir, "results.png")
                val fos = FileOutputStream(file)
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
                fos.close()

                val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)

                val shareIntent = Intent(Intent.ACTION_SEND)
                shareIntent.type = "image/png"
                shareIntent.putExtra(Intent.EXTRA_STREAM, uri)
                shareIntent.putExtra(
                    Intent.EXTRA_TEXT,
                    "I got $finalScore out of $totalQuestions correct in SporTrivia's $category quiz!"
                )

                val difficultyText = when (difficulty) {
                    "easy" -> "Easy"
                    "medium" -> "Medium"
                    "hard" -> "Hard"
                    "mixed" -> "Mixed"
                    else -> difficulty
                }

                shareIntent.putExtra(
                    Intent.EXTRA_TEXT,
                    "I got $finalScore out of $totalQuestions correct in SporTriva's $category quiz on $difficultyText difficulty! 🎯"
                )
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(shareIntent, "Share Results"))
            }
        } catch (e : Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error sharing results", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getScreenshotFromView(view : View) : Bitmap? {
        return try {
            val screenshot = createBitmap(view.width, view.height)
            val canvas = android.graphics.Canvas(screenshot)
            view.draw(canvas)
            screenshot
        } catch (e : Exception) {
            e.printStackTrace()
            null
        }
    }

    override fun onResume() {
        super.onResume()
        fetchUserProfile()
        loadTotalScore()
    }

    fun onProfileClick(view : View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    fun onBackButtonClick(view : View) {
        finish()
    }
}
