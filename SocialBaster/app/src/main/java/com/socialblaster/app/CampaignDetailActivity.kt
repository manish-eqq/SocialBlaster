package com.socialblaster.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.socialblaster.app.database.CampaignEntity
import com.socialblaster.app.database.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.socialblaster.app.api.RetrofitClient
import com.socialblaster.app.database.AppDatabase
import com.socialblaster.app.models.TaskCompletionRequest
import com.socialblaster.app.models.DeviceRegistrationRequest
import com.socialblaster.app.utils.CampaignManager
import com.socialblaster.app.utils.SharedPreferencesHelper
import com.google.android.material.button.MaterialButton
import com.google.firebase.messaging.FirebaseMessaging

class CampaignDetailActivity : AppCompatActivity() {
    
    private val TAG = "CampaignDetailActivity"
    
    // Header views
    private lateinit var btnBack: ImageButton
    private lateinit var tvCampaignName: TextView
    private lateinit var tvPlatformBadge: TextView
    private lateinit var tvTaskBadge: TextView
    
    // Hidden compatibility views
    private lateinit var tvPlatform: TextView
    private lateinit var tvTaskType: TextView
    
    // Content views
    private lateinit var tvInstructions: TextView
    private lateinit var tvTargetUrl: TextView
    private lateinit var cardCommentText: LinearLayout
    private lateinit var tvCommentCardTitle: TextView
    private lateinit var tvCommentText: TextView
    private lateinit var cardMedia: LinearLayout
    private lateinit var llMediaContainer: LinearLayout
    
    // Buttons
    private lateinit var btnOpenPlatform: MaterialButton
    private lateinit var btnMarkComplete: MaterialButton
    private lateinit var btnClose: MaterialButton
    private lateinit var btnCopyInstructions: MaterialButton
    private lateinit var btnCopyCommentText: MaterialButton
    
    private var campaignId: String? = null
    private var assignmentId: String? = null
    private var platform: String? = null
    private var targetUrl: String? = null
    private var taskType: String? = null
    private var commentText: String? = null
    
