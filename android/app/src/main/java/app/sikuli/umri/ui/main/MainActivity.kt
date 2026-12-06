package app.sikuli.umri.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import app.sikuli.umri.R
import app.sikuli.umri.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    private var selectedNavItemId: Int = R.id.navigation_schedule
    private var isViewingSettings: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestNotificationPermission()

        binding.btnRefresh.setOnClickListener {
            viewModel.refreshAllData()
        }

        binding.btnSettings.setOnClickListener {
            isViewingSettings = true
            loadFragment(SettingsFragment())
        }

        viewModel.toastMessage.observe(this) { msg ->
            if (!msg.isNullOrEmpty()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            loadTabFragment(item.itemId)
        }

        binding.bottomNavigation.setOnItemReselectedListener { item ->
            if (isViewingSettings) {
                loadTabFragment(item.itemId)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isViewingSettings) {
                    loadTabFragment(selectedNavItemId)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        // Target tab from notification intent
        val targetTab = intent.getIntExtra("EXTRA_TARGET_TAB", 0)
        val initialTabId = when (targetTab) {
            1 -> R.id.navigation_attendance
            2 -> R.id.navigation_tasks
            3 -> R.id.navigation_materials
            4 -> R.id.navigation_grades
            else -> R.id.navigation_schedule
        }
        binding.bottomNavigation.selectedItemId = initialTabId
        loadTabFragment(initialTabId)
    }

    private fun loadTabFragment(itemId: Int): Boolean {
        val fragment: Fragment = when (itemId) {
            R.id.navigation_schedule -> ScheduleFragment()
            R.id.navigation_attendance -> AttendanceFragment()
            R.id.navigation_tasks -> TaskFragment()
            R.id.navigation_materials -> MaterialFragment()
            R.id.navigation_grades -> GradeFragment()
            else -> return false
        }
        selectedNavItemId = itemId
        isViewingSettings = false
        return loadFragment(fragment)
    }

    private fun loadFragment(fragment: Fragment): Boolean {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        return true
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }
}
