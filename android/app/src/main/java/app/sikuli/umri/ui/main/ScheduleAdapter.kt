package app.sikuli.umri.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.sikuli.umri.data.local.entity.ScheduleEntity
import app.sikuli.umri.databinding.ItemScheduleBinding

class ScheduleAdapter : ListAdapter<ScheduleEntity, ScheduleAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(private val binding: ItemScheduleBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ScheduleEntity) {
            binding.tvDayBadge.text = item.day.take(3)
            binding.tvCourseName.text = item.courseName
            binding.tvSemesterBadge.text = "Sem ${item.semester}"
            binding.tvTimeAndRoom.text = "${item.timeRange} • ${item.room}"
            binding.tvLecturer.text = "Dosen: ${item.lecturer}"
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemScheduleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object DiffCallback : DiffUtil.ItemCallback<ScheduleEntity>() {
        override fun areItemsTheSame(oldItem: ScheduleEntity, newItem: ScheduleEntity): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: ScheduleEntity, newItem: ScheduleEntity): Boolean = oldItem == newItem
    }
}
