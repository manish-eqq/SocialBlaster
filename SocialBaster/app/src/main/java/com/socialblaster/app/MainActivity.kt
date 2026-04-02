package com.socialblaster.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.socialblaster.app.adapters.CampaignAdapter
import com.socialblaster.app.api.ApiService
import com.socialblaster.app.api.RetrofitClient
import com.socialblaster.app.models.DeviceRegistrationRequest
import com.socialblaster.app.database.AppDatabase
import com.socialblaster.app.database.CampaignEntity
import com.socialblaster.app.databinding.ActivityMainBinding
import com.socialblaster.app.utils.CampaignManager
import com.socialblaster.app.utils.DeviceManager
import com.socialblaster.app.utils.SharedPreferencesHelper
import com.socialblaster.app.QRScannerActivity
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private val TAG = "MainActivity"
    private val NOTIFICATION_PERMISSION_REQUEST_CODE = 1001
    private val CAMERA_PERMISSION_REQUEST_CODE = 1002
    
    // Campaign adapter for RecyclerView
    private lateinit var campaignAdapter: CampaignAdapter
    
    // QR Scanner Activity Result Launcher
    private val qrScannerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val apiKey = result.data?.getStringExtra("api_key") ?: ""
            val apiKeyName = result.data?.getStringExtra("api_key_name") ?: ""
            
            if (apiKey.isNotEmpty()) {
                // Auto-fill API key field
                binding.etApiKey.setText(apiKey)
                
                // Show success message
                Toast.makeText(this, "API key loaded from QR code${if (apiKeyName.isNotEmpty()) ": $apiKeyName" else ""}", Toast.LENGTH_LONG).show()
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "📱 MainActivity onCreate")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        // DEBUG: Check SharedPreferences status on startup
        val isRegistered = DeviceManager.isDeviceRegistered(this)
        val deviceId = SharedPreferencesHelper.getDeviceId(this)
        val uniqueId = SharedPreferencesHelper.getDeviceUniqueId(this)
        val fcmToken = SharedPreferencesHelper.getFcmToken(this)
        val apiKey = SharedPreferencesHelper.getApiKey(this)
        val isVerified = DeviceManager.isDeviceVerified(this)
        
        Log.d(TAG, "📊 Registration Status:")
        Log.d(TAG, "  ✓ Registered: $isRegistered")
        Log.d(TAG, "  ✓ Verified: $isVerified")
        Log.d(TAG, "  ✓ Device ID: ${if (deviceId.isNotEmpty()) deviceId.take(8) + "..." else "❌ EMPTY"}")
        Log.d(TAG, "  ✓ Unique ID: ${if (uniqueId.isNotEmpty()) uniqueId else "❌ EMPTY"}")
        Log.d(TAG, "  ✓ API Key: ${if (apiKey.isNotEmpty()) apiKey.take(8) + "..." else "❌ EMPTY"}")
        Log.d(TAG, "  ✓ FCM Token: ${if (fcmToken.isNotEmpty()) fcmToken.take(20) + "..." else "❌ EMPTY"}")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        // Check if opened from notification
        handleNotificationIntent(intent)
        
        setupUI()
        
        // IMPORTANT: Request notification permission every time if not granted
        // This ensures user grants permission before device registration
        checkAndRequestNotificationPermission()
        
        // Check notification listener permission
        checkNotificationListenerPermission()
    }
    
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Handle notification click when app is already running
        intent?.let { handleNotificationIntent(it) }
    }
    
    /**
     * Handle notification click - save to Room DB and redirect to CampaignDetailActivity
     * Handles both app running and app killed states
     */
    private fun handleNotificationIntent(intent: Intent) {
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "🔍 Checking intent for notification data...")
        Log.d(TAG, "   Intent action: ${intent.action}")
        Log.d(TAG, "   Intent extras: ${intent.extras?.keySet()?.joinToString()}")
        
        // Log all extras for debugging
        intent.extras?.let { bundle ->
            Log.d(TAG, "   All Intent Extras:")
            bundle.keySet().forEach { key ->
                val value = bundle.get(key)
                Log.d(TAG, "     $key = ${value?.toString()?.take(100)}")
            }
        }
        
        // Try multiple ways to get campaign ID (Firebase can use different keys)
        val campaignId = intent.getStringExtra("CAMPAIGN_ID") 
            ?: intent.getStringExtra("campaign_id")
            ?: intent.extras?.getString("CAMPAIGN_ID")
            ?: intent.extras?.getString("campaign_id")
        
        if (campaignId != null && campaignId.isNotEmpty()) {
            Log.d(TAG, "📨 App opened from notification with campaign ID: $campaignId")
            
            // Helper function to get string from multiple sources
            fun getStringExtra(key: String): String? {
                return intent.getStringExtra(key.uppercase())
                    ?: intent.getStringExtra(key.lowercase())
                    ?: intent.extras?.getString(key.uppercase())
                    ?: intent.extras?.getString(key.lowercase())
            }
            
            // Get data with multiple fallbacks (uppercase, lowercase, from bundle)
            val campaignName = getStringExtra("CAMPAIGN_NAME") ?: getStringExtra("campaign_name")
            val platform = getStringExtra("PLATFORM") ?: getStringExtra("platform")
            val taskType = getStringExtra("TASK_TYPE") ?: getStringExtra("task_type")
            val assignmentId = getStringExtra("ASSIGNMENT_ID") ?: getStringExtra("assignment_id")
            val targetUrl = getStringExtra("TARGET_URL") ?: getStringExtra("target_url")
            val instructions = getStringExtra("INSTRUCTIONS") ?: getStringExtra("instructions")
            val commentText = getStringExtra("COMMENT_TEXT") ?: getStringExtra("comment_text")
            val targetUsername = getStringExtra("TARGET_USERNAME") ?: getStringExtra("target_username")
            val variantIndexStr = getStringExtra("VARIANT_INDEX") ?: getStringExtra("variant_index")
            val variantIndex = variantIndexStr?.toIntOrNull()
            val mediaUrls = getStringExtra("MEDIA_URLS") ?: getStringExtra("media_urls") // JSON string
            
            Log.d(TAG, "   Extracted Data:")
            Log.d(TAG, "     Campaign Name: $campaignName")
            Log.d(TAG, "     Platform: $platform")
            Log.d(TAG, "     Task Type: $taskType")
            Log.d(TAG, "     Assignment ID: $assignmentId")
            Log.d(TAG, "     Target URL: ${targetUrl?.take(50)}...")
            Log.d(TAG, "     Instructions: ${instructions?.take(50)}...")
            Log.d(TAG, "     Comment Text: ${commentText?.take(50)}...")
            
            // IMPORTANT: Save to Room DB FIRST before opening detail
            // This handles the case when app is killed and FCMService.onMessageReceived is not called
            if (campaignName != null && campaignName.isNotEmpty()) {
                Log.d(TAG, "💾 Saving campaign to Room DB...")
                saveCampaignToRoomDB(
                    campaignId = campaignId,
                    campaignName = campaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    mediaUrls = mediaUrls,
                    assignmentId = assignmentId ?: "",
                    targetUsername = targetUsername ?: "",
                    variantIndex = variantIndex
                )
            } else {
                Log.w(TAG, "⚠️ Campaign name is null or empty, cannot save to Room DB")
            }
            
            // Open campaign detail
            Log.d(TAG, "🚀 Opening CampaignDetailActivity...")
            openCampaignDetail(
                campaignId = campaignId,
                campaignName = campaignName,
                platform = platform,
                taskType = taskType,
                assignmentId = assignmentId,
                targetUrl = targetUrl,
                instructions = instructions,
                commentText = commentText,
                fromNotification = true
            )
            Log.d(TAG, "═══════════════════════════════════════════════")
        } else {
            // No campaign data in intent - check SharedPreferences for recent campaign
            Log.d(TAG, "📭 No campaign data in intent, checking SharedPreferences for recent campaign...")
            
            val latestCampaign = SharedPreferencesHelper.getLatestCampaignIfRecent(this, maxAgeMs = 5 * 60 * 1000) // 5 minutes
            if (latestCampaign != null) {
                val prefCampaignId = latestCampaign["campaign_id"]
                val prefCampaignName = latestCampaign["campaign_name"]
                
                if (prefCampaignId != null && prefCampaignName != null) {
                    Log.d(TAG, "✅ Found recent campaign in SharedPreferences: $prefCampaignName")
                    Log.d(TAG, "   Campaign ID: $prefCampaignId")
                    
                    // Save to Room DB
                    saveCampaignToRoomDB(
                        campaignId = prefCampaignId,
                        campaignName = prefCampaignName,
                        platform = latestCampaign["platform"] ?: "UNKNOWN",
                        taskType = latestCampaign["task_type"] ?: "UNKNOWN",
                        targetUrl = latestCampaign["target_url"] ?: "",
                        instructions = latestCampaign["instructions"] ?: "",
                        commentText = latestCampaign["comment_text"] ?: "",
                        mediaUrls = latestCampaign["media_urls"],
                        assignmentId = latestCampaign["assignment_id"] ?: "",
                        targetUsername = latestCampaign["target_username"] ?: "",
                        variantIndex = latestCampaign["variant_index"]?.toIntOrNull()
                    )
                    
                    // Open campaign detail
                    openCampaignDetail(
                        campaignId = prefCampaignId,
                        campaignName = prefCampaignName,
                        platform = latestCampaign["platform"],
                        taskType = latestCampaign["task_type"],
                        assignmentId = latestCampaign["assignment_id"],
                        targetUrl = latestCampaign["target_url"],
                        instructions = latestCampaign["instructions"],
                        commentText = latestCampaign["comment_text"],
                        fromNotification = true
                    )
                    
                    // Clear from SharedPreferences after using
                    SharedPreferencesHelper.clearLatestCampaign(this)
                    return
                }
            }
            
            // No recent campaign found - normal app launch
            Log.d(TAG, "📭 No recent campaign found, staying on MainActivity")
            Log.d(TAG, "═══════════════════════════════════════════════")
        }
    }
    
    /**
     * Save campaign to Room database
     * This is called when app opens from notification (app killed state)
     * CRITICAL: This ensures campaigns are saved even when FCMService.onMessageReceived is not called
     */
    private fun saveCampaignToRoomDB(
        campaignId: String,
        campaignName: String,
        platform: String,
        taskType: String,
        targetUrl: String,
        instructions: String,
        commentText: String,
        mediaUrls: String? = null,
        assignmentId: String,
        targetUsername: String,
        variantIndex: Int?
    ) {
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "💾 Starting Room DB save operation...")
        Log.d(TAG, "   Campaign ID: $campaignId")
        Log.d(TAG, "   Campaign Name: $campaignName")
        Log.d(TAG, "   Platform: $platform")
        Log.d(TAG, "   Task Type: $taskType")
        Log.d(TAG, "   Assignment ID: $assignmentId")
        
        // Use GlobalScope to ensure save happens even if activity is destroyed
        // This is critical when app is fully killed and opened from notification
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val dao = AppDatabase.getCampaignDao(this@MainActivity)
                
                // Check if campaign already exists
                val existing = dao.getCampaignById(campaignId)
                
                if (existing == null) {
                    // Create new campaign entity
                    val campaignEntity = CampaignEntity(
                        campaignId = campaignId,
                        campaignName = campaignName,
                        platform = platform,
                        taskType = taskType,
                        targetUrl = targetUrl,
                        instructions = instructions,
                        commentText = commentText,
                        assignmentId = assignmentId,
                        targetUsername = targetUsername,
                        variantIndex = variantIndex,
                        status = "PENDING",
                        receivedAt = System.currentTimeMillis()
                    )
                    
                    dao.insertCampaign(campaignEntity)
                    
                    // Verify it was saved
                    val saved = dao.getCampaignById(campaignId)
                    if (saved != null) {
                        Log.d(TAG, "✅ Campaign successfully saved to Room DB")
                        Log.d(TAG, "   Campaign ID: ${saved.campaignId}")
                        Log.d(TAG, "   Campaign Name: ${saved.campaignName}")
                        Log.d(TAG, "   Status: ${saved.status}")
                        Log.d(TAG, "   Received At: ${saved.receivedAt}")
                    } else {
                        Log.e(TAG, "❌ Campaign save verification failed - campaign not found after insert!")
                    }
                } else {
                    Log.d(TAG, "ℹ️ Campaign already exists in Room DB")
                    Log.d(TAG, "   Existing Campaign ID: ${existing.campaignId}")
                    Log.d(TAG, "   Existing Status: ${existing.status}")
                    
                    // Update if needed (e.g., if status changed or data updated)
                    if (existing.status != "PENDING" || existing.instructions != instructions) {
                        val updated = existing.copy(
                            instructions = instructions,
                            commentText = commentText,
                            targetUrl = targetUrl,
                            status = "PENDING"
                        )
                        dao.updateCampaign(updated)
                        Log.d(TAG, "✅ Updated existing campaign in Room DB")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "═══════════════════════════════════════════════")
                Log.e(TAG, "❌ CRITICAL ERROR saving campaign to Room DB")
                Log.e(TAG, "   Campaign ID: $campaignId")
                Log.e(TAG, "   Error: ${e.message}")
                Log.e(TAG, "   Stack trace:", e)
                Log.e(TAG, "═══════════════════════════════════════════════")
            }
        }
        Log.d(TAG, "═══════════════════════════════════════════════")
    }
    
    /**
     * Check if there's a recent unviewed campaign and open it
     * This handles the case when Firebase SDK opens MainActivity instead of our custom intent
     * Only redirects if campaign was received within last 60 seconds (recent notification tap)
     */
    private fun checkAndOpenLatestCampaign() {
        val allCampaigns = CampaignManager.getAllCampaigns(this)
        
        if (allCampaigns.isNotEmpty()) {
            // Get the most recent campaign
            val latestCampaign = allCampaigns.first()
            
            // Check if campaign was received recently (within last 60 seconds)
            // This ensures we only auto-redirect when user tapped a notification
            val timeSinceReceived = System.currentTimeMillis() - latestCampaign.receivedAt
            val isRecent = timeSinceReceived < 60000 // 60 seconds
            
            Log.d(TAG, "📋 Latest campaign: ${latestCampaign.campaignName}")
            Log.d(TAG, "   Received ${timeSinceReceived/1000}s ago, isRecent: $isRecent")
            
            if (isRecent) {
                Log.d(TAG, "📨 Recent campaign found, opening CampaignDetailActivity...")
                openCampaignDetail(
                    campaignId = latestCampaign.campaignId,
                    campaignName = latestCampaign.campaignName,
                    platform = latestCampaign.platform,
                    taskType = latestCampaign.taskType,
                    assignmentId = latestCampaign.assignmentId,
                    targetUrl = latestCampaign.targetUrl,
                    instructions = latestCampaign.instructions,
                    commentText = latestCampaign.commentText
                )
            } else {
                Log.d(TAG, "📭 Campaign is not recent, staying on MainActivity")
            }
        } else {
            Log.d(TAG, "📭 No campaigns found, staying on MainActivity")
        }
    }
    
    /**
     * Open CampaignDetailActivity with campaign data
     */
    private fun openCampaignDetail(
        campaignId: String,
        campaignName: String?,
        platform: String?,
        taskType: String?,
        assignmentId: String?,
        targetUrl: String?,
        instructions: String?,
        commentText: String?,
        fromNotification: Boolean = false
    ) {
        val campaignIntent = Intent(this, CampaignDetailActivity::class.java).apply {
            putExtra("CAMPAIGN_ID", campaignId)
            putExtra("CAMPAIGN_NAME", campaignName)
            putExtra("PLATFORM", platform)
            putExtra("TASK_TYPE", taskType)
            putExtra("ASSIGNMENT_ID", assignmentId)
            putExtra("TARGET_URL", targetUrl)
            putExtra("INSTRUCTIONS", instructions)
            putExtra("COMMENT_TEXT", commentText)
            putExtra("FROM_NOTIFICATION", fromNotification)
        }
        startActivity(campaignIntent)
        // Don't finish() - let user navigate back to campaign list
    }
    
    override fun onResume() {
        super.onResume()
        // Re-check permissions when app comes to foreground
        if (!isNotificationPermissionGranted()) {
            Log.d(TAG, "Notification permission not granted, will request again")
        }
        
        // Re-check notification listener permission
        checkNotificationListenerPermission()
    }
    
    private fun setupUI() {
        binding.apply {
            tvAppTitle.text = "Social Blaster"
            tvAppDescription.text = "Complete social media tasks and earn rewards!"
            
            // Load saved API key if available
            val savedApiKey = SharedPreferencesHelper.getApiKey(this@MainActivity)
            if (savedApiKey.isNotEmpty()) {
                etApiKey.setText(savedApiKey)
            }
            
            // Optional device name: leave blank to use model name; pre-fill with saved custom name if different from model
            val savedDeviceName = SharedPreferencesHelper.getDeviceName(this@MainActivity)
            val modelName = DeviceManager.getAutoDeviceName()
            if (savedDeviceName.isNotEmpty() && savedDeviceName != modelName) {
                etDeviceName.setText(savedDeviceName)
            }
            
            // QR Scanner button
            btnScanQRCode.setOnClickListener {
                launchQRScanner()
            }
            
            // Register/Validate button
            btnRegisterDevice.setOnClickListener {
                validateAndRegisterDevice()
            }
            
            btnRefreshCampaigns.setOnClickListener {
                loadCampaignsFromRoom()
            }
            
            // Setup RecyclerView for campaigns
            setupCampaignsList()
        }
        
        // Show device registration status
        updateDeviceStatus()
        
        // Load campaigns from Room database
        observeCampaigns()
    }
    
    /**
     * Setup RecyclerView for campaigns list
     */
    private fun setupCampaignsList() {
        campaignAdapter = CampaignAdapter { campaign ->
            // Open campaign detail when clicked
            openCampaignDetail(
                campaignId = campaign.campaignId,
                campaignName = campaign.campaignName,
                platform = campaign.platform,
                taskType = campaign.taskType,
                assignmentId = campaign.assignmentId,
                targetUrl = campaign.targetUrl,
                instructions = campaign.instructions,
                commentText = campaign.commentText
            )
        }
        
        binding.rvCampaigns.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = campaignAdapter
            setHasFixedSize(false)
        }
    }
    
    /**
     * Observe campaigns from Room database (reactive)
     */
    private fun observeCampaigns() {
        lifecycleScope.launch {
            val dao = AppDatabase.getCampaignDao(this@MainActivity)
            
            // Observe pending campaigns
            dao.getPendingCampaigns().collectLatest { campaigns ->
                Log.d(TAG, "📋 Campaigns updated: ${campaigns.size} pending")
                updateCampaignsList(campaigns)
            }
        }
    }
    
    /**
     * Update UI with campaigns list
     */
    private fun updateCampaignsList(campaigns: List<CampaignEntity>) {
        runOnUiThread {
            if (campaigns.isEmpty()) {
                // Show empty state
                binding.cardEmptyState.visibility = View.VISIBLE
                binding.rvCampaigns.visibility = View.GONE
                binding.tvCampaignCount.text = "0 pending"
            } else {
                // Show campaigns list
                binding.cardEmptyState.visibility = View.GONE
                binding.rvCampaigns.visibility = View.VISIBLE
                binding.tvCampaignCount.text = "${campaigns.size} pending"
                campaignAdapter.submitList(campaigns)
            }
        }
    }
    
    /**
     * Manually refresh campaigns from Room
     */
    private fun loadCampaignsFromRoom() {
        lifecycleScope.launch {
            try {
                val dao = AppDatabase.getCampaignDao(this@MainActivity)
                val campaigns = dao.getPendingCampaignsList()
                Log.d(TAG, "🔄 Refreshed campaigns: ${campaigns.size}")
                updateCampaignsList(campaigns)
                Toast.makeText(this@MainActivity, "Refreshed: ${campaigns.size} campaigns", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e(TAG, "Error loading campaigns", e)
                Toast.makeText(this@MainActivity, "Error loading campaigns", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    /**
     * Check if notification permission is granted
     * For Android 13+ (API 33+), POST_NOTIFICATIONS permission is required
     */
    private fun isNotificationPermissionGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            // For Android 12 and below, notifications are enabled by default
            true
        }
    }
    
    /**
     * Check and request notification permission
     * IMPORTANT: Request EVERY TIME on app open if not granted
     */
    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!isNotificationPermissionGranted()) {
                Log.d(TAG, "Notification permission not granted, requesting...")
                
                // Show explanation dialog first
                showNotificationPermissionDialog()
            } else {
                Log.d(TAG, "✅ Notification permission already granted")
                onNotificationPermissionGranted()
            }
        } else {
            // For Android 12 and below, directly proceed
            Log.d(TAG, "✅ Android 12 or below, no notification permission needed")
            onNotificationPermissionGranted()
        }
    }
    
    /**
     * Show dialog explaining why notification permission is needed
     */
    private fun showNotificationPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("Notification Permission Required")
            .setMessage(
                "Social Blaster needs notification permission to:\n\n" +
                "• Receive campaign tasks from server\n" +
                "• Get notified about new tasks\n" +
                "• Earn rewards by completing tasks\n\n" +
                "Please grant notification permission to continue."
            )
            .setPositiveButton("Grant Permission") { _, _ ->
                requestNotificationPermission()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                Toast.makeText(
                    this,
                    "Notification permission is required to receive campaigns",
                    Toast.LENGTH_LONG
                ).show()
            }
            .setCancelable(false)
            .show()
    }
    
    /**
     * Request notification permission from user
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST_CODE
            )
        }
    }
    
    /**
     * Check notification listener permission
     * This checks if the app has notification listener access
     * Called every time app opens
     */
    private fun checkNotificationListenerPermission() {
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "🔔 Checking Notification Listener Permission...")
        
        try {
            val packageName = packageName
            val serviceClassName = CampaignNotificationListenerService::class.java.name
            val fullServicePath = "$packageName/$serviceClassName"
            
            // First, verify service is registered in PackageManager
            try {
                val pm = packageManager
                val serviceInfo = pm.getServiceInfo(
                    android.content.ComponentName(packageName, serviceClassName),
                    PackageManager.GET_META_DATA
                )
                Log.d(TAG, "✅ Service is registered in PackageManager")
                Log.d(TAG, "   Service Name: ${serviceInfo.name}")
                Log.d(TAG, "   Service Enabled: ${serviceInfo.enabled}")
                Log.d(TAG, "   Service Exported: ${serviceInfo.exported}")
            } catch (e: PackageManager.NameNotFoundException) {
                Log.e(TAG, "❌ Service NOT found in PackageManager!")
                Log.e(TAG, "   This means the service is not properly registered")
                Log.e(TAG, "   Expected: $fullServicePath")
                Log.e(TAG, "   Please rebuild and reinstall the app")
            }
            
            // Get enabled notification listeners from Settings
            val enabledListeners = Settings.Secure.getString(
                contentResolver,
                "enabled_notification_listeners"
            ) ?: ""
            
            Log.d(TAG, "   Package Name: $packageName")
            Log.d(TAG, "   Service Class: $serviceClassName")
            Log.d(TAG, "   Full Service Path: $fullServicePath")
            Log.d(TAG, "   Enabled Listeners: $enabledListeners")
            
            // Check if our service is in the enabled listeners list
            // Format: package/ServiceClass:package/ServiceClass:...
            val hasAccess = if (enabledListeners.isNotEmpty()) {
                // Split by colon (:) as listeners are separated by colons
                val listeners = enabledListeners.split(":")
                val found = listeners.any { listener ->
                    // Check for full path or just package name
                    listener.equals(fullServicePath, ignoreCase = true) ||
                    listener.contains(packageName, ignoreCase = true)
                }
                
                if (!found) {
                    Log.d(TAG, "   Checking individual listeners:")
                    listeners.forEachIndexed { index, listener ->
                        Log.d(TAG, "     [$index] $listener")
                        Log.d(TAG, "        Matches package? ${listener.contains(packageName, ignoreCase = true)}")
                        Log.d(TAG, "        Matches full path? ${listener.equals(fullServicePath, ignoreCase = true)}")
                    }
                }
                
                found
            } else {
                false
            }
            
            if (hasAccess) {
                Log.d(TAG, "✅ Notification Listener access is GRANTED")
                Log.d(TAG, "   App is enabled in Notification Access settings")
            } else {
                Log.w(TAG, "⚠️ Notification Listener access is NOT GRANTED")
                Log.w(TAG, "   App is NOT enabled in Notification Access settings")
                Log.w(TAG, "   Expected service path: $fullServicePath")
                Log.w(TAG, "   Steps to enable:")
                Log.w(TAG, "   1. Go to Settings > Apps > Special access")
                Log.w(TAG, "   2. Tap 'Notification access'")
                Log.w(TAG, "   3. Find 'Social Blaster' in the list")
                Log.w(TAG, "   4. Enable the toggle")
                Log.w(TAG, "   If app is not in the list, try:")
                Log.w(TAG, "   - Rebuild the app")
                Log.w(TAG, "   - Uninstall and reinstall")
                Log.w(TAG, "   - Restart device")
                
                // Show dialog to guide user (only once per session)
                showNotificationListenerAccessDialog()
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "❌ SecurityException: Cannot read notification listener settings", e)
            Log.e(TAG, "   This might be due to missing READ_SECURE_SETTINGS permission")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error checking notification listener permission", e)
        }
        
        Log.d(TAG, "═══════════════════════════════════════════════")
    }
    
    /**
     * Show dialog to guide user to enable notification listener access
     */
    private fun showNotificationListenerAccessDialog() {
        // Only show once per session to avoid annoying user
        val prefKey = "notification_listener_dialog_shown"
        val sharedPrefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val alreadyShown = sharedPrefs.getBoolean(prefKey, false)
        
        if (alreadyShown) {
            Log.d(TAG, "Notification listener dialog already shown in this session")
            return
        }
        
        AlertDialog.Builder(this)
            .setTitle("Notification Access Recommended")
            .setMessage(
                "For better notification handling when app is closed, you can enable notification access:\n\n" +
                "1. Go to Settings\n" +
                "2. Apps > Special access\n" +
                "3. Notification access\n" +
                "4. Enable Social Blaster\n\n" +
                "This helps ensure campaigns are saved even when app is fully closed."
            )
            .setPositiveButton("Open Settings") { _, _ ->
                try {
                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    startActivity(intent)
                } catch (e: Exception) {
                    Log.e(TAG, "Error opening notification listener settings", e)
                    Toast.makeText(
                        this,
                        "Please enable notification access manually in Settings",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("Later") { dialog, _ ->
                dialog.dismiss()
            }
            .setCancelable(true)
            .show()
        
        // Mark as shown
        sharedPrefs.edit().putBoolean(prefKey, true).apply()
    }
    
    /**
     * Handle permission request result
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        when (requestCode) {
            NOTIFICATION_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    Log.d(TAG, "✅ Notification permission GRANTED")
                    Toast.makeText(this, "Notification permission granted!", Toast.LENGTH_SHORT).show()
                    onNotificationPermissionGranted()
                } else {
                    Log.w(TAG, "❌ Notification permission DENIED")
                    Toast.makeText(
                        this,
                        "Notification permission denied. You won't receive campaign tasks.",
                        Toast.LENGTH_LONG
                    ).show()
                    
                    // Show option to open settings
                    showPermissionDeniedDialog()
                }
            }
            CAMERA_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    Log.d(TAG, "✅ Camera permission GRANTED")
                    launchQRScanner()
                } else {
                    Log.w(TAG, "❌ Camera permission DENIED")
                    Toast.makeText(
                        this,
                        "Camera permission is required to scan QR codes",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
    
    /**
     * Show dialog when permission is denied
     */
    private fun showPermissionDeniedDialog() {
        AlertDialog.Builder(this)
            .setTitle("Permission Required")
            .setMessage(
                "Notification permission is required to receive campaign tasks.\n\n" +
                "You can enable it manually in:\n" +
                "Settings → Apps → Social Blaster → Notifications"
            )
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }
    
    /**
     * Called when notification permission is granted
     * Check if device needs registration
     */
    private fun onNotificationPermissionGranted() {
        Log.d(TAG, "Notification permission granted, checking device registration...")
        
        // Check if device is already registered
        if (DeviceManager.isDeviceRegistered(this)) {
            Log.d(TAG, "Device already registered")
            updateDeviceStatus()
            loadCampaigns()
        } else {
            Log.d(TAG, "Device not registered - user needs to validate API key")
            // Don't auto-register - user must provide API key
            updateDeviceStatus()
        }
    }
    
    /**
     * Launch QR Scanner Activity
     */
    private fun launchQRScanner() {
        // Check camera permission first
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_REQUEST_CODE
            )
            return
        }
        
        val intent = Intent(this, QRScannerActivity::class.java)
        qrScannerLauncher.launch(intent)
    }
    
    /**
     * Validate API key and register device
     */
    private fun validateAndRegisterDevice() {
        val apiKey = binding.etApiKey.text?.toString()?.trim() ?: ""
        
        if (apiKey.isEmpty()) {
            Toast.makeText(this, "Please enter an API key or scan QR code", Toast.LENGTH_SHORT).show()
            return
        }
        
        if (!isNotificationPermissionGranted()) {
            Toast.makeText(
                this,
                "Please grant notification permission first",
                Toast.LENGTH_SHORT
            ).show()
            checkAndRequestNotificationPermission()
            return
        }
        
        binding.btnRegisterDevice.isEnabled = false
        binding.btnRegisterDevice.text = "Validating..."
        
        lifecycleScope.launch {
            try {
                Log.d(TAG, "Getting FCM token...")
                
                // Get FCM token
                val fcmToken = try {
                    FirebaseMessaging.getInstance().token.await()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to get FCM token: ${e.message}")
                    val placeholderToken = "placeholder-${System.currentTimeMillis()}"
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "⚠️ FCM not available. Device will register but notifications may not work.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    placeholderToken
                }
                
                // Optional device name: if user left blank, use model name
                val customDeviceName = binding.etDeviceName.text?.toString()?.trim()
                val deviceNameToUse = customDeviceName?.takeIf { it.isNotEmpty() }
                Log.d(TAG, "Validating API key... (device name: ${deviceNameToUse ?: "model name"})")
                val validationResponse = DeviceManager.validateApiKey(
                    this@MainActivity,
                    apiKey,
                    fcmToken,
                    customDeviceName = deviceNameToUse
                )
                
                if (validationResponse != null && validationResponse.valid) {
                    Log.d(TAG, "✅ API key validated successfully")
                    
                    // Save API key
                    SharedPreferencesHelper.setApiKey(this@MainActivity, apiKey)
                    
                    // Update UI
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "✅ Device registered successfully!${if (validationResponse.userName != null) "\nUser: ${validationResponse.userName}" else ""}",
                            Toast.LENGTH_LONG
                        ).show()
                        updateDeviceStatus()
                        loadCampaigns()
                    }
                } else {
                    Log.e(TAG, "❌ API key validation failed")
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "❌ Invalid API key. Please check and try again.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error validating API key: ${e.message}", e)
                runOnUiThread {
                    val errorMessage = if (e.message?.contains("timeout") == true || 
                                           e.message?.contains("connect") == true) {
                        "Connection failed. Please check:\n1. Internet connection\n2. Server is accessible\n3. Try again later"
                    } else {
                        "Error: ${e.message}"
                    }
                    Toast.makeText(this@MainActivity, errorMessage, Toast.LENGTH_LONG).show()
                }
            } finally {
                runOnUiThread {
                    binding.btnRegisterDevice.isEnabled = true
                    binding.btnRegisterDevice.text = "Validate & Register Device"
                }
            }
        }
    }
    
    /**
     * Register device with FCM token (Legacy - kept for backward compatibility)
     */
    private fun registerDevice() {
        if (!isNotificationPermissionGranted()) {
            Toast.makeText(
                this,
                "Please grant notification permission first",
                Toast.LENGTH_SHORT
            ).show()
            checkAndRequestNotificationPermission()
            return
        }
        
        binding.btnRegisterDevice.isEnabled = false
        binding.btnRegisterDevice.text = "Registering..."
        
        lifecycleScope.launch {
            try {
                Log.d(TAG, "Getting FCM token...")
                
                // Get FCM token with error handling
                val fcmToken = try {
                    val token = FirebaseMessaging.getInstance().token.await()
                    Log.d(TAG, "✅ FCM Token received: ${token.take(20)}...")
                    token
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Failed to get FCM token: ${e.message}")
                    Log.w(TAG, "⚠️ This might be due to:")
                    Log.w(TAG, "  1. Google Play Services not available (emulator/device)")
                    Log.w(TAG, "  2. Network connectivity issues")
                    Log.w(TAG, "  3. Firebase not properly configured")
                    Log.w(TAG, "⚠️ Using placeholder token - notifications will not work")
                    
                    // Use placeholder token - device will register but won't receive notifications
                    val placeholderToken = "placeholder-${System.currentTimeMillis()}"
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "⚠️ FCM not available. Device will register but notifications may not work.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    placeholderToken
                }
                
                // Get device info; use optional custom name if set, else model name
                val deviceUniqueId = getDeviceUniqueId()
                val customName = binding.etDeviceName.text?.toString()?.trim()
                val deviceName = customName?.takeIf { it.isNotEmpty() } ?: getDeviceName()
                val deviceModel = Build.MODEL
                val deviceManufacturer = Build.MANUFACTURER
                val androidVersion = Build.VERSION.RELEASE
                
                Log.d(TAG, "Device Info:")
                Log.d(TAG, "  ID: $deviceUniqueId")
                Log.d(TAG, "  Name: $deviceName")
                Log.d(TAG, "  Model: $deviceModel")
                Log.d(TAG, "  Manufacturer: $deviceManufacturer")
                Log.d(TAG, "  Android: $androidVersion")
                
                // Register device with backend (legacy method - should use validateAndRegisterDevice instead)
                // This method is kept for backward compatibility but requires API key
                val apiKey = SharedPreferencesHelper.getApiKey(this@MainActivity)
                if (apiKey.isEmpty()) {
                    Log.w(TAG, "⚠️ API key not found, cannot register device")
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "Please register device with API key first", Toast.LENGTH_SHORT).show()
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
                    
                    // Save device registration status
                    SharedPreferencesHelper.setDeviceRegistered(this@MainActivity, true)
                    SharedPreferencesHelper.setDeviceId(this@MainActivity, result.device.id)
                    SharedPreferencesHelper.setDeviceUniqueId(this@MainActivity, deviceUniqueId)
                    SharedPreferencesHelper.setFcmToken(this@MainActivity, fcmToken)
                    
                    Log.d(TAG, "💾 Saved to SharedPreferences:")
                    Log.d(TAG, "  Device ID: ${result.device.id}")
                    Log.d(TAG, "  Device Unique ID: $deviceUniqueId")
                    Log.d(TAG, "  FCM Token: ${fcmToken.take(20)}...")
                    
                    // VERIFY: Immediately read back to confirm save
                    Log.d(TAG, "🔍 Verifying saved data...")
                    val verifyRegistered = SharedPreferencesHelper.isDeviceRegistered(this@MainActivity)
                    val verifyDeviceId = SharedPreferencesHelper.getDeviceId(this@MainActivity)
                    val verifyUniqueId = SharedPreferencesHelper.getDeviceUniqueId(this@MainActivity)
                    val verifyToken = SharedPreferencesHelper.getFcmToken(this@MainActivity)
                    
                    Log.d(TAG, "✅ Verification:")
                    Log.d(TAG, "  Registered: $verifyRegistered (expected: true)")
                    Log.d(TAG, "  Device ID: ${verifyDeviceId.take(8)}... (expected: ${result.device.id.take(8)}...)")
                    Log.d(TAG, "  Unique ID: $verifyUniqueId (expected: $deviceUniqueId)")
                    Log.d(TAG, "  FCM Token: ${verifyToken.take(20)}... (expected: ${fcmToken.take(20)}...)")
                    
                    if (!verifyRegistered || verifyDeviceId != result.device.id) {
                        Log.e(TAG, "⚠️ WARNING: Data verification failed! SharedPreferences might not be persisting correctly!")
                    } else {
                        Log.d(TAG, "✅ Data verified successfully!")
                    }
                    
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "✅ Device registered successfully!",
                            Toast.LENGTH_LONG
                        ).show()
                        updateDeviceStatus()
                        loadCampaigns()
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e(TAG, "Device registration failed: ${response.code()}, $errorBody")
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "Registration failed: ${response.code()}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error registering device", e)
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "Error: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                runOnUiThread {
                    binding.btnRegisterDevice.isEnabled = true
                    binding.btnRegisterDevice.text = "Register Device"
                }
            }
        }
    }
    
    /**
     * Get device unique ID (Android ID)
     */
    private fun getDeviceUniqueId(): String {
        return Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown-${System.currentTimeMillis()}"
    }
    
    /**
     * Get device name (Manufacturer Model)
     */
    private fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER
        val model = Build.MODEL
        return if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model"
        }
    }
    
    /**
     * Update device registration status display
     */
    private fun updateDeviceStatus() {
        val isRegistered = DeviceManager.isDeviceRegistered(this)
        val isVerified = DeviceManager.isDeviceVerified(this)
        val deviceId = SharedPreferencesHelper.getDeviceId(this)
        val apiKey = SharedPreferencesHelper.getApiKey(this)
        val userName = SharedPreferencesHelper.getUserName(this)
        
        binding.tvDeviceStatus.text = when {
            isRegistered && isVerified -> {
                val status = "✅ Device Registered & Verified"
                val id = if (deviceId.isNotEmpty()) "\nID: ${deviceId.take(8)}..." else ""
                val user = if (userName.isNotEmpty()) "\nUser: $userName" else ""
                "$status$id$user"
            }
            isRegistered -> {
                "⚠️ Device Registered (Not Verified)\nID: ${deviceId.take(8)}..."
            }
            else -> {
                "❌ Device Not Registered"
            }
        }
        
        binding.btnRegisterDevice.text = if (isRegistered) {
            "🔄 Re-validate API Key"
        } else {
            "Validate & Register Device"
        }
        
        // Auto-update FCM token if device is registered
        if (isRegistered) {
            lifecycleScope.launch {
                try {
                    val currentToken = FirebaseMessaging.getInstance().token.await()
                    val savedToken = SharedPreferencesHelper.getFcmToken(this@MainActivity)
                    
                    if (currentToken != savedToken && currentToken.isNotEmpty()) {
                        Log.d(TAG, "📱 FCM Token changed, updating silently...")
                        updateFcmToken()
                    } else {
                        Log.d(TAG, "✅ FCM Token is up to date")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error checking FCM token: ${e.message}")
                }
            }
        }
    }
    
    /**
     * Update FCM token silently (for already registered devices)
     */
    private fun updateFcmToken() {
        lifecycleScope.launch {
            try {
                Log.d(TAG, "🔄 Updating FCM token...")
                
                val fcmToken = try {
                    FirebaseMessaging.getInstance().token.await()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to get FCM token: ${e.message}")
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "Failed to get FCM token",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@launch
                }
                
                val deviceUniqueId = getDeviceUniqueId()
                val deviceName = SharedPreferencesHelper.getDeviceName(this@MainActivity)
                    .takeIf { it.isNotEmpty() } ?: getDeviceName()
                val deviceModel = Build.MODEL
                val deviceManufacturer = Build.MANUFACTURER
                val androidVersion = Build.VERSION.RELEASE
                
                // Call backend to update device (requires API key)
                val apiKey = SharedPreferencesHelper.getApiKey(this@MainActivity)
                if (apiKey.isEmpty()) {
                    Log.w(TAG, "⚠️ API key not found, cannot update FCM token")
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
                    Log.d(TAG, "✅ FCM Token updated successfully")
                    
                    // Save updated token
                    SharedPreferencesHelper.setFcmToken(this@MainActivity, fcmToken)
                    
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "✅ Token updated!",
                            Toast.LENGTH_SHORT
                        ).show()
                        loadCampaigns()
                    }
                } else {
                    Log.e(TAG, "Token update failed: ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating token", e)
            }
        }
    }
    
    /**
     * Load campaigns from server (placeholder)
     */
    private fun loadCampaigns() {
        if (!DeviceManager.isDeviceRegistered(this)) {
            Toast.makeText(this, "Please register device first", Toast.LENGTH_SHORT).show()
            return
        }
        
        binding.tvCampaignsStatus.text = "Loading campaigns..."
        
        lifecycleScope.launch {
            try {
                // TODO: Implement campaign loading from server
                // For now, just show placeholder
                runOnUiThread {
                    binding.tvCampaignsStatus.text = "No active campaigns yet\nWait for push notifications!"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading campaigns", e)
                runOnUiThread {
                    binding.tvCampaignsStatus.text = "Error loading campaigns"
                }
            }
        }
    }
}
