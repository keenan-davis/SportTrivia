//References:
//Android Developers. (2025). Count down timer. https://developer.android.com/reference/android/os/CountDownTimer. [Accessed 5 October 2025].

package student.projects.sportriviaapp


//import student.projects.sportriviaapp.api.TriviaApi
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import student.projects.sportriviaapp.sportapi.RetrofitClient
import student.projects.sportriviaapp.sportapi.models.Question
import java.io.File
import java.io.FileOutputStream

class GameplayActivity : AppCompatActivity() {
    private lateinit var tvDisplayName : TextView
    private lateinit var imgProfile : ImageView
    private lateinit var tvSportTitle : TextView
    private lateinit var tvQuestion : TextView
    private lateinit var tvQuestionNumber : TextView
    private lateinit var tvTimer : TextView
    private lateinit var tvPlayerPoints : TextView
    private lateinit var tvStreakPoints : TextView
    private lateinit var btnAnswer1 : Button
    private lateinit var btnAnswer2 : Button
    private lateinit var btnAnswer3 : Button
    private lateinit var btnAnswer4 : Button
    private lateinit var btnSkip : Button
    private lateinit var btnRandom : Button
    private lateinit var btnHint : Button
    private lateinit var tvHint : TextView
    private lateinit var progressBar : ProgressBar

    private var currentQuestionIndex = 0
    private var totalPoints = 0
    private var currentStreak = 0
    private var correctAnswers = 0
    private var highestStreak = 0
    private var selectedSport = ""
    private var difficulty = "easy"

