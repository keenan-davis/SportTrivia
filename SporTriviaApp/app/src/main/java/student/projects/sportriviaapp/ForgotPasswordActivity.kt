package student.projects.sportriviaapp

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth

class ForgotPasswordActivity : AppCompatActivity() {
    private lateinit var edtEmail: EditText
    private lateinit var btnResetButton: Button
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.forgot_password)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layoutForgotPassword)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        auth = FirebaseAuth.getInstance()
        edtEmail = findViewById(R.id.edtEmail)
        btnResetButton = findViewById(R.id.btnResetPassword)
        val loginLink: View = findViewById(R.id.tvLoginLink)
        btnResetButton.setOnClickListener { sendPasswordReset() }

        //Navigate to Login
        loginLink.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    //Sends email to reset password
    private fun sendPasswordReset() {
        val email = edtEmail.text.toString().trim()
        if (email.isEmpty()) {
            Toast.makeText(this, "Enter your email to reset your password", Toast.LENGTH_SHORT).show()
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                Toast.makeText(this, "Password reset email sent", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to send reset email: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    fun onBackButtonClick(view: View) {
        finish()
    }

    fun onLoginClick(view: View) {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}