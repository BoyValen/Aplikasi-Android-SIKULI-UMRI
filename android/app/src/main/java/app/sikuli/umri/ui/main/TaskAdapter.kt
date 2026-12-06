package app.sikuli.umri.ui.main

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.sikuli.umri.data.local.entity.TaskEntity
import app.sikuli.umri.databinding.ItemTaskBinding

class TaskAdapter(
    private val onUploadClick: (TaskEntity) -> Unit,
    private val onToggleStatusClick: (TaskEntity) -> Unit
) : ListAdapter<TaskEntity, TaskAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(
        private val binding: ItemTaskBinding,
        private val onUploadClick: (TaskEntity) -> Unit,
        private val onToggleStatusClick: (TaskEntity) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TaskEntity) {
            binding.tvInitials.text = item.initials
            binding.tvTaskTitle.text = item.title
            binding.tvSubject.text = item.subject

            val now = System.currentTimeMillis()
            if (item.isSubmitted) {
                binding.tvDue.setTextColor(Color.parseColor("#0D652D"))
                binding.tvDue.text = if (item.dueText.contains("Sudah", ignoreCase = true)) {
                    "✓ ${item.dueText}"
                } else {
                    "✓ Sudah Dikumpulkan"
                }
                binding.btnToggleStatus.text = "Batalkan"
                binding.btnUpload.isEnabled = false
            } else {
                when {
                    item.dueTimestampMillis > 0L && now >= item.dueTimestampMillis -> {
                        binding.tvDue.setTextColor(Color.parseColor("#D93025"))
                        binding.tvDue.text = "🚨 Masuk/Lewat Deadline • ${item.dueText}"
                    }
                    item.dueTimestampMillis > 0L && (item.dueTimestampMillis - now) <= 24 * 3600_000L -> {
                        binding.tvDue.setTextColor(Color.parseColor("#D93025"))
                        binding.tvDue.text = "⏰ Mendekati Deadline • ${item.dueText}"
                    }
                    item.dueTimestampMillis > 0L -> {
                        binding.tvDue.setTextColor(Color.parseColor("#E37400"))
                        binding.tvDue.text = "⏰ Batas: ${item.dueText}"
                    }
                    else -> {
                        binding.tvDue.setTextColor(Color.parseColor("#E37400"))
                        binding.tvDue.text = "📌 Belum dikumpulkan • ${item.dueText}"
                    }
                }
                binding.btnToggleStatus.text = "Selesai ✓"
                binding.btnUpload.isEnabled = true
            }

            binding.btnUpload.setOnClickListener { onUploadClick(item) }
            binding.btnToggleStatus.setOnClickListener { onToggleStatusClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding, onUploadClick, onToggleStatusClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object DiffCallback : DiffUtil.ItemCallback<TaskEntity>() {
        override fun areItemsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean = oldItem == newItem
    }
}
