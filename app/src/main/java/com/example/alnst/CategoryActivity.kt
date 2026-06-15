package com.example.alnst

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class CategoryActivity : ComponentActivity() {
    private lateinit var contextLabelView: TextView
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var itemCountView: TextView
    private lateinit var gridLayout: GridLayout
    private lateinit var emptyStateView: TextView
    private lateinit var adminPanel: View
    private lateinit var searchInput: EditText
    private lateinit var filterContainer: LinearLayout
    private lateinit var categoryName: String
    private lateinit var categoryDescription: String
    private var categoryImageUri: String? = null
    private var isAdmin = false
    private var currentUsername: String? = null
    private val activeFilters = linkedSetOf<String>()
    private var searchQuery: String = ""
    private val itemStates = mutableMapOf<String, ItemState>()
    private val itemDefinitions = mutableListOf<ItemDefinition>()
    private var pendingImageSelection: ((Uri?) -> Unit)? = null
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        pendingImageSelection?.invoke(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category)

        contextLabelView = findViewById(R.id.categoryContextLabel)
        titleView = findViewById(R.id.categoryTitle)
        subtitleView = findViewById(R.id.categorySubtitle)
        itemCountView = findViewById(R.id.categoryItemCount)
        gridLayout = findViewById(R.id.itemGrid)
        emptyStateView = findViewById(R.id.emptyState)
        adminPanel = findViewById(R.id.adminItemPanel)
        searchInput = findViewById(R.id.searchInput)
        filterContainer = findViewById(R.id.filterContainer)

        categoryName = intent.getStringExtra(EXTRA_CATEGORY_NAME).orEmpty()
        categoryDescription = intent.getStringExtra(EXTRA_CATEGORY_DESCRIPTION).orEmpty()
        categoryImageUri = intent.getStringExtra(EXTRA_CATEGORY_IMAGE_URI)
        isAdmin = intent.getBooleanExtra(EXTRA_IS_ADMIN, false)
        currentUsername = intent.getStringExtra(EXTRA_USERNAME)

        contextLabelView.text = getString(R.string.category_context_label, categoryName)
        titleView.text = categoryName
        subtitleView.text = categoryDescription

        adminPanel.visibility = if (isAdmin) View.VISIBLE else View.GONE
        itemDefinitions.addAll(loadItemDefinitions())
        itemStates.putAll(loadItemStates())
        renderItems()

        findViewById<Button>(R.id.addItemButton).setOnClickListener {
            showItemEditorDialog()
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString().orEmpty().trim()
                renderItems()
            }
        })
    }

    private fun renderItems() {
        gridLayout.removeAllViews()
        renderFilterChips()

        val sortedItems = itemDefinitions.sortedWith(
            compareByDescending<ItemDefinition> { itemStates[it.id]?.wishlist == true }
                .thenBy { it.name }
        )
            .filter { item ->
                matchesSearch(item) && matchesFilter(item)
            }

        sortedItems.forEach { item ->
            val card = LayoutInflater.from(this)
                .inflate(R.layout.item_collectible, gridLayout, false)

            val image = card.findViewById<ImageView>(R.id.itemImage)
            val name = card.findViewById<TextView>(R.id.itemName)
            val badge = card.findViewById<TextView>(R.id.itemBadge)
            val wishlistPin = card.findViewById<TextView>(R.id.itemWishlistPin)
            val state = itemStates[item.id] ?: ItemState()

            bindImage(image, item.imageUri, item.imageRes)
            name.text = item.name
            wishlistPin.visibility = if (state.wishlist) View.VISIBLE else View.GONE
            bindBadge(badge, state)

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(188)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(0, 0, 0, dp(16))
            }
            card.layoutParams = params

            card.setOnClickListener {
                if (isAdmin) {
                    showItemEditorDialog(existingItem = item)
                } else {
                    showItemDialog(item, state)
                }
            }

            gridLayout.addView(card)
        }

        emptyStateView.visibility = if (sortedItems.isEmpty()) View.VISIBLE else View.GONE
        itemCountView.text = resources.getQuantityString(
            R.plurals.category_item_count,
            sortedItems.size,
            sortedItems.size
        )
    }

    private fun renderFilterChips() {
        filterContainer.removeAllViews()

        val filters = itemDefinitions
            .flatMap { it.filters }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        if (filters.isEmpty()) {
            return
        }

        filterContainer.addView(createFilterChip(getString(R.string.category_filter_all), null))
        filters.forEach { filter ->
            filterContainer.addView(createFilterChip(filter, filter))
        }
    }

    private fun createFilterChip(label: String, filterValue: String?): TextView {
        val isAllChip = filterValue == null
        val isSelected = if (isAllChip) activeFilters.isEmpty() else activeFilters.contains(filterValue)

        return TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isSelected) R.color.stage_black else R.color.stage_soft_white
                )
            )
            background = ContextCompat.getDrawable(
                context,
                if (isSelected) {
                    R.drawable.bg_filter_chip_active
                } else {
                    R.drawable.bg_filter_chip
                }
            )
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.marginEnd = dp(10)
            layoutParams = params
            setOnClickListener {
                if (isAllChip) {
                    activeFilters.clear()
                } else if (filterValue != null) {
                    if (activeFilters.contains(filterValue)) {
                        activeFilters.remove(filterValue)
                    } else {
                        activeFilters.add(filterValue)
                    }
                }
                renderItems()
            }
        }
    }

    private fun matchesSearch(item: ItemDefinition): Boolean {
        if (searchQuery.isBlank()) return true
        val query = searchQuery.lowercase()
        return item.name.lowercase().contains(query) ||
            item.filters.any { it.lowercase().contains(query) }
    }

    private fun matchesFilter(item: ItemDefinition): Boolean {
        if (activeFilters.isEmpty()) return true
        return activeFilters.all { selected ->
            item.filters.any { it.equals(selected, ignoreCase = true) }
        }
    }

    private fun showItemDialog(item: ItemDefinition, currentState: ItemState) {
        val obtainedCheck = CheckBox(this).apply {
            text = getString(R.string.category_obtained_label)
            isChecked = currentState.obtained
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
        }

        val wishlistCheck = CheckBox(this).apply {
            text = getString(R.string.category_wishlist_label)
            isChecked = currentState.wishlist
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
        }

        val savedCheck = CheckBox(this).apply {
            text = getString(R.string.category_saved_label)
            isChecked = currentState.saved
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
        }

        val copiesInput = EditText(this).apply {
            hint = getString(R.string.category_copies_hint)
            inputType = InputType.TYPE_CLASS_NUMBER
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_input)
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setHintTextColor(ContextCompat.getColor(context, R.color.stage_hint))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setText(if (currentState.copies > 0) currentState.copies.toString() else "")
        }

        val dialogLayout = GridLayout(this).apply {
            rowCount = 4
            columnCount = 1
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(obtainedCheck)
            addView(copiesInput, GridLayout.LayoutParams().apply {
                width = GridLayout.LayoutParams.MATCH_PARENT
                setMargins(0, dp(10), 0, 0)
            })
            addView(wishlistCheck, GridLayout.LayoutParams().apply {
                width = GridLayout.LayoutParams.WRAP_CONTENT
                setMargins(0, dp(12), 0, 0)
            })
            addView(savedCheck, GridLayout.LayoutParams().apply {
                width = GridLayout.LayoutParams.WRAP_CONTENT
                setMargins(0, dp(12), 0, 0)
            })
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(item.name)
            .setMessage(
                if (isAdmin) {
                    getString(R.string.category_dialog_admin_note)
                } else {
                    getString(R.string.category_dialog_note)
                }
            )
            .setView(dialogLayout)
            .setPositiveButton(R.string.home_save_category_action) { _, _ ->
                val copies = copiesInput.text.toString().toIntOrNull() ?: 0
                val obtained = obtainedCheck.isChecked
                val normalizedCopies = when {
                    obtained && copies <= 0 -> 1
                    obtained -> copies
                    else -> 0
                }

                itemStates[item.id] = ItemState(
                    obtained = obtained,
                    copies = normalizedCopies,
                    wishlist = wishlistCheck.isChecked,
                    saved = savedCheck.isChecked
                )
                saveItemStates()
                renderItems()
            }
            .setNeutralButton(R.string.category_reset_action) { _, _ ->
                itemStates.remove(item.id)
                saveItemStates()
                renderItems()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun bindBadge(badge: TextView, state: ItemState) {
        if (state.obtained) {
            badge.background = ContextCompat.getDrawable(this, R.drawable.bg_status_badge_blue)
            badge.text = if (state.copies > 0) state.copies.toString() else ""
            badge.contentDescription = getString(R.string.category_obtained_label)
        } else {
            badge.background = ContextCompat.getDrawable(this, R.drawable.bg_status_badge_red)
            badge.text = ""
            badge.contentDescription = getString(R.string.category_not_obtained_label)
        }
    }

    private fun showItemEditorDialog(existingItem: ItemDefinition? = null) {
        val nameInput = EditText(this).apply {
            hint = getString(R.string.category_item_name_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_input)
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setHintTextColor(ContextCompat.getColor(context, R.color.stage_hint))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setText(existingItem?.name.orEmpty())
        }

        val filterInput = EditText(this).apply {
            hint = getString(R.string.category_filter_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_input)
            setTextColor(ContextCompat.getColor(context, R.color.stage_soft_white))
            setHintTextColor(ContextCompat.getColor(context, R.color.stage_hint))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setText(existingItem?.filters?.joinToString(", ").orEmpty())
        }

        var selectedImageUri = existingItem?.imageUri
        val imagePreview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(150)
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = ContextCompat.getDrawable(context, R.drawable.bg_item_card)
        }

        val updatePreview = {
            bindImage(
                imagePreview,
                selectedImageUri,
                existingItem?.imageRes ?: resolveDefaultArtwork(itemDefinitions.size)
            )
        }
        updatePreview()

        val chooseImageButton = Button(this).apply {
            background = ContextCompat.getDrawable(context, R.drawable.bg_stage_button)
            setTextColor(ContextCompat.getColor(context, R.color.stage_black))
            text = getString(R.string.home_pick_image_action)
            isAllCaps = false
            setOnClickListener {
                pendingImageSelection = { uri ->
                    selectedImageUri = uri?.toString()
                    updatePreview()
                }
                pickImageLauncher.launch(arrayOf("image/*"))
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(imagePreview)
            addView(nameInput, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dp(12) })
            addView(filterInput, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dp(10) })
            addView(chooseImageButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).also { it.topMargin = dp(10) })
        }

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(
                if (existingItem == null) {
                    getString(R.string.category_add_item_action)
                } else {
                    getString(R.string.category_edit_item_action)
                }
            )
            .setView(layout)
            .setPositiveButton(R.string.home_save_category_action) { _, _ ->
                val name = nameInput.text.toString().trim()
                val filters = filterInput.text.toString()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                if (name.isBlank()) {
                    Toast.makeText(this, R.string.category_item_name_error, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (existingItem == null) {
                    itemDefinitions.add(
                        ItemDefinition(
                            id = "${slug(categoryName)}_${System.currentTimeMillis()}",
                            name = name,
                            filters = filters,
                            imageUri = selectedImageUri,
                            imageRes = resolveDefaultArtwork(itemDefinitions.size)
                        )
                    )
                } else {
                    val index = itemDefinitions.indexOfFirst { it.id == existingItem.id }
                    if (index >= 0) {
                        itemDefinitions[index] = existingItem.copy(
                            name = name,
                            filters = filters,
                            imageUri = selectedImageUri
                        )
                    }
                }
                saveItemDefinitions()
                renderItems()
            }
            .setNegativeButton(android.R.string.cancel, null)

        if (existingItem != null) {
            dialog.setNeutralButton(R.string.home_delete_category_action) { _, _ ->
                itemDefinitions.removeAll { it.id == existingItem.id }
                itemStates.remove(existingItem.id)
                saveItemDefinitions()
                saveItemStates()
                renderItems()
            }
        }

        dialog.show()
    }

    private fun bindImage(image: ImageView, imageUri: String?, fallbackRes: Int) {
        if (imageUri.isNullOrBlank()) {
            image.setImageResource(fallbackRes)
            return
        }

        runCatching {
            image.setImageURI(Uri.parse(imageUri))
        }.onFailure {
            image.setImageResource(fallbackRes)
        }
    }

    private fun loadItemStates(): Map<String, ItemState> {
        val stored = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(buildPrefsKey(categoryName), null)
            .orEmpty()

        if (stored.isBlank()) return emptyMap()

        return stored.split(ENTRY_DELIMITER)
            .mapNotNull { entry ->
                val parts = entry.split(FIELD_DELIMITER)
                if (parts.size < 4) return@mapNotNull null

                val itemId = unescape(parts[0])
                val obtained = parts[1].toBooleanStrictOrNull() ?: false
                val copies = parts[2].toIntOrNull() ?: 0
                val wishlist = parts[3].toBooleanStrictOrNull() ?: false
                val saved = if (parts.size >= 5) parts[4].toBooleanStrictOrNull() ?: false else false
                itemId to ItemState(obtained, copies, wishlist, saved)
            }
            .toMap()
    }

    private fun saveItemStates() {
        val encoded = itemStates.entries.joinToString(ENTRY_DELIMITER) { (id, state) ->
            listOf(
                escape(id),
                state.obtained.toString(),
                state.copies.toString(),
                state.wishlist.toString(),
                state.saved.toString()
            ).joinToString(FIELD_DELIMITER)
        }

        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(buildPrefsKey(categoryName), encoded)
            .apply()
    }

    private fun loadItemDefinitions(): List<ItemDefinition> {
        val stored = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(buildItemsKey(categoryName), null)
            .orEmpty()

        if (stored.isBlank()) {
            return createDefaultItems(categoryName)
        }

        return stored.split(ENTRY_DELIMITER)
            .mapIndexedNotNull { index, entry ->
                val parts = entry.split(FIELD_DELIMITER)
                if (parts.size < 4) return@mapIndexedNotNull null
                val filters = if (parts.size >= 5) {
                    unescape(parts[2])
                        .split(TAG_DELIMITER)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                } else {
                    defaultFiltersFor(index)
                }
                val imageUriField = if (parts.size >= 5) parts[3] else parts[2]
                val imageResField = if (parts.size >= 5) parts[4] else parts[3]
                ItemDefinition(
                    id = unescape(parts[0]),
                    name = unescape(parts[1]),
                    filters = filters,
                    imageUri = unescape(imageUriField).ifBlank { null },
                    imageRes = imageResField.toIntOrNull() ?: resolveDefaultArtwork(index)
                )
            }
            .ifEmpty { createDefaultItems(categoryName) }
    }

    private fun saveItemDefinitions() {
        val encoded = itemDefinitions.joinToString(ENTRY_DELIMITER) { item ->
            listOf(
                escape(item.id),
                escape(item.name),
                escape(item.filters.joinToString(TAG_DELIMITER)),
                escape(item.imageUri.orEmpty()),
                item.imageRes.toString()
            ).joinToString(FIELD_DELIMITER)
        }

        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(buildItemsKey(categoryName), encoded)
            .apply()
    }

    private fun createDefaultItems(categoryName: String): List<ItemDefinition> {
        val itemNames = listOf(
            "Limited Card A",
            "Limited Card B",
            "Broadcast Cut",
            "Stage Print",
            "Concept Film",
            "Behind Shot",
            "Special Foil",
            "Finale Pull"
        )

        return itemNames.mapIndexed { index, name ->
            ItemDefinition(
                id = "${slug(categoryName)}_$index",
                name = name,
                filters = defaultFiltersFor(index),
                imageUri = categoryImageUri,
                imageRes = resolveDefaultArtwork(index)
            )
        }
    }

    private fun defaultFiltersFor(index: Int): List<String> {
        return when (index % 4) {
            0 -> listOf("Album", "Rare")
            1 -> listOf("PC", "Blue")
            2 -> listOf("Broadcast", "Limited")
            else -> listOf("Merch", "Stage")
        }
    }

    private fun resolveDefaultArtwork(index: Int): Int {
        return when (index % 4) {
            0 -> R.drawable.img_category_cosmic
            1 -> R.drawable.img_category_crowd
            2 -> R.drawable.img_category_archive
            else -> R.drawable.img_category_spotlight
        }
    }

    private fun buildPrefsKey(categoryName: String): String {
        val userPrefix = if (currentUsername.isNullOrBlank()) "" else "${currentUsername}_"
        return "items_${userPrefix}${slug(categoryName)}"
    }
    private fun buildItemsKey(categoryName: String): String = "defs_${slug(categoryName)}"

    private fun slug(value: String): String {
        return value.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "category" }
    }

    private fun escape(value: String): String {
        return value
            .replace("%", "%25")
            .replace(FIELD_DELIMITER, "%7E%7E%7E")
            .replace(ENTRY_DELIMITER, "%7C%7C%7C")
    }

    private fun unescape(value: String): String {
        return value
            .replace("%7E%7E%7E", FIELD_DELIMITER)
            .replace("%7C%7C%7C", ENTRY_DELIMITER)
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
        private const val PREFS_NAME = "category_item_states"
        private const val ENTRY_DELIMITER = "|||"
        private const val FIELD_DELIMITER = "~~~"
        private const val TAG_DELIMITER = ","

        private const val EXTRA_CATEGORY_NAME = "extra_category_name"
        private const val EXTRA_CATEGORY_DESCRIPTION = "extra_category_description"
        private const val EXTRA_CATEGORY_IMAGE_URI = "extra_category_image_uri"
        private const val EXTRA_IS_ADMIN = "extra_is_admin"
        private const val EXTRA_USERNAME = "extra_username"

        fun createIntent(
            context: Context,
            categoryName: String,
            categoryDescription: String,
            categoryImageUri: String?,
            isAdmin: Boolean,
            username: String?
        ): Intent {
            return Intent(context, CategoryActivity::class.java)
                .putExtra(EXTRA_CATEGORY_NAME, categoryName)
                .putExtra(EXTRA_CATEGORY_DESCRIPTION, categoryDescription)
                .putExtra(EXTRA_CATEGORY_IMAGE_URI, categoryImageUri)
                .putExtra(EXTRA_IS_ADMIN, isAdmin)
                .putExtra(EXTRA_USERNAME, username)
        }
    }

    data class ItemDefinition(
        val id: String,
        val name: String,
        val filters: List<String>,
        val imageUri: String?,
        val imageRes: Int
    )

    data class ItemState(
        val obtained: Boolean = false,
        val copies: Int = 0,
        val wishlist: Boolean = false,
        val saved: Boolean = false
    )
}
