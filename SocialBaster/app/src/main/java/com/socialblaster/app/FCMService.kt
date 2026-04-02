package com.socialblaster.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.socialblaster.app.database.AppDatabase
import com.socialblaster.app.database.CampaignEntity
import com.socialblaster.app.utils.CampaignManager
import com.socialblaster.app.utils.SharedPreferencesHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FCMService : FirebaseMessagingService() {
    
    private val TAG = "FCMService"
    
    /**
     * Called when a new FCM token is generated
     * This happens on:
     * - First app install
     * - App reinstall
     * - App data cleared
     * - Device restored
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "🔑 New FCM Token Generated")
        Log.d(TAG, "Token: ${token.take(20)}...")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        // TODO: Send token to server (update device FCM token)
        // For now, token will be sent during next device registration
    }
    
    /**
     * Called when FCM push notification is received
     * Handles campaign notifications from server
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        
        Log.d(TAG, "═══════════════════════════════════════════════")
        Log.d(TAG, "📨 FCM Message Received")
        Log.d(TAG, "From: ${message.from}")
        Log.d(TAG, "Message ID: ${message.messageId}")
        Log.d(TAG, "═══════════════════════════════════════════════")
        
        // Priority: Handle data payload first (campaign details)
        // Only show notification payload if no data payload exists
        if (message.data.isNotEmpty()) {
            Log.d(TAG, "Data Payload:")
            message.data.forEach { (key, value) ->
                Log.d(TAG, "  $key: $value")
            }
            
            // Handle campaign data - this will show the proper campaign notification
            handleCampaignData(message.data)
        } else {
            // Fallback: Only show generic notification if no data payload
            message.notification?.let { notification ->
                Log.d(TAG, "Notification Title: ${notification.title}")
                Log.d(TAG, "Notification Body: ${notification.body}")
                
                sendNotification(
                    notification.title ?: "Social Blaster",
                    notification.body ?: "New campaign task received"
                )
            }
        }
    }
    
    /**
     * Handle campaign data from FCM notification
     * Saves campaign to Room database for offline support
     */
    private fun handleCampaignData(data: Map<String, String>) {
        try {
            val campaignId = data["campaign_id"]
            val campaignName = data["campaign_name"]
            val platform = data["platform"]
            val taskType = data["task_type"]
            val targetUrl = data["target_url"]
            val instructions = data["instructions"]
            val commentText = data["comment_text"]
            val assignmentId = data["assignment_id"]
            val targetUsername = data["target_username"]
            val variantIndex = data["variant_index"]?.toIntOrNull()
            val mediaUrls = data["media_urls"] // JSON string from backend
            
            if (campaignId != null && campaignName != null) {
                Log.d(TAG, "═══════════════════════════════════════════════")
                Log.d(TAG, "📋 Campaign Received via FCM")
                Log.d(TAG, "═══════════════════════════════════════════════")
                Log.d(TAG, "  Campaign ID: $campaignId")
                Log.d(TAG, "  Name: $campaignName")
                Log.d(TAG, "  Platform: $platform")
                Log.d(TAG, "  Task Type: $taskType")
                Log.d(TAG, "  Target URL: $targetUrl")
                Log.d(TAG, "  Assignment ID: $assignmentId")
                Log.d(TAG, "  Comment Text: ${commentText?.take(50)}...")
                Log.d(TAG, "  Instructions: ${instructions?.take(50)}...")
                Log.d(TAG, "═══════════════════════════════════════════════")
                
                // Create CampaignEntity for Room database
                val campaignEntity = CampaignEntity(
                    campaignId = campaignId,
                    campaignName = campaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    mediaUrls = mediaUrls, // JSON string of media URLs array
                    assignmentId = assignmentId ?: "",
                    targetUsername = targetUsername ?: "",
                    variantIndex = variantIndex,
                    status = "PENDING",
                    receivedAt = System.currentTimeMillis()
                )
                
                // Save to Room database (in background)
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = AppDatabase.getCampaignDao(applicationContext)
                        dao.insertCampaign(campaignEntity)
                        Log.d(TAG, "✅ Campaign saved to Room database: $campaignId")
                    } catch (e: Exception) {
                        Log.e(TAG, "❌ Error saving campaign to Room DB", e)
                    }
                }
                
                // Save to SharedPreferences as fallback (for when app is killed and intent doesn't have data)
                SharedPreferencesHelper.saveLatestCampaign(
                    context = this,
                    campaignId = campaignId,
                    campaignName = campaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    assignmentId = assignmentId ?: "",
                    targetUsername = targetUsername ?: "",
                    variantIndex = variantIndex
                )
                Log.d(TAG, "✅ Campaign saved to SharedPreferences as fallback")
                
                // Also save to CampaignManager for backward compatibility
                CampaignManager.saveCampaign(
                    context = this,
                    campaignId = campaignId,
                    campaignName = campaignName,
                    platform = platform ?: "UNKNOWN",
                    taskType = taskType ?: "UNKNOWN",
                    targetUrl = targetUrl ?: "",
                    instructions = instructions ?: "",
                    commentText = commentText ?: "",
                    assignmentId = assignmentId ?: ""
                )
                
                // Show notification with campaign data
                sendCampaignNotification(
                    campaignId = campaignId,
                    campaignName = campaignName,
                    platform = platform ?: "Unknown",
                    taskType = taskType ?: "Unknown",
                    assignmentId = assignmentId ?: "",
                    data = data
                )
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error handling campaign data", e)
        }
    }
    
    /**
     * Send campaign notification with click action
     */
    private fun sendCampaignNotification(
        campaignId: String,
        campaignName: String,
        platform: String,
        taskType: String,
        assignmentId: String,
        data: Map<String, String>? = null
    ) {
        // Create intent to open CampaignDetailActivity with all campaign data
        // Use FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP for proper cold start handling
        val intent = Intent(this, CampaignDetailActivity::class.java).apply {
            // These flags ensure the activity opens correctly even when app is killed
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            
            // Pass all campaign data
            putExtra("CAMPAIGN_ID", campaignId)
            putExtra("CAMPAIGN_NAME", campaignName)
            putExtra("PLATFORM", platform)
            putExtra("TASK_TYPE", taskType)
            putExtra("ASSIGNMENT_ID", assignmentId)
            putExtra("FROM_NOTIFICATION", true) // Flag to indicate cold start from notification
            
            // Add additional data from the data payload
            data?.let {
                putExtra("TARGET_URL", it["target_url"] ?: "")
                putExtra("INSTRUCTIONS", it["instructions"] ?: "")
                putExtra("COMMENT_TEXT", it["comment_text"] ?: "")
            }
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this, 
            campaignId.hashCode(), // Unique request code per campaign
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val channelId = SocialBlasterApplication.NOTIFICATION_CHANNEL_ID
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        
        // Format task type for display
        val formattedTaskType = taskType.replace("_", " ").lowercase().split(" ").joinToString(" ") { 
            it.replaceFirstChar { char -> char.uppercase() } 
        }
        val formattedPlatform = platform.replace("_", " ").lowercase().split(" ").joinToString(" ") { 
            it.replaceFirstChar { char -> char.uppercase() } 
        }
        
        // Create notification with rich content
        val notificationTitle = "New Campaign Task"
        val notificationText = "$campaignName"
        val bigText = "📱 $campaignName\n\nPlatform: $formattedPlatform\nTask: $formattedTaskType\n\nTap to view details and complete the task"
        
        Log.d(TAG, "📤 Creating notification:")
        Log.d(TAG, "  Title: $notificationTitle")
        Log.d(TAG, "  Text: $notificationText")
        Log.d(TAG, "  Big Text: $bigText")
        Log.d(TAG, "  Channel: $channelId")
        
        // IMPORTANT: Add campaign data to notification extras
        // This allows NotificationListenerService to read the data even when app is killed
        val notificationExtras = android.os.Bundle().apply {
            putString("campaign_id", campaignId)
            putString("campaign_name", campaignName)
            putString("platform", platform)
            putString("task_type", taskType)
            putString("assignment_id", assignmentId)
            data?.let {
                putString("target_url", it["target_url"] ?: "")
                putString("instructions", it["instructions"] ?: "")
                putString("comment_text", it["comment_text"] ?: "")
                putString("target_username", it["target_username"] ?: "")
                putString("variant_index", it["variant_index"] ?: "")
            }
        }
        
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText(bigText)
                .setSummaryText("Social Blaster"))
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .addExtras(notificationExtras) // Add campaign data to notification extras
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // Create notification channel for Android O and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Campaign Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for social media campaign tasks"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        val notification = notificationBuilder.build()
        notificationManager.notify(campaignId.hashCode(), notification)
        
        Log.d(TAG, "✅ Campaign notification sent successfully")
        Log.d(TAG, "  Notification ID: ${campaignId.hashCode()}")
        Log.d(TAG, "  Campaign: $campaignName")
        Log.d(TAG, "  Platform: $formattedPlatform")
        Log.d(TAG, "  Task: $formattedTaskType")
    }
    
    /**
     * Send generic notification (for backward compatibility)
     */
    private fun sendNotification(title: String, message: String) {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val channelId = getString(R.string.default_notification_channel_id)
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // Create notification channel for Android O and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Campaign Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for social media campaign tasks"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
        Log.d(TAG, "✅ Notification sent to user")
    }
}
