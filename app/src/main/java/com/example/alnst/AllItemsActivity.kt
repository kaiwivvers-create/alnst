package com.example.alnst

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat

class AllItemsActivity : ComponentActivity() {
    private lateinit var titleView: TextView
    private lateinit var itemCountView: TextView
    private lateinit var gridLayout: GridLayout
    private lateinit var emptyStateView: TextView
    private lateinit var searchInput: EditText
    private lateinit var filterContainer: LinearLayout
    private lateinit var userManager: UserManager
    private var currentUsername: String? = null
    private val activeFilters = linkedSetOf<String>()
    private var searchQuery: String = ""
    private val allItems = mutableListOf<AllItem>()
    private val itemStates = mutableMapOf<String, CategoryActivity.ItemState>()

    data class AllItem(
        val id: String,
        val name: String,
        val categoryName: String,
        val categoryDescription: String,
        val categoryImageUri: String?,
        val filters: List<String>,
        val imageUri: String?,
        val imageRes: Int
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_all_items)

        userManager = UserManager(this)
        currentUsername = userManager.getCurrentUsername()

        titleView = findViewById(R.id.allItemsTitle)
        itemCountView = findViewById(R.id.allItemsCount)
        gridLayout = findViewById(R.id.allItemsGrid)
        emptyStateView = findViewById(R.id.allItemsEmptyState)
        searchInput = findViewById(R.id.allItemsSearchInput)
        filterContainer = findViewById(R.id.allItemsFilterContainer)

