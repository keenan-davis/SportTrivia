//References:
//Android Developers. (2025). AlertDialog Builder Classes. https://developer.android.com/reference/androidx/appcompat/app/AlertDialog.Builder.  [Accessed 4 October 2025].
//Android Developers. (2025). Manifest Classes https://developer.android.com/reference/android/Manifest.permission. [Accessed 6 October 2025].
//Android Developers. (2025). Permission Checker Classes. https://developer.android.com/reference/androidx/core/content/PermissionChecker. [Accessed 4 October 2025].
//Android Developers. (2025). ActivityResultContracts.  https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts. https://developer.android.com/training/basics/intents/result. [Accessed 4 October 2025].
//Firebase. (2025). Firebase Authentication. https://firebase.google.com/docs/auth/android/manage-users. [Accessed 4 October 2025].
//Firebase. (2025). Cloud Firestore. https://firebase.google.com/docs/firestore/manage-data/add-data#kotlin_5. [Accessed 4 October 2025].

package student.projects.sportriviaapp

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class EditProfileActivity : AppCompatActivity() {
    private lateinit var imgPlayerProfile: ImageView
    private lateinit var edtPlayerEmail: EditText
    private lateinit var edtPlayerName: EditText
    private lateinit var tvPlayerPoints: TextView
    private lateinit var tvDisplayName: TextView
    private lateinit var edtPassword: EditText
    private lateinit var btnUpdateProfilePic: Button
    private lateinit var btnSaveChanges: Button
    private lateinit var takePhotoLauncher: ActivityResultLauncher<Uri>

    private var photoUri: Uri? = null
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                photoUri = it
                Glide.with(this).load(it).circleCrop().into(imgPlayerProfile)
            }
        }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) takePhoto() else Toast.makeText(
                this, "Camera permission denied", Toast.LENGTH_SHORT
            ).show()
        }

    private val sharedPref by lazy { getSharedPreferences("auth_prefs", Context.MODE_PRIVATE) }

    private var isOffline = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.edit_profile)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.scrollView)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = ContextCompat.getColor(this, R.color.statusBar)
        }

        imgPlayerProfile = findViewById(R.id.imgPlayerProfile)
        edtPlayerEmail = findViewById(R.id.edtEditEmail)
        edtPlayerName = findViewById(R.id.edtEditFullNameInput)
        tvDisplayName = findViewById(R.id.tvDisplayName)
        tvPlayerPoints = findViewById(R.id.playerPoints)
        edtPassword = findViewById(R.id.edtPasswordInput)
        btnUpdateProfilePic = findViewById(R.id.btnUpdateProfilePic)
        btnSaveChanges = findViewById(R.id.btnSaveChanges)

        isOffline = sharedPref.getBoolean("isOffline", false)
        if (isOffline) {
            tvDisplayName.text = "Player"
            tvPlayerPoints.text = getString(R.string.total_points, 0)
            imgPlayerProfile.setImageResource(R.drawable.ic_profile)
        }

        takePhotoLauncher =
            registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
                if (success && photoUri != null) {
                    Glide.with(this).load(photoUri).circleCrop().into(imgPlayerProfile)
                    Toast.makeText(this, "Photo captured!", Toast.LENGTH_SHORT).show()
                }
            }
        if (!isOffline) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                TokenHelper.saveTokenToFirestore(this, token)
            }
            loadUserInfo()
        }

        setupListeners()
    }

    private fun loadUserInfo() {
        val user = auth.currentUser ?: return
        val uid = user.uid

        firestore.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val name = doc.getString("displayName") ?: user.displayName ?: ""
            val email = doc.getString("email") ?: user.email ?: ""
            val photoBase64 = doc.getString("photoBase64")
            val totalScore = doc?.getLong("totalScore") ?: 0
            tvPlayerPoints.text = getString(R.string.total_points, totalScore)
            tvDisplayName.text = name
            edtPlayerName.setText(name)
            edtPlayerEmail.setText(email)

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

    private fun setupListeners() {
        imgPlayerProfile.setOnClickListener { showImagePickerOptions() }
        btnUpdateProfilePic.setOnClickListener { showImagePickerOptions() }
        btnSaveChanges.setOnClickListener { saveProfileChanges() }
    }

    //Getting image pickers
    //Methods taken from previous projects
    private fun showImagePickerOptions() {
        val options = arrayOf("Choose from Gallery", "Take Photo")
        AlertDialog.Builder(this).setTitle("Update Profile Picture").setItems(options) { _, which ->
            when (which) {
                0 -> pickFromGallery()
                1 -> takePhoto()
            }
        }.show()
    }

    private fun pickFromGallery() = pickImageLauncher.launch("image/*")

    private fun takePhoto() {
        if (PermissionChecker.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PermissionChecker.PERMISSION_GRANTED
        ) {
            createImageUri()?.let {
                photoUri = it
                takePhotoLauncher.launch(it)
            }
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun createImageUri(): Uri? {
        val imageName = "profile_${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, imageName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        return contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues
        )
    }

    private fun uriToBase64(uri: Uri): String? {
        return try {
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val byteArray = outputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            null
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


    //Saving the image uri to firebase
    private fun saveProfileChanges() {
        val user = auth.currentUser ?: return

        val updatedName = edtPlayerName.text.toString().trim()
        val updatedEmail = edtPlayerEmail.text.toString().trim()
        val updatedPassword = edtPassword.text.toString().trim()

        if (updatedName.isEmpty() || updatedEmail.isEmpty()) {
            Toast.makeText(this, "Name and email cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(updatedEmail).matches()) {
            Toast.makeText(this, "Invalid email address", Toast.LENGTH_SHORT).show()
            return
        }
        if (updatedPassword.isNotEmpty() && !isPasswordValid(updatedPassword)) {
            Toast.makeText(
                this,
                "Password must have at least 8 characters, an uppercase, lowercase, digit & a special character",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val profileUpdates = UserProfileChangeRequest.Builder().setDisplayName(updatedName)
            .setPhotoUri(photoUri ?: user.photoUrl).build()

        user.updateProfile(profileUpdates).addOnSuccessListener {
            if (updatedEmail != user.email) {
                user.updateEmail(updatedEmail).addOnSuccessListener {
                    handlePasswordUpdate(
                        user.uid, updatedName, updatedEmail, updatedPassword
                    )
                }.addOnFailureListener { e ->
                    Toast.makeText(
                        this, "Email update failed", Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                handlePasswordUpdate(user.uid, updatedName, updatedEmail, updatedPassword)
            }
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Profile update failed. Ensure you are online. If error persists, contact the SporTriva Support Team", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handlePasswordUpdate(uid: String, name: String, email: String, password: String) {
        val user = auth.currentUser ?: return
        if (password.isNotEmpty()) {
            user.updatePassword(password).addOnSuccessListener {
                saveUserToFirestore(uid, name, email)
            }.addOnFailureListener { e ->
                Toast.makeText(this, "Password update failed", Toast.LENGTH_SHORT)
                    .show()
            }
        } else {
            saveUserToFirestore(uid, name, email)
        }
    }

    private fun saveUserToFirestore(uid: String, name: String, email: String) {
        val userDocRef = firestore.collection("users").document(uid)
        val photoBase64 =
            photoUri?.let { uriToBase64(it) } ?: auth.currentUser?.photoUrl?.toString()

        val updatedData = mapOf(
            "displayName" to name, "email" to email, "photoBase64" to photoBase64
        )

        userDocRef.set(updatedData, SetOptions.merge()).addOnSuccessListener {
            Toast.makeText(this, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
            loadUserInfo()
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to update Firestore: ${it.message}", Toast.LENGTH_LONG)
                .show()
        }
    }

    private fun refreshUserProfile() {
        val user = auth.currentUser ?: return
        user.reload().addOnSuccessListener {
            val refreshedUser = auth.currentUser
            tvDisplayName.text = refreshedUser?.displayName ?: ""
            edtPlayerName.setText(refreshedUser?.displayName ?: "")
            edtPlayerEmail.setText(refreshedUser?.email ?: "")
            Glide.with(this).load(refreshedUser?.photoUrl ?: R.drawable.ic_profile)
                .placeholder(R.drawable.ic_profile).circleCrop().into(imgPlayerProfile)
        }
    }

    private fun isPasswordValid(password: String): Boolean {
        val regex = Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@#\$%^&+=!]).{8,}\$")
        return regex.matches(password)
    }

    override fun onResume() {
        super.onResume()
        loadUserInfo()
    }

    fun onProfileClick(view: View) {
        Toast.makeText(this, "Profile Image clicked!", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, ProfileActivity::class.java))
    }

    fun onBackButtonClick(view: View) {
        finish()
    }
}