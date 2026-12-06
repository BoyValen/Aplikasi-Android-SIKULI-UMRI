package app.sikuli.umri.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import app.sikuli.umri.databinding.FragmentScheduleBinding

class ScheduleFragment : Fragment() {

    private var _binding: FragmentScheduleBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: ScheduleAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ScheduleAdapter()
        binding.rvSchedule.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSchedule.adapter = adapter

        // Setup Dropdown for Semesters (Semester 5, 1, 2, 3, 4, dan Semua)
        val semesters = arrayOf(
            "Semester 5 (Berjalan)",
            "Semester 1",
            "Semester 2",
            "Semester 3",
            "Semester 4",
            "Semua Semester"
        )
        val dropdownAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, semesters)
        binding.autoCompleteSemester.setAdapter(dropdownAdapter)

        // Set initial text based on ViewModel state
        val currentSem = viewModel.selectedSemester.value ?: 5
        val initialText = when (currentSem) {
            5 -> semesters[0]
            1 -> semesters[1]
            2 -> semesters[2]
            3 -> semesters[3]
            4 -> semesters[4]
            0 -> semesters[5]
            else -> semesters[0]
        }
        binding.autoCompleteSemester.setText(initialText, false)

        binding.autoCompleteSemester.setOnItemClickListener { _, _, position, _ ->
            val selectedSem = when (position) {
                0 -> 5
                1 -> 1
                2 -> 2
                3 -> 3
                4 -> 4
                5 -> 0
                else -> 5
            }
            viewModel.setSelectedSemester(selectedSem)
        }

        viewModel.schedules.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            if (list.isNullOrEmpty()) {
                binding.tvEmptySchedule.visibility = View.VISIBLE
                binding.rvSchedule.visibility = View.GONE
            } else {
                binding.tvEmptySchedule.visibility = View.GONE
                binding.rvSchedule.visibility = View.VISIBLE
            }
        }

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refreshAllData()
        }

        viewModel.isRefreshing.observe(viewLifecycleOwner) { isRefreshing ->
            binding.swipeRefresh.isRefreshing = isRefreshing
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
