package com.socialblaster.app.api

import com.socialblaster.app.models.*
import retrofit2.Response
import retrofit2.http.*

/**
 * API Service for Social Blaster backend
 * Updated with new enhanced endpoints
 */
interface ApiService {
    
    // ==================== DEVICE MANAGEMENT ====================
    
    /**
     * Register device with API key and FCM token
     * POST /api/devices/register/
     */
    @POST("api/devices/register/")
    suspend fun registerDevice(
        @Body request: DeviceRegistrationRequest
    ): Response<DeviceRegistrationResponse>
    
    /**
     * Validate API key and auto-register device
     * POST /api/apikeys/validate/
     */
    @POST("api/apikeys/validate/")
    suspend fun validateApiKey(
        @Body request: ApiKeyValidationRequest
    ): Response<ApiKeyValidationResponse>
    
    /**
     * Send device heartbeat (requires API key)
     * POST /api/devices/heartbeat/
     */
    @POST("api/devices/heartbeat/")
    suspend fun sendHeartbeat(
        @Body request: DeviceHeartbeatRequest
    ): Response<HeartbeatResponse>
    
    /**
     * Get device statistics
     * GET /api/devices/{device_id}/stats/
     */
    @GET("api/devices/{device_id}/stats/")
    suspend fun getDeviceStats(
        @Path("device_id") deviceId: String
    ): Response<DeviceStatsResponse>
    
    // ==================== CAMPAIGN MANAGEMENT ====================
    
    /**
     * Get all campaigns (for mobile app to show campaign list)
     * GET /api/campaigns/
     */
    @GET("api/campaigns/")
    suspend fun getAllCampaigns(): Response<CampaignsListResponse>
    
    /**
     * Get campaign details
     * GET /api/campaigns/{campaign_id}/
     */
    @GET("api/campaigns/{campaign_id}/")
    suspend fun getCampaignDetails(
        @Path("campaign_id") campaignId: String
    ): Response<CampaignDetailResponse>
    
    /**
     * Mark campaign task as completed (Legacy - using form fields)
     * POST /api/campaigns/complete/
     */
    @POST("api/campaigns/complete/")
    @FormUrlEncoded
    suspend fun completeCampaign(
        @Field("api_key") apiKey: String,
        @Field("device_unique_id") deviceUniqueId: String,
        @Field("campaign_id") campaignId: String,
        @Field("status") status: String,
        @Field("user_notes") userNotes: String? = null,
        @Field("screenshot_url") screenshotUrl: String? = null,
        @Field("error_message") errorMessage: String? = null
    ): Response<CompleteCampaignResponse>
    
    /**
     * Mark campaign task as completed (New - using JSON body)
     * POST /api/campaigns/complete/
     */
    @POST("api/campaigns/complete/")
    suspend fun completeTask(
        @Body request: TaskCompletionRequest
    ): Response<CompleteCampaignResponse>
    
    // ==================== OPTIONS/DROPDOWNS ====================
    
    /**
     * Get platform options
     * GET /api/platforms/
     */
    @GET("api/platforms/")
    suspend fun getPlatformOptions(): Response<PlatformOptionsResponse>
    
    /**
     * Get task type options
     * GET /api/task-types/
     */
    @GET("api/task-types/")
    suspend fun getTaskTypeOptions(): Response<TaskTypeOptionsResponse>
}