    private var questionList : MutableList<Question> = mutableListOf()
    private var allQuestionsWithAnswers : MutableList<Pair<String, String>> = mutableListOf()
    private var countDownTimer : CountDownTimer? = null
    private var timeLeftInMillis : Long = 60000

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    override fun onCreate(savedInstanceState : Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.gameplay)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutGameplay)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        initializeViews()

        questionList = intent.getParcelableArrayListExtra<Question>("QUESTION_LIST")?.toMutableList() ?: mutableListOf()
        allQuestionsWithAnswers = ArrayList(questionList.map { it.text to it.correctAnswer })
        selectedSport = intent.getStringExtra("SELECTED_SPORT") ?: "Sports"
        difficulty = intent.getStringExtra("DIFFICULTY") ?: "easy"
        tvSportTitle.text = "$selectedSport Quiz - ${difficulty.replaceFirstChar { it.uppercase() }}"

        if (questionList.isEmpty()) {
            loadQuestionsFromApi()
        } else {
            showQuestion()
        }

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvDisplayName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            imgProfile.setImageResource(R.drawable.ic_profile)
        } else {
            val account : GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)

            if (account != null) {
                val name = account.displayName ?: "Player"
                val photoUri : Uri? = account.photoUrl

                tvDisplayName.text = name

                if (photoUri != null) {
                    Glide.with(this).load(photoUri).placeholder(R.drawable.ic_profile).circleCrop()
                        .into(imgProfile)
                }
            } else {
                Log.d("ProfileActivity", "No Google account found")
            }
        }

        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadUserProgress()
            loadTotalScore()
        }
        startTimer()
    }

    private fun initializeViews() {
        tvDisplayName = findViewById(R.id.tvDisplayName)
        imgProfile = findViewById(R.id.imgPlayerProfile)
        tvSportTitle = findViewById(R.id.tvSportTitle)
        tvQuestion = findViewById(R.id.tvQuestion)
        tvQuestionNumber = findViewById(R.id.tvQuestionNumber)
        tvTimer = findViewById(R.id.tvTimer)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvStreakPoints = findViewById(R.id.txtPlayerStreak)
        btnAnswer1 = findViewById(R.id.btnAnswer1)
        btnAnswer2 = findViewById(R.id.btnAnswer2)
        btnAnswer3 = findViewById(R.id.btnAnswer3)
        btnAnswer4 = findViewById(R.id.btnAnswer4)
        btnSkip = findViewById(R.id.btnSkip)
        btnRandom = findViewById(R.id.btnRandom)
        btnHint = findViewById(R.id.btnHint)
        tvHint = findViewById(R.id.tvHint)
        progressBar = findViewById(R.id.progressBar)

        setupButtonListeners()
    }

    private fun setupButtonListeners() {
        val optionButtons = listOf(btnAnswer1, btnAnswer2, btnAnswer3, btnAnswer4)
        optionButtons.forEach { button ->
            button.setOnClickListener {
                val chosenAnswer = button.text.toString()
                val correctAnswer = questionList[currentQuestionIndex].correctAnswer
                handleAnswer(chosenAnswer, correctAnswer)
            }
        }

        btnSkip.setOnClickListener {
            currentStreak = 0
            updateStreakDisplay()
            incrementUserStat("wrongAnswers")
            nextQuestion()
        }

        btnRandom.setOnClickListener {
            val optionButtons = listOf(btnAnswer1, btnAnswer2, btnAnswer3, btnAnswer4)
            val randomButton = optionButtons.random()
            val chosenAnswer = randomButton.text.toString()
            val correctAnswer = questionList[currentQuestionIndex].correctAnswer
            handleAnswer(chosenAnswer, correctAnswer, isRandom = true)
        }

        btnHint.setOnClickListener {
            val correct = questionList[currentQuestionIndex].correctAnswer
            val hint = if (correct.length <= 2) correct else correct.substring(0, 2) + "..."
            incrementUserStat("hintsUsed")
            tvHint.text = "Hint: $hint"
            tvHint.visibility = View.VISIBLE
        }
    }

    private fun handleAnswer(
        chosenAnswer : String, correctAnswer : String, isRandom : Boolean = false
    ) {
        if (chosenAnswer == correctAnswer) {
            correctAnswers++
            totalPoints += 10
            currentStreak++
            updateStreakDisplay()
            updatePointsDisplay()
            incrementUserStat("correctAnswers")
            if (isRandom) Toast.makeText(this, "Lucky guess — Correct!", Toast.LENGTH_SHORT).show()
        } else {
            currentStreak = 0
            updateStreakDisplay()
            incrementUserStat("wrongAnswers")
        }
        nextQuestion()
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

    private fun loadUserProgress() {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).get().addOnSuccessListener { doc ->
            highestStreak = (doc.getLong("highestStreak") ?: 0L).toInt()
        }
    }

    private fun loadTotalScore() {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val totalScore = doc.getLong("totalScore") ?: 0
            tvPlayerPoints.text = getString(R.string.total_points, totalScore)
        }
    }

    private fun updatePointsDisplay() {
        tvPlayerPoints.text = "+$totalPoints"
    }

    private fun updateStreakDisplay() {
        tvStreakPoints.text = "$currentStreak"
    }

    private fun startTimer() {
        countDownTimer = object : CountDownTimer(timeLeftInMillis, 1000) {
            override fun onTick(millisUntilFinished : Long) {
                timeLeftInMillis = millisUntilFinished
                val secondsLeft = (millisUntilFinished / 1000).toInt()
                tvTimer.text = getString(R.string.quiz_time_left, secondsLeft)
            }

            override fun onFinish() {
                tvTimer.text = "Time's up!"
                Toast.makeText(this@GameplayActivity, "Time’s up! Game over.", Toast.LENGTH_SHORT)
                    .show()
                endQuiz()
            }
        }.start()
    }

    private fun loadQuestionsFromApi() {
        lifecycleScope.launch {
            try {
                val diffParam = if (difficulty == "mixed") null else difficulty
                tvSportTitle.text =
                    "$selectedSport Quiz - ${difficulty.replaceFirstChar { it.uppercase() }}"
                val response = RetrofitClient.apiService.getFilteredQuestions(
                    category = selectedSport, difficulty = diffParam
                )
                questionList.clear()
                questionList.addAll(response.questions)
                Log.d("GameplayActivity", "Fetched ${questionList.size} questions from API")
                if (questionList.isEmpty()) {
                    Toast.makeText(
                        this@GameplayActivity, "No questions available", Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                showQuestion()
            } catch (e : Exception) {
                Log.e("GameplayActivity", "Failed to fetch questions: ${e.message}", e)
                Toast.makeText(
                    this@GameplayActivity,
                    "Failed to fetch questions. Ensure you are online. If error persists, contact the SporTriva Support Team",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showQuestion() {
        if (questionList.isEmpty() || currentQuestionIndex >= questionList.size) {
            endQuiz()
            return
        }

        tvHint.visibility = View.GONE
        tvHint.text = ""
        val q = questionList[currentQuestionIndex]
        tvQuestion.text = q.text

        val options = listOfNotNull(q.optionA, q.optionB, q.optionC, q.optionD).shuffled()
        val paddedOptions = options + List(4 - options.size) { "" }

        btnAnswer1.text = paddedOptions[0]
        btnAnswer2.text = paddedOptions[1]
        btnAnswer3.text = paddedOptions[2]
        btnAnswer4.text = paddedOptions[3]

        tvQuestionNumber.text =
            getString(R.string.question_number, currentQuestionIndex + 1, questionList.size)
        progressBar.progress = currentQuestionIndex + 1
        progressBar.max = questionList.size

        if (allQuestionsWithAnswers.size < questionList.size) {
            allQuestionsWithAnswers.add(q.text to q.correctAnswer)
        }
    }

    private fun nextQuestion() {
        currentQuestionIndex++
        if (currentQuestionIndex < questionList.size) {
            showQuestion()
        } else {
            endQuiz()
        }
    }

    private fun endQuiz() {
        countDownTimer?.cancel()
        saveScoreToFirestore(totalPoints, currentStreak) { _ ->
            val intent = Intent(this, EndOfRoundActivity::class.java)
            intent.putExtra("FINAL_SCORE", correctAnswers)
            intent.putExtra("TOTAL_QUESTIONS", questionList.size)
            intent.putExtra("SELECTED_SPORT", selectedSport)
            intent.putExtra("DIFFICULTY", difficulty)
            intent.putParcelableArrayListExtra("QUESTION_LIST", ArrayList(questionList))
            intent.putExtra("ALL_ANSWERS", ArrayList(allQuestionsWithAnswers))
            intent.putExtra("TIME_LEFT", timeLeftInMillis)
            startActivity(intent)
            finish()
        }
    }

    //Saves score to firebase
    private fun saveScoreToFirestore(
        newScore : Int, finalStreak : Int, onComplete : (Boolean) -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: return onComplete(false)
        val userDoc = firestore.collection("users").document(uid)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(userDoc)
            val currentScore = snapshot.getLong("totalScore") ?: 0L
            val savedHighestStreak = snapshot.getLong("highestStreak") ?: 0L
            val updatedScore = currentScore + newScore
            val updatedStreak =
                if (finalStreak > savedHighestStreak) finalStreak else savedHighestStreak

            transaction.set(
                userDoc, mapOf(
                    "totalScore" to updatedScore,
                    "highestStreak" to updatedStreak,
                    "currentStreak" to finalStreak
                ), com.google.firebase.firestore.SetOptions.merge()
            )
        }.addOnSuccessListener { onComplete(true) }.addOnFailureListener { onComplete(false) }
    }

    //Updates career stats
    private fun incrementUserStat(field : String) {
        val uid = auth.currentUser?.uid ?: return
        val userDoc = firestore.collection("users").document(uid)

        userDoc.update(field, FieldValue.increment(1)).addOnFailureListener { e ->
            Log.e("GameplayActivity", "Failed to increment $field: ${e.message}")
        }
    }

    private fun setButtonsEnabled(enabled : Boolean) {
        listOf(
            btnAnswer1, btnAnswer2, btnAnswer3, btnAnswer4, btnSkip, btnRandom, btnHint
        ).forEach { it.isEnabled = enabled }
    }

    fun onBackButtonClick(view : View) {
        finish()
    }

    override fun onResume() {
        super.onResume()
        fetchUserProfile()
        loadUserProgress()
        loadTotalScore()
    }

    fun onProfileClick(view : View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}