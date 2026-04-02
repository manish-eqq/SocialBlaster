package com.socialblaster.app.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Room Entity for storing campaigns locally
 * This enables offline support and campaign list view
 */
@Entity(tableName = "campaigns")
data class CampaignEntity(
    @PrimaryKey
    val campaignId: String,
    
    val campaignName: String,
    val platform: String,
    val taskType: String,
    val targetUrl: String,
    
    // Instructions = Step-by-step process (what to do)
    val instructions: String,
    
    // Comment text = Actual content to copy/paste (for comment tasks)
    val commentText: String,
    
    // Media URLs (JSON string): [{"url": "...", "type": "image/video/audio/document", "filename": "...", "size": 123456}]
    val mediaUrls: String? = null,
    
    val assignmentId: String,
    val targetUsername: String = "",
    val variantIndex: Int? = null,
    
    // Status: PENDING, IN_PROGRESS, COMPLETED, FAILED
    val status: String = "PENDING",
    
    // Timestamps
    val receivedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    /**
     * Get formatted platform name
     */
    fun getFormattedPlatform(): String {
        return platform.replace("_", " ").lowercase().split(" ").joinToString(" ") {
            it.replaceFirstChar { char -> char.uppercase() }
        }
    }
    
    /**
     * Get formatted task type
     */
    fun getFormattedTaskType(): String {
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
            else -> taskType.replace("_", " ").lowercase().split(" ").joinToString(" ") {
                it.replaceFirstChar { char -> char.uppercase() }
            }
        }
    }
    
    /**
     * Get platform emoji
     */
    fun getPlatformEmoji(): String {
        return when (platform.uppercase()) {
            "INSTAGRAM" -> "📸"
            "FACEBOOK" -> "📘"
            "TWITTER", "X" -> "🐦"
            "YOUTUBE" -> "▶️"
            "TIKTOK" -> "🎵"
            "LINKEDIN" -> "💼"
            "SNAPCHAT" -> "👻"
            "WHATSAPP" -> "💬"
            "TELEGRAM" -> "✈️"
            else -> "📱"
        }
    }
    
    /**
     * Check if this is a comment-related task
     */
    fun isCommentTask(): Boolean {
        return taskType.uppercase() == "POST_COMMENT"
    }
    
    /**
     * Get time since received (human readable)
     */
    fun getTimeSinceReceived(): String {
        val diffMs = System.currentTimeMillis() - receivedAt
        val diffMinutes = diffMs / (1000 * 60)
        val diffHours = diffMinutes / 60
        val diffDays = diffHours / 24
        
        return when {
            diffDays > 0 -> "${diffDays}d ago"
            diffHours > 0 -> "${diffHours}h ago"
            diffMinutes > 0 -> "${diffMinutes}m ago"
            else -> "Just now"
        }
    }
    
    /**
     * Parse media URLs from JSON string
     * Returns list of MediaItem objects
     */
    fun getMediaItems(): List<MediaItem> {
        if (mediaUrls.isNullOrBlank()) return emptyList()
        
        return try {
            val jsonArray = JSONArray(mediaUrls)
            val items = mutableListOf<MediaItem>()
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                items.add(
                    MediaItem(
                        url = jsonObject.getString("url"),
                        type = jsonObject.getString("type"),
                        filename = jsonObject.optString("filename", ""),
                        size = jsonObject.optLong("size", 0)
                    )
                )
            }
            items
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    /**
     * Check if campaign has media
     */
    fun hasMedia(): Boolean {
        return !mediaUrls.isNullOrBlank() && getMediaItems().isNotEmpty()
    }
}

/**
 * Data class for media item
 */
data class MediaItem(
    val url: String,
    val type: String, // image, video, audio, document
    val filename: String,
    val size: Long
)
