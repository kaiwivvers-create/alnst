package com.example.alnst

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class AddCategoryActivity : ComponentActivity() {
    private lateinit var nameInput: EditText
    private lateinit var descriptionInput: EditText
    private lateinit var imagePreview: ImageView
    private var selectedImageUri: String? = null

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
            selectedImageUri = uri.toString()
        }
        bindPreview()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_category)

        nameInput = findViewById(R.id.categoryNameInput)
        descriptionInput = findViewById(R.id.categoryDescriptionInput)
        imagePreview = findViewById(R.id.categoryImagePreview)

        bindPreview()

        findViewById<Button>(R.id.chooseImageButton).setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        findViewById<Button>(R.id.useDefaultImageButton).setOnClickListener {
            selectedImageUri = null
            bindPreview()
        }

        findViewById<Button>(R.id.saveCategoryButton).setOnClickListener {
            saveCategory()
        }
    }

    private fun saveCategory() {
        val name = nameInput.text.toString().trim()
        val description = descriptionInput.text.toString().trim()

        if (name.isBlank()) {
            Toast.makeText(this, R.string.home_add_category_error, Toast.LENGTH_SHORT).show()
            return
        }

        if (description.isBlank()) {
            Toast.makeText(this, R.string.add_category_description_error, Toast.LENGTH_SHORT).show()
            return
        }

        setResult(
            RESULT_OK,
            Intent()
                .putExtra(EXTRA_CATEGORY_NAME, name)
                .putExtra(EXTRA_CATEGORY_DESCRIPTION, description)
                .putExtra(EXTRA_CATEGORY_IMAGE_URI, selectedImageUri)
        )
        finish()
    }

    private fun bindPreview() {
        if (selectedImageUri.isNullOrBlank()) {
            imagePreview.setImageResource(R.drawable.img_category_cosmic)
        } else {
            imagePreview.setImageURI(Uri.parse(selectedImageUri))
        }
    }

    companion object {
        const val EXTRA_CATEGORY_NAME = "extra_category_name"
        const val EXTRA_CATEGORY_DESCRIPTION = "extra_category_description"
        const val EXTRA_CATEGORY_IMAGE_URI = "extra_category_image_uri"
    }
}