        loadAllItems()
        loadAllItemStates()
        renderItems()

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString().orEmpty().trim()
                renderItems()
            }
        })

        findViewById<Button>(R.id.backButton).setOnClickListener {
            finish()
        }
    }

    private fun loadCategories(): List<HomeActivity.CategoryItem> {
        val stored = getSharedPreferences("home_categories", Context.MODE_PRIVATE)
            .getString("category_names", null)
            ?.split("|||")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.mapIndexed { index, entry -> parseCategoryItem(entry, index) }

        return if (stored.isNullOrEmpty()) {
            listOf(
                HomeActivity.CategoryItem("Featured Moments", "Highlights and standout scenes curated for the front page.", null),
                HomeActivity.CategoryItem("Contestant Archive", "Browse profiles, visuals, and notes from every contestant lane.", null),
                HomeActivity.CategoryItem("Audience Picks", "Community favorites, trending reactions, and fan-selected moments.", null)
            )
        } else {
            stored
        }
    }

    private fun parseCategoryItem(entry: String, index: Int): HomeActivity.CategoryItem {
        val parts = entry.split("~~~")
        val name = unescape(parts.firstOrNull().orEmpty()).trim()
        val description = if (parts.size >= 2) unescape(parts[1]) else ""
        val imageUri = if (parts.size >= 3) unescape(parts[2]).ifBlank { null } else null
        return HomeActivity.CategoryItem(
            name = if (name.isEmpty()) "Category ${index + 1}" else name,
            description = description,
            imageUri = imageUri
        )
    }

    private fun loadAllItems() {
        val categories = loadCategories()
        val prefs = getSharedPreferences("category_item_states", Context.MODE_PRIVATE)

        categories.forEach { category ->
            val categoryName = category.name
            val categoryDescription = category.description
            val categoryImageUri = category.imageUri
            val itemsKey = "defs_${slug(categoryName)}"
            val stored = prefs.getString(itemsKey, null).orEmpty()

            if (stored.isNotBlank()) {
                val items = stored.split("|||")
                    .mapIndexedNotNull { index, entry ->
                        val parts = entry.split("~~~")
                        if (parts.size >= 4) {
                            val filters = if (parts.size >= 5) {
                                unescape(parts[2])
                                    .split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                            } else {
                                defaultFiltersFor(index)
                            }
                            val imageUriField = if (parts.size >= 5) parts[3] else parts[2]
                            val imageResField = if (parts.size >= 5) parts[4] else parts[3]
                            AllItem(
                                id = unescape(parts[0]),
                                name = unescape(parts[1]),
                                categoryName = categoryName,
                                categoryDescription = categoryDescription,
                                categoryImageUri = categoryImageUri,
                                filters = filters,
                                imageUri = unescape(imageUriField).ifBlank { null },
                                imageRes = imageResField.toIntOrNull() ?: resolveDefaultArtwork(index)
                            )
                        } else null
                    }
                allItems.addAll(items)
            }
        }
    }

    private fun loadAllItemStates() {
        allItems.forEach { item ->
            val prefsKey = buildPrefsKey(item.categoryName)
            val stored = getSharedPreferences("category_item_states", Context.MODE_PRIVATE)
                .getString(prefsKey, null)
                .orEmpty()

            if (stored.isNotBlank()) {
                val states = stored.split("|||")
                    .mapNotNull { entry ->
                        val parts = entry.split("~~~")
                        if (parts.size >= 4) {
                            val itemId = unescape(parts[0])
                            val obtained = parts[1].toBooleanStrictOrNull() ?: false
                            val copies = parts[2].toIntOrNull() ?: 0
                            val wishlist = parts[3].toBooleanStrictOrNull() ?: false
                            val saved = if (parts.size >= 5) parts[4].toBooleanStrictOrNull() ?: false else false
                            itemId to CategoryActivity.ItemState(obtained, copies, wishlist, saved)
                        } else null
                    }
                    .toMap()
                itemStates.putAll(states)
            }
        }
    }

    private fun renderItems() {
        gridLayout.removeAllViews()
        renderFilterChips()

        val sortedItems = allItems.sortedWith(
            compareByDescending<AllItem> { itemStates[it.id]?.saved == true }
                .thenByDescending { itemStates[it.id]?.wishlist == true }
                .thenBy { it.categoryName }
                .thenBy { it.name }
        ).filter { item ->
            matchesSearch(item) && matchesFilter(item)
        }

        sortedItems.forEach { item ->
            val card = LayoutInflater.from(this)
                .inflate(R.layout.item_collectible, gridLayout, false)

            val image = card.findViewById<ImageView>(R.id.itemImage)
            val name = card.findViewById<TextView>(R.id.itemName)
            val badge = card.findViewById<TextView>(R.id.itemBadge)
            val wishlistPin = card.findViewById<TextView>(R.id.itemWishlistPin)
            val state = itemStates[item.id] ?: CategoryActivity.ItemState()

            bindImage(image, item.imageUri, item.imageRes)
            name.text = "${item.categoryName}: ${item.name}"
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
                showItemDialog(item, state)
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

        val filters = allItems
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

    private fun matchesSearch(item: AllItem): Boolean {
        if (searchQuery.isBlank()) return true
        val query = searchQuery.lowercase()
        return item.name.lowercase().contains(query) ||
            item.categoryName.lowercase().contains(query) ||
            item.filters.any { it.lowercase().contains(query) }
    }

    private fun matchesFilter(item: AllItem): Boolean {
        if (activeFilters.isEmpty()) return true
        return activeFilters.all { selected ->
            item.filters.any { it.equals(selected, ignoreCase = true) }
        }
    }

    private fun showItemDialog(item: AllItem, currentState: CategoryActivity.ItemState) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(item.name)
            .setMessage("${item.categoryName}\n\n${item.categoryDescription}")
            .setPositiveButton(android.R.string.ok, null)
            .show()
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

    private fun bindBadge(badge: TextView, state: CategoryActivity.ItemState) {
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

    private fun buildPrefsKey(categoryName: String): String {
        val userPrefix = if (currentUsername.isNullOrBlank()) "" else "${currentUsername}_"
        return "items_${userPrefix}${slug(categoryName)}"
    }

    private fun slug(value: String): String {
        return value.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "category" }
    }

    private fun unescape(value: String): String {
        return value
            .replace("%7E%7E%7E", "~~~")
            .replace("%7C%7C%7C", "|||")
            .replace("%25", "%")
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

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        fun createIntent(context: Context): Intent {
            return Intent(context, AllItemsActivity::class.java)
        }
    }
}
