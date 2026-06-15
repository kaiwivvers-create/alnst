package com.example.alnst

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    private lateinit var userManager: UserManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        userManager = UserManager(this)

        val usernameInput = findViewById<EditText>(R.id.emailInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)

        findViewById<Button>(R.id.loginButton).setOnClickListener {
            val username = usernameInput.text.toString().trim()
            val password = passwordInput.text.toString()
            val user = userManager.loginUser(username, password)

            if (user != null) {
                userManager.setCurrentUsername(user.username)
                startActivity(HomeActivity.createIntent(this, isAdmin = user.isAdmin))
            } else {
                Toast.makeText(this, R.string.login_invalid_credentials, Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<TextView>(R.id.forgot_password).setOnClickListener {
            Toast.makeText(this, R.string.login_demo_accounts, Toast.LENGTH_LONG).show()
        }

        findViewById<TextView>(R.id.joinPrompt).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }
}
