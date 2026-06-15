package com.example.alnst

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

class RegisterActivity : ComponentActivity() {
    private lateinit var userManager: UserManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        userManager = UserManager(this)

        val usernameInput = findViewById<EditText>(R.id.usernameInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)
        val confirmPasswordInput = findViewById<EditText>(R.id.confirmPasswordInput)

        findViewById<Button>(R.id.registerButton).setOnClickListener {
            val username = usernameInput.text.toString().trim()
            val password = passwordInput.text.toString()
            val confirmPassword = confirmPasswordInput.text.toString()

            when {
                username.isBlank() -> {
                    Toast.makeText(this, R.string.register_username_error, Toast.LENGTH_SHORT).show()
                }
                password.isBlank() -> {
                    Toast.makeText(this, R.string.register_password_error, Toast.LENGTH_SHORT).show()
                }
                password != confirmPassword -> {
                    Toast.makeText(this, R.string.register_password_mismatch, Toast.LENGTH_SHORT).show()
                }
                userManager.userExists(username) -> {
                    Toast.makeText(this, R.string.register_username_taken, Toast.LENGTH_SHORT).show()
                }
                userManager.registerUser(username, password) -> {
                    Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show()
                    finish()
                }
                else -> {
                    Toast.makeText(this, R.string.register_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<TextView>(R.id.loginPrompt).setOnClickListener {
            finish()
        }
    }
}
