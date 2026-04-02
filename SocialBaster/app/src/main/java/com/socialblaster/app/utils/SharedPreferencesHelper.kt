package com.socialblaster.app.utils

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences Helper for storing app data
 */
object SharedPreferencesHelper {
    
    private const val PREF_NAME = "social_blaster_prefs"
    
    // Keys
    private const val KEY_DEVICE_REGISTERED = "device_registered"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_DEVICE_UNIQUE_ID = "device_unique_id"
    private const val KEY_FCM_TOKEN = "fcm_token"
    
    // API Key and Device Management keys
    private const val KEY_API_KEY = "API_KEY"
    private const val KEY_DEVICE_NAME = "DEVICE_NAME"
    private const val KEY_DEVICE_VERIFIED = "DEVICE_VERIFIED"
    private const val KEY_DEVICE_ACTIVE = "DEVICE_ACTIVE"
    private const val KEY_API_KEY_VALIDATED = "API_KEY_VALIDATED"
    private const val KEY_USER_NAME = "USER_NAME"
    
    // Latest campaign keys (for fallback when intent doesn't have data)
    private const val KEY_LATEST_CAMPAIGN_ID = "latest_campaign_id"
    private const val KEY_LATEST_CAMPAIGN_NAME = "latest_campaign_name"
    private const val KEY_LATEST_CAMPAIGN_PLATFORM = "latest_campaign_platform"
    private const val KEY_LATEST_CAMPAIGN_TASK_TYPE = "latest_campaign_task_type"
    private const val KEY_LATEST_CAMPAIGN_TARGET_URL = "latest_campaign_target_url"
    private const val KEY_LATEST_CAMPAIGN_INSTRUCTIONS = "latest_campaign_instructions"
    private const val KEY_LATEST_CAMPAIGN_COMMENT_TEXT = "latest_campaign_comment_text"
    private const val KEY_LATEST_CAMPAIGN_ASSIGNMENT_ID = "latest_campaign_assignment_id"
    private const val KEY_LATEST_CAMPAIGN_TARGET_USERNAME = "latest_campaign_target_username"
    private const val KEY_LATEST_CAMPAIGN_VARIANT_INDEX = "latest_campaign_variant_index"
    private const val KEY_LATEST_CAMPAIGN_RECEIVED_AT = "latest_campaign_received_at"
    
    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }
    
    fun setDeviceRegistered(context: Context, registered: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_DEVICE_REGISTERED, registered).apply()
    }
    
    fun isDeviceRegistered(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_DEVICE_REGISTERED, false)
    }
    
    fun setDeviceId(context: Context, deviceId: String) {
        getPrefs(context).edit().putString(KEY_DEVICE_ID, deviceId).apply()
    }
    
    fun getDeviceId(context: Context): String {
        return getPrefs(context).getString(KEY_DEVICE_ID, "") ?: ""
    }
    
    fun setDeviceUniqueId(context: Context, uniqueId: String) {
        getPrefs(context).edit().putString(KEY_DEVICE_UNIQUE_ID, uniqueId).apply()
    }
    
    fun getDeviceUniqueId(context: Context): String {
        return getPrefs(context).getString(KEY_DEVICE_UNIQUE_ID, "") ?: ""
    }
    
    fun setFcmToken(context: Context, token: String) {
        getPrefs(context).edit().putString(KEY_FCM_TOKEN, token).apply()
    }
    
    fun getFcmToken(context: Context): String {
        return getPrefs(context).getString(KEY_FCM_TOKEN, "") ?: ""
    }
    
    // ==================== API KEY AND DEVICE MANAGEMENT ====================
    
    fun setApiKey(context: Context, apiKey: String) {
        getPrefs(context).edit().putString(KEY_API_KEY, apiKey).apply()
    }
    
    fun getApiKey(context: Context): String {
        return getPrefs(context).getString(KEY_API_KEY, "") ?: ""
    }
    
    fun setDeviceName(context: Context, deviceName: String) {
        getPrefs(context).edit().putString(KEY_DEVICE_NAME, deviceName).apply()
    }
    
    fun getDeviceName(context: Context): String {
        return getPrefs(context).getString(KEY_DEVICE_NAME, "") ?: ""
    }
    
    fun setDeviceVerified(context: Context, verified: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_DEVICE_VERIFIED, verified).apply()
    }
    
    fun isDeviceVerified(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_DEVICE_VERIFIED, false)
    }
    
    fun setDeviceActive(context: Context, active: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_DEVICE_ACTIVE, active).apply()
    }
    
    fun isDeviceActive(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_DEVICE_ACTIVE, false)
    }
    
    fun setApiKeyValidated(context: Context, validated: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_API_KEY_VALIDATED, validated).apply()
    }
    
    fun isApiKeyValidated(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_API_KEY_VALIDATED, false)
    }
    
    fun setUserName(context: Context, userName: String) {
        getPrefs(context).edit().putString(KEY_USER_NAME, userName).apply()
    }
    
    fun getUserName(context: Context): String {
        return getPrefs(context).getString(KEY_USER_NAME, "") ?: ""
    }
    
    fun clearAll(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
    
    /**
     * Store latest campaign data (for fallback when intent doesn't have data)
     */
    fun saveLatestCampaign(
        context: Context,
        campaignId: String,
        campaignName: String,
        platform: String,
        taskType: String,
        targetUrl: String,
        instructions: String,
        commentText: String,
        assignmentId: String,
        targetUsername: String,
        variantIndex: Int?
    ) {
        getPrefs(context).edit().apply {
            putString(KEY_LATEST_CAMPAIGN_ID, campaignId)
            putString(KEY_LATEST_CAMPAIGN_NAME, campaignName)
            putString(KEY_LATEST_CAMPAIGN_PLATFORM, platform)
            putString(KEY_LATEST_CAMPAIGN_TASK_TYPE, taskType)
            putString(KEY_LATEST_CAMPAIGN_TARGET_URL, targetUrl)
            putString(KEY_LATEST_CAMPAIGN_INSTRUCTIONS, instructions)
            putString(KEY_LATEST_CAMPAIGN_COMMENT_TEXT, commentText)
            putString(KEY_LATEST_CAMPAIGN_ASSIGNMENT_ID, assignmentId)
            putString(KEY_LATEST_CAMPAIGN_TARGET_USERNAME, targetUsername)
            putInt(KEY_LATEST_CAMPAIGN_VARIANT_INDEX, variantIndex ?: -1)
            putLong(KEY_LATEST_CAMPAIGN_RECEIVED_AT, System.currentTimeMillis())
            apply()
        }
    }
    
    /**
     * Get latest campaign data if received recently (within last 5 minutes)
     */
    fun getLatestCampaignIfRecent(context: Context, maxAgeMs: Long = 5 * 60 * 1000): Map<String, String?>? {
        val prefs = getPrefs(context)
        val receivedAt = prefs.getLong(KEY_LATEST_CAMPAIGN_RECEIVED_AT, 0)
        val now = System.currentTimeMillis()
        
        if (receivedAt > 0 && (now - receivedAt) < maxAgeMs) {
            val variantIndex = prefs.getInt(KEY_LATEST_CAMPAIGN_VARIANT_INDEX, -1)
            return mapOf(
                "campaign_id" to prefs.getString(KEY_LATEST_CAMPAIGN_ID, null),
                "campaign_name" to prefs.getString(KEY_LATEST_CAMPAIGN_NAME, null),
                "platform" to prefs.getString(KEY_LATEST_CAMPAIGN_PLATFORM, null),
                "task_type" to prefs.getString(KEY_LATEST_CAMPAIGN_TASK_TYPE, null),
                "target_url" to prefs.getString(KEY_LATEST_CAMPAIGN_TARGET_URL, null),
                "instructions" to prefs.getString(KEY_LATEST_CAMPAIGN_INSTRUCTIONS, null),
                "comment_text" to prefs.getString(KEY_LATEST_CAMPAIGN_COMMENT_TEXT, null),
                "assignment_id" to prefs.getString(KEY_LATEST_CAMPAIGN_ASSIGNMENT_ID, null),
                "target_username" to prefs.getString(KEY_LATEST_CAMPAIGN_TARGET_USERNAME, null),
                "variant_index" to if (variantIndex >= 0) variantIndex.toString() else null
            )
        }
        return null
    }
    
    /**
     * Clear latest campaign data
     */
    fun clearLatestCampaign(context: Context) {
        getPrefs(context).edit().apply {
            remove(KEY_LATEST_CAMPAIGN_ID)
            remove(KEY_LATEST_CAMPAIGN_NAME)
            remove(KEY_LATEST_CAMPAIGN_PLATFORM)
            remove(KEY_LATEST_CAMPAIGN_TASK_TYPE)
            remove(KEY_LATEST_CAMPAIGN_TARGET_URL)
            remove(KEY_LATEST_CAMPAIGN_INSTRUCTIONS)
            remove(KEY_LATEST_CAMPAIGN_COMMENT_TEXT)
            remove(KEY_LATEST_CAMPAIGN_ASSIGNMENT_ID)
            remove(KEY_LATEST_CAMPAIGN_TARGET_USERNAME)
            remove(KEY_LATEST_CAMPAIGN_VARIANT_INDEX)
            remove(KEY_LATEST_CAMPAIGN_RECEIVED_AT)
            apply()
        }
    }
}