    private var isDeviceReady = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_campaign_detail)
        
        val fromNotification = intent.getBooleanExtra("FROM_NOTIFICATION", false)
        
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "📋 CampaignDetailActivity onCreate")
        Log.d(TAG, "   From Notification: $fromNotification")
        Log.d(TAG, "   Campaign ID: ${intent.getStringExtra("CAMPAIGN_ID")}")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        initViews()
        loadCampaignData()
        setupClickListeners()
        
        // Check device registration and auto-register if needed
        checkAndRegisterDevice()
    }
    
    private fun initViews() {
        // Header views
        btnBack = findViewById(R.id.btnBack)
        tvCampaignName = findViewById(R.id.tvCampaignName)
        tvPlatformBadge = findViewById(R.id.tvPlatformBadge)
        tvTaskBadge = findViewById(R.id.tvTaskBadge)
        
        // Hidden compatibility views
        tvPlatform = findViewById(R.id.tvPlatform)
        tvTaskType = findViewById(R.id.tvTaskType)
        
        // Content views
        tvInstructions = findViewById(R.id.tvInstructions)
        tvTargetUrl = findViewById(R.id.tvTargetUrl)
        cardCommentText = findViewById(R.id.cardCommentText)
        tvCommentCardTitle = findViewById(R.id.tvCommentCardTitle)
        tvCommentText = findViewById(R.id.tvCommentText)
        cardMedia = findViewById(R.id.cardMedia)
        llMediaContainer = findViewById(R.id.llMediaContainer)
        
        // Buttons
        btnOpenPlatform = findViewById(R.id.btnOpenPlatform)
        btnMarkComplete = findViewById(R.id.btnMarkComplete)
        btnClose = findViewById(R.id.btnClose)
        btnCopyInstructions = findViewById(R.id.btnCopyInstructions)
        btnCopyCommentText = findViewById(R.id.btnCopyCommentText)
    }
    
    private fun loadCampaignData() {
        // Get data from intent (from notification click)
        campaignId = intent.getStringExtra("CAMPAIGN_ID")
        assignmentId = intent.getStringExtra("ASSIGNMENT_ID")
        val campaignName = intent.getStringExtra("CAMPAIGN_NAME")
        platform = intent.getStringExtra("PLATFORM")
        taskType = intent.getStringExtra("TASK_TYPE")
        val intentTargetUrl = intent.getStringExtra("TARGET_URL")
        val intentInstructions = intent.getStringExtra("INSTRUCTIONS")
        commentText = intent.getStringExtra("COMMENT_TEXT")
        
        // Log all intent extras for debugging
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "📋 Campaign Detail Opened")
        Log.d(TAG, "Intent extras:")
        intent.extras?.keySet()?.forEach { key ->
            val value = intent.extras?.get(key)
            Log.d(TAG, "  $key = ${value?.toString()?.take(200)}")
        }
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "Campaign ID: $campaignId")
        Log.d(TAG, "Assignment ID: $assignmentId")
        Log.d(TAG, "Campaign Name: $campaignName")
        Log.d(TAG, "Platform: $platform")
        Log.d(TAG, "Task Type: $taskType")
        Log.d(TAG, "Target URL (from intent): $intentTargetUrl")
        Log.d(TAG, "Instructions (from intent): $intentInstructions")
        Log.d(TAG, "Comment Text (from intent): $commentText")
        
        // Check for media URLs in intent
        val intentMediaUrls = intent.getStringExtra("MEDIA_URLS") ?: intent.getStringExtra("media_urls")
        Log.d(TAG, "Media URLs (from intent): $intentMediaUrls")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        // Load additional data from saved campaigns or use intent data
        if (campaignId != null) {
            val savedCampaign = CampaignManager.getCampaign(this, campaignId!!)
            
            // Load from Room DB in background
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    Log.d(TAG, "loadCampaignData: Loading campaign from Room DB, ID: $campaignId")
                    val dao = AppDatabase.getCampaignDao(this@CampaignDetailActivity)
                    val campaignEntity = dao.getCampaignById(campaignId!!)
                    
                    Log.d(TAG, "loadCampaignData: Campaign entity loaded: ${campaignEntity != null}")
                    if (campaignEntity != null) {
                        Log.d(TAG, "loadCampaignData: Campaign entity details:")
                        Log.d(TAG, "  - ID: ${campaignEntity.campaignId}")
                        Log.d(TAG, "  - Name: ${campaignEntity.campaignName}")
                        Log.d(TAG, "  - mediaUrls: ${campaignEntity.mediaUrls}")
                        Log.d(TAG, "  - hasMedia(): ${campaignEntity.hasMedia()}")
                        
                        if (campaignEntity.hasMedia()) {
                            val mediaItems = campaignEntity.getMediaItems()
                            Log.d(TAG, "loadCampaignData: Parsed ${mediaItems.size} media items")
                            mediaItems.forEachIndexed { index, item ->
                                Log.d(TAG, "loadCampaignData: Media $index: type=${item.type}, filename=${item.filename}, url=${item.url}")
                            }
                        } else {
                            Log.d(TAG, "loadCampaignData: Campaign has no media")
                        }
                    }
                    
                    withContext(Dispatchers.Main) {
                        // Use intent data first, then Room DB, then saved campaign data, then defaults
                        targetUrl = intentTargetUrl ?: campaignEntity?.targetUrl ?: (savedCampaign?.get("targetUrl") as? String) ?: ""
                        val instructions = intentInstructions ?: campaignEntity?.instructions ?: (savedCampaign?.get("instructions") as? String) ?: "No instructions provided"
                        commentText = commentText ?: campaignEntity?.commentText
                        
                        // Instructions + Caption: fallback instructions to caption when empty; no duplicate text
                        val (instructionDisplay, captionDisplay) = resolveInstructionAndCaption(commentText, instructions)
                        tvInstructions.text = instructionDisplay
                        applyCaptionCard(captionDisplay, taskType)
                        
                        // Load and display media URLs from Room DB
                        if (campaignEntity != null && campaignEntity.hasMedia()) {
                            Log.d(TAG, "loadCampaignData: Displaying media items")
                            displayMediaItems(campaignEntity.getMediaItems())
                        } else {
                            Log.d(TAG, "loadCampaignData: No media to display, hiding card")
                            cardMedia.visibility = View.GONE
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "loadCampaignData: Error loading campaign from Room DB: ${e.message}", e)
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        // Fallback to intent/saved data
                        targetUrl = intentTargetUrl ?: (savedCampaign?.get("targetUrl") as? String) ?: ""
                        val instructions = intentInstructions ?: (savedCampaign?.get("instructions") as? String) ?: "No instructions provided"
                        tvInstructions.text = instructions
                        cardMedia.visibility = View.GONE
                    }
                }
            }
            
            // Use intent data first, then saved campaign data, then defaults (for immediate display)
            targetUrl = intentTargetUrl ?: (savedCampaign?.get("targetUrl") as? String) ?: ""
            val instructions = intentInstructions ?: (savedCampaign?.get("instructions") as? String) ?: "No instructions provided"
            
            // Display data in header
            tvCampaignName.text = campaignName ?: "Campaign Task"
            tvPlatformBadge.text = formatPlatformName(platform ?: "Unknown")
            tvTaskBadge.text = formatTaskType(taskType ?: "Unknown")
            
            // Hidden compatibility views
            tvPlatform.text = "Platform: ${formatPlatformName(platform ?: "Unknown")}"
            tvTaskType.text = "Task: ${formatTaskType(taskType ?: "Unknown")}"
            
            // Instructions + Caption: use instructions as caption fallback when no comment_text; never show same text in both
            val (instructionDisplay, captionDisplay) = resolveInstructionAndCaption(commentText, instructions)
            tvInstructions.text = instructionDisplay
            applyCaptionCard(captionDisplay, taskType)
            
            if (!targetUrl.isNullOrEmpty()) {
                tvTargetUrl.text = targetUrl
                tvTargetUrl.visibility = View.VISIBLE
                // Make URL clickable
                tvTargetUrl.setOnClickListener {
                    try {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                        startActivity(browserIntent)
                    } catch (e: Exception) {
                        Toast.makeText(this, "Could not open URL", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                tvTargetUrl.text = "No target URL provided"
                tvTargetUrl.visibility = View.VISIBLE
            }
            
            // Update button text based on platform (no emoji)
            btnOpenPlatform.text = "Open ${getPlatformDisplayName(platform)}"
            
            // Initially hide media card (will show if media found in Room DB)
            cardMedia.visibility = View.GONE
        } else {
            // No campaign ID - try to load from saved campaigns or show error
            Log.w(TAG, "No campaign ID in intent, checking saved campaigns...")
            
            // Try to get the most recent campaign
            val allCampaigns = CampaignManager.getAllCampaigns(this)
            if (allCampaigns.isNotEmpty()) {
                val latestCampaign = allCampaigns.first()
                campaignId = latestCampaign.campaignId
                assignmentId = latestCampaign.assignmentId
                targetUrl = latestCampaign.targetUrl
                platform = latestCampaign.platform
                taskType = latestCampaign.taskType
                val latestCampaignName = latestCampaign.campaignName
                val latestInstructions = latestCampaign.instructions
                
                Log.d(TAG, "Loaded latest campaign from storage: $latestCampaignName")
                
                // Display data in header
                tvCampaignName.text = latestCampaignName
                tvPlatformBadge.text = formatPlatformName(platform ?: "Unknown")
                tvTaskBadge.text = formatTaskType(taskType ?: "Unknown")
                
                // Hidden compatibility views
                tvPlatform.text = "Platform: ${formatPlatformName(platform ?: "Unknown")}"
                tvTaskType.text = "Task: ${formatTaskType(taskType ?: "Unknown")}"
                
                commentText = latestCampaign.commentText
                val (instructionDisplay, captionDisplay) = resolveInstructionAndCaption(commentText, latestInstructions)
                tvInstructions.text = instructionDisplay
                applyCaptionCard(captionDisplay, taskType)
                
                if (!targetUrl.isNullOrEmpty()) {
                    tvTargetUrl.text = targetUrl
                    tvTargetUrl.visibility = View.VISIBLE
                    tvTargetUrl.setOnClickListener {
                        try {
                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                            startActivity(browserIntent)
                        } catch (e: Exception) {
                            Toast.makeText(this, "Could not open URL", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    tvTargetUrl.text = "No target URL provided"
                    tvTargetUrl.visibility = View.VISIBLE
                }
                
                btnOpenPlatform.text = "Open ${getPlatformDisplayName(platform)}"
            } else {
                // No campaign ID and no saved campaigns - show error
                tvCampaignName.text = "Campaign Not Found"
                tvPlatformBadge.text = "Unknown"
                tvTaskBadge.text = "Unknown"
                tvPlatform.text = "Platform: Unknown"
                tvTaskType.text = "Task: Unknown"
                tvInstructions.text = "No campaign data available. Please check your notifications or wait for a new campaign."
                tvTargetUrl.text = "No target URL"
                btnOpenPlatform.isEnabled = false
                btnMarkComplete.isEnabled = false
                Toast.makeText(this, "Campaign data not found. Please wait for a new campaign notification.", Toast.LENGTH_LONG).show()
            }
        }
    }
    
    private fun formatPlatformName(platform: String): String {
        return platform.replace("_", " ").lowercase().split(" ").joinToString(" ") { 
            it.replaceFirstChar { char -> char.uppercase() } 
        }
    }
    
    /**
     * Resolve caption/content: use comment_text if present, else fallback to instructions.
     * Returns Pair(instructionTextForCard, captionTextForCard) so we never show the same text in both.
     * When caption is fallback (same as instructions), show instructions only in Caption card and short text in Instructions card.
     */
    private fun resolveInstructionAndCaption(commentText: String?, instructions: String): Pair<String, String?> {
        val instructionsTrimmed = instructions.trim()
        val captionContent = commentText?.trim()?.takeIf { it.isNotEmpty() } ?: instructionsTrimmed
        return if (captionContent.isEmpty()) {
            Pair(instructionsTrimmed, null)
        } else if (captionContent == instructionsTrimmed) {
            // Fallback: instructions used as caption — show only in Caption card, avoid duplicate in Instructions
            Pair("See caption / content below for task details.", captionContent)
        } else {
            Pair(instructionsTrimmed, captionContent)
        }
    }
    
    private fun applyCaptionCard(captionToShow: String?, taskType: String?) {
        if (!captionToShow.isNullOrEmpty()) {
            cardCommentText.visibility = View.VISIBLE
            tvCommentCardTitle.text = if (taskType == "POST_COMMENT") "Comment to Post" else "Caption / Content"
            tvCommentText.text = captionToShow
        } else {
            cardCommentText.visibility = View.GONE
        }
    }
    
    /**
     * Check device registration and auto-register in background if needed
     * This ensures device is ready before user tries to mark task complete
     */
    private fun checkAndRegisterDevice() {
        val apiKey = SharedPreferencesHelper.getApiKey(this)
        val deviceId = SharedPreferencesHelper.getDeviceId(this)
        var isRegistered = SharedPreferencesHelper.isDeviceRegistered(this)
        // Validate & register flow saves device_id via DeviceManager but historically did not set
        // device_registered; heal prefs so we do not call /api/devices/register/ again (often fails / confuses UX).
        if (!isRegistered && apiKey.isNotEmpty() && deviceId.isNotEmpty()) {
            SharedPreferencesHelper.setDeviceRegistered(this, true)
            isRegistered = true
            Log.d(TAG, "📱 Healed device_registered flag (api_key + device_id present from validate flow)")
        }
        
        Log.d(TAG, "📱 Checking device registration...")
        Log.d(TAG, "   Is Registered: $isRegistered")
        Log.d(TAG, "   Device ID: ${if (deviceId.isNotEmpty()) deviceId.take(8) + "..." else "EMPTY"}")
        
        if (isRegistered && deviceId.isNotEmpty()) {
            // Device already registered
            Log.d(TAG, "✅ Device already registered, enabling buttons")
            isDeviceReady = true
            enableActionButtons()
            
            // Still update FCM token in background
            updateFcmTokenInBackground()
        } else {
            // Device not registered - auto-register in background
            Log.d(TAG, "⚠️ Device not registered, auto-registering...")
            disableActionButtons()
            registerDeviceInBackground()
        }
    }
    
    /**
     * Disable action buttons until device is ready
     */
    private fun disableActionButtons() {
        btnOpenPlatform.isEnabled = false
        btnMarkComplete.isEnabled = false
        btnMarkComplete.text = "Registering device..."
        Toast.makeText(this, "Setting up device, please wait...", Toast.LENGTH_SHORT).show()
    }
    
    /**
     * Enable action buttons after device is ready
     */
    private fun enableActionButtons() {
        btnOpenPlatform.isEnabled = true
        btnMarkComplete.isEnabled = true
        btnMarkComplete.text = "Mark as Complete"
    }
    
    /**
     * Register device in background without user intervention
     */
    private fun registerDeviceInBackground() {
        lifecycleScope.launch {
            try {
                Log.d(TAG, "🔄 Starting background device registration...")
                
                // Get FCM token
                val fcmToken = try {
                    FirebaseMessaging.getInstance().token.await()
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Failed to get FCM token: ${e.message}")
                    // Use placeholder - device will register but may not get notifications
                    "placeholder-${System.currentTimeMillis()}"
                }
                
                // Get device info
                val deviceUniqueId = Settings.Secure.getString(
                    contentResolver,
                    Settings.Secure.ANDROID_ID
                )
                val deviceName = SharedPreferencesHelper.getDeviceName(this@CampaignDetailActivity)
                    .takeIf { it.isNotEmpty() }
                    ?: "${Build.MANUFACTURER} ${Build.MODEL}"
                val deviceModel = Build.MODEL
                val deviceManufacturer = Build.MANUFACTURER
                val androidVersion = Build.VERSION.RELEASE
                
                Log.d(TAG, "📱 Device Info:")
                Log.d(TAG, "   ID: $deviceUniqueId")
                Log.d(TAG, "   Name: $deviceName")
                
                // Register device with backend (legacy - requires API key)
                // Note: This method should use DeviceManager.validateApiKey() instead
                val apiKey = SharedPreferencesHelper.getApiKey(this@CampaignDetailActivity)
                if (apiKey.isEmpty()) {
                    Log.w(TAG, "⚠️ API key not found, cannot register device")
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "Please register device with API key first", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                
                val apiService = RetrofitClient.getApiService()
                val request = DeviceRegistrationRequest(
                    apiKey = apiKey,
                    deviceUniqueId = deviceUniqueId,
                    deviceName = deviceName,
                    deviceModel = deviceModel,
                    deviceManufacturer = deviceManufacturer,
                    androidVersion = androidVersion,
                    fcmToken = fcmToken
                )
                val response = apiService.registerDevice(request)
                
                if (response.isSuccessful && response.body() != null) {
                    val result = response.body()!!
                    Log.d(TAG, "✅ Device registered successfully: ${result.message}")
                    
                    // Save to SharedPreferences
                    SharedPreferencesHelper.setDeviceRegistered(this@CampaignDetailActivity, true)
                    SharedPreferencesHelper.setDeviceId(this@CampaignDetailActivity, result.device.id)
                    SharedPreferencesHelper.setDeviceUniqueId(this@CampaignDetailActivity, deviceUniqueId)
                    SharedPreferencesHelper.setFcmToken(this@CampaignDetailActivity, fcmToken)
                    
                    isDeviceReady = true
                    
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "Device ready!", Toast.LENGTH_SHORT).show()
                        enableActionButtons()
                    }
                } else {
                    Log.e(TAG, "❌ Device registration failed: ${response.code()}")
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "Registration failed. Try again later.", Toast.LENGTH_SHORT).show()
                        // Still enable buttons - user can try manually
                        btnOpenPlatform.isEnabled = true
                        btnMarkComplete.isEnabled = true
                        btnMarkComplete.text = "Mark as Complete"
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error during background registration", e)
                runOnUiThread {
                    Toast.makeText(this@CampaignDetailActivity, "Setup failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    // Still enable buttons
                    btnOpenPlatform.isEnabled = true
                    btnMarkComplete.isEnabled = true
                    btnMarkComplete.text = "Mark as Complete"
                }
            }
        }
    }
    
    /**
     * Update FCM token in background for already registered devices
     */
    private fun updateFcmTokenInBackground() {
        lifecycleScope.launch {
            try {
                val currentToken = FirebaseMessaging.getInstance().token.await()
                val savedToken = SharedPreferencesHelper.getFcmToken(this@CampaignDetailActivity)
                
                if (currentToken != savedToken && currentToken.isNotEmpty()) {
                    Log.d(TAG, "📱 FCM Token changed, updating in background...")
                    
                    val deviceUniqueId = SharedPreferencesHelper.getDeviceUniqueId(this@CampaignDetailActivity)
                    val apiKey = SharedPreferencesHelper.getApiKey(this@CampaignDetailActivity)
                    if (deviceUniqueId.isNotEmpty() && apiKey.isNotEmpty()) {
                        val apiService = RetrofitClient.getApiService()
                        val deviceName = SharedPreferencesHelper.getDeviceName(this@CampaignDetailActivity)
                            .takeIf { it.isNotEmpty() } ?: "${Build.MANUFACTURER} ${Build.MODEL}"
                        val request = DeviceRegistrationRequest(
                            apiKey = apiKey,
                            deviceUniqueId = deviceUniqueId,
                            deviceName = deviceName,
                            deviceModel = Build.MODEL,
                            deviceManufacturer = Build.MANUFACTURER,
                            androidVersion = Build.VERSION.RELEASE,
                            fcmToken = currentToken
                        )
                        val response = apiService.registerDevice(request)
                        
                        if (response.isSuccessful) {
                            SharedPreferencesHelper.setFcmToken(this@CampaignDetailActivity, currentToken)
                            Log.d(TAG, "✅ FCM token updated successfully")
                        }
                    }
                } else {
                    Log.d(TAG, "✅ FCM token is up to date")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating FCM token: ${e.message}")
            }
        }
    }
    
    private fun copyToClipboard(text: String, label: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "$label copied to clipboard!", Toast.LENGTH_SHORT).show()
    }
    
    private fun setupClickListeners() {
        // Back button
        btnBack.setOnClickListener {
            navigateBack()
        }
        
        // Copy instructions button
        btnCopyInstructions.setOnClickListener {
            val instructions = tvInstructions.text.toString()
            if (instructions.isNotEmpty()) {
                copyToClipboard(instructions, "Instructions")
            } else {
                Toast.makeText(this, "No instructions to copy", Toast.LENGTH_SHORT).show()
            }
        }
        
        // Copy comment text button
        btnCopyCommentText.setOnClickListener {
            val comment = tvCommentText.text.toString()
            if (comment.isNotEmpty()) {
                copyToClipboard(comment, "Comment")
            } else {
                Toast.makeText(this, "No comment text to copy", Toast.LENGTH_SHORT).show()
            }
        }
        
        btnOpenPlatform.setOnClickListener {
            openPlatformApp()
        }
        
        btnMarkComplete.setOnClickListener {
            markCampaignComplete()
        }
        
        btnClose.setOnClickListener {
            navigateBack()
        }
    }
    
    /**
     * Navigate back to MainActivity
     */
    private fun navigateBack() {
        val mainIntent = Intent(this, MainActivity::class.java)
        mainIntent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(mainIntent)
        finish()
    }
    
    /**
     * Open the target platform app
     */
    private fun openPlatformApp() {
        if (targetUrl.isNullOrEmpty()) {
            Toast.makeText(this, "No target URL available", Toast.LENGTH_SHORT).show()
            return
        }
        
        try {
            val packageName = getPlatformPackageName(platform)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
            
            // Try to open with platform app
            if (packageName != null) {
                intent.setPackage(packageName)
            }
            
            startActivity(intent)
            Log.d(TAG, "✅ Opened platform app: $platform")
            
        } catch (e: ActivityNotFoundException) {
            // Fallback: Open in browser
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                startActivity(browserIntent)
                Log.d(TAG, "✅ Opened in browser (app not found)")
            } catch (e: Exception) {
                Log.e(TAG, "Error opening URL", e)
                Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error opening platform app", e)
            Toast.makeText(this, "Error opening app", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * Mark campaign task as complete
     */
    private fun markCampaignComplete() {
        if (campaignId.isNullOrEmpty() || assignmentId.isNullOrEmpty()) {
            Toast.makeText(this, "Invalid campaign data", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Check if device is ready
        if (!isDeviceReady) {
            Toast.makeText(this, "Please wait, device is still being set up...", Toast.LENGTH_SHORT).show()
            checkAndRegisterDevice() // Retry registration
            return
        }
        
        // Disable button to prevent double-click
        btnMarkComplete.isEnabled = false
        btnMarkComplete.text = "Marking Complete..."
        
        lifecycleScope.launch {
            try {
                // Get device unique ID from SharedPreferences
                var deviceUniqueId = SharedPreferencesHelper.getDeviceUniqueId(this@CampaignDetailActivity)
                
                // Fallback: If not in SharedPreferences, generate from Android ID
                if (deviceUniqueId.isNullOrEmpty()) {
                    Log.w(TAG, "Device Unique ID not found in SharedPreferences, using Android ID")
                    deviceUniqueId = android.provider.Settings.Secure.getString(
                        contentResolver,
                        android.provider.Settings.Secure.ANDROID_ID
                    )
                    
                    // Save it for future use
                    if (!deviceUniqueId.isNullOrEmpty()) {
                        SharedPreferencesHelper.setDeviceUniqueId(this@CampaignDetailActivity, deviceUniqueId)
                        Log.d(TAG, "💾 Saved Device Unique ID: $deviceUniqueId")
                    }
                }
                
                if (deviceUniqueId.isNullOrEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "Device ID not available", Toast.LENGTH_SHORT).show()
                        btnMarkComplete.isEnabled = true
                        btnMarkComplete.text = "Mark as Complete"
                    }
                    return@launch
                }
                
                val apiKey = SharedPreferencesHelper.getApiKey(this@CampaignDetailActivity).trim()
                if (apiKey.isEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "API key not found. Please register device first.", Toast.LENGTH_LONG).show()
                        btnMarkComplete.isEnabled = true
                        btnMarkComplete.text = "Mark as Complete"
                    }
                    return@launch
                }
                
                Log.d(TAG, "Marking campaign complete:")
                Log.d(TAG, "  Device Unique ID: $deviceUniqueId")
                Log.d(TAG, "  Campaign ID: $campaignId")
                Log.d(TAG, "  Assignment ID: $assignmentId")
                
                // Call API to mark task complete (api_key required by server)
                val apiService = RetrofitClient.getApiService()
                val response = apiService.completeCampaign(
                    apiKey = apiKey,
                    deviceUniqueId = deviceUniqueId,
                    campaignId = campaignId!!,
                    status = "COMPLETED",
                    userNotes = "Completed via app"
                )
                
                if (response.isSuccessful && response.body() != null) {
                    val result = response.body()!!
                    Log.d(TAG, "✅ Campaign marked complete: ${result.message}")
                    Log.d(TAG, "   Assignment status: ${result.status}")
                    Log.d(TAG, "   Campaign status: ${result.campaignStatus}")
                    
                    // Update Room so list (getPendingCampaigns) stops showing this campaign
                    val idToRemove = campaignId!!
                    try {
                        withContext(Dispatchers.IO) {
                            val dao = AppDatabase.getCampaignDao(this@CampaignDetailActivity)
                            dao.markCompleted(idToRemove)
                            dao.deleteCampaign(idToRemove)
                            Log.d(TAG, "✅ Marked complete and removed from Room: $idToRemove")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error updating Room DB: ${e.message}")
                    }
                    
                    // Also clear from old CampaignManager
                    CampaignManager.clearCampaign(this@CampaignDetailActivity, idToRemove)
                    
                    // Clear SharedPreferences "latest campaign" so MainActivity won't re-insert it into Room
                    SharedPreferencesHelper.clearLatestCampaign(this@CampaignDetailActivity)
                    
                    runOnUiThread {
                        Toast.makeText(this@CampaignDetailActivity, "Task completed successfully!", Toast.LENGTH_LONG).show()
                        
                        // Go back to MainActivity to show updated list
                        window.decorView.postDelayed({
                            val mainIntent = Intent(this@CampaignDetailActivity, MainActivity::class.java)
                            mainIntent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            startActivity(mainIntent)
                            finish()
                        }, 1500)
                    }
                    
                } else {
                    runOnUiThread {
                        val errorBody = response.errorBody()?.string()
                        Log.e(TAG, "Error completing campaign: ${response.code()} - ${response.message()}")
                        Log.e(TAG, "Error body: $errorBody")
                        Toast.makeText(this@CampaignDetailActivity, "Failed to mark complete. Try again.", Toast.LENGTH_SHORT).show()
                        btnMarkComplete.isEnabled = true
                        btnMarkComplete.text = "Mark as Complete"
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error marking campaign complete", e)
                runOnUiThread {
                    Toast.makeText(this@CampaignDetailActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    btnMarkComplete.isEnabled = true
                    btnMarkComplete.text = "Mark as Complete"
                }
            }
        }
    }
    
    /**
     * Get platform app package name
     */
    private fun getPlatformPackageName(platform: String?): String? {
        return when (platform?.uppercase()) {
            "INSTAGRAM" -> "com.instagram.android"
            "FACEBOOK" -> "com.facebook.katana"
            "TWITTER", "X" -> "com.twitter.android"
            "YOUTUBE" -> "com.google.android.youtube"
            "TIKTOK" -> "com.zhiliaoapp.musically"
            "LINKEDIN" -> "com.linkedin.android"
            "SNAPCHAT" -> "com.snapchat.android"
            "WHATSAPP" -> "com.whatsapp"
            else -> null
        }
    }
    
    /**
     * Get platform display name
     */
    private fun getPlatformDisplayName(platform: String?): String {
        return when (platform?.uppercase()) {
            "INSTAGRAM" -> "Instagram"
            "FACEBOOK" -> "Facebook"
            "TWITTER" -> "Twitter"
            "X" -> "X (Twitter)"
            "YOUTUBE" -> "YouTube"
            "TIKTOK" -> "TikTok"
            "LINKEDIN" -> "LinkedIn"
            "SNAPCHAT" -> "Snapchat"
            "WHATSAPP" -> "WhatsApp"
            else -> platform ?: "Platform"
        }
    }
    
    /**
     * Format task type for display
     */
    private fun formatTaskType(taskType: String): String {
        return when (taskType.uppercase()) {
            "POST_LIKE" -> "Like Post"
            "POST_COMMENT" -> "Comment on Post"
            "PROFILE_FOLLOW" -> "Follow Profile"
            "PROFILE_UNFOLLOW" -> "Unfollow Profile"
            "POST_SHARE" -> "Share Post"
            "VIDEO_WATCH" -> "Watch Video"
            "VIDEO_LIKE" -> "Like Video"
            "REEL_WATCH" -> "Watch Reel"
            "STORY_VIEW" -> "View Story"
            else -> taskType
        }
    }
    
    /**
     * Display media items in the media container
     */
    private fun displayMediaItems(mediaItems: List<MediaItem>) {
        Log.d(TAG, "displayMediaItems: Starting to display ${mediaItems.size} media items")
        
        if (mediaItems.isEmpty()) {
            Log.d(TAG, "displayMediaItems: No media items to display, hiding card")
            cardMedia.visibility = View.GONE
            return
        }
        
        cardMedia.visibility = View.VISIBLE
        llMediaContainer.removeAllViews()
        
        mediaItems.forEachIndexed { index, mediaItem ->
            Log.d(TAG, "displayMediaItems: Processing media item $index: type=${mediaItem.type}, filename=${mediaItem.filename}, url=${mediaItem.url}")
            val mediaView = LayoutInflater.from(this).inflate(R.layout.item_media, llMediaContainer, false)
            val ivMediaPreview = mediaView.findViewById<ImageView>(R.id.ivMediaPreview)
            val tvMediaName = mediaView.findViewById<TextView>(R.id.tvMediaName)
            val tvMediaType = mediaView.findViewById<TextView>(R.id.tvMediaType)
            val btnDownload = mediaView.findViewById<MaterialButton>(R.id.btnDownload)
            // Set media name
            tvMediaName.text = mediaItem.filename.ifEmpty { "Media File" }
            
            // Set media type badge
            tvMediaType.text = mediaItem.type.uppercase()
            
            // Load preview for images
            if (mediaItem.type == "image") {
                Log.d(TAG, "displayMediaItems: Loading image preview for: ${mediaItem.url}")
                ivMediaPreview.visibility = View.VISIBLE
                
                try {
                    Log.d(TAG, "displayMediaItems: Starting Glide load for: ${mediaItem.url}")
                    Glide.with(this)
                        .load(mediaItem.url)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .error(android.R.drawable.ic_menu_report_image)
                        .into(ivMediaPreview)
                    Log.d(TAG, "displayMediaItems: Glide load initiated for: ${mediaItem.url}")
                } catch (e: Exception) {
                    Log.e(TAG, "displayMediaItems: Exception loading image with Glide: ${e.message}", e)
                    e.printStackTrace()
                    ivMediaPreview.setImageResource(android.R.drawable.ic_menu_gallery)
                }
            } else {
                Log.d(TAG, "displayMediaItems: Non-image media type, hiding preview")
                ivMediaPreview.visibility = View.GONE
            }
            
            // Download button click
            btnDownload.setOnClickListener {
                Log.d(TAG, "displayMediaItems: Download button clicked for: ${mediaItem.filename}")
                downloadMedia(mediaItem)
            }
            
            llMediaContainer.addView(mediaView)
            Log.d(TAG, "displayMediaItems: Added media item $index to container")
        }
        
        Log.d(TAG, "displayMediaItems: Finished displaying all media items")
    }
    
    /**
     * Download media file to device storage
     */
    private fun downloadMedia(mediaItem: MediaItem) {
        Log.d(TAG, "downloadMedia: Starting download for media item")
        Log.d(TAG, "downloadMedia: Type: ${mediaItem.type}, Filename: ${mediaItem.filename}, URL: ${mediaItem.url}")
        
        lifecycleScope.launch(Dispatchers.Main) {
            Toast.makeText(this@CampaignDetailActivity, "Downloading ${mediaItem.filename}...", Toast.LENGTH_SHORT).show()
        }
        
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "downloadMedia: Creating URL connection...")
                // Download file
                val url = URL(mediaItem.url)
                Log.d(TAG, "downloadMedia: URL created: $url")
                
                val connection = url.openConnection()
                Log.d(TAG, "downloadMedia: Connection opened")
                
                connection.connectTimeout = 30000 // 30 seconds
                connection.readTimeout = 30000
                connection.connect()
                Log.d(TAG, "downloadMedia: Connection established")
                
                val contentLength = connection.contentLength
                Log.d(TAG, "downloadMedia: Content length: $contentLength bytes")
                
                val inputStream = connection.getInputStream()
                Log.d(TAG, "downloadMedia: Input stream obtained")
                
                val fileName = mediaItem.filename.ifEmpty { 
                    val ext = getFileExtension(mediaItem.url)
                    "media_${System.currentTimeMillis()}.$ext"
                }
                Log.d(TAG, "downloadMedia: Target filename: $fileName")
                
                // Use MediaStore for Android 10+ (scoped storage)
                val fileUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Log.d(TAG, "downloadMedia: Using MediaStore (Android 10+)")
                    // Android 10+ - Use MediaStore
                    val mimeType = getMimeType(mediaItem.type)
                    Log.d(TAG, "downloadMedia: MIME type: $mimeType")
                    
                    val contentValues = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    
                    Log.d(TAG, "downloadMedia: Inserting into MediaStore...")
                    val uri = contentResolver.insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        contentValues
                    ) ?: throw Exception("Failed to create download file in MediaStore")
                    
                    Log.d(TAG, "downloadMedia: MediaStore URI created: $uri")
                    Log.d(TAG, "downloadMedia: Writing file data...")
                    
                    var bytesWritten = 0L
                    contentResolver.openOutputStream(uri)?.use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            bytesWritten += bytesRead
                        }
                    }
                    
                    Log.d(TAG, "downloadMedia: File written successfully. Bytes written: $bytesWritten")
                    uri
                } else {
                    Log.d(TAG, "downloadMedia: Using traditional file system (Android 9-)")
                    // Android 9 and below - Use traditional file system
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    Log.d(TAG, "downloadMedia: Downloads directory: ${downloadsDir.absolutePath}")
                    
                    if (!downloadsDir.exists()) {
                        val created = downloadsDir.mkdirs()
                        Log.d(TAG, "downloadMedia: Created downloads directory: $created")
                    }
                    
                    val file = File(downloadsDir, fileName)
                    Log.d(TAG, "downloadMedia: Target file: ${file.absolutePath}")
                    
                    var bytesWritten = 0L
                    FileOutputStream(file).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            bytesWritten += bytesRead
                        }
                    }
                    
                    Log.d(TAG, "downloadMedia: File written successfully. Bytes written: $bytesWritten, File size: ${file.length()}")
                    
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        val uri = FileProvider.getUriForFile(
                            this@CampaignDetailActivity,
                            "${packageName}.fileprovider",
                            file
                        )
                        Log.d(TAG, "downloadMedia: FileProvider URI: $uri")
                        uri
                    } else {
                        val uri = Uri.fromFile(file)
                        Log.d(TAG, "downloadMedia: File URI: $uri")
                        uri
                    }
                }
                
                inputStream.close()
                Log.d(TAG, "downloadMedia: Download completed successfully. URI: $fileUri")
                
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@CampaignDetailActivity, "Downloaded: $fileName", Toast.LENGTH_LONG).show()
                }
            } catch (e: java.net.SocketTimeoutException) {
                Log.e(TAG, "downloadMedia: Connection timeout: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@CampaignDetailActivity, "Download timeout. Please check your internet connection.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: java.io.IOException) {
                Log.e(TAG, "downloadMedia: IO error: ${e.message}", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@CampaignDetailActivity, "Download failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "downloadMedia: Error downloading media: ${e.message}", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@CampaignDetailActivity, "Failed to download: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    /**
     * Get file extension from URL
     */
    private fun getFileExtension(url: String): String {
        return try {
            url.substringAfterLast('.', "").lowercase()
        } catch (e: Exception) {
            ""
        }
    }
    
    /**
     * Get MIME type from media type
     */
    private fun getMimeType(mediaType: String): String {
        return when (mediaType.lowercase()) {
            "image" -> "image/*"
            "video" -> "video/*"
            "audio" -> "audio/*"
            "document" -> "application/*"
            else -> "*/*"
        }
    }
}
