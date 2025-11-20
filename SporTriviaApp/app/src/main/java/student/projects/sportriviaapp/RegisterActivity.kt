//References:
//GeeksForGeeks. (23 July 2025). How to Validate a Password using Regular Expressions in Android?. https://www.geeksforgeeks.org/android/how-to-validate-a-password-using-regular-expressions-in-android/. [Accessed 4 October 2025].

package student.projects.sportriviaapp

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest

class RegisterActivity : AppCompatActivity() {
    private lateinit var edtEmailInput: EditText
    private lateinit var edtFullNameInput: EditText
    private lateinit var edtPasswordInput: EditText
    private lateinit var btnRegisterAction: Button
    private lateinit var btnGoogleRegister: Button
    private lateinit var imgBackArrow: ImageView
    private lateinit var tvLoginLink: TextView
    private lateinit var auth: FirebaseAuth
    private lateinit var googleSignInClient: GoogleSignInClient
    private lateinit var googleSignInLauncher: ActivityResultLauncher<Intent>
    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.register)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutRegister)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        auth = FirebaseAuth.getInstance()
        edtEmailInput = findViewById(R.id.edtEmailInput)
        edtFullNameInput = findViewById(R.id.edtFullNameInput)
        edtPasswordInput = findViewById(R.id.edtPasswordInput)
        btnRegisterAction = findViewById(R.id.btnRegisterAction)
        btnGoogleRegister = findViewById(R.id.btnGoogleRegister)
        imgBackArrow = findViewById(R.id.btnBackArrow)
        tvLoginLink = findViewById(R.id.tvLoginLink)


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
                Log.w("RegisterActivity", "Google registration failed: ${e.message}", e)
                Toast.makeText(this, "Google registration failed.", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        btnRegisterAction.setOnClickListener { registerWithEmail() }
        btnGoogleRegister.setOnClickListener { signUpWithGoogle() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                navigateToLogin()
            }
        })
    }

    private fun isPasswordStrong(password: String): Boolean {
        val passwordPattern =
            Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@\$!%*?&])[A-Za-z\\d@\$!%*?&]{8,}$")
        return password.matches(passwordPattern)
    }

    private fun registerWithEmail() {
        val email = edtEmailInput.text.toString().trim()
        val name = edtFullNameInput.text.toString().trim()
        val password = edtPasswordInput.text.toString().trim()

        if (email.isEmpty() || name.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isPasswordStrong(password)) {
            Toast.makeText(
                this,
                "Password must be at least 8 characters long that must include an uppercase, lowercase, number, and a special character.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        auth.createUserWithEmailAndPassword(email, password).addOnSuccessListener { result ->
            val profileUpdates = UserProfileChangeRequest.Builder().setDisplayName(name).build()
            result.user?.updateProfile(profileUpdates)?.addOnCompleteListener {
                Toast.makeText(this, "Registration successful!", Toast.LENGTH_SHORT).show()
                sharedPref.edit().putBoolean("biometric_enabled", true).apply()
                startActivity(Intent(this, HomeActivity::class.java))
                finish()
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Registration failed: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun signUpWithGoogle() {
        val signInIntent = googleSignInClient.signInIntent
        googleSignInLauncher.launch(signInIntent)
    }

    private fun firebaseAuthWithGoogle(account: GoogleSignInAccount) {
        val credential = GoogleAuthProvider.getCredential(account.idToken, null)

        auth.fetchSignInMethodsForEmail(account.email!!).addOnSuccessListener { result ->
            val providers = result.signInMethods ?: emptyList<String>()
            if (providers.contains(EmailAuthProvider.EMAIL_PASSWORD_SIGN_IN_METHOD)) {
                auth.signInWithEmailAndPassword(account.email!!, "TEMP_PASSWORD")
                    .addOnSuccessListener { emailUser ->
                        emailUser.user?.linkWithCredential(credential)?.addOnSuccessListener {
                            sharedPref.edit().putBoolean("biometric_enabled", true).apply()
                            startActivity(Intent(this, HomeActivity::class.java))
                            finish()
                        }?.addOnFailureListener { e ->
                            Toast.makeText(
                                this, "Linking failed", Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
            } else {
                auth.signInWithCredential(credential).addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        sharedPref.edit().putBoolean("biometric_enabled", true).apply()
                        startActivity(Intent(this, HomeActivity::class.java))
                        finish()
                    } else Toast.makeText(
                        this,
                        "Google Sign-In failed: ${task.exception?.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    override fun onStart() {
        super.onStart()
        auth.currentUser?.let {
            Toast.makeText(this, "Account Already Signed In! Log out first.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    fun onLoginLinkCLick(view: View) {
        navigateToLogin()
    }

    fun onBackButtonClick(view: View) {
        navigateToLogin()
    }
}