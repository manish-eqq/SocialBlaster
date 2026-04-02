package com.socialblaster.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log

class SocialBlasterApplication : Application() {
    
    companion object {
        private const val TAG = "SocialBlasterApp"
        const val NOTIFICATION_CHANNEL_ID = "social_blaster_campaigns"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "═══════════════════════════════════════════════")
        Log.i(TAG, "📱 Social Blaster Application onCreate")
        Log.i(TAG, "   Package: $packageName")
        Log.i(TAG, "═══════════════════════════════════════════════")
        
        // Create notification channel for Android O and above
        createNotificationChannel()
    }
    
    /**
     * Create notification channel for campaign notifications
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Campaign Notifications"
            val descriptionText = "Receive social media campaign tasks"
            val importance = NotificationManager.IMPORTANCE_HIGH
            
            val channel = NotificationChannel(NOTIFICATION_CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableLights(true)
                enableVibration(true)
            }
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            
            Log.i(TAG, "✅ Notification channel created: $NOTIFICATION_CHANNEL_ID")
        }
    }
}
