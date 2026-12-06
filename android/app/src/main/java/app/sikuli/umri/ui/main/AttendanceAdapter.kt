package app.sikuli.umri.ui.main

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.sikuli.umri.data.local.entity.AttendanceEntity
import app.sikuli.umri.databinding.ItemAttendanceBinding

class AttendanceAdapter(
    private val onAbsenClick: (AttendanceEntity) -> Unit
) : ListAdapter<AttendanceEntity, AttendanceAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(
        private val binding: ItemAttendanceBinding,
        private val onAbsenClick: (AttendanceEntity) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AttendanceEntity) {
            binding.tvCourseName.text = item.courseName
            binding.tvMeetingAndDate.text = "${item.meetingNumber} • ${item.dateText}"
            binding.tvStatusBadge.text = item.status.uppercase()

            when {
                item.status.equals("Buka", ignoreCase = true) -> {
                    binding.tvStatusBadge.setBackgroundColor(Color.parseColor("#CEEAD6"))
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#0D652D"))
                    binding.btnDoAbsen.visibility = View.VISIBLE
                    binding.btnDoAbsen.isEnabled = true
                    binding.btnDoAbsen.text = "Absen Sekarang"
                    binding.btnDoAbsen.setOnClickListener { onAbsenClick(item) }
                }
                item.status.equals("Hadir", ignoreCase = true) -> {
                    binding.tvStatusBadge.setBackgroundColor(Color.parseColor("#E6F4EA"))
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#137333"))
                    binding.btnDoAbsen.visibility = View.GONE
                }
                item.status.equals("Belum Mulai", ignoreCase = true) -> {
                    binding.tvStatusBadge.setBackgroundColor(Color.parseColor("#D2E3FC"))
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#1967D2"))
                    binding.btnDoAbsen.visibility = View.GONE
                }
                item.status.equals("Izin", ignoreCase = true) ||
                    item.status.equals("Sakit", ignoreCase = true) -> {
                    binding.tvStatusBadge.setBackgroundColor(Color.parseColor("#FEF7E0"))
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#B06000"))
                    binding.btnDoAbsen.visibility = View.GONE
                }
                else -> {
                    binding.tvStatusBadge.setBackgroundColor(Color.parseColor("#F1F3F4"))
                    binding.tvStatusBadge.setTextColor(Color.parseColor("#5F6368"))
                    binding.btnDoAbsen.visibility = View.GONE
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAttendanceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding, onAbsenClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object DiffCallback : DiffUtil.ItemCallback<AttendanceEntity>() {
        override fun areItemsTheSame(oldItem: AttendanceEntity, newItem: AttendanceEntity): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: AttendanceEntity, newItem: AttendanceEntity): Boolean = oldItem == newItem
    }
}
