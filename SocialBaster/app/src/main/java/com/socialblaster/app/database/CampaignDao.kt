package com.socialblaster.app.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Campaign operations
 * Provides all CRUD operations for campaigns in Room database
 */
@Dao
interface CampaignDao {
    
    /**
     * Insert or update a campaign
     * If campaign with same ID exists, replace it
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaign(campaign: CampaignEntity)
    
    /**
     * Insert multiple campaigns
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaigns(campaigns: List<CampaignEntity>)
    
    /**
     * Update a campaign
     */
    @Update
    suspend fun updateCampaign(campaign: CampaignEntity)
    
    /**
     * Delete a campaign by ID
     */
    @Query("DELETE FROM campaigns WHERE campaignId = :campaignId")
    suspend fun deleteCampaign(campaignId: String)
    
    /**
     * Delete a campaign entity
     */
    @Delete
    suspend fun deleteCampaign(campaign: CampaignEntity)
    
    /**
     * Get all campaigns (sorted by received time, newest first)
     * Returns Flow for reactive updates
     */
    @Query("SELECT * FROM campaigns ORDER BY receivedAt DESC")
    fun getAllCampaigns(): Flow<List<CampaignEntity>>
    
    /**
     * Get all campaigns as list (non-reactive)
     */
    @Query("SELECT * FROM campaigns ORDER BY receivedAt DESC")
    suspend fun getAllCampaignsList(): List<CampaignEntity>
    
    /**
     * Get pending campaigns only
     */
    @Query("SELECT * FROM campaigns WHERE status = 'PENDING' OR status = 'IN_PROGRESS' ORDER BY receivedAt DESC")
    fun getPendingCampaigns(): Flow<List<CampaignEntity>>
    
    /**
     * Get pending campaigns as list
     */
    @Query("SELECT * FROM campaigns WHERE status = 'PENDING' OR status = 'IN_PROGRESS' ORDER BY receivedAt DESC")
    suspend fun getPendingCampaignsList(): List<CampaignEntity>
    
    /**
     * Get campaign by ID
     */
    @Query("SELECT * FROM campaigns WHERE campaignId = :campaignId LIMIT 1")
    suspend fun getCampaignById(campaignId: String): CampaignEntity?
    
    /**
     * Get campaign by assignment ID
     */
    @Query("SELECT * FROM campaigns WHERE assignmentId = :assignmentId LIMIT 1")
    suspend fun getCampaignByAssignmentId(assignmentId: String): CampaignEntity?
    
    /**
     * Update campaign status
     */
    @Query("UPDATE campaigns SET status = :status WHERE campaignId = :campaignId")
    suspend fun updateStatus(campaignId: String, status: String)
    
    /**
     * Mark campaign as completed and set completion time
     */
    @Query("UPDATE campaigns SET status = 'COMPLETED', completedAt = :completedAt WHERE campaignId = :campaignId")
    suspend fun markCompleted(campaignId: String, completedAt: Long = System.currentTimeMillis())
    
    /**
     * Mark campaign as in progress
     */
    @Query("UPDATE campaigns SET status = 'IN_PROGRESS' WHERE campaignId = :campaignId")
    suspend fun markInProgress(campaignId: String)
    
    /**
     * Get count of pending campaigns
     */
    @Query("SELECT COUNT(*) FROM campaigns WHERE status = 'PENDING' OR status = 'IN_PROGRESS'")
    fun getPendingCount(): Flow<Int>
    
    /**
     * Get count of pending campaigns (non-reactive)
     */
    @Query("SELECT COUNT(*) FROM campaigns WHERE status = 'PENDING' OR status = 'IN_PROGRESS'")
    suspend fun getPendingCountSync(): Int
    
    /**
     * Delete all completed campaigns
     */
    @Query("DELETE FROM campaigns WHERE status = 'COMPLETED'")
    suspend fun deleteCompletedCampaigns()
    
    /**
     * Delete all campaigns
     */
    @Query("DELETE FROM campaigns")
    suspend fun deleteAllCampaigns()
    
    /**
     * Check if campaign exists
     */
    @Query("SELECT EXISTS(SELECT 1 FROM campaigns WHERE campaignId = :campaignId)")
    suspend fun campaignExists(campaignId: String): Boolean
}
