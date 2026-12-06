package app.sikuli.umri.ui.main

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.databinding.ItemMaterialBinding

class MaterialAdapter(
    private val onDetailClick: (MaterialEntity) -> Unit,
    private val onAttachmentClick: (MaterialEntity) -> Unit
) : ListAdapter<MaterialEntity, MaterialAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(
        private val binding: ItemMaterialBinding,
        private val onDetailClick: (MaterialEntity) -> Unit,
        private val onAttachmentClick: (MaterialEntity) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: MaterialEntity) {
            val isDiscussion = item.category.equals("DISKUSI", ignoreCase = true)

            binding.tvCategoryBadge.text = if (isDiscussion) "DISKUSI" else "MATERI"
            if (isDiscussion) {
                binding.tvCategoryBadge.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#FEF3C7"))
                binding.tvCategoryBadge.setTextColor(Color.parseColor("#92400E"))
            } else {
                binding.tvCategoryBadge.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#DBEAFE"))
                binding.tvCategoryBadge.setTextColor(Color.parseColor("#1E40AF"))
            }

            binding.tvMeetingInfo.text = if (item.meetingNumber > 0) {
                "Pertemuan ${item.meetingNumber}"
            } else {
                "Perkuliahan"
            }

            val badgeText = item.statusBadge.ifBlank { "Aktif" }
            binding.tvStatusBadge.text = badgeText
            val isCompleted = badgeText.contains("Sudah", ignoreCase = true) ||
                badgeText.contains("Selesai", ignoreCase = true) ||
                badgeText.contains("Terbaca", ignoreCase = true)
            if (isCompleted) {
                binding.tvStatusBadge.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#DCFCE7"))
                binding.tvStatusBadge.setTextColor(Color.parseColor("#166534"))
            } else {
                binding.tvStatusBadge.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#F1F5F9"))
                binding.tvStatusBadge.setTextColor(Color.parseColor("#475569"))
            }

            binding.tvMaterialTitle.text = item.title
            binding.tvCourseName.text = item.courseName

            if (item.description.isNotBlank()) {
                binding.tvDescription.visibility = View.VISIBLE
                binding.tvDescription.text = item.description
            } else {
                binding.tvDescription.visibility = View.GONE
            }

            if (item.attachmentUrl.isNotBlank()) {
                binding.tvAttachmentHint.visibility = View.VISIBLE
                val fileLabel = item.attachmentName.ifBlank { "Berkas materi tersedia" }
                binding.tvAttachmentHint.text = "📎 Lampiran: $fileLabel"
                binding.btnOpenAttachment.visibility = View.VISIBLE
                binding.btnOpenAttachment.setOnClickListener { onAttachmentClick(item) }
            } else {
                binding.tvAttachmentHint.visibility = View.GONE
                binding.btnOpenAttachment.visibility = View.GONE
            }

            binding.tvScheduleText.text = item.scheduleText.ifBlank {
                if (isDiscussion) "Forum diskusi kelas" else "Materi pembelajaran SIKULI"
            }

            binding.btnViewDetail.setOnClickListener { onDetailClick(item) }
            binding.cardMaterial.setOnClickListener { onDetailClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemMaterialBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding, onDetailClick, onAttachmentClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object DiffCallback : DiffUtil.ItemCallback<MaterialEntity>() {
        override fun areItemsTheSame(oldItem: MaterialEntity, newItem: MaterialEntity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: MaterialEntity, newItem: MaterialEntity): Boolean =
            oldItem == newItem
    }
}
