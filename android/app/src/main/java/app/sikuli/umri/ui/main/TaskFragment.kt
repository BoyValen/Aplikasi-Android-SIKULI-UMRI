package app.sikuli.umri.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import app.sikuli.umri.databinding.FragmentTaskBinding
import app.sikuli.umri.ui.upload.UploadTaskActivity

class TaskFragment : Fragment() {

    private var _binding: FragmentTaskBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: TaskAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTaskBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = TaskAdapter(
            onUploadClick = { task ->
                val intent = Intent(requireContext(), UploadTaskActivity::class.java).apply {
                    putExtra(UploadTaskActivity.EXTRA_TASK_ID, task.id)
                    putExtra(UploadTaskActivity.EXTRA_TASK_TITLE, task.title)
                    putExtra(UploadTaskActivity.EXTRA_SUBJECT, task.subject)
                    putExtra(UploadTaskActivity.EXTRA_DETAIL_URL, task.detailUrl)
                    putExtra(UploadTaskActivity.EXTRA_SUBMISSION_URL, task.submissionUrl)
                }
                startActivity(intent)
            },
            onToggleStatusClick = { task ->
                viewModel.toggleTaskStatus(task)
            }
        )

        binding.rvTasks.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTasks.adapter = adapter

        viewModel.tasks.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            val pendingCount = list.count { !it.isSubmitted }
            binding.tvTaskSummary.text = "$pendingCount tugas belum dikumpulkan • Total ${list.size} tugas"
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
