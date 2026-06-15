package com.example.alnst

import android.content.Context
import android.content.SharedPreferences

class UserManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun registerUser(username: String, password: String): Boolean {
        val normalizedUsername = username.trim().lowercase()
        if (normalizedUsername.isBlank() || password.isBlank()) {
            return false
        }
        if (userExists(normalizedUsername)) {
            return false
        }

        val users = loadUsers().toMutableMap()
        val newUser = User(
            username = normalizedUsername,
            password = password,
            isAdmin = false,
            createdAt = System.currentTimeMillis()
        )
        users[normalizedUsername] = newUser
        saveUsers(users)
        return true
    }

    fun loginUser(username: String, password: String): User? {
        val normalizedUsername = username.trim().lowercase()
        val users = loadUsers().toMutableMap()
        val user = users[normalizedUsername]
        return if (user != null && user.password == password) user else null
    }

    fun userExists(username: String): Boolean {
        return loadUsers().containsKey(username.trim().lowercase())
    }

    fun getAllUsers(): Map<String, User> {
        return loadUsers()
    }

    fun deleteUser(username: String): Boolean {
        val normalizedUsername = username.trim().lowercase()
        if (normalizedUsername == DEFAULT_ADMIN_USERNAME) {
            return false // Cannot delete default admin
        }
        val users = loadUsers().toMutableMap()
        if (!users.containsKey(normalizedUsername)) {
            return false
        }
        users.remove(normalizedUsername)
        saveUsers(users)
        return true
    }

    fun setUserAdminStatus(username: String, isAdmin: Boolean): Boolean {
        val normalizedUsername = username.trim().lowercase()
        if (normalizedUsername == DEFAULT_ADMIN_USERNAME) {
            return false // Cannot change default admin status
        }
        val users = loadUsers().toMutableMap()
        val user = users[normalizedUsername] ?: return false
        users[normalizedUsername] = user.copy(isAdmin = isAdmin)
        saveUsers(users)
        return true
    }

    fun getCurrentUsername(): String? {
        return prefs.getString(KEY_CURRENT_USER, null)
    }

    fun setCurrentUsername(username: String?) {
        prefs.edit().putString(KEY_CURRENT_USER, username).apply()
    }

    fun logout() {
        prefs.edit().remove(KEY_CURRENT_USER).apply()
    }

    private fun loadUsers(): Map<String, User> {
        val stored = prefs.getString(KEY_USERS, null) ?: return createDefaultUsers()

        return try {
            stored.split(USER_DELIMITER)
                .mapNotNull { entry ->
                    val parts = entry.split(FIELD_DELIMITER)
                    if (parts.size >= 4) {
                        val username = unescape(parts[0])
                        val password = unescape(parts[1])
                        val isAdmin = parts[2].toBooleanStrictOrNull() ?: false
                        val createdAt = parts[3].toLongOrNull() ?: System.currentTimeMillis()
                        username to User(username, password, isAdmin, createdAt)
                    } else null
                }
                .toMap()
        } catch (e: Exception) {
            createDefaultUsers()
        }
    }

    private fun saveUsers(users: Map<String, User>) {
        val encoded = users.values.joinToString(USER_DELIMITER) { user ->
            listOf(
                escape(user.username),
                escape(user.password),
                user.isAdmin.toString(),
                user.createdAt.toString()
            ).joinToString(FIELD_DELIMITER)
        }
        prefs.edit().putString(KEY_USERS, encoded).apply()
    }

    private fun createDefaultUsers(): Map<String, User> {
        return mapOf(
            DEFAULT_ADMIN_USERNAME to User(
                username = DEFAULT_ADMIN_USERNAME,
                password = DEFAULT_ADMIN_PASSWORD,
                isAdmin = true,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    private fun escape(value: String): String {
        return value
            .replace("%", "%25")
            .replace(FIELD_DELIMITER, "%7E%7E%7E")
            .replace(USER_DELIMITER, "%7C%7C%7C")
    }

    private fun unescape(value: String): String {
        return value
            .replace("%7E%7E%7E", FIELD_DELIMITER)
            .replace("%7C%7C%7C", USER_DELIMITER)
            .replace("%25", "%")
    }

    companion object {
        private const val PREFS_NAME = "user_manager"
        private const val KEY_USERS = "users"
        private const val KEY_CURRENT_USER = "current_user"
        private const val USER_DELIMITER = "|||"
        private const val FIELD_DELIMITER = "~~~"
        const val DEFAULT_ADMIN_USERNAME = "kai"
        const val DEFAULT_ADMIN_PASSWORD = "250510"
    }

    data class User(
        val username: String,
        val password: String,
        val isAdmin: Boolean,
        val createdAt: Long
    )
}
