package com.socialblaster.app.utils

import android.content.Context
import android.util.Log
import com.socialblaster.app.models.Campaign
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Campaign Manager - Handles local campaign storage and retrieval
 */
object CampaignManager {
    
    private const val TAG = "CampaignManager"
    private const val PREF_NAME = "campaigns_storage"
    private const val KEY_CAMPAIGNS = "campaigns_list"
    
    private val gson = Gson()
    
    /**
     * Save campaign to local storage
     */
    fun saveCampaign(
        context: Context,
        campaignId: String,
        campaignName: String,
        platform: String,
        taskType: String,
        targetUrl: String,
        instructions: String,
        commentText: String,
        assignmentId: String
    ) {
        try {
            val campaigns = getAllCampaigns(context).toMutableList()
            
            // Check if campaign already exists
            val existingIndex = campaigns.indexOfFirst { it.campaignId == campaignId }
            
            val campaign = Campaign(
                campaignId = campaignId,
                campaignName = campaignName,
                platform = platform,
                taskType = taskType,
                targetUrl = targetUrl,
                instructions = instructions,
                commentText = commentText,
                assignmentId = assignmentId,
                status = "RECEIVED"
            )
            
            if (existingIndex >= 0) {
                campaigns[existingIndex] = campaign
                Log.d(TAG, "Updated existing campaign: $campaignName")
            } else {
                campaigns.add(campaign)
                Log.d(TAG, "Added new campaign: $campaignName")
            }
            
            saveCampaignsList(context, campaigns)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error saving campaign", e)
        }
    }
    
    /**
     * Get all campaigns from local storage
     */
    fun getAllCampaigns(context: Context): List<Campaign> {
        return try {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val json = prefs.getString(KEY_CAMPAIGNS, null) ?: return emptyList()
            
            val type = object : TypeToken<List<Campaign>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading campaigns", e)
            emptyList()
        }
    }
    
    /**
     * Get a single campaign by ID
     */
    fun getCampaign(context: Context, campaignId: String): Map<String, Any?>? {
        return try {
            val campaign = getAllCampaigns(context).find { it.campaignId == campaignId }
            campaign?.let {
                mapOf(
                    "campaignId" to it.campaignId,
                    "campaignName" to it.campaignName,
                    "platform" to it.platform,
                    "taskType" to it.taskType,
                    "targetUrl" to it.targetUrl,
                    "instructions" to it.instructions,
                    "commentText" to it.commentText,
                    "assignmentId" to it.assignmentId,
                    "status" to it.status,
                    "receivedAt" to it.receivedAt
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting campaign", e)
            null
        }
    }
    
    /**
     * Get pending campaigns (not completed)
     */
    fun getPendingCampaigns(context: Context): List<Campaign> {
        return getAllCampaigns(context).filter { it.status != "COMPLETED" && it.status != "FAILED" }
    }
    
    /**
     * Update campaign status
     */
    fun updateCampaignStatus(context: Context, campaignId: String, newStatus: String) {
        try {
            val campaigns = getAllCampaigns(context).toMutableList()
            val index = campaigns.indexOfFirst { it.campaignId == campaignId }
            
            if (index >= 0) {
                campaigns[index] = campaigns[index].copy(status = newStatus)
                saveCampaignsList(context, campaigns)
                Log.d(TAG, "Updated campaign status: $campaignId -> $newStatus")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating campaign status", e)
        }
    }
    
    /**
     * Remove campaign from local storage
     */
    fun removeCampaign(context: Context, campaignId: String) {
        try {
            val campaigns = getAllCampaigns(context).toMutableList()
            campaigns.removeIf { it.campaignId == campaignId }
            saveCampaignsList(context, campaigns)
            Log.d(TAG, "Removed campaign: $campaignId")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing campaign", e)
        }
    }
    
    /**
     * Clear a single campaign (alias for removeCampaign)
     */
    fun clearCampaign(context: Context, campaignId: String) {
        removeCampaign(context, campaignId)
    }
    
    /**
     * Clear all campaigns
     */
    fun clearAllCampaigns(context: Context) {
        try {
            saveCampaignsList(context, emptyList())
            Log.d(TAG, "Cleared all campaigns")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing campaigns", e)
        }
    }
    
    /**
     * Save campaigns list to SharedPreferences
     */
    private fun saveCampaignsList(context: Context, campaigns: List<Campaign>) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val json = gson.toJson(campaigns)
        prefs.edit().putString(KEY_CAMPAIGNS, json).apply()
    }
}
