//References:
//Medium. Abhishek Pathak. (16 August 2023). Implementing Light to Dark and Vice Versa Theme Switch in Android. https://medium.com/@myofficework000/implementing-light-to-dark-and-vice-versa-theme-switch-in-android-16f2916b761f. [Accessed 5 October 2025].
//Multi-Language: Android Studio Developers. (2025). Support different languages and cultures. https://developer.android.com/training/basics/supporting-devices/languages. [Accessed 15 November 2025].
package student.projects.sportriviaapp

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class SettingsActivity : AppCompatActivity() {
    private lateinit var tvDisplayName: TextView
    private lateinit var tvPlayerPoints: TextView
    private lateinit var imgProfile: ImageView
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private lateinit var darkModeSwitch: SwitchCompat

    private lateinit var dropdown: LinearLayout
    private lateinit var header: LinearLayout
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }
    private var isOffline = false

    private var lastPhotoUri: Uri? = null
    private val base64Cache = mutableMapOf<String, Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val savedLang = prefs.getString("app_language", "en") ?: "en"
        updateLocale(savedLang, initialLoad = true)

        setContentView(R.layout.settings)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutSettings)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        tvDisplayName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        imgProfile = findViewById(R.id.imgPlayerProfile)
        darkModeSwitch = findViewById(R.id.switchDarkMode)
        header = findViewById(R.id.changeLanguageLayout)
        dropdown = findViewById(R.id.languageDropdown)

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvDisplayName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            imgProfile.setImageResource(R.drawable.ic_profile)
        } else {
            val account: GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(this)
            if (account != null) {
                val name = account.displayName ?: "Player"
                val photoUri: Uri? = account.photoUrl
                tvDisplayName.text = name

                Glide.with(imgProfile.context).load(photoUri ?: R.drawable.ic_profile)
                    .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfile)
            } else {
                Log.d("SettingsActivity", "No Google account found")
            }
        }
        header.setOnClickListener {
            dropdown.visibility = if (dropdown.visibility == View.GONE) View.VISIBLE else View.GONE
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val intent = Intent(this@SettingsActivity, HomeActivity::class.java)
                startActivity(intent)
                finish()
            }
        })
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            fetchUserProfile()
            loadTotalScore()
        }
        setupClickListeners()
        setupBottomNavigation()
        setupDarkMode()

    }

    private fun setupDarkMode() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val isDarkModePref = prefs.getBoolean("dark_mode", false)
        val isSystemDark =
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val isDarkMode = if (prefs.contains("dark_mode")) isDarkModePref else isSystemDark

        AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        darkModeSwitch.isChecked = isDarkMode

        darkModeSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("dark_mode", isChecked) }
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
    }

    private fun setupBottomNavigation() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationBar)
        bottomNav.selectedItemId = R.id.nav_settings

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
                    if (this !is ProfileActivity) {
                        startActivity(Intent(this, ProfileActivity::class.java))
                        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
                        finish()
                    }
                    true
                }

                R.id.nav_settings -> {
                    true
                }

                else -> false
            }
        }
    }


    private fun setupClickListeners() {
        val langEnglish = findViewById<TextView>(R.id.langEnglish)
        val langAfrikaans = findViewById<TextView>(R.id.langAfrikaans)
        val langZulu = findViewById<TextView>(R.id.langZulu)
        val langIsiXhosa = findViewById<TextView>(R.id.langIsiXhosa)

        val languageMap = mapOf(
            langEnglish to "en", langAfrikaans to "af", langZulu to "zu", langIsiXhosa to "xh"
        )

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val savedLang = prefs.getString("app_language", "en") ?: "en"
        highlightCurrentLanguage(languageMap, savedLang)

        languageMap.forEach { (textView, langCode) ->
            textView.setOnClickListener {
                setLanguage(langCode)
                dropdown.visibility = View.GONE
                highlightCurrentLanguage(languageMap, langCode)
            }
        }

        findViewById<TextView>(R.id.reportProblemText).setOnClickListener {
            startActivity(Intent(this, ReportProblemActivity::class.java))
        }
        findViewById<TextView>(R.id.suggestFeedbackText).setOnClickListener {
            startActivity(Intent(this, SuggestFeedbackActivity::class.java))
        }
        findViewById<TextView>(R.id.suggestGamesText).setOnClickListener {
            startActivity(Intent(this, SuggestGamesActivity::class.java))
        }
        findViewById<TextView>(R.id.logOutText).setOnClickListener {
            startActivity(Intent(this, LogoutActivity::class.java))
        }
    }

    private fun highlightCurrentLanguage(
        languageMap: Map<TextView, String>, currentLangCode: String
    ) {
        languageMap.forEach { (tv, code) ->
            tv.setBackgroundColor(
                if (code == currentLangCode) getColor(R.color.selectedLanguageBackground)
                else getColor(android.R.color.transparent)
            )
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

                val photoUriToLoad = when {
                    !photoBase64.isNullOrEmpty() && !photoBase64.startsWith("http") -> {
                        base64Cache.getOrPut(photoBase64) { base64ToUri(photoBase64) }
                    }

                    else -> user.photoUrl
                }

                if (photoUriToLoad != lastPhotoUri && !isFinishing && !isDestroyed) {
                    lastPhotoUri = photoUriToLoad
                    Glide.with(this).load(photoUriToLoad ?: R.drawable.ic_profile)
                        .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfile)
                }
            }
        }.addOnFailureListener {
            Log.e("SettingsActivity", "Failed to fetch user profile", it)
        }
    }

    private fun base64ToUri(base64Str: String): Uri {
        return try {
            val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size, options)

            val maxDim = 200
            var sampleSize = 1
            while (options.outWidth / sampleSize > maxDim || options.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val finalOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap =
                BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size, finalOptions)

            val file = File(cacheDir, "temp_profile_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { fos ->
                bitmap.compress(
                    Bitmap.CompressFormat.JPEG, 80, fos
                )
            }

            androidx.core.content.FileProvider.getUriForFile(this, "$packageName.provider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            Uri.EMPTY
        }
    }


    private fun loadTotalScore() {
        val user = auth.currentUser ?: return
        firestore.collection("users").document(user.uid).get().addOnSuccessListener { document ->
            val totalScore = document?.getLong("totalScore") ?: 0L
            tvPlayerPoints.text = getString(R.string.total_points, totalScore)
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load score", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateLocale(languageCode: String, initialLoad: Boolean = false) {
        val currentLang = resources.configuration.locale.language
        if (currentLang == languageCode && !initialLoad) return

        val locale = Locale(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(resources.configuration)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocale(locale)
        } else {
            config.locale = locale
        }

        resources.updateConfiguration(config, resources.displayMetrics)

        if (!initialLoad) {
            getSharedPreferences("settings", MODE_PRIVATE).edit { putString("app_language", languageCode) }
            recreate()
        }
    }

    private fun setLanguage(languageCode: String) {
        updateLocale(languageCode)
        val languageName = when (languageCode) {
            "en" -> getString(R.string.english)
            "af" -> getString(R.string.afrikaans)
            "zu" -> getString(R.string.zulu)
            "xh" -> getString(R.string.isixhosa)
            else -> getString(R.string.english)
        }

        val message = getString(R.string.language_selected, languageName)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }


    fun onProfileClick(view: View) {
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    fun onEditProfileClick(view: View) {
        startActivity(Intent(this, EditProfileActivity::class.java))
    }

    fun onNotificationsClick(view: View) {
        startActivity(Intent(this, NotificationsActivity::class.java))
    }

    fun onAddAccountClick(view: View) {
        startActivity(Intent(this, RegisterActivity::class.java))
    }

    fun onLogOutClick(view: View) {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onResume() {
        super.onResume()
        fetchUserProfile()
        loadTotalScore()
        findViewById<BottomNavigationView>(R.id.bottomNavigationBar)?.selectedItemId =
            R.id.nav_settings
    }
}