package com.socialblaster.app.models

import com.google.gson.annotations.SerializedName

/**
 * API Request and Response Models
 * Updated with new enhanced endpoints
 */

// ==================== DEVICE MODELS ====================

// Device Registration Request (with API key)
data class DeviceRegistrationRequest(
    @SerializedName("api_key") val apiKey: String,
    @SerializedName("device_unique_id") val deviceUniqueId: String,
    @SerializedName("device_name") val deviceName: String? = null,
    @SerializedName("device_model") val deviceModel: String? = null,
    @SerializedName("device_manufacturer") val deviceManufacturer: String? = null,
    @SerializedName("android_version") val androidVersion: String? = null,
    @SerializedName("fcm_token") val fcmToken: String
)

// Device Registration Response
data class DeviceRegistrationResponse(
    val message: String,
    val device: Device,
    @SerializedName("user_name") val userName: String? = null,
    @SerializedName("api_key_name") val apiKeyName: String? = null,
    val created: Boolean
)

data class Device(
    val id: String,
    @SerializedName("device_unique_id") val deviceUniqueId: String,
    @SerializedName("device_name") val deviceName: String?,
    @SerializedName("device_model") val deviceModel: String?,
    @SerializedName("device_manufacturer") val deviceManufacturer: String?,
    @SerializedName("android_version") val androidVersion: String?,
    @SerializedName("fcm_token") val fcmToken: String,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("is_verified") val isVerified: Boolean,
    @SerializedName("last_active_at") val lastActiveAt: String?,
    @SerializedName("last_heartbeat_at") val lastHeartbeatAt: String?,
    @SerializedName("created_at") val createdAt: String
)

// Device Heartbeat Request (with API key)
data class DeviceHeartbeatRequest(
    @SerializedName("api_key") val apiKey: String,
    @SerializedName("device_unique_id") val deviceUniqueId: String
)

// Heartbeat Response
data class HeartbeatResponse(
    val message: String,
    @SerializedName("device_id") val deviceId: String?,
    @SerializedName("last_heartbeat_at") val lastHeartbeatAt: String?
)

// API Key Validation Request
data class ApiKeyValidationRequest(
    @SerializedName("api_key") val apiKey: String,
    @SerializedName("device_unique_id") val deviceUniqueId: String,
    @SerializedName("device_name") val deviceName: String,
    @SerializedName("device_model") val deviceModel: String? = null,
    @SerializedName("device_manufacturer") val deviceManufacturer: String? = null,
    @SerializedName("android_version") val androidVersion: String? = null,
    @SerializedName("fcm_token") val fcmToken: String
)

// API Key Validation Response
data class ApiKeyValidationResponse(
    val message: String,
    val valid: Boolean,
    @SerializedName("user_name") val userName: String? = null,
    @SerializedName("api_key_name") val apiKeyName: String? = null,
    val device: Device? = null,
    @SerializedName("device_registered") val deviceRegistered: Boolean? = false
)

// Device Statistics
data class DeviceStatsResponse(
    @SerializedName("device_id") val deviceId: String,
    @SerializedName("device_name") val deviceName: String?,
    @SerializedName("total_campaigns_received") val totalCampaignsReceived: Int,
    @SerializedName("total_completed") val totalCompleted: Int,
    @SerializedName("total_failed") val totalFailed: Int,
    @SerializedName("total_pending") val totalPending: Int,
    @SerializedName("completion_rate") val completionRate: Double,
    @SerializedName("last_campaign_at") val lastCampaignAt: String?,
    @SerializedName("fcm_notifications_sent") val fcmNotificationsSent: Int,
    @SerializedName("fcm_success_rate") val fcmSuccessRate: Double
)

// ==================== CAMPAIGN MODELS ====================

// Campaign List Response
data class CampaignsListResponse(
    val message: String,
    val count: Int,
    val campaigns: List<CampaignData>
)

// Campaign Detail Response
data class CampaignDetailResponse(
    val message: String,
    val campaign: CampaignData
)

// Campaign Data
data class CampaignData(
    val id: String,
    val name: String,
    val description: String?,
    val platform: String,
    @SerializedName("platform_display") val platformDisplay: String?,
    @SerializedName("task_type") val taskType: String,
    @SerializedName("task_type_display") val taskTypeDisplay: String?,
    @SerializedName("target_url") val targetUrl: String,
    @SerializedName("target_username") val targetUsername: String?,
    val instructions: String,
    @SerializedName("comment_text") val commentText: String?,
    val status: String,
    @SerializedName("status_display") val statusDisplay: String?,
    @SerializedName("total_sent") val totalSent: Int,
    @SerializedName("total_completed") val totalCompleted: Int,
    @SerializedName("total_failed") val totalFailed: Int,
    @SerializedName("completion_rate") val completionRate: Double?,
    @SerializedName("launched_at") val launchedAt: String?,
    @SerializedName("created_at") val createdAt: String
)

// Campaign Task Completion Request
data class TaskCompletionRequest(
    @SerializedName("campaign_id") val campaignId: String,
    @SerializedName("assignment_id") val assignmentId: String,
    @SerializedName("device_id") val deviceId: String
)

// Campaign Completion Response
data class CompleteCampaignResponse(
    val message: String,
    @SerializedName("assignment_id") val assignmentId: String,
    val status: String,
    @SerializedName("campaign_status") val campaignStatus: String
)

// ==================== OPTIONS MODELS ====================

// Platform Options
data class PlatformOptionsResponse(
    val platforms: List<OptionItem>
)

// Task Type Options
data class TaskTypeOptionsResponse(
    @SerializedName("task_types") val taskTypes: List<OptionItem>
)

// Option Item
data class OptionItem(
    val value: String,
    val label: String
)

// ==================== LOCAL STORAGE MODEL ====================

// Campaign Model (for local storage)
data class Campaign(
    val campaignId: String,
    val campaignName: String,
    val platform: String,
    val taskType: String,
    val targetUrl: String,
    val instructions: String,
    val commentText: String,
    val assignmentId: String,
    val status: String = "RECEIVED",  // RECEIVED, IN_PROGRESS, COMPLETED, FAILED
    val receivedAt: Long = System.currentTimeMillis()
)
