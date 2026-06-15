package com.example.alnst

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class HomeActivity : ComponentActivity() {
    private lateinit var categoriesContainer: LinearLayout
    private lateinit var categoryCountLabel: TextView
    private lateinit var adminPanel: View
    private lateinit var roleBadge: TextView
    private lateinit var searchInput: EditText
    private lateinit var userManager: UserManager
    private val categories = mutableListOf<CategoryItem>()
    private var isAdmin = false
    private var currentUsername: String? = null
    private var searchQuery: String = ""
    private val addCategoryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult

        val data = result.data ?: return@registerForActivityResult
        val name = data.getStringExtra(AddCategoryActivity.EXTRA_CATEGORY_NAME)?.trim().orEmpty()
        val description = data.getStringExtra(AddCategoryActivity.EXTRA_CATEGORY_DESCRIPTION)?.trim().orEmpty()
        val imageUri = data.getStringExtra(AddCategoryActivity.EXTRA_CATEGORY_IMAGE_URI)

        if (name.isBlank() || description.isBlank()) return@registerForActivityResult

        categories.add(
            CategoryItem(
                name = name,
                description = description,
                imageUri = imageUri
            )
        )
        saveCategories()
        renderCategories()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        userManager = UserManager(this)
        currentUsername = userManager.getCurrentUsername()

        categoriesContainer = findViewById(R.id.categoriesContainer)
        categoryCountLabel = findViewById(R.id.categoryCountLabel)
        adminPanel = findViewById(R.id.adminPanel)
        roleBadge = findViewById(R.id.roleBadge)
        searchInput = findViewById(R.id.homeSearchInput)
        isAdmin = intent.getBooleanExtra(EXTRA_IS_ADMIN, false)

        roleBadge.text = if (isAdmin) {
            getString(R.string.home_role_admin)
        } else {
            getString(R.string.home_role_user)
        }
        adminPanel.visibility = if (isAdmin) View.VISIBLE else View.GONE

        categories.addAll(loadCategories())
        renderCategories()

        findViewById<Button>(R.id.addCategoryButton).setOnClickListener {
            addCategoryLauncher.launch(Intent(this, AddCategoryActivity::class.java))
        }

        findViewById<Button>(R.id.allItemsButton).setOnClickListener {
            startActivity(AllItemsActivity.createIntent(this))
        }

        val userManagementButton = findViewById<Button>(R.id.userManagementButton)
        userManagementButton.visibility = if (isAdmin) View.VISIBLE else View.GONE
        userManagementButton.setOnClickListener {
            startActivity(UserManagementActivity.createIntent(this))
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString().orEmpty().trim()
                renderCategories()
            }
        })
    }

    private fun renderCategories() {
        categoriesContainer.removeAllViews()
        val filteredCategories = categories.filter { item ->
            matchesSearch(item)
        }

        filteredCategories.forEachIndexed { index, item ->
            categoriesContainer.addView(createCategoryCard(item, index))
        }
        categoryCountLabel.text = resources.getQuantityString(
            R.plurals.home_category_count,
            filteredCategories.size,
            filteredCategories.size
        )
    }

    private fun matchesSearch(item: CategoryItem): Boolean {
        if (searchQuery.isBlank()) return true
        val query = searchQuery.lowercase()
        return item.name.lowercase().contains(query) ||
            item.description.lowercase().contains(query)
    }

    private fun createCategoryCard(item: CategoryItem, index: Int): View {
        val card = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(220)
            ).also { params ->
                params.bottomMargin = dp(18)
            }
            background = ContextCompat.getDrawable(context, resolveCardBackground(index))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(
                    CategoryActivity.createIntent(
                        context = this@HomeActivity,
                        categoryName = item.name,
                        categoryDescription = item.description,
                        categoryImageUri = item.imageUri,
                        isAdmin = isAdmin,
                        username = currentUsername
                    )
                )
            }
        }

        val imageView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            bindCategoryImage(this, item.imageUri, index)
        }

        val overlay = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = ContextCompat.getDrawable(context, R.drawable.bg_category_card_overlay)
        }

        val infoCluster = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).also { params ->
                params.setMargins(dp(20), dp(18), dp(20), dp(20))
            }
        }

        val tag = TextView(this).apply {
            text = getString(R.string.home_card_tag)
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.25f
            alpha = 0.75f
        }

        val subtitle = TextView(this).apply {
            text = item.description
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            alpha = 0.92f
            maxLines = 2
        }

        val editButton = TextView(this).apply {
            text = getString(R.string.home_edit_category_action)
            setTextColor(ContextCompat.getColor(context, R.color.stage_black))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_button)
            visibility = if (isAdmin) View.VISIBLE else View.GONE
            layoutParams = FrameLayout.LayoutParams(
                dp(88),
                dp(36),
                Gravity.TOP or Gravity.END
            ).also { params ->
                params.setMargins(dp(16), dp(16), dp(16), dp(16))
            }
            setOnClickListener {
                showEditCategoryDialog(item, index)
            }
        }

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(68),
                Gravity.BOTTOM
            )
            background = ContextCompat.getDrawable(context, R.drawable.bg_category_label_bar)
            setPadding(dp(20), dp(0), dp(20), dp(0))
        }

        val nameView = TextView(this).apply {
            text = item.name
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val metaView = TextView(this).apply {
            text = getString(R.string.home_card_meta, index + 1)
            setTextColor(ContextCompat.getColor(context, R.color.stage_glow_blue))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.22f
        }

        infoCluster.addView(tag)
        infoCluster.addView(subtitle)
        card.addView(imageView)
        card.addView(overlay)
        bottomBar.addView(nameView)
        bottomBar.addView(metaView)

        card.addView(infoCluster)
        card.addView(editButton)
        card.addView(bottomBar)
        return card
    }

    private fun resolveCardBackground(index: Int): Int {
        return when (index % 3) {
            0 -> R.drawable.bg_category_card_pink
            1 -> R.drawable.bg_category_card_blue
            else -> R.drawable.bg_category_card_gold
        }
    }

    private fun resolveDefaultCategoryArtwork(index: Int): Int {
        return when (index % DEFAULT_ARTWORK_COUNT) {
            0 -> R.drawable.img_category_cosmic
            1 -> R.drawable.img_category_crowd
            2 -> R.drawable.img_category_archive
            else -> R.drawable.img_category_spotlight
        }
    }

    private fun bindCategoryImage(imageView: ImageView, imageUri: String?, index: Int) {
        if (imageUri.isNullOrBlank()) {
            imageView.setImageResource(resolveDefaultCategoryArtwork(index))
            return
        }

        runCatching {
            imageView.setImageURI(Uri.parse(imageUri))
        }.onFailure {
            imageView.setImageResource(resolveDefaultCategoryArtwork(index))
        }
    }

    private fun showEditCategoryDialog(item: CategoryItem, index: Int) {
        val nameInput = EditText(this).apply {
            setText(item.name)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val descriptionInput = EditText(this).apply {
            setText(item.description)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            minLines = 3
            maxLines = 5
        }
        
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(TextView(this@HomeActivity).apply {
                text = "Category Name"
                setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            })
            addView(nameInput)
            addView(TextView(this@HomeActivity).apply {
                text = "Description"
                setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(dp(0), dp(12), dp(0), dp(0))
            })
            addView(descriptionInput)
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Edit Category")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val newName = nameInput.text.toString().trim()
                val newDescription = descriptionInput.text.toString().trim()
                if (newName.isNotBlank() && newDescription.isNotBlank()) {
                    categories[index] = item.copy(
                        name = newName,
                        description = newDescription
                    )
                    saveCategories()
                    renderCategories()
                }
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Delete") { _, _ ->
                categories.removeAt(index)
                saveCategories()
                renderCategories()
            }
            .show()
    }

    private fun loadCategories(): List<CategoryItem> {
        val stored = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CATEGORIES, null)
            ?.split(CATEGORY_DELIMITER)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.mapIndexed { index, entry -> parseCategoryItem(entry, index) }

        return if (stored.isNullOrEmpty()) {
            DEFAULT_CATEGORIES
        } else {
            stored
        }
    }

    private fun saveCategories() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(
                KEY_CATEGORIES,
                categories.joinToString(CATEGORY_DELIMITER) {
                    "${escapeField(it.name)}$FIELD_DELIMITER${escapeField(it.description)}$FIELD_DELIMITER${escapeField(it.imageUri.orEmpty())}"
                }
            )
            .apply()
    }

    private fun parseCategoryItem(entry: String, index: Int): CategoryItem {
        val parts = entry.split(FIELD_DELIMITER)
        val name = unescapeField(parts.firstOrNull().orEmpty()).trim()
        val description = parseStoredDescription(parts.getOrNull(1), index)
        val storedImageField = when {
            parts.size >= 3 -> parts.getOrNull(2).orEmpty()
            else -> parts.getOrNull(1).orEmpty()
        }
        val imageUri = parseStoredImageField(storedImageField)
        return CategoryItem(
            name = if (name.isEmpty()) DEFAULT_CATEGORIES[index % DEFAULT_CATEGORIES.size].name else name,
            description = description,
            imageUri = imageUri
        )
    }

    private fun parseStoredDescription(value: String?, index: Int): String {
        if (value.isNullOrEmpty()) {
            return DEFAULT_CATEGORIES[index % DEFAULT_CATEGORIES.size].description
        }

        val decoded = unescapeField(value)
        return if (decoded.contains("content://") || decoded.contains("file://")) {
            DEFAULT_CATEGORIES[index % DEFAULT_CATEGORIES.size].description
        } else {
            decoded
        }
    }

    private fun parseStoredImageField(value: String): String? {
        val decoded = unescapeField(value)
        if (decoded.isBlank()) {
            return null
        }

        return if (decoded.toIntOrNull() != null) {
            null
        } else {
            decoded
        }
    }

    private fun escapeField(value: String): String {
        return value
            .replace("%", "%25")
            .replace(FIELD_DELIMITER, "%7E%7E%7E")
            .replace(CATEGORY_DELIMITER, "%7C%7C%7C")
    }

    private fun unescapeField(value: String): String {
        return value
            .replace("%7E%7E%7E", FIELD_DELIMITER)
            .replace("%7C%7C%7C", CATEGORY_DELIMITER)
            .replace("%25", "%")
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        const val EXTRA_IS_ADMIN = "extra_is_admin"
        private const val PREFS_NAME = "home_categories"
        private const val KEY_CATEGORIES = "category_names"
        private const val CATEGORY_DELIMITER = "|||"
        private const val FIELD_DELIMITER = "~~~"
        private const val DEFAULT_ARTWORK_COUNT = 4
        private val DEFAULT_CATEGORIES = listOf(
            CategoryItem("Featured Moments", "Highlights and standout scenes curated for the front page.", null),
            CategoryItem("Contestant Archive", "Browse profiles, visuals, and notes from every contestant lane.", null),
            CategoryItem("Audience Picks", "Community favorites, trending reactions, and fan-selected moments.", null)
        )

        fun createIntent(context: Context, isAdmin: Boolean): Intent {
            return Intent(context, HomeActivity::class.java)
                .putExtra(EXTRA_IS_ADMIN, isAdmin)
        }
    }

    data class CategoryItem(
        val name: String,
        val description: String,
        val imageUri: String?
    )
}
