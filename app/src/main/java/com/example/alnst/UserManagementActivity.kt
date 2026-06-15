package com.example.alnst

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat

class UserManagementActivity : ComponentActivity() {
    private lateinit var userManager: UserManager
    private lateinit var usersContainer: LinearLayout
    private lateinit var emptyStateView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_management)

        userManager = UserManager(this)
        usersContainer = findViewById(R.id.usersContainer)
        emptyStateView = findViewById(R.id.usersEmptyState)

        findViewById<Button>(R.id.backButton).setOnClickListener {
            finish()
        }

        loadUsers()
    }

    private fun loadUsers() {
        usersContainer.removeAllViews()
        val users = userManager.getAllUsers()

        if (users.isEmpty()) {
            emptyStateView.visibility = View.VISIBLE
            return
        }

        emptyStateView.visibility = View.GONE

        users.forEach { (username, user) ->
            val userCard = createUserCard(username, user)
            usersContainer.addView(userCard)
        }
    }

    private fun createUserCard(username: String, user: UserManager.User): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { params ->
                params.bottomMargin = dp(12)
            }
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_panel)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val usernameText = TextView(this).apply {
            text = username
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val roleBadge = TextView(this).apply {
            text = if (user.isAdmin) "ADMIN" else "USER"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.stage_black))
            background = ContextCompat.getDrawable(
                context,
                if (user.isAdmin) R.drawable.bg_filter_chip_active else R.drawable.bg_filter_chip
            )
            setPadding(dp(12), dp(6), dp(12), dp(6))
            gravity = Gravity.CENTER
        }

        headerRow.addView(usernameText)
        headerRow.addView(roleBadge)

        val metaText = TextView(this).apply {
            text = "Joined: ${formatDate(user.createdAt)}"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(ContextCompat.getColor(context, R.color.stage_muted_text))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { params ->
                params.topMargin = dp(8)
            }
        }

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { params ->
                params.topMargin = dp(12)
            }
            gravity = Gravity.END
        }

        if (username != UserManager.DEFAULT_ADMIN_USERNAME) {
            val toggleAdminButton = Button(this).apply {
                text = if (user.isAdmin) "Remove Admin" else "Make Admin"
                background = ContextCompat.getDrawable(context, R.drawable.bg_stage_button)
                setTextColor(ContextCompat.getColor(context, R.color.stage_black))
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(40)
                ).also { params ->
                    params.marginEnd = dp(8)
                }
                setOnClickListener {
                    toggleAdminStatus(username, !user.isAdmin)
                }
            }

            val deleteButton = Button(this).apply {
                text = "Delete"
                background = ContextCompat.getDrawable(context, R.drawable.bg_stage_button)
                setTextColor(ContextCompat.getColor(context, R.color.stage_black))
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(40)
                )
                setOnClickListener {
                    showDeleteConfirmation(username)
                }
            }

            actionsRow.addView(toggleAdminButton)
            actionsRow.addView(deleteButton)
        } else {
            val protectedLabel = TextView(this).apply {
                text = "(Protected)"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(ContextCompat.getColor(context, R.color.stage_muted_text))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            actionsRow.addView(protectedLabel)
        }

        card.addView(headerRow)
        card.addView(metaText)
        card.addView(actionsRow)

        return card
    }

    private fun toggleAdminStatus(username: String, isAdmin: Boolean) {
        if (userManager.setUserAdminStatus(username, isAdmin)) {
            Toast.makeText(this, "Admin status updated", Toast.LENGTH_SHORT).show()
            loadUsers()
        } else {
            Toast.makeText(this, "Failed to update admin status", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDeleteConfirmation(username: String) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Delete User")
            .setMessage("Are you sure you want to delete user '$username'? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                if (userManager.deleteUser(username)) {
                    Toast.makeText(this, "User deleted", Toast.LENGTH_SHORT).show()
                    loadUsers()
                } else {
                    Toast.makeText(this, "Failed to delete user", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun formatDate(timestamp: Long): String {
        val date = java.util.Date(timestamp)
        val format = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
        return format.format(date)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        fun createIntent(context: Context): Intent {
            return Intent(context, UserManagementActivity::class.java)
        }
    }
}
