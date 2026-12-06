package app.sikuli.umri.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import app.sikuli.umri.SikuliApplication
import app.sikuli.umri.databinding.FragmentSettingsBinding
import app.sikuli.umri.notification.NotificationHelper
import app.sikuli.umri.ui.login.LoginActivity

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val app = requireActivity().application as SikuliApplication
        val prefs = app.preferences

        binding.tvUserNim.text = "NIM: ${prefs.getNim()}"

        // Switch listeners
        binding.switchAttendance.isChecked = prefs.isAttendanceNotificationEnabled()
        binding.switchAttendance.setOnCheckedChangeListener { _, isChecked ->
            prefs.setAttendanceNotificationEnabled(isChecked)
        }

        binding.switchNewTask.isChecked = prefs.isNewTaskNotificationEnabled()
        binding.switchNewTask.setOnCheckedChangeListener { _, isChecked ->
            prefs.setNewTaskNotificationEnabled(isChecked)
        }

        binding.switchDeadline.isChecked = prefs.isDeadlineNotificationEnabled()
        binding.switchDeadline.setOnCheckedChangeListener { _, isChecked ->
            prefs.setDeadlineNotificationEnabled(isChecked)
        }

        // Radio group deadline hours
        when (prefs.getDeadlineAlertHours()) {
            3 -> binding.rb3Hours.isChecked = true
            24 -> binding.rb24Hours.isChecked = true
            else -> binding.rb6Hours.isChecked = true
        }

        binding.rgDeadlineHours.setOnCheckedChangeListener { _, checkedId ->
            val hours = when (checkedId) {
                binding.rb3Hours.id -> 3
                binding.rb24Hours.id -> 24
                else -> 6
            }
            prefs.setDeadlineAlertHours(hours)
            Toast.makeText(requireContext(), "Peringatan deadline diatur: $hours jam sebelum deadline.", Toast.LENGTH_SHORT).show()
        }

        // Radio group sync interval
        when (prefs.getSyncIntervalMinutes()) {
            30 -> binding.rb30Min.isChecked = true
            60 -> binding.rb60Min.isChecked = true
            else -> binding.rb15Min.isChecked = true
        }

        binding.rgSyncInterval.setOnCheckedChangeListener { _, checkedId ->
            val minutes = when (checkedId) {
                binding.rb30Min.id -> 30
                binding.rb60Min.id -> 60
                else -> 15
            }
            prefs.setSyncIntervalMinutes(minutes)
            app.setupBackgroundSync(minutes.toLong())
            Toast.makeText(requireContext(), "Sync latar belakang diatur: setiap $minutes menit.", Toast.LENGTH_SHORT).show()
        }

        // Test Notification
        binding.btnTestNotif.setOnClickListener {
            NotificationHelper.showAttendanceNotification(
                requireContext(),
                "Pengolahan Citra",
                "Pertemuan 7 [DARING]"
            )
            NotificationHelper.showNewTaskNotification(
                requireContext(),
                "TUGAS 2",
                "Pengolahan Citra",
                "Aktif • Pertemuan 7"
            )
            NotificationHelper.showDeadlineWarningNotification(
                requireContext(),
                "Rancangan Prototype Aplikasi Mobile",
                "Interaksi Manusia & Komputer",
                "Deadline 3 jam lagi"
            )
            NotificationHelper.showDeadlineReachedNotification(
                requireContext(),
                "Diskusi Pertemuan 7",
                "Pengolahan Citra",
                "Sudah masuk deadline"
            )
            Toast.makeText(requireContext(), "Notifikasi uji coba dikirimkan!", Toast.LENGTH_SHORT).show()
        }

        // Logout
        binding.btnLogout.setOnClickListener {
            viewModel.logout()
            val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
