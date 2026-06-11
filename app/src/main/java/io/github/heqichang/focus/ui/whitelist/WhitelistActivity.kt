package io.github.heqichang.focus.ui.whitelist

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.github.heqichang.focus.data.WhitelistRepository
import io.github.heqichang.focus.databinding.ActivityWhitelistBinding
import io.github.heqichang.focus.databinding.ItemWhitelistAppBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WhitelistAppItem(
    val packageName: String,
    val appName: String,
    val appIcon: Drawable?,
    val isDefault: Boolean,
    var isChecked: Boolean
)

class WhitelistActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWhitelistBinding
    private val whitelistRepository = WhitelistRepository.getInstance()
    private lateinit var adapter: WhitelistAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWhitelistBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }

        adapter = WhitelistAdapter()
        binding.rvWhitelist.layoutManager = LinearLayoutManager(this)
        binding.rvWhitelist.adapter = adapter

        binding.btnSave.setOnClickListener {
            saveWhitelist()
        }

        loadData()
    }

    private fun loadData() {
        lifecycleScope.launch {
            whitelistRepository.initDefaultIfNeeded()

            val savedWhitelist = withContext(Dispatchers.IO) {
                whitelistRepository.getWhitelistPackageNames()
            }

            val appItems = withContext(Dispatchers.IO) {
                loadInstalledApps(savedWhitelist)
            }
            adapter.submitList(appItems)
        }
    }

    private fun loadInstalledApps(savedWhitelist: Set<String>): List<WhitelistAppItem> {
        val packageManager = packageManager
        val installedApps = packageManager.getInstalledApplications(0)

        val dialerPackagesSet = WhitelistRepository.DEFAULT_DIALER_PACKAGES.toSet()
        val appPackage = packageName
        val settingsPackage = WhitelistRepository.SETTINGS_PACKAGE

        val result = mutableListOf<WhitelistAppItem>()

        for (appInfo in installedApps) {
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val packageName = appInfo.packageName

            val isDialerOrSystemWhitelisted = packageName in dialerPackagesSet ||
                    packageName == appPackage ||
                    packageName == settingsPackage

            if (isSystemApp && !isDialerOrSystemWhitelisted) {
                continue
            }

            val isDefault = whitelistRepository.isDefaultApp(packageName)
            val appName = appInfo.loadLabel(packageManager).toString()
            val appIcon = runCatching { appInfo.loadIcon(packageManager) }.getOrNull()

            val isChecked = if (isDefault) {
                true
            } else {
                savedWhitelist.contains(packageName)
            }

            result.add(
                WhitelistAppItem(
                    packageName = packageName,
                    appName = appName,
                    appIcon = appIcon,
                    isDefault = isDefault,
                    isChecked = isChecked
                )
            )
        }

        return result.sortedWith(
            compareByDescending<WhitelistAppItem> { it.isChecked }
                .thenByDescending { it.isDefault }
                .thenBy { it.appName }
        )
    }

    private fun saveWhitelist() {
        lifecycleScope.launch(Dispatchers.IO) {
            val items = adapter.getCurrentList()
            val savedWhitelist = whitelistRepository.getWhitelistPackageNames().toMutableSet()

            for (item in items) {
                if (item.isDefault) continue

                if (item.isChecked) {
                    if (!savedWhitelist.contains(item.packageName)) {
                        whitelistRepository.addApp(item.packageName)
                    }
                } else {
                    if (savedWhitelist.contains(item.packageName)) {
                        whitelistRepository.removeApp(item.packageName)
                    }
                }
            }

            withContext(Dispatchers.Main) {
                finish()
            }
        }
    }

    inner class WhitelistAdapter : RecyclerView.Adapter<WhitelistAdapter.WhitelistViewHolder>() {

        private var items: List<WhitelistAppItem> = emptyList()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WhitelistViewHolder {
            val binding = ItemWhitelistAppBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return WhitelistViewHolder(binding)
        }

        override fun onBindViewHolder(holder: WhitelistViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        fun submitList(newItems: List<WhitelistAppItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        fun getCurrentList(): List<WhitelistAppItem> = items

        inner class WhitelistViewHolder(private val binding: ItemWhitelistAppBinding) :
            RecyclerView.ViewHolder(binding.root) {

            fun bind(item: WhitelistAppItem) {
                binding.ivAppIcon.setImageDrawable(item.appIcon)
                binding.tvAppName.text = item.appName
                binding.tvPackageName.text = item.packageName

                binding.cbWhitelist.isChecked = item.isChecked

                if (item.isDefault) {
                    binding.cbWhitelist.isEnabled = false
                    binding.tvDefaultHint.visibility = TextView.VISIBLE
                } else {
                    binding.cbWhitelist.isEnabled = true
                    binding.tvDefaultHint.visibility = TextView.GONE
                }

                binding.root.setOnClickListener {
                    if (!item.isDefault) {
                        item.isChecked = !item.isChecked
                        binding.cbWhitelist.isChecked = item.isChecked
                    }
                }
            }
        }
    }
}
