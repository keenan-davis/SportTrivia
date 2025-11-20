//References:
//Google Firebase. (2025). Firebase Authentication. https://firebase.google.com/docs/auth/android/password-auth. [Accessed 4 October 2025].
//Google Firebase. (2025). Authenticate Using Google Sign-In. https://firebase.google.com/docs/auth/android/google-signin. [Accessed 4 October 2025].
//Google Firebase. (2025). Send a Password Reset Email. https://firebase.google.com/docs/auth/android/manage-users. [Accessed 4 October 2025].
//Biometrics: Android Developers. (2025). Show a biometric authentication dialog. https://developer.android.com/identity/sign-in/biometric-auth. [Accessed 13 November 2025].

package student.projects.sportriviaapp

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isGone
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {
    private lateinit var edtEmail: EditText
    private lateinit var edtPassword: EditText
    private lateinit var btnLoginSubmit: Button
    private lateinit var btnForgotPassword: Button
    private lateinit var btnGoogleSignIn: Button
    private lateinit var btnGoToRegister: Button
    private lateinit var btnGoOffline: Button
    private lateinit var btnBiometricLogin: Button
    private lateinit var btnLoginWCreds: Button

    private lateinit var auth: FirebaseAuth
    private lateinit var googleSignInClient: GoogleSignInClient
    private lateinit var googleSignInLauncher: ActivityResultLauncher<Intent>
    private val firestore = FirebaseFirestore.getInstance()

    private var backPressedTime: Long = 0
    private val backPressThreshold = 2000L // 2 seconds
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.login)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutLoginRoot)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        auth = FirebaseAuth.getInstance()
        edtEmail = findViewById(R.id.edtEmail)
        edtPassword = findViewById(R.id.edtPassword)
        btnLoginSubmit = findViewById(R.id.btnLoginSubmit)
        btnForgotPassword = findViewById(R.id.btnForgotPassword)
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn)
        btnGoToRegister = findViewById(R.id.btnGoToRegister)
        btnBiometricLogin = findViewById(R.id.btnBiometricLogin)
        btnLoginWCreds = findViewById(R.id.btnLoginWCreds)
        btnGoOffline = findViewById(R.id.btnGoOffline)


        // Google Sign-In Config
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id)).requestEmail().build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        googleSignInLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                account?.let { firebaseAuthWithGoogle(it) }
            } catch (e: ApiException) {
                Log.w("LoginActivity", "Google Sign-In failed: ${e.message}", e)
                Toast.makeText(this, "Google Sign-In failed. Ensure you are online", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        btnLoginSubmit.setOnClickListener { loginWithEmail() }
        btnLoginWCreds.setOnClickListener { enableLogin() }
        btnGoogleSignIn.setOnClickListener { signInWithGoogle() }
        btnForgotPassword.setOnClickListener { sendPasswordReset() }
        btnGoToRegister.setOnClickListener { goToRegister() }
        btnBiometricLogin.setOnClickListener { showBiometricPrompt() }

        btnGoOffline.setOnClickListener {
            Toast.makeText(this, "Playing offline", Toast.LENGTH_SHORT).show()
            sharedPref.edit().putBoolean("isOffline", true).apply()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }


        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentTime = System.currentTimeMillis()
                if (currentTime - backPressedTime < backPressThreshold) {
                    finish()
                } else {
                    backPressedTime = currentTime
                    Toast.makeText(
                        this@LoginActivity, "Press back again to exit", Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    override fun onStart() {
        super.onStart()

        val isLoggedIn = sharedPref.getBoolean("isLoggedIn", false)
        val isOffline = sharedPref.getBoolean("isOffline", false)
        if (isLoggedIn || isOffline) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }

        val biometricEnabled = sharedPref.getBoolean("biometric_enabled", false)
        val savedToken = sharedPref.getString("google_last_id_token", null)

        if (biometricEnabled && savedToken != null) {
            showBiometricPrompt()
        }
    }

    private fun enableLogin() {
        btnLoginSubmit.fadeIn()
        edtEmail.fadeIn()
        edtPassword.fadeIn()
        btnForgotPassword.fadeIn()
    }

    private fun View.fadeIn(duration: Long = 500) {
        this.apply {
            alpha = 0f
            isGone = false
            animate().alpha(1f).setDuration(duration).start()
        }
    }


    private fun loginWithEmail() {
        val email = edtEmail.text.toString().trim()
        val password = edtPassword.text.toString().trim()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in both fields", Toast.LENGTH_SHORT).show()
            return
        }

        auth.signInWithEmailAndPassword(email, password).addOnSuccessListener {
            Toast.makeText(this, "Login Successful!", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }.addOnFailureListener {
            Toast.makeText(this, "Login Failed. Invalid login credentials", Toast.LENGTH_SHORT).show()
        }
    }

    private fun signInWithGoogle() {
        val signInIntent = googleSignInClient.signInIntent
        googleSignInLauncher.launch(signInIntent)
    }

    private fun firebaseAuthWithGoogle(account: GoogleSignInAccount) {
        val credential = GoogleAuthProvider.getCredential(account.idToken, null)

        auth.signInWithCredential(credential).addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                saveGoogleUserToFirestore()
                sharedPref.edit().putBoolean("biometric_enabled", true).apply()
                sharedPref.edit().putString("google_last_id_token", account.idToken).apply()
                Toast.makeText(this, "Google Sign-In Successful!", Toast.LENGTH_SHORT).show()
            } else {
                val e = task.exception
                if (e is FirebaseAuthUserCollisionException) {
                    auth.fetchSignInMethodsForEmail(account.email!!)
                        .addOnSuccessListener { result ->
                            val providers = result.signInMethods ?: emptyList<String>()
                            if (providers.contains(EmailAuthProvider.EMAIL_PASSWORD_SIGN_IN_METHOD)) {
                                Toast.makeText(
                                    this,
                                    "Please login with your email and password first to link into your Google Account.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } else {
                    Toast.makeText(
                        this, "Google Sign-In failed.", Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun saveGoogleUserToFirestore() {
        val user = auth.currentUser ?: return
        val userDoc = firestore.collection("users").document(user.uid)

        val userData = mapOf(
            "displayName" to (user.displayName ?: "Player"),
            "email" to user.email,
            "photoUrl" to (user.photoUrl?.toString() ?: ""),
            "totalScore" to 0L
        )

        userDoc.get().addOnSuccessListener { doc ->
            if (!doc.exists()) {
                userDoc.set(userData)
            } else {
                userDoc.update(
                    mapOf(
                        "displayName" to (user.displayName ?: doc.getString("displayName")),
                        "photoUrl" to (user.photoUrl?.toString() ?: doc.getString("photoUrl"))
                    )
                )
            }

            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }

    private fun handleAccountCollision(account: GoogleSignInAccount) {
        auth.fetchSignInMethodsForEmail(account.email!!).addOnSuccessListener { result ->
            val providers = result.signInMethods ?: emptyList<String>()
            if (providers.contains(EmailAuthProvider.EMAIL_PASSWORD_SIGN_IN_METHOD)) {
                Toast.makeText(
                    this, "This email is already registered.", Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun sendPasswordReset() {
        val email = edtEmail.text.toString().trim()
        if (email.isEmpty()) {
            Toast.makeText(this, "Enter your email to reset password", Toast.LENGTH_SHORT).show()
            return
        }
        auth.sendPasswordResetEmail(email).addOnSuccessListener {
            Toast.makeText(this, "Password reset email sent", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener {
            Toast.makeText(
                this, "Failed to send reset email", Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun goToRegister() {
        startActivity(Intent(this, RegisterActivity::class.java))
        finish()
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(
            this, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(
                        this@LoginActivity, "Authentication Failure: $errString", Toast.LENGTH_SHORT
                    ).show()
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)

                    val savedToken = sharedPref.getString("google_last_id_token", null)

                    if (savedToken != null) {
                        val credential = GoogleAuthProvider.getCredential(savedToken, null)

                        auth.signInWithCredential(credential).addOnSuccessListener {
                            Toast.makeText(
                                this@LoginActivity,
                                "Biometric Google Login Successful!",
                                Toast.LENGTH_SHORT
                            ).show()

                            startActivity(Intent(this@LoginActivity, HomeActivity::class.java))
                            finish()
                        }.addOnFailureListener {
                            Toast.makeText(
                                this@LoginActivity,
                                "Biometric sign-in failed",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        Toast.makeText(
                            this@LoginActivity,
                            "No Google account linked to biometric login.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }


                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(this@LoginActivity, "Authentication Failed", Toast.LENGTH_SHORT)
                        .show()
                }
            })

        val promptInfo = BiometricPrompt.PromptInfo.Builder().setTitle("Login with Biometrics")
            .setSubtitle("Use your phones biometric data to login").setNegativeButtonText("Cancel").build()

        val biometricManager = BiometricManager.from(this)
        when (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> biometricPrompt.authenticate(promptInfo)
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> Toast.makeText(
                this, "No biometric hardware available", Toast.LENGTH_SHORT
            ).show()

            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> Toast.makeText(
                this, "Biometric hardware unavailable", Toast.LENGTH_SHORT
            ).show()

            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Toast.makeText(
                this, "No fingerprints enrolled. Please register in settings.", Toast.LENGTH_SHORT
            ).show()
        }
    }
}