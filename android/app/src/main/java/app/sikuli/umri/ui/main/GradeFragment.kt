package app.sikuli.umri.ui.main

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import app.sikuli.umri.data.local.entity.GradeEntity
import app.sikuli.umri.databinding.FragmentGradeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class GradeFragment : Fragment() {

    private var _binding: FragmentGradeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: GradeAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentGradeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = GradeAdapter { grade ->
            showGradeDetailDialog(grade)
        }

        binding.rvGrades.layoutManager = LinearLayoutManager(requireContext())
        binding.rvGrades.adapter = adapter

        viewModel.grades.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            val courseCount = list.map { it.courseName }.filter { it.isNotBlank() }.distinct().size
            binding.tvGradeSummary.text =
                "${list.size} nilai sudah muncul • $courseCount mata kuliah"
            binding.tvEmptyGrades.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refreshAllData()
        }

        viewModel.isRefreshing.observe(viewLifecycleOwner) { isRefreshing ->
            binding.swipeRefresh.isRefreshing = isRefreshing
        }
    }

    private fun showGradeDetailDialog(item: GradeEntity) {
        val message = buildString {
            append("Mata Kuliah: ${item.courseName}\n")
            if (item.meetingInfo.isNotBlank()) {
                append("Keterangan: ${item.meetingInfo}\n")
            }
            append("Sumber: ${item.sourceType}\n")
            append("Status: ${item.statusText}\n")
            append("Nilai: ${item.scoreText}")
        }

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.title)
            .setMessage(message)
            .setNegativeButton("Tutup", null)

        if (item.detailUrl.isNotBlank()) {
            builder.setPositiveButton("Buka di Web") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.detailUrl)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), "Tidak ada aplikasi browser.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        builder.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
