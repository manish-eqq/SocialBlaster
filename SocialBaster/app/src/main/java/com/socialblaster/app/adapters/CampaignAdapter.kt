package com.socialblaster.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.socialblaster.app.R
import com.socialblaster.app.database.CampaignEntity
import com.google.android.material.card.MaterialCardView

/**
 * RecyclerView Adapter for displaying campaign list
 */
class CampaignAdapter(
    private val onCampaignClick: (CampaignEntity) -> Unit
) : ListAdapter<CampaignEntity, CampaignAdapter.CampaignViewHolder>(CampaignDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CampaignViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_campaign, parent, false)
        return CampaignViewHolder(view, onCampaignClick)
    }
    
    override fun onBindViewHolder(holder: CampaignViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    class CampaignViewHolder(
        itemView: View,
        private val onCampaignClick: (CampaignEntity) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        
        private val cardCampaign: MaterialCardView = itemView.findViewById(R.id.cardCampaign)
        private val tvPlatformEmoji: TextView = itemView.findViewById(R.id.tvPlatformEmoji)
        private val tvCampaignName: TextView = itemView.findViewById(R.id.tvCampaignName)
        private val tvTaskType: TextView = itemView.findViewById(R.id.tvTaskType)
        private val tvPlatform: TextView = itemView.findViewById(R.id.tvPlatform)
        private val tvTimeAgo: TextView = itemView.findViewById(R.id.tvTimeAgo)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        
        fun bind(campaign: CampaignEntity) {
            tvPlatformEmoji.text = campaign.getPlatformEmoji()
            tvCampaignName.text = campaign.campaignName
            tvTaskType.text = campaign.getFormattedTaskType()
            tvPlatform.text = campaign.getFormattedPlatform()
            tvTimeAgo.text = campaign.getTimeSinceReceived()
            
            // Status styling
            tvStatus.text = when (campaign.status) {
                "PENDING" -> "⏳ Pending"
                "IN_PROGRESS" -> "🔄 In Progress"
                "COMPLETED" -> "✅ Completed"
                "FAILED" -> "❌ Failed"
                else -> campaign.status
            }
            
            // Card click
            cardCampaign.setOnClickListener {
                onCampaignClick(campaign)
            }
        }
    }
    
    /**
     * DiffUtil callback for efficient list updates
     */
    class CampaignDiffCallback : DiffUtil.ItemCallback<CampaignEntity>() {
        override fun areItemsTheSame(oldItem: CampaignEntity, newItem: CampaignEntity): Boolean {
            return oldItem.campaignId == newItem.campaignId
        }
        
        override fun areContentsTheSame(oldItem: CampaignEntity, newItem: CampaignEntity): Boolean {
            return oldItem == newItem
        }
    }
}
