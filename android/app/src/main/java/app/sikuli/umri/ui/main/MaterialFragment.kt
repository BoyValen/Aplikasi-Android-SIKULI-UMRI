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
import app.sikuli.umri.R
import app.sikuli.umri.data.local.entity.MaterialEntity
import app.sikuli.umri.databinding.FragmentMaterialBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MaterialFragment : Fragment() {

    private var _binding: FragmentMaterialBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: MaterialAdapter

    private var allItems: List<MaterialEntity> = emptyList()
    private var currentFilter: String = "ALL"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMaterialBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = MaterialAdapter(
            onDetailClick = { item -> showMaterialDetailDialog(item) },
            onAttachmentClick = { item -> openExternalUrl(item.attachmentUrl) }
        )

        binding.rvMaterials.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMaterials.adapter = adapter

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            currentFilter = when (checkedId) {
                R.id.chipMaterial -> "MATERI"
                R.id.chipDiscussion -> "DISKUSI"
                else -> "ALL"
            }
            applyFilter()
        }

        viewModel.materials.observe(viewLifecycleOwner) { list ->
            allItems = list
            applyFilter()
        }

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refreshAllData()
        }

        viewModel.isRefreshing.observe(viewLifecycleOwner) { isRefreshing ->
            binding.swipeRefresh.isRefreshing = isRefreshing
        }
    }

    private fun applyFilter() {
        val filtered = when (currentFilter) {
            "MATERI" -> allItems.filter { it.category.equals("MATERI", ignoreCase = true) }
            "DISKUSI" -> allItems.filter { it.category.equals("DISKUSI", ignoreCase = true) }
            else -> allItems
        }

        adapter.submitList(filtered)

        val materiCount = allItems.count { it.category.equals("MATERI", ignoreCase = true) }
        val diskusiCount = allItems.count { it.category.equals("DISKUSI", ignoreCase = true) }
        binding.tvMaterialSummary.text =
            "$materiCount materi • $diskusiCount diskusi • Total ${allItems.size} item"

        binding.tvEmptyMaterials.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showMaterialDetailDialog(item: MaterialEntity) {
        val categoryLabel = if (item.category.equals("DISKUSI", ignoreCase = true)) "DISKUSI" else "MATERI"
        val meetingLabel = if (item.meetingNumber > 0) "Pertemuan ${item.meetingNumber}" else "Perkuliahan"
        val body = buildString {
            append("Mata Kuliah: ${item.courseName}\n")
            append("Kategori: $categoryLabel • $meetingLabel\n")
            if (item.statusBadge.isNotBlank()) {
                append("Status: ${item.statusBadge}\n")
            }
            if (item.scheduleText.isNotBlank()) {
                append("Info: ${item.scheduleText}\n")
            }
            append("\n")
            if (item.description.isNotBlank()) {
                append(item.description)
            } else {
                append("Tidak ada ringkasan teks. Silakan buka halaman SIKULI atau lampiran untuk melihat konten lengkapnya.")
            }
            if (item.attachmentUrl.isNotBlank()) {
                val attachTitle = item.attachmentName.ifBlank { item.attachmentUrl }
                append("\n\nLampiran:\n$attachTitle")
            }
        }

        val dialogBuilder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.title)
            .setMessage(body)
            .setNegativeButton("Tutup", null)

        if (item.attachmentUrl.isNotBlank()) {
            dialogBuilder.setNeutralButton("Buka Lampiran") { _, _ ->
                openExternalUrl(item.attachmentUrl)
            }
        }

        if (item.detailUrl.isNotBlank()) {
            dialogBuilder.setPositiveButton("Buka di Web") { _, _ ->
                openExternalUrl(item.detailUrl)
            }
        }

        dialogBuilder.show()
    }

    private fun openExternalUrl(url: String) {
        if (url.isBlank()) {
            Toast.makeText(requireContext(), "Tautan tidak tersedia.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), "Tidak ada aplikasi untuk membuka tautan.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(requireContext(), "Gagal membuka tautan.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
