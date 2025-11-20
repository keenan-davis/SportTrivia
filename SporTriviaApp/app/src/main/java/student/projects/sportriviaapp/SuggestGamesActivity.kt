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
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream
import java.util.Date

class SuggestGamesActivity : AppCompatActivity() {
    private lateinit var tvPlayerName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvPlayerProfile: ImageView

    private lateinit var edtNewCategory: EditText
    private lateinit var edtExistingCategory: EditText
    private lateinit var edtNewQuestion: EditText
    private lateinit var edtAnswer1: EditText
    private lateinit var edtAnswer2: EditText
    private lateinit var edtAnswer3: EditText
    private lateinit var edtAnswer4: EditText

    private lateinit var btnSubmitSuggestion: Button

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.suggest_games)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutSuggestGames)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        btnSubmitSuggestion = findViewById(R.id.btnSubmitSuggestion)
        tvPlayerName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        tvPlayerProfile = findViewById(R.id.imgPlayerProfile)

        edtNewCategory = findViewById(R.id.edtNewCategory)
        edtExistingCategory = findViewById(R.id.edtExistingCategory)
        edtNewQuestion = findViewById(R.id.edtNewQuestion)
        edtAnswer1 = findViewById(R.id.edtAnswer1)
        edtAnswer2 = findViewById(R.id.edtAnswer2)
        edtAnswer3 = findViewById(R.id.edtAnswer3)
        edtAnswer4 = findViewById(R.id.edtAnswer4)

        setupFieldDependencies()

        btnSubmitSuggestion.setOnClickListener {
            submitFeedback()
        }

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
                Log.d("SuggestGamesActivity", "No Google account found")
            }
        }
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
        }
    }

    //Suggest games stuff
    private fun submitFeedback() {
        val newCategory = edtNewCategory.text.toString().trim()
        val categoryForQuestion = edtExistingCategory.text.toString().trim()
        val question = edtNewQuestion.text.toString().trim()
        val answer1 = edtAnswer1.text.toString().trim()
        val answer2 = edtAnswer2.text.toString().trim()
        val answer3 = edtAnswer3.text.toString().trim()
        val answer4 = edtAnswer4.text.toString().trim()

        val isCategorySuggestion = newCategory.isNotEmpty()
        val isQuestionSuggestion =
            categoryForQuestion.isNotEmpty() && question.isNotEmpty() && answer1.isNotEmpty() && answer2.isNotEmpty() && answer3.isNotEmpty() && answer4.isNotEmpty()

        if (isCategorySuggestion && isQuestionSuggestion) {
            Toast.makeText(
                this,
                "Please submit either a new category OR a question, not both.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!isCategorySuggestion && !isQuestionSuggestion) {
            Toast.makeText(
                this, "Please fill in either a new category OR a question", Toast.LENGTH_LONG
            ).show()
            return
        }

        val suggestionData: HashMap<String, Any?> = hashMapOf(
            "timestamp" to Date(), "uid" to (auth.currentUser?.uid ?: "unknown")
        )

        when {
            isCategorySuggestion -> {
                suggestionData["type"] = "category_suggestion"
                suggestionData["newCategory"] = newCategory
            }

            isQuestionSuggestion -> {
                suggestionData["type"] = "question_suggestion"
                suggestionData["category"] = categoryForQuestion
                suggestionData["question"] = question
                suggestionData["answers"] = listOf(answer1, answer2, answer3, answer4)
            }
        }

        firestore.collection("suggestions").add(suggestionData).addOnSuccessListener {
            Toast.makeText(this, "Suggestion submitted successfully", Toast.LENGTH_SHORT).show()
            clearAllFields()
        }.addOnFailureListener { e ->
            Toast.makeText(
                this, "Failed to submit suggestion. Ensure you are online. If error persists, contact the SporTriva Support Team", Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setupFieldDependencies() {
        edtNewCategory.addTextChangedListener {
            val isNewCategoryFilled = it.toString().trim().isNotEmpty()
            setQuestionFieldsEnabled(!isNewCategoryFilled)
        }

        val questionFields = listOf(
            edtExistingCategory, edtNewQuestion, edtAnswer1, edtAnswer2, edtAnswer3, edtAnswer4
        )
        questionFields.forEach { field ->
            field.addTextChangedListener {
                val anyQuestionFieldFilled =
                    questionFields.any { f -> f.text.toString().trim().isNotEmpty() }
                setNewCategoryFieldEnabled(!anyQuestionFieldFilled)
            }
        }
    }

    private fun setQuestionFieldsEnabled(enabled: Boolean) {
        val questionFields = listOf(
            edtExistingCategory, edtNewQuestion, edtAnswer1, edtAnswer2, edtAnswer3, edtAnswer4
        )
        questionFields.forEach { field ->
            field.isEnabled = enabled
            field.alpha = if (enabled) 1.0f else 0.5f
            field.setBackgroundResource(if (enabled) R.drawable.games_outline else R.drawable.games_outline_disabled)
        }
    }

    private fun setNewCategoryFieldEnabled(enabled: Boolean) {
        edtNewCategory.isEnabled = enabled
        edtNewCategory.alpha = if (enabled) 1.0f else 0.5f
        edtNewCategory.setBackgroundResource(if (enabled) R.drawable.games_outline else R.drawable.games_outline_disabled)
    }

    private fun clearAllFields() {
        edtNewCategory.text.clear()
        edtExistingCategory.text.clear()
        edtNewQuestion.text.clear()
        edtAnswer1.text.clear()
        edtAnswer2.text.clear()
        edtAnswer3.text.clear()
        edtAnswer4.text.clear()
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

            FileProvider.getUriForFile(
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

    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    fun onBackButtonClick(view: View) {
        finish()
    }
}