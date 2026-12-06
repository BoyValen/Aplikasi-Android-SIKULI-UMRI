package app.sikuli.umri.ui.main

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.databinding.ItemGradeBinding

class GradeAdapter(
    private val onItemClick: (GradeEntity) -> Unit
) : ListAdapter<GradeEntity, GradeAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(
        private val binding: ItemGradeBinding,
        private val onItemClick: (GradeEntity) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: GradeEntity) {
            val source = item.sourceType.uppercase().ifBlank { "NILAI" }
            binding.tvSourceBadge.text = source

            when (source) {
                "TUGAS" -> {
                    binding.tvSourceBadge.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#DBEAFE"))
                    binding.tvSourceBadge.setTextColor(Color.parseColor("#1E40AF"))
                }
                "PERTEMUAN" -> {
                    binding.tvSourceBadge.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#DCFCE7"))
                    binding.tvSourceBadge.setTextColor(Color.parseColor("#166534"))
                }
                "CPMK" -> {
                    binding.tvSourceBadge.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#EDE9FE"))
                    binding.tvSourceBadge.setTextColor(Color.parseColor("#5B21B6"))
                }
                "LAPORAN" -> {
                    binding.tvSourceBadge.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#FEF3C7"))
                    binding.tvSourceBadge.setTextColor(Color.parseColor("#92400E"))
                }
                else -> {
                    binding.tvSourceBadge.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor("#F1F5F9"))
                    binding.tvSourceBadge.setTextColor(Color.parseColor("#475569"))
                }
            }

            if (item.meetingInfo.isNotBlank()) {
                binding.tvMeetingInfo.visibility = View.VISIBLE
                binding.tvMeetingInfo.text = item.meetingInfo
            } else {
                binding.tvMeetingInfo.visibility = View.GONE
            }

            binding.tvGradeTitle.text = item.title
            binding.tvCourseName.text = item.courseName
            binding.tvStatusText.text = "✓ ${item.statusText.ifBlank { "Sudah Dinilai" }}"
            binding.tvScore.text = item.scoreText

            binding.layoutScore.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("#DCFCE7"))

            binding.cardGrade.setOnClickListener { onItemClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemGradeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object DiffCallback : DiffUtil.ItemCallback<GradeEntity>() {
        override fun areItemsTheSame(oldItem: GradeEntity, newItem: GradeEntity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: GradeEntity, newItem: GradeEntity): Boolean =
            oldItem == newItem
    }
}
