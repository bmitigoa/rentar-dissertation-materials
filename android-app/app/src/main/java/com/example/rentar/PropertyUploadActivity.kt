package com.example.rentar

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

class PropertyUploadActivity : AppCompatActivity() {

    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val storage by lazy { FirebaseStorage.getInstance() }

    // Photos
    private val selectedImageUris = mutableListOf<Uri>()
    private var cameraImageUri: Uri? = null

    // UI
    private lateinit var imgPreview: ImageView
    private lateinit var btnPickImage: Button
    private lateinit var btnSubmit: Button
    private lateinit var tvUploadStatus: TextView
    private lateinit var tvGalleryLabel: TextView
    private lateinit var rvSelectedImages: RecyclerView

    // Adapter
    private lateinit var imagesAdapter: SelectedImagesAdapter

    private val openMultipleDocuments =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) {
                toast("No images selected")
                return@registerForActivityResult
            }
            selectedImageUris.clear()
            selectedImageUris.addAll(uris)
            refreshGalleryUI()
        }

    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (success && cameraImageUri != null) {
                selectedImageUris.clear()
                selectedImageUris.add(cameraImageUri!!)
                refreshGalleryUI()
            } else {
                toast("Camera cancelled")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!AuthManager.isLoggedIn()) {
            toast("Please login first")
            finish()
            return
        }

        setContentView(R.layout.activity_property_upload)

        // Inputs
        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etLocation = findViewById<EditText>(R.id.etLocation)
        val etBedrooms = findViewById<EditText>(R.id.etBedrooms)
        val etBathrooms = findViewById<EditText>(R.id.etBathrooms)
        val etPrice = findViewById<EditText>(R.id.etPrice)
        val etDescription = findViewById<EditText>(R.id.etDescription)

        // UI
        imgPreview = findViewById(R.id.imgPreview)
        btnPickImage = findViewById(R.id.btnPickImage)
        btnSubmit = findViewById(R.id.btnSubmitUpload)
        tvUploadStatus = findViewById(R.id.tvUploadStatus)
        tvGalleryLabel = findViewById(R.id.tvGalleryLabel)
        rvSelectedImages = findViewById(R.id.rvSelectedImages)

        imagesAdapter = SelectedImagesAdapter(
            items = selectedImageUris,
            onRemove = { uriToRemove ->
                selectedImageUris.remove(uriToRemove)
                refreshGalleryUI()
            }
        )

        rvSelectedImages.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvSelectedImages.adapter = imagesAdapter
        rvSelectedImages.setHasFixedSize(true)

        btnPickImage.setOnClickListener { showImageSourceDialog() }

        btnSubmit.setOnClickListener {
            val uid = AuthManager.uid()
            if (uid == null) {
                toast("Please login first")
                return@setOnClickListener
            }

            val title = etTitle.text.toString().trim()
            val locationName = etLocation.text.toString().trim()
            val bedrooms = etBedrooms.text.toString().toIntOrNull()
            val bathrooms = etBathrooms.text.toString().toIntOrNull()
            val quotedRent = etPrice.text.toString().toDoubleOrNull()
            val description = etDescription.text.toString().trim()

            if (title.isEmpty() || locationName.isEmpty() ||
                bedrooms == null || bathrooms == null ||
                quotedRent == null || description.isEmpty()
            ) {
                toast("Fill all fields correctly")
                return@setOnClickListener
            }

            if (selectedImageUris.isEmpty()) {
                toast("Please add 1+ property photos")
                return@setOnClickListener
            }

            lifecycleScope.launch {
                setUploading(true)
                try {
                    tvUploadStatus.text = "Predicting rent (ML)..."

                    val req = PredictionRequest(
                        bedroomsNum = bedrooms,
                        bathroomsNum = bathrooms,
                        locationStd = locationName,
                        propertyTypeStd = "apartment",
                        titleClean = cleanTitle(title)
                    )

                    val predictedRent = withContext(Dispatchers.IO) {
                        val resp = ApiClient.api.predict(req)
                        if (!resp.isSuccessful) {
                            val err = resp.errorBody()?.string()
                            throw RuntimeException("API ${resp.code()}: ${err ?: "unknown error"}")
                        }
                        resp.body()?.bestValue() ?: 0.0
                    }

                    val bandResult = RentUtils.bandFromQuotedVsPredicted(quotedRent, predictedRent)
                    val rentBand = bandResult.band
                    val rentRatio = bandResult.ratio

                    tvUploadStatus.text = "Saving property..."
                    val propertyRef = firestore.collection("properties").document()
                    val propertyId = propertyRef.id

                    val propertyData = hashMapOf(
                        "title" to title,
                        "locationName" to locationName,
                        "bedrooms" to bedrooms,
                        "bathrooms" to bathrooms,
                        "quotedRent" to quotedRent,
                        "description" to description,

                        "status" to "pending",
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),

                        "predictedRent" to predictedRent,
                        "rentBand" to rentBand,
                        "rentRatio" to rentRatio,

                        // AR placeholders
                        "arScale" to 0.4,
                        "arRotationY" to 180
                    )

                    propertyRef.set(propertyData).await()

                    // ✅ Collect ALL download urls
                    val uploadedUrls = mutableListOf<String>()
                    val total = selectedImageUris.size

                    for ((index, uri) in selectedImageUris.withIndex()) {
                        tvUploadStatus.text = "Uploading image ${index + 1} / $total..."
                        val downloadUrl = uploadOneImage(propertyId, uri)
                        uploadedUrls.add(downloadUrl)

                        tvUploadStatus.text = "Saving media ${index + 1} / $total..."
                        saveMediaDoc(propertyId, uri, downloadUrl)
                    }

                    // ✅ Save cover + imageUrls into the MAIN property document
                    val coverUrl = uploadedUrls.firstOrNull().orEmpty()

                    tvUploadStatus.text = "Saving image urls..."
                    propertyRef.set(
                        mapOf(
                            "coverImageUrl" to coverUrl,
                            "imageUrls" to uploadedUrls
                        ),
                        SetOptions.merge()
                    ).await()

                    tvUploadStatus.text = "Done ✅"
                    toast("Uploaded ✅ (Pending Admin Approval)")
                    setResult(RESULT_OK)
                    finish()

                } catch (e: Exception) {
                    Log.e("PROPERTY_UPLOAD", "Upload failed", e)
                    toast("Upload failed: ${e.message}")
                    tvUploadStatus.text = "Upload failed"
                    setUploading(false)
                }
            }
        }

        refreshGalleryUI()
    }

    private fun refreshGalleryUI() {
        if (selectedImageUris.isNotEmpty()) {
            imgPreview.setImageURI(selectedImageUris.first())
            tvGalleryLabel.text = "Selected ${selectedImageUris.size} image(s)"
        } else {
            imgPreview.setImageDrawable(null)
            tvGalleryLabel.text = ""
        }
        imagesAdapter.notifyDataSetChanged()
    }

    private fun showImageSourceDialog() {
        val options = arrayOf("Gallery (Pick multiple)", "Camera (One)", "Remove images")
        AlertDialog.Builder(this)
            .setTitle("Add Property Photos")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openMultipleDocuments.launch(arrayOf("image/*"))
                    1 -> launchCamera()
                    2 -> clearImages()
                }
            }
            .show()
    }

    private fun launchCamera() {
        val imageFile = File.createTempFile("prop_", ".jpg", cacheDir)
        cameraImageUri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            imageFile
        )
        cameraImageUri?.let { takePicture.launch(it) }
    }

    private fun clearImages() {
        selectedImageUris.clear()
        cameraImageUri = null
        tvUploadStatus.text = ""
        refreshGalleryUI()
        toast("Images removed")
    }

    private fun setUploading(uploading: Boolean) {
        btnSubmit.isEnabled = !uploading
        btnPickImage.isEnabled = !uploading
        btnSubmit.text = if (uploading) "Uploading..." else "Upload Property"
    }

    private fun cleanTitle(title: String): String {
        return title.lowercase(Locale.getDefault())
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private suspend fun uploadOneImage(propertyId: String, uri: Uri): String {
        return withContext(Dispatchers.IO) {
            val mediaId = UUID.randomUUID().toString()
            val imageRef = storage.reference.child("property_images/$propertyId/$mediaId.jpg")
            imageRef.putFile(uri).await()
            imageRef.downloadUrl.await().toString()
        }
    }

    private suspend fun saveMediaDoc(propertyId: String, sourceUri: Uri, imageUrl: String) {
        val mediaId = firestore.collection("tmp").document().id

        val mediaData = hashMapOf(
            "url" to imageUrl,
            "type" to "image",
            "source" to if (sourceUri == cameraImageUri) "camera" else "gallery",
            "createdAt" to FieldValue.serverTimestamp()
        )

        firestore.collection("properties")
            .document(propertyId)
            .collection("media")
            .document(mediaId)
            .set(mediaData)
            .await()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}