package com.socialblaster.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.socialblaster.app.database.AppDatabase
import com.socialblaster.app.database.CampaignEntity
import com.socialblaster.app.utils.SharedPreferencesHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Notification Listener Service
 * This service listens to all notifications and saves campaign data to Room DB
 * when app is fully killed and notification is received
 */
class CampaignNotificationListenerService : NotificationListenerService() {
    
    private val TAG = "NotificationListener"
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "🔔 Notification Listener Service Created")
        Log.d(TAG, "═══════════════════════════════════════════════")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "🔔 Notification Listener Service Destroyed")
    }
    
    /**
     * Called when a new notification is posted
     * This captures campaign data even when app is fully killed
     */
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)
        
        val packageName = sbn.packageName
        val notification = sbn.notification
        
        // Only process notifications from our own app (Social Blaster)
        if (packageName == this.packageName) {
            Log.d(TAG, "═══════════════════════════════════════════════")
            Log.d(TAG, "📨 Notification received from Social Blaster")
            Log.d(TAG, "═══════════════════════════════════════════════")
            
            // Extract notification extras
            val extras = notification.extras
            if (extras != null) {
                Log.d(TAG, "   Notification has extras: ${extras.size()} keys")
                Log.d(TAG, "   Extra keys: ${extras.keySet().joinToString()}")
                
                // Log all extras for debugging
                extras.keySet().forEach { key ->
                    val value = extras.get(key)
                    Log.d(TAG, "     $key = ${value?.toString()?.take(100)}")
                }
            } else {
                Log.w(TAG, "   ⚠️ Notification has NO extras!")
            }
            
            // Try to get data from notification extras
            var campaignId: String? = null
            var campaignName: String? = null
            var platform: String? = null
            var taskType: String? = null
            var targetUrl: String? = null
            var instructions: String? = null
            var commentText: String? = null
            var assignmentId: String? = null
            var targetUsername: String? = null
            var variantIndex: Int? = null
            var mediaUrls: String? = null
            
            extras?.let { bundle ->
                // Try multiple key formats (Firebase uses lowercase)
                campaignId = bundle.getString("campaign_id") 
                    ?: bundle.getString("CAMPAIGN_ID")
                
                if (campaignId != null) {
                    campaignName = bundle.getString("campaign_name") 
                        ?: bundle.getString("CAMPAIGN_NAME")
                    platform = bundle.getString("platform") 
                        ?: bundle.getString("PLATFORM")
                    taskType = bundle.getString("task_type") 
                        ?: bundle.getString("TASK_TYPE")
                    targetUrl = bundle.getString("target_url") 
                        ?: bundle.getString("TARGET_URL")
                    instructions = bundle.getString("instructions") 
                        ?: bundle.getString("INSTRUCTIONS")
                    commentText = bundle.getString("comment_text") 
                        ?: bundle.getString("COMMENT_TEXT")
                    assignmentId = bundle.getString("assignment_id") 
                        ?: bundle.getString("ASSIGNMENT_ID")
                    targetUsername = bundle.getString("target_username") 
                        ?: bundle.getString("TARGET_USERNAME")
                    val variantIndexStr = bundle.getString("variant_index") 
                        ?: bundle.getString("VARIANT_INDEX")
                    variantIndex = variantIndexStr?.toIntOrNull()
                    mediaUrls = bundle.getString("media_urls") 
                        ?: bundle.getString("MEDIA_URLS")
                    
                    Log.d(TAG, "   ✅ Extracted from notification extras:")
                    Log.d(TAG, "     Campaign ID: $campaignId")
                    Log.d(TAG, "     Campaign Name: $campaignName")
                    Log.d(TAG, "     Platform: $platform")
                    Log.d(TAG, "     Task Type: $taskType")
                } else {
                    Log.w(TAG, "   ⚠️ Campaign ID not found in notification extras")
                }
            }
            
            // Alternative: Try to get data from notification's content intent
            if (campaignId == null) {
                Log.d(TAG, "   Trying to extract from notification content intent...")
                try {
                    val contentIntent = notification.contentIntent
                    if (contentIntent != null) {
                        // Note: We can't directly read intent extras from PendingIntent
                        // But we can try to get it if the intent was created with extras
                        Log.d(TAG, "   Content intent exists, but cannot read extras directly")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "   Error reading content intent: ${e.message}")
                }
            }
            
            // Save to Room DB if we have campaign data
            val finalCampaignId = campaignId
            val finalCampaignName = campaignName
            if (finalCampaignId != null && finalCampaignName != null) {
                Log.d(TAG, "💾 Saving campaign to Room DB from Notification Listener...")
                saveCampaignToRoomDB(
                    campaignId = finalCampaignId,
                    campaignName = finalCampaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    assignmentId = assignmentId ?: "",
                    targetUsername = targetUsername ?: "",
                    variantIndex = variantIndex
                )
                
                // Also save to SharedPreferences as fallback
                SharedPreferencesHelper.saveLatestCampaign(
                    context = applicationContext,
                    campaignId = finalCampaignId,
                    campaignName = finalCampaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    assignmentId = assignmentId ?: "",
                    targetUsername = targetUsername ?: "",
                    variantIndex = variantIndex
                )
                Log.d(TAG, "✅ Campaign also saved to SharedPreferences")
            } else {
                Log.w(TAG, "⚠️ Cannot save campaign - missing campaignId or campaignName")
                Log.w(TAG, "   Campaign ID: $finalCampaignId")
                Log.w(TAG, "   Campaign Name: $finalCampaignName")
                Log.w(TAG, "   This means notification extras don't contain campaign data")
                Log.w(TAG, "   Campaign will be saved when user taps notification and MainActivity opens")
            }
        }
    }
    
    /**
     * Save campaign to Room database
     * This runs in a separate process, so we can save even when app is killed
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
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getCampaignDao(applicationContext)
                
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
                        mediaUrls = mediaUrls,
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
                        Log.d(TAG, "✅ Campaign saved to Room DB from Notification Listener")
                        Log.d(TAG, "   Campaign ID: ${saved.campaignId}")
                        Log.d(TAG, "   Campaign Name: ${saved.campaignName}")
                    } else {
                        Log.e(TAG, "❌ Campaign save verification failed")
                    }
                } else {
                    Log.d(TAG, "ℹ️ Campaign already exists in Room DB: $campaignId")
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error saving campaign to Room DB from Notification Listener", e)
            }
        }
    }
    
    /**
     * Called when a notification is removed
     */
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        super.onNotificationRemoved(sbn)
        // Handle notification removal if needed
    }
    
    /**
     * Called when listener is connected
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "✅ Notification Listener Connected")
        Log.d(TAG, "   App now has notification access")
    }
    
    /**
     * Called when listener is disconnected
     */
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "⚠️ Notification Listener Disconnected")
        Log.w(TAG, "   App lost notification access")
    }
}
