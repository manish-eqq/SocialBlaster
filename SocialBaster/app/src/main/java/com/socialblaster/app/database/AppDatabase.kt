package com.socialblaster.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room Database for Social Blaster app
 * Stores campaigns locally for offline support
 */
@Database(
    entities = [CampaignEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    
    /**
     * Get CampaignDao instance
     */
    abstract fun campaignDao(): CampaignDao
    
    companion object {
        private const val DATABASE_NAME = "social_blaster_db"
        
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        /**
         * Get singleton database instance
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration() // For development - in production, use migrations
                    .build()
                INSTANCE = instance
                instance
            }
        }
        
        /**
         * Get CampaignDao directly (convenience method)
         */
        fun getCampaignDao(context: Context): CampaignDao {
            return getInstance(context).campaignDao()
        }
    }
}
